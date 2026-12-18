package com.thaumaturgicbases.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.client.GeoArmor;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The 3D suits' glow is drawn right after the equipment renderer draws the suit, with the model it drew, so the glow
 * shows only where the armour itself shows.
 */
@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentGlowMixin {
    @Shadow @Final private EquipmentAssetManager equipmentAssets;

    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;"
            + "Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V", at = @At("TAIL"))
    private void thaumaturgicbases$suitGlow(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> asset, Model<?> model,
            Object state, ItemStack stack, PoseStack pose, SubmitNodeCollector collector, int light, Identifier playerTexture,
            int outlineColor, int order, CallbackInfo ci) {
        if (equipmentAssets.get(asset).getLayers(layerType).isEmpty()) return;
        GeoArmor.glow(model, state, pose, collector, outlineColor, order);
    }
}
