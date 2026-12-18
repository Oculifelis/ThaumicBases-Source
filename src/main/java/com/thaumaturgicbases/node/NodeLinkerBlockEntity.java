package com.thaumaturgicbases.node;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.aura.node.BlockEntityJarNode;
import com.leclowndu93150.thaumaturge.content.aura.node.BlockEntityNode;
import com.leclowndu93150.thaumaturge.content.aura.node.NodeData;
import com.leclowndu93150.thaumaturge.content.entity.WispEntity;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTEntities;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * TB TileNodeLinker. The linker that holds a link is the receiver; every 10 ticks it moves one point of a random aspect
 * from the node under the linked (transmitter) linker into the node under itself: 30% of the time (or when the
 * transmitter holds nothing) from the transmitter's base aspects (a lasting move), else from what it holds now. A
 * transmitter emptied for good vanishes. Each move risks the link's instability: TB's events (flux gas, flux goo,
 * an arcing zap, a wisp, harm to the transmitter's base aspects, an exploding transmitter) are all kept with TB's odds.
 * A block in {@code thaumaturgicbases:node_linker_stabilizers} on top of the receiver stops the two worst ones.
 * Both ends of a working link light their core: the receiver while it holds the link, the transmitter while a receiver
 * keeps linking to it.
 */
public class NodeLinkerBlockEntity extends BlockEntity {
    public static final TagKey<Block> STABILIZERS = TagKey.create(Registries.BLOCK, ThaumaturgicBases.id("node_linker_stabilizers"));
    private @Nullable BlockPos link;
    private int instability;
    /** Game time a receiver last found this linker as its transmitter; not saved, the receiver renews it every tick. */
    private long linkedAt = -100;

    public NodeLinkerBlockEntity(BlockPos pos, BlockState state) {
        super(TBNodes.NODE_LINKER_BE.get(), pos, state);
    }

    public @Nullable BlockPos link() {
        return link;
    }

    void setLink(@Nullable BlockPos pos) {
        link = pos;
        instability = 0;
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            if (state.hasProperty(NodeLinkerBlock.ACTIVE) && state.getValue(NodeLinkerBlock.ACTIVE) != lit(level)) {
                level.setBlock(worldPosition, state.setValue(NodeLinkerBlock.ACTIVE, lit(level)), 3);
            } else {
                level.sendBlockUpdated(worldPosition, state, state, 3);
            }
        }
    }

    /** Lit while it holds a link (receiver) or a receiver linked to it within the last two ticks (transmitter). */
    private boolean lit(Level level) {
        return link != null || level.getGameTime() - linkedAt <= 2;
    }

    private static @Nullable BlockEntityNode node(Level level, BlockPos linker) {
        BlockEntity be = level.getBlockEntity(linker.below());
        return be instanceof BlockEntityNode n && !(be instanceof BlockEntityJarNode) ? n : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NodeLinkerBlockEntity be) {
        if (state.getValue(NodeLinkerBlock.ACTIVE) != be.lit(level)) {  // also links made before the lit core existed
            level.setBlock(pos, state.setValue(NodeLinkerBlock.ACTIVE, be.lit(level)), 3);
        }
        if (be.link == null || !(level instanceof ServerLevel server)) {
            return;
        }
        if (!level.hasChunkAt(be.link)) return;
        if (!(level.getBlockEntity(be.link) instanceof NodeLinkerBlockEntity other) || other.link != null) {
            be.setLink(null);
            return;
        }
        other.linkedAt = level.getGameTime();
        BlockEntityNode receiver = node(level, pos);
        BlockEntityNode transmitter = node(level, be.link);
        if (receiver == null || transmitter == null) {
            if (be.instability != 0) {
                be.instability = 0;
                be.setChanged();
            }
            return;
        }
        if (level.getGameTime() % 10 != 0) return;
        be.beam(server, pos, be.link);
        RandomSource rand = level.getRandom();
        boolean perm = rand.nextDouble() < 0.3 || transmitter.getAspects().isEmpty();
        AspectList pullFrom = perm ? transmitter.getAspectsBase() : transmitter.getAspects();
        if (pullFrom.totalAmount() <= 0) {
            level.removeBlock(be.link.below(), false);
            return;
        }
        List<AspectInstance> entries = pullFrom.entries();
        Holder<IAspect> a = entries.get(rand.nextInt(entries.size())).aspect();
        if (perm) {
            if (rand.nextDouble() <= 0.7) {
                if (be.instabilityCheck(server)) {
                    setBase(receiver, receiver.getAspectsBase().add(a, 1));
                    receiver.fill(a, 1);
                } else {
                    be.instability++;
                }
                setBase(transmitter, transmitter.getAspectsBase().reduce(a, 1));
            }
        } else {
            int have = receiver.amountOf(a);
            if (have < receiver.getAspectsBase().amountOf(a)) {
                if (be.instabilityCheck(server)) receiver.fill(a, 1);
            } else if (rand.nextDouble() <= 0.33) {
                be.instability++;
            }
            transmitter.drain(a, 1);
        }
        transmitter.setChanged();
        receiver.setChanged();
        be.setChanged();
    }

    private static void setBase(BlockEntityNode node, AspectList base) {
        node.applyNodeData(new NodeData(node.getNodeType(), Optional.ofNullable(node.getNodeModifier()), node.getAspects(), base));
    }

    private boolean stabilized() {
        return level != null && level.getBlockState(worldPosition.above()).is(STABILIZERS);
    }

    /** TB instabilityCheck: true when the move goes through; false after an instability event. */
    private boolean instabilityCheck(ServerLevel level) {
        RandomSource rand = level.getRandom();
        if (instability <= 0 || rand.nextInt(50) > instability) return true;
        int rnd = rand.nextInt(instability);
        if (rnd == 49) {
            if (!stabilized()) instability -= explodeTransmitter(level);
        } else if (rnd >= 45) {
            if (!stabilized()) instability -= harmTransmitter(level);
        } else if (rnd >= 31) {
            instability -= wisp(level);
        } else if (rnd >= 20) {
            instability -= zap(level);
        } else if (rnd >= 10) {
            instability -= fluxNode(level);
        } else {
            instability -= fluxTransmission(level);
        }
        instability = Math.max(0, instability);
        return false;
    }

    private BlockPos side(RandomSource rand) {
        return rand.nextBoolean() && link != null ? link : worldPosition;
    }

    private int harmTransmitter(ServerLevel level) {
        BlockEntityNode transmitter = link == null ? null : node(level, link);
        if (transmitter == null) return 0;
        boolean perm = level.getRandom().nextBoolean();
        AspectList list = perm ? transmitter.getAspectsBase() : transmitter.getAspects();
        if (list.isEmpty()) return 0;
        AspectInstance a = list.entries().get(level.getRandom().nextInt(list.size()));
        int by = Math.min(4 + level.getRandom().nextInt(16), a.amount());
        if (perm) {
            setBase(transmitter, list.reduce(a.aspect(), by));
        } else {
            transmitter.drain(a.aspect(), by);
        }
        return perm ? 25 : 6;
    }

    private int zap(ServerLevel level) {
        BlockPos at = side(level.getRandom());
        List<Player> players = level.getEntitiesOfClass(Player.class, new AABB(at.getX() - 5, at.getY() - 6, at.getZ() - 5,
                at.getX() + 5, at.getY() + 4, at.getZ() + 5));
        if (players.isEmpty()) return 0;
        Player target = players.get(level.getRandom().nextInt(players.size()));
        Vec3 from = Vec3.atCenterOf(at.below());
        Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0);
        for (int i = 0; i <= 8; i++) {
            Vec3 p = from.lerp(to, i / 8.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.0);
        }
        target.hurt(level.damageSources().magic(), 4 + level.getRandom().nextInt(4));
        return 5;
    }

    private int wisp(ServerLevel level) {
        BlockPos at = side(level.getRandom());
        WispEntity wisp = TTEntities.WISP.get().create(level);
        if (wisp == null) return 0;
        List<Holder.Reference<IAspect>> all = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).listElements().toList();
        if (!all.isEmpty()) wisp.setAspect(all.get(level.getRandom().nextInt(all.size())).key().location());
        wisp.moveTo(at.getX() + 0.5, at.getY() - 0.5, at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(wisp);
        return 9;
    }

    private int fluxNode(ServerLevel level) {
        BlockPos at = side(level.getRandom());
        BlockPos p = at.below().relative(Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom()));
        if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, TTBlocks.FLUX_GOO.get().defaultBlockState(), 3);
        return 5;
    }

    private int fluxTransmission(ServerLevel level) {
        BlockPos p = side(level.getRandom()).above(2);
        if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, TTBlocks.FLUX_GAS.get().defaultBlockState(), 3);
        return 3;
    }

    private int explodeTransmitter(ServerLevel level) {
        if (link == null) return instability;
        BlockPos node = link.below();
        level.removeBlock(node, false);
        level.explode(null, node.getX() + 0.5, node.getY() + 0.5, node.getZ() + 0.5, 2.0F, true, Level.ExplosionInteraction.BLOCK);
        return instability;
    }

    private void beam(ServerLevel level, BlockPos to, BlockPos from) {
        Vec3 a = Vec3.atCenterOf(from).add(0, 0.25, 0);  // the lamp core, 12 px up
        Vec3 b = Vec3.atCenterOf(to).add(0, 0.25, 0);
        int n = Math.clamp((int) (a.distanceTo(b) * 2), 2, 64);
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.lerp(b, i / (double) n);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        if (link != null) out.putLong("link", link.asLong());
        out.putInt("instability", instability);
    }

    @Override
    protected void loadAdditional(CompoundTag in, HolderLookup.Provider registries) {
        super.loadAdditional(in, registries);
        link = in.contains("link") ? BlockPos.of(in.getLong("link")) : null;
        instability = in.getInt("instability");
    }
}
