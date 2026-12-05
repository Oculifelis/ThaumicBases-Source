package com.thaumaturgicbases.revolver;

import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultist;
import com.leclowndu93150.thaumaturge.content.entity.EntityCultistPortalLesser;
import com.leclowndu93150.thaumaturge.content.entity.boss.EntityCultistPortalGreater;
import com.thaumaturgicbases.revolver.RevolverItem.Applied;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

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

    public RevolverBullet(EntityType<? extends RevolverBullet> type, Level level) {
        super(type, level);
    }

    public RevolverBullet(ServerLevel level, Player shooter, ItemStack revolver) {
        this(TBRevolver.BULLET.get(), level);
        this.revolver = revolver.copyWithCount(1);
        setOwner(shooter);
        setPos(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        RevolverUpgrade.Frame frame = RevolverItem.frame(revolver, level.registryAccess());
        life = frame.life();
        float speed = frame.speed();
        for (Applied a : RevolverItem.upgrades(revolver, level.registryAccess())) {
            speed *= (float) Math.pow(a.upgrade().speedPerLevel(), a.level());
            if (a.upgrade().noclip()) noPhysics = true;
            if (a.upgrade().pierce()) pierce = true;
        }
        shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot(), 0.0F, speed, 0.0F);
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
            if (tickCount >= life) {
                missed();
                discard();
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel server) || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (mobDamage > 0.0F) {
            target.hurtServer(server, damageSources().thrown(this, getOwner()), mobDamage);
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
        boolean hurt = target.hurtServer(server, damageSources().thrown(this, owner), damage);
        if (hurt && frame.streakDamage() > 0.0F && owner != null) STREAKS.put(owner, new Streak(target.getId(), hits + 1));
        landed |= hurt;
        if (hurt && frame.burn() > 0.0F) {
            target.igniteForSeconds(frame.burn());
            if (frame.burnRadius() > 0.0F) burnAround(server, target, owner, frame);
        }
        for (Applied a : ups) {
            a.upgrade().onHit().filter(h -> random.nextFloat() < h.chance()).ifPresent(h ->
                    BuiltInRegistries.MOB_EFFECT.get(h.effect()).ifPresent(e -> target.addEffect(new MobEffectInstance(e, h.duration(), h.amplifier()))));
            if (!target.isAlive() && owner instanceof Player player) {
                a.upgrade().knowledge().filter(k -> random.nextInt(Math.max(1, k.odds() - a.level())) == 0)
                        .ifPresent(k -> ScanningManager.addKnowledge(player, KnowledgeType.OBSERVATION, k.category(), k.amount()));
            }
        }
        if (!pierce) {
            missed();
            discard();
        }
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

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!noPhysics && !level().isClientSide()) {
            missed();
            discard();
        }
    }

    /** The shot is over. If nothing was hurt, the shooter's streak is over too. */
    private void missed() {
        if (landed || getOwner() == null) return;
        STREAKS.remove(getOwner());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        if (!revolver.isEmpty()) out.store("revolver", ItemStack.CODEC, revolver);
        out.putBoolean("pierce", pierce);
        out.putBoolean("noclip", noPhysics);
        out.putInt("life", life);
        out.putFloat("mob_damage", mobDamage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        revolver = in.read("revolver", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        pierce = in.getBooleanOr("pierce", false);
        noPhysics = in.getBooleanOr("noclip", false);
        life = in.getIntOr("life", RevolverUpgrade.Frame.STANDARD.life());
        mobDamage = in.getFloatOr("mob_damage", 0.0F);
    }
}
