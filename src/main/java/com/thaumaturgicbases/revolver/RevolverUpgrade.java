package com.thaumaturgicbases.revolver;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.Tags;

/**
 * One revolver upgrade (TB RevolverUpgrade), loaded from {@code data/<ns>/thaumaturgicbases/revolver_upgrade/<id>.json}.
 * Upgrades that conflicted in TB share a {@code slot}: the revolver holds one upgrade per slot. A bullet's damage
 * starts at the fitted frame's (TB's 14 on the standard one); each upgrade multiplies it by {@code match_multiplier * match_per_level^level} when its
 * {@code match} fits the target, else by {@code else_multiplier * else_per_level^level}; {@code final_multiplier}
 * applies last (TB's modifyDamage_end).
 */
public record RevolverUpgrade(String slot, int maxLevel, Optional<Match> match, float matchMultiplier, float matchPerLevel,
                              float elseMultiplier, float elsePerLevel, float finalMultiplier, boolean pierce, boolean noclip,
                              float speedPerLevel, int extraShotsPerLevel, Optional<Reload> reload, Optional<OnHit> onHit,
                              Optional<Knowledge> knowledge, Gun gun) {
    public static final ResourceKey<Registry<RevolverUpgrade>> REGISTRY_KEY = ResourceKey.createRegistryKey(ThaumaturgicBases.id("revolver_upgrade"));

    /** Who an upgrade's damage bonus is for: an entity tag, players, bosses, or anything. */
    public record Match(Optional<TagKey<EntityType<?>>> tag, boolean players, boolean bosses, boolean any) {
        public static final Codec<Match> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.ENTITY_TYPE).optionalFieldOf("tag").forGetter(Match::tag),
                Codec.BOOL.optionalFieldOf("players", false).forGetter(Match::players),
                Codec.BOOL.optionalFieldOf("bosses", false).forGetter(Match::bosses),
                Codec.BOOL.optionalFieldOf("any", false).forGetter(Match::any)).apply(i, Match::new));

        public boolean test(LivingEntity e) {
            return any || players && e instanceof Player || bosses && e.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                    || tag.map(t -> e.getType().builtInRegistryHolder().is(t)).orElse(false);
        }
    }

    /** A reload that takes {@code aversio} points for {@code shots} shots, replacing the usual 1 for 2 (Primal). */
    public record Reload(int aversio, int shots) {
        public static final Codec<Reload> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("aversio").forGetter(Reload::aversio),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("shots").forGetter(Reload::shots)).apply(i, Reload::new));
    }

    /** A mob effect the bullet gives {@code chance} of the time. */
    public record OnHit(ResourceLocation effect, int duration, int amplifier, float chance) {
        public static final Codec<OnHit> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("effect").forGetter(OnHit::effect),
                Codec.INT.optionalFieldOf("duration", 200).forGetter(OnHit::duration),
                Codec.INT.optionalFieldOf("amplifier", 1).forGetter(OnHit::amplifier),
                Codec.FLOAT.optionalFieldOf("chance", 1.0F).forGetter(OnHit::chance)).apply(i, OnHit::new));
    }

    /** On a kill, one chance in {@code max(1, odds - level)} to gain {@code amount} observation in {@code category}. */
    public record Knowledge(int odds, ResourceLocation category, int amount) {
        public static final Codec<Knowledge> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("odds", 7).forGetter(Knowledge::odds),
                ResourceLocation.CODEC.fieldOf("category").forGetter(Knowledge::category),
                Codec.INT.optionalFieldOf("amount", 1).forGetter(Knowledge::amount)).apply(i, Knowledge::new));
    }

    /**
     * A frame: the gun's base numbers, which the other upgrades then change. {@code item} is the item handed back when
     * another frame replaces it (none for the standard frame). {@code delay} is the ticks between shots, {@code shots} what one reload loads,
     * {@code life} the ticks a bullet flies, {@code burn} the seconds it sets its target alight, {@code burnRadius} how far
     * around the target it does so, {@code executeDamage} the damage to a target under {@code executeBelow} of its health.
     * Each hit in a row on one target adds {@code streakDamage}, up to {@code streakMax} in all; a miss or another target
     * starts over. With {@code emptyCost} an empty gun still fires, for that much of the shooter's health, and loads only by hand.
     * {@code special} holds the rarer frame tricks (see {@link Special}).
     */
    public record Frame(Optional<ResourceLocation> item, float damage, float speed, int delay, int shots, int life, float burn,
            float burnRadius, float executeDamage, float executeBelow,
            float streakDamage, float streakMax, float emptyCost, Special special) {
        public static final Frame STANDARD = new Frame(Optional.empty(), 14.0F, 3.0F, 10, 2, 200, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                0.0F, Special.NONE);
        public static final Frame MUSKET = new Frame(Optional.empty(), 22.0F, 4.5F, 30, 1, 200, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                0.0F, Special.NONE);
        public static final Codec<Frame> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("item").forGetter(Frame::item),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("damage", STANDARD.damage).forGetter(Frame::damage),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("speed", STANDARD.speed).forGetter(Frame::speed),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("delay", STANDARD.delay).forGetter(Frame::delay),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("shots", STANDARD.shots).forGetter(Frame::shots),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("life", STANDARD.life).forGetter(Frame::life),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("burn", STANDARD.burn).forGetter(Frame::burn),
                Codec.floatRange(0.0F, 16.0F).optionalFieldOf("burn_radius", STANDARD.burnRadius).forGetter(Frame::burnRadius),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("execute_damage", STANDARD.executeDamage).forGetter(Frame::executeDamage),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("execute_below", STANDARD.executeBelow).forGetter(Frame::executeBelow),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("streak_damage", STANDARD.streakDamage).forGetter(Frame::streakDamage),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("streak_max", STANDARD.streakMax).forGetter(Frame::streakMax),
                Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("empty_cost", STANDARD.emptyCost).forGetter(Frame::emptyCost),
                Special.CODEC.optionalFieldOf("special", Special.NONE).forGetter(Frame::special)).apply(i, Frame::new));
    }

    /**
     * A frame's rarer tricks, each off unless given. {@code alchemy}: once plain Aversio runs out, a reload may take any
     * essentia, broken down into random primals ({@link Alchemy}). {@code crack}: a hit gives {@code effect} for {@code duration}
     * ticks, one level higher each hit up to {@code maxStacks}. {@code bounce}: a hit sends {@code count} new shots on to the
     * nearest other enemy within {@code range}. {@code cloud}: a hit leaves a cloud of {@code effect} around the target.
     * {@code echo}: a shot is fired again {@code delay} ticks later from where the shooter stood. {@code hollow}: a shot
     * passes through up to {@code blocks} blocks, and one that comes out of a wall splits into {@code split} shots
     * {@code spread} degrees apart. {@code refund}: a kill puts {@code aversio} Aversio back into the active jar.
     * {@code warp_hunger}: each shot burns {@code burn} temporary warp for {@code multiplier} times the damage, or gives
     * {@code give} when the shooter has none. {@code awakened}: the numbers for the three modes of the awakened revolver.
     * {@code rf}: a battery in the frame and what its stored RF does ({@link Rf}).
     */
    public record Special(Optional<Alchemy> alchemy, Optional<Crack> crack, Optional<Bounce> bounce, Optional<Cloud> cloud,
            Optional<Echo> echo, Optional<Hollow> hollow, Optional<Refund> refund, Optional<WarpHunger> warpHunger,
            Optional<Awakened> awakened, Optional<Rf> rf) {
        public static final Special NONE = new Special(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        public static final Codec<Special> CODEC = RecordCodecBuilder.create(i -> i.group(
                Alchemy.FIELD_CODEC.optionalFieldOf("alchemy", Optional.empty()).forGetter(Special::alchemy),
                Crack.CODEC.optionalFieldOf("crack").forGetter(Special::crack),
                Bounce.CODEC.optionalFieldOf("bounce").forGetter(Special::bounce),
                Cloud.CODEC.optionalFieldOf("cloud").forGetter(Special::cloud),
                Echo.CODEC.optionalFieldOf("echo").forGetter(Special::echo),
                Hollow.CODEC.optionalFieldOf("hollow").forGetter(Special::hollow),
                Refund.CODEC.optionalFieldOf("refund").forGetter(Special::refund),
                WarpHunger.CODEC.optionalFieldOf("warp_hunger").forGetter(Special::warpHunger),
                Awakened.CODEC.optionalFieldOf("awakened").forGetter(Special::awakened),
                Rf.CODEC.optionalFieldOf("rf").forGetter(Special::rf)).apply(i, Special::new));
    }

    /**
     * A battery in the frame (the Fieldframe frames): it holds up to {@code capacity} RF and takes up to {@code max_input} a
     * tick from any RF charger. What the RF does is set by whichever of {@code dynamo}, {@code capacitor} and {@code arc} is given.
     */
    public record Rf(int capacity, int maxInput, Optional<Dynamo> dynamo, Optional<Capacitor> capacitor, Optional<Arc> arc) {
        public static final Codec<Rf> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("capacity", 40000).forGetter(Rf::capacity),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("max_input", 1000).forGetter(Rf::maxInput),
                Dynamo.CODEC.optionalFieldOf("dynamo").forGetter(Rf::dynamo),
                Capacitor.CODEC.optionalFieldOf("capacitor").forGetter(Rf::capacitor),
                Arc.CODEC.optionalFieldOf("arc").forGetter(Rf::arc)).apply(i, Rf::new));
    }

    /** Dynamo: the battery pays {@code share} of each reload's Aversio, at {@code rf_per_point} RF a point. */
    public record Dynamo(float share, int rfPerPoint) {
        public static final Codec<Dynamo> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("share", 0.5F).forGetter(Dynamo::share),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("rf_per_point", 400).forGetter(Dynamo::rfPerPoint)).apply(i, Dynamo::new));
    }

    /**
     * Capacitor: holding fire charges the shot, up to {@code max_multiplier} times the damage after {@code charge_ticks}
     * ticks, for up to {@code rf} RF (a share of it for a part charge).
     */
    public record Capacitor(int rf, float maxMultiplier, int chargeTicks) {
        public static final Codec<Capacitor> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("rf", 2000).forGetter(Capacitor::rf),
                Codec.floatRange(1.0F, 16.0F).optionalFieldOf("max_multiplier", 2.0F).forGetter(Capacitor::maxMultiplier),
                Codec.intRange(1, 1200).optionalFieldOf("charge_ticks", 20).forGetter(Capacitor::chargeTicks)).apply(i, Capacitor::new));
    }

    /** Arc: each shot also spends {@code rf} RF, and its hit arcs on like a Storm shot ({@link Storm}'s numbers). */
    public record Arc(int rf, int count, float range, float damage) {
        public static final Codec<Arc> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("rf", 200).forGetter(Arc::rf),
                Codec.intRange(1, 16).optionalFieldOf("count", 1).forGetter(Arc::count),
                Codec.floatRange(0.0F, 32.0F).optionalFieldOf("range", 6.0F).forGetter(Arc::range),
                Codec.floatRange(0.0F, 4.0F).optionalFieldOf("damage", 0.6F).forGetter(Arc::damage)).apply(i, Arc::new));

        public Storm storm() {
            return new Storm(count, range, damage);
        }
    }

    /**
     * How a frame breaks other essentia down once plain Aversio runs out. Each point drawn turns into one point of a
     * random primal from its own tree, the way the Thaumaturge centrifuge splits a compound into one of its parts again
     * and again; a primal stays itself. {@code primal_points_per_aversio} of those primal points fuel one Aversio's worth
     * of shots. Older forms of the field (a plain {@code true}, or an object with other keys) load with the default.
     * {@code effects}: what a shot does on a hit, by the primal its reload gave (a primal id to a {@link PrimalEffect});
     * shots loaded from plain Aversio carry no primal and do none of it.
     */
    public record Alchemy(int primalPointsPerAversio, java.util.Map<ResourceLocation, PrimalEffect> effects) {
        /** What each primal does by default: Ignis burns, Aqua knocks back, Terra slows, Aer lifts, Ordo hits armour harder, Perditio cracks it. */
        public static final java.util.Map<ResourceLocation, PrimalEffect> DEFAULT_EFFECTS = java.util.Map.of(
                primal("ignis"), new PrimalEffect(3.0F, 0.0F, 0.0F, Optional.empty(), 1.0F, Optional.empty()),
                primal("aqua"), new PrimalEffect(0.0F, 1.0F, 0.0F, Optional.empty(), 1.0F, Optional.empty()),
                primal("terra"), new PrimalEffect(0.0F, 0.0F, 0.0F,
                        Optional.of(new OnHit(ResourceLocation.withDefaultNamespace("slowness"), 60, 1, 1.0F)), 1.0F, Optional.empty()),
                primal("aer"), new PrimalEffect(0.0F, 0.0F, 0.6F, Optional.empty(), 1.0F, Optional.empty()),
                primal("ordo"), new PrimalEffect(0.0F, 0.0F, 0.0F, Optional.empty(), 1.25F, Optional.empty()),
                primal("perditio"), new PrimalEffect(0.0F, 0.0F, 0.0F, Optional.empty(), 1.0F,
                        Optional.of(new Crack(ThaumaturgicBases.id("cracked_armor"), 100, 3))));
        public static final Alchemy DEFAULT = new Alchemy(2, DEFAULT_EFFECTS);

        /** A rate with the default effects. */
        public Alchemy(int primalPointsPerAversio) {
            this(primalPointsPerAversio, DEFAULT_EFFECTS);
        }

        private static ResourceLocation primal(String path) {
            return ResourceLocation.fromNamespaceAndPath("thaumaturge", path);
        }
        public static final Codec<Alchemy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 4096).optionalFieldOf("primal_points_per_aversio", DEFAULT.primalPointsPerAversio)
                        .forGetter(Alchemy::primalPointsPerAversio),
                Codec.unboundedMap(ResourceLocation.CODEC, PrimalEffect.CODEC).optionalFieldOf("effects", DEFAULT_EFFECTS)
                        .forGetter(Alchemy::effects)).apply(i, Alchemy::new));
        /** The object above, or a plain {@code true} for the default ({@code false} turns it off). */
        public static final Codec<Optional<Alchemy>> FIELD_CODEC = Codec.either(Codec.BOOL, CODEC).xmap(
                e -> e.map(b -> b ? Optional.of(DEFAULT) : Optional.<Alchemy>empty(), Optional::of),
                o -> o.<com.mojang.datafixers.util.Either<Boolean, Alchemy>>map(com.mojang.datafixers.util.Either::right)
                        .orElse(com.mojang.datafixers.util.Either.left(false)));
    }

    /**
     * One primal's mark on an Alchemium shot's hit, each part off unless given: {@code fire_seconds} sets the target alight,
     * {@code knockback} pushes it along the shot, {@code lift} throws it upward, {@code effect} gives a mob effect,
     * {@code armored_damage_multiplier} multiplies the damage to a target that has any armour, and {@code crack} works
     * as the Bismuth Frame's does.
     */
    public record PrimalEffect(float fireSeconds, float knockback, float lift, Optional<OnHit> effect, float armoredDamageMultiplier,
                               Optional<Crack> crack) {
        public static final Codec<PrimalEffect> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.0F, 600.0F).optionalFieldOf("fire_seconds", 0.0F).forGetter(PrimalEffect::fireSeconds),
                Codec.floatRange(0.0F, 16.0F).optionalFieldOf("knockback", 0.0F).forGetter(PrimalEffect::knockback),
                Codec.floatRange(0.0F, 16.0F).optionalFieldOf("lift", 0.0F).forGetter(PrimalEffect::lift),
                OnHit.CODEC.optionalFieldOf("effect").forGetter(PrimalEffect::effect),
                Codec.floatRange(0.0F, 100.0F).optionalFieldOf("armored_damage_multiplier", 1.0F).forGetter(PrimalEffect::armoredDamageMultiplier),
                Crack.CODEC.optionalFieldOf("crack").forGetter(PrimalEffect::crack)).apply(i, PrimalEffect::new));
    }

    public record Crack(ResourceLocation effect, int duration, int maxStacks) {
        public static final Codec<Crack> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("effect").forGetter(Crack::effect),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("duration", 100).forGetter(Crack::duration),
                Codec.intRange(1, 256).optionalFieldOf("max_stacks", 3).forGetter(Crack::maxStacks)).apply(i, Crack::new));
    }

    public record Bounce(float range, int count) {
        public static final Codec<Bounce> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.0F, 64.0F).optionalFieldOf("range", 8.0F).forGetter(Bounce::range),
                Codec.intRange(1, 16).optionalFieldOf("count", 1).forGetter(Bounce::count)).apply(i, Bounce::new));
    }

    public record Cloud(ResourceLocation effect, float radius, int duration, int effectDuration, int amplifier) {
        public static final Codec<Cloud> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("effect").forGetter(Cloud::effect),
                Codec.floatRange(0.5F, 16.0F).optionalFieldOf("radius", 2.5F).forGetter(Cloud::radius),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("duration", 100).forGetter(Cloud::duration),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("effect_duration", 100).forGetter(Cloud::effectDuration),
                Codec.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(Cloud::amplifier)).apply(i, Cloud::new));
    }

    public record Echo(int delay) {
        public static final Codec<Echo> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 1200).optionalFieldOf("delay", 20).forGetter(Echo::delay)).apply(i, Echo::new));
    }

    public record Hollow(int blocks, int split, float spread) {
        public static final Codec<Hollow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 16).optionalFieldOf("blocks", 2).forGetter(Hollow::blocks),
                Codec.intRange(1, 9).optionalFieldOf("split", 3).forGetter(Hollow::split),
                Codec.floatRange(0.0F, 90.0F).optionalFieldOf("spread", 15.0F).forGetter(Hollow::spread)).apply(i, Hollow::new));
    }

    public record Refund(int aversio) {
        public static final Codec<Refund> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 64).optionalFieldOf("aversio", 1).forGetter(Refund::aversio)).apply(i, Refund::new));
    }

    public record WarpHunger(int burn, int give, float multiplier) {
        public static final Codec<WarpHunger> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 64).optionalFieldOf("burn", 1).forGetter(WarpHunger::burn),
                Codec.intRange(0, 64).optionalFieldOf("give", 1).forGetter(WarpHunger::give),
                Codec.floatRange(1.0F, 16.0F).optionalFieldOf("multiplier", 1.5F).forGetter(WarpHunger::multiplier))
                .apply(i, WarpHunger::new));
    }

    /**
     * The awakened revolver's modes. Titan: hits on the last struck kind of mob ignore armour and deal at least
     * {@code min_health} of its most health. Tunnel: a shot bores through up to {@code blocks} blocks. Storm: a hit arcs
     * to {@code count} more enemies within {@code range} for {@code damage} of the shot's damage.
     */
    public record Awakened(Titan titan, Tunnel tunnel, Storm storm) {
        public static final Awakened DEFAULT = new Awakened(new Titan(0.15F), new Tunnel(4), new Storm(2, 6.0F, 0.6F));
        public static final Codec<Awakened> CODEC = RecordCodecBuilder.create(i -> i.group(
                Titan.CODEC.optionalFieldOf("titan", DEFAULT.titan).forGetter(Awakened::titan),
                Tunnel.CODEC.optionalFieldOf("tunnel", DEFAULT.tunnel).forGetter(Awakened::tunnel),
                Storm.CODEC.optionalFieldOf("storm", DEFAULT.storm).forGetter(Awakened::storm)).apply(i, Awakened::new));
    }

    public record Titan(float minHealth) {
        public static final Codec<Titan> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("min_health", 0.15F).forGetter(Titan::minHealth)).apply(i, Titan::new));
    }

    public record Tunnel(int blocks) {
        public static final Codec<Tunnel> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 16).optionalFieldOf("blocks", 4).forGetter(Tunnel::blocks)).apply(i, Tunnel::new));
    }

    public record Storm(int count, float range, float damage) {
        public static final Codec<Storm> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 16).optionalFieldOf("count", 2).forGetter(Storm::count),
                Codec.floatRange(0.0F, 32.0F).optionalFieldOf("range", 6.0F).forGetter(Storm::range),
                Codec.floatRange(0.0F, 4.0F).optionalFieldOf("damage", 0.6F).forGetter(Storm::damage)).apply(i, Storm::new));
    }

    /**
     * What the gun itself gains: melee damage per level (Heavy), self-repair every interval/level ticks (Void), and, for
     * upgrades in the frame slot, its {@link Frame} on a revolver and on a musket.
     */
    public record Gun(float meleePerLevel, int repairInterval, Optional<Frame> frame, Optional<Frame> musket) {
        public static final com.mojang.serialization.MapCodec<Gun> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.FLOAT.optionalFieldOf("melee_per_level", 0.0F).forGetter(Gun::meleePerLevel),
                Codec.INT.optionalFieldOf("repair_interval", 0).forGetter(Gun::repairInterval),
                Frame.CODEC.optionalFieldOf("frame").forGetter(Gun::frame),
                Frame.CODEC.optionalFieldOf("musket").forGetter(Gun::musket)).apply(i, Gun::new));
    }

    public static final Codec<RevolverUpgrade> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("slot").forGetter(RevolverUpgrade::slot),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("max_level", 1).forGetter(RevolverUpgrade::maxLevel),
            Match.CODEC.optionalFieldOf("match").forGetter(RevolverUpgrade::match),
            Codec.FLOAT.optionalFieldOf("match_multiplier", 1.0F).forGetter(RevolverUpgrade::matchMultiplier),
            Codec.FLOAT.optionalFieldOf("match_per_level", 1.0F).forGetter(RevolverUpgrade::matchPerLevel),
            Codec.FLOAT.optionalFieldOf("else_multiplier", 1.0F).forGetter(RevolverUpgrade::elseMultiplier),
            Codec.FLOAT.optionalFieldOf("else_per_level", 1.0F).forGetter(RevolverUpgrade::elsePerLevel),
            Codec.FLOAT.optionalFieldOf("final_multiplier", 1.0F).forGetter(RevolverUpgrade::finalMultiplier),
            Codec.BOOL.optionalFieldOf("pierce", false).forGetter(RevolverUpgrade::pierce),
            Codec.BOOL.optionalFieldOf("noclip", false).forGetter(RevolverUpgrade::noclip),
            Codec.FLOAT.optionalFieldOf("speed_per_level", 1.0F).forGetter(RevolverUpgrade::speedPerLevel),
            Codec.INT.optionalFieldOf("extra_shots_per_level", 0).forGetter(RevolverUpgrade::extraShotsPerLevel),
            Reload.CODEC.optionalFieldOf("reload").forGetter(RevolverUpgrade::reload),
            OnHit.CODEC.optionalFieldOf("on_hit").forGetter(RevolverUpgrade::onHit),
            Knowledge.CODEC.optionalFieldOf("knowledge").forGetter(RevolverUpgrade::knowledge),
            Gun.MAP_CODEC.forGetter(RevolverUpgrade::gun)
    ).apply(i, RevolverUpgrade::new));

    public float damage(LivingEntity target, float current, int level) {
        boolean hit = match.map(m -> m.test(target)).orElse(false);
        return hit ? current * matchMultiplier * (float) Math.pow(matchPerLevel, level)
                : current * elseMultiplier * (float) Math.pow(elsePerLevel, level);
    }
}
