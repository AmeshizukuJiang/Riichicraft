package dev.riichicraft.region.rice;

import com.mojang.serialization.MapCodec;
import dev.riichicraft.Riichicraft;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/** Anchor a single rigid vanilla piece on the dry side of an actual shoreline. */
final class RiversideMill extends Structure {
    private static final MapCodec<RiversideMill> CODEC = simpleCodec(RiversideMill::new);
    private static final StructureType<RiversideMill> TYPE = () -> CODEC;

    static void initialize() {
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE,Riichicraft.id("riverside_mill"),TYPE);
    }

    private RiversideMill(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return TYPE; }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int sea = context.chunkGenerator().getSeaLevel();
        var center = new BlockPos(context.chunkPos().getMinBlockX()+7,sea,context.chunkPos().getMinBlockZ()+7);
        var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(center.getX()),QuartPos.fromBlock(sea),
                QuartPos.fromBlock(center.getZ()),context.randomState().sampler());
        if (!context.validBiome().test(biome)) return Optional.empty();
        int height = ground(context,center);
        if (height < sea-1 || height > sea+2) return Optional.empty();

        // Template centre (7,3,7). Negative X faces water, negative Z is the entrance.
        Rotation best = null;
        int score = Integer.MIN_VALUE;
        for (var rotation : Rotation.values()) {
            int outlet = ground(context,center.offset(new BlockPos(-7,0,3).rotate(rotation)));
            if (outlet >= sea-1 || !openWater(context,center,rotation,sea)) continue;
            int back = ground(context,center.offset(new BlockPos(5,0,0).rotate(rotation)));
            if (back < sea || back > sea+2) continue;
            int door = ground(context,center.offset(new BlockPos(1,0,-7).rotate(rotation)));
            if (door < sea-1 || door > sea+1) continue;
            int bank = ground(context,center.offset(new BlockPos(-6,0,-3).rotate(rotation)));
            int quality = (bank < sea-1 ? 3 : 0) - Math.abs(door-sea) - (back-sea);
            if (quality > score) {
                score = quality;
                best = rotation;
            }
        }
        if (best == null) return Optional.empty();
        var rotation = best;
        var origin = center.offset(new BlockPos(-7,-3,-7).rotate(rotation));
        return Optional.of(new GenerationStub(center,builder -> {
            var manager = context.structureTemplateManager();
            var piece = StructurePoolElement.single("riichicraft:rice/riverside_mill")
                    .apply(StructureTemplatePool.Projection.RIGID);
            builder.addPiece(new PoolElementStructurePiece(manager,piece,origin,1,rotation,
                    piece.getBoundingBox(manager,origin,rotation),LiquidSettings.IGNORE_WATERLOGGING));
        }));
    }

    // The top water block is at sea-1, so even a bed at sea-1 is dry.
    // The template ends at -7. Reject a puddle cut off from the shore by a dry strip.
    private static boolean openWater(GenerationContext context, BlockPos center, Rotation rotation, int sea) {
        for (int x=-8;x>=-12;x--)
            if (ground(context,center.offset(new BlockPos(x,0,3).rotate(rotation))) >= sea-1) return false;
        return ground(context,center.offset(new BlockPos(-8,0,-2).rotate(rotation))) < sea-1;
    }

    private static int ground(GenerationContext context, BlockPos p) {
        return context.chunkGenerator().getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(),context.randomState()) - 1;
    }
}
