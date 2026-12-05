package com.thaumaturgicbases.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;

/**
 * {@code thaumaturgicbases:falling_leaf}: a leaf that drifts down in a slow swirl, tinted by its option, with the fall of
 * the 26.1.2 tinted leaves particle (gravity 0.07, wind 10, swirl, scale 2, start speed 0.021, up to 300 ticks).
 */
public class FallingLeafParticle extends TextureSheetParticle {
    private static final int LIFETIME = 300;
    private static final float GRAVITY = 0.07F;
    private static final float WIND = 10.0F;
    private static final float SCALE = 2.0F;
    private static final float START_SPEED = 0.021F;

    private float spinSpeed;
    private final float spinAcceleration;
    private final float swirlPeriod;

    protected FallingLeafParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        spinSpeed = (float) Math.toRadians(random.nextBoolean() ? -30.0 : 30.0);
        spinAcceleration = (float) Math.toRadians(random.nextBoolean() ? -5.0 : 5.0);
        swirlPeriod = (float) Math.toRadians(1000.0F + random.nextFloat() * 3000.0F);
        lifetime = LIFETIME;
        gravity = GRAVITY * 1.2F * 0.0025F;
        float size = SCALE * (random.nextBoolean() ? 0.05F : 0.075F);
        quadSize = size;
        setSize(size, size);
        friction = 1.0F;
        xd = 0.0;
        zd = 0.0;
        yd = -START_SPEED;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (lifetime-- <= 0) {
            remove();
        }
        if (removed) {
            return;
        }
        float t = Math.min((LIFETIME - lifetime) / (float) LIFETIME, 1.0F);
        xd += t * Math.cos(t * swirlPeriod) * WIND * 0.0025F;
        zd += t * Math.sin(t * swirlPeriod) * WIND * 0.0025F;
        yd -= gravity;
        spinSpeed += spinAcceleration / 20.0F;
        oRoll = roll;
        roll += spinSpeed / 20.0F;
        move(xd, yd, zd);
        if (onGround || lifetime < LIFETIME - 1 && (xd == 0.0 || zd == 0.0)) {
            remove();
        }
        if (!removed) {
            xd *= friction;
            yd *= friction;
            zd *= friction;
        }
    }

    /** Takes the leaf colour from the option. */
    public record Provider(SpriteSet sprites) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption option, ClientLevel level, double x, double y, double z,
                                       double xs, double ys, double zs) {
            FallingLeafParticle leaf = new FallingLeafParticle(level, x, y, z, sprites);
            leaf.setColor(option.getRed(), option.getGreen(), option.getBlue());
            return leaf;
        }
    }
}
