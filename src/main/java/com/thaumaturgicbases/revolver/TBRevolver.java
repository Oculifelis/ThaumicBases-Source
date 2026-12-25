package com.thaumaturgicbases.revolver;

import com.thaumaturgicbases.TBConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * TB's Thaumaturge's Arsenal: the revolver, its bullet, its sounds and its upgrades. Each upgrade slot is a data
 * component holding one {@link Level} (TB's "tb.upgrades" NBT list); the upgrade recipes are infusions whose
 * catalyst_patch raises one slot by one level, so conflicting upgrades (one slot) cannot be combined.
 */
public final class TBRevolver {
    static {
        TBConfig.enter(TBConfig.Feature.REVOLVER);
    }

    /** An upgrade and its level in one slot; {@code thaumaturgicbases:none} at 0 when the slot is empty. */
    public record Level(Identifier upgrade, int level) {
        public static final Identifier NONE_ID = ThaumaturgicBases.id("none");
        public static final Level NONE = new Level(NONE_ID, 0);
        public static final Codec<Level> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("upgrade").forGetter(Level::upgrade),
                Codec.INT.fieldOf("level").forGetter(Level::level)).apply(i, Level::new));

        public boolean empty() {
            return level <= 0 || NONE_ID.equals(upgrade);
        }
    }

    /** The slots, named after TB's conflict groups (and one each for the upgrades that conflicted with nothing). */
    public static final List<String> SLOTS = List.of("damage", "barrel", "round", "piercing", "void", "heavy", "frame");

    /** The slot the frame items fill, and the upgrade whose numbers an empty one uses. */
    public static final String FRAME_SLOT = "frame";
    public static final Identifier STANDARD_FRAME = ThaumaturgicBases.id("standard");
    /** How many jars the ammo screen holds, and the items it takes. */
    public static final int JAR_SLOTS = 3;
    public static final TagKey<Item> JARS = TagKey.create(Registries.ITEM, ThaumaturgicBases.id("revolver_jars"));

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ThaumaturgicBases.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ThaumaturgicBases.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ThaumaturgicBases.MODID);

    public static final Map<String, DeferredHolder<DataComponentType<?>, DataComponentType<Level>>> SLOT_COMPONENTS = new LinkedHashMap<>();

    static {
        for (String slot : SLOTS) {
            SLOT_COMPONENTS.put(slot, COMPONENTS.registerComponentType("revolver_" + slot,
                    b -> b.persistent(Level.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(Level.CODEC))));
        }
    }

    /** The jars in the revolver (TB's "jar" NBT, now three of them). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> JAR_CONTENTS =
            COMPONENTS.registerComponentType("revolver_jars", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC).cacheEncoding());

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ThaumaturgicBases.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AmmoJarMenu>> AMMO_JAR_MENU = MENUS.register("ammo_jar",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new AmmoJarMenu(id, inv, buf.readVarInt())));

    /** Shots left in the cylinder (TB's "shots" NBT). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHOTS = COMPONENTS.registerComponentType("revolver_shots",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The gun's delay between shots, kept per gun (see {@link GunCooldown}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GunCooldown>> GUN_COOLDOWN = COMPONENTS.registerComponentType("gun_cooldown",
            b -> b.persistent(GunCooldown.CODEC).networkSynchronized(GunCooldown.STREAM_CODEC));

    /** The awakened revolver's mode: 0 Titan, 1 Tunnel, 2 Storm. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> AWAKENED_MODE = COMPONENTS.registerComponentType("awakened_mode",
            b -> b.persistent(Codec.intRange(0, 2)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The kind of mob the awakened revolver last hit in Titan mode. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> TITAN_FAMILY = COMPONENTS.registerComponentType("titan_family",
            b -> b.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));

    /**
     * The primal the last Alchemium reload broke its essentia down into, absent after a plain Aversio reload. Each shot
     * of that reload takes it and does that primal's effect on a hit.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> ALCHEMY_PRIMAL = COMPONENTS.registerComponentType("alchemy_primal",
            b -> b.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));

    /** RF stored in a frame's battery (the Fieldframe frames); unused by any other frame. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType("revolver_energy",
            b -> b.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Dynamo: Aversio already drawn but not yet used, so half-point shares add up to whole points. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> AVERSIO_CREDIT = COMPONENTS.registerComponentType("aversio_credit",
            b -> b.persistent(Codec.floatRange(0.0F, Float.MAX_VALUE)).networkSynchronized(ByteBufCodecs.FLOAT));

    public static final DeferredHolder<SoundEvent, SoundEvent> SHOT = sound("revolver_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> NO_AMMO = sound("revolver_no_ammo");
    public static final DeferredHolder<SoundEvent, SoundEvent> RELOAD = sound("revolver_reload");

    public static final DeferredHolder<EntityType<?>, EntityType<RevolverBullet>> BULLET = ENTITIES.register("revolver_bullet",
            () -> EntityType.Builder.<RevolverBullet>of(RevolverBullet::new, MobCategory.MISC).sized(0.1F, 0.1F).clientTrackingRange(8)
                    .updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE, ThaumaturgicBases.id("revolver_bullet"))));

    /** TB: 5 attack damage, 1561 uses, rare. */
    public static final DeferredItem<RevolverItem> REVOLVER = TBRegistry.ITEMS.registerItem("revolver", RevolverItem::new, TBRevolver::gun);

    /** Not in TB: the two-handed gun, with the revolver's ammo, upgrades and frames. */
    public static final DeferredItem<RevolverItem> MUSKET = TBRegistry.ITEMS.registerItem("musket", RevolverItem::new, TBRevolver::gun);

    public static Item.Properties gun(Item.Properties p) {
        Item.Properties out = p.stacksTo(1).durability(1561).rarity(Rarity.RARE).component(SHOTS.get(), 0)
                .attributes(ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
        for (DeferredHolder<DataComponentType<?>, DataComponentType<Level>> c : SLOT_COMPONENTS.values()) out = out.component(c.get(), Level.NONE);
        return out;
    }

    public static final List<DeferredItem<RevolverFrameItem>> FRAMES = Stream.of("flintlock", "blunderbuss", "vis", "executioner", "watcher", "bloodletter")
            .map(n -> TBRegistry.ITEMS.registerItem("revolver_frame_" + n, RevolverFrameItem::new, p -> p.stacksTo(16).rarity(Rarity.UNCOMMON))).toList();


    static {
        if (TBConfig.enabled(TBConfig.Feature.REVOLVER)) TBRegistry.TAB_STACKS.add(r -> Stream.of(Stream.of(new ItemStack(REVOLVER.get()), new ItemStack(MUSKET.get())),
                FRAMES.stream().map(f -> new ItemStack(f.get()))).flatMap(s -> s).toList());
    }

    private TBRevolver() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ThaumaturgicBases.id(name)));
    }

    public static void init() {
    }

    public static void register(IEventBus bus) {
        if (!TBConfig.enabled(TBConfig.Feature.REVOLVER)) return;
        COMPONENTS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        MENUS.register(bus);
        EchoShots.register();
        RevolverItem.registerRepairGuards();
        bus.addListener(DataPackRegistryEvent.NewRegistry.class,
                e -> e.dataPackRegistry(RevolverUpgrade.REGISTRY_KEY, RevolverUpgrade.CODEC, RevolverUpgrade.CODEC));
    }
    static {
        TBConfig.leave();
    }
}
