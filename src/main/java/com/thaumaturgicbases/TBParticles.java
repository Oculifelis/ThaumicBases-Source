package com.thaumaturgicbases;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The falling leaf particle of the four TB leaves. 26.1.2 uses vanilla {@code minecraft:tinted_leaves}, which 1.21.1 lacks:
 * when Vanilla Backport adds it back, that one is used; otherwise TB's own {@code thaumaturgicbases:falling_leaf}, a
 * leaf-coloured copy of its fall.
 */
public final class TBParticles {
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE,
            ThaumaturgicBases.MODID);

    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> FALLING_LEAF =
            PARTICLES.register("falling_leaf", () -> new ParticleType<ColorParticleOption>(false) {
                @Override
                public MapCodec<ColorParticleOption> codec() {
                    return ColorParticleOption.codec(this);
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                    return ColorParticleOption.streamCodec(this);
                }
            });

    // The Crimson Lancet's blood.
    /** A drop that swells on the blade, falls and splashes. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_DRIP = type("blood_drip");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CRIMSON_MIST = type("crimson_mist");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_BURST = type("blood_burst");
    /** A drop thrown out of a wound. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_FLECK = type("blood_fleck");
    /** Blood that spirals along the vector given as its speed. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_RETURN = type("blood_return");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HEART_WISP = type("heart_wisp");

    private static final ResourceLocation TINTED_LEAVES = ResourceLocation.withDefaultNamespace("tinted_leaves");

    private TBParticles() {
    }

    /** A falling leaf tinted {@code rgb}. */
    @SuppressWarnings("unchecked")
    public static ParticleOptions leaf(int rgb) {
        ParticleType<?> backported = BuiltInRegistries.PARTICLE_TYPE.get(TINTED_LEAVES);
        ParticleType<ColorParticleOption> type = backported != null
                ? (ParticleType<ColorParticleOption>) backported : FALLING_LEAF.get();
        return ColorParticleOption.create(type, rgb);
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> type(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
