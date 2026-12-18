package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.mojang.authlib.GameProfile;
import com.thaumaturgicbases.compat.ironsartifice.IaaGunParts;
import com.thaumaturgicbases.compat.ironsartifice.IaaModifierRecipe;
import com.thaumaturgicbases.compat.ironsartifice.IaaShotMapping;
import com.thaumaturgicbases.revolver.GunHooks;
import com.thaumaturgicbases.revolver.GunHooks.ShotMods;
import com.thaumaturgicbases.revolver.RevolverBullet;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import io.redspace.irons_artifice.modifier.ModifierItem;
import io.redspace.irons_artifice.registry.IronsArtificeAttributes;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** The IAA checks that use IAA's own types. Only {@link IaaChecks} calls these, and only when IAA is loaded and on. */
final class IaaLiveChecks {
    private IaaLiveChecks() {
    }

    /** The mapping's own check over every loaded IAA modifier passes. */
    static void mappingSelfTest(GameTestHelper h) {
        int[] n = {0};
        List<String> fit = new ArrayList<>();
        List<String> refused = new ArrayList<>();
        List<String> fails = IaaShotMapping.selfTest(n, fit, refused);
        VerificationChecks.LOG.info("CHECKS irons_artifice mapping: {} modifiers, {} fit, {} refused, {} failures", n[0], fit.size(), refused.size(), fails.size());
        VerificationChecks.LOG.info("CHECKS irons_artifice fit: {}", fit);
        for (String r : refused) VerificationChecks.LOG.info("CHECKS irons_artifice refused: {}", r);
        h.assertTrue(n[0] > 0, "IAA has modifier items to check");
        h.assertTrue(fails.isEmpty(), "Mapping self-test failed: " + fails);
        h.assertTrue(!fit.isEmpty() && !refused.isEmpty(), "Some modifiers fit and some are refused, fit " + fit + ", refused " + refused);
        h.succeed();
    }

    /** Crafting a modifier onto the revolver fits it, and the next shot carries what it changes. */
    static void fitModifier(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Item damage = modifier(h, m -> m.damage() > 1.0F);
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        CraftingInput input = CraftingInput.of(2, 1, List.of(gun, new ItemStack(damage)));
        h.assertTrue(IaaModifierRecipe.INSTANCE.matches(input, level), "The revolver and a modifier make a fitting");
        ItemStack fitted = IaaModifierRecipe.INSTANCE.assemble(input);
        h.assertTrue(fitted.is(TBRevolver.REVOLVER.get()) && IaaGunParts.ids(fitted).equals(List.of(BuiltInRegistries.ITEM.getKey(damage))),
                "The fitted revolver lists the modifier, has " + IaaGunParts.ids(fitted));
        ServerPlayer player = shooter(h, "checks_iaa_fit");
        ShotMods mods = GunHooks.shotMods(fitted, player);
        h.assertTrue(mods.damage() > 1.0F, "The fitted shot hits harder, damage x" + mods.damage());
        RevolverBullet bullet = new RevolverBullet(level, player, fitted);
        h.assertTrue(bullet.mods().equals(mods), "The bullet carries the fitted modifier's numbers, has " + bullet.mods());
        RevolverBullet plain = new RevolverBullet(level, player, new ItemStack(TBRevolver.REVOLVER.get()));
        h.assertTrue(plain.mods().equals(ShotMods.NONE), "A plain revolver's bullet carries nothing, has " + plain.mods());
        bullet.discard();
        plain.discard();
        for (Item item : modifiers()) {
            if (IaaShotMapping.fits(item)) continue;
            h.assertTrue(!IaaModifierRecipe.INSTANCE.matches(CraftingInput.of(2, 1, List.of(new ItemStack(TBRevolver.REVOLVER.get()), new ItemStack(item))), level),
                    "A refused modifier makes no fitting: " + BuiltInRegistries.ITEM.getKey(item) + " (" + IaaShotMapping.whyNot(item) + ")");
            ItemStack forced = new ItemStack(TBRevolver.REVOLVER.get());
            IaaGunParts.set(forced, List.of(BuiltInRegistries.ITEM.getKey(item)));
            h.assertTrue(GunHooks.shotMods(forced, player).equals(ShotMods.NONE),
                    "A refused modifier written onto a gun does nothing: " + BuiltInRegistries.ITEM.getKey(item));
        }
        leave(h, player);
        h.succeed();
    }

    /** The revolver takes as many modifiers as IAA's Blackpowder Revolver; the gun alone in the grid gives the last one back. */
    static void slotsCapAndRemove(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        int slots = IaaGunParts.slots(gun);
        h.assertTrue(slots > 0, "The revolver has modifier slots, has " + slots);
        List<Item> mods = fittable();
        List<Identifier> ids = new ArrayList<>();
        for (int i = 0; i < slots; i++) {
            Item m = mods.get(i % mods.size());
            CraftingInput in = CraftingInput.of(2, 1, List.of(gun, new ItemStack(m)));
            h.assertTrue(IaaModifierRecipe.INSTANCE.matches(in, level), "Modifier " + (i + 1) + " of " + slots + " fits");
            gun = IaaModifierRecipe.INSTANCE.assemble(in);
            ids.add(BuiltInRegistries.ITEM.getKey(m));
        }
        h.assertTrue(IaaGunParts.ids(gun).equals(ids), "All " + slots + " modifiers are listed in order, has " + IaaGunParts.ids(gun));
        h.assertTrue(!IaaModifierRecipe.INSTANCE.matches(CraftingInput.of(2, 1, List.of(gun, new ItemStack(mods.get(0)))), level),
                "A full revolver takes no more");
        CraftingInput alone = CraftingInput.of(1, 1, List.of(gun));
        h.assertTrue(IaaModifierRecipe.INSTANCE.matches(alone, level), "The revolver alone takes a modifier off");
        ItemStack out = IaaModifierRecipe.INSTANCE.assemble(alone);
        h.assertTrue(IaaGunParts.ids(out).equals(ids.subList(0, ids.size() - 1)), "The last modifier comes off, has " + IaaGunParts.ids(out));
        ItemStack back = IaaModifierRecipe.INSTANCE.getRemainingItems(alone).get(0);
        h.assertTrue(back.is(BuiltInRegistries.ITEM.getValue(ids.getLast())), "The removed modifier is given back, got " + back);
        h.assertTrue(!IaaModifierRecipe.INSTANCE.matches(CraftingInput.of(1, 1, List.of(new ItemStack(TBRevolver.REVOLVER.get()))), level),
                "A revolver with no modifiers alone is no recipe");
        h.succeed();
    }

    /** An empty revolver with no Aversio reloads from IAA bullets in the inventory, one bullet a shot. */
    static void bulletReload(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_iaa_reload");
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.SHOTS.get(), 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        Item bullet = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IaaChecks.IAA, "bullet"));
        player.getInventory().setItem(9, new ItemStack(bullet, 20));
        int shots = RevolverItem.reload(gun, level.registryAccess()).shots();
        InteractionResult result = RevolverItem.fire(level, player, InteractionHand.MAIN_HAND);
        ItemStack held = player.getMainHandItem();
        h.assertTrue(result == InteractionResult.SUCCESS, "The pull reloads, got " + result);
        h.assertTrue(held.getOrDefault(TBRevolver.SHOTS.get(), 0) == shots, "The revolver holds " + shots + " shots, has "
                + held.getOrDefault(TBRevolver.SHOTS.get(), 0));
        h.assertTrue(player.getInventory().getItem(9).getCount() == 20 - shots, "One bullet a shot is used, " + player.getInventory().getItem(9).getCount() + " left");
        player.getInventory().setItem(9, ItemStack.EMPTY);
        held.set(TBRevolver.SHOTS.get(), 0);
        player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(held));
        h.assertTrue(RevolverItem.fire(level, player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "With no bullets and no Aversio nothing reloads");
        leave(h, player);
        h.succeed();
    }

    /** With IAA on, its parts stand in for some parts of the gun and frame infusions; the plain parts still work. */
    static void recipesOverridden(GameTestHelper h) {
        var recipes = h.getLevel().getServer().getRecipeManager();
        record Swap(String recipe, int index, String plain, String iaa) {
        }
        for (Swap s : List.of(new Swap("revolver", 1, "minecraft:gunpowder", "blackpowder"),
                new Swap("revolver", 11, "minecraft:redstone_torch", "clockwork_components"),
                new Swap("musket", 7, "minecraft:flint_and_steel", "simple_mechanical_components"),
                new Swap("revolver_frame_flintlock", 0, "minecraft:flint", "bullet"),
                new Swap("revolver_frame_blunderbuss", 0, "minecraft:fire_charge", "blackpowder"))) {
            var holder = recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("thaumaturgicbases", "infusion/" + s.recipe)));
            h.assertTrue(holder.isPresent() && holder.get().value() instanceof InfusionRecipe, "The " + s.recipe + " infusion loads");
            var part = ((InfusionRecipe) holder.get().value()).components().get(s.index);
            h.assertTrue(part.test(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(s.plain)))), s.recipe + " still takes " + s.plain);
            h.assertTrue(part.test(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IaaChecks.IAA, s.iaa)))),
                    s.recipe + " takes IAA " + s.iaa + " for " + s.plain);
        }
        h.succeed();
    }

    /** The shooter's IAA damage attribute raises our shot's damage; a plain shooter changes nothing. */
    static void shooterAttribute(GameTestHelper h) {
        ServerPlayer player = shooter(h, "checks_iaa_attribute");
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        h.assertTrue(IaaShotMapping.map(gun, player).equals(ShotMods.NONE), "A plain shooter maps to no change, got " + IaaShotMapping.map(gun, player));
        var instance = player.getAttribute(IronsArtificeAttributes.DAMAGE);
        h.assertTrue(instance != null, "Players have IAA's gun damage attribute");
        instance.addTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath(VerificationChecks.ID, "iaa_damage"), 0.5,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        float damage = IaaShotMapping.map(gun, player).damage();
        h.assertTrue(damage > 1.0F, "Half again the IAA gun damage raises the shot's damage, x" + damage);
        leave(h, player);
        h.succeed();
    }

    /** A fitted modifier that poisons on hit poisons a hit ravager (big enough to live through the shot). */
    static void poisonHit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Item fire = modifier(h, m -> m.poisonTicks() > 0);
        ServerPlayer player = shooter(h, "checks_iaa_fire");
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        IaaGunParts.set(gun, List.of(BuiltInRegistries.ITEM.getKey(fire)));
        gun.set(TBRevolver.SHOTS.get(), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        Ravager target = EntityType.RAVAGER.create(level, EntitySpawnReason.STRUCTURE);
        h.assertTrue(target != null, "Could not make a ravager");
        target.setPersistenceRequired();
        target.setNoAi(true);
        Vec3 at = h.absoluteVec(new Vec3(8.5, 0.0, 4.5));
        target.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(target);
        Vec3 eye = player.getEyePosition();
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(eye);
        player.setYRot((float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0));
        player.setYHeadRot(player.getYRot());
        player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
        h.startSequence().thenExecuteAfter(1, () -> h.assertTrue(RevolverItem.fire(level, player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                        "The fitted revolver fires"))
                .thenExecuteAfter(20, () -> {
                    h.assertTrue(target.getHealth() < target.getMaxHealth(), "The ravager is hit");
                    h.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "The hit ravager is poisoned");
                    target.discard();
                    leave(h, player);
                }).thenSucceed();
    }

    private static List<Item> modifiers() {
        List<Item> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof ModifierItem) out.add(item);
        return out;
    }

    private static List<Item> fittable() {
        List<Item> out = new ArrayList<>();
        for (Item item : modifiers()) if (IaaShotMapping.fits(item)) out.add(item);
        return out;
    }

    /** The first IAA modifier whose mapping on the revolver passes {@code test}. */
    private static Item modifier(GameTestHelper h, Predicate<ShotMods> test) {
        for (Item item : fittable()) {
            ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
            IaaGunParts.set(gun, List.of(BuiltInRegistries.ITEM.getKey(item)));
            if (test.test(IaaShotMapping.map(gun, null))) return item;
        }
        h.fail("No IAA modifier has the wanted effect");
        throw new IllegalStateException();
    }

    private static ServerPlayer shooter(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        level.addNewPlayer(player);
        Vec3 stand = h.absoluteVec(new Vec3(1.5, 0, 4.5));
        player.snapTo(stand.x, stand.y, stand.z, -90.0F, 0.0F);
        player.setYHeadRot(-90.0F);
        return player;
    }

    private static void leave(GameTestHelper h, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }
}
