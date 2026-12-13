package dev.riichicraft.region.tofu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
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
import dev.riichicraft.Riichicraft;

/** One pass per intersecting chunk. Noise uses absolute coordinates, writes stay in this chunk. */
public final class WhiteHillsRelief extends Feature<NoneFeatureConfiguration> {
    private static final TagKey<Biome> HILLS = TagKey.create(Registries.BIOME, Riichicraft.id("regions/tofu"));

    private WhiteHillsRelief() { super(NoneFeatureConfiguration.CODEC); }

    public static void initialize() {
        Registry.register(BuiltInRegistries.FEATURE, Riichicraft.id("hills_relief"), new WhiteHillsRelief());
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var noise = new SimplexNoise(new LegacyRandomSource(level.getSeed() ^ 0x1c815b73L));
        var plots = WorkshopClearance.near(level,origin);
        boolean changed = false;
        for (int x = origin.getX(); x < origin.getX()+16; x++) {
            for (int z = origin.getZ(); z < origin.getZ()+16; z++) {
                int distance = plots.distance(x,z);
                if (distance <= 4) continue;
                var floor = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, new BlockPos(x,0,z)).below();
                var cap = level.getBlockState(floor);
                boolean hills = cap.is(TofuBlocks.SILKEN);
                if (!hills && !cap.is(TofuBlocks.GOLDEN)) continue;
                double fold = noise.getValue(x/58.0,z/58.0) + 0.19*noise.getValue(x/17.0,z/17.0);
                double relief = hills ? 1 : 0.68;
                if (fold > 0.40) {
                    // A steep face and a gentler back give each ridge a stepped profile.
                    int rise = Math.min(Math.min(distance-4,edgeLimit(level,floor)), (int)(Math.min(8, (fold-0.40)*22)*relief));
                    if (rise > 0 && clear(level,floor,rise)) {
                        for (int dy=1; dy<=rise; dy++) {
                            var p = floor.above(dy);
                            Block rock = (p.getY() & 3) == 0 ? TofuBlocks.DENSE : TofuBlocks.LAYERED;
                            level.setBlock(p,rock.defaultBlockState(),Block.UPDATE_CLIENTS);
                        }
                        changed = true;
                    }
                } else if (fold < (hills ? -0.53 : -0.64) && enclosed(level,floor)) {
                    level.setBlock(floor,Blocks.WATER.defaultBlockState(),Block.UPDATE_CLIENTS);
                    changed = true;
                }
            }
        }
        return changed;
    }

    // Use immutable biome samples, never a neighbouring chunk's decorated heightmap.
    private static int edgeLimit(WorldGenLevel level, BlockPos floor) {
        for (int distance=1; distance<=8; distance++) {
            for (var side : Direction.Plane.HORIZONTAL) {
                if (!level.getBiome(floor.relative(side,distance)).is(HILLS)) return distance-1;
            }
        }
        return 8;
    }

    private static boolean clear(WorldGenLevel level, BlockPos floor, int rise) {
        if (floor.getY()+rise >= level.getMaxY()) return false;
        for (int y=1; y<=rise; y++) if (!level.isEmptyBlock(floor.above(y))) return false;
        return true;
    }

    private static boolean enclosed(WorldGenLevel level, BlockPos floor) {
        if (!level.getBlockState(floor.below()).is(TofuBlocks.LAYERED)) return false;
        // Adjacent source water is also a closed bank. A neighbouring chunk may already be decorated.
        for (var side : Direction.Plane.HORIZONTAL) {
            var state = level.getBlockState(floor.relative(side));
            if (!state.is(TofuBlocks.SILKEN) && !state.is(TofuBlocks.GOLDEN)
                    && !state.is(TofuBlocks.LAYERED) && !state.is(Blocks.WATER)) return false;
        }
        return true;
    }
}
