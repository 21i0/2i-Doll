package com.customdoll.fenghua.checks;

import com.customdoll.fenghua.DollMod;
import com.customdoll.fenghua.content.entity.DollEntity;
import com.customdoll.fenghua.init.ModEntities;
import com.customdoll.fenghua.init.ModItems;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = DollMod.MODID)
public final class FenghuaCrankChecks {
    private static final boolean ENABLED = Boolean.getBoolean("two_i_combat_doll.fenghua_crank_test");
    private static final int[] SETTINGS = {32, 64, 128, 256, -16, -32, -64, -128, -256, 16, 32};
    private static ServerLevel level;
    private static ServerPlayer owner;
    private static ServerPlayer guest;
    private static DollEntity doll;
    private static DollEntity rival;
    private static BlockPos crank;
    private static BlockPos shaft;
    private static boolean hasCreate;
    private static boolean done;
    private static int ticks;
    private static int setting;
    private static int removedAt;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!ENABLED || done) return;
        MinecraftServer server = event.getServer();
        try {
            if (++ticks == 1) setup(server.overworld());
            require(ticks < 300, "fixture timeout at setting " + setting + ", doll at "
                    + doll.position() + ", workstation " + doll.workingCrank());
            if (!hasCreate) {
                if (ticks < 55) return;
                click(guest);
                click(owner);
                require(doll.crankRpm() == 32 && doll.workingCrank().isEmpty(), "normal behavior without Create");
                finish(server);
                return;
            }
            if (removedAt > 0) {
                if (ticks - removedAt < 65) return;
                require(doll.workingCrank().isEmpty() && speedAt(shaft) == 0, "broken crank stops the shaft");
                require(doll.distanceToSqr(owner) < 100, "doll resumes following its owner");
                finish(server);
                return;
            }
            if (doll.workingCrank().isEmpty()) {
                if (ticks == 45 || ticks == 110) {
                    var path = doll.getNavigation().getPath();
                    var crankEntity = level.getBlockEntity(crank);
                    LogUtils.getLogger().info("Fenghua fixture at tick {} doll={} ground={} crank={} type={} target={} finalNode={}",
                            ticks, doll.position(), doll.onGround(), crank, crankEntity == null ? null : crankEntity.getClass(),
                            path == null ? null : path.getTarget(), path == null ? null : path.getEndNode());
                }
                return;
            }
            require(doll.workingCrank().orElseThrow().equals(crank), "doll arrived at the hand crank");
            float speed = speedAt(crank);
            if (speed != SETTINGS[setting] || speedAt(shaft) != speed) return;
            if (setting == 0) {
                click(guest);
                require(doll.crankRpm() == 32, "guest attack cannot change RPM");
                rival = spawn(guest, crank.offset(4, 0, 2));
            }
            if (setting == 3) {
                require(rival.workingCrank().isEmpty(), "second doll cannot commandeer the active crank");
                CompoundTag saved = new CompoundTag();
                doll.addAdditionalSaveData(saved);
                var loaded = Objects.requireNonNull(ModEntities.TWO_I_DOLL.get().create(level));
                loaded.readAdditionalSaveData(saved);
                require(loaded.crankRpm() == 256 && loaded.ownerId().equals(owner.getUUID()),
                        "world serialization retains the owner and RPM");
                var redeployed = Objects.requireNonNull(ModEntities.TWO_I_DOLL.get().create(level));
                redeployed.initialize(owner.getUUID(), doll.storedCopy());
                require(redeployed.crankRpm() == 256, "carrier retains RPM for redeployment");
            }
            if (setting == SETTINGS.length - 1) {
                level.removeBlock(crank, false);
                owner.moveTo(crank.getX() + 13.5, crank.getY(), crank.getZ() + 0.5, 0, 0);
                level.players().add(owner);
                removedAt = ticks;
                return;
            }
            click(owner);
            require(doll.crankRpm() == SETTINGS[++setting], "owner sneak attack cycles the signed RPM");
        } catch (Throwable error) {
            done = true;
            if (level != null && owner != null) level.players().remove(owner);
            LogUtils.getLogger().error("FENGHUA CRANK CHECKS FAILED", error);
            server.halt(false);
        }
    }

    private static void setup(ServerLevel world) {
        level = world;
        hasCreate = ModList.get().isLoaded("create");
        BlockPos spawn = world.getSharedSpawnPos();
        crank = new BlockPos(spawn.getX(), Math.max(145, spawn.getY() + 12), spawn.getZ());
        shaft = crank.west(2);
        for (int x = -3; x <= 15; x++) {
            for (int z = -3; z <= 4; z++) {
                var floor = crank.offset(x, -1, z);
                world.getChunkAt(floor);
                world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
        }
        for (int x = (crank.getX() - 3) >> 4; x <= (crank.getX() + 15) >> 4; x++) {
            for (int z = (crank.getZ() - 3) >> 4; z <= (crank.getZ() + 4) >> 4; z++) {
                world.setChunkForced(x, z, true);
            }
        }
        var approach = crank.east(4);
        owner = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "FenghuaOwner"));
        guest = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), "FenghuaGuest"));
        owner.moveTo(crank.getX() + 3.5, crank.getY(), crank.getZ() + 1.5, 0, 0);
        guest.moveTo(crank.getX() + 3.5, crank.getY(), crank.getZ() - 1.5, 0, 0);
        if (hasCreate) {
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "hand_crank"));
            var shaftBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "shaft"));
            world.setBlockAndUpdate(shaft, shaftBlock.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            world.setBlockAndUpdate(crank.west(), shaftBlock.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            world.setBlockAndUpdate(crank, block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        }
        doll = spawn(owner, approach);
    }

    private static DollEntity spawn(ServerPlayer player, BlockPos pos) {
        var entity = Objects.requireNonNull(ModEntities.TWO_I_DOLL.get().create(level));
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 90, 0);
        entity.initialize(player.getUUID(), new ItemStack(ModItems.TWO_I_DOLL.get()));
        require(level.addFreshEntity(entity), "add test doll");
        return entity;
    }

    private static void click(ServerPlayer player) {
        player.setShiftKeyDown(true);
        try {
            player.attack(doll);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    private static float speedAt(BlockPos pos) throws ReflectiveOperationException {
        var blockEntity = Objects.requireNonNull(level.getBlockEntity(pos), "kinetic block at " + pos);
        return ((Number) blockEntity.getClass().getMethod("getSpeed").invoke(blockEntity)).floatValue();
    }

    private static void finish(MinecraftServer server) {
        done = true;
        level.players().remove(owner);
        LogUtils.getLogger().info("FENGHUA CRANK CHECKS PASSED create={}", hasCreate);
        server.halt(false);
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
