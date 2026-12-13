package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import java.util.ArrayList;
import java.util.List;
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
        register("silk_spring", WhiteHillsFeature::spring);
        register("layered_bluff", WhiteHillsFeature::bluff);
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
        return soil(level, ground) && shape.place(level, ground, context.random());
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

    // Check the entire footprint before writing. Never cut a foundation or leave a leaking edge.
    private static boolean spring(WorldGenLevel level, BlockPos ground, RandomSource random) {
        if (!inside(ground, 5)) return false;
        var pool = new ArrayList<BlockPos>();
        int radiusSquared = 3 + random.nextInt(4);
        int tail = 2 + random.nextInt(3);
        int bend = random.nextBoolean() ? 1 : -1;
        boolean rotate = random.nextBoolean();
        for (int x = -3; x <= 4; x++) for (int z = -2; z <= 2; z++) {
            if ((x+1)*(x+1) + z*z > radiusSquared && !(x >= 1 && x <= tail && z == (x < 3 ? 0 : bend))
                    && !(x == 2 && z == bend)) continue;
            var p = ground.offset(rotate ? z : x, 0, rotate ? x : z);
            if (!level.isEmptyBlock(p.above()) || !soil(level,p) || !level.getBlockState(p.below()).is(TofuBlocks.LAYERED)) return false;
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var bank = p.relative(side);
                if (!soil(level,bank) && !level.getBlockState(bank).is(TofuBlocks.LAYERED)) return false;
            }
            pool.add(p);
        }
        for (var p : pool) put(level,p,Blocks.WATER);
        return true;
    }

    // Rounded ledges taper toward one end. Exposed bands follow a common horizontal datum.
    private static boolean bluff(WorldGenLevel level, BlockPos ground, RandomSource random) {
        if (!inside(ground, 5)) return false;
        boolean rotate = random.nextBoolean();
        int height = 5 + random.nextInt(3);
        int skew = random.nextInt(5) - 2;
        int extent = 18 + random.nextInt(9);
        List<BlockPos> rock = new ArrayList<>();
        for (int x = -5; x <= 5; x++) for (int z = -3; z <= 3; z++) {
            int d = x*x + 3*z*z + skew*x*z;
            if (d > extent) continue;
            var base = ground.offset(rotate ? z : x, 0, rotate ? x : z);
            var floor = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, base).below();
            if (!soil(level,floor) || Math.abs(floor.getY()-ground.getY()) > 2) return false;
            int top = ground.getY() + height - d / 8 - (x > 1 ? 1 : 0);
            for (int y = floor.getY()+1; y <= top; y++) rock.add(base.atY(y));
        }
        for (var p : rock) put(level,p, (p.getY() & 3) == 0 ? TofuBlocks.DENSE : TofuBlocks.LAYERED);
        return !rock.isEmpty();
    }

    private static boolean tree(WorldGenLevel level, BlockPos ground, RandomSource random) {
        if (!inside(ground, 2)) return false;
        int height = 4 + random.nextInt(3);
        for (var p : BlockPos.betweenClosed(ground.offset(-2,1,-2), ground.offset(2,height+2,2)))
            if (!level.isEmptyBlock(p)) return false;
        for (var p : BlockPos.betweenClosed(ground.offset(-2,0,-2), ground.offset(2,0,2)))
            if (level.getBlockState(p).is(Blocks.WATER)) return false;
        for (int y=1; y<=height; y++) put(level, ground.above(y), Blocks.BIRCH_LOG);
        for (int y=height-2; y<=height+1; y++) {
            int radius = y < height ? 2 : 1;
            for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
                if (x == 0 && z == 0 && y <= height) continue;
                if (Math.abs(x*z) == radius*radius && random.nextBoolean()) continue;
                int distance = Math.abs(x)+Math.abs(z)+Math.max(0, y-height);
                level.setBlock(ground.offset(x,y,z), Blocks.BIRCH_LEAVES.defaultBlockState()
                        .setValue(LeavesBlock.DISTANCE, distance), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }

    private static boolean grove(WorldGenLevel level, BlockPos ground, RandomSource random) {
        int radius = 2 + random.nextInt(3);
        if (!inside(ground, radius)) return false;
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
