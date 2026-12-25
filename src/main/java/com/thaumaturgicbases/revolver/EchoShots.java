package com.thaumaturgicbases.revolver;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Echo frame: each shot leaves a shadow where its shooter stood, which fires the same shot again a moment later along
 * the same line. The shadow's shot costs nothing and does not echo again. Shadows are not saved; a restart drops them.
 */
public final class EchoShots {
    private record Shadow(ServerLevel level, UUID owner, ItemStack revolver, Vec3 from, Vec3 way, long at) {
    }

    private static final List<Shadow> WAITING = new ArrayList<>();

    private EchoShots() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EchoShots::tick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> WAITING.clear());
    }

    static void queue(ServerLevel level, Player shooter, ItemStack revolver, int delay) {
        Vec3 from = new Vec3(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        WAITING.add(new Shadow(level, shooter.getUUID(), revolver.copyWithCount(1), from,
                Vec3.directionFromRotation(shooter.getXRot(), shooter.getYRot()), level.getGameTime() + delay));
    }

    private static void tick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) return;
        for (Iterator<Shadow> it = WAITING.iterator(); it.hasNext(); ) {
            Shadow s = it.next();
            long now = s.level.getGameTime();
            Vec3 p = s.from;
            if (now < s.at) {
                if (now % 3 == 0) s.level.sendParticles(ParticleTypes.SMOKE, p.x, p.y - 0.8, p.z, 3, 0.15, 0.5, 0.15, 0.0);
                continue;
            }
            it.remove();
            if (!(s.level.getEntity(s.owner) instanceof Player owner) || !owner.isAlive()) continue;
            s.level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y - 0.6, p.z, 8, 0.2, 0.5, 0.2, 0.01);
            s.level.addFreshEntity(new RevolverBullet(s.level, owner, s.revolver, p, s.way, false, -1));
            s.level.playSound(null, p.x, p.y, p.z, TBRevolver.SHOT.get(), SoundSource.PLAYERS, 0.6F, 0.7F);
        }
    }
}
