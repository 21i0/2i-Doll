package com.twoi.combatdoll.compat;

import com.twoi.combatdoll.TwoICombatDollMod;
import com.twoi.combatdoll.combat.AxolotlLeaseData;
import com.twoi.combatdoll.combat.WeaponData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.UUID;

/**
 * Non-playable old-save storage. No retired character is registered or recreated.
 * Aliases only let existing saves decode into generic inert records. All payloads
 * remain in their item/chunk/entity save while present. Replaced legacy displays
 * transfer into an overworld SavedData archive only when actually removed.
 */
@EventBusSubscriber(modid = TwoICombatDollMod.MODID)
public final class RetiredCompanionData {
    public static final String PAYLOAD_KEY = "two_i_combat_doll_retired_payload";
    private static final String MODID = TwoICombatDollMod.MODID;
    private static final ResourceLocation RECORD_ID = id("retired_companion_record");
    private static final ResourceLocation ENTITY_ID = id("retired_companion_record");
    private static final ResourceLocation DISPLAY_ID = id("retired_companion_display");
    private static final ResourceLocation XIAOXIAO_DOLL = ResourceLocation.parse("xiaoxiao:xiaoxiao_doll");
    private static final ResourceLocation XIAOXIAO_DISPLAY = ResourceLocation.parse("xiaoxiao:xiaoxiao_display");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** Hidden from creative tabs/recipes; the caller also hides it from JEI. */
    public static final DeferredHolder<Item, ArchivedItem> RECORD = ITEMS.register(
            RECORD_ID.getPath(), () -> new ArchivedItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Block, ArchivedBlock> DISPLAY = BLOCKS.register(
            DISPLAY_ID.getPath(), () -> new ArchivedBlock(BlockBehaviour.Properties.of()
                    .noCollission().noOcclusion().noLootTable().replaceable().strength(-1.0F, 3600000.0F)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArchivedBlockEntity>> DISPLAY_ENTITY =
            BLOCK_ENTITIES.register(DISPLAY_ID.getPath(), () -> BlockEntityType.Builder
                    .of(ArchivedBlockEntity::new, DISPLAY.get()).build(null));
    /** Range zero is intentional: ChunkMap never creates a tracker for these markers. */
    public static final DeferredHolder<EntityType<?>, EntityType<ArchivedEntity>> ENTITY = ENTITIES.register(
            ENTITY_ID.getPath(), () -> EntityType.Builder.<ArchivedEntity>of(ArchivedEntity::new, MobCategory.MISC)
                    .sized(0.0F, 0.0F).clientTrackingRange(0).updateInterval(Integer.MAX_VALUE)
                    .fireImmune().noSummon().build(ENTITY_ID.toString()));

    private RetiredCompanionData() { }

    /** Call in mod construction, before RegisterEvent. No retired Mod ID is declared. */
    public static void register(IEventBus bus) {
        if (!ModList.get().isLoaded("baimo")) {
            ITEMS.addAlias(ResourceLocation.parse("baimo:baimo_doll"), RECORD_ID);
            ENTITIES.addAlias(ResourceLocation.parse("baimo:baimo_doll"), ENTITY_ID);
            BLOCKS.addAlias(ResourceLocation.parse("baimo:baimo_display"), DISPLAY_ID);
            BLOCK_ENTITIES.addAlias(ResourceLocation.parse("baimo:baimo_display"), DISPLAY_ID);
            TwoICombatDollMod.SOUNDS.addAlias(ResourceLocation.parse("baimo:baimo_pat"),
                    ResourceLocation.parse("minecraft:intentionally_empty"));
        }
        if (!ModList.get().isLoaded("xiaoxiao")) {
            ITEMS.addAlias(XIAOXIAO_DOLL, RECORD_ID);
            ENTITIES.addAlias(XIAOXIAO_DOLL, ENTITY_ID);
            BLOCKS.addAlias(XIAOXIAO_DISPLAY, DISPLAY_ID);
            BLOCK_ENTITIES.addAlias(XIAOXIAO_DISPLAY, DISPLAY_ID);
            TwoICombatDollMod.SOUNDS.addAlias(ResourceLocation.parse("xiaoxiao:xiaoxiao_pat"),
                    ResourceLocation.parse("minecraft:intentionally_empty"));
        }
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static CompoundTag originalPayload(CompoundTag tag, ResourceLocation currentId) {
        // saveWithoutId/saveWithoutMetadata deliberately omit the native ID.
        // Their payload is already an archive and must not acquire another wrapper
        // on each load/save. An explicit foreign ID still denotes original data.
        String savedId = tag.getString("id");
        return (savedId.isEmpty() || savedId.equals(currentId.toString()))
                && tag.contains(PAYLOAD_KEY, Tag.TAG_COMPOUND)
                ? tag.getCompound(PAYLOAD_KEY).copy() : tag.copy();
    }

    @SubscribeEvent
    public static void recoverEntityCarrier(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ArchivedEntity archived) || !archived.wasXiaoxiao()
                || !(event.getLevel() instanceof ServerLevel level)) return;
        CompoundTag original = archived.original;
        recoverWeapon(level, original);
        recoverDollStack(level, original.getCompound("Doll"));
    }

    private static void recoverDollStack(ServerLevel level, CompoundTag encoded) {
        if (!encoded.getString("id").equals(XIAOXIAO_DOLL.toString())) return;
        ItemStack stack = ItemStack.parseOptional(level.registryAccess(), encoded);
        recoverWeapon(level, stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag());
    }

    private static void recoverWeapon(ServerLevel level, CompoundTag carrier) {
        CompoundTag encoded = carrier.getCompound("two_i_combat_doll").getCompound("weapon");
        if (encoded.isEmpty()) return;
        ItemStack weapon = ItemStack.parseOptional(level.registryAccess(), encoded);
        CompoundTag binding = WeaponData.tag(weapon);
        if (binding.hasUUID("owner")) {
            AxolotlLeaseData.get(level.getServer()).recoverRetiredCarrier(weapon, binding.getUUID("owner"));
        }
    }

    /** Keeps the original ItemStack component patch through vanilla alias decoding. */
    public static final class ArchivedItem extends Item {
        private ArchivedItem(Properties properties) { super(properties); }
        @Override public InteractionResult useOn(UseOnContext context) { return InteractionResult.FAIL; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player,
                                                               LivingEntity target, InteractionHand hand) {
            return InteractionResult.FAIL;
        }
        @Override public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity entity) { return false; }
        @Override public boolean onDroppedByPlayer(ItemStack stack, Player player) { return false; }
        @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) { return false; }
    }

    /** No model, ticker, loot, use, pick-block, collision or companion interaction. */
    public static final class ArchivedBlock extends Block implements EntityBlock {
        private ArchivedBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.ROTATION_16, 0));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.ROTATION_16);
        }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                                CollisionContext context) { return Shapes.empty(); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ArchivedBlockEntity(pos, state);
        }
        @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
            return ItemStack.EMPTY;
        }
        @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) { return List.of(); }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                              Player player, BlockHitResult hit) {
            return InteractionResult.PASS;
        }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                                             BlockPos pos, Player player, InteractionHand hand,
                                                             BlockHitResult hit) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
                                           BlockState nextState, boolean isMoving) {
            if (!state.is(nextState.getBlock()) && level instanceof ServerLevel serverLevel) {
                if (level.getBlockEntity(pos) instanceof ArchivedBlockEntity archived) {
                    RetiredCompanionArchive.recordRemoval(serverLevel, pos, archived.removalEvent,
                            archived.originalPayloadCopy());
                } else {
                    // A pre-existing broken display may have no BE to recover. Retain
                    // that fact and its position rather than crash when it is replaced.
                    CompoundTag missing = new CompoundTag();
                    missing.putBoolean("MissingBlockEntity", true);
                    missing.put("PreviousState", net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    RetiredCompanionArchive.recordRemoval(serverLevel, pos, UUID.randomUUID(), missing);
                }
                // Normal world-save durability; this is not a per-operation disk flush.
            }
            super.onRemove(state, level, pos, nextState, isMoving);
        }
    }

    public static final class ArchivedBlockEntity extends BlockEntity {
        private CompoundTag original = new CompoundTag();
        private final UUID removalEvent = UUID.randomUUID();
        private ArchivedBlockEntity(BlockPos pos, BlockState state) { super(DISPLAY_ENTITY.get(), pos, state); }
        @Override public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel server) recoverDollStack(server, original.getCompound("Doll"));
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            // Keep attachments and nested unknown items as raw NBT, without activating them.
            original = originalPayload(tag, DISPLAY_ID);
        }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put(PAYLOAD_KEY, original.copy());
        }
        public CompoundTag originalPayloadCopy() { return original.copy(); }
    }

    /** Vanilla Marker behaviour gives no AI, tick work, passengers or block triggers. */
    public static final class ArchivedEntity extends Marker {
        private CompoundTag original = new CompoundTag();
        private ArchivedEntity(EntityType<?> type, Level level) {
            super(type, level);
            setInvisible(true);
            setInvulnerable(true);
            setSilent(true);
            setNoGravity(true);
        }
        @Override public void load(CompoundTag tag) {
            CompoundTag payload = originalPayload(tag, ENTITY_ID);
            CompoundTag envelope = new CompoundTag();
            // Only vanilla placement/identity enters the live marker. The full original
            // data (including unknown attachments and nested items) stays opaque.
            for (String key : List.of("Pos", "Rotation", "UUID")) {
                Tag value = tag.get(key);
                if (value != null) envelope.put(key, value.copy());
            }
            envelope.putString("id", ENTITY_ID.toString());
            envelope.put(PAYLOAD_KEY, payload);
            super.load(envelope);
            // EntityType.loadEntityRecursive reads this after load(). Keep retired
            // passengers in the opaque payload rather than spawning them separately.
            tag.remove("Passengers");
            setInvisible(true);
            setInvulnerable(true);
            setSilent(true);
            setNoGravity(true);
        }
        @Override protected void readAdditionalSaveData(CompoundTag tag) {
            original = originalPayload(tag, ENTITY_ID);
        }
        @Override protected void addAdditionalSaveData(CompoundTag tag) { tag.put(PAYLOAD_KEY, original.copy()); }
        @Override public boolean hurt(DamageSource source, float amount) { return false; }
        @Override public boolean isPickable() { return false; }
        @Override public boolean isPushable() { return false; }
        @Override public boolean canBeCollidedWith() { return false; }
        @Override public boolean shouldRender(double x, double y, double z) { return false; }
        @Override public boolean shouldRenderAtSqrDistance(double distance) { return false; }
        @Override public ItemStack getPickResult() { return ItemStack.EMPTY; }
        public CompoundTag originalPayloadCopy() { return original.copy(); }
        public boolean wasXiaoxiao() {
            return original.getString("id").equals(XIAOXIAO_DOLL.toString())
                    || original.getCompound("Doll").getString("id").equals(XIAOXIAO_DOLL.toString());
        }
        public boolean wasXiaoxiaoOwnedBy(UUID owner) {
            return owner != null && wasXiaoxiao() && original.hasUUID("Owner")
                    && owner.equals(original.getUUID("Owner"));
        }
    }
}
