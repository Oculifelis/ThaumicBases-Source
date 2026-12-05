package com.thaumaturgicbases.revolver;

import net.minecraft.world.InteractionResultHolder;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.thaumaturgicbases.revolver.TBRevolver.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
        int shots = frame(stack, registries).shots();
        RevolverUpgrade.Reload override = null;
        for (Applied a : upgrades(stack, registries)) {
            if (a.upgrade().reload().isPresent()) override = a.upgrade().reload().get();
            shots += a.upgrade().extraShotsPerLevel() * a.level();
        }
        return override != null ? override : new RevolverUpgrade.Reload(1, shots);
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
        for (int i = 0; i < jars.size(); i++) if (aversio(jars.get(i), registries) >= need) return i;
        return -1;
    }

    /** Reloads an empty revolver from its own jars (TB's jar slot). A creative jar is never used up. */
    private static boolean reloadFromJars(ItemStack stack, net.minecraft.world.level.Level level) {
        RevolverUpgrade.Reload reload = reload(stack, level.registryAccess());
        NonNullList<ItemStack> jars = jars(stack);
        int slot = activeJar(jars, reload.aversio(), level.registryAccess());
        if (slot < 0) return false;
        ItemStack jar = jars.get(slot);
        if (!jar.is(TTItems.JAR_CREATIVE.get())) {
            AspectList left = jar.get(TTDataComponents.ESSENTIA_CONTENTS.get()).contents()
                    .reduce(Aspects.resolve(level, TTAspects.AVERSIO), reload.aversio());
            if (left.isEmpty()) jar.remove(TTDataComponents.ESSENTIA_CONTENTS.get());
            else jar.set(TTDataComponents.ESSENTIA_CONTENTS.get(), new EssentiaList(left));
            stack.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(jars));
        }
        stack.set(TBRevolver.SHOTS.get(), reload.shots());
        return true;
    }

    public record Applied(ResourceLocation id, RevolverUpgrade upgrade, int level) {
    }

    @Override
    public InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) {
                int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
                sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new AmmoJarMenu(id, inv, slot), stack.getHoverName()), buf -> buf.writeVarInt(slot));
            }
            return InteractionResultHolder.success(stack);
        }
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        int shots = stack.getOrDefault(TBRevolver.SHOTS.get(), 0);
        player.getCooldowns().addCooldown(this, frame(stack, level.registryAccess()).delay());
        float cost = frame(stack, level.registryAccess()).emptyCost();
        if (shots <= 0 && cost <= 0.0F && reloadFromJars(stack, level)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.RELOAD.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResultHolder.success(stack);
        }
        if (shots <= 0 && !(cost > 0.0F && bleed(server, player, cost))) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResultHolder.fail(stack);
        }
        RevolverBullet bullet = new RevolverBullet(server, player, stack);
        server.addFreshEntity(bullet);
        stack.set(TBRevolver.SHOTS.get(), Math.max(0, shots - 1));
        stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), TBRevolver.SHOT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResultHolder.consume(stack);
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
        if (player == null || !player.isShiftKeyDown()
                || !(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof IAspectContainer jar)) {
            return InteractionResult.PASS;
        }
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        RevolverUpgrade.Reload reload = reload(stack, ctx.getLevel().registryAccess());
        int aversio = reload.aversio();
        int shots = reload.shots();
        Holder<IAspect> weapon = Aspects.resolve(ctx.getLevel(), TTAspects.AVERSIO);
        if (stack.getOrDefault(TBRevolver.SHOTS.get(), 0) >= shots || !jar.holds(weapon, aversio) || !jar.drain(weapon, aversio)) {
            ctx.getLevel().playSound(null, ctx.getClickedPos(), TBRevolver.NO_AMMO.get(), SoundSource.PLAYERS, 1.0F, 2.0F);
            return InteractionResult.FAIL;
        }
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
        stack.hurtAndBreak(2, attacker, EquipmentSlot.MAINHAND);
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
