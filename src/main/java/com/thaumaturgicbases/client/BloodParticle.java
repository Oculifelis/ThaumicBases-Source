package com.thaumaturgicbases.client;

import com.thaumaturgicbases.TBParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The Crimson Lancet's particles. Each kind moves and picks its sprite in its own {@link #step}. */
abstract class BloodParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final int count;
    private final boolean glows;
    /** Ticks it waits, unseen, before it starts. */
    protected int delay;

    protected BloodParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, int count, boolean glows, int lifetime, float size) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.count = count;
        this.glows = glows;
        this.lifetime = lifetime;
        this.quadSize = size;
        this.gravity = 0.0F;
        this.friction = 1.0F;
        this.hasPhysics = false;
        setSize(0.05F, 0.05F);
        sprite(0);
    }

    static void providers(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(TBParticles.BLOOD_DRIP.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Drip(l, x, y, z, s));
        e.registerSpriteSet(TBParticles.CRIMSON_MIST.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Mist(l, x, y, z, s));
        e.registerSpriteSet(TBParticles.BLOOD_BURST.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Burst(l, x, y, z, s));
        e.registerSpriteSet(TBParticles.BLOOD_FLECK.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Fleck(l, x, y, z, vx, vy, vz, s));
        e.registerSpriteSet(TBParticles.BLOOD_RETURN.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Return(l, x, y, z, vx, vy, vz, s));
        e.registerSpriteSet(TBParticles.HEART_WISP.get(), s -> (t, l, x, y, z, vx, vy, vz) -> new Heart(l, x, y, z, s));
    }

    @Override
    public void tick() {
        if (delay > 0) {
            delay--;
            xo = x;
            yo = y;
            zo = z;
            return;
        }
        step();
    }

    /** One tick once the delay is over. */
    protected void step() {
        super.tick();
    }

    /** Sprite {@code i} of the type's list. */
    protected final void sprite(int i) {
        setSprite(sprites.get(Math.min(i, count - 1), Math.max(1, count - 1)));
    }

    protected final float progress() {
        return Math.min(1.0F, (float) age / lifetime);
    }

    @Override
    public float getQuadSize(float partial) {
        return delay > 0 ? 0.0F : super.getQuadSize(partial);
    }

    @Override
    protected int getLightColor(float partial) {
        return glows ? LightTexture.FULL_BRIGHT : super.getLightColor(partial);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Swells on the blade, falls, then lies splashed for a moment. */
    private static final class Drip extends BloodParticle {
        private static final int HANG = 9, SPLASH = 6;
        private boolean landed;

        Drip(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, sprites, 3, false, 60, 0.02F);
            this.friction = 0.98F;
        }

        @Override
        protected void step() {
            if (age < HANG) quadSize = 0.02F + 0.03F * age / HANG;
            if (age == HANG) {
                sprite(1);
                gravity = 0.7F;
                hasPhysics = true;
            }
            super.step();
            if (onGround && !landed) {
                landed = true;
                sprite(2);
                quadSize = 0.07F;
                lifetime = age + SPLASH;
            }
        }
    }

    private static final class Mist extends BloodParticle {
        private final float phase;

        Mist(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, sprites, 4, true, 18 + level.getRandom().nextInt(8), 0.06F);
            this.phase = random.nextFloat() * 6.28F;
            this.yd = 0.015 + random.nextDouble() * 0.01;
        }

        @Override
        protected void step() {
            float p = progress();
            xd = Math.cos(phase + p * 6.28F) * 0.006;
            zd = Math.sin(phase + p * 6.28F) * 0.006;
            alpha = 1.0F - p * 0.5F;
            sprite((int) (p * 4));
            super.step();
        }
    }

    private static final class Burst extends BloodParticle {
        Burst(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, sprites, 4, true, 8, 0.45F);
        }

        @Override
        protected void step() {
            super.step();
            sprite((int) (progress() * 4));
        }
    }

    private static final class Fleck extends BloodParticle {
        Fleck(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, sprites, 2, false, 14 + level.getRandom().nextInt(6), level.getRandom().nextInt(3) == 0 ? 0.07F : 0.045F);
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.gravity = 0.8F;
            this.friction = 0.96F;
            this.hasPhysics = true;
        }

        @Override
        protected void step() {
            float p = progress();
            sprite(p < 0.6F ? 0 : 1);
            alpha = 1.0F - p * 0.6F;
            super.step();
        }
    }

    /** Circles its way from the wound into whoever stood at the end of the vector. */
    private static final class Return extends BloodParticle {
        private final Vec3 from, to, side, up;
        private final LivingEntity holder;
        private final float phase;

        Return(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z, sprites, 2, true, 16, 0.06F);
            Vec3 along = new Vec3(dx, dy, dz);
            this.from = new Vec3(x, y, z);
            this.to = from.add(along);
            this.delay = random.nextInt(8);
            this.phase = random.nextFloat() * 6.28F;
            this.holder = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(to, 0.4, 0.4, 0.4)).stream().findFirst().orElse(null);
            Vec3 flat = new Vec3(-dz, 0, dx);
            this.side = flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
            Vec3 other = along.cross(side);
            this.up = other.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : other.normalize();
            sprite(random.nextInt(2));
        }

        @Override
        protected void step() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            double q = progress();
            Vec3 end = holder != null && holder.isAlive() ? holder.position().add(0, holder.getBbHeight() * 0.6, 0) : to;
            double a = q * 9 + phase, r = 0.55 * Math.sin(q * Math.PI) * (1 - q * 0.4);
            Vec3 at = from.lerp(end, q).add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
            setPos(at.x, at.y, at.z);
        }
    }

    /** Rises once the blood has come in. */
    private static final class Heart extends BloodParticle {
        Heart(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, sprites, 3, true, 18, 0.13F);
            this.delay = 17;
            this.yd = 0.035;
        }

        @Override
        protected void step() {
            float p = progress();
            sprite((int) (p * 3));
            alpha = 1.0F - p * 0.3F;
            super.step();
        }
    }
}
