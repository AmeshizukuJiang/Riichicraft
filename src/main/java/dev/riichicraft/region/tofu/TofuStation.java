package dev.riichicraft.region.tofu;

import com.mojang.serialization.MapCodec;
import dev.riichicraft.Riichicraft;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TofuStation extends BaseEntityBlock {
    static final BooleanProperty ON_FIREPIT = BooleanProperty.create("on_firepit");
    private static final MapCodec<TofuStation> CODEC = simpleCodec(TofuStation::new);
    private static final VoxelShape POT_SHAPE = Block.box(1, 0, 1, 15, 11, 15);
    private static final VoxelShape PRESS_SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    public static final TofuStation POT = station("soy_pot", SoundType.COPPER);
    public static final TofuStation PRESS = station("tofu_press", SoundType.WOOD);
    public static final BlockEntityType<TofuBatch> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Riichicraft.id("tofu_batch"), FabricBlockEntityTypeBuilder.create(TofuBatch::new, POT, PRESS).build());
    public static final Item STARTER = ingredient("sour_starter", new Item.Properties());
    public static final Item MILK = ingredient("soy_milk_bucket", new Item.Properties().stacksTo(1)
            .food(food(4), Consumables.DEFAULT_DRINK).usingConvertsTo(Items.BUCKET).craftRemainder(Items.BUCKET));
    public static final Item SOFT = ingredient("soft_tofu", new Item.Properties().food(food(3)));
    public static final Item FIRM = ingredient("firm_tofu", new Item.Properties().food(food(4)));

    private static FoodProperties food(int points) {
        return new FoodProperties.Builder().nutrition(points).saturationModifier(0.5F).build();
    }

    private TofuStation(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ON_FIREPIT, false));
    }

    private static TofuStation station(String path, SoundType sound) {
        var id = BlockItemId.create(Riichicraft.id(path), Riichicraft.id(path));
        var block = Registry.register(BuiltInRegistries.BLOCK, id.block(), new TofuStation(BlockBehaviour.Properties.of()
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
            out.accept(POT.asItem());
            out.accept(PRESS.asItem());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> out.accept(STARTER));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(out -> {
            out.accept(MILK);
            out.accept(SOFT);
            out.accept(FIRM);
        });
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ON_FIREPIT);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var floor = context.getLevel().getBlockState(context.getClickedPos().below());
        return defaultBlockState().setValue(ON_FIREPIT, this == POT && floor.getBlock() instanceof CampfireBlock);
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighbour, BlockState adjacent, RandomSource random) {
        if (this == POT && direction == Direction.DOWN)
            return state.setValue(ON_FIREPIT, adjacent.getBlock() instanceof CampfireBlock);
        return super.updateShape(state, level, ticks, pos, direction, neighbour, adjacent, random);
    }

    @Override protected MapCodec<TofuStation> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this == POT ? POT_SHAPE : PRESS_SHAPE;
    }
    @Override public TofuBatch newBlockEntity(BlockPos pos, BlockState state) { return new TofuBatch(pos, state); }
    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE, TofuBatch::tick);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        return interact(level, pos, player);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        return interact(level, pos, player);
    }

    private InteractionResult interact(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TofuBatch batch) batch.use(player);
        return InteractionResult.SUCCESS;
    }
}
