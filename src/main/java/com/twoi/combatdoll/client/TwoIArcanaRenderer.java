package com.twoi.combatdoll.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.config.TwoIVisualConfig;
import com.twoi.combatdoll.combat.TwoIArcanaTimeline;
import com.twoi.combatdoll.combat.TwoIBookSlamLayout;
import com.twoi.combatdoll.combat.DollCombatAccess;
import com.twoi.combatdoll.combat.LonghuanBookFlightGoal;
import com.twoi.combatdoll.client.compat.LegacyStarfieldVisuals;
import com.twoi.combatdoll.companion.client.render.TwoIStarfieldEffects;
import com.twoi.combatdoll.companion.dimension.world.TwoIStarfieldDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.IdentityHashMap;

/** Bounded world meshes; the scarlet codex has its own art, separate from the stellar staff. */
@EventBusSubscriber(modid = TwoICombatDollMod.MODID, value = Dist.CLIENT)
public final class TwoIArcanaRenderer {
    public static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(TwoICombatDollMod.MODID,
            "textures/effect/two_i_arcana.png");
    public static final ResourceLocation SCARLET_ATLAS = ResourceLocation.fromNamespaceAndPath(TwoICombatDollMod.MODID,
            "textures/effect/scarlet_codex.png");
    private static final RenderType TYPE = RenderType.entityTranslucentEmissive(ATLAS, false);
    private static final RenderType SCARLET_TYPE = RenderType.entityTranslucentEmissive(SCARLET_ATLAS, false);
    public static final ResourceLocation SCARLET_ARMS_ATLAS = ResourceLocation.fromNamespaceAndPath(TwoICombatDollMod.MODID,
            "textures/effect/scarlet_octopus.png");
    private static final RenderType SCARLET_ARMS_TYPE = RenderType.entityTranslucentEmissive(SCARLET_ARMS_ATLAS, false);
    private static final List<LivingEntity> CASTERS = new ArrayList<>(4);
    // Supporting books are ordinary companion geometry, independent of the
    // four expensive simultaneous spell scenes allowed by CASTERS.
    private static final List<LivingEntity> BOOK_RIDERS = new ArrayList<>();
    private static final List<LivingEntity> SWORD_RIDERS = new ArrayList<>();
    private static final int MINT = 0xA0FFDB, WHITE = 0xE4FFF8, CYAN = 0x82CFFF, LILAC = 0xC6A0FF;
    private static final float[] EYE = {0, 0, 1, .5F}, SEAL = {0, .5F, .5F, 1};
    private static final float[] SPARK = {.5F, .5F, .625F, .625F};
    private static final float[] COVER = {.5F, .75F, .75F, 1}, PAGE = {.75F, .75F, 1, 1};
    private static final float[] SOLID = {.504F, .635F, .51F, .641F};
    private static final float[] RED_COVER = {0, 0, .5F, .5F};
    private static final float[] PARCHMENT = {.5F, 0, 1, 368F/1024};
    private static final float[] PAGE_EDGE = {514F/1024,386F/1024,894F/1024,510F/1024};
    private static final float[] HEX_EYE = {0, .5F, .5F, 1};
    private static final float[] IRIS = {896F/1024, 384F/1024, 1, .5F};
    private static final int ROSE_TOP = 596;
    private static final float[] ROSE = {.5F, ROSE_TOP/1024F, 1, 1};
    private static final float[] FALLBACK_LIDS = {518F/1024,516F/1024,764F/1024,591F/1024};
    private static final float[] FALLBACK_VEINS = {770F/1024,516F/1024,1016F/1024,591F/1024};
    private static final float[] RED_SOLID = {1020F/1024, 1020F/1024, 1020F/1024, 1020F/1024};
    private static final int SCARLET = 0xD52646, IVORY = 0xF3C7B1;
    private static final IdentityHashMap<LivingEntity,RoseBed> ROSE_BEDS = new IdentityHashMap<>();
    private static final IdentityHashMap<LivingEntity, BookContacts> BOOK_CONTACTS = new IdentityHashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel lastLevel;
    private static int lastVertices;
    private static int lastTentacles, lastTentacleVertices, lastBookSlam = -1;
    private static int lastPortals,lastPortalVertices,lastPortalOpeningOnly;
    private static float lastPortalEyeGap=Float.POSITIVE_INFINITY,lastPortalRootError,lastPortalRootRadius;
    public static float spellMode, spellAge=-1, spellChargeExtra;
    private TwoIArcanaRenderer() { }
    public static int lastVertices() { return lastVertices; }
    public static int lastTentacleCount() { return lastTentacles; }
    public static int lastTentacleVertices() { return lastTentacleVertices; }
    public static int lastBookSlamIndex() { return lastBookSlam; }
    public static int lastPortalCount(){return lastPortals;}
    public static int lastPortalVertices(){return lastPortalVertices;}
    public static int lastPortalOpeningOnlyCount(){return lastPortalOpeningOnly;}
    public static float lastPortalMinEyeGap(){return lastPortals==0?0:lastPortalEyeGap;}
    public static float lastPortalMaxRootError(){return lastPortalRootError;}
    public static float lastPortalMaxRootRadiusRatio(){return lastPortalRootRadius;}
    private static void resetPortals(){
        lastPortals=lastPortalVertices=lastPortalOpeningOnly=0;
        lastPortalEyeGap=Float.POSITIVE_INFINITY;lastPortalRootError=lastPortalRootRadius=0;
    }
    public static int floorFrames() { return ArcanaWorldPass.floorFrames(); }
    public static boolean skyTaken() {
        if(!TwoIArcanaPost.enabled()||TwoIVisualConfig.STRENGTH.get()<=.001)return false;
        if(ClientTimeStop.active())return true;
        var player=Minecraft.getInstance().player;if(player==null)return false;
        for(var doll:CASTERS)if(!doll.isRemoved()&&doll.distanceToSqr(player)<72*72
                &&takeover(doll,age(doll,0))>.1F)return true;
        return false;
    }
    public static float showAge(float partial) {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().equals(TwoIStarfieldDimensions.KEY)
                ? TwoIStarfieldEffects.showAge(partial) : LegacyStarfieldVisuals.showAge(level, partial);
    }
    private static float age(LivingEntity doll, float partial) { return DollCombatAccess.state(doll).age(doll, partial); }
    private static float takeover(LivingEntity doll,float age){
        var kind=DollCombatAccess.state(doll).kind();
        if(kind==com.twoi.combatdoll.combat.WeaponKind.SWORD)return PistonSwordScene.takeover(age);
        if(kind==com.twoi.combatdoll.combat.WeaponKind.AXOLOTL)return TwoIArcanaTimeline.presence(age)*TwoIArcanaTimeline.smooth(4,32,age);
        return kind==com.twoi.combatdoll.combat.WeaponKind.STAFF?TwoIArcanaTimeline.staffTakeover(age):TwoIArcanaTimeline.takeover(age);
    }
    public static int quality() {
        ParticleStatus particles = Minecraft.getInstance().options.particles().get();
        return Math.min(TwoIVisualConfig.QUALITY.get(), particles == ParticleStatus.MINIMAL ? 1
                : particles == ParticleStatus.DECREASED ? 2 : 3);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (lastLevel != mc.level) {
            CASTERS.clear(); BOOK_RIDERS.clear(); SWORD_RIDERS.clear(); ROSE_BEDS.clear(); BOOK_CONTACTS.clear(); lastLevel = mc.level;
            TwoIArcanaPost.close();
        }
        if (mc.level == null || mc.player == null) return;
        if (ClientCombatClock.now() % 5 != 0) return;
        CASTERS.clear();
        BOOK_RIDERS.clear();
        SWORD_RIDERS.clear();
        for (var entity : mc.level.entitiesForRendering()) {
            if(entity instanceof LivingEntity swordRider && PistonSwordFlightRenderer.riding(swordRider)
                    && swordRider.distanceToSqr(mc.player)<80*80)SWORD_RIDERS.add(swordRider);
            if (entity instanceof LivingEntity rider && LonghuanBookFlightGoal.riding(rider)
                    && rider.distanceToSqr(mc.player) < 80 * 80)
                BOOK_RIDERS.add(rider);
            if (entity instanceof LivingEntity doll && (doll instanceof DollCombatAccess || doll instanceof net.minecraft.world.entity.player.Player)
                    && DollCombatAccess.state(doll).armed() && (doll instanceof DollCombatAccess || age(doll,0)>=0)
                    && age(doll,0) < TwoIArcanaTimeline.DURATION && doll.distanceToSqr(mc.player) < 80 * 80)
                CASTERS.add(doll);
        }
        if(PistonSwordFlightRenderer.riding(mc.player)&&!SWORD_RIDERS.contains(mc.player))SWORD_RIDERS.add(mc.player);
        CASTERS.sort(Comparator.comparingDouble((LivingEntity doll) -> age(doll,0)>=0?0:1)
                .thenComparingDouble(doll -> doll.distanceToSqr(mc.player)));
        if (CASTERS.size() > 4) CASTERS.subList(4, CASTERS.size()).clear();
        ROSE_BEDS.keySet().removeIf(entity -> !CASTERS.contains(entity));
        BOOK_CONTACTS.keySet().removeIf(entity -> !CASTERS.contains(entity));
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        boolean terrain = event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        if (!terrain && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean garden = TwoIVisualConfig.GARDEN.get() && (mc.level.dimension().equals(TwoIStarfieldDimensions.KEY)
                || LegacyStarfieldVisuals.isGarden(mc.level));
        if (!garden && CASTERS.isEmpty() && BOOK_RIDERS.isEmpty() && SWORD_RIDERS.isEmpty() && !ClientTimeStop.active()) {
            lastVertices=lastTentacles=lastTentacleVertices=0;lastBookSlam=-1;resetPortals();return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float time = (ClientCombatClock.now() % 240_000L) + partial;
        float domain = ClientTimeStop.active()?1:0, impact = 0, takeover = 0, mainAge = ClientTimeStop.age();
        float selectedWeight = -1, floorStyle = 1;
        float chargeExtra=0;
        spellMode=ClientTimeStop.active()?1:0;
        Vec3 mainEye = Vec3.ZERO, mainNormal = new Vec3(0,0,-1), mainGround = Vec3.ZERO,mainAnchor=Vec3.ZERO;
        Vec3 camera = event.getCamera().getPosition();
        for (LivingEntity doll : CASTERS) {
            float age = age(doll,partial);
            if (age < 0 || age >= TwoIArcanaTimeline.DURATION || doll.isRemoved()) continue;
            float proximity = 1 - TwoIArcanaTimeline.smooth(30,72,(float)camera.distanceTo(doll.position()));
            float weight = TwoIArcanaTimeline.presence(age) * proximity;
            // Global time stop intensity must never take part in selecting the local
            // caster. Otherwise easing/proximity < 1 leaves Eye and Ground at zero.
            if (weight > selectedWeight) {
                selectedWeight = weight; mainAge = age;spellMode=DollCombatAccess.state(doll).kind().ordinal();
                floorStyle = doll instanceof DollCombatAccess access ? access.combatKind().ordinal() : spellMode;
                var state=DollCombatAccess.state(doll);
                if(state.kind()==com.twoi.combatdoll.combat.WeaponKind.STAFF){
                    Vec3 hole=BlackHoleMotion.sample(doll,state,partial);
                    mainEye=hole.subtract(camera);mainAnchor=state.stageAnchor(doll).subtract(camera);
                    mainGround=state.sceneOrigin(doll).subtract(camera);chargeExtra=state.chargeExtra(doll,partial);
                }else if(state.kind()==com.twoi.combatdoll.combat.WeaponKind.SWORD){
                    mainEye=state.stageAnchor(doll).subtract(camera);mainAnchor=mainEye;
                    mainGround=state.sceneOrigin(doll).subtract(camera);chargeExtra=0;
                }else if(state.kind()==com.twoi.combatdoll.combat.WeaponKind.AXOLOTL){
                    mainEye=state.stageAnchor(doll).subtract(camera);mainAnchor=state.sceneOrigin(doll).subtract(camera);
                    mainGround=state.target(doll).subtract(camera);chargeExtra=0;
                }else{
                    mainEye=state.stageAnchor(doll).subtract(camera);
                    Vec3 origin = state.sceneOrigin(doll);
                    mainGround = origin.subtract(camera);
                    int wave = TwoIArcanaTimeline.bookSlamAt(age);
                    mainAnchor = wave < 0 ? mainGround :
                            bookContacts(doll, origin, state.target(doll), age).hits[wave].subtract(camera);
                    chargeExtra = 0;
                }
                mainNormal = mainEye.normalize().scale(-1);
                takeover = takeover(doll,age) * proximity;
            }
            var selectedKind=DollCombatAccess.state(doll).kind();
            float strike=selectedKind==com.twoi.combatdoll.combat.WeaponKind.BOOK
                    ?TwoIArcanaTimeline.bookSlamStrength(age):selectedKind==com.twoi.combatdoll.combat.WeaponKind.AXOLOTL
                    ?AxolotlDreamScene.impact(age):selectedKind==com.twoi.combatdoll.combat.WeaponKind.SWORD
                    ?PistonSwordScene.impact(age):TwoIArcanaTimeline.impact(age);
            impact = Math.max(impact,strike*proximity);
        }
        domain = Math.max(domain, Math.max(0, selectedWeight));
        // Replace the sky before drawing luminous meshes; do not overwrite those meshes with a sky mask.
        spellAge=mainAge;spellChargeExtra=chargeExtra;
        if (selectedWeight > .001F)
            TwoIArcanaPost.world(domain, takeover, mainAge, impact, time, mainEye, mainNormal, mainGround,mainAnchor,chargeExtra, floorStyle, terrain, event);
        if (terrain) return;
        lastTentacles=lastTentacleVertices=0;lastBookSlam=-1;
        resetPortals();
        PoseStack pose = event.getPoseStack(); pose.pushPose();
        try {
            // AFTER_LEVEL is dispatched after vanilla has popped its view matrix.
            pose.mulPose(event.getModelViewMatrix());
            int total=0;
            // These RenderTypes use the shared immediate buffer. Finish one
            // atlas before requesting the other: holding both consumers would
            // leave the first BufferBuilder already ended ("Not building!").
            for(int pass=0;pass<2;pass++){
                boolean scarlet=pass==1;RenderType type=scarlet?SCARLET_TYPE:TYPE;
                Mesh mesh=new Mesh(pose,mc.renderBuffers().bufferSource().getBuffer(type),scarlet);
                if(garden&&!scarlet)garden(mesh,time,camera);
                int i=0;
                for(LivingEntity doll:CASTERS){
                    if(doll.isRemoved()||doll.level()!=mc.level)continue;
                    if(DollCombatAccess.state(doll).kind()==com.twoi.combatdoll.combat.WeaponKind.AXOLOTL)continue;
                    if(DollCombatAccess.state(doll).kind()==com.twoi.combatdoll.combat.WeaponKind.SWORD)continue;
                    boolean book=DollCombatAccess.state(doll).kind()==com.twoi.combatdoll.combat.WeaponKind.BOOK;
                    if(book!=scarlet)continue;
                    float age=age(doll,partial);
                    if(age<0){orbitWeapon(mesh,doll,time,partial);continue;}
                    if(age>=TwoIArcanaTimeline.DURATION)continue;
                    if(!TwoIArcanaPost.worldAvailable()){
                        float alpha=TwoIArcanaTimeline.takeover(age);
                        if(book)floorCracks(mesh,DollCombatAccess.state(doll).sceneOrigin(doll),time,alpha);
                        else floorWater(mesh,doll.getPosition(partial),time,alpha);
                    }
                    if(book)spell(mesh,doll,age,time,partial,i++<2);
                    else upperSpell(mesh,doll,age,time,partial);
                }
                if(scarlet)for(LivingEntity rider:BOOK_RIDERS)
                    if(!rider.isRemoved()&&rider.level()==mc.level&&LonghuanBookFlightGoal.riding(rider))
                        riddenBook(mesh,rider,time,partial);
                total+=mesh.vertices;mc.renderBuffers().bufferSource().endBatch(type);
            }
            total += renderScarletArms(pose, mc.renderBuffers().bufferSource(), partial, mc.level);
            // The staff uses its own pixel atlas. Finish it before AX.
            total+=renderStaffWeapons(pose,mc.renderBuffers().bufferSource(),time,partial,camera);
            total+=PistonSwordFlightRenderer.render(pose,mc.renderBuffers().bufferSource(),SWORD_RIDERS,partial,camera);
            for(LivingEntity doll:CASTERS){
                if(!doll.isRemoved()&&doll.level()==mc.level&&DollCombatAccess.state(doll).kind()==com.twoi.combatdoll.combat.WeaponKind.SWORD){
                    float sceneAge=age(doll,partial);
                    if(sceneAge>=0&&sceneAge<TwoIArcanaTimeline.DURATION)
                        total+=PistonSwordScene.render(pose,mc.renderBuffers().bufferSource(),doll,sceneAge,time,partial,camera);
                }
                if(!doll.isRemoved()&&doll.level()==mc.level&&DollCombatAccess.state(doll).kind()==com.twoi.combatdoll.combat.WeaponKind.AXOLOTL){
                    float sceneAge=age(doll,partial);
                    if(sceneAge>=0&&sceneAge<TwoIArcanaTimeline.DURATION)
                        total+=AxolotlDreamScene.render(pose,mc.renderBuffers().bufferSource(),doll,sceneAge,time,partial,camera);
                }
            }
            mc.renderBuffers().bufferSource().endBatch();
            lastVertices=total;
        } finally { pose.popPose(); }
        TwoIArcanaPost.render(domain, garden ? 1 : 0, impact, time);
    }

    private static void orbitWeapon(Mesh m,LivingEntity actor,float time,float partial){
        if(DollCombatAccess.state(actor).kind()!=com.twoi.combatdoll.combat.WeaponKind.BOOK)return;
        if(LonghuanBookFlightGoal.riding(actor))return;
        double a=time*.025+actor.getId();
        Vec3 at=actor.getPosition(partial).add(Math.cos(a)*.68,.9+Math.sin(a*1.3)*.12,Math.sin(a)*.68);
        m.pose.pushPose();m.at(at);m.pose.mulPose(Axis.YP.rotation((float)-a));
        m.book(time,1,.72F,.08F);
        m.pose.popPose();
    }

    /** The same single book slides forward to cast and returns underneath its rider. */
    private static void riddenBook(Mesh m,LivingEntity actor,float time,float partial){
        float age=age(actor,partial);
        float cast=age>=0&&age<TwoIArcanaTimeline.DURATION
                ?TwoIArcanaTimeline.smooth(0,30,age)*(1-TwoIArcanaTimeline.smooth(184,TwoIArcanaTimeline.DURATION,age)):0;
        Vec3 forward=direction(actor);
        float body=Mth.rotLerp(partial,actor.yBodyRotO,actor.yBodyRot);
        float idleYaw=-body;
        float spellYaw=(float)Math.toDegrees(Math.atan2(forward.x,forward.z));
        float size=Mth.lerp(cast,1.15F,1.35F);
        // The spine bands reach z=.079, slightly above the flat cover at.072.
        double seatY=-.079*1.15-.01;
        Vec3 local=new Vec3(forward.x*.65*cast,
                Mth.lerp(cast,seatY,.72+Math.sin(time*.065)*.045),forward.z*.65*cast);
        m.pose.pushPose();m.at(actor.getPosition(partial));
        com.customdoll.longhuan.client.DollDanceClient.transform(m.pose,
                com.customdoll.longhuan.client.DollDanceClient.elapsed(actor,partial),.45F);
        m.pose.translate(local.x,local.y,local.z);
        m.pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(cast,idleYaw,spellYaw)));
        m.pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(cast,-90,-12)));
        // The two flat halves span [-.615,.205], with their spine at -.205.
        m.pose.translate(.205F*size*(1-cast),0,0);
        m.book(time,1,size,1,Mth.lerp(cast,180,155));
        m.pose.popPose();
    }
    private static int renderStaffWeapons(PoseStack pose,net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,
                                          float time,float partial,Vec3 camera){
        int vertices=0;
        VertexConsumer out=null;
        for(LivingEntity actor:CASTERS){
            if(actor.isRemoved()||actor.level()!=Minecraft.getInstance().level
                    ||DollCombatAccess.state(actor).kind()!=com.twoi.combatdoll.combat.WeaponKind.STAFF)continue;
            // The first-person item renderer already draws the held staff.
            // Do not put a second full-size world model in the camera's face.
            var mc=Minecraft.getInstance();
            if(actor==mc.player&&mc.options.getCameraType().isFirstPerson()
                    &&(mc.player.getMainHandItem().is(TwoICombatDollMod.STAFF.get())
                    ||mc.player.getOffhandItem().is(TwoICombatDollMod.STAFF.get())))continue;
            float age=age(actor,partial);
            if(age>=TwoIArcanaTimeline.DURATION)continue;
            if(out==null)out=buffers.getBuffer(AstralEdictModel.TYPE);
            pose.pushPose();
            float localTime=time,alpha=1,size=.72F;
            Vec3 at;
            if(age<0){
                double a=time*.025+actor.getId();
                at=actor.getPosition(partial).add(Math.cos(a)*.68,.9+Math.sin(a*1.3)*.12,Math.sin(a)*.68);
                pose.translate(at.x-camera.x,at.y-camera.y,at.z-camera.z);
                pose.mulPose(Axis.YP.rotation((float)-a));
            }else{
                // celestialAge accelerates backwards quadratically at the end.
                // It belongs to the planets/clock, not a physical handheld staff:
                // feeding it to bob/ornament sin() made this weapon jerk rapidly.
                // Keep its own client presentation clock and only fade by age.
                Vec3 forward=direction(actor);
                at=actor.getPosition(partial).add(forward.scale(.8)).add(0,1.2+Math.sin(localTime*.06)*.06,0);
                pose.translate(at.x-camera.x,at.y-camera.y,at.z-camera.z);
                pose.mulPose(Axis.YP.rotation((float)Math.atan2(forward.x,forward.z)));
                pose.mulPose(Axis.ZP.rotationDegrees(-18+TwoIArcanaTimeline.smooth(12,60,age)*36));
                alpha=TwoIArcanaTimeline.presence(age);size=1.12F;
            }
            vertices+=AstralEdictModel.render(pose,out,localTime,alpha,size);
            pose.popPose();
        }
        if(out!=null)buffers.endBatch(AstralEdictModel.TYPE);
        return vertices;
    }
    private static void upperSpell(Mesh m,LivingEntity actor,float age,float time,float partial){
        time=TwoIArcanaTimeline.celestialAge(age,DollCombatAccess.state(actor).chargeExtra(actor,partial));
        float p=TwoIArcanaTimeline.presence(age),hit=TwoIArcanaTimeline.impact(age);
        Vec3 center=actor.getPosition(partial),aim=DollCombatAccess.state(actor).target(actor);
        Vec3 forward=direction(actor);int gold=0xFFE4A8;
        for(int ring=0;ring<3;ring++){
            m.pose.pushPose();m.at(center.add(0,.04+ring*.04,0));
            m.horizontalSeal((1.2F+ring*.9F)*TwoIArcanaTimeline.smooth(ring*8,35+ring*10,age),time*(ring%2==0?.22F:-.18F),ring==1?LILAC:gold,p*.75F);
            m.pose.popPose();
        }
        // Floating stellar fragments gather close to the caster. The sky remains the black hole,
        // with the ornate clock inside its horizon rather than another enormous outer dial.
        for(int i=0;i<8+quality()*4;i++){
            double a=i*2.39996+time*.008;float r=.8F+(i%3)*.22F;
            Vec3 at=center.add(Math.cos(a)*r,.2+(i%7)*.22+Math.sin(time*.04+i)*.06,Math.sin(a)*r);
            m.star(at,.018F+(i%3)*.008F,i%3==0?gold:LILAC,p*.7F);
        }
        // The verdict descends as a multi-layer spear rather than the book's single green ray.
        if(hit>.002F){
            Vec3 top=aim.add(0,30,0);
            m.beam(top,aim,.20F+hit*.7F,0xBBA5FF,hit*.9F);
            m.beam(top,aim,.10F,WHITE,hit);
            for(int i=0;i<12;i++){
                double a=i*Math.PI/6;double r=1+(age-TwoIArcanaTimeline.IMPACT)*.28;
                Vec3 at=aim.add(Math.cos(a)*r,.1,Math.sin(a)*r);
                m.beam(at,at.add(0,3*hit+.5,0),.035F,gold,hit);
            }
            m.pose.pushPose();m.at(new Vec3(aim.x,center.y+.045,aim.z));
            m.horizontalSeal(2+(age-TwoIArcanaTimeline.IMPACT)*.36F,time*2,gold,hit);m.pose.popPose();
        }
    }

    private static Vec3 direction(LivingEntity doll) {
        Vec3 direction = DollCombatAccess.state(doll).target(doll).subtract(doll.position()).multiply(1,0,1).normalize();
        return direction.lengthSqr() < .1 ? new Vec3(0,0,1) : direction;
    }

    /** Low-cost world geometry keeps the floor takeover attached to the entity's feet. */
    private static void floorWater(Mesh m, Vec3 center, float time, float alpha) {
        // The staff takeover is a shallow reflective pool, not a small magic circle.
        // Keep it as bounded line geometry so it remains cheap even when several dolls cast.
        int rings = quality() == 1 ? 6 : 9;
        int segments = quality() == 1 ? 20 : 30;
        float extent = quality() == 1 ? 14.5F : 21.5F;
        m.pose.pushPose();
        m.at(center.add(0, .085, 0));
        // A soft body layer keeps the takeover readable even on dark stone. The
        // ripple lines above it carry the circular shape and hide the square texel
        // boundary at normal viewing distance.
        m.horizontalSolid(extent * 1.02F, 0x081451, alpha * .52F, time * .008F);
        m.horizontalSolid(extent * .72F, 0x28318F, alpha * .28F, -time * .011F);
        m.horizontalSeal(extent * 1.02F, time * .018F, 0x4B8DFF, alpha * .52F);
        m.horizontalSeal(extent * .78F, -time * .026F, 0xB7C9FF, alpha * .28F);
        m.pose.popPose();
        // The floor takeover needs a real translucent body.  Use the atlas' tiny
        // opaque texel for the fan so the pool remains visible over any block
        // texture; the old UV sample landed in transparent atlas space and made
        // the broad water layer disappear in-game.
        m.waterDisc(center.add(0, .050, 0), extent, 36, 0x08164E, alpha * .52F);
        m.waterDisc(center.add(0, .054, 0), extent * .74F, 30, 0x263B91, alpha * .28F);
        m.waterDisc(center.add(0, .058, 0), extent * .42F, 24, 0x6674E5, alpha * .18F);
        for (int ring = 0; ring < rings; ring++) {
            float radius = .62F + ring * (extent - .62F) / rings
                    + Mth.sin(time * (.035F + ring * .006F) + ring * 1.7F) * (.055F + ring * .012F);
            float ringAlpha = alpha * (.82F - ring * .075F);
            int color = ring % 3 == 0 ? 0x67C8FF : ring % 3 == 1 ? 0xB8D8FF : 0x958DFF;
            for (int segment = 0; segment < segments; segment++) {
                double a = segment * Math.PI * 2 / segments + time * .004 * (ring % 2 == 0 ? 1 : -1);
                double b = (segment + 1) * Math.PI * 2 / segments + time * .004 * (ring % 2 == 0 ? 1 : -1);
                float wobbleA = 1F + Mth.sin((float) a * 5F + time * .022F) * .018F;
                float wobbleB = 1F + Mth.sin((float) b * 5F + time * .022F) * .018F;
                Vec3 p = center.add(Math.cos(a) * radius * wobbleA, .058, Math.sin(a) * radius * wobbleA);
                Vec3 q = center.add(Math.cos(b) * radius * wobbleB, .058, Math.sin(b) * radius * wobbleB);
                m.beam(p, q, .017F + ring * .0025F, color, ringAlpha);
                if (segment % 4 == 0) {
                    Vec3 glint = center.add(Math.cos(a) * (radius + .045F), .065, Math.sin(a) * (radius + .045F));
                    m.beam(glint, glint.add(0, .012, 0), .024F, WHITE, ringAlpha * .78F);
                }
            }
        }
        // Broken radial reflections make the surface read as water from every camera angle.
        int rays = quality() == 1 ? 8 : 13;
        for (int i = 0; i < rays; i++) {
            double a = i * Math.PI * 2 / rays + time * .006;
            float start = .18F + (i % 3) * .22F;
            float end = extent * (.62F + (i % 4) * .075F);
            Vec3 p = center.add(Math.cos(a) * start, .062, Math.sin(a) * start);
            Vec3 q = center.add(Math.cos(a) * end, .062, Math.sin(a) * end);
            m.beam(p, q, .010F, i % 3 == 0 ? 0xD0E7FF : 0x5B9CFF, alpha * .25F);
            if (i % 2 == 0) {
                Vec3 bend = center.add(Math.cos(a + .12) * (end * .72F), .064, Math.sin(a + .12) * (end * .72F));
                m.beam(q, bend, .007F, 0xB5C8FF, alpha * .18F);
            }
        }
    }

    private static void floorCracks(Mesh m, Vec3 center, float time, float alpha) {
        for (int i = 0; i < 9; i++) {
            double a=i*Mth.TWO_PI/9+.16*Math.sin(i*5.7);
            float reach=1.5F+(i*7%9)*.32F;
            float ember=alpha*(.58F+.18F*Mth.sin(time*.11F+i));
            Vec3 previous=center.add(Math.cos(a)*.19,.031,Math.sin(a)*.19);
            for(int joint=1;joint<=5;joint++){
                double angle=a+.13*Math.sin(joint*2.89+i*1.7);
                double radius=reach*joint*.20;
                Vec3 next=center.add(Math.cos(angle)*radius,.031,Math.sin(angle)*radius);
                m.beam(previous,next,.044F-joint*.005F,0x310B14,alpha*.85F);
                m.beam(previous.add(0,.004,0),next.add(0,.004,0),.017F-joint*.002F,0xE53B49,ember);
                if(joint==2||joint==4){
                    double branch=angle+(joint==2?-.92:.74);
                    Vec3 endpoint=next.add(Math.cos(branch)*.39,.006,Math.sin(branch)*.39);
                    m.beam(next,endpoint,.009F,0xBF293A,ember*.7F);
                }
                previous=next;
            }
        }
    }

    private static void spell(Mesh m, LivingEntity doll, float age, float time, float partial, boolean sky) {
        float presence = TwoIArcanaTimeline.presence(age), domain = TwoIArcanaTimeline.domain(age);
        var cast=DollCombatAccess.state(doll);
        Vec3 center = cast.sceneOrigin(doll), aim = cast.target(doll);
        Vec3 direction = TwoIBookSlamLayout.forward(center,aim);
        // A thorn-bound leather codex opens from its spine, rather than a green
        // eye floating in front of two unrelated page planes.
        if(!LonghuanBookFlightGoal.riding(doll)) {
            m.pose.pushPose(); m.at(doll.getPosition(partial).add(direction.scale(.65)).add(0, .72 + Math.sin(time * .065) * .045, 0));
            m.pose.mulPose(Axis.YP.rotation((float)Math.atan2(direction.x, direction.z)));
            m.pose.mulPose(Axis.XP.rotationDegrees(-12));
            m.book(time, presence, 1.35F,TwoIArcanaTimeline.smooth(0,38,age)); m.pose.popPose();
        }
        roses(m,doll,age,presence);
        // Sparse, slow embers leave room for the eye and the ground flowers.
        int motes = 6 + quality() * 3;
        for (int i = 0; i < motes; i++) {
            double a = i * 2.39996 + time * .009;
            double y = ((i * .618 + time * .002) % 1.0) * 2.2;
            m.star(center.add(Math.cos(a) * .8, y, Math.sin(a) * .8), .018F, i % 3 == 0 ? IVORY : SCARLET, presence * .55F);
        }
        Vec3 eye = cast.stageAnchor(doll);
        if (sky && domain > .001F && !TwoIArcanaPost.worldAvailable()) {
            m.pose.pushPose(); m.at(eye);
            m.pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
            m.fallbackEye(age,time,domain);
            m.pose.popPose();
        }
    }

    private static int renderScarletArms(PoseStack pose, MultiBufferSource.BufferSource buffers, float partial,
                                         net.minecraft.client.multiplayer.ClientLevel level) {
        int slots = 2;
        Mesh mesh = null;
        for (LivingEntity actor : CASTERS) {
            var cast = DollCombatAccess.state(actor);
            if (actor.isRemoved() || actor.level() != level || cast.kind() != com.twoi.combatdoll.combat.WeaponKind.BOOK) continue;
            float age = age(actor, partial);
            if (age < 0 || age >= TwoIArcanaTimeline.DURATION) continue;
            if (age > TwoIArcanaTimeline.BOOK_PORTAL_OPEN) {
                if (mesh == null) mesh = new Mesh(pose, buffers.getBuffer(SCARLET_ARMS_TYPE), true);
                Vec3 center = cast.sceneOrigin(actor), aim = cast.target(actor);
                bookTentacles(mesh, actor, cast.stageAnchor(actor), center, aim, TwoIBookSlamLayout.forward(center, aim),
                        age, TwoIArcanaTimeline.presence(age));
            }
            if (--slots == 0) break;
        }
        if (mesh == null) return 0;
        buffers.endBatch(SCARLET_ARMS_TYPE);
        return mesh.vertices;
    }

    private static final class BookContacts {
        final long castStart;
        final Vec3[] hits = new Vec3[TwoIArcanaTimeline.bookSlamCount()];
        int nextStrike;

        BookContacts(long castStart) {
            this.castStart = castStart;
        }
    }

    private static void bookTentacles(Mesh mesh, LivingEntity actor, Vec3 eye, Vec3 center, Vec3 aim,
                                      Vec3 forward, float age, float presence) {
        tentacles(mesh, eye, forward, age, presence, bookContacts(actor, center, aim, age).hits);
    }

    private static BookContacts bookContacts(LivingEntity actor, Vec3 center, Vec3 aim, float age) {
        var layout = BOOK_CONTACTS.get(actor);
        long castStart = DollCombatAccess.state(actor).start();
        if (layout == null || layout.castStart != castStart) {
            layout = new BookContacts(castStart);
            for (int wave = 0; wave < layout.hits.length; wave++)
                layout.hits[wave] = TwoIBookSlamLayout.impact(actor.level(), center, aim, wave);
            BOOK_CONTACTS.put(actor, layout);
        }
        // The terrain can change between the portal opening and the actual strike.
        while (layout.nextStrike < layout.hits.length && age >= TwoIArcanaTimeline.bookSlamTick(layout.nextStrike)) {
            int wave = layout.nextStrike++;
            layout.hits[wave] = TwoIBookSlamLayout.impact(actor.level(), center, aim, wave);
        }
        return layout;
    }

    // Standalone geometry captures use a flat field in their supplied world basis.
    private static void tentacles(Mesh mesh, Vec3 eye, Vec3 center, Vec3 aim, Vec3 forward, float age, float presence) {
        Vec3[] hits = new Vec3[TwoIArcanaTimeline.bookSlamCount()];
        for (int wave = 0; wave < hits.length; wave++) hits[wave] = TwoIBookSlamLayout.contact(center, forward, wave);
        tentacles(mesh, eye, forward, age, presence, hits);
    }

    private static void tentacles(Mesh mesh, Vec3 eye, Vec3 forward, float age, float presence, Vec3[] hits) {
        lastTentacles = lastTentacleVertices = 0;
        resetPortals();
        lastBookSlam = TwoIArcanaTimeline.bookSlamAt(age);
        int quality = quality(), portals = quality * 2 + 2;
        Vec3 up = ScarletOctopus.UP;
        Vec3 right = forward.cross(up).normalize();
        float alpha = Math.max(presence, TwoIArcanaTimeline.smooth(54, 92, age)
                * (1 - TwoIArcanaTimeline.smooth(192, 219, age)) * .98F);
        var rig = new ScarletOctopus();
        // Render distant mouths first so their cavity and rim stay behind the nearer arms.
        for (int portal = portals - 1; portal >= 0; portal--) {
            float born = TwoIArcanaTimeline.BOOK_PORTAL_OPEN + (portal % 4) * 2;
            float open = TwoIArcanaTimeline.smooth(born, born + 9, age) * (1 - TwoIArcanaTimeline.smooth(211, 220, age));
            if (open < .002F) continue;
            float emerge = TwoIArcanaTimeline.smooth(76 + (portal % 4) * 2, 90 + (portal % 4) * 2, age)
                    * (1 - TwoIArcanaTimeline.smooth(207, 214, age));
            Vec3 mouth = TwoIBookSlamLayout.portal(eye, forward, portal);
            double hand = portal % 2 == 0 ? -1 : 1;
            Vec3 normal = forward.scale(-1).add(right.scale(-hand * .36)).add(0, -.36, 0).normalize();
            Vec3 baseU = up.cross(normal).normalize(), baseV = normal.cross(baseU).normalize();
            boolean paired = portal + portals < hits.length;
            float radius = paired ? 4.55F : portal < 2 ? 4.1F : 3.45F;
            double tilt = hand * (.27 + (portal % 3) * .23);
            Vec3 u = baseU.scale(Math.cos(tilt)).add(baseV.scale(Math.sin(tilt)));
            Vec3 v = baseU.scale(-Math.sin(tilt)).add(baseV.scale(Math.cos(tilt)));
            int before = mesh.vertices;
            ScarletOctopus.rift(mesh, mouth, u, v, normal, radius, open, alpha, age, portal, false);
            lastPortalVertices += mesh.vertices - before;
            lastPortals++;
            lastPortalEyeGap = Math.min(lastPortalEyeGap, (float)mouth.distanceTo(eye) - radius * 1.35F);
            if (emerge < .002F) lastPortalOpeningOnly++;
            else for (int wave = portal; wave < hits.length; wave += portals) {
                int beforeArm = mesh.vertices;
                boolean upper = wave != portal;
                double offset = paired ? (upper ? 1.44 : -1.44) : 0;
                Vec3 root = mouth.add(normal.scale(-.9)).add(u.scale(offset));
                Vec3 delta = root.subtract(mouth);
                lastPortalRootError = Math.max(lastPortalRootError, (float)Math.abs(delta.dot(normal) + .9));
                lastPortalRootRadius = Math.max(lastPortalRootRadius, (float)Math.hypot(delta.dot(u), delta.dot(v)) / radius);
                Vec3 ground = hits[wave];
                int armQuality = wave < 2 ? quality : Math.min(quality, 2);
                rig.arm(mesh, root, normal, right, forward, ground, age, emerge, alpha * Math.min(1, emerge * 2), wave, armQuality, paired, upper);
                lastTentacles++;
                float after = age - TwoIArcanaTimeline.bookSlamTick(wave);
                if (after >= 0 && after < 10) scarletLanding(mesh, ground, right, forward, after, alpha, quality);
                lastTentacleVertices += mesh.vertices - beforeArm;
            }
            before = mesh.vertices;
            ScarletOctopus.rift(mesh, mouth, u, v, normal, radius, open, alpha, age, portal, true);
            lastPortalVertices += mesh.vertices - before;
        }
    }

    private static void scarletLanding(Mesh mesh, Vec3 ground, Vec3 right, Vec3 forward, float after, float alpha, int quality) {
        double seed = ground.x * .73 + ground.z * .29;
        float light = alpha * (1 - TwoIArcanaTimeline.smooth(3, 10, after));
        int splinters = quality == 1 ? 5 : 9;
        boolean geometryFloor = !TwoIArcanaPost.worldAvailable();
        for (int i = 0; i < splinters; i++) {
            double angle = seed + i * 2.399963;
            Vec3 out = right.scale(Math.cos(angle)).add(forward.scale(Math.sin(angle)));
            Vec3 across = new Vec3(-out.z, 0, out.x);
            if (geometryFloor && i < 5) {
                double radius = Math.min(2.9, .3 + after * .64);
                Vec3 fork = ground.add(out.scale(radius * .52)).add(across.scale(.18));
                mesh.beam(ground, fork, .035F, 0xD35E64, light * .84F);
                mesh.beam(fork, ground.add(out.scale(radius)), .021F, 0xAB414F, light);
            }
            double drift = after * (.19 + .044 * (i % 4));
            double height = after * (.78 + .13 * (i % 3) - after * .093);
            if (height <= 0) continue;
            Vec3 chip = ground.add(out.scale(.28 + drift)).add(0, height, 0);
            double roll = angle + after * .45;
            double size = .15 + .05 * (i % 3);
            Vec3 ridge = chip.add(across.scale(size * Math.cos(roll))).add(0, size * Math.sin(roll), 0);
            Vec3 tip = chip.add(out.scale(size * 1.9)).add(0, size * .43, 0);
            Vec3 heel = chip.subtract(out.scale(size * .85));
            Vec3 edge = chip.subtract(across.scale(size * .91));
            // Two planes leave a chipped red edge and a dark underside as each flake tumbles.
            mesh.tubePoint(heel, ScarletOctopus.UP, 0x4D2434, light);
            mesh.tubePoint(ridge, ScarletOctopus.UP, 0xF0A08B, light);
            mesh.tubePoint(tip, ScarletOctopus.UP, 0xBC665F, light);
            mesh.tubePoint(edge, ScarletOctopus.UP, 0x563143, light);
            mesh.beam(heel, ridge, .027F, 0xF39785, light * .72F);
        }
    }

    private record RoseBed(long castStart, Vec3[] roots) { }

    private static void roses(Mesh m,LivingEntity actor,float age,float presence) {
        if(age<70){ROSE_BEDS.remove(actor);return;}
        var cast = DollCombatAccess.state(actor);
        Vec3 origin = cast.sceneOrigin(actor);
        RoseBed bed=ROSE_BEDS.get(actor);
        int count=quality()==1?20:quality()==2?30:40;
        if(bed==null||bed.castStart!=cast.start()||bed.roots.length!=count){
            Vec3[] roots=new Vec3[count];
            var level=actor.level();
            boolean outdoors=TwoIBookSlamLayout.openSky(level,origin);
            for(int i=0;i<count;i++){
                double a=i*2.39996323, radius=2.0+Math.sqrt((i+.5)/count)*19;
                double x=origin.x+Math.cos(a)*radius,z=origin.z+Math.sin(a)*radius;
                // A small, once-per-cast scan anchors flowers to real local floor
                // surfaces without spawning blocks, entities, particles or jobs.
                double y=TwoIBookSlamLayout.surfaceHeight(level,x,origin.y,z,5,outdoors);
                if(Double.isFinite(y)) roots[i]=new Vec3(x,y+.018,z);
            }
            bed=new RoseBed(cast.start(),roots);ROSE_BEDS.put(actor,bed);
        }
        Vec3 camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for(int i=0;i<bed.roots.length;i++){
            Vec3 root=bed.roots[i];if(root==null)continue;
            float growth=TwoIArcanaTimeline.smooth(74+(i%9)*4,112+(i%9)*4,age);
            if(growth<.001)continue;
            for(int j=0;j<3;j++){
                double a=i*1.7+j*Math.PI*2/3;
                Vec3 end=root.add(Math.cos(a)*(.28+growth*.34),.004,Math.sin(a)*(.28+growth*.34));
                m.beam(root,end,.009F,SCARLET,presence*growth*.65F);
            }
            float size=(.91F+(i*7%9)*.095F+(i<5?.42F:0))*growth;
            m.pose.pushPose();m.at(root);
            m.pose.mulPose(Axis.YP.rotation((float)Math.atan2(camera.x-root.x,camera.z-root.z)));
            // The transparent image includes its stem, whose base is at y=451/512.
            int petals=switch(i%4){case 0->0xFFF4EE;case 1->0xE7ADA5;default->0xFFD6CB;};
            m.sprite(-size*.5F,-size*(61F/512),0,size,size*(1024-ROSE_TOP)/512F,ROSE,petals,presence,0);
            m.pose.popPose();
        }
    }

    private static void garden(Mesh m, float time, Vec3 camera) {
        double x = Math.rint((camera.x - 8.5) / 16_384) * 16_384 + 8.5;
        double z = Math.rint((camera.z - 8.5) / 16_384) * 16_384 + 8.5;
        Vec3 center = new Vec3(x, 64, z);
        float distanceFade = 1 - TwoIArcanaTimeline.smooth(48, 100, (float)camera.distanceTo(center));
        if (distanceFade <= 0) return;
        float show = showAge(0);
        float celebration = show < 0 ? 0 : TwoIArcanaTimeline.smooth(0, 90, show) * (1 - TwoIArcanaTimeline.smooth(530, 600, show));
        m.pose.pushPose(); m.at(center.add(0, .035, 0));
        m.horizontalSeal(8.6F, time * .055F, CYAN, .46F * distanceFade);
        m.horizontalSeal(6.9F, -time * .075F, LILAC, .38F * distanceFade);
        m.pose.popPose();
        // Tilted armillary rings: physical world-space geometry, seen correctly from every direction.
        for (int i = 0; i < 3; i++) {
            m.pose.pushPose(); m.at(center.add(0, 14 + Math.sin(time * .013) * .5, 0));
            m.pose.mulPose(Axis.YP.rotation(time * .0015F + i * 1.1F));
            m.pose.mulPose(Axis.XP.rotationDegrees(32 + i * 43));
            float radius = 9 + i * 2 + celebration;
            m.sprite(-radius, -radius, 0, radius * 2, radius * 2, SEAL, i == 1 ? LILAC : CYAN,
                    (.38F + celebration * .25F) * distanceFade, time * (i % 2 == 0 ? .04F : -.06F));
            m.pose.popPose();
        }
        // Broad, translucent aurora curtains; bounded segment count, no particle/entity allocation.
        for (int band = 0; band < (quality() == 1 ? 2 : 4); band++) {
            for (int i = 0; i < 24 + quality() * 8; i++) {
                double a = (i / (24.0 + quality() * 8) * Math.PI * 2) + band * .38;
                double b = ((i + 1) / (24.0 + quality() * 8) * Math.PI * 2) + band * .38;
                float h = (float)Math.sin(a * 3 + time * .012 + band) * 2;
                float h2 = (float)Math.sin(b * 3 + time * .012 + band) * 2;
                double radius = 27 + band * 7;
                Vec3 p = center.add(Math.cos(a) * radius, 19 + h + band, Math.sin(a) * radius);
                Vec3 q = center.add(Math.cos(b) * radius, 19 + h2 + band, Math.sin(b) * radius);
                m.curtain(p, q, 5 + celebration * 3, band % 2 == 0 ? CYAN : LILAC, .13F * distanceFade);
            }
        }
        int stars = 24 + quality() * 24;
        for (int i = 0; i < stars; i++) {
            double a = i * 2.39996 + time * .0004;
            float r = 12 + (i % 11) * 2.7F;
            Vec3 pos = center.add(Math.cos(a) * r, 15 + (i * 7 % 25), Math.sin(a) * r);
            m.star(pos, .08F + (i % 4) * .018F, i % 3 == 0 ? LILAC : WHITE,
                    (.48F + .25F * Mth.sin(time * .025F + i)) * distanceFade);
            if (i % 6 == 0) {
                double b = (i + 1) * 2.39996 + time * .0004;
                m.beam(pos, center.add(Math.cos(b) * r, 15 + ((i + 1) * 7 % 25), Math.sin(b) * r),
                        .012F, CYAN, .18F * distanceFade);
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + time * .004;
            m.star(center.add(Math.cos(a) * 10, 5 + Math.sin(a * 2 + time * .02) * .6, Math.sin(a) * 10),
                    .24F, i % 2 == 0 ? CYAN : LILAC, distanceFade * .8F);
        }
        // A recognisable three-act finale shares the existing server's 30-second clock and reward ledger.
        if (show >= 440 && show < 600) {
            for (int i = 0; i < 5 + quality() * 3; i++) {
                float fall = ((show - 440 + i * 13) % 85) / 85;
                double a = i * 2.39996;
                Vec3 pos = center.add(Math.cos(a) * (20 - fall * 12), 31 - fall * 25, Math.sin(a) * (20 - fall * 12));
                m.star(pos, .16F, WHITE, distanceFade);
                m.beam(pos, pos.add(Math.cos(a) * 2, 3, Math.sin(a) * 2), .06F, CYAN, distanceFade * .7F);
            }
        }
    }

    /** Public for the opt-in renderer fixture; coordinates are local to the supplied pose. */
    public static final class Mesh {
        public final PoseStack pose;
        private final VertexConsumer out;
        private final boolean scarlet;
        private final Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        private int vertices;
        public Mesh(PoseStack pose, VertexConsumer out) { this(pose,out,false); }
        public Mesh(PoseStack pose, VertexConsumer out,boolean scarlet) { this.pose = pose; this.out = out; this.scarlet=scarlet; }
        void at(Vec3 p) { pose.translate(p.x - camera.x, p.y - camera.y, p.z - camera.z); }
        private void vertex(float x, float y, float z, float u, float v, int color, float alpha) {
            out.addVertex(pose.last(), x, y, z).setColor((color >> 16) & 255, (color >> 8) & 255, color & 255,
                    (int)(Math.clamp(alpha, 0, 1) * 255)).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(0xF000F0).setNormal(pose.last(), 0, 0, 1);
            vertices++;
        }
        public void sprite(float x, float y, float z, float w, float h, float[] uv, int color, float alpha, float rotation) {
            pose.pushPose(); pose.translate(x + w / 2, y + h / 2, z); pose.mulPose(Axis.ZP.rotationDegrees(rotation));
            vertex(-w/2, -h/2, 0, uv[0], uv[3], color, alpha);
            vertex(w/2, -h/2, 0, uv[2], uv[3], color, alpha);
            vertex(w/2, h/2, 0, uv[2], uv[1], color, alpha);
            vertex(-w/2, h/2, 0, uv[0], uv[1], color, alpha);
            pose.popPose();
        }
        void horizontalSeal(float r, float rotation, int color, float alpha) {
            pose.pushPose(); pose.mulPose(Axis.XP.rotationDegrees(-90));
            sprite(-r, -r, 0, r*2, r*2, SEAL, color, alpha, rotation); pose.popPose();
        }
        void horizontalSolid(float r, int color, float alpha, float rotation) {
            pose.pushPose(); pose.mulPose(Axis.XP.rotationDegrees(-90));
            sprite(-r, -r, 0, r*2, r*2, PAGE, color, alpha, rotation); pose.popPose();
        }
        void star(Vec3 p, float size, int color, float alpha) {
            pose.pushPose(); at(p); pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
            sprite(-size, -size, 0, size*2, size*2, scarlet?RED_SOLID:SPARK, color, alpha, scarlet?45:0); pose.popPose();
        }
        void beam(Vec3 a, Vec3 b, float width, int color, float alpha) {
            Vec3 toward = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(a).normalize();
            Vec3 side = b.subtract(a).cross(toward).normalize().scale(width);
            Vec3 p=a.add(side), q=b.add(side), r=b.subtract(side), s=a.subtract(side);
            float u=scarlet?RED_SOLID[0]:.55F, top=scarlet?RED_SOLID[1]:.501F, bottom=scarlet?RED_SOLID[1]:.624F;
            point(p, u, top, color, alpha); point(q, u, top, color, alpha);
            point(r, u, bottom, color, alpha); point(s, u, bottom, color, alpha);
        }
        void tubePoint(Vec3 p, Vec3 normal, int color, float alpha) {
            tubePoint(p.x, p.y, p.z, normal.x, normal.y, normal.z, color, alpha);
        }
        void tubePoint(double x, double y, double z, double nx, double ny, double nz, int color, float alpha) {
            tubePoint(x, y, z, nx, ny, nz, RED_SOLID[0], RED_SOLID[1], color, alpha);
        }
        void tubePoint(double x, double y, double z, double nx, double ny, double nz, float u, float v, int color, float alpha) {
            double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < 16) alpha *= TwoIArcanaTimeline.smooth(1.5F, 4F, (float)Math.sqrt(distance));
            out.addVertex(pose.last(), (float)dx, (float)dy, (float)dz)
                    .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, (int)(Math.clamp(alpha, 0, 1) * 255))
                    .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
                    .setNormal(pose.last(), (float)nx, (float)ny, (float)nz);
            vertices++;
        }
        void waterDisc(Vec3 center, float radius, int segments, int color, float alpha) {
            for (int i = 0; i < segments; i++) {
                double a = i * Math.PI * 2 / segments;
                double b = (i + 1) * Math.PI * 2 / segments;
                // The emissive entity buffer is quad based. Close each fan triangle
                // with a fourth center vertex so the translucent surface is actually
                // rasterized on the block floor.
                point(center, PAGE[0], PAGE[1], color, alpha);
                point(center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), PAGE[0], PAGE[1], color, alpha);
                point(center.add(Math.cos(b) * radius, 0, Math.sin(b) * radius), PAGE[0], PAGE[1], color, alpha);
                point(center, PAGE[0], PAGE[1], color, alpha);
            }
        }
        void curtain(Vec3 p, Vec3 q, float height, int color, float alpha) {
            point(p, .55F, .501F, color, 0); point(q, .55F, .501F, color, 0);
            point(q.add(0, -height, 0), .55F, .57F, color, alpha); point(p.add(0, -height, 0), .55F, .57F, color, alpha);
        }
        private void point(Vec3 p, float u, float v, int color, float alpha) {
            vertex((float)(p.x-camera.x), (float)(p.y-camera.y), (float)(p.z-camera.z), u, v, color, alpha);
        }
        private void fallbackEye(float age,float time,float presence){
            final float radius=21.2F;
            for(int triangle=0;triangle<2;triangle++){
                float draw=TwoIArcanaTimeline.smooth(12+triangle*14,54+triangle*16,age);
                for(int edge=0;edge<3;edge++){
                    float visible=Mth.clamp(draw*3-edge,0,1);
                    if(visible<.001F)continue;
                    float a=triangle*Mth.PI+edge*Mth.TWO_PI/3,b=a+Mth.TWO_PI/3;
                    float x=Mth.sin(a)*radius,y=Mth.cos(a)*radius;
                    float dx=Mth.sin(b)*radius-x,dy=Mth.cos(b)*radius-y;
                    float length=(float)Math.sqrt(dx*dx+dy*dy)*visible;
                    pose.pushPose();pose.translate(x,y,triangle*.014F);
                    pose.mulPose(Axis.ZP.rotation((float)Math.atan2(dy,dx)));
                    sprite(0,-.64F,0,length,1.28F,RED_SOLID,0x451820,presence,0);
                    sprite(0,-.37F,.005F,length,.74F,RED_SOLID,0xAE5B45,presence,0);
                    sprite(0,.20F,.010F,length,.16F,RED_SOLID,0xF67461,presence*.86F,0);
                    pose.popPose();
                    sprite(x-.53F,y-.53F,.034F,1.06F,1.06F,RED_SOLID,0xE39465,presence,45);
                }
            }
            float reveal=TwoIArcanaTimeline.smooth(54,68,age)*presence;
            if(reveal<.001F)return;
            float blink=0;
            for(int middle=104;middle<=148;middle+=44)
                blink=Math.max(blink,TwoIArcanaTimeline.smooth(middle-3,middle,age)
                        *(1-TwoIArcanaTimeline.smooth(middle,middle+5,age)));
            float wrath=TwoIArcanaTimeline.smooth(153,192,age);
            float open=TwoIArcanaTimeline.smooth(54,96,age)*(1-.995F*blink);
            float height=(10.6F-wrath*1.6F)*open;
            float aperture=Math.max(.15F,height);
            float width=23.7F;
            sprite(-width*.5F,-aperture*.5F,.05F,width,aperture,FALLBACK_LIDS,0xFFFFFF,reveal,0);
            if(wrath>.001F)
                sprite(-width*.5F,-aperture*.5F,.055F,width,aperture,FALLBACK_VEINS,0xFFB4AE,reveal*wrath,0);
            float pupilAlpha=reveal*TwoIArcanaTimeline.smooth(.07F,.42F,open);
            if(pupilAlpha>.001F){
                float irisWidth=7.8F,irisHeight=irisWidth*open;
                float gaze=.55F*Mth.sin(time*.12F)*(1-wrath);
                sprite(gaze-irisWidth*.5F,-irisHeight*.5F,.06F,irisWidth,irisHeight,IRIS,0xFFFFFF,pupilAlpha,0);
            }
        }
        public void book(float time,float alpha,float size){book(time,alpha,size,1);}
        public void book(float time, float alpha, float size,float open) {
            book(time,alpha,size,open,155);
        }
        /** Riding may unfold to a flat180°; ordinary held/casting books retain155°. */
        public void book(float time,float alpha,float size,float open,float openingDegrees) {
            pose.pushPose(); pose.scale(size, size, size);
            open=Mth.clamp(open,0,1);
            // Closed leather binding, ivory page block and a real hinged cover.
            box(-.205F,-.30F,-.068F,.41F,.60F,.025F,RED_COVER,0xFFFFFF,alpha);
            box(-.188F,-.279F,-.041F,.375F,.558F,.095F,PAGE_EDGE,0xFFFFFF,alpha);
            sprite(-.181F,-.272F,.056F,.36F,.544F,PARCHMENT,0xFFFFFF,alpha,0);
            box(-.218F,-.307F,-.067F,.035F,.614F,.145F,RED_SOLID,0x641728,alpha);
            for(int i=0;i<4;i++){
                float y=-.235F+i*.156F;
                box(-.226F,y,-.073F,.046F,.027F,.154F,RED_SOLID,0x8F4F42,alpha);
                box(-.228F,y+.018F,-.074F,.048F,.005F,.156F,RED_SOLID,0xCF9863,alpha);
            }
            pose.pushPose();pose.translate(-.205F,0,.072F);
            pose.mulPose(Axis.YP.rotationDegrees(-open*openingDegrees));
            box(0,-.30F,0,.41F,.60F,.025F,RED_COVER,0xFFFFFF,alpha);
            // Inner cover remains readable when the physical front swings open.
            pose.pushPose();pose.translate(.398F,0,-.002F);pose.mulPose(Axis.YP.rotationDegrees(180));
            sprite(.004F,-.278F,0,.386F,.556F,PARCHMENT,0xE3BAA0,alpha,0);
            sprite(.086F,-.13F,.001F,.22F,.26F,HEX_EYE,0xCA7D84,alpha*.75F,0);pose.popPose();
            // The engraved bezel sits behind a faceted enamel cabochon.
            sprite(.03F,-.17F,.029F,.35F,.35F,HEX_EYE,0xFFFFFF,alpha,0);
            org.joml.Vector3f view=new org.joml.Matrix4f(pose.last().pose()).invert()
                    .transformDirection(new org.joml.Vector3f(0,0,1)).normalize();
            float dx=Mth.clamp(view.x/Math.max(.25F,Math.abs(view.z)),-1,1)*.005F;
            float dy=Mth.clamp(view.y/Math.max(.25F,Math.abs(view.z)),-1,1)*.004F;
            bookJewel(.205F+dx,.005F+dy,alpha);
            for(int x=0;x<2;x++)for(int y=0;y<2;y++){
                float px=.012F+x*.362F,py=-.29F+y*.544F;
                box(px,py,.025F,.023F,.032F,.008F,RED_SOLID,0x9B5D49,alpha);
                box(px+.006F,py+.009F,.033F,.011F,.014F,.004F,RED_SOLID,0xDAA577,alpha);
            }
            pose.popPose();
            pose.pushPose();pose.translate(.121F,-.267F,-.013F);
            pose.mulPose(Axis.ZP.rotationDegrees(7+Mth.sin(time*.18F)*4));
            box(0,-.097F,0,.03F,.101F,.008F,RED_SOLID,0x9E1538,alpha);
            box(.002F,-.097F,.008F,.003F,.098F,.002F,RED_SOLID,0xD38163,alpha);
            pose.popPose();
            pose.popPose();
        }
        private void bookJewel(float x,float y,float alpha) {
            final int facets=18;
            for(int i=0;i<facets;i++){
                float a=i*Mth.TWO_PI/facets,b=(i+1)*Mth.TWO_PI/facets;
                int enamel=i>2&&i<10?0xFFF3EC:0xE0BBB4;
                jewelVertex(x,y,.61F,a,.049F,enamel,alpha);
                jewelVertex(x,y,1F,a,.034F,enamel,alpha);
                jewelVertex(x,y,1F,b,.034F,enamel,alpha);
                jewelVertex(x,y,.61F,b,.049F,enamel,alpha);
                jewelVertex(x,y,0,a,.054F,0xFFFFFF,alpha);
                jewelVertex(x,y,.61F,a,.049F,0xFFFFFF,alpha);
                jewelVertex(x,y,.61F,b,.049F,0xFFFFFF,alpha);
                jewelVertex(x,y,0,b,.054F,0xFFFFFF,alpha);
            }
        }
        private void jewelVertex(float x,float y,float r,float angle,float z,int tint,float alpha){
            float cx=r*Mth.cos(angle),cy=r*Mth.sin(angle);
            vertex(x+cx*.057F,y+cy*.057F,z,
                    Mth.lerp(.5F+cx*.473F,IRIS[0],IRIS[2]),Mth.lerp(.5F-cy*.473F,IRIS[1],IRIS[3]),tint,alpha);
        }
        private void box(float x,float y,float z,float w,float h,float d,float[] uv,int color,float alpha) {
            sprite(x,y,z+d,w,h,uv,color,alpha,0);
            pose.pushPose(); pose.translate(x+w,y,z); pose.mulPose(Axis.YP.rotationDegrees(180));
            sprite(0,0,0,w,h,uv,color,alpha,0); pose.popPose();
            for (int i=0;i<2;i++) {
                pose.pushPose(); pose.translate(x+i*w,y,z); pose.mulPose(Axis.YP.rotationDegrees(90));
                if(uv==PAGE_EDGE) {
                    // The fore-edge paper grain follows page depth down the tall side.
                    sprite(-(d+h)*.5F,(h-d)*.5F,0,h,d,uv,color,alpha,90);
                } else sprite(-d,0,0,d,h,uv,color,alpha,0);
                pose.popPose();
                pose.pushPose(); pose.translate(x,y+i*h,z); pose.mulPose(Axis.XP.rotationDegrees(90));
                sprite(0,0,0,w,d,uv,color,alpha,0); pose.popPose();
            }
        }
    }
}
