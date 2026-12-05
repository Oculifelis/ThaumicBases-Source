package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** The ukulele model as a held item: neck up the item's y axis with the grip at the centre, soundboard facing +z. */
public class UkuleleItemRenderer extends BlockEntityWithoutLevelRenderer {
    public UkuleleItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack item, ItemDisplayContext context, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        UkuleleModel model = UkuleleClient.model(UkulelePlaying.name(item));
        if (model == null) return;
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        stack.pushPose();
        stack.translate(0.5F, 0.5F, 0.5F);
        stack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(0, 1, 0, 1, 0, 0, 0, 0, -1)));
        stack.translate(-11.5F / 16, 0, 1.5F / 16);
        model.renderHeld(stack, buffers, left, light, overlay, item.hasFoil());
        stack.popPose();
    }
}
