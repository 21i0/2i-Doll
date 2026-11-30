package com.customdoll.fenghua.content.entity;

import com.customdoll.fenghua.compat.DollHandCrank;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class DollCrankGoal extends Goal {
    static final ResourceLocation HAND_CRANK = ResourceLocation.fromNamespaceAndPath("create", "hand_crank");
    private static final int RADIUS = 8;
    private static final int HEIGHT = 3;
    private final DollEntity doll;
    private long nextSearch;
    private int travelTicks;
    private BlockPos crankPos;
    private BlockPos standPos;

    DollCrankGoal(DollEntity doll) {
        this.doll = doll;
        setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static boolean hasCreateCrank() {
        return BuiltInRegistries.BLOCK.containsKey(HAND_CRANK);
    }

    static DollHandCrank crankAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        var crank = level.getBlockEntity(pos);
        if (crank instanceof DollHandCrank drive && !crank.isRemoved()
                && BuiltInRegistries.BLOCK.getKey(crank.getBlockState().getBlock()).equals(HAND_CRANK)) {
            return drive;
        }
        return null;
    }

    @Override
    public boolean canUse() {
        if (!(doll.level() instanceof ServerLevel level) || doll.ownerId() == null
                || doll.getPoseAction() == DollEntity.ACTION_PATTED
                || !hasCreateCrank()
                || level.getGameTime() < nextSearch) return false;
        nextSearch = level.getGameTime() + 30;
        for (BlockPos pos : nearbyCranks(level)) {
            for (BlockPos stand : standingPositions(level, pos)) {
                boolean arrived = Vec3.atBottomCenterOf(stand).distanceToSqr(doll.position()) < 0.42;
                var path = arrived ? null : doll.getNavigation().createPath(stand, 0);
                if (!arrived && (path == null || !path.canReach())) continue;
                crankPos = pos;
                standPos = stand;
                return true;
            }
        }
        return false;
    }

    private List<BlockPos> nearbyCranks(ServerLevel level) {
        var origin = doll.blockPosition();
        List<BlockPos> cranks = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(origin.getX() - RADIUS);
                 x <= SectionPos.blockToSectionCoord(origin.getX() + RADIUS); x++) {
            for (int z = SectionPos.blockToSectionCoord(origin.getZ() - RADIUS);
                     z <= SectionPos.blockToSectionCoord(origin.getZ() + RADIUS); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entry : chunk.getBlockEntities().entrySet()) {
                    BlockPos pos = entry.getKey();
                    if (Math.abs(pos.getY() - origin.getY()) > HEIGHT
                            || pos.distSqr(origin) > RADIUS * RADIUS
                            || !(entry.getValue() instanceof DollHandCrank)) continue;
                    DollHandCrank crank = crankAt(level, pos);
                    if (crank != null && crank.fenghua$available(doll.getUUID())) cranks.add(pos);
                }
            }
        }
        cranks.sort(Comparator.comparingDouble(origin::distSqr));
        return cranks;
    }

    private List<BlockPos> standingPositions(ServerLevel level, BlockPos pos) {
        Direction face = level.getBlockState(pos).getValue(BlockStateProperties.FACING);
        List<BlockPos> stands = new ArrayList<>();
        if (face.getAxis().isHorizontal()) {
            var front = pos.relative(face);
            stands.add(front);
            stands.add(front.below());
        } else {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var stand = pos.relative(side);
                stands.add(stand);
                stands.add(stand.below());
                if (face == Direction.UP) stands.add(stand.above());
            }
        }
        stands.removeIf(stand -> {
            if (!level.isLoaded(stand) || !level.getWorldBorder().isWithinBounds(stand)) return true;
            var feet = Vec3.atBottomCenterOf(stand);
            var box = doll.getBoundingBox().move(feet.subtract(doll.position()));
            return !level.getBlockState(stand.below()).isFaceSturdy(level, stand.below(), Direction.UP)
                    || !level.noCollision(doll, box) || level.containsAnyLiquid(box)
                    || !canReachHandle(level, feet.add(0, doll.getEyeHeight(), 0), pos);
        });
        stands.sort(Comparator.comparingDouble(stand -> Vec3.atBottomCenterOf(stand).distanceToSqr(doll.position())));
        return stands;
    }

    private boolean canReachHandle(Level level, Vec3 eyes, BlockPos pos) {
        Vec3 handle = handlePosition(level, pos);
        if (eyes.distanceToSqr(handle) > 2.25) return false;
        BlockHitResult hit = level.clip(new ClipContext(eyes, handle,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, doll));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private Vec3 handlePosition(Level level, BlockPos pos) {
        Direction face = level.getBlockState(pos).getValue(BlockStateProperties.FACING);
        return Vec3.atCenterOf(pos).add(face.getStepX() * 0.44, face.getStepY() * 0.44, face.getStepZ() * 0.44);
    }

    @Override
    public boolean canContinueToUse() {
        if (crankPos == null || travelTicks >= 100 || doll.getPoseAction() == DollEntity.ACTION_PATTED) return false;
        DollHandCrank crank = crankAt(doll.level(), crankPos);
        return crank != null && crank.fenghua$available(doll.getUUID())
                && Vec3.atCenterOf(crankPos).distanceToSqr(doll.position()) <= RADIUS * RADIUS;
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        if (crankPos == null || standPos == null) return;
        var level = doll.level();
        DollHandCrank crank = crankAt(level, crankPos);
        if (crank == null) return;
        Vec3 stand = Vec3.atBottomCenterOf(standPos);
        Vec3 handle = handlePosition(level, crankPos);
        doll.getLookControl().setLookAt(handle.x, handle.y, handle.z, 60, 60);
        if (doll.onGround() && stand.distanceToSqr(doll.position()) < 0.42
                && canReachHandle(level, doll.getEyePosition(), crankPos)) {
            doll.getNavigation().stop();
            travelTicks = 0;
            if (crank.fenghua$turn(doll.getUUID(), doll.crankRpm())) {
                doll.setWorkingCrank(Optional.of(crankPos));
                return;
            }
        } else if (++travelTicks % 10 == 1) {
            doll.getNavigation().moveTo(stand.x, stand.y, stand.z, 0, 1.1);
        }
        release();
    }

    @Override
    public void stop() {
        release();
        doll.getNavigation().stop();
        crankPos = standPos = null;
        travelTicks = 0;
        nextSearch = doll.level().getGameTime() + 30;
    }

    private void release() {
        if (doll.workingCrank().isPresent()) {
            DollHandCrank crank = crankAt(doll.level(), crankPos);
            if (crank != null) crank.fenghua$release(doll.getUUID());
            doll.setWorkingCrank(Optional.empty());
        }
    }
}
