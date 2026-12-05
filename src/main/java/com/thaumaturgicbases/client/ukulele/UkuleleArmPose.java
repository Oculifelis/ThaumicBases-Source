package com.thaumaturgicbases.client.ukulele;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** The arm pose of a playing player (META-INF/enumextensions.json). */
public final class UkuleleArmPose {
    public static final EnumProxy<HumanoidModel.ArmPose> PLAYING = new EnumProxy<>(HumanoidModel.ArmPose.class, true, true,
            (IArmPoseTransformer) UkuleleArmPose::apply);

    private UkuleleArmPose() {
    }

    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        UkulelePlaying playing = state.getRenderData(UkulelePlaying.KEY);
        if (playing == null) return;
        set(model.rightArm, playing.pose().right, playing.pose().rightPos, state, 1);
        set(model.leftArm, playing.pose().left, playing.pose().leftPos, state, -1);
        model.head.xRot += playing.pose().nod;
    }

    /** The game adds its idle sway and crouch lean to the arms afterwards, so both are taken off here. */
    private static void set(ModelPart part, Matrix3f rot, Vector3f pos, HumanoidRenderState state, int side) {
        Matrix3f r = new Matrix3f(rot);
        Vector3f p = new Vector3f(pos);
        if (state.isCrouching) {
            r.rotateLocalX(0.5F);
            p.rotateX(0.5F);
        }
        Vector3f e = r.getEulerAnglesZYX(new Vector3f());
        part.setPos(p.x, p.y, p.z);
        part.setRotation(e.x - side * Mth.sin(state.ageInTicks * 0.067F) * 0.05F - (state.isCrouching ? 0.4F : 0), e.y,
                e.z - side * (Mth.cos(state.ageInTicks * 0.09F) * 0.05F + 0.05F));
    }
}
