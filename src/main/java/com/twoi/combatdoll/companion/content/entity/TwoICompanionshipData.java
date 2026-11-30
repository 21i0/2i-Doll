package com.twoi.combatdoll.companion.content.entity;

import com.twoi.combatdoll.companion.config.StretcherConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-only active companionship clock. Periodic samples never update the inventory. */
public final class TwoICompanionshipData extends SavedData {
    private transient MinecraftServer server;
    public static final int CHECK_INTERVAL = 100;
    static final int MAX_PROGRESS_TICKS = 24000;
    private static final int DAILY_CAP = 2;
    public record Progress(long day, int earned, int ticks, long lastSample) {
        private Progress forDay(long time) {
            long today = Math.max(0, time / 24000L);
            return day >= today ? this : new Progress(today, 0, ticks, lastSample);
        }

        public Progress mergeLegacy(Progress legacy) {
            long last = Math.max(lastSample, legacy.lastSample);
            if (legacy.day > day) {
                // Old Stretcher resets its partial counter at dawn. Until it awards a
                // point, preserve the partial progress we already recorded.
                int carry = legacy.earned == 0 ? Math.max(ticks, legacy.ticks) : legacy.ticks;
                return new Progress(legacy.day, legacy.earned, carry, last);
            }
            if (legacy.day == day) {
                if (legacy.earned > earned) return new Progress(day, legacy.earned, legacy.ticks, last);
                if (legacy.earned == earned) return new Progress(day, earned, Math.max(ticks, legacy.ticks), last);
            }
            return new Progress(day, earned, ticks, last);
        }

        public TwoIDollMemory merge(TwoIDollMemory memory) {
            // Other interaction budgets remain on the doll. Only the companion clock lives here.
            var old = memory.interaction();
            long mergedDay = Math.max(old.day(), day);
            if (old.day() < mergedDay) old = old.forDay(Math.max(0, mergedDay) * 24000L);
            return new TwoIDollMemory(memory.cooldowns(), new TwoIDollMemory.Interaction(mergedDay,
                    old.pats(), old.talks(), old.stories(), day == mergedDay ? earned : 0,
                    ticks, old.lastChat(),
                    old.lastGift(), old.repeatedGift(), old.gifts()), lastSample);
        }
    }

    public record Sample(Progress progress, boolean awarded) { }
    private final Map<UUID, Progress> dolls = new HashMap<>();

    private static TwoICompanionshipData importLegacy(MinecraftServer server) {
        TwoICompanionshipData imported=load(LegacyTwoIData.saved(server,"TwoICompanionshipData","useless_stretcher_two_i_companionship"),server.registryAccess());
        imported.setDirty();
        return imported;
    }

    public static TwoICompanionshipData get(MinecraftServer server) {
        TwoICompanionshipData data = server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(() -> importLegacy(server), TwoICompanionshipData::load),
                "two_i_combat_doll_two_i_companionship");
        if (data.server != server) {
            TwoICompanionshipData old = load(LegacyTwoIData.saved(server, "TwoICompanionshipData", "useless_stretcher_two_i_companionship"), server.registryAccess());
            old.dolls.forEach((id, progress) -> {
                Progress own = data.dolls.get(id);
                Progress merged = own == null ? progress : own.mergeLegacy(progress);
                if (!merged.equals(own)) { data.dolls.put(id, merged); data.setDirty(); }
            });
        }
        data.server=server;
        return data;
    }

    /** The first access imports old item memory once; stale snapshots never overwrite world progress. */
    public Progress progress(UUID doll, TwoIDollMemory legacy) {
        Progress stored = storedProgress(doll, legacy);
        var shared = SharedLegacyTwoI.clock(server, doll, stored, 0, false);
        Progress progress = shared == null ? stored : shared.progress();
        store(doll, progress);
        return progress;
    }

    public Sample sample(UUID doll, TwoIDollMemory legacy, long time) {
        Progress stored = storedProgress(doll, legacy);
        var shared = SharedLegacyTwoI.clock(server, doll, stored, time, true);
        Sample sample = shared == null ? advance(stored, time) : shared;
        store(doll, sample.progress());
        return sample;
    }

    private Progress storedProgress(UUID doll, TwoIDollMemory legacy) {
        Progress stored = dolls.get(doll);
        if (stored != null) return stored;
        var old = legacy.interaction();
        return new Progress(old.day(), old.companionship(), old.companionTicks(), legacy.lastCompanionSample());
    }

    private void store(UUID doll, Progress progress) {
        if (!progress.equals(dolls.get(doll))) {
            dolls.put(doll, progress);
            setDirty();
        }
    }

    /** Both standalone and shared clocks award through the same configured rule. */
    public static Sample advance(Progress stored, long time) {
        Progress before = stored.forDay(time);
        if (time % CHECK_INTERVAL != 0 || before.lastSample() >= time || before.earned() >= DAILY_CAP)
            return new Sample(before, false);
        // Add only the current active interval. Offline/stored time is never caught up.
        int interval = StretcherConfig.companionshipTicksPerBond();
        int ticks = before.ticks() + CHECK_INTERVAL;
        boolean awarded = ticks >= interval;
        return new Sample(new Progress(before.day(), before.earned() + (awarded ? 1 : 0),
                awarded ? ticks - interval : ticks, time), awarded);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (var record : dolls.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("doll", record.getKey());
            Progress p = record.getValue();
            entry.putLong("day", p.day());
            entry.putInt("earned", p.earned());
            entry.putInt("ticks", p.ticks());
            entry.putLong("last_sample", p.lastSample());
            list.add(entry);
        }
        tag.put("dolls", list);
        return tag;
    }

    public static TwoICompanionshipData load(CompoundTag tag, HolderLookup.Provider registries) {
        TwoICompanionshipData data = new TwoICompanionshipData();
        ListTag list = tag.getList("dolls", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("doll")) continue;
            data.dolls.put(entry.getUUID("doll"), new Progress(Math.max(-1, entry.getLong("day")),
                    Math.clamp(entry.getInt("earned"), 0, DAILY_CAP),
                    Math.clamp(entry.getInt("ticks"), 0, MAX_PROGRESS_TICKS),
                    entry.contains("last_sample") ? Math.max(-1, entry.getLong("last_sample")) : -1));
        }
        return data;
    }
}
