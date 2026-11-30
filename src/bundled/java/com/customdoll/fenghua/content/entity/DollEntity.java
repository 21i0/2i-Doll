package com.customdoll.fenghua.content.entity;
import com.customdoll.fenghua.init.*;
import com.customdoll.fenghua.content.DollUmbrellaProtocol;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.network.chat.Component;
import com.customdoll.fenghua.compat.DollHandCrank;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.component.CustomData;

/** One authoritative server entity stores the complete deployed stack. No client inventory mutation. */
public final class DollEntity extends PathfinderMob {
 public static final int ACTION_GREETING=1, ACTION_CURIOUS=2, ACTION_PATTED=3, ACTION_SWING_FEET=6;
 private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(DollEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> ACTION_TICKS=SynchedEntityData.defineId(DollEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Optional<BlockPos>> WORKING_CRANK=SynchedEntityData.defineId(DollEntity.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
 private static final String CRANK_RPM = "FenghuaCrankRpm";
 private static final int DEFAULT_CRANK_RPM = 32;
 private static final int MAX_CRANK_RPM = 256;
 private UUID owner;
 private ItemStack stored=ItemStack.EMPTY;
 private boolean reclaimed;
 private boolean sharedUmbrella;
 private int crankRpm = DEFAULT_CRANK_RPM;
 public DollEntity(EntityType<? extends DollEntity> type,Level level) { super(type,level); setPersistenceRequired(); }
 public static AttributeSupplier.Builder createAttributes() { return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.30).add(Attributes.FOLLOW_RANGE,32); }
 @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b);b.define(ACTION,0);b.define(ACTION_TICKS,0);b.define(WORKING_CRANK,Optional.empty()); }
 @Override protected void registerGoals() {
  goalSelector.addGoal(0,new FloatGoal(this));
  goalSelector.addGoal(1,new DollCrankGoal(this));
  goalSelector.addGoal(2,new Goal() {
   { setFlags(java.util.EnumSet.of(Goal.Flag.MOVE,Goal.Flag.LOOK)); }
   private Player target() { return owner==null?null:level().getPlayerByUUID(owner); }
   @Override public boolean canUse() { var p=target();return p!=null&&p.isAlive()&&!p.isSpectator()&&getPoseAction()!=ACTION_PATTED&&distanceToSqr(p)>100; }
   @Override public boolean canContinueToUse() { var p=target();return p!=null&&p.isAlive()&&!p.isSpectator()&&getPoseAction()!=ACTION_PATTED&&distanceToSqr(p)>16; }
   @Override public boolean requiresUpdateEveryTick() { return true; }
   @Override public void tick() { var p=target();if(p!=null) { getLookControl().setLookAt(p,30,30);if(tickCount%10==0)getNavigation().moveTo(p,1.2); } }
   @Override public void stop() { getNavigation().stop(); }
  });
  goalSelector.addGoal(3,new RandomLookAroundGoal(this));
 }
 public void initialize(UUID id,ItemStack stack) { owner=id;stored=stack.copyWithCount(1); crankRpm=readCrankRpm(stored); addTag(DollUmbrellaProtocol.ENTITY_TAG); }
 public UUID ownerId() { return owner; }
 public ItemStack storedCopy() { return stored.copy(); }
 public int crankRpm() { return crankRpm; }
 private static int readCrankRpm(ItemStack stored) {
  var data = stored.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
  if (!data.contains(CRANK_RPM, Tag.TAG_INT)) return DEFAULT_CRANK_RPM;
  int rpm = data.getInt(CRANK_RPM);
  return rpm != 0 && rpm >= -MAX_CRANK_RPM && rpm <= MAX_CRANK_RPM ? rpm : DEFAULT_CRANK_RPM;
 }
 public void adjustCrank(Player player) {
  if (level().isClientSide || !DollCrankGoal.hasCreateCrank() || !isAlive() || reclaimed
    || stored.isEmpty() || player.level() != level() || distanceToSqr(player) > 36
    || !player.isAlive() || player.isSpectator()) return;
  if (!player.getUUID().equals(owner)) {
   player.displayClientMessage(Component.translatable("message.fenghua.owner"), true);
   return;
  }
  int rpm = crankRpm();
  int next = Math.abs(rpm) >= MAX_CRANK_RPM ? (rpm > 0 ? -16 : 16)
    : Integer.signum(rpm) * Math.min(MAX_CRANK_RPM, Math.max(16, Math.abs(rpm) * 2));
  CustomData.update(DataComponents.CUSTOM_DATA, stored, data -> data.putInt(CRANK_RPM, next));
  crankRpm = next;
  player.displayClientMessage(Component.translatable("message.fenghua.crank_speed", next), true);
 }
 public Optional<BlockPos> workingCrank() { return entityData.get(WORKING_CRANK); }
 void setWorkingCrank(Optional<BlockPos> pos) { entityData.set(WORKING_CRANK, pos); }
 public float crankAngle(float partialTick) {
  var pos = workingCrank();
  DollHandCrank crank = pos.isPresent() ? DollCrankGoal.crankAt(level(), pos.get()) : null;
  return crank == null ? 0 : crank.fenghua$angle(partialTick);
 }
 public boolean isSharedUmbrella() { return sharedUmbrella; }
 public void setSharedUmbrella(boolean value) { sharedUmbrella = value; }
 public int getPoseAction() { return entityData.get(ACTION); }
 public float getPoseActionProgress(float partial) { return net.minecraft.util.Mth.clamp((30-entityData.get(ACTION_TICKS)+partial)/30F,0,1); }
 public boolean pat(Player player) {
  if(level().isClientSide||!isAlive()||reclaimed||owner==null||player.isSpectator()||!player.isAlive()||player.level()!=level()||distanceToSqr(player)>36||entityData.get(ACTION_TICKS)>0)return false;
  entityData.set(ACTION,ACTION_PATTED);entityData.set(ACTION_TICKS,30);getNavigation().stop();
  playSound(ModEntities.PAT.get(),.65F,.95F+random.nextFloat()*.10F);return true;
 }
 public boolean reclaim(Player player) {
  if(level().isClientSide||!isAlive()||reclaimed||stored.isEmpty()||!player.isAlive()||player.isSpectator()||player.level()!=level()||distanceToSqr(player)>36)return false;
  if(!player.getUUID().equals(owner)) { player.displayClientMessage(Component.translatable("message.fenghua.owner"),true);return false; }
  // The item is unstackable: reserve an empty slot before changing either form.
  int slot=player.getInventory().getFreeSlot();
  if(slot<0) {player.displayClientMessage(Component.translatable("message.fenghua.full"),true);return false;}
  reclaimed=true;
  ItemStack result=stored;stored=ItemStack.EMPTY;
  player.getInventory().setItem(slot,result);player.getInventory().setChanged();
  workingCrank().ifPresent(pos -> {
   DollHandCrank crank = DollCrankGoal.crankAt(level(), pos);
   if (crank != null) crank.fenghua$release(getUUID());
  });
  discard();return true;
 }
 @Override protected InteractionResult mobInteract(Player p,InteractionHand hand) {
  if(!level().isClientSide) { if(p.isShiftKeyDown())reclaim(p);else pat(p); }
  return InteractionResult.sidedSuccess(level().isClientSide);
 }
 @Override public void tick() {
  super.tick();
  if(!level().isClientSide) {
   if (tickCount % 10 == 0) sharedUmbrella = DollUmbrellaProtocol.sample(level(), DollUmbrellaProtocol.entity(this)).shared();
   int left=entityData.get(ACTION_TICKS);
   if(left>0) {entityData.set(ACTION_TICKS,left-1);if(left==1)entityData.set(ACTION,0);}
   else if(tickCount%200==0&&workingCrank().isEmpty()) {entityData.set(ACTION,random.nextBoolean()?ACTION_GREETING:ACTION_CURIOUS);entityData.set(ACTION_TICKS,30);}
  }
 }
 @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount) { return false; }
 @Override public boolean removeWhenFarAway(double distance) { return false; }
 @Override protected void checkFallDamage(double y,boolean onGround,net.minecraft.world.level.block.state.BlockState state,net.minecraft.core.BlockPos pos) { }
 @Override public ItemStack getPickResult() { return storedCopy(); }
 @Override public void addAdditionalSaveData(CompoundTag tag) {
  super.addAdditionalSaveData(tag);if(owner!=null)tag.putUUID("Owner",owner);
  if(!stored.isEmpty())tag.put("Doll",stored.save(registryAccess()));
  tag.putBoolean("SharedUmbrella", sharedUmbrella);
 }
 @Override public void readAdditionalSaveData(CompoundTag tag) {
  super.readAdditionalSaveData(tag);owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;
  ItemStack decoded=ItemStack.parseOptional(registryAccess(),tag.getCompound("Doll"));
  stored=decoded.is(ModItems.TWO_I_DOLL.get())?decoded.copyWithCount(1):ItemStack.EMPTY;
  crankRpm = readCrankRpm(stored);
  addTag(DollUmbrellaProtocol.ENTITY_TAG);
  sharedUmbrella=tag.getBoolean("SharedUmbrella");
 }
}
