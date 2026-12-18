package dev.riichicraft.region.rice;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/** Open a notch only between existing, lined reaches. Never inspect a neighbour's decoration pass. */
final class RiceSpillways {
    private RiceSpillways() {}

    static boolean connect(WorldGenLevel level, BlockPos origin) {
        boolean changed = false;
        for (int x=1; x<15; x++) for (int z=1; z<15; z++) {
            var bed = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR_WG,origin.offset(x,0,z)).below();
            if (!bank(level,bed) || !level.getBlockState(bed.below()).is(Blocks.CLAY)
                    || !level.getBlockState(bed.below(2)).is(Blocks.CLAY)) continue;
            var cover = level.getBlockState(bed.above());
            if (!cover.isAir() && !cover.is(RiceFarming.WILD) && !cover.is(RiceFarming.SEDGE)
                    && !cover.is(RiceFarming.IRIS)) continue;
            for (var down : Direction.Plane.HORIZONTAL) {
                var upstream = bed.relative(down.getOpposite());
                var outlet = bed.relative(down);
                if (!channel(level,upstream) || !channel(level,outlet.below())
                        || !level.isEmptyBlock(outlet)) continue;
                if (!wall(level,bed.relative(down.getClockWise()))
                        || !wall(level,bed.relative(down.getCounterClockWise()))) continue;
                // A second adjacent source can regenerate a source in the chute.
                // Keep both side walls intact even when another notch is considered later.
                if (!cover.isAir()) level.setBlock(bed.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
                flow(level,bed.below(),8,true);
                flow(level,bed,7,false);
                changed = true;
                break;
            }
        }
        return changed;
    }

    private static boolean bank(WorldGenLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return state.is(RiceFarming.SILT) || state.is(RiceFarming.BANK);
    }

    private static boolean wall(WorldGenLevel level, BlockPos p) {
        return bank(level,p) && level.getBlockState(p.below()).is(Blocks.CLAY);
    }

    private static boolean channel(WorldGenLevel level, BlockPos p) {
        return level.getBlockState(p).is(Blocks.WATER) && level.getFluidState(p).isSource()
                && level.getBlockState(p.below()).is(Blocks.CLAY);
    }

    private static void flow(WorldGenLevel level, BlockPos p, int amount, boolean falling) {
        var water = Fluids.FLOWING_WATER.getFlowing(amount,falling);
        level.setBlock(p,water.createLegacyBlock(),Block.UPDATE_CLIENTS);
        level.scheduleTick(p,water.getType(),water.getType().getTickDelay(level));
    }
}
