package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Read only starts already available to the decoration pass, including across a plot boundary. */
record WorkshopClearance(List<BoundingBox> plots) {
    private static final ResourceKey<Structure> KEY =
            ResourceKey.create(Registries.STRUCTURE, Riichicraft.id("white_hills_workshop"));

    static WorkshopClearance near(WorldGenLevel level, BlockPos pos) {
        List<BoundingBox> plots = new ArrayList<>();
        if (level instanceof WorldGenRegion region) {
            var workshop = region.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(KEY);
            // Longest template spans 17 blocks, plus an eight-block transition.
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
            for (int x=cx-2; x<=cx+2; x++) for (int z=cz-2; z<=cz+2; z++) {
                var chunk = region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false);
                if (chunk == null) continue;
                var start = chunk.getAllStarts().get(workshop);
                if (start != null && start.isValid()) plots.add(start.getPieces().getFirst().getBoundingBox());
            }
        }
        return new WorkshopClearance(plots);
    }

    int distance(int x, int z) {
        int result = 32;
        for (var box : plots) {
            int dx = Math.max(box.minX()-x, x-box.maxX());
            int dz = Math.max(box.minZ()-z, z-box.maxZ());
            result = Math.min(result, Math.max(dx,dz));
        }
        return result;
    }
}
