package com.thaumaturgicbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the revolver and the musket are held, whatever their frame. Third person: the gun arm straight out ({@link RevolverPose}). First person: the gun sits where
 * vanilla holds an item, shown by its model's first-person display, and the player's arm is a fist closed on the grip with
 * the forearm along the barrel, turned a little out about the grip.
 * A musket has the other fist under its fore end too, when that hand is empty.
 * A shot kicks gun and arm up and back, then they settle.
 */
public final class RevolverHold {
    /** The model's first-person display (translation px, rotation degrees, scale), as in models/item/revolver/. */
    private static final float[] FP_DISPLAY = {-0.743F, 4.663F, -6.625F, -90.0F, 84.0F, 90.0F, 0.8203F};
    /** The middle of the grip's top face in the model (px), where it meets the frame. */
    private static final Vector3f GRIP_TOP = new Vector3f(4.85F, 5.0F, 8.0F);
    /** The middle of the underside of the musket's fore end (px), where the other fist closes. */
    private static final Vector3f FORE_END = new Vector3f(16.0F, 5.25F, 8.0F);
    /** The other arm's turn in (yaw) and down (pitch) about the fore end, degrees. */
    private static final float FORE_YAW = -30.0F, FORE_PITCH = 25.0F;
    /** The arm's turn out (yaw) and down (pitch) about the grip, degrees. */
    private static final float GUN_YAW = 15.0F, GUN_PITCH = 0.0F;
    /**
     * The vanilla hand as a fist, in pixels: FIST_H from its top face to its bottom face; the grip's top lies GRIP_DEPTH
     * inside the top face, GRIP_Y back from the fist's end.
     */
    private static final float FIST_H = 4.0F, GRIP_Y = 0.8F, GRIP_DEPTH = -0.15F, FORE_Y = 2.0F, FORE_DEPTH = 0.0F;
    /** Shot kick at its peak: up and back (blocks), muzzle up (degrees). */
    private static final float KICK_UP = 0.04F, KICK_BACK = 0.16F, KICK_PITCH = 9.0F;

    /** Ticks since the held gun last lost a shot. */
    private static int sinceShot = 100;
    private static int lastShots, lastSlot = -1;

    public static void extensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return stack.is(TBRevolver.MUSKET.get()) ? RevolverPose.musketPose() : RevolverPose.pose();
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float pt, float equip, float swing) {
                if (player.isScoping()) return false;
                place(pose, player, arm, pt, equip);
                return true;
            }
        }, guns());
    }

    /** The guns held with the revolver pose: the revolver, the musket and the awakened revolver when Thaumic Tinkerer adds it. */
    private static net.minecraft.world.item.Item[] guns() {
        java.util.List<net.minecraft.world.item.Item> out = new java.util.ArrayList<>(java.util.List.of(TBRevolver.REVOLVER.get(), TBRevolver.MUSKET.get()));
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(com.thaumaturgicbases.ThaumaturgicBases.id("awakened_ichorium_revolver"))
                .ifPresent(out::add);
        return out.toArray(net.minecraft.world.item.Item[]::new);
    }

    public static void tick(ClientTickEvent.Post event) {
        if (sinceShot < 100) sinceShot++;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        ItemStack stack = player.getMainHandItem();
        int slot = stack.getItem() instanceof RevolverItem ? player.getInventory().getSelectedSlot() : -1;
        int shots = slot < 0 ? 0 : stack.getOrDefault(TBRevolver.SHOTS.get(), 0);
        if (slot >= 0 && slot == lastSlot && shots < lastShots) sinceShot = 0;
        lastSlot = slot;
        lastShots = shots;
    }

    /** Vanilla's held-item spot, lowered while the gun is drawn, then the shot kick. */
    private static void place(PoseStack pose, AbstractClientPlayer player, HumanoidArm arm, float pt, float equip) {
        float inv = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        pose.translate(inv * 0.56F, -0.52F + equip * -0.6F, -0.72F);
        float k = kick(player, arm, pt);
        pose.translate(0.0F, k * KICK_UP, k * KICK_BACK);
        pose.mulPose(Axis.XP.rotationDegrees(k * KICK_PITCH));
    }

    /** The player's fist on the grip, and the other on a musket's fore end. Vanilla still draws the gun itself after this. */
    public static void render(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof RevolverItem)) return;
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isScoping() || player.isInvisible()) return;
        HumanoidArm main = player.getMainArm();
        boolean left = main == HumanoidArm.LEFT;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        place(pose, player, main, event.getPartialTick(), event.getEquipProgress());
        fist(event, player, main, left, GRIP_TOP, GUN_YAW, GUN_PITCH, GRIP_Y, GRIP_DEPTH);
        if (stack.is(TBRevolver.MUSKET.get()) && player.getOffhandItem().isEmpty()) {
            fist(event, player, main.getOpposite(), left, FORE_END, FORE_YAW, FORE_PITCH, FORE_Y, FORE_DEPTH);
        }
        pose.popPose();
    }

    /**
     * One fist closed on {@code at} (px in the model): its top face under that point, the forearm along the barrel, turned by
     * yaw and pitch about the point. With the gun in the left hand ({@code mirror}) the whole hold is the right hand's
     * mirrored across the view, as the gun's left-hand display is: the fist is placed in that mirror and then mirrored
     * back, so it is not drawn inside out.
     */
    private static void fist(RenderHandEvent event, AbstractClientPlayer player, HumanoidArm arm, boolean mirror, Vector3f at, float yaw, float pitch,
            float back, float depth) {
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (mirror) pose.scale(-1.0F, 1.0F, 1.0F);
        // the point's frame: y along the barrel, z toward the gun's top
        Vector3f g = modelPoint(at);
        pose.translate(g.x, g.y, g.z);
        pose.mulPose(new Quaternionf().rotationXYZ((float) Math.toRadians(FP_DISPLAY[3]), (float) Math.toRadians(FP_DISPLAY[4]),
            (float) Math.toRadians(FP_DISPLAY[5])));
        pose.mulPose(new Matrix4f(0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(0.0F, back / 16.0F, -(FIST_H / 2.0F - depth) / 16.0F);
        if (mirror) pose.scale(-1.0F, 1.0F, 1.0F);
        boolean right = arm == HumanoidArm.RIGHT;
        pose.translate((right ? 6.0F : -6.0F) / 16.0F, -12.0F / 16.0F, 0.0F);
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        var skin = player.getSkin().body().texturePath();
        SubmitNodeCollector out = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        if (right) {
            renderer.renderRightHand(pose, out, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE), player);
        } else {
            renderer.renderLeftHand(pose, out, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE), player);
        }
        pose.popPose();
    }

    /** Where {@code at} lands from the right hand's pose (blocks): a point of the model (px) with its first-person display applied. */
    private static Vector3f modelPoint(Vector3f at) {
        float[] d = FP_DISPLAY;
        Matrix4f m = new Matrix4f()
            .translate(d[0] / 16.0F, d[1] / 16.0F, d[2] / 16.0F)
            .rotateXYZ((float) Math.toRadians(d[3]), (float) Math.toRadians(d[4]), (float) Math.toRadians(d[5]))
            .scale(d[6])
            .translate(-0.5F, -0.5F, -0.5F);
        return m.transformPosition(new Vector3f(at).div(16.0F));
    }

    /** 0 at rest, up to about 0.85 just after a shot, settling in about half a second. Only the main hand kicks. */
    private static float kick(AbstractClientPlayer player, HumanoidArm arm, float pt) {
        float since = sinceShot + pt;
        if (arm != player.getMainArm() || since >= 20.0F) return 0.0F;
        return (float) Math.exp(-since * 0.65F) * Math.min(1.0F, since * 3.0F + 0.2F);
    }

    private RevolverHold() {}
}
