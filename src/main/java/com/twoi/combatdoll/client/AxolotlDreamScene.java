package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.combat.DollCombatAccess;
import com.twoi.combatdoll.combat.CangshengTimeline;
import static com.twoi.combatdoll.combat.CangshengTimeline.APEX;
import static com.twoi.combatdoll.combat.CangshengTimeline.CALL;
import static com.twoi.combatdoll.combat.CangshengTimeline.CONTACT;
import static com.twoi.combatdoll.combat.CangshengTimeline.LAUNCH;
import com.twoi.combatdoll.combat.TwoIArcanaTimeline;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The scenery and giant are client-side and evaluated on the server cast clock. */
public final class AxolotlDreamScene {
    private static final double GOLDEN_ANGLE=2.3999632297;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final RenderType ROCK=AstralStaffRenderType.staff(ResourceLocation.fromNamespaceAndPath(
            TwoICombatDollMod.MODID,"textures/effect/cangsheng_daylight_materials.png"));
    private static final RenderType DETAIL=RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath(
            TwoICombatDollMod.MODID,"textures/effect/cangsheng_daylight_white.png"),false);
    private static final Fall[] FALLS={
            new Fall(-6.5,18.55,31,1.55,19,-2.15),new Fall(8.3,18.55,30.7,1.35,18.9,1.25),
            new Fall(-25.2,14.7,37.9,1.8,15,-1.7),new Fall(20.9,13.7,32.3,2.2,14.1,2.8),
            new Fall(-43.1,18.7,17.8,1.95,19.15,1.8),new Fall(40.6,19.7,16.95,2.4,20.2,-2.2),
            new Fall(-35.7,25.7,41,2.3,26.2,-3),new Fall(35.3,27.7,41.5,3.1,28,2.8)};
    private static int frames,lastVertices;

    private AxolotlDreamScene() { }

    public static int frames(){return frames;}
    public static int lastVertices(){return lastVertices;}
    public static float impact(float age){
        return age<CONTACT?0:(float)Math.exp(-(age-CONTACT)*.28);
    }

    public static int render(PoseStack pose,MultiBufferSource.BufferSource buffers,LivingEntity actor,
                             float age,float time,float partial,Vec3 camera){
        float presence=TwoIArcanaTimeline.presence(age);
        if(presence<.001F)return 0;

        var state=DollCombatAccess.state(actor);
        Vec3 origin=state.sceneOrigin(actor);
        Vec3 forward=state.stageAnchor(actor).subtract(origin).multiply(1,0,1).normalize();
        if(forward.lengthSqr()<.1)forward=new Vec3(0,0,-1);
        Vec3 right=new Vec3(-forward.z,0,forward.x);
        float rise=TwoIArcanaTimeline.smooth(8,55,age)*(1-TwoIArcanaTimeline.smooth(182,218,age));
        int count=CangshengMountainStage.render(pose,buffers,ROCK,DETAIL,origin,right,forward,camera,rise,presence,age);

        Vec3 summit=origin.add(forward.scale(CangshengMountainStage.SUMMIT_DEPTH))
                .add(0,CangshengMountainStage.SUMMIT_HEIGHT*rise,0);
        Vec3 landing=state.target(actor);
        float call=CangshengTimeline.mouth(age);
        float visible=TwoIArcanaTimeline.smooth(40,52,age)*(1-TwoIArcanaTimeline.smooth(192,212,age));
        if(visible>.001F){
            drawGiant(pose,buffers,camera,forward,summit,landing,age,time,call,visible);
            buffers.endBatch();
            count+=CangshengAxolotlModel.lastVertices();
        }

        Mesh mesh=new Mesh(pose,buffers.getBuffer(DETAIL),camera);
        if(age>=40&&age<143){
            float feet=TwoIArcanaTimeline.smooth(42,73,age)*(1-TwoIArcanaTimeline.smooth(LAUNCH,APEX,age));
            mesh.shadow(summit.add(forward.scale(1.8)).add(0,.32,0),right.scale(6.2),forward.scale(4.6),feet*.26F);
        }
        if(age>=145&&age<202){
            float feet=TwoIArcanaTimeline.smooth(145,CONTACT,age)*(1-TwoIArcanaTimeline.smooth(183,202,age));
            mesh.shadow(landing.add(0,.08,0),right.scale(6),forward.scale(8),feet*.30F);
        }
        airAndWater(mesh,origin,right,forward,rise,presence,time);
        if(age>=CALL&&age<CALL+26)callWave(mesh,summit,forward,age-CALL,presence);
        if(age>=CONTACT&&age<212)impactEffects(mesh,landing,age-CONTACT,presence,camera);
        buffers.endBatch(DETAIL);

        frames++;
        lastVertices=count+mesh.vertices;
        return lastVertices;
    }

    private static void drawGiant(PoseStack pose,MultiBufferSource.BufferSource buffers,Vec3 camera,Vec3 forward,
                                  Vec3 summit,Vec3 landing,float age,float time,float call,float visible){
        float peek=TwoIArcanaTimeline.smooth(40,76,age);
        float brace=TwoIArcanaTimeline.smooth(78,97,age)*(1-TwoIArcanaTimeline.smooth(119,LAUNCH,age));
        float compress=TwoIArcanaTimeline.smooth(113,LAUNCH,age)*(1-TwoIArcanaTimeline.smooth(LAUNCH,133,age));
        float flight=Math.clamp((age-LAUNCH)/(CONTACT-LAUNCH),0,1);
        float descent=Math.clamp((age-APEX)/(CONTACT-APEX),0,1);
        Vec3 launch=summit.add(forward.scale(2.1)).add(0,-1.60,0);
        Vec3 traverse=new Vec3(-forward.z,0,forward.x).scale(6.4*(1-peek));
        Vec3 at=launch.add(traverse).add(forward.scale(5.2*(1-peek))).add(0,-12.5*(1-peek)+(1-compress)*1.72F+brace*.33F,0);
        if(age>=LAUNCH&&age<CONTACT){
            double t=flight*flight*(2-flight);
            double loft=flight<=.5? 12*(1-Math.pow(1-flight*2,2)):12*(1-descent*descent);
            Vec3 horizontal=launch.lerp(landing,t);
            // Preserve a fast vertical descent at the end of the ballistic arc.
            float verticalMix=flight*flight;
            at=new Vec3(horizontal.x,launch.y+(landing.y-launch.y)*verticalMix+loft,horizontal.z);
        }else if(age>=CONTACT){
            float rebound=TwoIArcanaTimeline.smooth(CONTACT,164,age)*(1-TwoIArcanaTimeline.smooth(164,171,age));
            at=landing.add(0,.08+rebound*1.6-1.25*TwoIArcanaTimeline.smooth(190,211,age),0);
        }
        float attack=CangshengTimeline.attackPose(age);
        float frontPitch=-.18F*(1-peek)-.14F*brace-.19F*compress;
        frontPitch-=.24F*TwoIArcanaTimeline.smooth(LAUNCH,APEX,age)*(1-TwoIArcanaTimeline.smooth(APEX,150,age));
        frontPitch+=.44F*TwoIArcanaTimeline.smooth(APEX,CONTACT,age)*(1-TwoIArcanaTimeline.smooth(CONTACT,173,age));
        float squash=compress*.11F+impact(age)*.19F;
        float dissolve=TwoIArcanaTimeline.smooth(190,212,age);
        float scale=16.5F*(.92F+.08F*visible)*(1-.82F*dissolve);

        pose.pushPose();
        Vec3 relative=at.subtract(camera);
        pose.translate(relative.x,relative.y,relative.z);
        // The head points toward the valley and follows the leap toward the caster.
        // Show the flanks, feet and tail above the crest, then bank into the landing.
        float heading=.54F+.33F*(1-peek)-.23F*TwoIArcanaTimeline.smooth(LAUNCH,APEX,age);
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(forward.x,forward.z)+heading));
        pose.mulPose(Axis.XP.rotation(frontPitch));
        pose.scale(scale*(1+squash*.66F),scale*(1-squash),scale*(1+squash*.66F));
        float stride=TwoIArcanaTimeline.smooth(40,48,age)*(1-TwoIArcanaTimeline.smooth(68,80,age));
        CangshengAxolotlModel.renderScene(pose,buffers,0xF000F0,time,attack,call,stride);
        pose.popPose();
    }

    private static void callWave(Mesh mesh,Vec3 summit,Vec3 forward,float elapsed,float presence){
        Vec3 valley=forward.scale(-1);
        for(int i=0;i<3;i++){
            float t=elapsed-i*4;
            if(t<0)continue;
            float alpha=presence*.58F*TwoIArcanaTimeline.smooth(0,2,t)*(1-TwoIArcanaTimeline.smooth(10,17,t));
            if(alpha<.01F)continue;
            Vec3 ring=summit.add(valley.scale(6+t*.68)).add(0,5.3-t*.11,0);
            mesh.ring(ring,valley,1.2F+t*.53F,.12F+t*.015F,0xFFD8EE,alpha);
        }
    }

    private static void airAndWater(Mesh mesh,Vec3 origin,Vec3 right,Vec3 forward,float rise,float presence,float time){
        float alpha=presence*rise;
        if(alpha<.01F)return;
        int quality=TwoIArcanaRenderer.quality();
        for(Fall fall:FALLS){
            int droplets=quality==1?9:17;
            for(int i=0;i<droplets;i++){
                double progress=fract(i*.613+time*(.016+i%4*.0017));
                double side=(fract(i*.419)-.5)*fall.width*(1+.83*progress*progress);
                double x=fall.x+progress*fall.drift+side;
                double y=(fall.top-progress*fall.depth)*rise;
                double z=fall.z-1.1*progress-2*progress*progress-.22;
                Vec3 p=origin.add(right.scale(x)).add(forward.scale(z)).add(0,y,0);
                Vec3 width=right.scale(.039+i%3*.015);
                Vec3 trail=UP.scale((.32+i%4*.18)*rise);
                mesh.quad(p.subtract(width),p.add(width),p.add(width).add(trail),p.subtract(width).add(trail),
                        i%3==0?0xEDF9FF:0xD5F0FA,alpha*(float)Math.sin(progress*Math.PI)*.59F);
            }
        }
        for(int i=0;i<quality*24;i++){
            double seed=i*GOLDEN_ANGLE,depth=-13+fract(i*.6923)*76;
            double x=Math.sin(seed)*(5+fract(i*.731)*33)+Math.sin(time*.055+seed)*1.2;
            double y=(1.2+fract(i*.307-time*(.0029+i%4*.0004))*25)*rise;
            Vec3 p=origin.add(right.scale(x)).add(forward.scale(depth)).add(0,y,0);
            float size=(float)(.085+fract(i*.932)*.13);
            mesh.petal(p,right,size,alpha*.61F,seed+time*.075);
        }
    }

    private static void impactEffects(Mesh mesh,Vec3 landing,float elapsed,float presence,Vec3 camera){
        float decay=(1-TwoIArcanaTimeline.smooth(174-CONTACT,204-CONTACT,elapsed))*presence;
        Vec3 ground=landing.add(0,.14,0);
        if(!TwoIArcanaPost.worldAvailable())fallbackFracture(mesh,ground,elapsed,presence);
        if(elapsed<16){
            float burst=(1-TwoIArcanaTimeline.smooth(1,16,elapsed))*presence;
            mesh.ring(ground,UP,2.5F+elapsed*1.28F,.30F+elapsed*.035F,0xFFDFC2,burst*.76F);
            mesh.ring(ground.add(0,.2,0),UP,1.4F+elapsed*.92F,.19F,0xF8CEE8,burst*.51F);
        }
        int quality=TwoIArcanaRenderer.quality();
        int debris=quality==1?24:44;
        for(int i=0;i<debris;i++){
            double angle=i*GOLDEN_ANGLE;
            double t=elapsed-i%5*.37;
            if(t<0)continue;
            double distance=3.4+t*(.24+i%7*.079);
            double lift=Math.max(0,t*(.38+i%8*.098)-t*t*.043);
            Vec3 location=ground.add(Math.cos(angle)*distance,lift,Math.sin(angle)*distance);
            mesh.shard(location,.23F+i%5*.115F,.19F+i%4*.096F,
                    i%3==0?0xDFC3E7:i%3==1?0xBDB2D8:0xE0CDDA,decay,angle+t*.072);
        }
        if(elapsed<28){
            for(int i=0;i<quality*10;i++){
                double angle=i*GOLDEN_ANGLE,spread=2.1+elapsed*(.48+fract(i*.447)*.29);
                Vec3 p=ground.add(Math.cos(angle)*spread,.23+elapsed*.072+fract(i*.296)*.93,Math.sin(angle)*spread);
                float fade=TwoIArcanaTimeline.smooth(0,3,elapsed)*(1-TwoIArcanaTimeline.smooth(8,28,elapsed));
                mesh.dust(p,camera,1.1F+elapsed*.067F,fade*presence*.17F);
            }
        }
    }

    private static void fallbackFracture(Mesh mesh,Vec3 ground,float elapsed,float presence){
        float closing=1-TwoIArcanaTimeline.smooth(13,50,elapsed);
        if(closing<.012F)return;
        for(int crack=0;crack<9;crack++){
            double angle=crack*Math.PI*2/9+(fract(crack*.769)-.5)*.46;
            Vec3 direction=new Vec3(Math.cos(angle),0,Math.sin(angle));
            Vec3 across=direction.cross(UP);
            double length=Math.min(10+fract(crack*.617)*16,2.8+elapsed*2.4);
            Vec3 start=ground.add(direction.scale(2.2));
            for(double step=2.2;step<length;step+=1.8){
                double next=Math.min(step+1.8,length);
                Vec3 end=ground.add(direction.scale(next)).add(across.scale(.60*Math.sin(next*.83+crack)));
                Vec3 width=across.scale(closing*.25*(1-next/32));
                mesh.quad(start.subtract(width),start.add(width),end.add(width),end.subtract(width),
                        0x372441,closing*presence*.92F);
                start=end;
            }
        }
    }

    private static double fract(double value){return value-Math.floor(value);}
    private record Fall(double x,double top,double z,double width,double depth,double drift){}

    private static final class Mesh {
        private final PoseStack.Pose pose;
        private final VertexConsumer consumer;
        private final Vec3 camera;
        private int vertices;

        Mesh(PoseStack pose,VertexConsumer consumer,Vec3 camera){
            this.pose=pose.last();
            this.consumer=consumer;
            this.camera=camera;
        }

        void vertex(Vec3 p,int rgb,float alpha){
            consumer.addVertex(pose,(float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z))
                    .setColor((rgb>>16)&255,(rgb>>8)&255,rgb&255,Math.clamp((int)(alpha*255),0,255))
                    .setUv(.5F,.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose,0,1,0);
            vertices++;
        }

        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
            vertex(a,color,alpha);
            vertex(b,color,alpha);
            vertex(c,color,alpha);
            vertex(d,color,alpha);
        }

        void shard(Vec3 p,float radius,float height,int color,float alpha,double angle){
            Vec3 a=p.add(Math.cos(angle)*radius,.4*radius,Math.sin(angle)*radius);
            Vec3 b=p.add(Math.cos(angle+2.1)*radius,-.22*radius,Math.sin(angle+2.1)*radius);
            Vec3 c=p.add(Math.cos(angle+4.2)*radius,.18*radius,Math.sin(angle+4.2)*radius);
            Vec3 tip=p.add(0,height,0),base=p.add(0,-height*.7,0);
            quad(a,b,tip,tip,color,alpha);
            quad(b,c,tip,tip,0xA695BE,alpha);
            quad(c,a,tip,tip,0xCFB5D6,alpha);
            quad(b,a,base,base,0x827499,alpha);
            quad(c,b,base,base,0x927EAE,alpha);
            quad(a,c,base,base,0xB3A1CC,alpha);
        }

        void petal(Vec3 p,Vec3 right,float size,float alpha,double angle){
            Vec3 x=right.scale(Math.cos(angle)*size).add(UP.scale(Math.sin(angle)*size));
            Vec3 y=right.scale(-Math.sin(angle)*size*.61).add(UP.scale(Math.cos(angle)*size*.61));
            quad(p.add(x),p.add(y),p.subtract(x),p.subtract(y),0xFFBFD7,alpha);
        }

        void dust(Vec3 p,Vec3 eye,float size,float alpha){
            Vec3 right=eye.subtract(p).cross(UP).normalize().scale(size);
            Vec3 up=UP.scale(size*.55);
            Vec3[] points={p.add(right),p.add(up),p.subtract(right),p.subtract(up)};
            for(int i=0;i<4;i++){
                vertex(p,0xEDD9E9,alpha);
                vertex(points[i],0xEDD9E9,0);
                vertex(points[(i+1)%4],0xEDD9E9,0);
                vertex(points[(i+1)%4],0xEDD9E9,0);
            }
        }

        void shadow(Vec3 center,Vec3 across,Vec3 along,float opacity){
            for(int i=0;i<16;i++){
                double a=i*Math.PI/8,b=(i+1)*Math.PI/8;
                Vec3 edge=center.add(across.scale(Math.cos(a))).add(along.scale(Math.sin(a)));
                Vec3 next=center.add(across.scale(Math.cos(b))).add(along.scale(Math.sin(b)));
                vertex(center,0x47364E,opacity);
                vertex(next,0x47364E,0);
                vertex(edge,0x47364E,0);
                vertex(edge,0x47364E,0);
            }
        }

        void ring(Vec3 center,Vec3 normal,float radius,float width,int color,float alpha){
            Vec3 u=normal.cross(UP);
            u=u.lengthSqr()<.1?new Vec3(1,0,0):u.normalize();
            Vec3 v=normal.cross(u).normalize();
            for(int i=0;i<32;i++){
                double a=i*Math.PI/16,b=(i+1)*Math.PI/16;
                Vec3 d=u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                Vec3 e=u.scale(Math.cos(b)).add(v.scale(Math.sin(b)));
                vertex(center.add(d.scale(radius)),color,0);
                vertex(center.add(e.scale(radius)),color,0);
                vertex(center.add(e.scale(radius+width)),color,alpha);
                vertex(center.add(d.scale(radius+width)),color,alpha);
            }
        }
    }
}
