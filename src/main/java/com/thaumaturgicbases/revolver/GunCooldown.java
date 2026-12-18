package com.thaumaturgicbases.revolver;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A gun's delay between shots, kept on the gun itself, so two guns of the same kind wait apart: firing one leaves the
 * other ready. {@code start} is the game time of the shot and {@code ticks} the frame's delay then.
 */
public record GunCooldown(long start, int ticks) {
    public static final Codec<GunCooldown> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("start").forGetter(GunCooldown::start),
            Codec.INT.fieldOf("ticks").forGetter(GunCooldown::ticks)).apply(i, GunCooldown::new));
    public static final StreamCodec<ByteBuf, GunCooldown> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, GunCooldown::start, ByteBufCodecs.VAR_INT, GunCooldown::ticks, GunCooldown::new);

    /** Starts the gun's delay of {@code ticks} from now; none for a delay under one tick. */
    public static void start(ItemStack stack, Level level, int ticks) {
        if (ticks > 0) stack.set(TBRevolver.GUN_COOLDOWN.get(), new GunCooldown(level.getGameTime(), ticks));
        else stack.remove(TBRevolver.GUN_COOLDOWN.get());
    }

    /** Whether the gun is still waiting out its delay. */
    public static boolean cooling(ItemStack stack, Level level) {
        return percent(stack, level.getGameTime(), 0.0F) > 0.0F;
    }

    /**
     * How much of the delay is left, 1 just after the shot down to 0 once ready. A time before the shot (the gun came
     * from another world) counts as ready.
     */
    public static float percent(ItemStack stack, long now, float partialTick) {
        GunCooldown cd = stack.get(TBRevolver.GUN_COOLDOWN.get());
        if (cd == null || cd.ticks <= 0 || now < cd.start) return 0.0F;
        float left = cd.start + cd.ticks - (now + partialTick);
        return left <= 0.0F ? 0.0F : Math.min(1.0F, left / cd.ticks);
    }

    /** Ends the delay at once. */
    public static void clear(ItemStack stack) {
        stack.remove(TBRevolver.GUN_COOLDOWN.get());
    }
}
