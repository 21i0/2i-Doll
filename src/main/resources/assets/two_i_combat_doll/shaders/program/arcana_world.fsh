#version 150
uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform sampler2D TerrainDepthSampler;
uniform sampler2D ClockSampler;
uniform sampler2D GalaxySampler;
uniform sampler2D LandscapeSampler;
uniform sampler2D CrimsonSampler;
uniform sampler2D CrimsonGroundSampler;
uniform mat4 InvProjection;
uniform mat4 CameraRotation;
uniform vec3 Eye;
uniform vec3 PlanetAnchor;
uniform vec4 BookContact;
uniform mat4 Planets0;
uniform mat4 Planets1;
uniform mat4 Planets2;
uniform mat4 Planets3;
uniform mat4 Planets4;
uniform mat4 Planets5;
uniform mat4 Planets6;
uniform mat4 Planets7;
uniform mat4 SystemCenters0;
uniform mat4 SystemCenters1;
uniform mat4 HoleTrail0;
uniform mat4 HoleTrail1;
uniform float TrailCount;
uniform vec3 Ground;
uniform vec3 Lens;
uniform vec2 OutSize;
uniform float Domain;
uniform float Mode;
uniform float TerrainPass;
uniform float TerrainDepthReady;
uniform float FloorStyle;
uniform float Takeover;
uniform float Age;
uniform float Impact;
uniform float Clock;
uniform float ChargeExtra;
uniform float VisualQuality;
in vec2 texCoord;
out vec4 fragColor;
const float PI=3.14159265359;
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);}
float fbm(vec2 p){float s=0.,w=.55;for(int i=0;i<4;i++){s+=noise(p)*w;p=mat2(1.6,-1.2,1.2,1.6)*p+7.1;w*=.48;}return s;}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
float sdLine(vec2 p,vec2 a,vec2 b){vec2 d=b-a;return length(p-a-d*clamp(dot(p-a,d)/dot(d,d),0.,1.));}
// One clock drives the clockwork, bodies, star field and their reflections.
// A held charge can continue ticking; ChargeExtra is latched when it is released.
float astralAge(){float reverse=max(0.,Age-172.);return min(Age,44.)+ChargeExtra-reverse*reverse*(4./3.);}
float astralAngle(){return astralAge()*.0045;}
float starsAt(vec2 p,float scale,float time){
    vec2 cell=floor(p*scale),q=fract(p*scale)-.5;
    vec2 j=vec2(hash(cell),hash(cell+77.3))-.5;q-=j*.64;
    float d=length(q),aa=max(.018,min(.07,length(fwidth(p))*scale*.55));
    float core=1.-smoothstep(aa*.25,aa,d);
    float halo=exp(-d*32.)*.22;
    float sparkle=exp(-abs(q.x)*210.-abs(q.y)*14.)+exp(-abs(q.y)*210.-abs(q.x)*14.);
    float bright=step(.992,hash(cell+5.));
    return step(.92,hash(cell+39.))*(core*1.7+halo+sparkle*bright*.45)*(.8+.2*sin(time*.6+hash(cell)*80.));
}
float stars(vec2 p,float scale){return starsAt(p,scale,Clock);}
// Stable polar cells move exponentially inward, making curved accelerating star trails.
vec3 stellarInfall(vec2 p,float horizon){
    float time=astralAge()*.05;
    float r=length(p),a=atan(p.y,p.x),lr=log(max(.05,r));
    vec2 field=vec2((a-lr*.83-time*.032)*37.,(lr+time*.14)*11.);
    vec2 cell=floor(field),q=fract(field)-.5;
    q-=vec2(hash(cell+5.),hash(cell+71.))*.48-.24;
    float seed=hash(cell+103.);
    float core=exp(-q.x*q.x*2200.-q.y*q.y*180.);
    float trail=exp(-q.x*q.x*2100.-q.y*q.y*19.)*.34;
    float close=1.-smoothstep(horizon*1.1,horizon*3.,r);
    vec3 color=mix(vec3(.48,.69,1.),vec3(1.,.64,.37),close*.65);
    float mask=smoothstep(horizon*1.008,horizon*1.18,r)*(1.-smoothstep(1.5,2.8,r));
    return (core+trail)*step(.77,seed)*color*mask*(1.+close*.65);
}
vec3 galacticSky(vec3 ray){
    float time=astralAge()*.05;
    // The original baked panorama carries costly multi-scale cloud/dust detail.
    // Sample a celestial direction, never screen UV: mirror and sky share it.
    vec2 turned=rot(astralAngle()*.08)*ray.xz;
    ray=vec3(turned.x,ray.y,turned.y);
    vec3 pole=normalize(vec3(.52,.74,.43));
    vec3 east=normalize(cross(vec3(0.,1.,0.),pole));
    vec3 north=cross(pole,east);
    float latitude=asin(clamp(dot(ray,pole),-1.,1.));
    float longitude=atan(dot(ray,north),dot(ray,east));
    vec2 uv=vec2(fract(longitude/(2.*PI)+.5),.5-latitude/PI);
    // Leave headroom for the shared bloom pass so the warm core retains dust detail.
    vec3 sky=texture(GalaxySampler,uv).rgb*.78;
    // A sparse near-star layer remains crisp at any framebuffer size.
    vec2 starUV=vec2(atan(ray.z,ray.x)/PI,asin(clamp(ray.y,-1.,1.))/PI);
    sky+=starsAt(starUV,145.,time)*vec3(.66,.78,1.)*.64;
    sky+=starsAt(starUV+vec2(19.3,7.7),290.,time)*vec3(.75,.79,.89)*.16;
    return sky;
}
vec3 cosmos(vec3 ray,bool astral){
    if(astral)return galacticSky(ray);
    float time=astral?astralAge()*.05:Clock;
    vec2 p=vec2(atan(ray.z,ray.x)/PI,asin(clamp(ray.y,-1.,1.))/PI);
    float n=fbm(p*9.+vec2(time*.004,0.));float cloud=pow(max(0.,n-.22),2.2);
    float s=starsAt(p,150.,time)+starsAt(p+19.3,260.,time)*.48;
    vec3 nebula=astral?mix(vec3(.08,.015,.24),vec3(.02,.14,.23),noise(p*16.)):mix(vec3(.16,.005,.025),vec3(.055,.008,.038),noise(p*16.));
    return vec3(.002,.003,.009)+cloud*nebula*(astral?1.8:1.0)+s*(astral?vec3(.88,.9,1.):vec3(1.,.52,.48));
}
vec3 gear(vec2 p,vec2 center,float radius,float angle,float teeth){
    vec2 q=rot(angle)*(p-center);float r=length(q),a=atan(q.y,q.x);
    float outer=radius*(.92+.08*smoothstep(-.25,.25,cos(a*teeth)));
    float mask=(1.-smoothstep(outer-.001,outer+.001,r))*smoothstep(radius*.68,radius*.70,r);
    float axle=exp(-abs(r-radius*.22)*900.);
    float spokes=pow(max(0.,cos(a*6.)),22.)*step(radius*.23,r)*(1.-step(radius*.72,r));
    float bevel=exp(-abs(r-outer+.002)*1400.)+exp(-abs(r-radius*.70)*1000.);
    return (mask*.43+spokes*.36+axle*.8)*vec3(.62,.34,.09)+bevel*vec3(.9,.70,.30)*.6;
}
vec3 clockFace(vec2 p,float reveal){
    // Slow clockwise movement changes continuously into a fast counter-clockwise rewind.
    float angle=astralAngle();
    vec2 q=rot(angle)*p/.355;float r=length(q);
    if(r>1.03)return vec3(0.);
    vec2 uv=vec2(q.x,-q.y)*.5+.5;
    vec4 art=texture(ClockSampler,uv);
    vec3 color=art.rgb*(1.05+.20*sin(atan(q.y,q.x)+.7));
    // Actual independently moving gears live behind the engraved face.
    color+=gear(q,vec2(-.15,.10),.27,angle*3.,18.);
    color+=gear(q,vec2(.20,.03),.23,-angle*4.+.1,16.);
    color+=gear(q,vec2(.04,-.23),.19,angle*5.,14.);
    vec2 h=rot(-angle*5.-.45)*q;
    float hour=1.-smoothstep(.010,.018,sdLine(h,vec2(0,-.12),vec2(0,.49)));
    vec2 m=rot(-angle*13.+1.55)*q;
    float minute=1.-smoothstep(.006,.012,sdLine(m,vec2(0,-.16),vec2(0,.72)));
    float ornate=exp(-abs(length((h-vec2(0,.37))*vec2(1.,.65))-.065)*110.);
    float axle=exp(-abs(r-.037)*150.);
    color+=(hour*.80+minute*.96+ornate*.52+axle)*vec3(1.,.77,.33);
    // A restrained amber halo keeps the clock recognisable inside a genuinely black horizon.
    return color*reveal*(1.-smoothstep(.98,1.03,r));
}
const float BODY_SEED[30]=float[30](
    .41,.12,.85,.27,.72,.52,.94,.18,.63,.37,
    .75,.24,.56,.89,.32,.68,.09,.45,.81,.16,
    .58,.91,.35,.14,.77,.49,.22,.66,.98,.04);
vec3 orbitBaseU(){return normalize(vec3(.985,.09,.15));}
vec3 orbitBaseV(){vec3 u=orbitBaseU(),raw=vec3(-.04,.98,-.21);return normalize(raw-u*dot(raw,u));}
vec3 primaryOrbitV(float index){
    vec3 u=orbitBaseU(),v=orbitBaseV();float incline=(index-2.5)*.006;
    return v*cos(incline)+cross(u,v)*sin(incline);
}
vec3 satelliteOrbitU(float system){return orbitBaseU()*cos(system*.31)+orbitBaseV()*sin(system*.31);}
vec3 satelliteOrbitV(float system,float order){
    vec3 u=orbitBaseU(),v=orbitBaseV();
    vec3 turned=v*cos(system*.31)-u*sin(system*.31);
    float incline=.12*sin(system*1.1)+(order-1.5)*.012;
    return turned*cos(incline)+cross(u,v)*sin(incline);
}
vec4 celestialSystem(int index){return index<4?SystemCenters0[index]:SystemCenters1[index-4];}
vec4 celestialBody(int index){
    if(index<4)return Planets0[index];
    if(index<8)return Planets1[index-4];
    if(index<12)return Planets2[index-8];
    if(index<16)return Planets3[index-12];
    if(index<20)return Planets4[index-16];
    if(index<24)return Planets5[index-20];
    if(index<28)return Planets6[index-24];
    return Planets7[index-28];
}
vec3 planetPalette(float seed){
    vec3 blue=mix(vec3(.035,.13,.31),vec3(.10,.51,.62),seed);
    vec3 violet=mix(vec3(.12,.035,.28),vec3(.56,.16,.43),seed);
    vec3 gold=mix(vec3(.32,.14,.045),vec3(.75,.47,.19),seed);
    return seed<.35?blue:(seed<.70?violet:gold);
}
const vec3 SYSTEM_TINT[6]=vec3[6](vec3(.64,.29,.09),vec3(.045,.31,.66),
    vec3(.055,.47,.37),vec3(.72,.51,.26),vec3(.39,.14,.60),vec3(.09,.23,.48));
vec3 celestialTint(int index){
    int system=index<6?index:(index-6)%6;
    vec3 base=SYSTEM_TINT[system];
    if(index<6)return base;
    float order=float((index-6)/6);
    return mix(base,vec3(.40,.46,.56),.52+order*.055);
}
// Exactly thirty cheap sphere bounds are tested. Only the nearest actual body
// gets noise, lighting and surface detail; no ray marching or texture arrays.
vec3 celestialBodies(vec3 background,vec3 ray,vec3 origin){
    float nearest=1.e6,bodyIndex=-1.,bodySeed=0.,ringHit=0.;
    vec3 hit=vec3(0.),normal=vec3(0.);vec4 nearestBody=vec4(0.);
    vec3 halo=vec3(0.);
    for(int id=0;id<30;id++){
        float index=float(id);
        if(index>=(VisualQuality<1.5?20.:(VisualQuality<2.5?26.:30.)))break;
        float seed=BODY_SEED[id];
        vec4 body=celestialBody(id);float radius=body.w;
        if(radius<.001)continue;
        vec3 delta=body.xyz-origin;float forward=dot(ray,delta);
        if(forward<.01)continue;
        float d2=max(0.,dot(delta,delta)-forward*forward);
        bool hasRing=id==1||id==4;
        float bound=radius*(hasRing?2.20:1.16);
        if(d2>bound*bound)continue;
        float edge=sqrt(d2)/radius;
        if(edge>1.)halo+=celestialTint(id)*exp(-(edge-1.)*30.)*(id<6?.20:.12);
        if(d2<radius*radius){
            float travel=forward-sqrt(max(0.,radius*radius-d2));
            if(travel>.01&&travel<nearest){
                nearest=travel;bodyIndex=index;bodySeed=seed;nearestBody=body;ringHit=0.;
                hit=origin+ray*travel;normal=(hit-body.xyz)/radius;
            }
        }
        if(hasRing){
            vec3 ringNormal=normalize(cross(orbitBaseU(),primaryOrbitV(index))+orbitBaseU()*.18);
            float denominator=dot(ray,ringNormal);
            if(abs(denominator)>.001){
                float travel=dot(delta,ringNormal)/denominator;
                vec3 offset=origin+ray*travel-body.xyz;
                float radial=length(offset)/radius;
                if(travel>.01&&travel<nearest&&radial>1.27&&radial<2.12){
                    float stripe=.52+.48*sin(radial*130.+noise(offset.xz*4.)*.8);
                    float gaps=smoothstep(.025,.07,abs(radial-1.71));
                    if(stripe*gaps>.16){
                        nearest=travel;bodyIndex=index;bodySeed=seed;nearestBody=body;ringHit=radial;
                        hit=origin+ray*travel;normal=ringNormal*sign(-denominator);
                    }
                }
            }
        }
    }
    background+=halo;
    if(bodyIndex<0.)return background;
    vec4 body=nearestBody;
    float seed=bodySeed;
    vec3 tint=celestialTint(int(bodyIndex));
    vec3 lightDirection=normalize(Eye-hit);
    float diffuse=max(0.,dot(normal,lightDirection));
    float rim=pow(1.-max(0.,dot(normal,-ray)),3.);
    float proximity=exp(-length(body.xyz-Eye)/24.);
    // Tick energy pulses pass from the clock into the orbital bodies. The pulse
    // itself freezes, and runs backward with everything else during the finale.
    float tickPhase=astralAge()/11.;
    float pulse=pow(max(0.,cos(tickPhase*2.*PI-length(body.xyz-PlanetAnchor)*.25)),18.);
    vec3 color;
    if(ringHit>.5){
        float bands=.55+.45*sin(ringHit*147.);
        color=mix(tint,vec3(.70,.56,.37),.42)*bands*(.19+.75*diffuse);
        color+=vec3(.20,.35,.65)*pulse*.18;
    }else{
        float spin=astralAge()*(bodyIndex<6?.024:.013)*(.65+seed*1.4);
        float longitude=atan(normal.z,normal.x)+spin;
        float latitude=asin(clamp(normal.y,-1.,1.));
        vec2 map=vec2(longitude*1.25,latitude*2.7);
        float terrain=fbm(map*3.3+seed*17.);
        float gas=.5+.5*sin(latitude*(20.+seed*22.)+terrain*4.);
        float mineral=pow(noise(map*31.),5.);
        float detail=bodyIndex<6&&bodyIndex>2.5?mix(.45,1.30,gas):mix(.35,1.22,terrain);
        color=tint*detail*(.07+.92*diffuse);
        float terminator=exp(-abs(dot(normal,lightDirection))/.09);
        color+=terminator*tint*.14+mineral*vec3(.35,.40,.55)*diffuse;
        float specular=pow(max(0.,dot(reflect(-lightDirection,normal),-ray)),36.);
        color+=specular*vec3(.34,.46,.65)*(.2+proximity);
        color+=rim*mix(tint,vec3(.31,.50,1.),.6)*(.22+proximity*.90);
        color+=rim*pulse*vec3(.66,.55,.23)*.32;
        // A coherent system colour makes the primary and its moving moons read
        // as a local group, while retaining rocky/icy satellite surface detail.
        color+=tint*(bodyIndex<6?.035:.018);
    }
    // Near the independently controlled black hole, the atmosphere is pulled
    // into a bright cold edge; the lensed ray gives the body its stretched image.
    color+=rim*proximity*vec3(.18,.34,.85)*.38;
    return color;
}
vec3 orbitalTraces(vec3 ray,vec3 origin){
    vec3 light=vec3(0.);
    for(int i=0;i<6;i++){
        float index=float(i);vec3 u=orbitBaseU(),v=primaryOrbitV(index);
        vec3 normal=cross(u,v);float denominator=dot(ray,normal);
        if(abs(denominator)<.001)continue;
        float travel=dot(PlanetAnchor-origin,normal)/denominator;
        if(travel<.01)continue;
        vec3 delta=origin+ray*travel-PlanetAnchor;
        vec2 p=vec2(dot(delta,u),dot(delta,v));
        float radius=18.+index*13.2,eccentricity=.035+index*.003;
        vec2 ellipse=vec2((p.x+radius*eccentricity)/radius,p.y/(radius*sqrt(1.-eccentricity*eccentricity)));
        float distance=abs(length(ellipse)-1.)*radius;
        if(distance>.40)continue;
        float aa=max(.025,travel/OutSize.y*.7);
        float line=exp(-distance/max(.035,aa));
        light+=line*vec3(.018,.033,.065);
    }
    // Each primary has a small, visibly separate satellite system. Bounds are
    // rejected before tracing its two representative real moon orbits. These
    // centres come from the same CPU Kepler solution as the rendered bodies.
    for(int system=0;system<6;system++){
        vec4 parent=celestialSystem(system);vec3 delta=parent.xyz-origin;
        float forward=dot(delta,ray);if(forward<.01)continue;
        bool rings=system==1||system==4;
        float first=rings?parent.w*2.55:parent.w+.95;
        float spacing=rings?.82:1.10;
        float outer=first+spacing*3.;
        if(dot(delta,delta)-forward*forward>outer*outer*1.08)continue;
        for(int orbit=0;orbit<2;orbit++){
            float order=float(orbit)*3.,radius=first+spacing*order;
            vec3 u=satelliteOrbitU(float(system)),v=satelliteOrbitV(float(system),order);
            vec3 normal=cross(u,v);float denominator=dot(ray,normal);
            if(abs(denominator)<.001)continue;
            float travel=dot(delta,normal)/denominator;if(travel<.01)continue;
            vec3 local=origin+ray*travel-parent.xyz;
            vec2 p=vec2(dot(local,u),dot(local,v));
            float e=.018+order*.006;
            vec2 ellipse=vec2((p.x+radius*e)/radius,p.y/(radius*sqrt(1.-e*e)));
            float distance=abs(length(ellipse)-1.)*radius;
            if(distance>.32)continue;
            float aa=max(.020,travel/OutSize.y*.65);
            float line=exp(-distance/max(.027,aa));
            light+=line*(SYSTEM_TINT[system]*.23+vec3(.055,.065,.09));
        }
    }
    return light;
}
vec4 holeTrailPoint(int index){return index<4?HoleTrail0[index]:HoleTrail1[index-4];}
// At most six finite analytic segments, and zero cost while the hole is still.
// Camera-relative world positions also give the real water its matching trail.
vec3 holeMotionTrail(vec3 ray,vec3 origin){
    if(TrailCount<2.)return vec3(0.);
    vec3 light=vec3(0.);
    for(int i=0;i<6;i++){
        if(float(i+1)>=TrailCount)break;
        vec4 a=holeTrailPoint(i),b=holeTrailPoint(i+1);
        if(max(a.w,b.w)<.002)continue;
        vec3 segment=b.xyz-a.xyz,w=origin-a.xyz;
        float length2=dot(segment,segment),along=dot(ray,segment);
        if(length2<.0001)continue;
        float denominator=max(.0001,length2-along*along);
        float u=clamp((dot(segment,w)-along*dot(ray,w))/denominator,0.,1.);
        vec3 closest=a.xyz+segment*u;
        float travel=dot(closest-origin,ray);
        if(travel<0.)continue;
        float distance=length(origin+ray*travel-closest);
        float strength=mix(a.w,b.w,u)*(1.-float(i)*.095);
        float width=.68+strength*1.42;
        if(distance>width*3.0)continue;
        // Wide gravitational sheath and a compact, bright spine make the wake
        // read as displaced mass rather than a thin laser line. Slow travelling
        // ripples reinforce its viscous, sticky motion.
        float sheath=exp(-distance*distance/(width*width*3.8));
        float ribbon=exp(-distance*distance/(width*width));
        float core=exp(-distance*distance/(width*width*.075));
        float thread=.62+.38*sin(u*17.+float(i)*2.7-astralAge()*.035);
        float viscous=.72+.28*sin(u*31.-astralAge()*.075+float(i)*1.8);
        vec3 tint=mix(vec3(.19,.035,.46),vec3(.055,.34,.59),u);
        light+=(sheath*tint*.14+ribbon*tint*.36+core*vec3(.32,.43,.62)*.32)*strength*thread*viscous;
    }
    return light;
}
// Both the sky and the water reflection trace this exact same scene. World
// positions are camera-relative; a reflected ray starts at the real water face.
vec3 astralSky(vec3 ray,vec3 origin){
    vec3 right=normalize(mat3(CameraRotation)*vec3(1,0,0));
    vec3 up=normalize(mat3(CameraRotation)*vec3(0,1,0));
    vec3 facing=normalize(cross(right,up));
    float denominator=dot(ray,facing);
    float travel=dot(Eye-origin,facing)/(abs(denominator)<.0001?.0001:denominator);
    vec3 offset=origin+ray*travel-Eye;
    vec2 p=vec2(dot(offset,right),dot(offset,up))/20.;
    float r=length(p),grow=smoothstep(3.,44.,Age),horizon=.42*mix(.018,1.,grow);
    bool visible=travel>0.&&abs(denominator)>.001;
    vec3 bent=ray;
    if(visible){
        float deflect=.13*grow/max(.06,r*r)*(1.-smoothstep(1.5,3.2,r));
        vec2 source=p*(1.+deflect);
        bent=normalize(Eye-origin+(right*source.x+up*source.y)*20.);
    }
    vec3 result=cosmos(bent,true);
    // Keep luminous dust on both sides; the local backdrop leaves contrast for
    // the lens and flowing material instead of washing the disc into the Milky Way.
    if(visible)result*=1.-.22*exp(-r*r*.74)*grow;
    result+=orbitalTraces(bent,origin);
    result=celestialBodies(result,bent,origin);
    if(!visible)return result;
    float time=astralAge()*.05;
    float inside=1.-smoothstep(horizon-.003,horizon+.003,r);
    float angle=atan(p.y,p.x);
    vec3 spectral=mix(vec3(.34,.10,1.),vec3(.08,.82,1.),.5+.5*cos(angle));
    float photon=exp(-abs(r-horizon-.007)*310.);
    float corona=exp(-abs(r-horizon-.014)*30.)*(.72+.28*noise(vec2(angle*5.,r*9.-time*.1)));
    vec3 light=photon*vec3(.88,.92,1.)*1.9+corona*spectral*.9;
    // A broad, finite annulus has dark lanes and bright filaments. Its outer
    // flow extends past three horizon radii, without enlarging the hole itself.
    // Every phase uses the shared astronomical clock: stop and rewind together.
    vec2 disc=rot(.10)*p;float discR=length(vec2(disc.x,disc.y*4.65));
    float discAngle=atan(disc.y*4.65,disc.x);
    float scaledR=discR/max(.008,horizon);
    float flow=fbm(vec2(discAngle*5.-time*.65,scaledR*15.));
    float annulus=smoothstep(1.42,1.82,scaledR)*(1.-smoothstep(3.18,3.62,scaledR));
    float streamR=scaledR+.075*sin(discAngle*3.-time*.28+flow*3.);
    vec3 bandDistance=(vec3(streamR)-vec3(2.72,2.16,3.34))/vec3(.31,.20,.09);
    vec3 bands=exp(-bandDistance*bandDistance);
    float band=dot(bands,vec3(.72,.39,.22));
    float lane=sin(streamR*43.+flow*7.+discAngle*3.);
    float aaLane=max(.12,fwidth(streamR*43.));
    float threads=.20+.80*smoothstep(-.34-aaLane,.52+aaLane,lane);
    float clumps=.5+.5*sin(discAngle*4.-streamR*2.7-time*.44+flow*4.);
    threads*=.22+.78*smoothstep(.23,.84,clumps);
    threads*=.64+.36*noise(vec2(discAngle*31.-time*.31,streamR*83.));
    // The rear half disappears behind the horizon; the lower front ribbon
    // crosses its edge while leaving the central clock readable.
    float front=(1.-inside)+inside*(1.-smoothstep(-.018,.018,disc.y))
        *smoothstep(horizon*.57,horizon*.82,r)*.88;
    float doppler=.57+.43*(.5+.5*cos(discAngle-.3));
    vec3 diskColor=mix(vec3(.34,.075,.61),vec3(.27,.69,.88),.5+.5*cos(discAngle));
    light+=annulus*band*threads*diskColor*front*doppler*1.02;
    // The distant disc folds above the hole as two separated lensed arcs.
    float arcR=length(vec2(p.x,p.y*.76))/max(.008,horizon);
    vec2 arcDistance=(vec2(arcR)-vec2(1.18,1.095))/vec2(.028,.016);
    vec2 arcs=exp(-arcDistance*arcDistance);
    float arc=dot(arcs,vec2(1.,.30));
    arc*=smoothstep(.005,.055,p.y)*(1.-smoothstep(horizon*.83,horizon*1.10,abs(p.x)));
    arc*=.52+.48*flow;
    light+=arc*mix(vec3(.40,.14,.74),vec3(.44,.76,.91),flow)*.68;
    light+=(exp(-abs(r-horizon*1.30)*400.)*.10+exp(-abs(r-horizon*1.47)*500.)*.045)*spectral;
    result=mix(result,vec3(.00015,.0001,.0005),inside);
    result+=holeMotionTrail(ray,origin)*(1.-inside);
    result+=clockFace(p/max(.018,grow),smoothstep(10.,40.,Age))*inside;
    float dawn=smoothstep(0.,40.,Age);
    float dawnGlow=exp(-abs(r-.18*(1.-grow))*18.)*dawn*(1.-grow)*.55;
    result+=dawnGlow*vec3(.20,.38,1.);
    result+=light*(.25+.75*grow);
    result+=stellarInfall(p,horizon)*grow*(1.-inside);
    result+=Impact*exp(-abs(r-horizon)*9.)*vec3(.18,.13,.25);
    return result;
}
vec3 surfaceAt(vec2 uv,float d){
    vec4 v=InvProjection*vec4(uv*2.-1.,d*2.-1.,1.);
    return (CameraRotation*vec4(v.xyz/v.w,0.)).xyz;
}
// Each slope estimate stays on the nearer depth layer at stair edges and cliffs.
vec3 terrainTangent(ivec2 pixel,ivec2 axis,ivec2 size,vec3 surface,float depth){
    ivec2 low=max(pixel-axis,ivec2(0)),high=min(pixel+axis,size-1);
    float dl=texelFetch(DepthSampler,low,0).r,dh=texelFetch(DepthSampler,high,0).r;
    bool useLow=low!=pixel && (high==pixel || abs(dl-depth)<abs(dh-depth));
    ivec2 next=useLow?low:high;
    vec3 neighbor=surfaceAt((vec2(next)+.5)/vec2(size),useLow?dl:dh);
    return useLow?surface-neighbor:neighbor-surface;
}
vec3 terrainNormal(ivec2 pixel,ivec2 size,vec3 surface,float depth,vec3 ray){
    vec3 dx=terrainTangent(pixel,ivec2(1,0),size,surface,depth);
    vec3 dy=terrainTangent(pixel,ivec2(0,1),size,surface,depth);
    vec3 normal=cross(dx,dy);
    float magnitude=dot(normal,normal);
    normal=magnitude>1e-18?normal*inversesqrt(magnitude):-ray;
    if(dot(normal,ray)>0.)normal=-normal;
    // Suppress depth quantization jitter on axis-aligned voxel faces.
    if(abs(normal.y)>.995)return vec3(0,sign(normal.y),0);
    if(abs(normal.x)>.995)return vec3(sign(normal.x),0,0);
    if(abs(normal.z)>.995)return vec3(0,0,sign(normal.z));
    return normal;
}
// Two nearest feature points define closed, irregular stone plates. Their
// bisector distance yields a branching fracture network fixed in world space.
vec2 fracture(vec2 p){
    vec2 cell=floor(p),f=fract(p);float first=10.,second=10.,seed=0.;
    for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
        vec2 g=vec2(x,y),id=cell+g;
        vec2 jitter=vec2(hash(id),hash(id+49.7));
        float d=length(g+jitter-f);
        if(d<first){second=first;first=d;seed=hash(id+101.);}else second=min(second,d);
    }
    return vec2(second-first,seed);
}
// Rotate the floor axes onto the surface. Vertical faces get a full-height
// texture without evaluating the material on three different planes.
mat3 terrainFrame(vec3 normal){
    if(normal.y<-.999)return mat3(vec3(1.,0.,0.),vec3(0.,-1.,0.),vec3(0.,0.,-1.));
    float scale=1./(1.+normal.y);
    float crossTerm=-normal.x*normal.z*scale;
    vec3 tangent=vec3(1.-normal.x*normal.x*scale,-normal.x,crossTerm);
    vec3 bitangent=vec3(crossTerm,-normal.z,1.-normal.z*normal.z*scale);
    return mat3(tangent,normal,bitangent);
}
vec3 crackedGround(vec3 at,vec3 ray,vec3 surfaceNormal){
    mat3 frame=terrainFrame(surfaceNormal);
    vec2 p=(transpose(frame)*(at-Ground)).xz;
    vec2 base=p/18.;
    vec3 faceRay=transpose(frame)*ray;
    vec2 view=faceRay.xz/max(.18,abs(faceRay.y));
    view*=min(1.,3.8/max(.001,length(view)));
    vec2 fullShift=view*(.38/18.);
    float steps=VisualQuality<1.5?6.:10.;
    float low=0.,high=1.,depth=0.;
    // Bounded relief intersection: at most ten march + two refinement samples.
    // The height map is baked; there is no per-step procedural cellular noise.
    for(int i=0;i<10;i++){
        if(float(i)>=steps)break;
        depth=(float(i)+1.)/steps;
        float surface=1.-texture(CrimsonGroundSampler,fract(base+fullShift*depth)).a;
        if(depth>=surface){high=depth;break;}
        low=depth;
    }
    for(int i=0;i<2;i++){
        float middle=(low+high)*.5;
        float surface=1.-texture(CrimsonGroundSampler,fract(base+fullShift*middle)).a;
        if(middle>=surface)high=middle;else low=middle;
    }
    depth=(low+high)*.5;
    vec2 uv=base+fullShift*depth;
    vec4 stone=texture(CrimsonGroundSampler,fract(uv));
    vec2 texel=vec2(1./1024.,0.);
    float hx=texture(CrimsonGroundSampler,fract(uv+texel)).a-texture(CrimsonGroundSampler,fract(uv-texel)).a;
    float hz=texture(CrimsonGroundSampler,fract(uv+texel.yx)).a-texture(CrimsonGroundSampler,fract(uv-texel.yx)).a;
    vec3 reliefNormal=normalize(vec3(-hx*(.38*1024./36.),1.,-hz*(.38*1024./36.)));
    vec3 normal=frame*reliefNormal;
    vec3 light=normalize(vec3(-.48,.77,-.42));
    vec3 faceLight=transpose(frame)*light;
    float diffuse=.29+.71*max(0.,dot(normal,light));
    float shade=1.;
    // Three short light probes shade the lee of the broken rim.
    for(int i=1;i<=3;i++){
        float travel=float(i)*.035;
        float blocker=texture(CrimsonGroundSampler,fract(uv+faceLight.xz*travel)).a;
        shade*=mix(1.,.66,smoothstep(.015,.08,blocker-stone.a-travel*3.));
    }
    float cavity=1.-smoothstep(.13,.58,stone.a);
    vec3 rock=stone.rgb*diffuse*shade*(.50+.50*stone.a);
    float vein=.5+.5*sin(Clock*.60+noise(p*.23)*8.);
    // Deep red underlight sits beneath dark cliff faces, never outlines every
    // plate in an equally bright neon line. Pale rims retain directional light.
    rock+=cavity*vec3(.30,.009,.018)*(.65+.35*vein);
    if(BookContact.w>=0. && BookContact.w<12.){
        vec3 offset=at-BookContact.xyz;
        float range=length(offset.xz);
        float front=.5+BookContact.w*.72;
        float shell=1.-smoothstep(.15,1.25,abs(range-front));
        float residual=exp(-max(0.,front-range)*.85)*step(range,front);
        float light=(shell+.24*residual)*(1.-smoothstep(1.,12.,BookContact.w))
                *(1.-smoothstep(.65,3.2,abs(offset.y)));
        // Light travels along the existing crack bed. Raised plates hide the glow.
        rock+=light*cavity*vec3(.98,.15,.086);
        rock+=light*vec3(.24,.066,.058)*length(reliefNormal.xz)*stone.a;
    }
    rock+=pow(max(0.,dot(reflect(ray,normal),light)),22.)*vec3(.045,.025,.022)*(1.-cavity);
    float farMist=smoothstep(18.,82.,length((at-Ground).xz))*.36;
    rock=mix(rock,vec3(.115,.044,.057),farMist);
    return rock;
}
vec3 wetCliff(vec3 at,vec3 ray,vec3 normal,float time){
    vec3 delta=at-Ground;
    vec2 across=vec2(normal.z,-normal.x);
    float horizontal=length(across);
    vec2 plane=(transpose(terrainFrame(normal))*delta).xz;
    float channel=mix(plane.x,dot(delta.xz,across/max(.001,horizontal)),smoothstep(.01,.30,horizontal));
    float layer=noise(vec2(channel*.45,delta.y*1.5));
    float stone=noise(plane*.63);
    float stream=noise(vec2(channel*1.6,delta.y*.14));
    float flow=.5+.5*sin(delta.y*5.+time*3.1+layer*2.+stream*4.);
    float wet=smoothstep(.43,.74,stream);
    float edge=pow(1.-clamp(dot(-ray,normal),0.,1.),3.);
    vec3 color=mix(vec3(.020,.028,.058),vec3(.057,.072,.132),.60*stone+.40*layer);
    color+=wet*mix(vec3(.014,.035,.095),vec3(.048,.098,.207),flow*flow)*(.54+.46*edge);
    return color;
}
vec3 waterGround(vec3 at,vec3 ray,vec3 surfaceNormal){
    vec2 p=at.xz-Ground.xz;float distance=length(p);
    float time=Mode>.5?astralAge()*.05:Clock;
    float pool=smoothstep(.66,.92,surfaceNormal.y);
    if(pool<=0.)return wetCliff(at,ray,surfaceNormal,time);
    float radial=distance*3.9-time*1.9;
    float a=sin(p.x*2.1+p.y*3.3-time*1.5);
    float wave=sin(radial+a*.16);
    vec2 gradient=vec2(2.1,3.3)*cos(p.x*2.1+p.y*3.3-time*1.5)*.018
        +vec2(-.9,6.1)*cos(p.x*-.9+p.y*6.1+time*1.1)*.008
        +p/max(.1,distance)*cos(radial)*.025;
    vec3 normal=normalize(vec3(-gradient.x,1.,-gradient.y));
    vec3 reflected=reflect(ray,normal);
    vec3 water=vec3(.008,.016,.050)+vec3(.008,.013,.045)*(.5+.5*wave);
    float fresnel=.20+.80*pow(1.-max(0.,dot(-ray,normal)),3.);
    // Reflection starts at this exact water face, so every orbit, moving lens,
    // clock gear and star uses the same spatial and temporal sky definition.
    vec3 reflection=astralSky(reflected,at+normal*.006);
    water+=reflection*(.64+fresnel*.32)*vec3(.90,.94,1.);
    // Perspective-correct ripples and their stretched specular glints replace
    // the old stone colour entirely; no DiffuseSampler term is retained here.
    float aa=max(.035,fwidth(radial)*.8);
    float ripple=1.-smoothstep(.025,.025+aa,abs(sin(radial+a*.13)));
    float glint=pow(max(0.,sin(p.x*.72+p.y*1.8+time*.3)),14.);
    water+=ripple*vec3(.050,.110,.34)*(.22+glint*.78);
    water+=pow(max(0.,wave),22.)*vec3(.035,.070,.20)*fresnel;
    if(pool>=1.)return water;
    return mix(wetCliff(at,ray,surfaceNormal,time),water,pool);
}
// The crimson covenant is authored from geometric edges, carved thorns and a
// living eye. No reference image, landscape bitmap or original green/data motif
// is sampled. All loops have a fixed small bound; no screen-space limbs remain.
float tracedTriangle(vec2 p,float radius,float turn,float progress){
    float distance=10.;
    for(int i=0;i<3;i++){
        float a=turn+float(i)*(2.*PI/3.);
        float b=a+2.*PI/3.;
        vec2 from=vec2(sin(a),cos(a))*radius;
        vec2 to=vec2(sin(b),cos(b))*radius;
        float drawn=clamp(progress*3.-float(i),0.,1.);
        if(drawn>.0001)distance=min(distance,sdLine(p,from,mix(from,to,max(.0001,drawn))));
    }
    return distance;
}
float scarletBlink(float age,float middle){
    return smoothstep(middle-3.,middle,age)*(1.-smoothstep(middle,middle+5.,age));
}
vec2 softCubic(vec2 a,vec2 b,vec2 c,vec2 d,float t){
    float u=1.-t;
    return u*u*u*a+3.*u*u*t*b+3.*u*t*t*c+t*t*t*d;
}
// The former screen-space eyelid limbs are removed. Physical limbs now
// emerge only from separate world-space black portal cavities.
float thornCrown(vec2 p){
    float distance=10.;
    // Six symmetric, closed leaf tips and split thorn stems at the star points.
    // The ornaments are deliberately sparse enough to read from the ground.
    for(int i=0;i<6;i++){
        vec2 q=rot(float(i)*PI/3.)*p-vec2(0.,.94);
        distance=min(distance,sdLine(q,vec2(0.,-.16),vec2(0.,.095)));
        for(int j=-1;j<=1;j+=2){
            float signSide=float(j);
            vec2 v=q*vec2(signSide,1.);
            distance=min(distance,sdLine(v,vec2(0.,-.10),vec2(.055,-.045)));
            distance=min(distance,sdLine(v,vec2(.055,-.045),vec2(.035,.018)));
            distance=min(distance,sdLine(v,vec2(.035,.018),vec2(0.,.06)));
            vec2 coil=v-vec2(.057,-.085);
            float arc=abs(length(coil)-.031);
            arc=max(arc,-coil.y-.014);
            distance=min(distance,arc);
        }
    }
    return distance;
}
float bloodVeins(vec2 eye,float amount){
    if(amount<.001)return 0.;
    float u=clamp((.57-abs(eye.x))/.57,0.,1.);
    float distance=10.;
    for(int i=0;i<7;i++){
        float index=float(i),target=-.29+index*.091;
        float side=eye.x<0.?1.:-1.;
        float seed=index*1.71+side*.9;
        float jitter=(sin(u*34.+seed)*.010+sin(u*73.-seed)*.004)*u;
        float path=target*pow(u,.75)+jitter+.026*sin(seed)*sin(u*5.);
        float grown=smoothstep(.05+index*.035,.66+index*.045,amount);
        if(u<grown){
            distance=min(distance,abs(eye.y-path)*mix(.62,1.25,u));
            // Secondary forks join their parent exactly; they never form a grid.
            for(int j=0;j<2;j++){
                float fork=.24+float(j)*.23+hash(vec2(index,side))*.04;
                float travel=max(0.,u-fork);
                float branch=path+travel*(j==0?.41:-.38)*side+sin(travel*28.)*.007;
                if(u>fork&&u<min(grown,fork+.28))distance=min(distance,abs(eye.y-branch));
            }
        }
    }
    float aa=max(.0008,1.0/OutSize.y);
    return 1.-smoothstep(.0013,.0033+aa,distance);
}
vec3 crimsonCovenant(vec3 background,vec2 p,vec3 ray,float sky){
    float drawn=smoothstep(12.,60.,Age);
    float wrath=smoothstep(153.,192.,Age);
    float presence=sky*Domain*Takeover;
    if(presence<.0001||dot(p,p)>4.41)return background;
    float radius=length(p);
    float aa=max(.0013,1.3/OutSize.y);
    vec3 result=background;
    // A restrained claret nebula silhouettes the seal; the centre remains dark.
    float cloud=fbm(p*3.1+vec2(Clock*.012,-Clock*.007));
    float framing=1.-smoothstep(1.35,2.10,radius);
    float mist=exp(-radius*.95)*pow(max(0.,cloud-.23),1.7)*framing;
    result+=mist*vec3(.19,.005,.028)*presence*drawn;
    float first=tracedTriangle(p,1.06,0.,smoothstep(12.,54.,Age));
    float second=tracedTriangle(p,1.06,PI,smoothstep(26.,70.,Age));
    float edge=min(first,second);
    float ghost=min(tracedTriangle(p,1.11,0.,smoothstep(18.,62.,Age)),
        tracedTriangle(p,1.11,PI,smoothstep(32.,78.,Age)));
    // Dark raised metal has a pale inner bevel and an outer carmine filament.
    float body=1.-smoothstep(.044-aa,.044+aa,edge);
    float bevel=exp(-abs(edge-.033)*215.)+exp(-abs(edge-.008)*270.)*.28;
    float groove=exp(-abs(edge-.019)*540.);
    float engraved=sin(p.x*127.+p.y*81.)*sin(p.x*61.-p.y*113.);
    float grain=noise(p*160.);
    float tarnish=smoothstep(.25,.72,noise(p*39.)*.72+grain*.28);
    vec3 metal=mix(vec3(.105,.051,.046),vec3(.38,.27,.17),tarnish);
    metal+=bevel*vec3(.22,.175,.102);
    metal*=1.-groove*.64;
    metal*=.94+.06*engraved;
    result=mix(result,metal,body*presence);
    result+=exp(-edge*210.)*vec3(.22,.039,.046)*presence;
    float ember=.72+.28*sin(p.x*31.-p.y*43.+Clock*1.7);
    result+=exp(-ghost*265.)*vec3(.43,.029,.046)*presence*ember;
    result+=exp(-ghost*65.)*vec3(.085,.001,.006)*presence;
    float thorns=thornCrown(p);
    float thornBody=(1.-smoothstep(.006,.010+aa,thorns))*drawn;
    vec3 thornMetal=vec3(.42,.27,.24)*(.6+.4*noise(p*51.));
    result=mix(result,thornMetal,thornBody*presence);
    result+=exp(-thorns*180.)*vec3(.14,.017,.023)*drawn*presence;
    // Eye opening, gaze and two purposeful blinks are driven by cast age rather
    // than wall-clock phase, making the scene coherent for every observing client.
    float blink=max(scarletBlink(Age,104.),scarletBlink(Age,148.));
    float opening=smoothstep(56.,96.,Age)*(1.-.988*blink);
    float halfWidth=.58;
    float x=p.x/halfWidth;
    float almond=pow(max(0.,1.-x*x),.72);
    float angry=wrath*.055*(1.-abs(clamp(x,-1.,1.)));
    float upper=(.295*almond-angry)*opening;
    float lower=-.235*almond*opening;
    float centre=.024*(1.-x*x);
    float upperDistance=p.y-centre-upper;
    float lowerDistance=lower+centre-p.y;
    float eyeDistance=max(upperDistance,lowerDistance);
    float extent=1.-smoothstep(.982,1.025,abs(x));
    float eyeMask=(1.-smoothstep(-aa,aa,eyeDistance))*extent*drawn;
    float lidDistance=min(abs(upperDistance),abs(lowerDistance));
    float lid=exp(-lidDistance*190.)*extent;
    float rim=exp(-abs(lidDistance-.013)*160.)*extent;
    vec2 gaze=vec2(.018*sin(Clock*.21),.009*sin(Clock*.14));
    gaze*=1.-wrath;
    vec2 irisPoint=(p-vec2(gaze.x,.024+gaze.y))/.197;
    float irisRadius=length(irisPoint),irisAngle=atan(irisPoint.y,irisPoint.x);
    float lidOcclusion=1.-exp(-max(0.,-eyeDistance)*18.);
    vec2 globe=(p-vec2(0.,.011))/vec2(.605,.324);
    vec3 normal=normalize(vec3(globe,sqrt(max(.01,1.-dot(globe,globe)))));
    float diffuse=clamp(dot(normal,normalize(vec3(-.43,.64,.92))),0.,1.);
    float scleraShade=pow(almond,.64)*(.23+.77*lidOcclusion)*(.38+.62*diffuse);
    vec3 sclera=mix(vec3(.13,.024,.045),vec3(.95,.86,.79),scleraShade);
    sclera=mix(sclera,sclera*vec3(1.,.79,.75),wrath*.52);
    sclera*=.965+.035*noise(p*47.);
    sclera+=pow(max(0.,dot(normal,normalize(vec3(-.4,.58,1.)))),23.)*lidOcclusion*vec3(.12,.115,.11);
    float fibreAngle=irisAngle+.048*sin(irisAngle*12.+irisRadius*5.);
    float fibers=.5+.5*cos(fibreAngle*45.+irisRadius*7.);
    float branching=.5+.5*cos(fibreAngle*69.-irisRadius*4.);
    float fineWeight=1.-smoothstep(.55,2.4,fwidth(fibreAngle)*69.);
    float irisGrain=.39+.25*cos(fibreAngle*17.)+.22*fibers+.14*branching*fineWeight;
    float innerRidge=exp(-abs(irisRadius-.52-.023*cos(irisAngle*13.))*12.);
    vec3 iris=mix(vec3(.115,.013,.032),vec3(.48,.175,.107),irisGrain);
    iris+=innerRidge*vec3(.18,.066,.039)*(.44+.56*fibers);
    float limbus=smoothstep(.77,.955,irisRadius);
    iris=mix(iris,vec3(.034,.009,.018),limbus*.95);
    float pupilRadius=mix(.32,.43,wrath);
    float pupil=1.-smoothstep(pupilRadius-.025,pupilRadius+.025,irisRadius);
    iris=mix(iris,vec3(.001,.0003,.002),pupil);
    vec2 glint=rot(-.34)*(irisPoint-vec2(-.30,.34));
    iris+=exp(-dot(glint*vec2(9.,15.),glint*vec2(9.,15.)))*vec3(.84,.77,.68);
    iris+=exp(-length(irisPoint-vec2(-.11,.48))*39.)*vec3(.34,.24,.20);
    iris+=exp(-abs(irisRadius-.78)*31.)*smoothstep(.1,.76,-irisPoint.y)*vec3(.12,.044,.038);
    vec3 livingEye=mix(sclera,iris,1.-smoothstep(.985,1.02,irisRadius));
    float veins=bloodVeins(p-vec2(0.,.024),wrath)*smoothstep(1.02,1.10,irisRadius);
    livingEye=mix(livingEye,vec3(.46,.003,.019),veins*(.72+.28*wrath));
    result=mix(result,livingEye,eyeMask*presence);
    float flesh=exp(-pow(lidDistance*41.,2.))*extent;
    float wetline=exp(-abs(lowerDistance+.008)*266.)*extent*opening;
    result+=(lid*vec3(.30,.054,.067)+flesh*vec3(.10,.016,.023)
        +rim*vec3(.065,.016,.022)+wetline*vec3(.39,.24,.21))*presence*drawn;
    // Engraved brow ridges draw down in the final act; no concentric data rings.
    vec2 brow=vec2(abs(p.x),p.y);
    float browDistance=abs(brow.y-(.38-.60*pow(brow.x,1.8)-wrath*.087*(1.-clamp(brow.x/.6,0.,1.))));
    browDistance+=max(0.,brow.x-.54)*1.4;
    result+=exp(-browDistance*160.)*vec3(.29,.022,.038)*presence*smoothstep(78.,110.,Age);
    // Discrete ember filaments drift between star points, never Matrix columns.
    vec2 fireUV=p*vec2(4.0,2.8)+vec2(0.,-Clock*.018);
    float dust=stars(fireUV,43.);
    float dustMask=smoothstep(.72,1.0,radius)*(1.-smoothstep(1.55,2.10,radius));
    result+=dust*vec3(.44,.09,.065)*dustMask*presence*drawn*.32;
    result+=Impact*vec3(.14,.008,.025)*sky*framing;
    return result;
}
float bookWaveAge(){
    if(Age<104.||Age>=220.)return -1000.;
    return Age-(104.+12.*min(7.,floor((Age-104.)/12.)));
}
// The validated original rock stage returns in the crimson covenant palette.
// Three bounded analytic layers give solid faces, shoulders and a central valley;
// they never march rays, create terrain/entities or affect the astral staff sky.
vec4 mountainLayer(float x,float y,float layer){
    float seed=layer*31.7+7.3;
    float base=mix(.008,-.055,layer*.5);
    float peak=base,center=0.,summit=.1,width=.4;
    for(int i=-5;i<=5;i++){
        float id=float(i),c=id*.63+(hash(vec2(id,seed))-.5)*.23;
        float valley=.16+.84*smoothstep(.10,.76,abs(c));
        float height=(.095+layer*.13)*(.65+.55*hash(vec2(id+9.,seed)))*valley;
        float w=.28+hash(vec2(id+37.,seed))*.30;
        float dx=mod(x-c+PI,2.*PI)-PI;
        float flank=dx<0.?(1.05+.38*hash(vec2(id,seed+4.))):(.78+.42*hash(vec2(id,seed+8.)));
        float h=base+height*(1.-abs(dx)*flank/w);
        if(h>peak){peak=h;center=x-dx;summit=base+height;width=w/flank;}
        // Independent shoulder faces preserve a broken rocky silhouette.
        for(int j=-1;j<=1;j+=2){
            float side=float(j);
            float offset=side*w*(.37+.15*hash(vec2(id+side*13.,seed+21.)));
            float childHeight=height*(.61+.15*hash(vec2(id+side*31.,seed+34.)));
            float childWidth=w*(.22+.12*hash(vec2(id+side*7.,seed+11.)));
            float childDx=mod(x-c-offset+PI,2.*PI)-PI;
            float child=base+childHeight*(1.-abs(childDx)/childWidth);
            if(child>peak){peak=child;center=x-childDx;summit=base+childHeight;width=childWidth;}
        }
    }
    peak+=(noise(vec2(x*91.+seed,3.1))-.5)*(.012+layer*.005)
        +(noise(vec2(x*217.+seed,17.))- .5)*.005;
    float aa=1.8/OutSize.y;
    float cover=1.-smoothstep(peak-aa,peak+aa,y);
    if(cover<.001)return vec4(0.);
    float h=clamp((y-base)/max(.035,summit-base),0.,1.);
    float spine=center+(1.-h)*(.025+.030*layer)*sin(center*9.+seed);
    float side=x-spine;
    float inward=-sign(center);
    float flankLight=.25+.65*smoothstep(-.15,.15,side*inward/max(.05,width));
    vec2 rockUV=vec2(x*(75.+layer*21.)+y*11.,y*63.);
    float slabs=noise(floor(rockUV*1.5)*.67+seed);
    float erosion=noise(rockUV*.38)*.58+noise(rockUV*.89+19.)*.28+noise(rockUV*2.13)*.14;
    float ribs=pow(1.-abs(noise(vec2((x-spine)*180.+erosion*2.,y*73.))*2.-1.),8.);
    float relief=.55+.45*erosion;
    vec3 shadow=vec3(.022,.014,.021);
    vec3 lit=vec3(.22,.185,.177);
    vec3 rock=mix(shadow,lit,flankLight*relief);
    rock*=.58+.42*slabs;
    rock+=ribs*flankLight*vec3(.023,.015,.018)*(1.-h*.4);
    // Warm silver faces remain matte: the covenant illuminates real rock area,
    // rather than outlining every ridge with the earlier green/gold emission.
    float snow=smoothstep(.63,.94,h+erosion*.22)*smoothstep(.40,.78,flankLight)
        *smoothstep(.30,.66,slabs+erosion*.28);
    rock=mix(rock,vec3(.49,.435,.415)*(.65+.35*erosion),snow*.88);
    float seam=pow(max(0.,1.-abs(sin(rockUV.x*1.8+floor(rockUV.y)*.37))),20.);
    seam*=step(.75,slabs)*(1.-smoothstep(.12,.66,h));
    rock+=seam*vec3(.19,.014,.032)*(.45+.55*erosion);
    float warm=pow(max(0.,1.-abs(sin(x*59.+y*87.))),24.)*step(.87,slabs);
    rock+=warm*vec3(.20,.055,.040)*(1.-h)*.45;
    float haze=(1.-layer*.5)*.27;
    rock=mix(rock,vec3(.066,.035,.048),haze);
    return vec4(rock,cover);
}
vec4 longhuanMountains(vec3 ray){
    vec2 forward=normalize((Eye-Ground).xz);
    vec2 direction=normalize(ray.xz);
    float x=atan(direction.x*forward.y-direction.y*forward.x,dot(direction,forward));
    float y=ray.y/max(.12,length(ray.xz));
    if(y>.25||y<-.34)return vec4(0.);
    float broadHaze=exp(-abs(y+.026)*11.)*.62*smoothstep(-.34,-.21,y);
    float lowCloud=noise(vec2(x*18.+Clock*.007,y*10.));
    vec3 mist=mix(vec3(.045,.022,.028),vec3(.093,.047,.050),lowCloud);
    float atlasY=1.-((y+.012)/.20+.12)/1.25;
    float baseFade=smoothstep(-.040,.010,y);
    vec4 range=texture(CrimsonSampler,vec2(x/(2.*PI)+.5,clamp(atlasY,0.,1.)));
    range.a*=baseFade*smoothstep(-.015,.025,atlasY);
    vec3 rock=range.rgb*vec3(.59,.49,.51);
    rock=mix(rock,mist,(1.-smoothstep(-.037,.066,y))*.72);
    float delayed=bookWaveAge()-(1.25+abs(x)*.70);
    float response=step(0.,delayed)*exp(-max(0.,delayed)*.65);
    rock+=response*vec3(.041,.010,.013)*(.25+rock*2.);
    float alpha=range.a+(1.-range.a)*broadHaze;
    return vec4((rock*range.a+mist*broadHaze*(1.-range.a))/max(alpha,.001),alpha);
}
// Cangsheng's day realm is independent of both the crimson and stellar scenes.
// Bounded analytical ridges, no ray marching and no generated world chunks.
vec4 crystalRange(float azimuth,float elevation,float layer){
    float rise=smoothstep(5.+layer*5.,38.+layer*5.,Age);
    float peak=-.07,center=0.,summit=.25,base=-.07;
    for(int i=-7;i<=7;i++){
        float id=float(i),seed=layer*39.+11.;
        float c=id*.43+(hash(vec2(id,seed))-.5)*.18;
        float central=exp(-c*c*12.);
        float h=(.12+layer*.05+hash(vec2(id+4.,seed))*.20+central*.30)*rise;
        float w=.11+hash(vec2(id+7.,seed))*.16;
        float dx=mod(azimuth-c+PI,2.*PI)-PI;
        float taper=pow(abs(dx)/w,1.15);
        float shoulder=max(0.,1.-abs(dx-w*.34)/(w*.50))*.64;
        float profile=max(1.-taper,shoulder);
        float top=base+h*profile;
        if(top>peak){peak=top;center=azimuth-dx;summit=h;}
    }
    float erosion=noise(vec2(azimuth*110.+layer*17.,elevation*77.));
    peak+=(noise(vec2(azimuth*171.,layer*3.))-.5)*.012*rise;
    float mask=1.-smoothstep(peak-.002,peak+.002,elevation);
    float height=clamp((elevation-base)/max(.03,summit),0.,1.);
    float ridge=sin((azimuth-center)*86.+elevation*12.);
    float light=.38+.48*smoothstep(-.015,.035,azimuth-center)+erosion*.14;
    vec3 lavender=mix(vec3(.28,.29,.47),vec3(.57,.57,.73),light);
    float flutes=pow(.5+.5*sin(azimuth*255.+erosion*3.+elevation*41.),8.);
    lavender*=.88+.12*ridge;lavender+=flutes*vec3(.06,.07,.10);
    float snow=smoothstep(.48,.88,height+erosion*.24);
    vec3 stone=mix(lavender,vec3(.92,.88,.97)*(.86+.14*light),snow*.89);
    float ledges=pow(max(0.,sin(height*28.+azimuth*53.+erosion*2.)),11.);
    float blossom=smoothstep(.40,.73,noise(vec2(azimuth*163.+9.,elevation*121.)))*ledges;
    stone=mix(stone,vec3(.99,.64,.82),blossom*.88);
    // Slim streams cling to the rock face instead of an all-over noise texture.
    float fall=pow(max(0.,1.-abs(sin(azimuth*139.+layer*9.))),65.);
    fall*=smoothstep(.13,.35,height)*(1.-smoothstep(.72,.91,height));
    stone=mix(stone,vec3(.80,.91,1.),fall*.70);
    float facets=pow(max(0.,1.-abs(sin(azimuth*71.+elevation*91.))),30.);
    stone+=facets*vec3(.04,.09,.13)*smoothstep(.50,.90,erosion);
    float mist=(1.-layer*.22)*.43+exp(-pow((elevation+.015)*21.,2.))*.25;
    stone=mix(stone,vec3(.89,.83,.94),mist);
    return vec4(stone,mask);
}
vec3 cangshengSky(vec3 ray){
    vec2 forward=normalize((Eye-PlanetAnchor).xz+vec2(.00001,0.));
    vec2 side=vec2(-forward.y,forward.x);
    vec3 lightDir=normalize(vec3(forward.x*.82-side.x*.49,.62,forward.y*.82-side.y*.49));
    float height=clamp(ray.y*.85+.22,0.,1.);
    vec3 color=mix(vec3(.98,.86,.91),vec3(.57,.74,.96),pow(height,.67));
    float sun=max(0.,dot(ray,lightDir));
    color=mix(color,vec3(1.,.94,.81),pow(sun,11.)*.54);
    color=mix(color,vec3(1.,.99,.92),smoothstep(.9983,.99925,sun)*.93);

    vec2 direction=normalize(ray.xz+vec2(.00001,0.));
    float azimuth=atan(dot(direction,side),dot(direction,forward));
    float elevation=ray.y/max(.18,length(ray.xz));
    float cloudNoise=fbm(vec2(azimuth*2.4,elevation*3.4)+vec2(Clock*.004,12.));
    float wisps=smoothstep(.40,.70,cloudNoise)*smoothstep(-.13,.19,elevation);
    color=mix(color,vec3(1.,.94,.96),wisps*.70);
    float atmospheric=exp(-pow((elevation+.008)*11.,2.));
    color=mix(color,vec3(.94,.87,.96),atmospheric*.53);

    // The panorama is a low ambient ridge behind the nearer 3D cliffs.
    float ridgeY=1.-(elevation+.35)/.80;
    if(ridgeY>=0.&&ridgeY<=1.){
        vec4 mountains=texture(LandscapeSampler,vec2(azimuth/(2.*PI)+.5,ridgeY));
        vec3 ridge=mix(mountains.rgb,vec3(.84,.81,.94),.71);
        color=mix(color,ridge,mountains.a*.37*smoothstep(12.,42.,Age));
    }
    return color;
}
vec3 cangshengGround(vec3 at,vec3 ray,vec3 surfaceNormal){
    vec2 p=at.xz-Ground.xz;
    float radius=length(p);
    vec2 plane=(transpose(terrainFrame(surfaceNormal))*(at-Ground)).xz;
    float pasture=smoothstep(.30,.90,surfaceNormal.y);
    // A continuous world-space pixel grid keeps the new pasture still as the camera moves.
    vec2 tile=(floor((plane+vec2(.013,.037))*8.)+.5)/8.;
    float patch=noise(tile*.115)+.23*noise(tile*.55);
    float strata=noise(vec2(tile.x*.41,tile.y*1.08))+.15*noise(tile*2.);
    float grain=noise(tile*4.3);
    vec3 shale=mix(vec3(.65,.57,.71),vec3(.94,.85,.82),smoothstep(.30,.84,strata));
    vec3 leaf=mix(vec3(.49,.61,.57),vec3(.81,.84,.65),smoothstep(.21,.77,strata));
    if(pasture<1.){
        vec2 bedding=vec2(dot(tile,vec2(.66,.47)),at.y-Ground.y);
        float band=noise(bedding*vec2(.28,2.4));
        vec3 cliff=mix(vec3(.43,.36,.54),vec3(.78,.69,.75),smoothstep(.21,.81,.70*band+.30*strata));
        shale=mix(cliff,shale,pasture);
    }
    vec3 rock=mix(shale,leaf,smoothstep(.59,.73,patch)*mix(.24,1.,pasture))*(.95+.09*grain);
    // Sparse square petals mark the moss; dissolve their sub-pixel detail in the distance.
    float petal=step(.74,patch)*step(.975,hash(floor(tile*4.)));
    rock=mix(rock,vec3(.96,.76,.83),petal*.65*pasture*(1.-smoothstep(18.,40.,length(at))));

    const float contact=160.;
    float elapsed=max(0.,Age-contact);
    float propagation=min(33.,2.8+elapsed*2.4);
    float front=1.-smoothstep(propagation-1.8,propagation+.4,radius);
    float seal=1.-smoothstep(173.,210.,Age);
    float rupture=step(contact,Age)*front*seal;
    // Each sector has its own crooked main fracture and a shorter fork.
    float angular=(atan(p.y,p.x)/6.2831853+.5)*9.;
    float sector=floor(angular);
    float wobble=.16*sin(radius*.72+sector*3.21)+.11*sin(radius*1.8+sector);
    float offset=fract(angular)-.5-wobble;
    float reach=10.+19.*hash(vec2(sector,13.));
    float branchStart=3.+8.*hash(vec2(sector,39.));
    float branchDist=abs(offset-(radius-branchStart)*(.052+.024*cos(sector)));
    float branch=branchDist+max(0.,branchStart-radius)*.25+max(0.,radius-branchStart-9.)*.12;
    float radial=min(abs(offset),branch)*max(.45,radius*.698);
    radial+=smoothstep(reach-1.3,reach+2.,radius)*1.9;
    float ringPhase=radius*.57+noise(p*.44)*.68;
    float concentric=abs(fract(ringPhase)-.5)*1.61+.11;
    concentric+=smoothstep(.16,.56,noise(p*.52+2.))*1.7;
    float distanceToCrack=min(radial,concentric);
    float width=rupture*(.22+.26*hash(vec2(sector,31.)));
    float aa=min(.35,max(.032,fwidth(distanceToCrack)*.64));
    float fracture=(1.-smoothstep(width,width+aa,distanceToCrack))*min(1.,rupture*5.);
    float bevel=(1.-smoothstep(width+.08,width+.42+aa,distanceToCrack))*rupture*(1.-fracture);
    rock=mix(rock,vec3(1.,.84,.78),bevel*.72);
    rock=mix(rock,vec3(.21,.13,.29)+vec3(.12,.05,.11)*exp(-elapsed*.16),fracture*.94);

    float wave=step(contact,Age)*exp(-pow((radius-propagation)/1.65,2.))*exp(-elapsed*.20);
    float lowView=1.-smoothstep(.17,.65,abs(ray.y));
    rock+=wave*vec3(.33,.20,.20)*(.6+.4*lowView);
    return mix(rock,vec3(.73,.68,.82),smoothstep(37.,102.,radius)*.39);
}
// Sword covenant deliberately owns its material and storm. It never enters
// the codex, astral-clock or axolotl branches below.
vec3 swordGround(vec3 at,vec3 ray,vec3 surfaceNormal){
    vec2 p=(transpose(terrainFrame(surfaceNormal))*(at-Ground)).xz;
    vec2 broken=fracture(p*.32);
    float split=1.-smoothstep(.013,.071,broken.x);
    float lip=1.-smoothstep(.065,.15,broken.x);
    float grit=fbm(p*2.8);
    float plate=noise(p*.24+broken.y*19.);
    vec3 stone=mix(vec3(.058,.067,.079),vec3(.145,.153,.158),plate);
    stone*=.68+.32*grit;
    float cliff=1.-smoothstep(.25,.88,surfaceNormal.y);
    if(cliff>0.){
        float seam=noise(vec2(dot(p,vec2(.43,.30)),(at.y-Ground.y)*2.1));
        stone*=1.+cliff*(seam-.36)*.65;
    }
    stone=mix(stone,vec3(.009,.012,.018),split*.90);
    stone+=lip*(1.-split)*vec3(.085,.082,.071);
    float glow=split*(.32+.40*smoothstep(20.,65.,Age));
    float pulse=step(144.,Age)*exp(-max(0.,Age-144.)*.10);
    float range=length((at-Ground).xz);
    float wave=step(144.,Age)*exp(-pow((range-(Age-144.)*.68)/1.6,2.));
    stone+=glow*vec3(.22,.135,.043)+pulse*split*vec3(.35,.22,.07);
    stone+=wave*vec3(.29,.19,.06);
    return mix(stone,vec3(.048,.066,.085),smoothstep(30.,100.,range)*.40);
}
vec3 swordSky(vec3 ray){
    vec3 axis=normalize(Eye);
    vec3 u=normalize(cross(axis,abs(axis.y)>.94?vec3(1.,0.,0.):vec3(0.,1.,0.)));
    vec3 v=normalize(cross(u,axis));
    float front=dot(ray,axis);
    vec3 plane=ray*(length(Eye)/max(.09,front))-Eye;
    vec2 p=vec2(dot(plane,u),dot(plane,v))/10.;
    float r=length(p),a=atan(p.y,p.x);
    float spin=Clock*.16;
    vec2 spiral=vec2(a*1.7+r*1.9-spin,log(.22+r)*3.8+spin*.4);
    float clouds=fbm(spiral);
    float detail=noise(p*6.+clouds*3.);
    vec3 storm=mix(vec3(.006,.013,.024),vec3(.095,.124,.146),clouds*.75+detail*.13);
    float aperture=exp(-r*r*6.5)*step(.05,front);
    storm*=1.-aperture*.95;
    float open=smoothstep(8.,54.,Age)*(1.-smoothstep(166.,210.,Age));
    float radius=.65*open;
    float ring=exp(-abs(r-radius)*21.)*open*step(.05,front);
    float lightning=pow(max(0.,sin(a*11.+clouds*7.+Clock*.4)),8.);
    storm+=ring*(.42+.58*lightning)*vec3(.72,.46,.17);
    float inner=exp(-r*r*18.)*smoothstep(90.,120.,Age)*step(.05,front);
    storm+=inner*vec3(.50,.34,.14)*open;
    return storm;
}
void main(){
    vec2 uv=texCoord;bool astral=Mode>.5;
    vec4 local=InvProjection*vec4(uv*2.-1.,1.,1.);
    vec3 ray=normalize(mat3(CameraRotation)*local.xyz);
    vec3 right=normalize(mat3(CameraRotation)*vec3(1,0,0));
    vec3 up=normalize(mat3(CameraRotation)*vec3(0,1,0));
    ivec2 depthSize=textureSize(DepthSampler,0);
    ivec2 pixel=clamp(ivec2(uv*vec2(depthSize)),ivec2(0),depthSize-1);
    float depth=texelFetch(DepthSampler,pixel,0).r;
    float sky=step(1.,depth);
    vec3 surface=surfaceAt((vec2(pixel)+.5)/vec2(depthSize),depth);
    float range=length(surface.xz-Ground.xz);
    float extent=Mode>2.5?1.-smoothstep(70.,104.,range):1.-smoothstep(80.,112.,range);
    float takeover=(Mode>.5 && Mode<1.5)?max(Takeover,smoothstep(3.,38.,Age)):Takeover;
    float reveal=clamp(takeover*Domain,0.,1.);
    float coverage=(1.-sky)*extent*reveal;
    if(TerrainPass>.5){
        vec3 original=texture(DiffuseSampler,uv).rgb;
        if(coverage<.0001){fragColor=vec4(original,1.);return;}
        vec3 n=terrainNormal(pixel,depthSize,surface,depth,ray);
        vec3 material;
        if(Mode>2.5)material=swordGround(surface,ray,n);
        else if(Mode>1.5)material=cangshengGround(surface,ray,n);
        else if(FloorStyle>.5)material=waterGround(surface,ray,n);
        else{
            material=crackedGround(surface,ray,n);
            float after=bookWaveAge();
            float front=after*2.8;
            float ring=exp(-pow((range-front)/.9,2.))*step(0.,after)*(1.-smoothstep(6.,10.,after));
            material+=ring*vec3(.13,.010,.021);
        }
        fragColor=vec4(mix(original,material,coverage),1.);return;
    }
    // A later entity can occlude the painted rock at this pixel. Keep its own
    // color grading and leave the already-shaded terrain behind it alone.
    float painted=0.;
    if(coverage>.0001 && TerrainDepthReady>.5 && texelFetch(TerrainDepthSampler,pixel,0).r==depth)
        painted=coverage;
    if(Mode>2.5){
        vec3 original=texture(DiffuseSampler,uv).rgb;
        if(sky*reveal>.0001)original=mix(original,swordSky(ray),sky*reveal);
        vec3 steel=original*vec3(.70,.79,.89);
        original=mix(original,steel,reveal*.30*(1.-painted));
        fragColor=vec4(clamp(original,0.,1.),1.);return;
    }
    if(Mode>1.5){
        vec3 original=texture(DiffuseSampler,uv).rgb;
        if(sky*reveal>.0001)original=mix(original,cangshengSky(ray),sky*reveal);
        vec3 pastel=original*vec3(1.025,.98,1.015)+vec3(.022,.014,.024);
        original=mix(original,pastel,reveal*.18*(1.-painted));
        fragColor=vec4(clamp(original,0.,1.),1.);return;
    }
    vec3 billboardNormal=normalize(cross(right,up));
    float denom=dot(ray,billboardNormal);float plane=dot(Eye,billboardNormal)/denom;
    bool visible=plane>0.&&abs(denom)>.001&&length(Eye)>1.;
    vec3 at=ray*plane-Eye;
    vec2 p=vec2(dot(at,right),dot(at,up))/20.;
    float r=length(p),angle=atan(p.y,p.x);
    float grow=astral?smoothstep(3.,44.,Age):smoothstep(42.,122.,Age);
    float horizon=.42*mix(.018,1.,grow);
    // Analytic thin-lens deflection of the actual framebuffer, with a smooth finite support.
    vec2 warped=uv;
    if(visible&&Lens.z>.0001){
        vec2 dv=uv-Lens.xy;vec2 metric=dv*vec2(OutSize.x/OutSize.y,1.);
        float rr=length(metric)/Lens.z;
        float deflect=(astral?.22:.035)*grow/max(.18,rr*rr)*(1.-smoothstep(1.2,3.2,rr));
        float torque=astral?smoothstep(172.,210.,Age)*.12*exp(-abs(rr-1.3)*2.):.018*sin(Clock*.18)*exp(-abs(rr-1.)*2.);
        warped=Lens.xy+rot(torque)*(dv*(1.+deflect*Domain));
    }
    vec3 scene=texture(DiffuseSampler,clamp(warped,vec2(.001),vec2(.999))).rgb;
    float luma=dot(scene,vec3(.2126,.7152,.0722));
    float stopped=smoothstep(43.5,44.,Age)*(1.-smoothstep(162.,172.,Age));
    vec3 graded=astral?mix(scene,vec3(luma)*vec3(.62,.64,.76),stopped*.94):mix(scene,scene*vec3(.92,.26,.33)+vec3(luma*.11,.002,.008),.64);
    graded*=1.-(astral?.30:.08)*Takeover*Domain;
    // Preserve the saturated floor materials produced before entity rendering.
    scene=mix(scene,graded,Domain*(1.-painted));
    float skyPresence=astral?max(Takeover,smoothstep(3.,38.,Age)):Takeover;
    // Reject terrain before the celestial query. The floor pass already traced
    // its reflected sky; it must not pay for a second invisible forward query.
    if(sky*skyPresence*Domain>.0001){
        vec3 background=astral?astralSky(ray,vec3(0.)):cosmos(ray,false);
        scene=mix(scene,background,sky*skyPresence*Domain);
    }
    // The low range dissolves into haze behind the sky seal and real terrain.
    if(!astral&&sky*Takeover*Domain>.001){
        vec4 mountains=longhuanMountains(ray);
        scene=mix(scene,mountains.rgb,mountains.a*sky*Takeover*Domain);
    }
    if(!astral&&visible)scene=crimsonCovenant(scene,p,ray,sky);
    float vignette=smoothstep(.3,.78,length(uv-.5));scene*=1.-vignette*Domain*Takeover*.16;
    fragColor=vec4(clamp(scene,0.,1.),1.);
}
