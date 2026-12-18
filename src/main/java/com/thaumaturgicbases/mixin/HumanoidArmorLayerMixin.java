package com.thaumaturgicbases.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.client.GeoArmor;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The 3D suits are drawn with their own texture, then their glow, where the armour layer draws a worn piece; the glow
 * shows only where the armour itself shows.
 */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin {
    @Inject(method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I"
            + "Lnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), cancellable = true)
    private void thaumaturgicbases$suit(PoseStack pose, MultiBufferSource buffers, int light, Model model, int color,
            ResourceLocation texture, CallbackInfo ci) {
        if (GeoArmor.draw(model, pose, buffers, light, color)) ci.cancel();
    }
}
