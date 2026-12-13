package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public final class TofuFarming {
    public static final Block WILD = herb("wild_soybean");
    public static final Block FLOWER = herb("silk_blossom");
    public static final Block GRASS = herb("ivory_grass");
    public static final CropBlock CROP = crop();
    public static final Item SEED = plantItem("dry_soybean", CROP);
    public static final Item POD = ingredient("soybean_pod", new Item.Properties());
    public static final Item GREEN = ingredient("green_soybean", new Item.Properties().food(
            new FoodProperties.Builder().nutrition(1).saturationModifier(0.3F).build()));

    private TofuFarming() {}

    private static BlockBehaviour.Properties plantProperties(ResourceKey<Block> key) {
        return BlockBehaviour.Properties.of().setId(key).noCollision().noOcclusion().instabreak()
                .pushReaction(PushReaction.DESTROY);
    }

    private static Block herb(String path) {
        var key = ResourceKey.create(Registries.BLOCK, Riichicraft.id(path));
        return Registry.register(BuiltInRegistries.BLOCK, key, new BushBlock(plantProperties(key).sound(SoundType.GRASS)) {
            @Override
            protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
                return floor.is(TofuBlocks.SILKEN) || floor.is(TofuBlocks.GOLDEN) || super.mayPlaceOn(floor, level, pos);
            }
        });
    }

    private static CropBlock crop() {
        var key = ResourceKey.create(Registries.BLOCK, Riichicraft.id("soybean_crop"));
        return Registry.register(BuiltInRegistries.BLOCK, key,
                new CropBlock(plantProperties(key).sound(SoundType.CROP).randomTicks()) {
                    @Override
                    protected ItemLike getBaseSeedId() {
                        return SEED;
                    }
                });
    }

    private static Item plantItem(String path, Block block) {
        var key = ResourceKey.create(Registries.ITEM, Riichicraft.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key)));
    }

    private static Item ingredient(String path, Item.Properties properties) {
        var key = ResourceKey.create(Registries.ITEM, Riichicraft.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
    }

    public static void initialize() {
        Item flower = plantItem("silk_blossom", FLOWER);
        Item grass = plantItem("ivory_grass", GRASS);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
            output.accept(flower);
            output.accept(grass);
            output.accept(SEED);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> output.accept(POD));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output -> output.accept(GREEN));
    }
}
