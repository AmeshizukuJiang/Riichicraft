package dev.riichicraft.region.rice;

import dev.riichicraft.Riichicraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** One decoration pass. Channel centre lines and field patches are absolute, independent of chunk order. */
final class RiceChannels extends Feature<NoneFeatureConfiguration> {
    private RiceChannels() { super(NoneFeatureConfiguration.CODEC); }

    static void initialize() {
        Registry.register(BuiltInRegistries.FEATURE,Riichicraft.id("rice_channels"),new RiceChannels());
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var noise = new SimplexNoise(new LegacyRandomSource(level.getSeed() ^ 0x63616e616cL));
        boolean changed = false;
        for (int x=origin.getX(); x<origin.getX()+16; x++) for (int z=origin.getZ(); z<origin.getZ()+16; z++) {
            var floor = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG,new BlockPos(x,0,z)).below();
            var state = level.getBlockState(floor);
            boolean paddy = state.is(RiceFarming.SILT);
            if (!paddy && !state.is(RiceFarming.BANK)) continue;
            double bend = noise.getValue(x/78.0,z/78.0);
            double stream = Math.abs(noise.getValue(x/83.0,z/83.0) + 0.13*noise.getValue(x/27.0,z/27.0));
            double ditch = Math.abs(Math.IEEEremainder(x + 0.32*z + bend*5, 15));
            boolean canal = stream < (paddy ? 0.15 : 0.085) || (paddy && ditch < 1.15);
            if (canal && enclosed(level,floor)) {
                level.setBlock(floor,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);
                changed = true;
                continue;
            }
            double patch = noise.getValue((x+57)/21.0,(z-81)/21.0);
            boolean bank = stream < 0.25 || (paddy && ditch < 2.7);
            int draw = context.random().nextInt(100);
            Block plant = null;
            if (bank && draw < 5) plant = RiceFarming.IRIS;
            else if (bank && draw < 36) plant = RiceFarming.SEDGE;
            else if (draw < (patch > 0.08 ? (paddy ? 38 : 67) : 5)) plant = RiceFarming.WILD;
            else if (draw > 89) plant = RiceFarming.SEDGE;
            if (plant != null && level.isEmptyBlock(floor.above())) {
                level.setBlock(floor.above(),plant.defaultBlockState(),Block.UPDATE_CLIENTS);
                changed = true;
            }
        }
        return RiceSpillways.connect(level,origin) || changed;
    }

    private static boolean enclosed(WorldGenLevel level, BlockPos floor) {
        if (!level.getBlockState(floor.below()).is(Blocks.CLAY)) return false;
        for (var side : Direction.Plane.HORIZONTAL) {
            var bank = level.getBlockState(floor.relative(side));
            if (!bank.is(RiceFarming.BANK) && !bank.is(RiceFarming.SILT)
                    && !bank.is(Blocks.CLAY) && !bank.is(Blocks.WATER)) return false;
        }
        return true;
    }
}
