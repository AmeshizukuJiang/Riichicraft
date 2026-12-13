package dev.riichicraft.region.tofu;

import com.mojang.serialization.MapCodec;
import dev.riichicraft.Riichicraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.references.BlockItemId;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WorkshopDetail extends HorizontalDirectionalBlock {
    private static final MapCodec<WorkshopDetail> CODEC = simpleCodec(WorkshopDetail::new);
    private static final VoxelShape PANEL = box(0,0,7,16,16,9);
    private static final VoxelShape SIDE = box(7,0,0,9,16,16);
    private static Block curtain, plaque, basket;

    private WorkshopDetail(Properties p) { super(p); }
    @Override protected MapCodec<WorkshopDetail> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (this == curtain || this == plaque) return state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.X ? SIDE : PANEL;
        return this == basket ? box(1,0,1,15,10,15) : box(0,0,0,16,13,16);
    }

    public static void initialize() {
        curtain = add("indigo_curtain",true);
        plaque = add("soy_emblem",true);
        basket = add("woven_basket",false);
        add("tofu_rack",false);
    }

    private static Block add(String key, boolean soft) {
        var name = Riichicraft.id(key);
        var id = BlockItemId.create(name,name);
        var p = Properties.of().setId(id.block()).noOcclusion().strength(0.6F).sound(SoundType.BAMBOO_WOOD);
        var block = Registry.register(BuiltInRegistries.BLOCK,id.block(),new WorkshopDetail(soft ? p.noCollision() : p));
        var item = Registry.register(BuiltInRegistries.ITEM,id.item(),new BlockItem(block,
                new Item.Properties().setId(id.item()).useBlockDescriptionPrefix()));
        net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(
                net.minecraft.world.item.CreativeModeTabs.BUILDING_BLOCKS).register(output -> output.accept(item));
        return block;
    }
}
