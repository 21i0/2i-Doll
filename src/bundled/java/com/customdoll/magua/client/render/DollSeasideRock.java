package com.customdoll.magua.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** A small faceted dark slate seaside ledge. Geometry is a render-only prop. */
public final class DollSeasideRock {
    public static final float SEAT_HEIGHT=.36F;
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/deepslate.png");
    private static final Vector3f[] BASE={
        v(-.39F,.01F,-.26F),v(-.13F,0,-.39F),v(.25F,.015F,-.34F),v(.42F,.02F,-.13F),
        v(.38F,0,.19F),v(.12F,.01F,.36F),v(-.24F,.015F,.27F),v(-.45F,0,.06F)
    };
    private static final Vector3f[] SHOULDER={
        v(-.35F,.15F,-.27F),v(-.10F,.23F,-.31F),v(.29F,.12F,-.28F),v(.44F,.19F,-.07F),
        v(.34F,.22F,.15F),v(.14F,.14F,.27F),v(-.30F,.19F,.22F),v(-.42F,.25F,.03F)
    };
    private static final Vector3f[] TOP={
        v(-.25F,SEAT_HEIGHT,-.17F),v(-.08F,SEAT_HEIGHT,-.19F),v(.19F,SEAT_HEIGHT,-.16F),v(.29F,SEAT_HEIGHT,-.04F),
        v(.21F,SEAT_HEIGHT,.08F),v(.07F,SEAT_HEIGHT,.14F),v(-.17F,SEAT_HEIGHT,.13F),v(-.29F,SEAT_HEIGHT,.015F)
    };
    private static final int[] STONE={0xB3C3D4,0xCCD7E2,0xA4B4C6,0xBBCAD6,0xA4B4C8,0xB0C4D3,0xB8C8D8,0xCAD7E1};
    private static final Vector3f CENTER=v(0,SEAT_HEIGHT,0);
    private record Face(Vector3f a,Vector3f b,Vector3f c,Vector3f normal,int color) { }
    private static final java.util.List<Face> MESH=build();
    private DollSeasideRock() { }
    private static Vector3f v(float x,float y,float z) { return new Vector3f(x,y,z); }
    private static java.util.List<Face> build() {
        var faces=new java.util.ArrayList<Face>();
        for (int i=0;i<8;i++) {
            int next=(i+1)%8;
            faces.add(face(BASE[i],SHOULDER[i],BASE[next],STONE[i]));
            faces.add(face(BASE[next],SHOULDER[i],SHOULDER[next],STONE[next]));
            faces.add(face(SHOULDER[i],TOP[i],SHOULDER[next],STONE[next]));
            faces.add(face(SHOULDER[next],TOP[i],TOP[next],STONE[i]));
            faces.add(face(TOP[i],CENTER,TOP[next],i%2==0?0xD8E5EE:0xC6D5E3));
        }
        return java.util.List.copyOf(faces);
    }
    private static Face face(Vector3f a,Vector3f b,Vector3f c,int color) {
        Vector3f normal=new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
        return new Face(a,b,c,normal,color);
    }
    public static void render(PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var sink=buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        rock(pose.last(),sink,light,overlay);
        // Two smaller stones settle into the ledge's lower silhouette.
        pose.pushPose();
        pose.translate(-.40,0,.12);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(21));
        pose.scale(.32F,.31F,.42F);
        rock(pose.last(),sink,light,overlay);
        pose.popPose();
        pose.pushPose();
        pose.translate(.36,0,-.24);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-32));
        pose.scale(.34F,.22F,.34F);
        rock(pose.last(),sink,light,overlay);
        pose.popPose();
    }
    private static void rock(PoseStack.Pose pose,VertexConsumer sink,int light,int overlay) {
        for(var face:MESH) {
            vertex(pose,sink,face.a,face.normal,face.color,light,overlay);
            vertex(pose,sink,face.b,face.normal,face.color,light,overlay);
            vertex(pose,sink,face.c,face.normal,face.color,light,overlay);
            vertex(pose,sink,face.c,face.normal,face.color,light,overlay);
        }
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer sink,Vector3f point,Vector3f normal,
                               int color,int light,int overlay) {
        boolean top=Math.abs(normal.y)>.74F;
        float u=.5F+(Math.abs(normal.x)>Math.abs(normal.z)&&!top?point.z:point.x);
        float v=top?.5F+point.z:1-point.y*2.4F;
        sink.addVertex(pose,point.x,point.y,point.z)
            .setColor(color>>16&255,color>>8&255,color&255,255).setUv(u,v)
            .setOverlay(overlay).setLight(light).setNormal(pose,normal.x,normal.y,normal.z);
    }
}
