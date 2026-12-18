package dev.riichicraft.region.rice;

import com.mojang.serialization.MapCodec;
import dev.riichicraft.Riichicraft;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.references.BlockItemId;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RiceMachine extends BaseEntityBlock {
    private static final MapCodec<RiceMachine> CODEC = simpleCodec(RiceMachine::new);
    public static final RiceMachine WHEEL = station("water_wheel", SoundType.WOOD);
    public static final RiceMachine MILL = station("rice_mill", SoundType.WOOD);
    public static final BlockEntityType<RiceDrive> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Riichicraft.id("rice_drive"), FabricBlockEntityTypeBuilder.create(RiceDrive::new, WHEEL, MILL).build());
    public static final Item BROWN = ingredient("brown_rice", new Item.Properties());
    public static final Item WHITE = ingredient("white_rice", new Item.Properties());
    public static final Item RICE = ingredient("cooked_rice", new Item.Properties().food(food(4)));
    public static final Item BALL = ingredient("rice_ball", new Item.Properties().food(food(7)));

    private static FoodProperties food(int points) {
        return new FoodProperties.Builder().nutrition(points).saturationModifier(0.5F).build();
    }

    private RiceMachine(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
    }

    private static RiceMachine station(String path, SoundType sound) {
        var id = BlockItemId.create(Riichicraft.id(path), Riichicraft.id(path));
        var block = Registry.register(BuiltInRegistries.BLOCK, id.block(), new RiceMachine(BlockBehaviour.Properties.of()
                .setId(id.block()).strength(2).sound(sound).noOcclusion().pushReaction(PushReaction.BLOCK)));
        Registry.register(BuiltInRegistries.ITEM, id.item(), new BlockItem(block, new Item.Properties()
                .useBlockDescriptionPrefix().setId(id.item())));
        return block;
    }

    private static Item ingredient(String path, Item.Properties properties) {
        var key = ResourceKey.create(Registries.ITEM, Riichicraft.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
    }

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> {
            out.accept(WHEEL.asItem());
            out.accept(MILL.asItem());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
            out.accept(BROWN);
            out.accept(WHITE);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(out -> {
            out.accept(RICE);
            out.accept(BALL);
        });
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_AXIS);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var axis = context.getHorizontalDirection().getAxis();
        if (this == WHEEL && !RiceDrive.clear(context.getLevel(), context.getClickedPos(), axis)) return null;
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        if (rotation != Rotation.CLOCKWISE_90 && rotation != Rotation.COUNTERCLOCKWISE_90) return state;
        return state.cycle(BlockStateProperties.HORIZONTAL_AXIS);
    }

    @Override protected MapCodec<RiceMachine> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (this == MILL) return Block.box(1, 0, 1, 15, 16, 15);
        return state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.Z
                ? Block.box(0, 0, 4, 16, 16, 12) : Block.box(4, 0, 0, 12, 16, 16);
    }
    @Override public RiceDrive newBlockEntity(BlockPos pos, BlockState state) { return new RiceDrive(pos, state); }
    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE, RiceDrive::tick);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (this == WHEEL) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        return interact(level, pos, player);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        return interact(level, pos, player);
    }

    private InteractionResult interact(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RiceDrive batch) batch.use(player);
        return InteractionResult.SUCCESS;
    }
}
