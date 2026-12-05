package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/** The ukulele model as a held item: neck up the item's y axis with the grip at the centre, soundboard facing +z. */
public class UkuleleItemRenderer implements NoDataSpecialModelRenderer {
    private final UkuleleModel model;
    private final boolean left;

    private UkuleleItemRenderer(UkuleleModel model, boolean left) {
        this.model = model;
        this.left = left;
    }

    private static void frame(PoseStack stack) {
        stack.translate(0.5F, 0.5F, 0.5F);
        stack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(0, 1, 0, 1, 0, 0, 0, 0, -1)));
        stack.translate(-11.5F / 16, 0, 1.5F / 16);
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        stack.pushPose();
        frame(stack);
        model.submitHeld(stack, collector, left, light, overlay, foil, outline);
        stack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        PoseStack stack = new PoseStack();
        frame(stack);
        model.body.getExtentsForGui(stack, output);
    }

    public record Unbaked(String ukulele, boolean left) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("ukulele").forGetter(Unbaked::ukulele),
                Codec.BOOL.optionalFieldOf("left", false).forGetter(Unbaked::left)
        ).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public UkuleleItemRenderer bake(SpecialModelRenderer.BakingContext context) {
            return new UkuleleItemRenderer(UkuleleModel.bake(context.entityModelSet(), ukulele), left);
        }
    }
}
