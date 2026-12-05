package com.thaumaturgicbases.client.ukulele;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The ukulele as boxes, one texel to the pixel: neck along +x, soundboard facing -z. The charm hangs from the body and is
 * the emblem of the item sprite, one box per run of pixels.
 */
public final class UkuleleModel {
    private static final Map<String, String[]> EMBLEMS = new LinkedHashMap<>();

    static {
        EMBLEMS.put("knowledge", new String[] {".#####.", "#######", "#######", "#######", "#######", "#######", ".#####."});
        EMBLEMS.put("calming", new String[] {"..###..", "..###..", "...#...", ".#####.", "#######", "#######", ".#####."});
        EMBLEMS.put("lightning", new String[] {"...##", "..##.", ".###.", "#####", "..##.", ".##..", "##..."});
        EMBLEMS.put("resistance", new String[] {"#######", "#######", "#######", "#######", ".#####.", "..###..", "...#..."});
        EMBLEMS.put("buffing", new String[] {".#####.", "#######", "#######", "#######", "#######", ".#####.", "..###.."});
        EMBLEMS.put("confusion", new String[] {"##...##", ".##.##.", ".......", "#.....#", "##...##", ".#####.", "..###.."});
        EMBLEMS.put("growth", new String[] {"..###..", ".#####.", "#######", ".#####.", "..###..", ".#.#.#.", "..###.."});
        EMBLEMS.put("love", new String[] {".##.##.", "#######", "#######", "#######", ".#####.", "..###..", "...#..."});
    }

    final ModelPart body;
    final ModelPart charm;
    private final RenderType type;

    private UkuleleModel(ModelPart root, RenderType type) {
        body = root.getChild("body");
        charm = root.getChild("charm");
        this.type = type;
    }

    public static Iterable<String> names() {
        return EMBLEMS.keySet();
    }

    public static boolean exists(String name) {
        return EMBLEMS.containsKey(name);
    }

    public static UkuleleModel bake(EntityModelSet models, String name) {
        return new UkuleleModel(models.bakeLayer(layer(name)), RenderTypes.entityCutout(id("textures/entity/ukulele/" + name + ".png")));
    }

    public static Map<String, UkuleleModel> bakeAll(EntityModelSet models) {
        Map<String, UkuleleModel> all = new LinkedHashMap<>();
        for (String name : names()) all.put(name, bake(models, name));
        return all;
    }

    public static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(id("ukulele_" + name), "main");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ThaumaturgicBases.MODID, path);
    }

    public static LayerDefinition create(String name) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(1, -4, -1.5F, 4, 8, 3)
                .texOffs(14, 0).addBox(0, -3, -1.5F, 1, 6, 3)
                .texOffs(22, 0).addBox(6, -3, -1.5F, 3, 6, 3)
                .texOffs(34, 0).addBox(5, -2, -1.5F, 1, 4, 3)
                .texOffs(42, 0).addBox(9, -1, -2, 7, 2, 1), PartPose.ZERO);
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(42, 3).addBox(0, -2, -0.5F, 3, 4, 1)
                .texOffs(50, 3).addBox(0, -3, -0.5F, 1, 1, 1)
                .texOffs(50, 3).addBox(2, -3, -0.5F, 1, 1, 1)
                .texOffs(54, 3).addBox(0, 2, -0.5F, 1, 1, 1)
                .texOffs(54, 3).addBox(2, 2, -0.5F, 1, 1, 1),
                PartPose.offsetAndRotation(16, 0, -1.4F, 0, (float) Math.toRadians(-14), 0));
        CubeListBuilder charm = CubeListBuilder.create().texOffs(58, 3).addBox(-0.3F, 0, -0.3F, 0.6F, 1.6F, 0.6F);
        String[] emblem = EMBLEMS.get(name);
        for (int row = 0; row < emblem.length; row++) {
            String line = emblem[row];
            for (int x = 0, u = 0; x < line.length(); x++) {
                int w = 0;
                while (x + w < line.length() && line.charAt(x + w) == '#') w++;
                if (w == 0) continue;
                charm.texOffs(u, 12 + 2 * row).addBox(x - line.length() / 2.0F, 1.4F + row, -0.5F, w, 1, 1);
                u += 2 * w + 2;
                x += w;
            }
        }
        mesh.getRoot().addOrReplaceChild("charm", charm, PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** The ukulele being played. */
    public void submit(PoseStack stack, SubmitNodeCollector collector, UkulelePose pose, int light, int overlay, int outline) {
        stack.pushPose();
        move(stack, pose.uke, pose.ukePos);
        part(stack, collector, body, UkulelePose.SCALE, light, overlay, false, outline);
        stack.popPose();
        stack.pushPose();
        move(stack, pose.charm, pose.charmPos);
        part(stack, collector, charm, UkulelePose.SCALE, light, overlay, false, outline);
        stack.popPose();
    }

    /** The ukulele only held. The charm hangs to the ground when the body is held low in that hand. */
    public void submitHeld(PoseStack stack, SubmitNodeCollector collector, boolean left, int light, int overlay, boolean foil, int outline) {
        part(stack, collector, body, 1, light, overlay, foil, outline);
        stack.pushPose();
        stack.translate(1 / 16.0F, (left ? 3.6F : -3.6F) / 16, -0.6F / 16);
        stack.mulPose(new Quaternionf().rotationZ((float) Math.atan2(0.8, left ? 0.6 : -0.6)).rotateY((float) Math.toRadians(-18)));
        part(stack, collector, charm, 1, light, overlay, foil, outline);
        stack.popPose();
    }

    private void part(PoseStack stack, SubmitNodeCollector collector, ModelPart part, float scale, int light, int overlay, boolean foil, int outline) {
        stack.scale(scale, scale, scale);
        collector.submitModelPart(part, stack, type, light, overlay, null, false, foil, -1, null, outline);
    }

    static void move(PoseStack stack, Matrix3f rot, Vector3f pos) {
        stack.translate(pos.x / 16, pos.y / 16, pos.z / 16);
        stack.mulPose(new Quaternionf().setFromNormalized(rot));
    }
}
