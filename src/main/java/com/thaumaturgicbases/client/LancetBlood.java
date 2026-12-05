package com.thaumaturgicbases.client;

import com.thaumaturgicbases.TBParticles;
import com.thaumaturgicbases.TBTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Blood drips and red mist rises off a Crimson Lancet someone nearby is holding. */
final class LancetBlood {
    private static final double RANGE = 24;

    private LancetBlood() {
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (Player p : mc.level.players()) {
            if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            boolean first = p == mc.player && mc.options.getCameraType().isFirstPerson();
            if (p.getMainHandItem().is(TBTools.CRIMSON_LANCET.get())) blade(mc.level, p, p.getMainArm(), first);
            if (p.getOffhandItem().is(TBTools.CRIMSON_LANCET.get())) blade(mc.level, p, p.getMainArm().getOpposite(), first);
        }
    }

    private static void blade(ClientLevel level, Player who, HumanoidArm arm, boolean first) {
        RandomSource r = level.getRandom();
        if (r.nextInt(3) == 0) add(level, TBParticles.CRIMSON_MIST.get(), point(who, arm, first, r, 0.22));
        if (r.nextInt(14) == 0) add(level, TBParticles.BLOOD_DRIP.get(), point(who, arm, first, r, 0.08));
    }

    private static void add(ClientLevel level, ParticleOptions type, Vec3 p) {
        level.addParticle(type, p.x, p.y, p.z, 0, 0, 0);
    }

    /** Somewhere on the blade, which stands up beside the view in first person and lies forward from the hand in third. */
    private static Vec3 point(Player who, HumanoidArm arm, boolean first, RandomSource r, double spread) {
        double hand = arm == HumanoidArm.RIGHT ? 1 : -1;
        double t = r.nextDouble(), off = (r.nextDouble() - 0.5) * 2 * spread;
        if (first) {
            Vec3 look = who.getLookAngle(), up = who.getUpVector(1.0F), right = look.cross(up);
            return who.getEyePosition().add(look.scale(1.4)).add(right.scale(hand * (0.95 - t * 0.15) + off)).add(up.scale(-0.45 + t));
        }
        Vec3 fwd = Vec3.directionFromRotation(0, who.yBodyRot);
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        double s = who.getScale();
        return who.position().add(fwd.scale((0.5 + t * 0.95) * s)).add(right.scale((hand * 0.37 + (r.nextDouble() - 0.5) * 0.1) * s))
                .add(0, (0.75 + off - (who.isCrouching() ? 0.15 : 0)) * s, 0);
    }
}
