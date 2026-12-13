package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.references.BlockItemId;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Mineral building materials of the White Hills. */
public final class TofuBlocks {
    public static final Block SILKEN = register("silken_tofustone", 0.7F, Block::new);
    public static final Block GOLDEN = register("golden_tofustone", 0.7F, Block::new);
    public static final Block LAYERED = register("layered_tofustone", 1.4F, Block::new);
    public static final Block DENSE = register("dense_tofustone", 2.4F, Block::new);
    public static final Block BRICKS = register("tofu_bricks", 1.8F, Block::new);
    public static final Block CUT = register("cut_tofu_bricks", 1.8F, Block::new);
    public static final Block SLAB = register("tofu_brick_slab", 1.8F, SlabBlock::new);
    public static final Block STAIRS = register("tofu_brick_stairs", 1.8F,
            properties -> new StairBlock(BRICKS.defaultBlockState(), properties));

    private TofuBlocks() {}

    private static Block register(String path, float hardness, Function<BlockBehaviour.Properties, Block> factory) {
        var id = BlockItemId.create(Riichicraft.id(path), Riichicraft.id(path));
        var properties = BlockBehaviour.Properties.of().setId(id.block()).mapColor(MapColor.QUARTZ)
                .strength(hardness, 6.0F).requiresCorrectToolForDrops();
        Block block = Registry.register(BuiltInRegistries.BLOCK, id.block(), factory.apply(properties));
        Registry.register(BuiltInRegistries.ITEM, id.item(), new BlockItem(block,
                new Item.Properties().useBlockDescriptionPrefix().setId(id.item())));
        return block;
    }

    public static void initialize() {
        var materials = List.of(SILKEN, GOLDEN, LAYERED, DENSE, BRICKS, CUT, SLAB, STAIRS);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS)
                .register(output -> materials.forEach(block -> output.accept(block.asItem())));
    }
}
