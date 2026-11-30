package com.twoi.combatdoll.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** One articulated animal and one UV atlas shared by the item, mount and titan. */
public final class CangshengAxolotlModel {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "two_i_combat_doll", "textures/entity/cangsheng_axolotl_skin.png");
    private static final Rig RIG = loadRig();
    private static final ModelPart ROOT = RIG.root.part;
    private static final ModelPart BODY = ROOT.getChild("body");
    private static final ModelPart HEAD = BODY.getChild("head");
    private static final ModelPart HIND = BODY.getChild("hind");
    private static final ModelPart JAW = HEAD.getChild("jaw");
    private static final ModelPart MOUTH = HEAD.getChild("mouth");
    private static final ModelPart OPEN_MOUTH = HEAD.getChild("open_mouth");
    private static final ModelPart LEFT_EYE = HEAD.getChild("left_eye");
    private static final ModelPart RIGHT_EYE = HEAD.getChild("right_eye");
    private static final ModelPart LEFT_FRONT = BODY.getChild("left_front_leg");
    private static final ModelPart RIGHT_FRONT = BODY.getChild("right_front_leg");
    private static final ModelPart LEFT_HIND = BODY.getChild("left_hind_leg");
    private static final ModelPart RIGHT_HIND = BODY.getChild("right_hind_leg");
    private static final ModelPart[] PARTS = ROOT.getAllParts().toArray(ModelPart[]::new);
    private static final ModelPart[] TAILS = tailParts();
    private static final ModelPart[] FRONDS = frondParts();
    private static final Mesh RIDGE_HIGH = RIG.ridgeHigh;
    private static final Mesh RIDGE_LOW = RIG.ridgeLow;
    private static int vertices;

    private CangshengAxolotlModel() {
    }

    public static int lastVertices() {
        return vertices;
    }

    public static void renderScene(PoseStack pose, MultiBufferSource buffers, int light,
                                   float time, float attack, float roar) {
        renderScene(pose,buffers,light,time,attack,roar,0);
    }

    static void renderScene(PoseStack pose, MultiBufferSource buffers, int light,
                            float time, float attack, float roar, float stride) {
        renderLiving(pose, buffers, light, time, stride, 0, attack, roar, 0, 1, 0, true);
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, float time,
                              float motion, float hop, float attack, float roar, float carried) {
        renderLiving(pose, buffers, light, time, motion, hop, attack, roar, carried, 1, 0, carried <= 0);
    }

    public static void renderLiving(PoseStack pose, MultiBufferSource buffers, int light, float time,
                                    float motion, float hop, float attack, float roar, float carried,
                                    float emerge, float recall) {
        renderLiving(pose, buffers, light, time, motion, hop, attack, roar, carried, emerge, recall, carried <= 0);
    }

    public static void renderLiving(PoseStack pose, MultiBufferSource buffers, int light, float time,
                                    float motion, float hop, float attack, float roar, float carried,
                                    float emerge, float recall, boolean titan) {
        for (ModelPart part : PARTS) {
            part.resetPose();
        }

        float crouch = bell(attack, .01F, .25F, .48F);
        float spring = bell(attack, .46F, .66F, .80F);
        float land = bell(attack, .76F, .84F, .99F);
        float breath = Mth.sin(time * .075F);
        float open = Mth.clamp(roar, 0, 1);
        float asleep = 1 - smooth(.15F, .8F, emerge);
        float gather = smooth(.08F, .65F, recall);
        float stand = smooth(.40F, .96F, emerge);
        float watch = frac(time / 232F);
        float glance = smooth(.08F, .12F, watch) - smooth(.32F, .36F, watch)
                - smooth(.55F, .59F, watch) + smooth(.79F, .83F, watch);
        float curious = (bell(watch, .10F, .22F, .38F) + bell(watch, .58F, .68F, .82F) * .65F)
                * (1 - open) * (1 - asleep);
        float sniffCycle = frac(time / 173F);
        float sniff = bell(sniffCycle, .53F, .55F, .59F) + bell(sniffCycle, .60F, .62F, .66F) * .55F;

        BODY.xRot = -spring * .21F + crouch * .10F + land * .09F + asleep * .07F + gather * .07F;
        BODY.zRot = Mth.sin(time * .24F) * motion * .045F;
        BODY.yScale = 1 + breath * .026F - open * .031F;
        HIND.yRot = Mth.sin(time * .12F - 1.1F) * (.041F + motion * .065F);
        HEAD.xRot = -open * .22F + breath * .022F - curious * .11F - sniff * .051F
                - carried * .020F + asleep * .26F - gather * .11F;
        HEAD.yRot = glance * (.112F + carried * .075F) + Mth.sin(time * .025F) * .026F + gather * .36F;
        HEAD.zRot = glance * curious * (.071F + carried * .037F) + Mth.sin(time * .033F) * .014F;
        JAW.xRot = open * .44F + Math.max(0, breath) * .023F + sniff * .021F;
        JAW.y += open * .22F;
        JAW.visible = open > .15F;
        MOUTH.visible = !JAW.visible;
        MOUTH.xScale = 1 + curious * .076F + carried * .035F;
        OPEN_MOUTH.visible = JAW.visible;
        OPEN_MOUTH.yScale = .66F + open * .82F;
        OPEN_MOUTH.xScale = .83F + open * .22F;

        float blinkCycle = frac(time / 181F);
        float blink = Math.max(bell(blinkCycle, .77F, .783F, .805F),
                bell(blinkCycle, .825F, .838F, .857F) * .82F);
        float rest = bell(watch, .38F, .43F, .50F) * .22F * (1 - open);
        eye(LEFT_EYE, -1, glance, curious, blink, rest, asleep);
        eye(RIGHT_EYE, 1, glance, curious, blink, rest, asleep);

        float kick = Mth.sin(time * .30F) * motion * .44F;
        float fold = spring * .73F + gather * .91F + carried * .14F;
        leg(LEFT_FRONT, kick - fold, .07F, -.12F - gather * .23F, stand, open);
        leg(RIGHT_FRONT, -kick - fold, -.07F, .12F + gather * .23F, stand, open);
        leg(LEFT_HIND, -kick + fold * .62F, .16F, -.13F - gather * .27F, stand, 0);
        leg(RIGHT_HIND, kick + fold * .62F, -.16F, .13F + gather * .27F, stand, 0);

        for (int i = 0; i < FRONDS.length; i++) {
            ModelPart branch = FRONDS[i];
            int side = i < 3 ? -1 : 1;
            int tier = i % 3;
            branch.yRot += side * (.08F + tier * .045F + Mth.sin(time * .10F - tier * .62F) * .083F
                    + asleep * .35F - open * .30F - curious * .062F);
            branch.zRot += side * (Mth.sin(time * .096F + tier * .86F) * .060F - open * .14F
                    + curious * .075F + sniff * .074F);
            branch.xRot += Mth.sin(time * .071F - tier * .63F) * .059F + sniff * (.065F - tier * .017F);
        }
        for (int i = 0; i < TAILS.length; i++) {
            ModelPart tail = TAILS[i];
            tail.yRot = Mth.sin(time * .104F - i * .64F)
                    * (.081F + i * .038F + motion * .135F + carried * .067F) + gather * (.17F + i * .080F);
            tail.xRot = Mth.sin(time * .071F - i * .51F) * .043F + spring * .085F - gather * (.07F + i * .028F);
            tail.zRot = Mth.sin(time * .059F - i * .5F) * .023F;
        }

        boolean low = TwoIArcanaRenderer.quality() == 1;
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float lift = RIG.feetLift + breath * .009F + Math.max(0, hop) * .13F - crouch * .058F - land * .046F
                - (1 - stand) * .11F - gather * .025F;
        pose.pushPose();
        pose.translate(0, lift, 0);
        pose.scale(1 + land * .054F, 1 - land * .076F, 1 + land * .032F);
        pose.scale(RIG.scale, -RIG.scale, RIG.scale);
        Mesh ridge = !titan ? Mesh.EMPTY : low ? RIDGE_LOW : RIDGE_HIGH;
        vertices = RIG.root.render(pose, out, light, low, ridge);
        pose.popPose();
    }

    private static void leg(ModelPart leg, float x, float y, float z, float stand, float roar) {
        leg.xRot = x;
        leg.yRot = y;
        leg.zRot = z + (leg.x > 0 ? 1 : -1) * (1 - stand) * .41F;
        leg.getChild("ankle").xRot = -x * .47F + roar * .14F;
    }

    private static void eye(ModelPart eye, int side, float glance, float curious, float blink, float rest, float asleep) {
        eye.x += glance * .15F;
        eye.y -= curious * .067F;
        eye.yScale = Math.max(.067F, 1 - blink * .96F - rest - asleep * .89F);
        eye.zRot = side * curious * .042F;
    }

    private static float frac(float value) {
        return value - (float) Math.floor(value);
    }

    private static float smooth(float start, float end, float x) {
        float p = Mth.clamp((x - start) / (end - start), 0, 1);
        return p * p * (3 - 2 * p);
    }

    private static float bell(float x, float start, float peak, float end) {
        if (x <= start || x >= end) return 0;
        float p = x < peak ? (x - start) / (peak - start) : (end - x) / (end - peak);
        return p * p * (3 - 2 * p);
    }

    private static ModelPart[] tailParts() {
        ModelPart[] tails = new ModelPart[5];
        ModelPart parent = HIND;
        for (int i = 0; i < tails.length; i++) {
            parent = parent.getChild("tail_" + i);
            tails[i] = parent;
        }
        return tails;
    }

    private static ModelPart[] frondParts() {
        ModelPart[] fronds = new ModelPart[6];
        for (int i = 0; i < fronds.length; i++) {
            fronds[i] = HEAD.getChild("frond_" + i);
        }
        return fronds;
    }

    private record Rig(Node root, Mesh ridgeHigh, Mesh ridgeLow, float scale, float feetLift) {
    }

    private record Node(ModelPart part, Mesh high, Mesh low, Map<String, Node> children, boolean body) {
        int render(PoseStack pose, VertexConsumer out, int light, boolean reduced, Mesh ridge) {
            if (!part.visible) return 0;
            pose.pushPose();
            part.translateAndRotate(pose);
            int count = (reduced ? low : high).render(pose, out, light);
            if (body) count += ridge.render(pose, out, light);
            for (Node child : children.values()) {
                count += child.render(pose, out, light, reduced, ridge);
            }
            pose.popPose();
            return count;
        }
    }

    private static Rig loadRig() {
        String path = "/assets/two_i_combat_doll/models/entity/cangsheng_rig.json";
        try (var stream = CangshengAxolotlModel.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            var rig = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (rig.get("format").getAsInt() != 2) throw new IllegalStateException("Unsupported Cangsheng rig format");
            MeshDefinition definition = new MeshDefinition();
            Map<String, PartDefinition> parts = new LinkedHashMap<>();
            parts.put("root", definition.getRoot());
            var specs = rig.getAsJsonArray("nodes");
            for (var spec : specs) {
                var node = spec.getAsJsonObject();
                JsonArray p = node.getAsJsonArray("pose");
                var part = parts.get(node.get("parent").getAsString()).addOrReplaceChild(
                        node.get("name").getAsString(), CubeListBuilder.create(), PartPose.offsetAndRotation(
                                number(p, 0), number(p, 1), number(p, 2), number(p, 3), number(p, 4), number(p, 5)));
                parts.put(node.get("path").getAsString(), part);
            }
            ModelPart model = LayerDefinition.create(definition, rig.get("texture_width").getAsInt(),
                    rig.get("texture_height").getAsInt()).bakeRoot();
            Node root = new Node(model, Mesh.EMPTY, Mesh.EMPTY, new LinkedHashMap<>(), false);
            Map<String, Node> meshes = new LinkedHashMap<>();
            meshes.put("root", root);
            for (var spec : specs) {
                var node = spec.getAsJsonObject();
                Node parent = meshes.get(node.get("parent").getAsString());
                String name = node.get("name").getAsString();
                Mesh high = mesh(node.getAsJsonArray("vertices"));
                Mesh low = node.has("vertices_low") ? mesh(node.getAsJsonArray("vertices_low")) : high;
                Node child = new Node(parent.part.getChild(name), high, low, new LinkedHashMap<>(), name.equals("body"));
                parent.children.put(name, child);
                meshes.put(node.get("path").getAsString(), child);
            }
            return new Rig(root, mesh(rig.getAsJsonArray("ridge_high")), mesh(rig.getAsJsonArray("ridge_low")),
                    rig.get("model_scale").getAsFloat(), rig.get("feet_lift").getAsFloat());
        } catch (Exception error) {
            throw new IllegalStateException("Unable to load Cangsheng model " + path, error);
        }
    }

    private static float number(JsonArray row, int index) {
        return row.get(index).getAsFloat();
    }

    private static Mesh mesh(JsonArray rows) {
        if (rows.size() == 0) return Mesh.EMPTY;
        if (rows.size() % 4 != 0) throw new IllegalStateException("Cangsheng model requires quads");
        Vertex[] data = new Vertex[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            JsonArray row = rows.get(i).getAsJsonArray();
            data[i] = new Vertex(number(row, 0) / 16, number(row, 1) / 16, number(row, 2) / 16,
                    number(row, 3), number(row, 4), number(row, 5), number(row, 6), number(row, 7), -1);
        }
        return new Mesh(data);
    }

    private record Vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, int color) {
        void render(PoseStack.Pose pose, VertexConsumer out, int light) {
            out.addVertex(pose.pose(), x, y, z).setColor(color).setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    private record Mesh(Vertex[] data) {
        private static final Mesh EMPTY = new Mesh(new Vertex[0]);

        int render(PoseStack pose, VertexConsumer out, int light) {
            PoseStack.Pose transform = pose.last();
            for (Vertex vertex : data) {
                vertex.render(transform, out, light);
            }
            return data.length;
        }
    }
}
