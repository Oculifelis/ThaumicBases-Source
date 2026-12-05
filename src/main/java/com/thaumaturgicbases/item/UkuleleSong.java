package com.thaumaturgicbases.item;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;

/**
 * What playing one ukulele does, as the {@code thaumaturgicbases:ukulele} item data map (TB 1.8 ItemUkulele).
 * Every {@code interval} ticks of playing it takes {@code cost} centivis from the caster in the hotbar, then gives
 * {@code allies} to every player within {@code radius} blocks, {@code monsters} to every monster there, and runs
 * {@code action} {@code count} times. A note sounds every {@code note_delay} ticks.
 */
public record UkuleleSong(int interval, double radius, Map<ResourceKey<IAspect>, Integer> cost, Holder<SoundEvent> sound,
                          int noteDelay, List<TobaccoEffect.Effect> allies, List<TobaccoEffect.Effect> monsters,
                          Action action, int count, float damage) {
    public static final Codec<UkuleleSong> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 72000).fieldOf("interval").forGetter(UkuleleSong::interval),
            Codec.doubleRange(1, 64).optionalFieldOf("radius", 8.0).forGetter(UkuleleSong::radius),
            Codec.unboundedMap(ResourceKey.codec(IAspect.REGISTRY_KEY), Codec.INT).fieldOf("cost").forGetter(UkuleleSong::cost),
            SoundEvent.CODEC.fieldOf("sound").forGetter(UkuleleSong::sound),
            Codec.intRange(1, 400).optionalFieldOf("note_delay", 8).forGetter(UkuleleSong::noteDelay),
            TobaccoEffect.Effect.CODEC.listOf().optionalFieldOf("allies", List.of()).forGetter(UkuleleSong::allies),
            TobaccoEffect.Effect.CODEC.listOf().optionalFieldOf("monsters", List.of()).forGetter(UkuleleSong::monsters),
            Action.CODEC.optionalFieldOf("action", Action.NONE).forGetter(UkuleleSong::action),
            Codec.intRange(0, 64).optionalFieldOf("count", 1).forGetter(UkuleleSong::count),
            Codec.FLOAT.optionalFieldOf("damage", 0.0F).forGetter(UkuleleSong::damage)
    ).apply(i, UkuleleSong::new));

    /** Extra work a pulse does beyond potion effects. */
    public enum Action implements StringRepresentable {
        /** Nothing more. */
        NONE,
        /** Strikes {@code count} monsters with {@code damage} lightning damage. */
        ZAP,
        /** Bone-meals {@code count} random plants. */
        GROW,
        /** Puts {@code count} grown animals in love. */
        BREED;

        public static final Codec<Action> CODEC = StringRepresentable.fromEnum(Action::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
