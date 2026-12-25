package com.thaumaturgicbases.revolver;

import net.minecraft.nbt.CompoundTag;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultist;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultistPortalLesser;
import com.leclowndu93150.thaumaturge.content.entity.boss.EntityCultistPortalGreater;
import com.thaumaturgicbases.revolver.RevolverItem.Applied;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * TB EntityRevolverBullet: a fast, weightless shot (three times an arrow's speed, Speed adds 9% a level) dealing 14
 * before upgrades and gone after 200 ticks; a fitted frame sets its own numbers. Primal bullets pass through blocks,
 * Piercing ones go on through what they hit.
 * The upgrades are read from a copy of the revolver taken when it fired. A mob's bullet deals the damage it is given.
 */
public class RevolverBullet extends ThrowableProjectile {
    private ItemStack revolver = ItemStack.EMPTY;
    /** The shooter's hits in a row on one target, with a frame that counts them. */
    private record Streak(int target, int hits) {
    }

    private static final Map<Entity, Streak> STREAKS = new WeakHashMap<>();

    private boolean pierce;
    private boolean landed;
    private float mobDamage;
    private int life = RevolverUpgrade.Frame.STANDARD.life();
    /** A shot made by another (a bounce or a split): it neither bounces, passes through blocks nor splits. */
    private boolean child;
    /** Blocks this shot may still pass through (Hollow), and whether it has split yet. */
    private int hollowLeft;
    private boolean split;
    /** An entity this shot flies through: the one a bounce came off. */
    private int skip = -1;
    /** Warp Hunger's damage multiplier for this shot. */
    private float boost = 1.0F;
    /** The awakened revolver's mode when it fired (0 Titan, 1 Tunnel, 2 Storm), or -1 for any other gun. */
    private int mode = -1;
    /** Blocks this shot may still bore through (Tunnel). */
    private int tunnelLeft;
    /** The primal an Alchemium reload gave this shot, or null: what the shot does on a hit. */
    private ResourceLocation primal;
    /** Arc Frame: whether this shot was paid for in RF and arcs on from its hit. */
    private boolean arced;
    /** Another mod's changes to this shot, taken from the gun and shooter when it fired. */
    private GunHooks.ShotMods mods = GunHooks.ShotMods.NONE;
    /** More targets this shot goes through (from {@link #mods}). */
    private int pierceLeft;

    public RevolverBullet(EntityType<? extends RevolverBullet> type, Level level) {
        super(type, level);
    }

    public RevolverBullet(ServerLevel level, Player shooter, ItemStack revolver) {
        this(TBRevolver.BULLET.get(), level);
        float speed = arm(level, shooter, revolver);
        setPos(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot(), 0.0F, speed, Math.max(0.0F, mods.spread()));
    }

    /** The shot again from {@code from} along {@code way}: an Echo shadow's, or a bounce or split ({@code child}) one. */
    public RevolverBullet(ServerLevel level, Entity shooter, ItemStack revolver, Vec3 from, Vec3 way, boolean child, int skip) {
        this(TBRevolver.BULLET.get(), level);
        float speed = arm(level, shooter, revolver);
        this.child = child;
        this.skip = skip;
        if (child) {
            hollowLeft = 0;
            tunnelLeft = 0;
        }
        setPos(from);
        shoot(way.x, way.y, way.z, speed, 0.0F);
    }

    /** Takes the gun's numbers for this shot and gives back its speed. */
    private float arm(ServerLevel level, Entity shooter, ItemStack revolver) {
        this.revolver = revolver.copyWithCount(1);
        setOwner(shooter);
        RevolverUpgrade.Frame frame = RevolverItem.frame(revolver, level.registryAccess());
        life = frame.life();
        hollowLeft = frame.special().hollow().map(RevolverUpgrade.Hollow::blocks).orElse(0);
        Integer awake = revolver.get(TBRevolver.AWAKENED_MODE.get());
        mode = awake != null && frame.special().awakened().isPresent() ? awake : -1;
        tunnelLeft = mode == TUNNEL ? frame.special().awakened().get().tunnel().blocks() : 0;
        primal = frame.special().alchemy().isPresent() && revolver.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0
                ? revolver.get(TBRevolver.ALCHEMY_PRIMAL.get()) : null;
        mods = GunHooks.shotMods(revolver, shooter);
        pierceLeft = Math.max(0, mods.pierce());
        float speed = frame.speed() * Math.max(0.05F, mods.speed());
        for (Applied a : RevolverItem.upgrades(revolver, level.registryAccess())) {
            speed *= (float) Math.pow(a.upgrade().speedPerLevel(), a.level());
            if (a.upgrade().noclip()) noPhysics = true;
            if (a.upgrade().pierce()) pierce = true;
        }
        return speed;
    }

    public static final int TITAN = 0;
    public static final int TUNNEL = 1;
    public static final int STORM = 2;
    /** The trail colour of each awakened mode. */
    private static final int[] GLOW = {0xE04030, 0xF0A020, 0x40D0F0};

    /** Multiplies this shot's damage (Warp Hunger). */
    public void boost(float multiplier) {
        boost *= multiplier;
    }

    public float boost() {
        return boost;
    }

    /** Arc Frame: the shot's hit arcs on, with the frame's arc numbers. */
    public void arc() {
        arced = true;
    }

    public boolean arced() {
        return arced;
    }

    /** The awakened revolver's mode this shot carries, or -1. */
    public int mode() {
        return mode;
    }

    /** A mob's shot from {@code from} at {@code mark}, with no upgrades. */
    public RevolverBullet(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 mark, float damage) {
        this(TBRevolver.BULLET.get(), level);
        mobDamage = damage;
        setOwner(shooter);
        setPos(from);
        Vec3 way = mark.subtract(from);
        shoot(way.x, way.y, way.z, RevolverUpgrade.Frame.STANDARD.speed(), 0.0F);
    }

    /** A cultist's bullet goes past its own side. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity.getId() == skip || entity instanceof PartEntity<?> part && part.getParent().getId() == skip) return false;
        if (getOwner() instanceof EntityCultist && (entity instanceof EntityCultist || entity instanceof EntityCultistPortalLesser
                || entity instanceof EntityCultistPortalGreater)) return false;
        return super.canHitEntity(entity);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            Vec3 m = getDeltaMovement();
            server.sendParticles(ParticleTypes.CRIT, getX() - m.x / 2, getY() - m.y / 2, getZ() - m.z / 2, 1, 0, 0, 0, 0);
            if (mode >= 0) server.sendParticles(new DustParticleOptions(Vec3.fromRGB24(GLOW[mode]).toVector3f(), 1.2F), getX() - m.x / 2, getY() - m.y / 2,
                    getZ() - m.z / 2, 2, 0.05, 0.05, 0.05, 0);
            if (tickCount >= life) {
                missed();
                discard();
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel server)) return;
        // A many-part creature (the Ender Dragon) is hit on its part; what the hit does is worked out on the whole of it.
        Entity struck = hit.getEntity();
        LivingEntity target = living(struck);
        if (target == null) {
            hitObject(server, struck);
            return;
        }
        if (mobDamage > 0.0F) {
            boolean hurt = struck.hurt(damageSources().thrown(this, getOwner()), mobDamage);
            discard();
            return;
        }
        List<Applied> ups = RevolverItem.upgrades(revolver, server.registryAccess());
        RevolverUpgrade.Frame frame = RevolverItem.frame(revolver, server.registryAccess());
        boolean execute = frame.executeBelow() > 0.0F && target.getHealth() < target.getMaxHealth() * frame.executeBelow();
        float damage = execute ? frame.executeDamage() : frame.damage();
        Entity owner = getOwner();
        Streak last = frame.streakDamage() > 0.0F && owner != null ? STREAKS.get(owner) : null;
        int hits = last != null && last.target == target.getId() ? last.hits : 0;
        if (hits > 0) damage = Math.max(damage, Math.min(frame.streakMax(), damage + frame.streakDamage() * hits));
        for (Applied a : ups) damage = a.upgrade().damage(target, damage, a.level());
        for (Applied a : ups) damage *= a.upgrade().finalMultiplier();
        damage *= boost;
        damage *= Math.max(0.0F, mods.damage());
        var alchemy = primalEffect(frame);
        if (alchemy.isPresent() && target.getArmorValue() > 0) damage *= alchemy.get().armoredDamageMultiplier();
        DamageSource source = damageSources().thrown(this, owner);
        if (mode == TITAN) {
            ResourceLocation kind = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
            if (kind.equals(revolver.get(TBRevolver.TITAN_FAMILY.get()))) {
                // Titan: the kind of mob hit last time takes it through its armour, and never less than a share of its health.
                source = damageSources().indirectMagic(this, owner);
                damage = Math.max(damage, target.getMaxHealth() * frame.special().awakened().get().titan().minHealth());
            }
            revolver.set(TBRevolver.TITAN_FAMILY.get(), kind);
            ItemStack gun = heldGun(owner);
            if (!gun.isEmpty()) gun.set(TBRevolver.TITAN_FAMILY.get(), kind);
        }
        boolean hurt = struck.hurt(source, damage);
        if (hurt && frame.streakDamage() > 0.0F && owner != null) STREAKS.put(owner, new Streak(target.getId(), hits + 1));
        landed |= hurt;
        if (hurt && frame.burn() > 0.0F) {
            target.igniteForSeconds(frame.burn());
            if (frame.burnRadius() > 0.0F) burnAround(server, target, owner, frame);
        }
        if (hurt) outsideHit(target);
        if (hurt) {
            RevolverUpgrade.Special special = frame.special();
            special.crack().ifPresent(c -> crack(target, c));
            alchemy.ifPresent(p -> primalHit(target, p));
            special.cloud().ifPresent(c -> cloud(server, target, owner, c));
            if (!child) special.bounce().ifPresent(b -> bounce(server, target, owner, b));
            if (mode == STORM && !child) storm(server, target, owner, special.awakened().get().storm(), damage);
            java.util.Optional<RevolverUpgrade.Arc> arc = arced && !child ? special.rf().flatMap(RevolverUpgrade.Rf::arc) : java.util.Optional.empty();
            if (arc.isPresent()) storm(server, target, owner, arc.get().storm(), damage);
            if (!target.isAlive()) special.refund().ifPresent(r -> {
                ItemStack gun = heldGun(owner);
                if (!gun.isEmpty()) RevolverItem.refund(gun, r.aversio(), server.registryAccess());
            });
        }
        for (Applied a : ups) {
            a.upgrade().onHit().filter(h -> random.nextFloat() < h.chance()).ifPresent(h ->
                    BuiltInRegistries.MOB_EFFECT.getHolder(h.effect()).ifPresent(e -> target.addEffect(new MobEffectInstance(e, h.duration(), h.amplifier()))));
            if (!target.isAlive() && owner instanceof Player player) {
                a.upgrade().knowledge().filter(k -> random.nextInt(Math.max(1, k.odds() - a.level())) == 0)
                        .ifPresent(k -> ScanningManager.addKnowledge(player, KnowledgeType.OBSERVATION, k.category(), k.amount()));
            }
        }
        if (!pierce) {
            if (pierceLeft > 0) {
                pierceLeft--;
                skip = target.getId();
            } else {
                missed();
                discard();
            }
        }
    }

    /** The creature an entity is, or is a part of, or null. */
    private static @Nullable LivingEntity living(Entity entity) {
        if (entity instanceof LivingEntity self) return self;
        return entity instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity whole ? whole : null;
    }

    /**
     * A hit on something that is no creature, such as an end crystal: plain damage, with none of the effects on creatures.
     * The shot flies on through what it cannot hurt, and through pictures, item frames, boats and minecarts.
     */
    private void hitObject(ServerLevel server, Entity struck) {
        if (struck instanceof BlockAttachedEntity || struck instanceof VehicleEntity) return;
        float damage = mobDamage;
        if (damage <= 0.0F) {
            damage = RevolverItem.frame(revolver, server.registryAccess()).damage() * boost * Math.max(0.0F, mods.damage());
            for (Applied a : RevolverItem.upgrades(revolver, server.registryAccess())) damage *= a.upgrade().finalMultiplier();
        }
        if (!struck.hurt(damageSources().thrown(this, getOwner()), damage)) return;
        landed = true;
        if (pierce) return;
        if (pierceLeft > 0) {
            pierceLeft--;
            skip = struck.getId();
        } else {
            discard();
        }
    }

    /** What another mod's parts add to a hit: knockback, fire, freezing and poison. */
    private void outsideHit(LivingEntity target) {
        Vec3 way = getDeltaMovement().multiply(1.0, 0.0, 1.0);
        if (mods.knockback() > 0.0F && way.lengthSqr() > 1.0E-7) {
            Vec3 n = way.normalize();
            target.knockback(mods.knockback(), -n.x, -n.z);
            target.hurtMarked = true;
        }
        if (mods.fireTicks() > 0) target.igniteForTicks(mods.fireTicks());
        if (mods.freezeTicks() > 0 && target.canFreeze())
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + mods.freezeTicks()));
        if (mods.poisonTicks() > 0)
            target.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, mods.poisonTicks(), Math.max(0, mods.poisonAmplifier())));
    }

    public GunHooks.ShotMods mods() {
        return mods;
    }

    /** Sets alight what stands near the target, leaving out the shooter and anything on their side. */
    private static void burnAround(ServerLevel server, LivingEntity target, Entity owner, RevolverUpgrade.Frame frame) {
        float radius = frame.burnRadius();
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius))) {
            if (e == target || e == owner || e.distanceToSqr(target) > radius * radius || owner != null && e.isAlliedTo(owner)) continue;
            if (e instanceof Player p && owner instanceof Player shooter && !shooter.canHarmPlayer(p)) continue;
            e.igniteForSeconds(frame.burn());
        }
    }

    /** What this shot's primal does on a hit (Alchemium), empty for any other shot. */
    private java.util.Optional<RevolverUpgrade.PrimalEffect> primalEffect(RevolverUpgrade.Frame frame) {
        if (primal == null) return java.util.Optional.empty();
        return frame.special().alchemy().map(a -> a.effects().get(primal));
    }

    /** Alchemium: the shot's primal burns, pushes, lifts, slows or cracks what it hit. */
    private void primalHit(LivingEntity target, RevolverUpgrade.PrimalEffect p) {
        if (p.fireSeconds() > 0.0F) target.igniteForSeconds(p.fireSeconds());
        double resist = Math.max(0.0, 1.0 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
        Vec3 way = getDeltaMovement().multiply(1.0, 0.0, 1.0);
        if (p.knockback() > 0.0F && way.lengthSqr() > 1.0E-7) {
            target.push(way.normalize().scale(p.knockback() * resist));
            target.hurtMarked = true;
        }
        if (p.lift() > 0.0F) {
            target.push(0.0, p.lift() * resist, 0.0);
            target.hurtMarked = true;
        }
        p.effect().ifPresent(e -> BuiltInRegistries.MOB_EFFECT.getHolder(e.effect())
                .ifPresent(h -> target.addEffect(new MobEffectInstance(h, e.duration(), e.amplifier()))));
        p.crack().ifPresent(c -> crack(target, c));
    }

    /** Bismuth: one more level of the effect, up to the most, and the time starts over. */
    private static void crack(LivingEntity target, RevolverUpgrade.Crack crack) {
        BuiltInRegistries.MOB_EFFECT.getHolder(crack.effect()).ifPresent(e -> {
            MobEffectInstance now = target.getEffect(e);
            int level = now == null ? 0 : Math.min(now.getAmplifier() + 1, crack.maxStacks() - 1);
            target.addEffect(new MobEffectInstance(e, crack.duration(), level));
        });
    }

    /** Taint Crystal: a short cloud of the effect where the target stands. */
    private static void cloud(ServerLevel server, LivingEntity target, Entity owner, RevolverUpgrade.Cloud spec) {
        BuiltInRegistries.MOB_EFFECT.getHolder(spec.effect()).ifPresent(e -> {
            AreaEffectCloud cloud = new AreaEffectCloud(server, target.getX(), target.getY(), target.getZ());
            if (owner instanceof LivingEntity living) cloud.setOwner(living);
            cloud.setRadius(spec.radius());
            cloud.setDuration(spec.duration());
            cloud.setRadiusPerTick(-spec.radius() / spec.duration() / 2.0F);
            cloud.setWaitTime(0);
            cloud.addEffect(new MobEffectInstance(e, spec.effectDuration(), spec.amplifier()));
            server.addFreshEntity(cloud);
        });
    }

    /** Mirror: the shot goes on from the target to the nearest other enemies in sight. */
    private void bounce(ServerLevel server, LivingEntity target, Entity owner, RevolverUpgrade.Bounce spec) {
        float range = spec.range();
        Vec3 from = target.getBoundingBox().getCenter();
        List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(range), e -> e != target
                && e != owner && e.isAlive() && e.distanceToSqr(target) <= range * range && foe(e, owner) && target.hasLineOfSight(e));
        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(target)));
        for (LivingEntity next : near.subList(0, Math.min(spec.count(), near.size()))) {
            Vec3 way = next.getBoundingBox().getCenter().subtract(from);
            server.addFreshEntity(new RevolverBullet(server, owner, revolver, from, way, true, target.getId()));
        }
    }

    /** The gun this shot came from, in its shooter's hands now, or empty when it is no longer held. */
    private ItemStack heldGun(Entity owner) {
        if (!(owner instanceof Player player)) return ItemStack.EMPTY;
        for (ItemStack held : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (!held.isEmpty() && held.is(revolver.getItem())) return held;
        }
        return ItemStack.EMPTY;
    }

    /** Storm: the hit arcs on to the nearest other enemies in sight, for a share of the shot's damage. */
    private void storm(ServerLevel server, LivingEntity target, Entity owner, RevolverUpgrade.Storm spec, float damage) {
        float range = spec.range();
        Vec3 from = target.getBoundingBox().getCenter();
        List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(range), e -> e != target
                && e != owner && e.isAlive() && e.distanceToSqr(target) <= range * range && foe(e, owner) && target.hasLineOfSight(e));
        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(target)));
        for (LivingEntity next : near.subList(0, Math.min(spec.count(), near.size()))) {
            Vec3 to = next.getBoundingBox().getCenter();
            Vec3 step = to.subtract(from);
            for (int i = 1; i < 8; i++) {
                Vec3 p = from.add(step.scale(i / 8.0));
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
            }
            next.hurt(damageSources().thrown(this, owner), damage * spec.damage());
        }
    }

    /** Tunnel: breaks the block the shot hit, as its shooter would. Gives back whether it went. */
    private boolean bore(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(server, pos) < 0.0F || state.getBlock() instanceof GameMasterBlock) return false;
        if (!(getOwner() instanceof ServerPlayer player)) return false;
        GameType type = player.gameMode.getGameModeForPlayer();
        if (!server.mayInteract(player, pos) || player.blockActionRestricted(server, pos, type) || CommonHooks.fireBlockBreak(server, type, player, pos, state).isCanceled()) {
            return false;
        }
        return server.destroyBlock(pos, true, player);
    }

    /** Whether a bounce may pick this one: a monster, or a mob after the shooter, not on the shooter's side. */
    private static boolean foe(LivingEntity e, Entity owner) {
        if (owner != null && e.isAlliedTo(owner)) return false;
        return e instanceof Enemy || owner != null && e instanceof Mob mob && mob.getTarget() == owner;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!noPhysics && !level().isClientSide()) {
            if (hollowLeft > 0 && !child && level() instanceof ServerLevel server && passThrough(server, hit)) return;
            if (tunnelLeft > 0 && level() instanceof ServerLevel server && bore(server, hit.getBlockPos())) {
                tunnelLeft--;
                // The tick still adds the full step after a hit; start it from the bored block's face so no block is skipped.
                setPos(hit.getLocation().subtract(getDeltaMovement()));
                return;
            }
            missed();
            discard();
        }
    }

    /**
     * Hollow: walks the shot on through the wall. If it comes out into open air within the blocks it has left, it carries
     * on from there and, the first time, splits. Otherwise it stops in the wall.
     */
    private boolean passThrough(ServerLevel server, BlockHitResult hit) {
        Vec3 way = getDeltaMovement().normalize();
        if (way.lengthSqr() < 1.0E-6) return false;
        Vec3 at = hit.getLocation();
        BlockPos last = null;
        int solid = 0;
        double reach = (hollowLeft + 1) * 1.75;
        for (double t = 0.02; t <= reach; t += 0.05) {
            Vec3 p = at.add(way.scale(t));
            BlockPos pos = BlockPos.containing(p);
            boolean blocked = !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty();
            if (blocked) {
                if (!pos.equals(last)) {
                    if (++solid > hollowLeft) return false;
                    last = pos;
                }
                continue;
            }
            if (solid == 0) continue;
            hollowLeft -= solid;
            setPos(p);
            server.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 6, 0.1, 0.1, 0.1, 0.01);
            RevolverUpgrade.Frame frame = RevolverItem.frame(revolver, server.registryAccess());
            frame.special().hollow().filter(h -> h.split() > 1 && !split).ifPresent(h -> splitAt(server, p, getDeltaMovement(), h));
            return true;
        }
        return false;
    }

    /** Hollow: the shot that came out of the wall goes on, with the rest fanned out beside it. */
    private void splitAt(ServerLevel server, Vec3 at, Vec3 way, RevolverUpgrade.Hollow hollow) {
        split = true;
        for (int i = 1; i < hollow.split(); i++) {
            int side = (i + 1) / 2 * (i % 2 == 1 ? 1 : -1);
            Vec3 turned = way.yRot((float) Math.toRadians(hollow.spread() * side));
            server.addFreshEntity(new RevolverBullet(server, getOwner(), revolver, at, turned, true, -1));
        }
    }

    /** The shot is over. If nothing was hurt, the shooter's streak is over too. */
    private void missed() {
        if (landed || getOwner() == null) return;
        STREAKS.remove(getOwner());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag out) {
        super.addAdditionalSaveData(out);
        if (!revolver.isEmpty()) out.put("revolver", revolver.save(registryAccess()));
        out.putBoolean("pierce", pierce);
        out.putBoolean("noclip", noPhysics);
        out.putInt("life", life);
        out.putFloat("mob_damage", mobDamage);
        out.putBoolean("child", child);
        out.putInt("hollow_left", hollowLeft);
        out.putBoolean("split", split);
        out.putInt("skip", skip);
        out.putFloat("boost", boost);
        out.putInt("mode", mode);
        out.putInt("tunnel_left", tunnelLeft);
        if (primal != null) out.putString("primal", primal.toString());
        out.putBoolean("arced", arced);
        if (!mods.equals(GunHooks.ShotMods.NONE))
            GunHooks.ShotMods.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, mods).result().ifPresent(t -> out.put("shot_mods", t));
        out.putInt("pierce_left", pierceLeft);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag in) {
        super.readAdditionalSaveData(in);
        revolver = ItemStack.parseOptional(registryAccess(), in.getCompound("revolver"));
        pierce = in.getBoolean("pierce");
        noPhysics = in.getBoolean("noclip");
        life = in.contains("life") ? in.getInt("life") : RevolverUpgrade.Frame.STANDARD.life();
        mobDamage = in.getFloat("mob_damage");
        child = in.getBoolean("child");
        hollowLeft = in.getInt("hollow_left");
        split = in.getBoolean("split");
        skip = in.contains("skip") ? in.getInt("skip") : -1;
        boost = in.contains("boost") ? in.getFloat("boost") : 1.0F;
        mode = in.contains("mode") ? in.getInt("mode") : -1;
        tunnelLeft = in.getInt("tunnel_left");
        primal = in.contains("primal") ? ResourceLocation.tryParse(in.getString("primal")) : null;
        arced = in.getBoolean("arced");
        mods = in.contains("shot_mods") ? GunHooks.ShotMods.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, in.get("shot_mods")).result()
                .orElse(GunHooks.ShotMods.NONE) : GunHooks.ShotMods.NONE;
        pierceLeft = in.getInt("pierce_left");
    }
}
