package com.thaumaturgicbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.block.OverchanterBlockEntity;
import com.thaumaturgicbases.node.NodeManipulatorBlockEntity;
import com.thaumaturgicbases.node.TBNodes;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jspecify.annotations.Nullable;

/** The Overchanter's item on its cushion and the Node Manipulator's focus colour. */
final class MachineRenderers {
    private MachineRenderers() {
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.OVERCHANTER)) event.registerBlockEntityRenderer(TBDevices.OVERCHANTER_BE.get(), OverchanterRenderer::new);
    }

    static void tints(RegisterColorHandlersEvent.BlockTintSources event) {
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.NODE_TOOLS)) event.register(List.of(new FocusTint()), TBNodes.NODE_MANIPULATOR.get());
    }

    static final class ItemState extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float angle;
    }

    /** The stored item turns slowly above the cushion, 20.5 px up. */
    static final class OverchanterRenderer implements BlockEntityRenderer<OverchanterBlockEntity, ItemState> {
        private final ItemModelResolver items;

        OverchanterRenderer(BlockEntityRendererProvider.Context context) {
            this.items = context.itemModelResolver();
        }

        @Override
        public ItemState createRenderState() {
            return new ItemState();
        }

        @Override
        public void extractRenderState(OverchanterBlockEntity be, ItemState state, float partialTicks, Vec3 camera,
                ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
            BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, crumbling);
            state.item.clear();
            if (!be.shownItem().isEmpty() && be.getLevel() != null) {
                items.updateForTopItem(state.item, be.shownItem(), ItemDisplayContext.FIXED, be.getLevel(), null, (int) be.getBlockPos().asLong());
                state.angle = ((be.getLevel().getGameTime() % 360L) + partialTicks) % 360.0F;
            }
        }

        @Override
        public void submit(ItemState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.item.isEmpty()) {
                return;
            }
            pose.pushPose();
            pose.translate(0.5F, 20.5F / 16.0F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(state.angle));
            pose.scale(0.55F, 0.55F, 0.55F);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /** Tint index 0 on the manipulator's focus faces: the fitted focus's colour. */
    record FocusTint() implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            return 0xFFFFFFFF;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && level.getBlockEntity(pos) instanceof NodeManipulatorBlockEntity be) {
                return 0xFF000000 | be.focusColor(mc.level.registryAccess());
            }
            return color(state);
        }
    }
}
