#version 150
uniform sampler2D DiffuseSampler;
uniform sampler2D BloomSampler;
uniform vec2 InSize;
uniform float Domain;
uniform float Garden;
uniform float Impact;
uniform float Clock;
uniform float Mode;
uniform float Age;
uniform float ChargeExtra;
uniform vec2 FocalPoint;
in vec2 texCoord;
out vec4 fragColor;
const float PI=3.14159265359;
void main(){
    if(Mode>2.5){
        vec2 focus=clamp(FocalPoint,vec2(.08),vec2(.92));
        vec2 delta=texCoord-focus;
        float impact=step(144.,Age)*exp(-max(0.,Age-144.)*.18)*Domain;
        float forming=exp(-pow((Age-116.)/6.,2.))*Domain;
        float before=smoothstep(134.,140.,Age)*(1.-step(144.,Age))*Domain;
        // One readable contact recoil, rather than an incessant camera shake.
        float zoom=(impact*.031+forming*.009);
        vec3 scene=texture(DiffuseSampler,texCoord).rgb*.58;
        scene+=texture(DiffuseSampler,clamp(texCoord-delta*zoom,vec2(.001),vec2(.999))).rgb*.27;
        scene+=texture(DiffuseSampler,clamp(texCoord-delta*zoom*2.,vec2(.001),vec2(.999))).rgb*.15;
        scene*=1.-before*.15;
        scene=mix(scene,vec3(1.,.91,.70),impact*.24);
        scene+=texture(BloomSampler,texCoord).rgb*(.40*Domain+.38*impact);
        scene*=1.-smoothstep(.35,.85,length(texCoord-.5))*.18*Domain;
        fragColor=vec4(clamp(scene,0.,1.),1.);return;
    }
    if(Mode>1.5){
        vec2 focus=clamp(FocalPoint,vec2(.1),vec2(.9));
        vec2 delta=texCoord-focus;
        float hit=step(160.,Age)*exp(-max(0.,Age-160.)*.28)*Domain;
        float roar=exp(-pow((Age-105.)/7.,2.))*Domain;
        float radius=length(delta);
        vec2 bend=normalize(delta+vec2(.0001))*sin(radius*52.-Age*.8)*hit*.005;
        vec3 scene=texture(DiffuseSampler,clamp(texCoord+bend,vec2(.001),vec2(.999))).rgb;
        scene+=texture(BloomSampler,texCoord).rgb*(.30*Domain+.20*Impact);
        scene=mix(scene,vec3(1.,.91,.96),hit*.23);
        scene+=roar*vec3(.020,.010,.025);
        scene*=1.-smoothstep(.4,.85,length(texCoord-.5))*.07*Domain;
        fragColor=vec4(clamp(scene,0.,1.),1.);return;
    }
    vec2 center=texCoord-.5;
    float radial=length(center),edge=smoothstep(.13,.72,radial);
    float entry=Mode>.5?step(44.,Age)*exp(-pow((Age-47.)/8.,2.)):exp(-pow((Age-23.)/9.,2.));
    float takeover=exp(-pow((Age-96.)/2.5,2.));
    float shock=Mode>.5?entry:takeover;
    float contact=Mode>.5?(Age<124.?0.:exp(-(Age-124.)*.42)):pow(Impact,1.45);
    float preAge=Mode>.5?124.:104.;
    float anticipation=smoothstep(preAge-7.,preAge-3.,Age)*(1.-step(preAge,Age));
    vec2 focus=clamp(FocalPoint,vec2(.08),vec2(.92));
    vec2 fromFocus=texCoord-focus;
    float holeFalloff=1.-smoothstep(.10,.56,length(fromFocus));
    float ripple=sin(radial*38.-Age*.15)*exp(-abs(radial-(Age-(Mode>.5?38.:16.))*.017)*13.)*entry;
    float reverse=max(0.,Age-172.);
    float motionTime=Mode>.5?(min(Age,44.)+ChargeExtra-reverse*reverse*(4./3.))*.05:Clock;
    vec2 bend=center*(ripple*.13+sin(radial*31.-motionTime*1.4)*.003*Domain*edge);
    bend+=fromFocus*anticipation*.011*Domain;
    vec2 uv=clamp(texCoord+bend,vec2(.001),vec2(.999));
    // A single short spatial recoil after the slow opening. Five bounded taps
    // converge on the actual spell, rather than shaking the vanilla camera.
    float bookPeripheral=smoothstep(.10,.34,length(fromFocus));
    float zoom=(Mode>.5?shock*.025+contact*.034:(shock*.009+contact*.010)*bookPeripheral)*Domain*holeFalloff;
    vec3 scene=texture(DiffuseSampler,uv).rgb*.38;
    scene+=texture(DiffuseSampler,clamp(uv-fromFocus*zoom,vec2(.001),vec2(.999))).rgb*.23;
    scene+=texture(DiffuseSampler,clamp(uv-fromFocus*zoom*2.,vec2(.001),vec2(.999))).rgb*.18;
    scene+=texture(DiffuseSampler,clamp(uv-fromFocus*zoom*3.,vec2(.001),vec2(.999))).rgb*.13;
    scene+=texture(DiffuseSampler,clamp(uv-fromFocus*zoom*4.,vec2(.001),vec2(.999))).rgb*.08;
    scene*=1.-anticipation*.12*Domain;
    float fringePixels=Mode>.5?1.+shock*4.+contact*5.:(shock*1.9+contact*2.2)*bookPeripheral;
    vec2 fringe=normalize(fromFocus+vec2(.0001))*fringePixels/InSize*Domain*holeFalloff;
    float fringeMix=(Mode>.5?.42:.24)*Domain*holeFalloff;
    scene.r=mix(scene.r,texture(DiffuseSampler,clamp(uv+fringe,vec2(.001),vec2(.999))).r,fringeMix);
    scene.b=mix(scene.b,texture(DiffuseSampler,clamp(uv-fringe,vec2(.001),vec2(.999))).b,fringeMix);
    float luma=dot(scene,vec3(.2126,.7152,.0722));
    if(Mode>.5){
        float stopped=smoothstep(44.,49.,Age)*(1.-smoothstep(162.,172.,Age));
        // One outward negative-colour wave, followed by a still silver world.
        float wave=1.-smoothstep(.015,.08,abs(radial-max(0.,Age-44.)*.025));
        vec3 negative=vec3(1.)-scene.bgr;
        negative=mix(negative,vec3(dot(negative,vec3(.333)))*vec3(1.,.78,.96),.30);
        scene=mix(scene,negative,entry*wave*.82*Domain);
        // The world pass freezes terrain colours before luminous spell geometry.
        // Preserve the staff, gold rings and violet verdict in the composite.
        // No HUD clock: the world-space clock is physically inside the black hole.
        scene+=entry*vec3(.18,.12,.05)*Domain;
        scene+=contact*vec3(.16,.15,.24)*Domain;
        float bars=1.-smoothstep(.018,.033,min(texCoord.y,1.-texCoord.y));
        scene*=1.-bars*stopped*.82*Domain;
    }else{
        // Crimson covenant: neutral surfaces take on claret shadows, while the
        // carved ivory seal and organic red highlights retain their tonal range.
        vec3 enchanted=scene*vec3(1.04,.73,.78)+vec3(.010,.001,.004)*Domain;
        scene=mix(scene,enchanted,.62*Domain);
        scene+=takeover*vec3(.055,.002,.008)*Domain;
        // Contact gives one ivory-red edge, then immediately returns to the
        // readable claret domain. Repeated slams retain separate silhouettes.
        scene+=contact*vec3(.039,.009,.013)*(1.-smoothstep(.03,.60,length(fromFocus)))*Domain;
    }
    scene*=1.-edge*(Mode>.5?.24:.12)*Domain;
    vec3 bloom=texture(BloomSampler,texCoord).rgb;
    scene+=bloom*((Mode>.5?.65:.53)*Domain+.30*Garden+(Mode>.5?.28:.14)*Impact);
    fragColor=vec4(clamp(scene,0.,1.),1.);
}
