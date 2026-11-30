package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.twoi.combatdoll.TwoICombatDollMod;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.ArrayList;
import java.util.List;

/** A fixed voxel blade: iron edges, diamond fuller and a netherite spine/hilt. */
public final class PistonSwordModel {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            TwoICombatDollMod.MODID, "textures/item/triune_sword_material.png");
    public static final RenderType TYPE = RenderType.entityTranslucent(TEXTURE);
    public static final RenderType GLOW = RenderType.entityTranslucentEmissive(TEXTURE, false);
    public static final float MIN_Y = -.46F, MAX_Y = 1.62F, MAX_DEPTH = .08F;
    private static final int IRON = 0xD8DFDD, EDGE = 0xF3F5E9, DIAMOND = 0x45D8CC,
            DIAMOND_SHADOW = 0x207C85, NETHERITE = 0x443A46, DARK = 0x272631,
            GRIP = 0x574A53, GOLD = 0xB6A380;
    private static final List<Box> BOXES = boxes();

    private PistonSwordModel() { }
    private record Box(float x, float y, float z, float w, float h, float d, int color, boolean glow) { }

    private static List<Box> boxes() {
        var result = new ArrayList<Box>();
        // One continuous core keeps the three metals a single forged weapon.
        result.add(new Box(-.074F, .075F, -.048F, .148F, 1.32F, .096F, NETHERITE, false));
        result.add(new Box(-.047F, .13F, -.059F, .094F, 1.24F, .118F, DIAMOND_SHADOW, false));
        result.add(new Box(-.022F, .17F, -.064F, .044F, 1.16F, .128F, DIAMOND, true));
        // Stepped bevels retain the unmistakable 16-pixel vanilla silhouette.
        for (int side : new int[]{-1, 1}) {
            float inner = side < 0 ? -.118F : .065F;
            result.add(new Box(inner, .12F, -.038F, .053F, 1.15F, .076F, IRON, false));
            float edge = side < 0 ? -.145F : .118F;
            result.add(new Box(edge, .16F, -.022F, .027F, 1.07F, .044F, EDGE, false));
            result.add(new Box(side < 0 ? -.118F : .065F, 1.27F, -.038F, .053F, .115F, .076F, IRON, false));
            result.add(new Box(side < 0 ? -.083F : .034F, 1.385F, -.028F, .049F, .115F, .056F, EDGE, false));
        }
        result.add(new Box(-.034F, 1.50F, -.022F, .068F, .12F, .044F, EDGE, false));
        result.add(new Box(-.030F, 1.37F, -.034F, .060F, .13F, .068F, DIAMOND, false));
        // A small stepped ricasso, dark quillons, iron shoulders and cyan insets.
        result.add(new Box(-.135F, .048F, -.058F, .27F, .072F, .116F, NETHERITE, false));
        result.add(new Box(-.30F, -.025F, -.06F, .60F, .073F, .12F, NETHERITE, false));
        result.add(new Box(-.36F, -.066F, -.048F, .12F, .064F, .096F, DARK, false));
        result.add(new Box(.24F, -.066F, -.048F, .12F, .064F, .096F, DARK, false));
        result.add(new Box(-.27F, .048F, -.043F, .15F, .035F, .086F, IRON, false));
        result.add(new Box(.12F, .048F, -.043F, .15F, .035F, .086F, IRON, false));
        result.add(new Box(-.063F, -.036F, -.075F, .126F, .108F, .15F, DIAMOND_SHADOW, false));
        for (int side : new int[]{-1, 1}) {
            result.add(new Box(-.028F, -.010F, side < 0 ? -.078F : .072F, .056F, .056F, .006F, DIAMOND, true));
            result.add(new Box(side < 0 ? -.31F : .24F, -.024F, -.063F, .07F, .028F, .126F, GOLD, false));
        }
        // A usable grip has a fixed centre: decorative light never moves it.
        result.add(new Box(-.048F, -.36F, -.045F, .096F, .335F, .09F, GRIP, false));
        for (int i = 0; i < 5; i++)
            result.add(new Box(-.053F, -.328F + i * .058F, -.050F, .106F, .018F, .10F, DARK, false));
        result.add(new Box(-.061F, -.402F, -.056F, .122F, .060F, .112F, NETHERITE, false));
        result.add(new Box(-.045F, MIN_Y, -.039F, .09F, .058F, .078F, IRON, false));
        result.add(new Box(-.020F, -.446F, -.042F, .04F, .031F, .084F, DIAMOND, true));
        return List.copyOf(result);
    }

    public static int vertexBudget() { return BOXES.size() * 24; }
    public static int boxCount() { return BOXES.size(); }

    public static void supportPose(PoseStack pose,float heading,float size){
        pose.mulPose(Axis.YP.rotationDegrees(-heading));
        pose.translate(0,-MAX_DEPTH*size-.02F,-.65F*size);
        pose.mulPose(Axis.XP.rotationDegrees(90));
    }

    /** Item origins are at the player's grip, not the geometric centre. */
    public static void itemPose(PoseStack pose, ItemDisplayContext context) {
        pose.translate(.5, .5, .5);
        switch (context) {
            case GUI -> {
                pose.scale(.43F, .43F, .43F);
                pose.mulPose(Axis.ZP.rotationDegrees(-32));
                pose.mulPose(Axis.YP.rotationDegrees(-20));
                pose.translate(0, -.58, 0);
            }
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                int side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
                pose.translate(side * .035F, -.06F, -.08F);
                pose.mulPose(Axis.ZP.rotationDegrees(side * -9));
                pose.mulPose(Axis.XP.rotationDegrees(-8));
                pose.scale(.70F, .70F, .70F);
                pose.translate(0, .20, 0);
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(.78F, .78F, .78F);
                pose.translate(0, .20, 0);
            }
            case GROUND -> {
                // Flat and centred; the lowest face stays above the native bob origin.
                pose.translate(0, .03F, 0);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.scale(.42F, .42F, .42F);
                pose.translate(0, -.58F, 0);
            }
            case FIXED -> {
                pose.scale(.43F, .43F, .43F); pose.translate(0, -.58, 0);
            }
            default -> { pose.scale(.54F, .54F, .54F); pose.translate(0, -.58, 0); }
        }
    }

    public static int render(PoseStack pose, VertexConsumer out, int light, int overlay, float alpha, float size) {
        if (!Float.isFinite(alpha) || !Float.isFinite(size) || alpha <= .001F || size <= 0) return 0;
        pose.pushPose(); pose.scale(size, size, size);
        for (Box b : BOXES) box(pose, out, b, b.glow ? 0xF000F0 : light, overlay, alpha);
        pose.popPose(); return vertexBudget();
    }

    private static void box(PoseStack p, VertexConsumer out, Box b, int light, int overlay, float alpha) {
        float x=b.x,y=b.y,z=b.z,w=b.w,h=b.h,d=b.d;
        face(p,out,b.color,alpha,light,overlay,0,0,1,1F,x,y,z+d,x+w,y,z+d,x+w,y+h,z+d,x,y+h,z+d);
        face(p,out,b.color,alpha,light,overlay,0,0,-1,.86F,x+w,y,z,x,y,z,x,y+h,z,x+w,y+h,z);
        face(p,out,b.color,alpha,light,overlay,1,0,0,.90F,x+w,y,z+d,x+w,y,z,x+w,y+h,z,x+w,y+h,z+d);
        face(p,out,b.color,alpha,light,overlay,-1,0,0,.78F,x,y,z,x,y,z+d,x,y+h,z+d,x,y+h,z);
        face(p,out,b.color,alpha,light,overlay,0,1,0,1F,x,y+h,z+d,x+w,y+h,z+d,x+w,y+h,z,x,y+h,z);
        face(p,out,b.color,alpha,light,overlay,0,-1,0,.68F,x,y,z,x+w,y,z,x+w,y,z+d,x,y,z+d);
    }
    private static void face(PoseStack p,VertexConsumer out,int color,float alpha,int light,int overlay,
                             float nx,float ny,float nz,float shade,float... v) {
        for(int i=0;i<4;i++)out.addVertex(p.last(),v[i*3],v[i*3+1],v[i*3+2])
                .setColor((int)(((color>>16)&255)*shade),(int)(((color>>8)&255)*shade),(int)((color&255)*shade),
                        (int)(Math.clamp(alpha,0,1)*255))
                .setUv(i==0||i==3?0:1,i<2?1:0).setOverlay(overlay).setLight(light)
                .setNormal(p.last(),nx,ny,nz);
    }
}
