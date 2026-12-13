package dev.riichicraft.worldgen;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded, read-only landing searches for explicit operator travel. */
final class TerrainLanding {
    private static final int LANDING_SEARCH_RADIUS = 16;

    private TerrainLanding() {}

    // A seed may put the origin offshore. Consult the generator without loading
    // an ocean of chunks. Only a promising dry site gets a real collision check.
    static Optional<Vec3> findEntry(ServerLevel level, ServerPlayer player) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        int attempts = 0;
        for (int radius = 0; radius <= 4096; radius += Math.max(64, radius)) {
            int stride = Math.max(64, radius / 4);
            for (int x = -radius; x <= radius; x += stride) {
                for (int z = -radius; z <= radius; z += stride) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
                    if (floor <= generator.getSeaLevel()) continue;
                    var landing = findSurface(level, player, new BlockPos(x, floor, z));
                    if (landing.isPresent() || ++attempts == 3) return landing;
                }
            }
        }
        return Optional.empty();
    }

    /** Only explicit operator travel may generate these bounded destination chunks. */
    static Optional<Vec3> findSurface(ServerLevel level, ServerPlayer player, BlockPos center) {
        for (int radius = 0; radius <= LANDING_SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    // Level.getHeight returns minY for an unloaded chunk; explicit travel
                    // must request the destination before reading its highest solid block.
                    int y = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                    BlockPos floor = new BlockPos(x, y - 1, z);
                    if (y <= level.getMinY() || y + 2 > level.getMaxY()) continue;
                    if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
                    if (!level.getFluidState(floor).isEmpty()) continue;
                    Vec3 candidate = new Vec3(x + 0.5, y, z + 0.5);
                    if (isClear(level, player, candidate)) return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    static boolean isClear(ServerLevel level, ServerPlayer player, Vec3 position) {
        AABB body = player.getDimensions(Pose.STANDING).makeBoundingBox(position);
        return body.minY >= level.getMinY()
                && body.maxY <= level.getMaxY()
                && level.getWorldBorder().isWithinBounds(body)
                && !level.containsAnyLiquid(body)
                && level.noCollision(player, body);
    }
}
