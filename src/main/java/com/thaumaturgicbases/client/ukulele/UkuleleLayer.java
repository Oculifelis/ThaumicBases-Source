package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** The ukulele in the arms of a playing player. */
public class UkuleleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final Map<String, UkuleleModel> models;

    public UkuleleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
        super(parent);
        this.models = UkuleleModel.bakeAll(models);
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        UkulelePlaying playing = state.getRenderData(UkulelePlaying.KEY);
        if (playing == null) return;
        stack.pushPose();
        getParentModel().root().translateAndRotate(stack);
        getParentModel().body.translateAndRotate(stack);
        models.get(playing.name()).submit(stack, collector, playing.pose(), light, LivingEntityRenderer.getOverlayCoords(state, 0), state.outlineColor);
        stack.popPose();
    }
}
