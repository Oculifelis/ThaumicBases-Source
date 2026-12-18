package com.thaumaturgicbases.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicbases.TBBloodyMess;
import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

/**
 * The 3D thauminite armour and bloody robes. Each suit's parts come from {@code assets/thaumaturgicbases/tb_geo/<suit>.json}
 * (part, parent bone, slot, pivot, rotation in degrees applied Z*Y*X, boxes with texture offsets and inflate); a worn
 * piece shows the parts of its slot, drawn with the suit's texture and then its glow texture at full brightness.
 * Babies keep the flat equipment layers. Robe parts may follow the pose: {@code collar} tips back with the head,
 * {@code front} and {@code back} swing with the legs and hang plumb when the body leans.
 */
public final class GeoArmor {
    static final GeoArmor THAUMINITE = new GeoArmor("thauminite_armor", 128, 96);
    static final GeoArmor BLOODY = new GeoArmor("bloody", 128, 64);
    private static final String[] BONES = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    private final String name;
    private final int texWidth, texHeight;
    final Identifier texture, glow;
    private final Map<EquipmentSlot, SuitModel> models = new EnumMap<>(EquipmentSlot.class);
    private @Nullable JsonObject geo;

    private GeoArmor(String name, int texWidth, int texHeight) {
        this.name = name;
        this.texWidth = texWidth;
        this.texHeight = texHeight;
        this.texture = ThaumaturgicBases.id("textures/entity/armor/" + name + ".png");
        this.glow = ThaumaturgicBases.id("textures/entity/armor/" + name + "_glow.png");
    }

    private static Map<Item, GeoArmor> suits() {
        Map<Item, GeoArmor> map = new HashMap<>();
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.THAUMINITE_GEAR)) {
            for (Item item : List.of(TBRegistry.THAUMINITE_HELMET.get(), TBRegistry.THAUMINITE_CHESTPLATE.get(),
                    TBRegistry.THAUMINITE_LEGGINGS.get(), TBRegistry.THAUMINITE_BOOTS.get())) {
                map.put(item, THAUMINITE);
            }
        }
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.BLOODY_MESS)) {
            for (Item item : List.of(TBBloodyMess.BLOODY_CHEST.get(), TBBloodyMess.BLOODY_LEGS.get(), TBBloodyMess.BLOODY_BOOTS.get())) {
                map.put(item, BLOODY);
            }
        }
        return map;
    }

    private static @Nullable Map<Item, GeoArmor> byItem;

    static @Nullable GeoArmor of(ItemStack stack) {
        if (byItem == null) byItem = suits();
        return stack.isEmpty() ? null : byItem.get(stack.getItem());
    }

    private static @Nullable EquipmentSlot slotOf(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable == null ? null : equippable.slot();
    }

    SuitModel model(EquipmentSlot slot) {
        return models.computeIfAbsent(slot, s -> new SuitModel(bake(), this, s));
    }

    private JsonObject geo() {
        if (geo == null) {
            String path = "/assets/" + ThaumaturgicBases.MODID + "/tb_geo/" + name + ".json";
            try (InputStream in = GeoArmor.class.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("missing " + path);
                geo = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return geo;
    }

    private static float f(JsonArray a, int i) {
        return a.get(i).getAsFloat();
    }

    private static String parentOf(JsonObject part) {
        return part.has("bone") ? part.get("bone").getAsString() : part.get("parent").getAsString();
    }

    /** Empty humanoid bones (HumanoidModel needs them, with a hat under the head) carrying the suit's parts. */
    private ModelPart bake() {
        JsonObject geo = geo();
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> defs = new HashMap<>();
        JsonObject bones = geo.getAsJsonObject("bones");
        for (String bone : BONES) {
            JsonArray at = bones.getAsJsonArray(bone);
            defs.put(bone, root.addOrReplaceChild(bone, CubeListBuilder.create(), PartPose.offset(f(at, 0), f(at, 1), f(at, 2))));
        }
        defs.get("head").addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        List<JsonObject> left = new ArrayList<>();
        geo.getAsJsonArray("parts").forEach(e -> left.add(e.getAsJsonObject()));
        while (!left.isEmpty()) {  // a part may hang from another part, so place parents first
            int before = left.size();
            left.removeIf(part -> {
                PartDefinition parent = defs.get(parentOf(part));
                if (parent == null) return false;
                CubeListBuilder cubes = CubeListBuilder.create();
                for (JsonElement c : part.getAsJsonArray("cubes")) {
                    JsonObject cube = c.getAsJsonObject();
                    JsonArray o = cube.getAsJsonArray("origin"), s = cube.getAsJsonArray("size"), uv = cube.getAsJsonArray("uv");
                    cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt())
                            .addBox(f(o, 0), f(o, 1), f(o, 2), f(s, 0), f(s, 1), f(s, 2), new CubeDeformation(cube.get("inflate").getAsFloat()));
                }
                JsonArray p = part.getAsJsonArray("pivot"), r = part.getAsJsonArray("rot_deg");
                float rad = (float) (Math.PI / 180.0);
                defs.put(part.get("name").getAsString(), parent.addOrReplaceChild(part.get("name").getAsString(), cubes,
                        PartPose.offsetAndRotation(f(p, 0), f(p, 1), f(p, 2), f(r, 0) * rad, f(r, 1) * rad, f(r, 2) * rad)));
                return true;
            });
            if (left.size() == before) throw new IllegalStateException(name + ": parts with no parent " + left);
        }
        return LayerDefinition.create(mesh, texWidth, texHeight).bakeRoot();
    }

    /** One suit piece: the parts of one slot visible, the pose read from the wearer's render state. */
    static final class SuitModel extends HumanoidModel<HumanoidRenderState> {
        private final List<ModelPart> collar = new ArrayList<>(), front = new ArrayList<>(), back = new ArrayList<>();
        final GeoArmor suit;

        SuitModel(ModelPart root, GeoArmor suit, EquipmentSlot slot) {
            super(root, RenderTypes::armorCutoutNoCull);
            this.suit = suit;
            Map<String, ModelPart> parts = new LinkedHashMap<>();
            for (String bone : BONES) parts.put(bone, root.getChild(bone));
            List<JsonObject> left = new ArrayList<>();
            suit.geo().getAsJsonArray("parts").forEach(e -> left.add(e.getAsJsonObject()));
            while (!left.isEmpty()) {
                left.removeIf(part -> {
                    ModelPart parent = parts.get(parentOf(part));
                    if (parent == null) return false;
                    ModelPart mp = parent.getChild(part.get("name").getAsString());
                    parts.put(part.get("name").getAsString(), mp);
                    mp.visible = slot.getName().equals(part.get("slot").getAsString());
                    JsonElement follow = part.get("follow");
                    if (mp.visible && follow != null && !follow.isJsonNull()) {
                        switch (follow.getAsString()) {
                            case "collar" -> collar.add(mp);
                            case "front" -> front.add(mp);
                            case "back" -> back.add(mp);
                            default -> { }
                        }
                    }
                    return true;
                });
            }
        }

        @Override
        public void setupAnim(HumanoidRenderState state) {
            super.setupAnim(state);
            float tip = Math.min(head.xRot - body.xRot, 0.0F);
            for (ModelPart p : collar) p.xRot = p.getInitialPose().xRot() + tip;
            float legsFwd = Math.min(Math.min(rightLeg.xRot, leftLeg.xRot), 0.0F);
            float legsBack = Math.max(Math.max(rightLeg.xRot, leftLeg.xRot), 0.0F);
            for (ModelPart p : front) p.xRot = legsFwd - 1.3F * body.xRot;
            for (ModelPart p : back) p.xRot = legsBack - body.xRot;
        }
    }

    public static void extensions(RegisterClientExtensionsEvent event) {
        IClientItemExtensions ext = new IClientItemExtensions() {
            @Override
            public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType layerType, Model original) {
                GeoArmor suit = of(stack);
                EquipmentSlot slot = slotOf(stack);
                if (suit == null || slot == null || layerType == EquipmentClientInfo.LayerType.HUMANOID_BABY) return original;
                return suit.model(slot);
            }

            @Override
            public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer, Identifier fallback) {
                GeoArmor suit = of(stack);
                return suit == null || type == EquipmentClientInfo.LayerType.HUMANOID_BABY ? fallback : suit.texture;
            }
        };
        Map<Item, GeoArmor> worn = suits();
        if (!worn.isEmpty()) event.registerItem(ext, worn.keySet().toArray(Item[]::new));
    }

    /**
     * The glow pass, called by EquipmentGlowMixin right after the equipment renderer has drawn a worn piece, with the model
     * it drew. Only a suit model gets a glow, so the glow shows exactly where the suit itself was drawn.
     */
    public static void glow(Model<?> drawn, Object state, PoseStack pose, SubmitNodeCollector collector, int outlineColor, int order) {
        if (!(drawn instanceof SuitModel model) || !(state instanceof HumanoidRenderState hs)) return;
        collector.order(order + 8).submitModel(model, hs, pose, RenderTypes.eyes(model.suit.glow), 0xF000F0,
                OverlayTexture.NO_OVERLAY, outlineColor, null);
    }
}
