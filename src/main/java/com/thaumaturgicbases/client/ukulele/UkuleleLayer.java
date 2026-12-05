package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** The ukulele in the arms of a playing player. */
public class UkuleleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public UkuleleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float headYaw, float headPitch) {
        UkulelePlaying playing = UkulelePlaying.of(player, partialTick);
        UkuleleModel model = playing == null ? null : UkuleleClient.model(playing.name());
        if (model == null) return;
        stack.pushPose();
        getParentModel().body.translateAndRotate(stack);
        model.render(stack, buffers, playing.pose(), light, LivingEntityRenderer.getOverlayCoords(player, 0));
        stack.popPose();
    }
}
