package com.thaumaturgicbases.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** The third-person holds. Revolver: the gun arm straight out along the look, the other arm left at the side. Musket: both arms on it. */
public final class RevolverPose {
    public static final EnumProxy<HumanoidModel.ArmPose> PISTOL = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            (IArmPoseTransformer) RevolverPose::pistol);

    public static final EnumProxy<HumanoidModel.ArmPose> MUSKET = new EnumProxy<>(HumanoidModel.ArmPose.class, true, true,
            (IArmPoseTransformer) RevolverPose::musket);

    private static void pistol(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        ModelPart a = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        a.xRot = model.head.xRot - Mth.HALF_PI;
        a.yRot = model.head.yRot + (arm == HumanoidArm.RIGHT ? -0.08F : 0.08F);
        a.zRot = 0.0F;
    }

    private static void musket(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart grip = right ? model.rightArm : model.leftArm, fore = right ? model.leftArm : model.rightArm;
        float s = right ? 1.0F : -1.0F;
        grip.xRot = model.head.xRot - 1.42F;
        grip.yRot = model.head.yRot - s * 0.12F;
        grip.zRot = 0.0F;
        fore.xRot = model.head.xRot - 1.45F;
        fore.yRot = model.head.yRot + s * 0.62F;
        fore.zRot = 0.0F;
    }

    public static HumanoidModel.ArmPose musketPose() {
        return MUSKET.getValue();
    }

    public static HumanoidModel.ArmPose pose() {
        return PISTOL.getValue();
    }

    private RevolverPose() {}
}
