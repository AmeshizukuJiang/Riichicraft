package dev.riichicraft.region.tofu;

import com.mojang.serialization.MapCodec;
import dev.riichicraft.Riichicraft;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SoyStation extends BaseEntityBlock {
    // The mill's item copies only this property through vanilla copy_state loot.
    static final BooleanProperty MILK = BooleanProperty.create("milk");
    private static final MapCodec<SoyStation> CODEC = simpleCodec(SoyStation::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);
    public static final SoyStation TUB = station("soaking_tub", SoundType.WOOD);
    public static final SoyStation MILL = station("stone_mill", SoundType.STONE);
    public static final BlockEntityType<SoyBatch> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Riichicraft.id("soy_batch"), FabricBlockEntityTypeBuilder.create(SoyBatch::new, TUB, MILL).build());
    public static final Item SOAKED = ingredient("soaked_soybeans", new Item.Properties());
    public static final Item OKARA = ingredient("okara", new Item.Properties());
    public static final Item RAW_MILK = ingredient("raw_soy_milk_bucket",
            new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET));

    private SoyStation(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MILK, false));
    }

    private static SoyStation station(String path, SoundType sound) {
        var id = BlockItemId.create(Riichicraft.id(path), Riichicraft.id(path));
        var block = Registry.register(BuiltInRegistries.BLOCK, id.block(), new SoyStation(BlockBehaviour.Properties.of()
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
            out.accept(TUB.asItem());
            out.accept(MILL.asItem());
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
            out.accept(SOAKED);
            out.accept(OKARA);
            out.accept(RAW_MILK);
        });
    }

    @Override protected MapCodec<SoyStation> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MILK);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
    @Override public SoyBatch newBlockEntity(BlockPos pos, BlockState state) { return new SoyBatch(pos, state); }
    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE, SoyBatch::tick);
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
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SoyBatch batch) batch.use(player);
        return InteractionResult.SUCCESS;
    }
}
