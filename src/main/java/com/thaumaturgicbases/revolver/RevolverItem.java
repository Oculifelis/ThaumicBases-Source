package com.thaumaturgicbases.revolver;

import net.minecraft.world.InteractionResultHolder;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.api.warp.IPlayerWarp;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.thaumaturgicbases.revolver.TBRevolver.Level;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;

/**
 * TB ItemRevolver. Right-click fires a bullet while the cylinder holds shots. An empty one reloads from the jars kept in
 * the revolver's own screen (sneak-right-click; TB held one jar), and sneak-right-clicking any essentia container with
 * Aversio in it reloads too: one point gives the frame's shots (more with Efficiency; Primal takes two points for one
 * shot). Frames swap the look and the base numbers and are fitted at a smithing table (smithing_transform
 * recipes; SmithingMenuMixin hands back the one replaced). The musket is this class too, with its own numbers in each
 * frame's {@code musket} block. Melee hits do 5 (+2 a Heavy level) and wear it twice as fast; Void slowly repairs it and warps its holder.
 */
public class RevolverItem extends Item {
    public RevolverItem(Item.Properties props) {
        super(props);
    }

    /** Every upgrade on a stack, resolved against the loaded upgrade registry. */
    public static List<Applied> upgrades(ItemStack stack, HolderLookup.Provider registries) {
        List<Applied> out = new ArrayList<>();
        Optional<? extends HolderLookup.RegistryLookup<RevolverUpgrade>> lookup = registries.lookup(RevolverUpgrade.REGISTRY_KEY);
        if (lookup.isEmpty()) return out;
        for (var c : TBRevolver.SLOT_COMPONENTS.values()) {
            Level l = stack.get(c.get());
            if (l == null || l.empty()) continue;
            lookup.get().get(ResourceKey.create(RevolverUpgrade.REGISTRY_KEY, l.upgrade()))
                    .ifPresent(h -> out.add(new Applied(l.upgrade(), h.value(), l.level())));
        }
        return out;
    }

    /** Spending or loading shots must not redo the draw animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    /** The numbers of the frame fitted to a stack, or the standard ones when it has none, or none for this gun. */
    public static RevolverUpgrade.Frame frame(ItemStack stack, HolderLookup.Provider registries) {
        boolean musket = stack.is(TBRevolver.MUSKET.get());
        Function<RevolverUpgrade.Gun, Optional<RevolverUpgrade.Frame>> numbers = musket ? RevolverUpgrade.Gun::musket : RevolverUpgrade.Gun::frame;
        for (Applied a : upgrades(stack, registries)) {
            Optional<RevolverUpgrade.Frame> found = numbers.apply(a.upgrade().gun());
            if (found.isPresent()) return found.get();
        }
        return registries.lookup(RevolverUpgrade.REGISTRY_KEY)
                .flatMap(r -> r.get(ResourceKey.create(RevolverUpgrade.REGISTRY_KEY, TBRevolver.STANDARD_FRAME)))
                .flatMap(h -> numbers.apply(h.value().gun())).orElse(musket ? RevolverUpgrade.Frame.MUSKET : RevolverUpgrade.Frame.STANDARD);
    }

    /** What one reload takes and loads: the frame's shots, more with Efficiency, or Primal's own numbers. */
    public static RevolverUpgrade.Reload reload(ItemStack stack, HolderLookup.Provider registries) {
        long shots = frame(stack, registries).shots();
        RevolverUpgrade.Reload override = null;
        for (Applied a : upgrades(stack, registries)) {
            if (a.upgrade().reload().isPresent()) override = a.upgrade().reload().get();
            shots = Math.clamp(shots + (long) a.upgrade().extraShotsPerLevel() * a.level(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        }
        return override != null ? override : new RevolverUpgrade.Reload(1, (int) Math.max(1L, shots));
    }

    /** The item of the frame fitted to a stack, empty when it has none. */
    public static ItemStack frameItem(ItemStack stack, HolderLookup.Provider registries) {
        return upgrades(stack, registries).stream().flatMap(a -> a.upgrade().gun().frame().stream()).findFirst()
                .flatMap(RevolverUpgrade.Frame::item).flatMap(BuiltInRegistries.ITEM::getOptional).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** The jars in a revolver, as stacks of their own. */
    public static NonNullList<ItemStack> jars(ItemStack stack) {
        NonNullList<ItemStack> out = NonNullList.withSize(TBRevolver.JAR_SLOTS, ItemStack.EMPTY);
        stack.getOrDefault(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.EMPTY).copyInto(out);
        return out;
    }

    /** How much Aversio a jar item holds. */
    public static int aversio(ItemStack jar, HolderLookup.Provider registries) {
        EssentiaList held = jar.get(TTDataComponents.ESSENTIA_CONTENTS.get());
        return held == null ? 0 : held.contents().amountOf(TTAspects.AVERSIO, registries);
    }

    /** The first jar with enough Aversio for a reload, or -1. */
    public static int activeJar(List<ItemStack> jars, int need, HolderLookup.Provider registries) {
        return activeJar(jars, need, registries, Optional.empty());
    }

    /** The jar a reload would draw from, or -1; with {@code alchemy} any essentia counts once plain Aversio runs out. */
    public static int activeJar(List<ItemStack> jars, int need, HolderLookup.Provider registries, Optional<RevolverUpgrade.Alchemy> alchemy) {
        return draw(jars, need, registries, alchemy).map(Draw::jar).orElse(-1);
    }

    /** How a frame breaks other essentia down (Alchemium), empty when it does not. */
    public static Optional<RevolverUpgrade.Alchemy> alchemy(ItemStack stack, HolderLookup.Provider registries) {
        return frame(stack, registries).special().alchemy();
    }

    /** What one reload takes: {@code points} of {@code aspect} out of jar {@code jar}; {@code alchemy} when it is broken down. */
    public record Draw(int jar, Holder<IAspect> aspect, int points, boolean alchemy) {
    }

    /**
     * One point of an aspect broken down the way the Thaumaturge centrifuge does it: one of its parts picked at random,
     * again and again, until a primal (an aspect with no parts) is left. A primal gives itself.
     */
    public static Holder<IAspect> breakDown(Holder<IAspect> aspect, RandomSource random) {
        Holder<IAspect> at = aspect;
        for (int guard = 0; guard < 64; guard++) {
            List<Holder<IAspect>> parts = at.value().components();
            if (parts.isEmpty()) break;
            at = parts.get(random.nextInt(parts.size()));
        }
        return at;
    }

    /** Every primal an aspect can break down into. */
    public static Set<Holder<IAspect>> primals(Holder<IAspect> aspect) {
        Set<Holder<IAspect>> out = new LinkedHashSet<>();
        primals(aspect, out, 0);
        return out;
    }

    private static void primals(Holder<IAspect> aspect, Set<Holder<IAspect>> out, int guard) {
        List<Holder<IAspect>> parts = aspect.value().components();
        if (parts.isEmpty() || guard > 64) {
            out.add(aspect);
            return;
        }
        for (Holder<IAspect> part : parts) primals(part, out, guard + 1);
    }

    /** The points of other essentia a reload needing {@code need} Aversio takes: one primal point each, at the frame's rate. */
    private static int cost(int need, RevolverUpgrade.Alchemy alchemy) {
        return (int) Math.min(Integer.MAX_VALUE, (long) need * alchemy.primalPointsPerAversio());
    }

    /**
     * Where a reload of {@code need} Aversio comes from. Plain Aversio first, in jar order, one point for one. With
     * {@code alchemy}, failing that, the first essentia in jar order that holds enough points: each point breaks down
     * into one random primal from its own tree, and the frame's rate of primal points makes up the Aversio. No flux.
     */
    public static Optional<Draw> draw(List<ItemStack> jars, int need, HolderLookup.Provider registries, Optional<RevolverUpgrade.Alchemy> alchemy) {
        for (int i = 0; i < jars.size(); i++) {
            if (aversio(jars.get(i), registries) >= need) return Optional.of(new Draw(i, Aspects.resolve(registries, TTAspects.AVERSIO), need, false));
        }
        if (alchemy.isEmpty()) return Optional.empty();
        int points = cost(need, alchemy.get());
        for (int i = 0; i < jars.size(); i++) {
            EssentiaList held = jars.get(i).get(TTDataComponents.ESSENTIA_CONTENTS.get());
            if (held == null) continue;
            for (var e : held.contents().entries()) {
                if (points <= e.amount()) return Optional.of(new Draw(i, e.aspect(), points, true));
            }
        }
        return Optional.empty();
    }

    /** Whether a jar is worth putting in this revolver: it holds Aversio, or with Alchemium any essentia at all. */
    public static boolean usableJar(ItemStack jar, Optional<RevolverUpgrade.Alchemy> alchemy, HolderLookup.Provider registries) {
        if (aversio(jar, registries) > 0) return true;
        EssentiaList held = alchemy.isPresent() ? jar.get(TTDataComponents.ESSENTIA_CONTENTS.get()) : null;
        return held != null && !held.contents().isEmpty();
    }

    /**
     * Notes on the gun which primal a reload of {@code aspect} gave, or clears it after a plain Aversio reload. Only the
     * last point drawn counts, so only that one is broken down.
     */
    private static void notePrimal(ItemStack stack, Holder<IAspect> aspect, boolean alchemy, RandomSource random) {
        Optional<ResourceKey<IAspect>> primal = alchemy ? breakDown(aspect, random).unwrapKey() : Optional.empty();
        if (primal.isPresent()) stack.set(TBRevolver.ALCHEMY_PRIMAL.get(), primal.get().location());
        else stack.remove(TBRevolver.ALCHEMY_PRIMAL.get());
    }

    /** Reloads an empty gun from outside ammunition the player carries (another mod's bullets), when a compat module allows it. */
    private static boolean reloadFromAmmo(ItemStack stack, Player player) {
        if (!GunHooks.installed()) return false;
        int got = GunHooks.takeAmmo(player, stack, reload(stack, player.level().registryAccess()).shots());
        if (got <= 0) return false;
        stack.remove(TBRevolver.ALCHEMY_PRIMAL.get());
        stack.set(TBRevolver.SHOTS.get(), got);
        return true;
    }

    /** Reloads an empty revolver from its own jars (TB's jar slot). A creative jar is never used up. */
    private static boolean reloadFromJars(ItemStack stack, net.minecraft.world.level.Level level) {
        RevolverUpgrade.Reload reload = reload(stack, level.registryAccess());
        Paid paid = dynamo(stack, reload.aversio(), level.registryAccess());
        if (paid.jarPoints() <= 0) {
            paid.apply(stack);
            stack.remove(TBRevolver.ALCHEMY_PRIMAL.get());
            stack.set(TBRevolver.SHOTS.get(), reload.shots());
            return true;
        }
        NonNullList<ItemStack> jars = jars(stack);
        Optional<Draw> draw = draw(jars, paid.jarPoints(), level.registryAccess(), alchemy(stack, level.registryAccess()));
        if (draw.isEmpty()) return false;
        paid.apply(stack);
        ItemStack jar = jars.get(draw.get().jar());
        if (!jar.is(TTItems.JAR_CREATIVE.get())) {
            AspectList left = jar.get(TTDataComponents.ESSENTIA_CONTENTS.get()).contents()
                    .reduce(draw.get().aspect(), draw.get().points());
            if (left.isEmpty()) jar.remove(TTDataComponents.ESSENTIA_CONTENTS.get());
            else jar.set(TTDataComponents.ESSENTIA_CONTENTS.get(), new EssentiaList(left));
            stack.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(jars));
        }
        notePrimal(stack, draw.get().aspect(), draw.get().alchemy(), level.getRandom());
        stack.set(TBRevolver.SHOTS.get(), reload.shots());
        return true;
    }

    public record Applied(ResourceLocation id, RevolverUpgrade upgrade, int level) {
    }

    /** The battery of the frame fitted to a stack and what its RF does, empty for a frame with none. */
    public static Optional<RevolverUpgrade.Rf> rf(ItemStack stack, HolderLookup.Provider registries) {
        return frame(stack, registries).special().rf();
    }

    /** RF in a gun's battery. */
    public static int energy(ItemStack stack) {
        return stack.getOrDefault(TBRevolver.ENERGY.get(), 0);
    }

    /** Takes {@code rf} out of a gun's battery when it holds that much; gives back whether it did. */
    public static boolean spend(ItemStack stack, int rf) {
        int held = energy(stack);
        if (rf <= 0) return true;
        if (held < rf) return false;
        stack.set(TBRevolver.ENERGY.get(), held - rf);
        return true;
    }

    /**
     * What a reload of {@code need} Aversio leaves for the jar to pay: {@code jarPoints} whole points, after the RF of
     * {@code rf} and the Aversio already drawn ({@code credit} is what is left of it after this reload).
     */
    public record Paid(int jarPoints, int rf, float credit) {
        /** Takes the RF and keeps the credit. Call once the jar part is sure. */
        void apply(ItemStack stack) {
            spend(stack, rf);
            if (credit > 1.0E-4F) stack.set(TBRevolver.AVERSIO_CREDIT.get(), credit);
            else stack.remove(TBRevolver.AVERSIO_CREDIT.get());
        }
    }

    /**
     * Dynamo: the battery pays the frame's share of a reload's Aversio, at its RF a point, when it holds enough; else the
     * jar pays it all. The jar gives whole points, and what a whole point gives over its share is kept for the next reload.
     */
    public static Paid dynamo(ItemStack stack, int need, HolderLookup.Provider registries) {
        Optional<RevolverUpgrade.Dynamo> dynamo = rf(stack, registries).flatMap(RevolverUpgrade.Rf::dynamo);
        float credit = stack.getOrDefault(TBRevolver.AVERSIO_CREDIT.get(), 0.0F);
        if (dynamo.isEmpty()) return new Paid(need, 0, credit);
        float battery = need * dynamo.get().share();
        int rf = (int) Math.min(Integer.MAX_VALUE, Math.ceil((double) battery * dynamo.get().rfPerPoint() - 1.0E-4));
        float jarPart = need;
        if (rf > 0 && energy(stack) >= rf) jarPart = need - battery;
        else rf = 0;
        int take = Math.max(0, (int) Math.ceil(jarPart - credit - 1.0E-4F));
        return new Paid(take, rf, Math.max(0.0F, credit + take - jarPart));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Still waiting out its delay: pass, so a gun in the other hand fires instead.
        if (GunCooldown.cooling(stack, level)) return InteractionResultHolder.pass(stack);
        if (switchMode(level, player, stack)) return InteractionResultHolder.success(stack);
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) {
                int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
                sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new AmmoJarMenu(id, inv, slot), stack.getHoverName()), buf -> buf.writeVarInt(slot));
            }
            return InteractionResultHolder.success(stack);
        }
        if (charges(stack, level.registryAccess()) && stack.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0) {
            // Capacitor: hold to charge from the battery, fire on letting go.
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        // Fire button on left: the attack key fires (GunButtons); pass, so the other hand's item still works.
        if (!GunButtons.firesOnUse(player, hand)) return InteractionResultHolder.pass(stack);
        return fire(level, player, hand);
    }

    /** Whether this gun charges its shots: a Capacitor frame with RF in its battery. */
    private static boolean charges(ItemStack stack, HolderLookup.Provider registries) {
        return energy(stack) > 0 && rf(stack, registries).flatMap(RevolverUpgrade.Rf::capacitor).isPresent();
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return net.minecraft.world.item.UseAnim.BOW;
    }

    @Override
    public void releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, LivingEntity entity, int remaining) {
        if (entity instanceof Player player) releaseCharged(level, player, player.getUsedItemHand(), getUseDuration(stack, entity) - remaining);
    }

    /**
     * Capacitor: fires the gun in {@code hand} after {@code held} ticks of charging. A full charge takes the frame's
     * ticks and RF and multiplies the damage by its most; a part charge, or a battery too low for the full charge, gives
     * that share of the bonus for that share of the RF.
     */
    public static InteractionResultHolder<ItemStack> releaseCharged(net.minecraft.world.level.Level level, Player player, InteractionHand hand, int held) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof RevolverItem) || !(level instanceof ServerLevel) || player.isSpectator()) return InteractionResultHolder.pass(stack);
        Optional<RevolverUpgrade.Capacitor> cap = rf(stack, level.registryAccess()).flatMap(RevolverUpgrade.Rf::capacitor);
        if (cap.isEmpty() || stack.getOrDefault(TBRevolver.SHOTS.get(), 0) <= 0) return fire(level, player, hand);
        float charge = Math.min(1.0F, Math.max(0, held) / (float) cap.get().chargeTicks());
        charge = Math.min(charge, energy(stack) / (float) cap.get().rf());
        int rf = Math.min(energy(stack), (int) Math.ceil(cap.get().rf() * charge - 1.0E-4));
        spend(stack, rf);
        return fire(level, player, hand, 1.0F + (cap.get().maxMultiplier() - 1.0F) * charge);
    }

    /**
     * Fires the gun in {@code hand}, or reloads it from its jars when it is empty: the frame's delay, ammo and recoil.
     * A plain use comes here; so does the attack key, through {@link GunButtons} and the awakened revolver's {@code FireRevolverPayload}.
     */
    public static InteractionResultHolder<ItemStack> fire(net.minecraft.world.level.Level level, Player player, InteractionHand hand) {
        return fire(level, player, hand, 1.0F);
    }

    /** {@link #fire(net.minecraft.world.level.Level, Player, InteractionHand)}, the shot's damage multiplied by {@code boost}. */
    public static InteractionResultHolder<ItemStack> fire(net.minecraft.world.level.Level level, Player player, InteractionHand hand, float boost) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof RevolverItem) || player.isSpectator()) return InteractionResultHolder.pass(stack);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        int shots = stack.getOrDefault(TBRevolver.SHOTS.get(), 0);
        GunCooldown.start(stack, level, frame(stack, level.registryAccess()).delay());
        float cost = frame(stack, level.registryAccess()).emptyCost();
        if (shots <= 0 && cost <= 0.0F && reloadFromJars(stack, level)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResultHolder.success(stack);
        }
        if (shots <= 0 && cost <= 0.0F && reloadFromAmmo(stack, player)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResultHolder.success(stack);
        }
        if (shots <= 0 && !(cost > 0.0F && bleed(server, player, cost))) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResultHolder.fail(stack);
        }
        RevolverBullet bullet = new RevolverBullet(server, player, stack);
        bullet.boost(warpHunger(player, frame(stack, level.registryAccess())) * boost);
        rf(stack, level.registryAccess()).flatMap(RevolverUpgrade.Rf::arc).filter(a -> spend(stack, a.rf())).ifPresent(a -> bullet.arc());
        server.addFreshEntity(bullet);
        // Another mod's parts may fire more bullets from the one pull; each takes its own spread.
        for (int i = 0; i < Math.min(16, bullet.mods().extraShots()); i++) {
            RevolverBullet more = new RevolverBullet(server, player, stack);
            more.boost(bullet.boost());
            server.addFreshEntity(more);
        }
        frame(stack, level.registryAccess()).special().echo().ifPresent(e -> EchoShots.queue(server, player, stack, e.delay()));
        stack.set(TBRevolver.SHOTS.get(), Math.max(0, shots - 1));
        wear(stack, 1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.SHOT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * Whether this use changes the gun's mode instead of firing or opening the jars. Plain guns have no modes; the
     * awakened revolver changes mode on every use without sneaking and fires from the attack key instead.
     */
    protected boolean switchMode(net.minecraft.world.level.Level level, Player player, ItemStack stack) {
        return false;
    }

    /** Whether the attack key always fires this gun, whatever fire button the player picked (the awakened revolver). */
    public boolean attackFiresAlways() {
        return false;
    }

    /**
     * Warp Hunger: a shot burns the frame's temporary warp for more damage, or gives some when the shooter has none.
     * Gives back the damage multiplier for the shot (1 when the frame has no hunger).
     */
    public static float warpHunger(Player player, RevolverUpgrade.Frame frame) {
        Optional<RevolverUpgrade.WarpHunger> hunger = frame.special().warpHunger();
        if (hunger.isEmpty() || !(player instanceof ServerPlayer sp)) return 1.0F;
        IPlayerWarp warp = WarpHelper.getWarp(sp);
        if (warp != null && warp.get(WarpType.TEMPORARY) >= hunger.get().burn()) {
            WarpHelper.addWarp(sp, -hunger.get().burn(), WarpType.TEMPORARY);
            return hunger.get().multiplier();
        }
        if (hunger.get().give() > 0) WarpHelper.addWarp(sp, hunger.get().give(), WarpType.TEMPORARY);
        return 1.0F;
    }

    /** The jar capacity a kill refund fills up to. */
    public static final int JAR_CAPACITY = 250;

    /**
     * Kill Refund: puts {@code amount} Aversio back into the gun's active jar, the first that holds Aversio, else the
     * first empty one. A creative jar needs none. Gives back whether any went in.
     */
    public static boolean refund(ItemStack gun, int amount, HolderLookup.Provider registries) {
        NonNullList<ItemStack> jars = jars(gun);
        int pick = -1;
        for (int i = 0; i < jars.size() && pick < 0; i++) if (aversio(jars.get(i), registries) > 0) pick = i;
        for (int i = 0; i < jars.size() && pick < 0; i++) {
            EssentiaList held = jars.get(i).get(TTDataComponents.ESSENTIA_CONTENTS.get());
            if (!jars.get(i).isEmpty() && (held == null || held.contents().isEmpty())) pick = i;
        }
        if (pick < 0 || jars.get(pick).is(TTItems.JAR_CREATIVE.get())) return false;
        ItemStack jar = jars.get(pick);
        int room = JAR_CAPACITY - aversio(jar, registries);
        if (room <= 0) return false;
        EssentiaList held = jar.get(TTDataComponents.ESSENTIA_CONTENTS.get());
        AspectList now = held == null ? AspectList.EMPTY : held.contents();
        jar.set(TTDataComponents.ESSENTIA_CONTENTS.get(),
                new EssentiaList(now.add(Aspects.resolve(registries, TTAspects.AVERSIO), Math.min(room, amount))));
        gun.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(jars));
        return true;
    }

    /** Takes a shot out of its shooter. It neither waits for the hurt cooldown nor starts one. */
    private static boolean bleed(ServerLevel level, Player player, float cost) {
        if (player.hasInfiniteMaterials()) return true;
        int invulnerable = player.invulnerableTime;
        player.invulnerableTime = 0;
        boolean hurt = player.hurt(player.damageSources().magic(), cost);
        player.invulnerableTime = invulnerable;
        return hurt;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown() || GunCooldown.cooling(ctx.getItemInHand(), ctx.getLevel())
                || !(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof IAspectContainer jar)) {
            return InteractionResult.PASS;
        }
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        RevolverUpgrade.Reload reload = reload(stack, ctx.getLevel().registryAccess());
        Paid paid = dynamo(stack, reload.aversio(), ctx.getLevel().registryAccess());
        int aversio = paid.jarPoints();
        int shots = reload.shots();
        if (aversio <= 0) {
            if (stack.getOrDefault(TBRevolver.SHOTS.get(), 0) >= shots) {
                ctx.getLevel().playSound(null, ctx.getClickedPos(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
                return InteractionResult.FAIL;
            }
            paid.apply(stack);
            stack.remove(TBRevolver.ALCHEMY_PRIMAL.get());
            stack.set(TBRevolver.SHOTS.get(), shots);
            ctx.getLevel().playSound(null, ctx.getClickedPos(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResult.SUCCESS;
        }
        Holder<IAspect> weapon = Aspects.resolve(ctx.getLevel(), TTAspects.AVERSIO);
        int points = aversio;
        Optional<RevolverUpgrade.Alchemy> alchemy = alchemy(stack, ctx.getLevel().registryAccess());
        boolean broken = false;
        if (!jar.holds(weapon, aversio) && alchemy.isPresent()) {
            // Alchemium: the first essentia in the block with enough points, broken down into primals.
            int p = cost(aversio, alchemy.get());
            for (var e : jar.getAspects().entries()) {
                if (p <= e.amount()) {
                    weapon = e.aspect();
                    points = p;
                    broken = true;
                    break;
                }
            }
        }
        if (stack.getOrDefault(TBRevolver.SHOTS.get(), 0) >= shots || !jar.holds(weapon, points) || !jar.drain(weapon, points)) {
            ctx.getLevel().playSound(null, ctx.getClickedPos(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResult.FAIL;
        }
        paid.apply(stack);
        notePrimal(stack, weapon, broken, ctx.getLevel().getRandom());
        stack.set(TBRevolver.SHOTS.get(), shots);
        ctx.getLevel().playSound(null, ctx.getClickedPos(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        if (!(source.getWeaponItem() instanceof ItemStack stack) || target.level().isClientSide()) return 0.0F;
        float bonus = 0.0F;
        for (Applied a : upgrades(stack, target.level().registryAccess())) bonus += a.upgrade().gun().meleePerLevel() * a.level();
        return bonus;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        wear(stack, 2, attacker, EquipmentSlot.MAINHAND);
    }

    /** Wears the gun. When that breaks it, its jars and frame go back to the one holding it. */
    private static void wear(ItemStack stack, int amount, LivingEntity holder, EquipmentSlot slot) {
        ItemStack before = stack.copy();
        stack.hurtAndBreak(amount, holder, slot);
        if (!stack.isEmpty() || !(holder.level() instanceof ServerLevel server)) return;
        List<ItemStack> parts = new ArrayList<>(jars(before));
        parts.add(frameItem(before, server.registryAccess()));
        for (ItemStack part : parts) {
            if (part.isEmpty()) continue;
            if (holder instanceof Player player) player.getInventory().placeItemBackInInventory(part);
            else holder.spawnAtLocation(part);
        }
    }

    /** Whether a gun carries jars, a frame or upgrades, which would be lost if it were used up to repair another. */
    public static boolean fitted(ItemStack stack) {
        if (!(stack.getItem() instanceof RevolverItem)) return false;
        for (ItemStack jar : jars(stack)) if (!jar.isEmpty()) return true;
        for (var slot : TBRevolver.SLOT_COMPONENTS.values()) {
            Level level = stack.get(slot.get());
            if (level != null && !level.empty()) return true;
        }
        return false;
    }

    /** Two guns make one better gun in the crafting grid only while neither is fitted out. */
    @Override
    public boolean isRepairable(ItemStack stack) {
        return super.isRepairable(stack) && !fitted(stack);
    }

    /** The same at the grindstone and the anvil, where one gun is used up on the other. */
    static void registerRepairGuards() {
        NeoForge.EVENT_BUS.addListener((GrindstoneEvent.OnPlaceItem event) -> {
            if (event.getTopItem().getItem() instanceof RevolverItem && event.getBottomItem().getItem() instanceof RevolverItem
                    && (fitted(event.getTopItem()) || fitted(event.getBottomItem()))) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((AnvilUpdateEvent event) -> {
            if (event.getLeft().getItem() instanceof RevolverItem && fitted(event.getRight())) event.setCanceled(true);
        });
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide() || !stack.isDamaged() || !(entity instanceof LivingEntity)) return;
        for (Applied a : upgrades(stack, level.registryAccess())) {
            int interval = a.upgrade().gun().repairInterval();
            if (interval > 0 && entity.tickCount % Math.max(1, interval / a.level()) == 0) stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
        out.add(Component.translatable("item.thaumaturgicbases.revolver.shots", stack.getOrDefault(TBRevolver.SHOTS.get(), 0))
                .withStyle(ChatFormatting.GRAY));
        if (stack.has(TBRevolver.ENERGY.get())) {
            out.add(Component.translatable("item.thaumaturgicbases.revolver.energy", energy(stack)).withStyle(ChatFormatting.GRAY));
        }
        for (var c : TBRevolver.SLOT_COMPONENTS.values()) {
            Level l = stack.get(c.get());
            if (l == null || l.empty()) continue;
            var name = Component.translatable("revolver_upgrade." + l.upgrade().getNamespace() + "." + l.upgrade().getPath());
            boolean frame = c == TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT);
            if (!frame) name.append(" ").append(Component.translatable("enchantment.level." + l.level()));
            out.add(name.withStyle(frame ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE));
        }
    }
}
