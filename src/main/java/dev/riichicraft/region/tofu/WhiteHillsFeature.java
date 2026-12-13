package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small, chunk-local features. The placement files own frequency and biome selection. */
public final class WhiteHillsFeature extends Feature<NoneFeatureConfiguration> {
    @FunctionalInterface
    private interface Shape {
        boolean place(WorldGenLevel level, BlockPos ground, RandomSource random);
    }

    private final Shape shape;

    private WhiteHillsFeature(Shape shape) {
        super(NoneFeatureConfiguration.CODEC);
        this.shape = shape;
    }

    public static void initialize() {
        WhiteHillsRelief.initialize();
        register("pale_tree", WhiteHillsFeature::tree);
        register("soy_grove", WhiteHillsFeature::grove);
        register("field_corner", WhiteHillsFeature::corner);
    }

    private static void register(String id, Shape shape) {
        Registry.register(BuiltInRegistries.FEATURE, Riichicraft.id(id), new WhiteHillsFeature(shape));
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var ground = context.origin().below();
        if (level instanceof net.minecraft.server.level.WorldGenRegion
                && WorkshopClearance.near(level,ground).distance(ground.getX(),ground.getZ()) <= 4) return false;
        return shape.place(level, ground, context.random());
    }

    private static boolean soil(WorldGenLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return state.is(TofuBlocks.SILKEN) || state.is(TofuBlocks.GOLDEN);
    }

    private static boolean inside(BlockPos p, int radius) {
        int x = p.getX() & 15, z = p.getZ() & 15;
        return Math.min(Math.min(x, 15-x), Math.min(z, 15-z)) >= radius;
    }

    private static void put(WorldGenLevel level, BlockPos p, Block block) {
        level.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static boolean tree(WorldGenLevel level, BlockPos ground, RandomSource random) {
        boolean planted = level instanceof net.minecraft.server.level.ServerLevel;
        if (!planted && (!soil(level, ground) || !inside(ground, 3))) return false;
        if (planted && !Silkbirch.SAPLING.defaultBlockState().canSurvive(level,ground.above())) return false;
        if (ground.getY()+10 > level.getMaxY()) return false;
        int height = 5 + random.nextInt(3);
        // Check only the trunk and crown. Grass next to a sapling should not block growth.
        for (int y=1; y<height-2; y++) if (!level.isEmptyBlock(ground.above(y))) return false;
        for (var p : BlockPos.betweenClosed(ground.offset(-3,height-2,-3),ground.offset(3,height+1,3)))
            if (!level.isEmptyBlock(p)) return false;
        if (!planted) {
            for (var p : BlockPos.betweenClosed(ground.offset(-2,0,-2), ground.offset(2,0,2)))
                if (level.getBlockState(p).is(Blocks.WATER)) return false;
        }
        for (int y=1; y<=height; y++) put(level, ground.above(y), Silkbirch.LOG);
        for (int y=height-2; y<=height+1; y++) {
            int radius = y == height-1 ? 3 : y <= height ? 2 : 1;
            for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
                if (x == 0 && z == 0 && y <= height) continue;
                if (x*x+z*z > radius*radius+1) continue;
                if (Math.abs(x*z) == radius*radius && random.nextBoolean()) continue;
                int distance = Math.abs(x)+Math.abs(z)+Math.max(0, y-height);
                level.setBlock(ground.offset(x,y,z), Silkbirch.LEAVES.defaultBlockState()
                        .setValue(LeavesBlock.DISTANCE, distance), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }

    private static boolean grove(WorldGenLevel level, BlockPos ground, RandomSource random) {
        int radius = 2 + random.nextInt(3);
        if (!soil(level, ground) || !inside(ground, radius)) return false;
        boolean planted = false;
        for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
            if (x*x + z*z > radius*radius || random.nextInt(4)==0) continue;
            var p = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, ground.offset(x,0,z));
            if (soil(level,p.below()) && level.isEmptyBlock(p)) {
                put(level,p,TofuFarming.WILD);
                planted = true;
            }
        }
        return planted;
    }

    private static boolean corner(WorldGenLevel level, BlockPos ground, RandomSource random) {
        if (!inside(ground,2)) return false;
        boolean rack = random.nextBoolean();
        for (var p : BlockPos.betweenClosed(ground, ground.offset(2,0,0))) {
            if (!soil(level,p) || !level.isEmptyBlock(p.above()) || !level.isEmptyBlock(p.above(2))
                    || !level.isEmptyBlock(p.above(3))) return false;
        }
        if (rack) {
            for (int x : new int[]{0,2}) for (int y=1; y<=2; y++)
                put(level,ground.offset(x,y,0),Blocks.SPRUCE_FENCE);
            for (int x=0; x<=2; x++) put(level,ground.offset(x,3,0),Blocks.SPRUCE_SLAB);
            put(level,ground.offset(1,1,0),Blocks.HAY_BLOCK);
        } else {
            put(level,ground.above(),TofuBlocks.CUT);
            put(level,ground.above(2),Blocks.LANTERN);
            put(level,ground.above(3),TofuBlocks.SLAB);
            for (int x=1; x<=2; x++) put(level,ground.offset(x,1,0),TofuBlocks.SLAB);
        }
        return true;
    }
}
