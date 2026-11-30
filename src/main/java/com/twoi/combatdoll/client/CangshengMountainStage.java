package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import com.mojang.logging.LogUtils;

/** Baked daylight terrain in cast-local right, up and forward coordinates. */
final class CangshengMountainStage {
    static final float SUMMIT_HEIGHT=19F;
    static final float SUMMIT_DEPTH=40F;
    private record V(float x,float y,float z,int color,boolean stone) { }
    private record Lod(float[] vertices,float[] normals,int[] colors,float[] alphas) { }
    private record Authored(Lod high,Lod low) { }
    private static final Authored AUTHORED=loadAuthored();
    private static final List<V> HIGH=AUTHORED==null?bake(64):List.of(),LOW=AUTHORED==null?bake(28):List.of();
    private CangshengMountainStage(){ }
    static int render(PoseStack pose,MultiBufferSource.BufferSource buffers,RenderType rockType,RenderType detailType,Vec3 origin,Vec3 right,Vec3 forward,Vec3 camera,float rise,float alpha,float age){
        if(AUTHORED!=null){
            var mesh=TwoIArcanaRenderer.quality()==1?AUTHORED.low:AUTHORED.high;
            VertexConsumer out=buffers.getBuffer(rockType);
            double ax=origin.x-camera.x,ay=origin.y-camera.y,az=origin.z-camera.z;
            // Transform scalars directly: this path is tens of thousands of
            // vertices, so temporary Vec3s here would cause needless GC spikes.
            for(int quad=0;quad<mesh.colors.length;quad++){
                int n=quad*3;
                float localX=mesh.normals[n],ny=mesh.normals[n+1],localZ=mesh.normals[n+2];
                float nx=(float)(right.x*localX+forward.x*localZ),nz=(float)(right.z*localX+forward.z*localZ);
                float sun=.76F+.24F*Math.max(0,-localX*.61F+ny*.69F-localZ*.39F);
                int rgb=mesh.colors[quad],opacity=Math.clamp((int)(alpha*mesh.alphas[quad]*255),0,255);
                for(int i=quad*20,end=i+20;i<end;i+=5){
                    float x=mesh.vertices[i],y=mesh.vertices[i+1],z=mesh.vertices[i+2];
                    float u=mesh.vertices[i+3],v=mesh.vertices[i+4];
                    float px=(float)(ax+right.x*x+forward.x*z),py=(float)(ay+y*rise),pz=(float)(az+right.z*x+forward.z*z);
                    float light=sun;
                    if(u>1F/3&&u<2F/3&&v>.5F){
                        // Highlights move down the same world-space sheets as the foam.
                        float ripple=.5F+.5F*(float)Math.sin(y*.97F+age*.56F+x*1.4F);
                        light=.83F+.17F*ripple*ripple;
                    }
                    int r=(int)((rgb>>16&255)*light),g=(int)((rgb>>8&255)*light),b=(int)((rgb&255)*light);
                    out.addVertex(pose.last(),px,py,pz).setColor(r,g,b,opacity)
                            .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
                            .setNormal(pose.last(),nx,ny,nz);
                }
            }
            buffers.endBatch(rockType);return mesh.colors.length*4;
        }
        var data=TwoIArcanaRenderer.quality()==1?LOW:HIGH;
        // Custom RenderTypes share BufferSource's fallback builder. Finish each
        // material before requesting the next; never keep an invalid consumer.
        for(int material=0;material<2;material++){
            RenderType type=material==0?rockType:detailType;
            VertexConsumer out=buffers.getBuffer(type);
            for(var v:data){
                if(v.stone!=(material==0))continue;
                Vec3 p=origin.add(right.scale(v.x)).add(forward.scale(v.z)).add(0,(v.y*.56F-1.7F)*rise,0).subtract(camera);
                out.addVertex(pose.last(),(float)p.x,(float)p.y,(float)p.z)
                    .setColor(v.color>>16&255,v.color>>8&255,v.color&255,(int)(alpha*255))
                    .setUv(v.stone?v.x*.13F+v.z*.09F:.5F,v.stone?v.y*.12F:.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose.last(),0,1,0);
            }
            buffers.endBatch(type);
        }return data.size();
    }
    /** One-time load. The built-in cliffs remain available if the stage mesh is damaged. */
    private static Authored loadAuthored(){
        String path="/assets/two_i_combat_doll/models/effect/cangsheng_daylight_stage.bin";
        try(var stream=CangshengMountainStage.class.getResourceAsStream(path)){
            if(stream==null)throw new IOException("Missing authored dream stage "+path);
            var data=new DataInputStream(new BufferedInputStream(stream));
            if(data.readInt()!=0x43534453||data.readInt()!=1)throw new IOException("Unsupported dream stage format");
            Lod high=readLod(data,60000),low=readLod(data,25000);
            if(data.read()!=-1)throw new IOException("Trailing dream stage data");
            return new Authored(high,low);
        }catch(IOException error){
            LogUtils.getLogger().error("Unable to load authored Cangsheng dream stage; retaining bounded built-in stage",error);
            return null;
        }
    }
    private static Lod readLod(DataInputStream data,int budget)throws IOException{
        int declared=data.readInt();
        if(declared<4||declared>budget||declared%4!=0)throw new IOException("Invalid dream stage vertex count "+declared);
        int quads=declared/4;
        float[] vertices=new float[declared*5],normals=new float[quads*3],alphas=new float[quads];
        int[] colors=new int[quads];
        for(int quad=0;quad<quads;quad++){
            for(int n=quad*3,end=n+3;n<end;n++)normals[n]=finite(data.readFloat());
            colors[quad]=data.readUnsignedByte()<<16|data.readUnsignedByte()<<8|data.readUnsignedByte();
            alphas[quad]=unit(data.readFloat());
            for(int i=quad*20,end=i+20;i<end;i+=5){
                vertices[i]=finite(data.readFloat());
                vertices[i+1]=finite(data.readFloat());
                vertices[i+2]=finite(data.readFloat());
                vertices[i+3]=unit(data.readFloat());
                vertices[i+4]=unit(data.readFloat());
            }
        }
        return new Lod(vertices,normals,colors,alphas);
    }
    private static float finite(float value)throws IOException{
        if(!Float.isFinite(value))throw new IOException("Nonfinite dream stage coordinate");
        return value;
    }
    private static float unit(float value)throws IOException{
        if(!(value>=0&&value<=1))throw new IOException("Invalid normalized dream stage value");
        return value;
    }
    private static List<V> bake(int resolution){
        var list=new ArrayList<V>();
        float step=68F/resolution;
        for(int x=0;x<resolution;x++)for(int z=0;z<resolution;z++){
            float ax=-34+x*step,az=18+z*step;
            float h=terrace(ax+step*.5F,az+step*.5F);
            if(h<.05)continue;
            // Horizontal stone shelves and vertical broken escarpments retain
            // the pixel world's scale. The former smooth cone never had ledges.
            int top=h>30?0xE9E2F0:(x+z)%7<2?0xCFADC9:0xB7AACD;
            stoneQuad(list,new Vec3(ax,h,az),new Vec3(ax+step,h,az),new Vec3(ax+step,h,az+step),new Vec3(ax,h,az+step),top);
            float east=terrace(ax+step*1.5F,az+step*.5F),south=terrace(ax+step*.5F,az+step*1.5F);
            float west=terrace(ax-step*.5F,az+step*.5F),north=terrace(ax+step*.5F,az-step*.5F);
            if(h>east)cliff(list,ax+step,az,ax+step,az+step,h,east,.78F);
            if(h>south)cliff(list,ax+step,az+step,ax,az+step,h,south,.65F);
            if(h>west)cliff(list,ax,az+step,ax,az,h,west,.92F);
            if(h>north)cliff(list,ax,az,ax+step,az,h,north,1F);
        }
        // Groves cling to real ledges and the lower shoulders, away from the creature's reveal.
        for(int i=0;i<48;i++){
            float x=(float)(Math.sin(i*2.39996)*(8+i%10*1.5)),z=27+i%9*4.3F;
            float y=height(x,z);if(y<3||y>32||Math.abs(x)<5&&z<51)continue;
            tree(list,x,y,z,.65F+(i%4)*.18F,i);
        }
        pavilion(list,-14,height(-14,42),42,1.05F);
        pavilion(list,18,height(18,50),50,.75F);
        bridge(list,-21,40,-7,43,19);
        bridge(list,8,54,24,56,22);
        floatingIsland(list,-28,22,31,3.1F,4);
        floatingIsland(list,29,30,44,3.6F,9);
        floatingIsland(list,-20,35,66,2.6F,14);
        // Cascades follow the actual cliff surface, remaining visible instead
        // of falling vertically inside the solid mountain.
        for(int i=0;i<3;i++){
            float x=-15+i*14,z=47+i*3;
            for(int segment=0;segment<30;segment++){
                float zz=z-segment,zz2=zz-1;
                float xx=x+(float)Math.sin(zz*.17)*.8F,xx2=x+(float)Math.sin(zz2*.17)*.8F;
                float y=height(xx,zz)+.16F,y2=height(xx2,zz2)+.16F;
                if(y<.2&&y2<.2)continue;
                for(int ribbon=0;ribbon<3;ribbon++){
                    float u=(ribbon-1)*.25F;
                    quad(list,new Vec3(xx+u,y,zz),new Vec3(xx+u+.25,y,zz),new Vec3(xx2+u+.25,y2,zz2),new Vec3(xx2+u,y2,zz2),ribbon==1?0xD4EFFF:0xA9C9E9);
                }
            }
        }
        return List.copyOf(list);
    }
    private static Vec3 point(float x,float z){return new Vec3(x,height(x,z),z);}
    private static float terrace(float x,float z){return (float)Math.floor(height(x,z)/1.7F)*1.7F;}
    private static void stoneQuad(List<V> out,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){stone(out,a,color);stone(out,b,color);stone(out,c,color);stone(out,d,color);}
    private static void cliff(List<V> out,float ax,float az,float bx,float bz,float high,float low,float shade){
        for(float bottom=low;bottom<high;bottom+=3.4F){
            float top=Math.min(high,bottom+3.4F);
            int layer=((int)(bottom/3.4F)&1)==0?0x9F99B9:0xB4A8C5;
            stoneQuad(out,new Vec3(ax,bottom,az),new Vec3(bx,bottom,bz),new Vec3(bx,top,bz),new Vec3(ax,top,az),shade(layer,shade));
        }
    }
    private static float height(float x,float z){
        float h=0;
        float[][] peaks={{0,44,37,15,19},{-12,42,26,15,15},{13,51,29,14,17},{-22,62,24,14,18},{22,69,26,13,16},{-4,73,23,17,18}};
        for(var p:peaks){
            double dx=(x-p[0])/p[3],dz=(z-p[1])/p[4];
            double angle=Math.atan2(dz,dx),r=Math.sqrt(dx*dx+dz*dz);
            double contour=r*(1+.075*Math.sin(angle*5+p[0])+.045*Math.sin(angle*11));
            double mass=Math.pow(Math.max(0,1-contour),.62)*p[2];
            h=Math.max(h,(float)mass);
        }
        float weather=(float)(Math.sin(x*1.7+Math.sin(z*.48))*Math.sin(z*.91+x*.33));
        return Math.max(0,h+(weather*.65F+(float)Math.sin(x*.43+z*.37)*.6F)*Math.min(1,h/5));
    }
    private static void triangle(List<V> out,Vec3 a,Vec3 b,Vec3 c){
        Vec3 normal=b.subtract(a).cross(c.subtract(a)).normalize();if(normal.y<0)normal=normal.scale(-1);
        float light=(float)(.42+.58*Math.max(0,normal.dot(new Vec3(-.48,.72,-.5).normalize())));
        stone(out,a,rock(a,normal,light));stone(out,b,rock(b,normal,light));stone(out,c,rock(c,normal,light));stone(out,c,rock(c,normal,light));
    }
    private static int rock(Vec3 p,Vec3 n,float light){
        double stripe=.5+.5*Math.sin(p.x*3.5+Math.sin(p.z*1.3)*2+p.y*.14);
        int color=p.y>27&&n.y>.32?0xEEE4F4:0x8883AA;
        float shade=light*(float)(.88+stripe*.12);
        if(n.y>.65&&p.y>6&&p.y<28&&Math.sin(p.x*.71+p.z*.35)>.5)color=0xD5A2C7;
        return shade(color,shade);
    }
    private static int shade(int c,float s){return Math.min(255,(int)((c>>16&255)*s))<<16|Math.min(255,(int)((c>>8&255)*s))<<8|Math.min(255,(int)((c&255)*s));}
    private static void emit(List<V> out,Vec3 p,int color){out.add(new V((float)p.x,(float)p.y,(float)p.z,color,false));}
    private static void stone(List<V> out,Vec3 p,int color){out.add(new V((float)p.x,(float)p.y,(float)p.z,color,true));}
    private static void quad(List<V> out,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){emit(out,a,color);emit(out,b,color);emit(out,c,color);emit(out,d,color);}
    private static void tree(List<V> out,float x,float y,float z,float scale,int id){
        box(out,x-.07F*scale,y,z-.07F*scale,.14F*scale,1.3F*scale,.14F*scale,0x8A6384);
        for(int lobe=0;lobe<4;lobe++){
            double a=lobe*2.39996+id;
            float cx=x+(float)Math.cos(a)*scale*.50F,cz=z+(float)Math.sin(a)*scale*.50F;
            crown(out,cx,y+scale*(1.25F+lobe*.14F),cz,scale*(.8F-lobe*.07F),id+lobe);
        }
    }
    private static void crown(List<V> out,float x,float y,float z,float r,int id){
        int pink=id%2==0?0xF1BDD8:0xDFAFD3;
        box(out,x-r,y-r*.18F,z-r*.7F,r*2,r*.52F,r*1.4F,pink);
        box(out,x-r*.65F,y+r*.25F,z-r*.54F,r*1.3F,r*.46F,r*1.08F,0xF6D0E4);
        box(out,x-r*.73F,y-r*.08F,z-r,r*1.46F,r*.35F,r*2,shade(pink,.92F));
    }
    private static void bridge(List<V> out,float ax,float az,float bx,float bz,float y){
        for(int i=0;i<14;i++){
            float t=i/13F,x=ax+(bx-ax)*t,z=az+(bz-az)*t;
            float arch=(float)Math.sin(t*Math.PI)*2.1F;
            box(out,x-.65F,y+arch,z-.65F,1.3F,.45F,1.3F,0xE2D2E2);
            if(i%3==0){box(out,x-.65F,y+arch+.4F,z-.65F,.15F,.75F,.15F,0xC3ABC8);box(out,x+.5F,y+arch+.4F,z+.5F,.15F,.75F,.15F,0xC3ABC8);}
            if(i==0||i==13){float ground=height(x,z);box(out,x-.5F,ground,z-.5F,1,Math.max(.1F,y-ground),1,0xADA2C2);}
        }
    }
    private static void floatingIsland(List<V> out,float x,float y,float z,float r,int id){
        for(int layer=0;layer<5;layer++){
            float width=r*(1-layer*.16F),yy=y-layer*1.25F;
            box(out,x-width,yy-1.25F,z-width*.74F,width*2,1.28F,width*1.48F,layer==0?0xD8B5D4:shade(0xB6ACCE,1-layer*.06F));
        }
        tree(out,x-.7F,y+.2F,z,.95F,id);
        pavilion(out,x+1.0F,y+.1F,z+.3F,.42F);
    }
    private static void pavilion(List<V> out,float x,float y,float z,float s){
        box(out,x-1.6F*s,y,z-1.6F*s,3.2F*s,.4F*s,3.2F*s,0xC9BDDB);
        for(int a=-1;a<=1;a+=2)for(int b=-1;b<=1;b+=2)box(out,x+a*1.12F*s-.08F,y,z+b*1.12F*s-.08F,.16F*s,2.6F*s,.16F*s,0xC1A2BC);
        for(int tier=0;tier<2;tier++){
            float yy=y+(2.6F+tier*1.15F)*s,r=(1.9F-tier*.6F)*s;
            for(int i=0;i<4;i++){
                double a=Math.PI/4+i*Math.PI/2,b=a+Math.PI/2;
                quad(out,new Vec3(x+Math.cos(a)*r,yy,z+Math.sin(a)*r),new Vec3(x+Math.cos(b)*r,yy,z+Math.sin(b)*r),new Vec3(x,yy+.85*s,z),new Vec3(x,yy+.85*s,z),i%2==0?0x857DAB:0xADA0CC);
            }
        }
    }
    private static void box(List<V> out,float x,float y,float z,float w,float h,float d,int c){
        Vec3 a=new Vec3(x,y,z),b=a.add(w,0,0),cc=a.add(w,0,d),dd=a.add(0,0,d);
        quad(out,a,b,b.add(0,h,0),a.add(0,h,0),c);quad(out,b,cc,cc.add(0,h,0),b.add(0,h,0),shade(c,.8F));
        quad(out,cc,dd,dd.add(0,h,0),cc.add(0,h,0),shade(c,.7F));quad(out,dd,a,a.add(0,h,0),dd.add(0,h,0),c);
        quad(out,a.add(0,h,0),b.add(0,h,0),cc.add(0,h,0),dd.add(0,h,0),c);
    }
}
