package com.twoi.combatdoll.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** World-space contact layout shared by the scarlet arms and the server's audio. */
public final class TwoIBookSlamLayout {
    private static final double[][] PORTALS = {
            {-20,-12,7}, {19,-12.5,9}, {-26,1,14}, {25,-1,16},
            {-15,-6,22}, {16,-5,24}, {-25,-13,12}, {26,-14,13}
    };
    private static final double[][] CONTACTS = {
            {-5.8, 9.5}, {5.0, 11.5}, {-10.2, 15}, {10.6, 17.5},
            {-3.2, 19.0}, {3.9, 21.5}, {-8.0, 13.4}, {7.1, 14.4}
    };

    private TwoIBookSlamLayout() { }

    public static Vec3 impact(Level level, Vec3 caster, Vec3 aim, int wave) {
        Vec3 point = contact(caster, forward(caster, aim), wave);
        double top = surfaceHeight(level, point.x, caster.y, point.z, 12, openSky(level, caster));
        return Double.isFinite(top) ? new Vec3(point.x, top + .072, point.z) : point;
    }

    public static boolean openSky(Level level, Vec3 origin) {
        BlockPos pos = BlockPos.containing(origin);
        return loadedChunk(level, pos) != null && level.canSeeSky(pos);
    }

    /** Highest collision surface under this point, using already loaded terrain only. */
    public static double surfaceHeight(Level level, double x, double atY, double z, int depth) {
        return surfaceHeight(level, x, atY, z, depth, 3, false);
    }

    /** Outdoor casts follow the heightmap. Underground casts stay inside the local cave. */
    public static double surfaceHeight(Level level, double x, double atY, double z, int depth, boolean outdoors) {
        return surfaceHeight(level, x, atY, z, depth, 0, outdoors);
    }

    private static double surfaceHeight(Level level, double x, double atY, double z, int depth, int rise, boolean outdoors) {
        var block = BlockPos.containing(x, atY, z);
        var chunk = loadedChunk(level, block);
        if (chunk == null) return Double.NEGATIVE_INFINITY;
        double localX = x - block.getX(), localZ = z - block.getZ();
        var ground = block.mutable();
        var heightmap = Heightmap.Types.MOTION_BLOCKING;
        int referenceY = outdoors && chunk.hasPrimedHeightmap(heightmap)
                ? chunk.getHeight(heightmap, block.getX() & 15, block.getZ() & 15) : block.getY();
        int bottom = Math.max(referenceY - depth, level.getMinBuildHeight());
        int topBlock = Math.min(referenceY + rise, level.getMaxBuildHeight() - 1);
        double highest = Double.NEGATIVE_INFINITY;
        for (int y = topBlock; y >= bottom; y--) {
            ground.setY(y);
            var state = chunk.getBlockState(ground);
            if (outdoors && state.is(BlockTags.LEAVES)) continue;
            var shape = state.getCollisionShape(level, ground);
            if (shape.isEmpty()) continue;
            for (var part : shape.toAabbs()) {
                if (localX >= part.minX && localX <= part.maxX && localZ >= part.minZ && localZ <= part.maxZ)
                    highest = Math.max(highest, y + part.maxY);
            }
            // Walls and fences may extend half a block into the space above.
            if (highest >= y + .5) return highest;
        }
        return highest;
    }

    private static LevelChunk loadedChunk(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public static Vec3 contact(Vec3 caster, Vec3 forward, int wave) {
        double[] offset = CONTACTS[wave];
        return caster.add(forward.x * offset[1] - forward.z * offset[0], .072,
                forward.z * offset[1] + forward.x * offset[0]);
    }

    public static Vec3 firstPortal(Vec3 caster, Vec3 aim) {
        Vec3 forward = forward(caster, aim);
        return portal(caster.add(forward.scale(14)).add(0, 18, 0), forward, 0);
    }

    public static Vec3 portal(Vec3 eye, Vec3 forward, int index) {
        double[] offset = PORTALS[index];
        return eye.add(forward.x * offset[2] - forward.z * offset[0], offset[1],
                forward.z * offset[2] + forward.x * offset[0]);
    }

    public static Vec3 forward(Vec3 caster, Vec3 aim) {
        Vec3 forward = aim.subtract(caster).multiply(1, 0, 1).normalize();
        return forward.lengthSqr() < .1 ? new Vec3(0, 0, 1) : forward;
    }
}
