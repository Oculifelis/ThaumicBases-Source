package com.thaumaturgicbases.revolver;

import com.thaumaturgicbases.ThaumaturgicBases;
import io.netty.buffer.ByteBuf;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Which mouse button fires the guns. Each player picks it in the client config ({@code fire_button}, left by default)
 * and the client tells the server on joining and whenever the setting changes.
 * <ul>
 * <li>Left: the attack key fires the main-hand gun, or the off-hand gun while the main hand is empty or its gun is
 * cooling down, and never swings, mines or hits with a gun. The use key keeps sneaking (ammo jars), mode changes and
 * Capacitor charging. An off-hand gun next to any other main-hand item still fires with the use key.</li>
 * <li>Right: the use key fires, as before.</li>
 * </ul>
 * A player the server has not heard from (fake players, machines that use items) fires with the use key.
 */
public final class GunButtons {
    private GunButtons() {
    }

    /** Server side: players who fire with the attack key. */
    private static final Set<UUID> LEFT = ConcurrentHashMap.newKeySet();
    /** Client side: this player's own pick, set by the client setup. */
    private static volatile BooleanSupplier clientLeft = () -> false;

    public static void init(IEventBus modBus) {
        modBus.addListener(GunButtons::payloads);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> LEFT.remove(e.getEntity().getUUID()));
    }

    public static void clientPick(BooleanSupplier left) {
        clientLeft = left;
    }

    /** Whether {@code player} fires with the attack key. */
    public static boolean left(Player player) {
        return player.level().isClientSide ? clientLeft.getAsBoolean() : LEFT.contains(player.getUUID());
    }

    /** Server side: records the player's pick. */
    public static void setLeft(Player player, boolean left) {
        if (left) LEFT.add(player.getUUID());
        else LEFT.remove(player.getUUID());
    }

    public static boolean isGun(ItemStack stack) {
        return stack.getItem() instanceof RevolverItem;
    }

    /** Whether a plain use of the gun in {@code hand} fires it, given the player's button. */
    public static boolean firesOnUse(Player player, InteractionHand hand) {
        if (!left(player)) return true;
        ItemStack main = player.getMainHandItem();
        return hand == InteractionHand.OFF_HAND && !isGun(main) && !main.isEmpty();
    }

    /**
     * With the left button: the hand the attack key fires, or null when the attack key works as usual. The main hand
     * when it holds a gun (also while it cools down, so the key still never swings it), the off hand when the main gun
     * is cooling and the off-hand gun is ready, or when the main hand is empty.
     */
    public static InteractionHand attackHand(Player player) {
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        if (isGun(main)) {
            boolean offReady = isGun(off) && !GunCooldown.cooling(off, player.level());
            return GunCooldown.cooling(main, player.level()) && offReady ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        }
        return main.isEmpty() && isGun(off) ? InteractionHand.OFF_HAND : null;
    }

    /** Server side of the attack key: fires the gun in {@code hand} if the attack key may fire it and it is ready. */
    public static InteractionResult attackFire(Player player, InteractionHand hand) {
        if (attackHand(player) != hand) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (GunCooldown.cooling(stack, player.level())) return InteractionResult.FAIL;
        return RevolverItem.fire(player.level(), player, hand).getResult();
    }

    /** Client to server: fire the gun in this hand (attack key). */
    public record Fire(InteractionHand hand) implements CustomPacketPayload {
        public static final Type<Fire> TYPE = new Type<>(ThaumaturgicBases.id("fire_gun"));
        public static final StreamCodec<ByteBuf, Fire> CODEC = ByteBufCodecs.BOOL.map(
                off -> new Fire(off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND), f -> f.hand == InteractionHand.OFF_HAND);

        @Override
        public Type<Fire> type() {
            return TYPE;
        }
    }

    /** Client to server: the player's fire button. */
    public record Button(boolean left) implements CustomPacketPayload {
        public static final Type<Button> TYPE = new Type<>(ThaumaturgicBases.id("fire_button"));
        public static final StreamCodec<ByteBuf, Button> CODEC = ByteBufCodecs.BOOL.map(Button::new, Button::left);

        @Override
        public Type<Button> type() {
            return TYPE;
        }
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Fire.TYPE, Fire.CODEC, (Fire p, IPayloadContext c) -> attackFire(c.player(), p.hand()));
        r.playToServer(Button.TYPE, Button.CODEC, (Button p, IPayloadContext c) -> setLeft(c.player(), p.left()));
    }
}
