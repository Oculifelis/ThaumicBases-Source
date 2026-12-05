package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.item.UkuleleItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the ukuleles in hand and the player strumming one, in third and first person. */
public final class UkuleleClient {
    private static final Map<PlayerSkin.Model, Arms> ARMS = new EnumMap<>(PlayerSkin.Model.class);
    private static Map<String, UkuleleModel> models = Map.of();

    private record Arms(ModelPart right, ModelPart rightSleeve, ModelPart left, ModelPart leftSleeve) {
    }

    private UkuleleClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            for (String name : UkuleleModel.names()) e.registerLayerDefinition(UkuleleModel.layer(name), () -> UkuleleModel.create(name));
        });
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new UkuleleItemRenderer();
                return renderer;
            }
        }, BuiltInRegistries.ITEM.stream().filter(UkuleleItem.class::isInstance).toArray(Item[]::new)));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, UkuleleClient::addLayers);
        NeoForge.EVENT_BUS.addListener(UkuleleClient::renderHand);
    }

    static UkuleleModel model(String name) {
        return models.get(name);
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet set = event.getEntityModels();
        models = UkuleleModel.bakeAll(set);
        for (PlayerSkin.Model type : event.getSkins()) {
            if (event.getSkin(type) instanceof PlayerRenderer player) player.addLayer(new UkuleleLayer(player));
            ModelPart root = set.bakeLayer(type == PlayerSkin.Model.SLIM ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER);
            ARMS.put(type, new Arms(still(root.getChild("right_arm")), still(root.getChild("right_sleeve")),
                    still(root.getChild("left_arm")), still(root.getChild("left_sleeve"))));
        }
    }

    private static ModelPart still(ModelPart arm) {
        arm.setPos(0, 0, 0);
        arm.setRotation(0, 0, 0);
        return arm;
    }

    /** Puts the arms of a playing player on the ukulele, after the game has posed the rest. */
    public static void pose(PlayerModel<?> model, AbstractClientPlayer player, float partialTick) {
        UkulelePlaying playing = UkulelePlaying.of(player, partialTick);
        if (playing == null) return;
        model.body.yRot = 0;
        model.jacket.copyFrom(model.body);
        set(model.rightArm, model.rightSleeve, playing.pose().right, playing.pose().rightPos, model.crouching);
        set(model.leftArm, model.leftSleeve, playing.pose().left, playing.pose().leftPos, model.crouching);
        model.head.xRot += playing.pose().nod;
        model.hat.copyFrom(model.head);
    }

    private static void set(ModelPart arm, ModelPart sleeve, Matrix3f rot, Vector3f pos, boolean crouching) {
        Matrix3f r = new Matrix3f(rot);
        Vector3f p = new Vector3f(pos);
        if (crouching) {
            r.rotateLocalX(0.5F);
            p.rotateX(0.5F).add(0, 3.2F, 0);
        }
        Vector3f e = r.getEulerAnglesZYX(new Vector3f());
        arm.setPos(p.x, p.y, p.z);
        arm.setRotation(e.x, e.y, e.z);
        sleeve.copyFrom(arm);
    }

    private static void renderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getUseItem().getItem() instanceof UkuleleItem)) return;
        PlayerSkin.Model type = player.getSkin().model();
        UkulelePlaying playing = UkulelePlaying.of(player, true, event.getPartialTick(), type == PlayerSkin.Model.SLIM);
        UkuleleModel model = playing == null ? null : models.get(playing.name());
        if (model == null) return;
        event.setCanceled(true);
        if (event.getHand() != player.getUsedItemHand()) return;

        PoseStack stack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float rise = 1 - Math.min(1, (player.getTicksUsingItem() + event.getPartialTick()) / 5);
        stack.pushPose();
        stack.mulPose(new Quaternionf().rotationZ((float) Math.PI));
        stack.translate(0, (4 + 6 * rise * rise) / 16, 0);
        model.render(stack, buffers, playing.pose(), light, OverlayTexture.NO_OVERLAY);
        if (!player.isInvisible()) {
            Arms arms = ARMS.get(type);
            RenderType skin = RenderType.entityTranslucent(player.getSkin().texture());
            arms.rightSleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
            arms.leftSleeve.visible = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            arm(stack, buffers, arms.right, arms.rightSleeve, playing.pose().right, playing.pose().rightPos, skin, light);
            arm(stack, buffers, arms.left, arms.leftSleeve, playing.pose().left, playing.pose().leftPos, skin, light);
        }
        stack.popPose();
    }

    /** One arm, drawn longer towards the shoulder so its end never shows on screen. */
    private static void arm(PoseStack stack, MultiBufferSource buffers, ModelPart arm, ModelPart sleeve, Matrix3f rot, Vector3f pos, RenderType skin, int light) {
        stack.pushPose();
        UkuleleModel.move(stack, rot, pos);
        stack.translate(0, 10 / 16.0F, 0);
        stack.scale(1, 1.45F, 1);
        stack.translate(0, -10 / 16.0F, 0);
        arm.render(stack, buffers.getBuffer(skin), light, OverlayTexture.NO_OVERLAY);
        sleeve.render(stack, buffers.getBuffer(skin), light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
