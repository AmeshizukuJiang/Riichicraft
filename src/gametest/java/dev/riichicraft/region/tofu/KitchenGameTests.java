package dev.riichicraft.region.tofu;

import dev.riichicraft.test.ConnectedTestPlayer;
import java.util.List;
import dev.riichicraft.region.rice.RiceMachine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static dev.riichicraft.region.tofu.SoyStationGameTests.use;
import static dev.riichicraft.region.tofu.TofuBatch.Stage.*;

public final class KitchenGameTests {
    private static TofuBatch advance(ServerLevel level, BlockPos pos, int ticks) {
        var batch = (TofuBatch) level.getBlockEntity(pos);
        for (int i = 0; i < ticks; i++) TofuBatch.tick(level, pos, batch.getBlockState(), batch);
        return batch;
    }

    @GameTest
    public void cookBothRiceGrades(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1,2,1));
        level.setBlockAndUpdate(pos,TofuStation.POT.defaultBlockState());
        try (var cook = new ConnectedTestPlayer(level.getServer(),level,pos,"RiceCook")) {
            var player = cook.player();
            player.setGameMode(GameType.SURVIVAL);
            for (var rice : List.of(RiceMachine.BROWN,RiceMachine.WHITE)) {
                level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
                use(player,pos,new ItemStack(rice));
                use(player,pos,new ItemStack(Items.WATER_BUCKET));
                h.assertTrue(player.getMainHandItem().is(Items.BUCKET),"Water bucket returned");
                h.assertTrue(advance(level,pos,500).elapsed()==0,"No heat");
                level.setBlockAndUpdate(pos.below(),Blocks.CAMPFIRE.defaultBlockState());
                h.assertTrue(advance(level,pos,399).stage()==STEAMING,"Not ready yet");
                h.assertTrue(advance(level,pos,1).stage()==RICE,"Cooked");
                use(player,pos,ItemStack.EMPTY);
                h.assertTrue(player.getInventory().contains(new ItemStack(RiceMachine.RICE)),"Collect cooked rice");
            }
            var input = CraftingInput.of(2,1,List.of(new ItemStack(RiceMachine.RICE),new ItemStack(RiceMachine.RICE)));
            var result = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,level)
                    .orElseThrow().value().assemble(input);
            h.assertTrue(result.is(RiceMachine.BALL),"Two servings make a rice ball");
        }
        h.succeed();
    }

    @GameTest
    public void cookingAndRelocation(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        var input = CraftingInput.of(1, 1, List.of(new ItemStack(Items.SWEET_BERRIES)));
        var starter = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input);
        h.assertTrue(starter.is(TofuStation.STARTER) && starter.getCount() == 1, "Berry yields one starter");
        try (var one = new ConnectedTestPlayer(level.getServer(), level, pos, "Cook")) {
            var player = one.player();
            player.setGameMode(GameType.SURVIVAL);
            level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
            level.setBlockAndUpdate(pos, TofuStation.POT.defaultBlockState());
            use(player, pos, new ItemStack(SoyStation.RAW_MILK));
            h.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Return empty bucket on pouring");
            advance(level, pos, 175);
            level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            h.assertTrue(advance(level, pos, 500).elapsed() == 175, "Cold pot must pause");
            use(player, pos, starter);
            h.assertTrue(starter.getCount() == 1, "Raw milk cannot be set");
            level.destroyBlock(pos, true);
            var drop = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.9)).stream()
                    .filter(e -> e.getItem().is(TofuStation.POT.asItem())).findFirst().orElseThrow();
            player.setItemInHand(InteractionHand.MAIN_HAND, drop.getItem().copy());
            drop.discard();
            level.setBlockAndUpdate(pos.below(), Blocks.SOUL_CAMPFIRE.defaultBlockState());
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(level.getBlockState(pos).getValue(TofuStation.ON_FIREPIT), "Pot feet over campfire");
            var batch = advance(level, pos, 224);
            h.assertTrue(batch.stage() == HEATING && batch.elapsed() == 399, "Pot item restores exact heat");
            advance(level, pos, 500);
            h.assertTrue(batch.stage() == COOKED, "Cooked milk does not burn");
            use(player, pos, new ItemStack(Items.BUCKET));
            var milk = player.getMainHandItem();
            h.assertTrue(milk.is(TofuStation.MILK) && batch.stage() == EMPTY, "Collect cooked milk");
            var bucket = milk.copy().finishUsingItem(level, player);
            h.assertTrue(bucket.is(Items.BUCKET), "Drinking returns bucket");
            use(player, pos, milk);
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            h.assertTrue(!level.getBlockState(pos).getValue(TofuStation.ON_FIREPIT), "No feet inside stone");
            use(player, pos, starter);
            h.assertTrue(starter.isEmpty() && advance(level, pos, 199).stage() == SETTING, "Setting takes 200 ticks");
            advance(level, pos, 1);
            use(player, pos, ItemStack.EMPTY);
            h.assertTrue(player.getInventory().countItem(TofuStation.SOFT) == 2 && batch.stage() == EMPTY,
                    "Exactly two portions without further heat");
        }
        h.succeed();
    }

    @GameTest
    public void pressHandoff(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        try (var one = new ConnectedTestPlayer(level.getServer(), level, pos, "PressA");
             var two = new ConnectedTestPlayer(level.getServer(), level, pos, "PressB")) {
            var a = one.player();
            var b = two.player();
            a.setGameMode(GameType.SURVIVAL);
            b.setGameMode(GameType.SURVIVAL);
            for (int rounds : new int[]{5, 25}) {
                level.setBlockAndUpdate(pos, TofuStation.PRESS.defaultBlockState());
                use(a, pos, new ItemStack(TofuStation.SOFT));
                use(a, pos, ItemStack.EMPTY);
                advance(level, pos, 2);
                use(b, pos, ItemStack.EMPTY);
                var batch = advance(level, pos, 40);
                h.assertTrue(batch.elapsed() == 4, "No stacking or idle progress");
                for (int i = 1; i < rounds; i++) {
                    use(b, pos, ItemStack.EMPTY);
                    advance(level, pos, 4);
                }
                h.assertTrue(batch.stage() == (rounds == 25 ? FIRM : PRESSING), "Press timing");
                level.destroyBlock(pos, true);
            }
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.9)).stream()
                    .map(ItemEntity::getItem).toList();
            for (var item : List.of(TofuStation.SOFT, TofuStation.FIRM))
                h.assertTrue(drops.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum() == 1,
                        "Removal refunds each input or output exactly once");
        }
        h.succeed();
    }
}
