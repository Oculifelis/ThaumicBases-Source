package com.thaumaturgicbases;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Crimson Lancet's blood. */
public final class TBParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ThaumaturgicBases.MODID);

    /** A drop that swells on the blade, falls and splashes. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_DRIP = type("blood_drip");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CRIMSON_MIST = type("crimson_mist");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_BURST = type("blood_burst");
    /** A drop thrown out of a wound. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_FLECK = type("blood_fleck");
    /** Blood that spirals along the vector given as its speed. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_RETURN = type("blood_return");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HEART_WISP = type("heart_wisp");

    private TBParticles() {
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> type(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
