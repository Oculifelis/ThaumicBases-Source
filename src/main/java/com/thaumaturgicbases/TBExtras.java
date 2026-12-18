package com.thaumaturgicbases;

import com.thaumaturgicbases.item.SpawnerCompassItem;
import com.thaumaturgicbases.item.UkuleleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** TB 1.8 extras: the magical ukuleles, the Thauminite Compass, the tree planks, the thauminite plate and old cobblestone. */
public final class TBExtras {
    static {
        TBConfig.enter(TBConfig.Feature.UKULELES);
    }

    /** The ukuleles; what each one plays is the {@code thaumaturgicbases:ukulele} data map. */
    public static final DeferredItem<UkuleleItem> UKULELE_KNOWLEDGE = TBRegistry.item("ukulele_knowledge", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_CALMING = TBRegistry.item("ukulele_calming", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_LIGHTNING = TBRegistry.item("ukulele_lightning", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_RESISTANCE = TBRegistry.item("ukulele_resistance", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_BUFFING = TBRegistry.item("ukulele_buffing", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_CONFUSION = TBRegistry.item("ukulele_confusion", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_GROWTH = TBRegistry.item("ukulele_growth", UkuleleItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<UkuleleItem> UKULELE_LOVE = TBRegistry.item("ukulele_love", UkuleleItem::new, p -> p.stacksTo(1));

    static {
        TBConfig.scope(null);
    }

    public static final DeferredItem<SpawnerCompassItem> THAUMINITE_COMPASS = TBRegistry.item("thauminite_compass", SpawnerCompassItem::new,
            p -> p.stacksTo(1));
    public static final DeferredItem<Item> THAUMINITE_PLATE = TBRegistry.item("thauminite_plate", Item::new);

    public static final DeferredBlock<Block> GOLDEN_OAK_PLANKS = TBRegistry.block("golden_oak_planks", Block::new, p -> planks(p, MapColor.GOLD, true));
    public static final DeferredBlock<Block> PEACEFUL_PLANKS = TBRegistry.block("peaceful_planks", Block::new, p -> planks(p, MapColor.COLOR_PINK, true));
    public static final DeferredBlock<Block> NETHER_PLANKS = TBRegistry.block("nether_planks", Block::new, p -> planks(p, MapColor.NETHER, false));

    public static final DeferredBlock<Block> OLD_COBBLESTONE = TBRegistry.block("old_cobblestone", Block::new,
            p -> p.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F, 6.0F).requiresCorrectToolForDrops());

    private TBExtras() {
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties planks(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties p, MapColor color, boolean burns) {
        p = p.mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F).sound(SoundType.WOOD);
        return burns ? p.ignitedByLava() : p;
    }

    /** Loads this class so its entries join the registers before they are attached to the bus. */
    static void init() {
    }
    static {
        TBConfig.leave();
    }
}
