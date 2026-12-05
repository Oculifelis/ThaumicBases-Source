package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.item.UkuleleItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the ukuleles in hand and the player strumming one, in third and first person. */
public final class UkuleleClient {
    private static final Map<PlayerModelType, Arms> ARMS = new EnumMap<>(PlayerModelType.class);
    private static Map<String, UkuleleModel> models = Map.of();

    private record Arms(ModelPart right, ModelPart left) {
    }

    private UkuleleClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            for (String name : UkuleleModel.names()) e.registerLayerDefinition(UkuleleModel.layer(name), () -> UkuleleModel.create(name));
        });
        modBus.addListener(RegisterSpecialModelRendererEvent.class, e -> e.register(UkuleleModel.id("ukulele"), UkuleleItemRenderer.Unbaked.CODEC));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, UkuleleClient::addLayers);
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                extract(avatar, state);
            }
        }));
        NeoForge.EVENT_BUS.addListener(UkuleleClient::renderHand);
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet set = event.getEntityModels();
        models = UkuleleModel.bakeAll(set);
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<?> player = event.getPlayerRenderer(type);
            if (player != null) player.addLayer(new UkuleleLayer(player, set));
            ModelPart root = set.bakeLayer(type == PlayerModelType.SLIM ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER);
            ARMS.put(type, new Arms(still(root.getChild("right_arm")), still(root.getChild("left_arm"))));
        }
    }

    private static ModelPart still(ModelPart arm) {
        arm.setPos(0, 0, 0);
        arm.setRotation(0, 0, 0);
        return arm;
    }

    private static void extract(Avatar avatar, AvatarRenderState state) {
        UkulelePlaying playing = UkulelePlaying.of(avatar, false, state.partialTick, state.skin.model() == PlayerModelType.SLIM);
        state.setRenderData(UkulelePlaying.KEY, playing);
        if (playing == null) return;
        state.rightArmPose = state.leftArmPose = UkuleleArmPose.PLAYING.getValue();
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.attackTime = 0;
    }

    private static void renderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getUseItem().getItem() instanceof UkuleleItem)) return;
        PlayerModelType type = player.getSkin().model();
        UkulelePlaying playing = UkulelePlaying.of(player, true, event.getPartialTick(), type == PlayerModelType.SLIM);
        UkuleleModel model = playing == null ? null : models.get(playing.name());
        if (model == null) return;
        event.setCanceled(true);
        if (event.getHand() != player.getUsedItemHand()) return;

        PoseStack stack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        float rise = 1 - Math.min(1, player.getTicksUsingItem(event.getPartialTick()) / 5);
        stack.pushPose();
        stack.mulPose(new Quaternionf().rotationZ((float) Math.PI));
        stack.translate(0, (4 + 6 * rise * rise) / 16, 0);
        model.submit(stack, collector, playing.pose(), light, OverlayTexture.NO_OVERLAY, 0);
        if (!player.isInvisible()) {
            Arms arms = ARMS.get(type);
            RenderType skin = RenderTypes.entityTranslucent(player.getSkin().body().texturePath());
            arms.right.getChild("right_sleeve").visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
            arms.left.getChild("left_sleeve").visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            arm(stack, collector, arms.right, playing.pose().right, playing.pose().rightPos, skin, light);
            arm(stack, collector, arms.left, playing.pose().left, playing.pose().leftPos, skin, light);
        }
        stack.popPose();
    }

    /** One arm, drawn longer towards the shoulder so its end never shows on screen. */
    private static void arm(PoseStack stack, SubmitNodeCollector collector, ModelPart arm, Matrix3f rot, Vector3f pos, RenderType skin, int light) {
        stack.pushPose();
        UkuleleModel.move(stack, rot, pos);
        stack.translate(0, 10 / 16.0F, 0);
        stack.scale(1, 1.45F, 1);
        stack.translate(0, -10 / 16.0F, 0);
        collector.submitModelPart(arm, stack, skin, light, OverlayTexture.NO_OVERLAY, null);
        stack.popPose();
    }
}
