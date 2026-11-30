package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.twoi.combatdoll.combat.CombatActors;
import com.twoi.combatdoll.combat.SwordArcanaTimeline;
import com.twoi.combatdoll.combat.TwoIArcanaTimeline;
import com.twoi.combatdoll.combat.TwoIBookSlamLayout;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** One bounded sword formation; decorative blades are meshes, never world entities. */
public final class PistonSwordScene {
    private static final ItemStack[] BLADES = {new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.DIAMOND_SWORD),new ItemStack(Items.NETHERITE_SWORD)};
    private static final Map<LivingEntity, BladeOrigins> BLADE_ORIGINS = new WeakHashMap<>();
    public static final int MAX_BLADES = 42;
    private PistonSwordScene() { }

    public static int bladeCount(int quality) { return quality<=1?18:quality==2?30:MAX_BLADES; }
    public static float takeover(float age) {
        return TwoIArcanaTimeline.presence(age)*TwoIArcanaTimeline.smooth(4,42,age);
    }
    public static float impact(float age) {
        return age<SwordArcanaTimeline.IMPACT?0:(float)Math.exp(-(age-SwordArcanaTimeline.IMPACT)*.14);
    }

    /** Stable golden-angle distribution, independent of frame time and world randomness. */
    public static Vec3 groundBlade(int index,int count) {
        double angle=index*2.399963229728653;
        double radius=3.2+Math.sqrt((index+.5)/count)*17;
        return new Vec3(Math.cos(angle)*radius,.0,Math.sin(angle)*radius);
    }
    public static Vec3 bladePosition(int index,int count,float age,Vec3 origin,Vec3 vortex) {
        return bladePosition(index,age,origin.add(groundBlade(index,count)),vortex);
    }

    private static Vec3 bladePosition(int index,float age,Vec3 start,Vec3 vortex) {
        float phase=TwoIArcanaTimeline.smooth(SwordArcanaTimeline.LIFT+index%6,
                SwordArcanaTimeline.VORTEX+index%6,age);
        if(phase<=0)return start;
        Vec3 delta=start.subtract(vortex);
        double turn=phase*phase*Math.PI*3.1;
        double shrink=(1-phase)*(1-phase);
        double x=(delta.x*Math.cos(turn)-delta.z*Math.sin(turn))*shrink;
        double z=(delta.x*Math.sin(turn)+delta.z*Math.cos(turn))*shrink;
        return vortex.add(x,delta.y*(1-phase)+Math.sin(phase*Math.PI)*2,z);
    }

    private record BladeOrigins(long castStart,Vec3[] points) { }

    private static Vec3[] bladeOrigins(LivingEntity actor,long castStart,Vec3 origin,int count) {
        BladeOrigins cached=BLADE_ORIGINS.get(actor);
        if(cached!=null&&cached.castStart==castStart&&cached.points.length==count)return cached.points;
        Vec3[] points=new Vec3[count];
        var level=actor.level();
        boolean outdoors=TwoIBookSlamLayout.openSky(level,origin);
        for(int i=0;i<count;i++){
            Vec3 at=origin.add(groundBlade(i,count));
            double top=TwoIBookSlamLayout.surfaceHeight(level,at.x,at.y,at.z,8,outdoors);
            if(Double.isFinite(top))points[i]=new Vec3(at.x,top,at.z);
        }
        BLADE_ORIGINS.put(actor,new BladeOrigins(castStart,points));
        return points;
    }
    /** Visible tip is above ground until impact, then rests 1.1 blocks into it. */
    public static double giantTipHeight(float age) {
        float progress=Math.clamp((age-SwordArcanaTimeline.FALL)/(SwordArcanaTimeline.IMPACT-SwordArcanaTimeline.FALL),0,1);
        float fall=progress*progress;
        return Mth.lerp(fall,8,-1.1);
    }

    public static int render(PoseStack pose,MultiBufferSource.BufferSource buffers,LivingEntity actor,
                             float age,float time,float partial,Vec3 camera) {
        if(age<0||age>=SwordArcanaTimeline.DURATION)return 0;
        var state=CombatActors.state(actor);
        Vec3 origin=state.sceneOrigin(actor),vortex=state.stageAnchor(actor);
        Vec3 impactAt=vortex.add(0,-18,0);
        float presence=TwoIArcanaTimeline.presence(age);
        int quality=TwoIArcanaRenderer.quality(),count=bladeCount(quality),vertices=0;
        Vec3[] origins=age<SwordArcanaTimeline.FALL?bladeOrigins(actor,state.start(),origin,count):null;
        // Finish the normal item renderer before asking for a different atlas.
        if(age<SwordArcanaTimeline.VORTEX+8){
            for(int i=0;i<count;i++){
                float reveal=TwoIArcanaTimeline.smooth(i%7*1.5F,18+i%7*1.5F,age);
                float converge=TwoIArcanaTimeline.smooth(SwordArcanaTimeline.VORTEX-4,
                        SwordArcanaTimeline.VORTEX+6,age-i%6);
                if(reveal<.001||converge>.995||origins[i]==null)continue;
                Vec3 at=bladePosition(i,age,origins[i],vortex);
                float lift=TwoIArcanaTimeline.smooth(SwordArcanaTimeline.LIFT+i%6,
                        SwordArcanaTimeline.VORTEX+i%6,age);
                pose.pushPose();pose.translate(at.x-camera.x,at.y-camera.y+.42*reveal,at.z-camera.z);
                pose.mulPose(Axis.YP.rotation((float)(i*2.3999632297+lift*5)));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(lift,225+(i%5-2)*5,45)));
                pose.mulPose(Axis.XP.rotationDegrees((i%3-1)*8*(1-lift)));
                float size=(.95F+(i%4)*.16F)*reveal*(1-converge);
                pose.scale(size,size,size);
                Minecraft.getInstance().getItemRenderer().renderStatic(BLADES[i%3],ItemDisplayContext.NONE,
                        0xF000F0,OverlayTexture.NO_OVERLAY,pose,buffers,actor.level(),i);
                pose.popPose();vertices+=96;
            }
            buffers.endBatch();
        }
        // The fused sword is forged in the aperture, then drops once and stays planted.
        float forged=TwoIArcanaTimeline.smooth(SwordArcanaTimeline.VORTEX-5,SwordArcanaTimeline.FALL-4,age);
        if(forged>.001){
            var out=buffers.getBuffer(PistonSwordModel.TYPE);
            pose.pushPose();
            double tip=giantTipHeight(age);
            double giantSize=8.5;
            pose.translate(impactAt.x-camera.x,impactAt.y-camera.y+tip+PistonSwordModel.MAX_Y*giantSize,
                    impactAt.z-camera.z);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            // A fixed heading avoids a spinning/juddering weapon after the impact.
            Vec3 heading=impactAt.subtract(origin);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(heading.x,heading.z)));
            vertices+=PistonSwordModel.render(pose,out,0xF000F0,OverlayTexture.NO_OVERLAY,
                    presence*forged,(float)(giantSize*forged));
            pose.popPose();buffers.endBatch(PistonSwordModel.TYPE);
        }
        var fx=new Fx(pose,buffers.getBuffer(PistonSwordModel.GLOW),camera);
        float open=TwoIArcanaTimeline.smooth(8,54,age)*(1-TwoIArcanaTimeline.smooth(166,210,age));
        if(open>.001){
            // A dark storm funnel is supplied by the shared sky shader. These
            // physical broken rings put its illuminated lip at the real apex.
            for(int ring=0;ring<3;ring++){
                float radius=(6.1F-ring*.60F)*open;
                int segments=quality<=1?32:48;
                for(int j=0;j<segments;j++){
                    double a=j*Math.PI*2/segments+time*(ring==1?-.011:.008);
                    double b=(j+1)*Math.PI*2/segments+time*(ring==1?-.011:.008);
                    float wave=(float)Math.sin(a*5+age*.025)*.13F;
                    Vec3 p=vortex.add(Math.cos(a)*radius,ring*.22+wave,Math.sin(a)*radius);
                    Vec3 q=vortex.add(Math.cos(b)*radius,ring*.22+wave,Math.sin(b)*radius);
                    fx.beam(p,q,ring==0?.11F:.045F,ring==0?0xFFE4A4:0x6BD4C9,presence*open*(ring==0?.85F:.48F));
                }
            }
        }
        // Always provide inexpensive world-space fractures when shaders are disabled.
        if(!TwoIArcanaPost.worldAvailable())cracks(fx,origin,age,presence,quality);
        if(age>=SwordArcanaTimeline.LIFT&&age<SwordArcanaTimeline.FALL){
            int trails=quality<=1?9:18;
            for(int i=0;i<trails;i++){
                int blade=i*count/trails;
                if(origins[blade]==null)continue;
                Vec3 a=bladePosition(blade,age,origins[blade],vortex);
                Vec3 b=bladePosition(blade,age-2,origins[blade],vortex);
                fx.beam(a,b,.045F,i%3==0?0x86ECE0:0xFFE2B4,presence*.62F);
            }
        }
        float impact=impact(age);
        if(forged>.02&&age>=SwordArcanaTimeline.FALL){
            Vec3 tip=impactAt.add(0,giantTipHeight(age),0);
            float shaftAlpha=presence*(.28F+impact*.52F)*forged;
            fx.beam(tip,tip.add(0,25,0),.10F+impact*.24F,0xFFEAC0,shaftAlpha);
            if(age<SwordArcanaTimeline.IMPACT+35){
                for(int bolt=0;bolt<(quality<=1?3:5);bolt++){
                    Vec3 previous=tip.add(0,.2,0);
                    double theta=bolt*Math.PI*2/5+Math.floor(age/3)*.14;
                    for(int j=1;j<=8;j++){
                        double width=.25+(j%3)*.36;
                        Vec3 next=tip.add(Math.cos(theta+j*.7)*width,j*2.8,Math.sin(theta+j*.7)*width);
                        fx.beam(previous,next,.035F,0xFFE3A2,shaftAlpha*.72F);previous=next;
                    }
                }
            }
        }
        if(impact>.002){
            float since=age-SwordArcanaTimeline.IMPACT;
            int segments=quality<=1?36:64;
            double radius=1+since*.68;
            for(int j=0;j<segments;j++){
                double a=j*Math.PI*2/segments,b=(j+1)*Math.PI*2/segments;
                fx.beam(impactAt.add(Math.cos(a)*radius,.18,Math.sin(a)*radius),
                        impactAt.add(Math.cos(b)*radius,.18,Math.sin(b)*radius),.10F+impact*.22F,
                        j%3==0?0x8FE7D7:0xFFE5B4,impact*presence);
            }
            int rays=quality<=1?8:14;
            for(int i=0;i<rays;i++){
                double a=i*Math.PI*2/rays,reach=3+since*.43;
                Vec3 at=impactAt.add(Math.cos(a)*reach,.16,Math.sin(a)*reach);
                fx.beam(at,at.add(Math.cos(a)*1.3,impact*3.5+.3,Math.sin(a)*1.3),.065F,0xFFE4AD,impact*presence);
            }
        }
        buffers.endBatch(PistonSwordModel.GLOW);
        return vertices+fx.vertices;
    }

    private static void cracks(Fx fx,Vec3 origin,float age,float alpha,int quality){
        float grow=TwoIArcanaTimeline.smooth(0,42,age);
        int rays=quality<=1?9:15;
        for(int i=0;i<rays;i++){
            double angle=i*Math.PI*2/rays,reach=(10+i%4*2)*grow;
            Vec3 previous=origin.add(0,.045,0);
            for(int step=1;step<=5;step++){
                double turn=angle+Math.sin(i*4.3+step*1.8)*.15;
                Vec3 next=origin.add(Math.cos(turn)*reach*step/5,.045+step*.001,Math.sin(turn)*reach*step/5);
                fx.beam(previous,next,.075F,0x271F26,alpha*.82F);
                fx.beam(previous.add(0,.003,0),next.add(0,.003,0),.015F,0xD8A76B,alpha*.58F);
                if(step%2==0){
                    Vec3 branch=next.add(Math.cos(turn+.7)*1.8,.004,Math.sin(turn+.7)*1.8);
                    fx.beam(next,branch,.025F,0xD3AA73,alpha*.45F);
                }
                previous=next;
            }
        }
    }

    private static final class Fx {
        private final PoseStack pose;private final VertexConsumer out;private final Vec3 camera;
        private int vertices;
        private Fx(PoseStack pose,VertexConsumer out,Vec3 camera){this.pose=pose;this.out=out;this.camera=camera;}
        private void beam(Vec3 from,Vec3 to,float width,int color,float alpha){
            Vec3 direction=to.subtract(from),view=camera.subtract(from).normalize();
            Vec3 side=direction.cross(view).normalize().scale(width);
            if(side.lengthSqr()<1e-12)return;
            point(from.add(side),color,alpha);point(to.add(side),color,alpha);
            point(to.subtract(side),color,alpha);point(from.subtract(side),color,alpha);
        }
        private void point(Vec3 at,int color,float alpha){
            out.addVertex(pose.last(),(float)(at.x-camera.x),(float)(at.y-camera.y),(float)(at.z-camera.z))
                    .setColor((color>>16)&255,(color>>8)&255,color&255,(int)(Math.clamp(alpha,0,1)*255))
                    .setUv(.5F,.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
                    .setNormal(pose.last(),0,1,0);vertices++;
        }
    }
}
