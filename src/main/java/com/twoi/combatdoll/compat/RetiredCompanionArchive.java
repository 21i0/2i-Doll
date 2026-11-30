package com.twoi.combatdoll.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Removed legacy displays are archived with normal overworld SavedData saves. */
public final class RetiredCompanionArchive extends SavedData {
    public static final String DATA_NAME = "two_i_combat_doll_retired_companions";
    private static final String ENTRIES = "Entries";
    private CompoundTag data = new CompoundTag();

    private RetiredCompanionArchive() { }

    private static RetiredCompanionArchive load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(ENTRIES, Tag.TAG_COMPOUND)) {
            throw new IllegalArgumentException("Retired companion archive entries must be a compound");
        }
        RetiredCompanionArchive archive = new RetiredCompanionArchive();
        archive.data = tag.copy();
        return archive;
    }

    public static RetiredCompanionArchive get(ServerLevel level) {
        Path path = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(DATA_NAME + ".dat");
        Factory<RetiredCompanionArchive> factory = new Factory<>(() -> {
            // DimensionDataStorage logs load failures and normally creates new data.
            // An existing/unreadable archive must not silently become an empty one.
            if (!Files.notExists(path)) {
                throw new IllegalStateException("Existing retired companion archive could not be loaded: " + path);
            }
            return new RetiredCompanionArchive();
        }, RetiredCompanionArchive::load);
        return level.getServer().overworld().getDataStorage().computeIfAbsent(factory, DATA_NAME);
    }

    /** One key per removal event, so later data at the same position never replaces history. */
    public static void recordRemoval(ServerLevel level, BlockPos pos, UUID eventId, CompoundTag original) {
        RetiredCompanionArchive archive = get(level);
        CompoundTag entry = new CompoundTag();
        entry.putUUID("Event", eventId);
        entry.putString("Dimension", level.dimension().location().toString());
        entry.putLong("Position", pos.asLong());
        entry.put("Payload", original.copy());
        CompoundTag entries = archive.data.getCompound(ENTRIES);
        String key = eventId.toString();
        if (entries.contains(key)) {
            if (!entries.getCompound(key).equals(entry)) {
                throw new IllegalStateException("Retired companion archive event collision: " + eventId);
            }
            return;
        }
        entries.put(key, entry);
        archive.data.put(ENTRIES, entries);
        archive.setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(data.copy());
    }

    public CompoundTag entriesCopy() { return data.getCompound(ENTRIES).copy(); }
}
