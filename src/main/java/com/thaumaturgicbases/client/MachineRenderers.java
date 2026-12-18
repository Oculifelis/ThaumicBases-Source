package com.thaumaturgicbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.block.OverchanterBlockEntity;
import com.thaumaturgicbases.node.NodeManipulatorBlockEntity;
import com.thaumaturgicbases.node.TBNodes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** The Overchanter's item on its cushion and the Node Manipulator's focus colour. */
final class MachineRenderers {
    private MachineRenderers() {
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.OVERCHANTER)) event.registerBlockEntityRenderer(TBDevices.OVERCHANTER_BE.get(), OverchanterRenderer::new);
    }

    /** Tint index 0 on the manipulator's focus faces: the fitted focus's colour. */
    static void tints(RegisterColorHandlersEvent.Block event) {
        if (!com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.NODE_TOOLS)) return;
        event.register((state, level, pos, tintIndex) -> {
            Minecraft mc = Minecraft.getInstance();
            if (tintIndex == 0 && level != null && pos != null && mc.level != null
                    && level.getBlockEntity(pos) instanceof NodeManipulatorBlockEntity be) {
                return 0xFF000000 | be.focusColor(mc.level.registryAccess());
            }
            return 0xFFFFFFFF;
        }, TBNodes.NODE_MANIPULATOR.get());
    }

    /** The stored item turns slowly above the cushion, 20.5 px up. */
    static final class OverchanterRenderer implements BlockEntityRenderer<OverchanterBlockEntity> {
        private final ItemRenderer items;

        OverchanterRenderer(BlockEntityRendererProvider.Context context) {
            this.items = context.getItemRenderer();
        }

        @Override
        public void render(OverchanterBlockEntity be, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            ItemStack stack = be.shownItem();
            if (stack.isEmpty() || be.getLevel() == null) {
                return;
            }
            float angle = ((be.getLevel().getGameTime() % 360L) + partialTicks) % 360.0F;
            pose.pushPose();
            pose.translate(0.5F, 20.5F / 16.0F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.scale(0.55F, 0.55F, 0.55F);
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
            pose.popPose();
        }

        /** The item sits above the block, so the block alone would cull it too early. */
        @Override
        public AABB getRenderBoundingBox(OverchanterBlockEntity be) {
            return new AABB(be.getBlockPos()).expandTowards(0, 1, 0);
        }
    }
}
