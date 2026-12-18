package dev.riichicraft.region.rice;

import dev.riichicraft.Riichicraft;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;

/** Nursery and transplanted rice share the vanilla age state, but have distinct soil and irrigation rules. */
public final class RiceFarming {
    public static final Block BANK = soil("golden_bank");
    public static final Block SILT = soil("paddy_silt");
    public static final Block WILD = herb("wild_rice");
    public static final Block SEDGE = herb("river_sedge");
    public static final Block IRIS = herb("water_iris");
    public static final CropBlock NURSERY = crop("rice_nursery", true);
    public static final CropBlock RICE = crop("rice_crop", false);
    public static final Item GRAIN = item("rice_grain", NURSERY);
    public static final Item SEEDLING = item("rice_seedling", RICE);

    private RiceFarming() {}

    public static void initialize() {
        var bank = item("golden_bank", BANK);
        var silt = item("paddy_silt", SILT);
        var sedge = item("river_sedge", SEDGE);
        var iris = item("water_iris", IRIS);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out -> {
            out.accept(bank);
            out.accept(silt);
            out.accept(sedge);
            out.accept(iris);
            out.accept(GRAIN);
            out.accept(SEEDLING);
        });
        RiceChannels.initialize();
        RiceMachine.initialize();
        RiversideMill.initialize();
    }

    private static Block soil(String name) {
        var key = ResourceKey.create(Registries.BLOCK,Riichicraft.id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT)
                .setId(key).sound(SoundType.MUD)));
    }

    private static Item item(String name, Block block) {
        var id = ResourceKey.create(Registries.ITEM,Riichicraft.id(name));
        return Registry.register(BuiltInRegistries.ITEM,id,new BlockItem(block,new Item.Properties().setId(id)));
    }

    private static BlockBehaviour.Properties plant(ResourceKey<Block> key) {
        return BlockBehaviour.Properties.of().setId(key).noCollision().noOcclusion().instabreak()
                .pushReaction(PushReaction.DESTROY).sound(SoundType.CROP);
    }

    private static Block herb(String name) {
        var key = ResourceKey.create(Registries.BLOCK,Riichicraft.id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,new BushBlock(plant(key)) {
            @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
                return state.is(BANK) || state.is(SILT) || state.is(Blocks.MUD) || super.mayPlaceOn(state,level,pos);
            }
        });
    }

    private static CropBlock crop(String name, boolean nursery) {
        var key = ResourceKey.create(Registries.BLOCK,Riichicraft.id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,new CropBlock(plant(key).randomTicks()) {
            @Override protected ItemLike getBaseSeedId() { return nursery ? GRAIN : SEEDLING; }

            @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
                return nursery ? state.is(Blocks.FARMLAND) : state.is(SILT) || state.is(Blocks.MUD);
            }

            private boolean irrigated(LevelReader level, BlockPos pos) {
                var soil = pos.below();
                if (nursery) return level.getBlockState(soil).getValueOrElse(BlockStateProperties.MOISTURE,0) > 0;
                for (var side : Direction.Plane.HORIZONTAL) {
                    var neighbour = soil.relative(side);
                    if (level.hasChunkAt(neighbour) && level.getFluidState(neighbour).is(Fluids.WATER)) return true;
                }
                return false;
            }

            @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
                if (!isMaxAge(state) && level.getRawBrightness(pos,0) >= 9 && irrigated(level,pos)
                        && random.nextInt(nursery ? 2 : 3) == 0)
                    level.setBlock(pos,getStateForAge(getAge(state)+1),Block.UPDATE_CLIENTS);
            }

            @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
                return irrigated(level,pos) && super.isValidBonemealTarget(level,pos,state);
            }

            @Override public void growCrops(Level level, BlockPos pos, BlockState state) {
                if (irrigated(level,pos)) super.growCrops(level,pos,state);
            }
        });
    }
}
