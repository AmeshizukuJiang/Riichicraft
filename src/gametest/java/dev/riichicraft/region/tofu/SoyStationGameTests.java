package dev.riichicraft.region.tofu;

import dev.riichicraft.test.ConnectedTestPlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class SoyStationGameTests {
    public static void use(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var level = player.level();
        var state = level.getBlockState(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        if (stack.isEmpty()) state.useWithoutItem(level, player, hit);
        else state.useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
    }

    private static void advance(ServerLevel level, BlockPos pos, int ticks) {
        var batch = (SoyBatch)level.getBlockEntity(pos);
        for (int i = 0; i < ticks; i++) SoyBatch.tick(level, pos, batch.getBlockState(), batch);
    }

    @GameTest
    public void refundsOnBreak(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        try (var one = new ConnectedTestPlayer(level.getServer(), level, pos, "Refund")) {
            var player = one.player();
            player.setGameMode(GameType.SURVIVAL);
            level.setBlockAndUpdate(pos, SoyStation.TUB.defaultBlockState());
            use(player, pos, new ItemStack(Items.WATER_BUCKET));
            use(player, pos, new ItemStack(TofuFarming.SEED, 4));
            advance(level, pos, 300);
            level.destroyBlock(pos, true);
            level.setBlockAndUpdate(pos, SoyStation.MILL.defaultBlockState());
            use(player, pos, new ItemStack(SoyStation.SOAKED));
            use(player, pos, ItemStack.EMPTY);
            advance(level, pos, 3);
            level.destroyBlock(pos, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.9))
                    .stream().map(ItemEntity::getItem).toList();
            h.assertTrue(drops.stream().filter(i -> i.is(TofuFarming.SEED)).mapToInt(ItemStack::getCount).sum() == 4,
                    "Half soaked beans return as dry beans");
            h.assertTrue(drops.stream().filter(i -> i.is(SoyStation.SOAKED)).mapToInt(ItemStack::getCount).sum() == 1,
                    "Incomplete grinding returns exactly one batch");
            h.assertTrue(drops.stream().noneMatch(i -> i.is(Items.WATER_BUCKET) || i.is(SoyStation.OKARA)),
                    "No water or premature residue on removal");
        }
        h.succeed();
    }

    @GameTest
    public void millingAndMoving(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        var tub = pos.north();
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(tub, SoyStation.TUB.defaultBlockState());
        level.setBlockAndUpdate(pos, SoyStation.MILL.defaultBlockState());
        try (var one = new ConnectedTestPlayer(level.getServer(), level, pos, "MillA");
             var two = new ConnectedTestPlayer(level.getServer(), level, pos, "MillB")) {
            var a = one.player();
            var b = two.player();
            a.setGameMode(GameType.SURVIVAL);
            b.setGameMode(GameType.SURVIVAL);
            var dry = new ItemStack(TofuFarming.SEED, 6);
            use(a, tub, dry);
            h.assertTrue(dry.getCount() == 2, "One batch takes four beans");
            advance(level, tub, 600);
            var soak = (SoyBatch)level.getBlockEntity(tub);
            h.assertTrue(soak.progress() == 0, "No soaking without water");
            use(a, tub, new ItemStack(Items.WATER_BUCKET));
            h.assertTrue(a.getMainHandItem().is(Items.BUCKET), "Water returns bucket");
            advance(level, tub, 599);
            use(a, tub, ItemStack.EMPTY);
            h.assertTrue(soak.beans() == 4, "Not ready on tick 599");
            advance(level, tub, 1);
            use(a, tub, ItemStack.EMPTY);
            h.assertTrue(a.getInventory().countItem(SoyStation.SOAKED) == 1 && !soak.hasWater(), "Ready on tick 600");
            use(a, pos, new ItemStack(SoyStation.SOAKED));
            var batch = (SoyBatch)level.getBlockEntity(pos);
            use(a, pos, ItemStack.EMPTY);
            advance(level, pos, 2);
            use(b, pos, ItemStack.EMPTY);
            advance(level, pos, 20);
            h.assertTrue(batch.progress() == 4, "No overlapping or queued pulses");
            for (int i = 0; i < 24; i++) {
                use(b, pos, ItemStack.EMPTY);
                advance(level, pos, 4);
            }
            h.assertTrue(batch.hasOkara() && level.getBlockState(pos).getValue(SoyStation.MILK), "Second player finishes");
            level.destroyBlock(pos, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.9));
            h.assertTrue(drops.stream().filter(e -> e.getItem().is(SoyStation.OKARA)).count() == 1, "One residue on removal");
            var mill = drops.stream().filter(e -> e.getItem().is(SoyStation.MILL.asItem())).findFirst().orElseThrow().getItem();
            h.assertTrue(Boolean.TRUE.equals(mill.get(DataComponents.BLOCK_STATE).get(SoyStation.MILK)), "Milk travels with mill");
            b.setItemInHand(InteractionHand.MAIN_HAND, mill.copy());
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
            b.getMainHandItem().useOn(new UseOnContext(b, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(level.getBlockState(pos).getValue(SoyStation.MILK), "Replaced mill retains milk");
            use(b, pos, new ItemStack(Items.BUCKET));
            h.assertTrue(b.getMainHandItem().is(SoyStation.RAW_MILK), "One bucket of milk");
            use(a, pos, new ItemStack(Items.BUCKET));
            h.assertTrue(a.getMainHandItem().is(Items.BUCKET), "Cannot draw twice");
            use(a, pos, ItemStack.EMPTY);
            h.assertTrue(a.getInventory().countItem(SoyStation.OKARA) == 0, "Relocating cannot duplicate residue");
        }
        h.succeed();
    }
}
