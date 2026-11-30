package com.twoi.combatdoll.test;

import com.mojang.logging.LogUtils;
import com.twoi.combatdoll.compat.RetiredCompanionArchive;
import com.twoi.combatdoll.compat.RetiredCompanionData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Private future runtime checks only: not a claim of execution or a disk/restart test. */
public final class RetiredCompanionChecks {
    private static final ResourceLocation OLD_ITEM = ResourceLocation.parse("baimo:baimo_doll");
    private static final ResourceLocation OLD_DISPLAY = ResourceLocation.parse("baimo:baimo_display");
    private static final BlockPos POSITION = new BlockPos(31, 96, 47);
    private static final UUID OWNER = UUID.fromString("9be16c08-8396-4aaf-957c-c7b9ae870025");
    private static final UUID DOLL = UUID.fromString("4bba03d5-3729-4bb8-bdd3-5d6a2283fd02");

    private RetiredCompanionChecks() { }

    public static void run(ServerLevel level) {
        registrations();
        CompoundTag item = itemRoundTrips(level);
        entityRoundTrips(level, item);
        displayRoundTrips(level, item);
        acquisitionAndTags(level);
        archiveOnRealReplacement(level, item);
        LogUtils.getLogger().info("RETIRED COMPANION CHECKS PASSED: no active baimo registrations/catalog/recipe/umbrella/Curios entry; four inert aliases; complete item components and opaque entity/display payload retained across repeated native codec round trips; recursive passengers stay opaque; two real display replacements at one position keep distinct complete SavedData archive entries and restore the vacant fixture block. In-memory/world mutation checks only, not a disk or new-process restart test.");
    }

    private static void registrations() {
        check(!ModList.get().isLoaded("baimo"), "retired Mod ID absent");
        // containsKey deliberately resolves aliases; keySet tests actual registrations.
        check(BuiltInRegistries.ITEM.keySet().stream().noneMatch(RetiredCompanionChecks::oldNamespace),
                "no active retired item key");
        check(BuiltInRegistries.BLOCK.keySet().stream().noneMatch(RetiredCompanionChecks::oldNamespace),
                "no active retired block key");
        check(BuiltInRegistries.ENTITY_TYPE.keySet().stream().noneMatch(RetiredCompanionChecks::oldNamespace),
                "no active retired entity key");
        check(BuiltInRegistries.BLOCK_ENTITY_TYPE.keySet().stream().noneMatch(RetiredCompanionChecks::oldNamespace),
                "no active retired block-entity key");
        check(BuiltInRegistries.SOUND_EVENT.keySet().stream().noneMatch(RetiredCompanionChecks::oldNamespace),
                "no retired sound registration");
        check(BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse("baimo:baimo_pat"))
                        == net.minecraft.sounds.SoundEvents.EMPTY,
                "explicit legacy sound ID resolves to vanilla silence, not retired audio");
        check(BuiltInRegistries.ITEM.get(OLD_ITEM) == RetiredCompanionData.RECORD.get(), "item alias");
        check(BuiltInRegistries.ENTITY_TYPE.get(OLD_ITEM) == RetiredCompanionData.ENTITY.get(), "entity alias");
        check(BuiltInRegistries.BLOCK.get(OLD_DISPLAY) == RetiredCompanionData.DISPLAY.get(), "block alias");
        check(BuiltInRegistries.BLOCK_ENTITY_TYPE.get(OLD_DISPLAY) == RetiredCompanionData.DISPLAY_ENTITY.get(),
                "block-entity alias");
        check(!RetiredCompanionData.ENTITY.get().canSummon(), "inert record absent from summon catalog");
        check(RetiredCompanionData.DISPLAY.get().asItem() == Items.AIR, "archive block has no BlockItem");
    }

    private static CompoundTag itemRoundTrips(ServerLevel level) {
        ItemStack expected = new ItemStack(RetiredCompanionData.RECORD.get());
        CompoundTag memory = extension();
        memory.putUUID("doll_owner", OWNER);
        memory.putUUID("doll_identity", DOLL);
        expected.set(DataComponents.CUSTOM_DATA, CustomData.of(memory));
        expected.set(DataComponents.CUSTOM_NAME, Component.literal("Archived owner memory"));
        expected.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Original valid lore"))));
        expected.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        CompoundTag legacy = (CompoundTag) expected.save(level.registryAccess());
        legacy.putString("id", OLD_ITEM.toString());
        CompoundTag untouched = legacy.copy();
        ItemStack actual = ItemStack.parse(level.registryAccess(), legacy).orElseThrow();
        for (int pass = 0; pass < 4; pass++) {
            check(ItemStack.isSameItemSameComponents(expected, actual) && actual.getCount() == 1,
                    "complete custom data/name/lore/glint survive item round trip " + pass);
            CompoundTag encoded = (CompoundTag) actual.save(level.registryAccess());
            check(encoded.getString("id").equals(BuiltInRegistries.ITEM.getKey(expected.getItem()).toString()),
                    "item saves canonical archive identity");
            actual = ItemStack.parse(level.registryAccess(), encoded).orElseThrow();
        }
        check(legacy.equals(untouched), "legacy ItemStack source NBT remains unchanged");
        return untouched;
    }

    private static void entityRoundTrips(ServerLevel level, CompoundTag item) {
        CompoundTag legacy = new CompoundTag();
        legacy.putString("id", OLD_ITEM.toString());
        legacy.putUUID("UUID", DOLL);
        legacy.putUUID("Owner", OWNER);
        legacy.put("Doll", item.copy());
        legacy.put("Pos", doubles(31.5, 96.0, 47.5));
        legacy.put("Rotation", floats(37.0F, -12.0F));
        legacy.put("Motion", doubles(0.2, -0.1, 0.3));
        legacy.putBoolean("SharedUmbrella", true);
        legacy.putBoolean("Silent", false);
        legacy.putBoolean("NoGravity", false);
        legacy.put("UnknownExtension", extension());
        legacy.put("NeoForgeData", extension());
        legacy.put("neoforge:attachments", extension());
        CompoundTag passenger = new CompoundTag();
        passenger.putString("id", "minecraft:pig");
        passenger.putUUID("UUID", UUID.fromString("167d9c23-bcce-492e-b20d-7a6f107e67fd"));
        passenger.put("Pos", doubles(31.5, 96.0, 47.5));
        passenger.put("Rotation", floats(0, 0));
        passenger.put("UnknownExtension", extension());
        ListTag passengers = new ListTag();
        passengers.add(passenger);
        legacy.put("Passengers", passengers);
        CompoundTag expected = legacy.copy();
        AtomicInteger loadedEntities = new AtomicInteger();
        var loaded = EntityType.loadEntityRecursive(legacy.copy(), level, entity -> {
            loadedEntities.incrementAndGet();
            return entity;
        });
        check(loaded instanceof RetiredCompanionData.ArchivedEntity, "legacy entity decodes as inert marker");
        check(loadedEntities.get() == 1, "recursive loader never creates the archived passenger");
        var archived = (RetiredCompanionData.ArchivedEntity) loaded;
        for (int pass = 0; pass < 4; pass++) {
            check(archived.originalPayloadCopy().equals(expected),
                    "entire original entity NBT including owner/item/unknown/passengers retained " + pass);
            check(archived.getPassengers().isEmpty() && archived.isInvisible() && archived.isSilent()
                            && archived.isNoGravity() && archived.isInvulnerable(),
                    "archive remains inert without live passengers");
            check(!archived.isPickable() && !archived.isPushable() && !archived.canBeCollidedWith()
                            && !archived.shouldRender(0, 0, 0) && archived.getPickResult().isEmpty(),
                    "archive has no interaction, visible render or pick result");
            CompoundTag encoded = archived.saveWithoutId(new CompoundTag());
            check(!encoded.contains("Passengers")
                            && encoded.getCompound(RetiredCompanionData.PAYLOAD_KEY).equals(expected),
                    "saved envelope contains one intact payload and no active passengers");
            archived.load(encoded);
        }
        CompoundTag copy = archived.originalPayloadCopy();
        copy.putString("test_mutation", "must not leak");
        check(archived.originalPayloadCopy().equals(expected), "entity payload accessor is defensive");
        archived.discard();
    }

    private static void displayRoundTrips(ServerLevel level, CompoundTag item) {
        CompoundTag oldState = new CompoundTag(), properties = new CompoundTag();
        oldState.putString("Name", OLD_DISPLAY.toString());
        properties.putString("rotation", "11");
        oldState.put("Properties", properties);
        BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, oldState).getOrThrow();
        check(state.is(RetiredCompanionData.DISPLAY.get())
                        && state.getValue(BlockStateProperties.ROTATION_16) == 11,
                "old palette resolves archive block with exact rotation16 value");
        CompoundTag legacy = new CompoundTag();
        legacy.putString("id", OLD_DISPLAY.toString());
        legacy.putInt("x", POSITION.getX()); legacy.putInt("y", POSITION.getY()); legacy.putInt("z", POSITION.getZ());
        legacy.put("Doll", item.copy());
        legacy.putBoolean("Spinning", true);
        legacy.putFloat("SpinAngle", 37.5F);
        legacy.putLong("SpinStart", 300);
        legacy.put("UnknownExtension", extension());
        legacy.put("NeoForgeData", extension());
        legacy.put("neoforge:attachments", extension());
        CompoundTag expected = legacy.copy();
        BlockEntity loaded = BlockEntity.loadStatic(POSITION, state, legacy.copy(), level.registryAccess());
        check(loaded instanceof RetiredCompanionData.ArchivedBlockEntity, "legacy display decodes as inert BE");
        var archived = (RetiredCompanionData.ArchivedBlockEntity) loaded;
        for (int pass = 0; pass < 4; pass++) {
            check(archived.originalPayloadCopy().equals(expected), "entire original display payload retained " + pass);
            check(archived.getBlockState().getValue(BlockStateProperties.ROTATION_16) == 11,
                    "display rotation16 survives native reconstruction");
            CompoundTag full = archived.saveWithFullMetadata(level.registryAccess());
            check(full.getCompound(RetiredCompanionData.PAYLOAD_KEY).equals(expected),
                    "full BE metadata keeps a single original payload");
            BlockEntity restored = BlockEntity.loadStatic(POSITION, state, full, level.registryAccess());
            check(restored instanceof RetiredCompanionData.ArchivedBlockEntity, "canonical BE loads again");
            archived = (RetiredCompanionData.ArchivedBlockEntity) restored;
            CompoundTag bare = archived.saveWithoutMetadata(level.registryAccess());
            check(!bare.contains("id") && bare.getCompound(RetiredCompanionData.PAYLOAD_KEY).equals(expected),
                    "metadata-free BE envelope preserves the original payload");
            archived.loadWithComponents(bare, level.registryAccess());
            check(archived.originalPayloadCopy().equals(expected), "metadata-free reload does not nest wrappers");
        }
        CompoundTag copy = archived.originalPayloadCopy();
        copy.remove("Doll");
        check(archived.originalPayloadCopy().equals(expected), "display payload accessor is defensive");
    }

    private static void acquisitionAndTags(ServerLevel level) {
        for (var recipe : level.getRecipeManager().getRecipes()) {
            check(!oldNamespace(recipe.id()), "no retired recipe namespace");
            check(!recipe.value().getResultItem(level.registryAccess()).is(RetiredCompanionData.RECORD.get()),
                    "no recipe produces an archived record");
        }
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        for (var tab : CreativeModeTabs.allTabs()) {
            check(tab.getDisplayItems().stream().noneMatch(RetiredCompanionChecks::retiredCarrier),
                    "no archived record in creative display");
            check(tab.getSearchTabDisplayItems().stream().noneMatch(RetiredCompanionChecks::retiredCarrier),
                    "no archived record in creative search");
        }
        var itemHolder = new ItemStack(RetiredCompanionData.RECORD.get());
        for (String name : List.of("doll_protocol:umbrella_participants", "curios:curio", "curios:head")) {
            check(!itemHolder.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(name))),
                    "archive item excluded from participation tag " + name);
        }
        check(!RetiredCompanionData.DISPLAY.get().defaultBlockState().is(TagKey.create(Registries.BLOCK,
                        ResourceLocation.parse("doll_protocol:umbrella_participants"))),
                "archive display excluded from umbrella participants");
        check(!RetiredCompanionData.ENTITY.get().is(TagKey.create(Registries.ENTITY_TYPE,
                        ResourceLocation.parse("doll_protocol:umbrella_participants"))),
                "archive entity excluded from umbrella participants");
        check(itemHolder.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:hidden_from_recipe_viewers"))),
                "archive item has the common recipe-viewer hidden tag");
    }

    /** Only a private test save is eligible: never replace a non-air fixture location. */
    private static void archiveOnRealReplacement(ServerLevel level, CompoundTag item) {
        BlockPos pos = new BlockPos(1344, level.getMaxBuildHeight() - 8, 1408);
        BlockState originalState = level.getBlockState(pos);
        check(originalState.isAir() && level.getBlockEntity(pos) == null,
                "private archive replacement fixture starts vacant with no block entity");
        var archive = RetiredCompanionArchive.get(level);
        CompoundTag before = archive.entriesCopy();
        CompoundTag first = replacementPayload(pos, item, 1);
        CompoundTag second = replacementPayload(pos, item, 2);
        try {
            replaceArchivedDisplay(level, pos, first);
            CompoundTag afterFirst = archive.entriesCopy();
            check(afterFirst.getAllKeys().size() == before.getAllKeys().size() + 1,
                    "first actual replacement appends exactly one archive event");
            String firstKey = newArchiveKey(afterFirst, before);
            assertArchiveEntry(level, pos, firstKey, afterFirst.getCompound(firstKey), first);
            for (String key : before.getAllKeys())
                check(afterFirst.getCompound(key).equals(before.getCompound(key)),
                        "first removal does not change pre-existing archive entry " + key);

            replaceArchivedDisplay(level, pos, second);
            CompoundTag afterSecond = archive.entriesCopy();
            check(afterSecond.getAllKeys().size() == afterFirst.getAllKeys().size() + 1,
                    "second actual replacement at the same position appends another event");
            String secondKey = newArchiveKey(afterSecond, afterFirst);
            check(!firstKey.equals(secondKey), "same-position removals use distinct event identities");
            assertArchiveEntry(level, pos, secondKey, afterSecond.getCompound(secondKey), second);
            check(afterSecond.getCompound(firstKey).equals(afterFirst.getCompound(firstKey)),
                    "first complete removal entry survives later different payload at same position");
            for (String key : afterFirst.getAllKeys())
                check(afterSecond.getCompound(key).equals(afterFirst.getCompound(key)),
                        "second removal never overwrites archive history " + key);
            check(archive.isDirty(), "normal SavedData persistence marks the archive dirty");
        } finally {
            level.setBlockAndUpdate(pos, originalState);
            check(level.getBlockState(pos).equals(originalState) && level.getBlockEntity(pos) == null,
                    "private archive fixture restores its original vacant state");
        }
    }

    private static CompoundTag replacementPayload(BlockPos pos, CompoundTag item, int generation) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", OLD_DISPLAY.toString());
        tag.putInt("x", pos.getX());
        tag.putInt("y", pos.getY());
        tag.putInt("z", pos.getZ());
        tag.put("Doll", item.copy());
        tag.putUUID("Owner", OWNER);
        tag.putInt("replacement_generation", generation);
        tag.putBoolean("Spinning", generation == 1);
        tag.putFloat("SpinAngle", generation * 37.5F);
        tag.putLong("SpinStart", generation * 300L);
        tag.put("UnknownExtension", extension());
        tag.put("NeoForgeData", extension());
        tag.put("neoforge:attachments", extension());
        return tag;
    }

    private static void replaceArchivedDisplay(ServerLevel level, BlockPos pos, CompoundTag expected) {
        BlockState displayState = RetiredCompanionData.DISPLAY.get().defaultBlockState()
                .setValue(BlockStateProperties.ROTATION_16, 11);
        check(level.setBlockAndUpdate(pos, displayState), "real archived display block placed");
        BlockEntity loaded = level.getBlockEntity(pos);
        check(loaded instanceof RetiredCompanionData.ArchivedBlockEntity,
                "placed archive display has its actual registered block entity");
        loaded.loadWithComponents(expected.copy(), level.registryAccess());
        loaded.setChanged();
        check(((RetiredCompanionData.ArchivedBlockEntity) loaded).originalPayloadCopy().equals(expected),
                "actual display holds the complete old opaque payload before removal");
        check(level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()),
                "actual normal setBlock replacement succeeds");
        check(level.getBlockState(pos).is(Blocks.STONE) && level.getBlockEntity(pos) == null,
                "retired display really becomes stone with no active residual block entity");
    }

    private static String newArchiveKey(CompoundTag entries, CompoundTag previous) {
        var added = entries.getAllKeys().stream().filter(key -> !previous.contains(key)).toList();
        check(added.size() == 1, "exactly one new archive key, got " + added);
        return added.getFirst();
    }

    private static void assertArchiveEntry(ServerLevel level, BlockPos pos, String key,
                                           CompoundTag entry, CompoundTag expected) {
        check(entry.hasUUID("Event") && entry.getUUID("Event").equals(UUID.fromString(key)),
                "archive entry identity matches its event key");
        check(entry.getString("Dimension").equals(level.dimension().location().toString())
                        && entry.getLong("Position") == pos.asLong(),
                "archive stores the actual dimension and position");
        check(entry.getCompound("Payload").equals(expected),
                "actual block replacement archives the entire original NBT without a subset comparison");
    }

    private static boolean oldNamespace(ResourceLocation id) { return id.getNamespace().equals("baimo"); }
    private static boolean retiredCarrier(ItemStack stack) {
        return stack.is(RetiredCompanionData.RECORD.get())
                || oldNamespace(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
    private static CompoundTag extension() {
        CompoundTag tag = new CompoundTag(), nested = new CompoundTag();
        nested.putString("id", "unknown_provider:unresolved_payload");
        nested.putByteArray("opaque_bytes", new byte[] {0, 1, -1, 64});
        nested.putLong("long_value", 9223372036854770000L);
        tag.put("nested", nested);
        tag.putInt("counter", 37);
        tag.putString("future_valid_field", "retain exactly");
        return tag;
    }
    private static ListTag doubles(double... values) {
        ListTag tag = new ListTag();
        for (double value : values) tag.add(DoubleTag.valueOf(value));
        return tag;
    }
    private static ListTag floats(float... values) {
        ListTag tag = new ListTag();
        for (float value : values) tag.add(FloatTag.valueOf(value));
        return tag;
    }
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError("Retired companion: " + message);
    }
}
