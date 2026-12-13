package dev.riichicraft.region.tofu;

import dev.riichicraft.Riichicraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.references.BlockItemId;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;

public final class Silkbirch {
    private static final List<Item> ITEMS = new ArrayList<>();
    public static final Block LOG = add("log", Blocks.BIRCH_LOG, RotatedPillarBlock::new);
    public static final Block LEAVES = add("leaves", Blocks.BIRCH_LEAVES, p -> new TintedParticleLeavesBlock(0.01F,p));
    private static final TreeGrower GROWER = new TreeGrower("riichicraft:silkbirch", Optional.empty(),
            Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Riichicraft.id("pale_tree"))), Optional.empty());
    public static final Block SAPLING = add("sapling", Blocks.BIRCH_SAPLING, p -> new SaplingBlock(GROWER,p) {
        @Override protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
            return floor.is(TofuBlocks.SILKEN) || floor.is(TofuBlocks.GOLDEN) || super.mayPlaceOn(floor,level,pos);
        }
    });

    private Silkbirch() {}

    public static void initialize() {
        var wood = add("wood", Blocks.BIRCH_WOOD, RotatedPillarBlock::new);
        StrippableBlockRegistry.register(LOG, add("stripped_log", Blocks.STRIPPED_BIRCH_LOG, RotatedPillarBlock::new));
        StrippableBlockRegistry.register(wood, add("stripped_wood", Blocks.STRIPPED_BIRCH_WOOD, RotatedPillarBlock::new));
        var planks = add("planks", Blocks.BIRCH_PLANKS, Block::new);
        add("stairs", Blocks.BIRCH_STAIRS, p -> new StairBlock(planks.defaultBlockState(), p));
        add("slab", Blocks.BIRCH_SLAB, SlabBlock::new);
        add("fence", Blocks.BIRCH_FENCE, FenceBlock::new);
        add("fence_gate", Blocks.BIRCH_FENCE_GATE, p -> new FenceGateBlock(WoodType.BIRCH,p));
        add("button", Blocks.BIRCH_BUTTON, p -> new ButtonBlock(BlockSetType.BIRCH,30,p));
        add("pressure_plate", Blocks.BIRCH_PRESSURE_PLATE, p -> new PressurePlateBlock(BlockSetType.BIRCH,p));
        add("trapdoor", Blocks.BIRCH_TRAPDOOR, p -> new TrapDoorBlock(BlockSetType.BIRCH,p));
        add("door", Blocks.BIRCH_DOOR, p -> new DoorBlock(BlockSetType.BIRCH,p));
        BlockEntityTypes.SHELF.addValidBlock(add("shelf", Blocks.BIRCH_SHELF, ShelfBlock::new));
        sign(false);
        sign(true);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS)
                .register(output -> ITEMS.forEach(output::accept));
    }

    private static BlockItemId id(String suffix) {
        var name = Riichicraft.id("silkbirch_" + suffix);
        return BlockItemId.create(name,name);
    }

    private static Block register(BlockItemId id, Block base, Function<BlockBehaviour.Properties,Block> factory) {
        return Registry.register(BuiltInRegistries.BLOCK, id.block(),
                factory.apply(BlockBehaviour.Properties.ofFullCopy(base).setId(id.block())));
    }

    private static Block add(String suffix, Block base, Function<BlockBehaviour.Properties,Block> factory) {
        var id = id(suffix);
        var block = register(id,base,factory);
        var props = new Item.Properties().setId(id.item()).useBlockDescriptionPrefix();
        ITEMS.add(Registry.register(BuiltInRegistries.ITEM,id.item(),
                base == Blocks.BIRCH_DOOR ? new DoubleHighBlockItem(block,props) : new BlockItem(block,props)));
        var fire = FlammableBlockRegistry.getDefaultInstance();
        if (base == Blocks.BIRCH_LEAVES) fire.add(block,30,60);
        else if (block instanceof RotatedPillarBlock) fire.add(block,5,5);
        else if (!(block instanceof SaplingBlock)) fire.add(block,5,20);
        return block;
    }

    private static void sign(boolean hanging) {
        var id = id(hanging ? "hanging_sign" : "sign");
        var wallId = id(hanging ? "wall_hanging_sign" : "wall_sign");
        var main = hanging
                ? register(id,Blocks.BIRCH_HANGING_SIGN,p -> new CeilingHangingSignBlock(WoodType.BIRCH,p))
                : register(id,Blocks.BIRCH_SIGN,p -> new StandingSignBlock(WoodType.BIRCH,p));
        var wall = hanging
                ? register(wallId,Blocks.BIRCH_WALL_HANGING_SIGN,p -> new WallHangingSignBlock(WoodType.BIRCH,p))
                : register(wallId,Blocks.BIRCH_WALL_SIGN,p -> new WallSignBlock(WoodType.BIRCH,p));
        var type = hanging ? BlockEntityTypes.HANGING_SIGN : BlockEntityTypes.SIGN;
        type.addValidBlock(main);
        type.addValidBlock(wall);
        var props = new Item.Properties().setId(id.item()).useBlockDescriptionPrefix().stacksTo(16);
        ITEMS.add(Registry.register(BuiltInRegistries.ITEM,id.item(), hanging
                ? new HangingSignItem(main,wall,props) : new SignItem(main,wall,props)));
    }
}
