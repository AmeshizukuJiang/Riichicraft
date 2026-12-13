package dev.riichicraft.test;

import dev.riichicraft.region.tofu.TofuFarming;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class SoybeanGameTests {
    @GameTest
    public void harvestAndReplant(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var wild = Block.getDrops(TofuFarming.WILD.defaultBlockState(), level, pos, null);
        helper.assertTrue(wild.stream().anyMatch(s -> s.is(TofuFarming.SEED))
                && wild.stream().anyMatch(s -> s.is(TofuFarming.POD)), "Wild harvest supplies seeds and pods");
        var crop = TofuFarming.CROP;
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        helper.assertTrue(!crop.defaultBlockState().canSurvive(level, pos), "Stone is not farmland");
        level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
        helper.assertTrue(crop.defaultBlockState().canSurvive(level, pos), "Farmland supports soy");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var seeds = new ItemStack(TofuFarming.SEED, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(seeds.getCount() == 1 && level.getBlockState(pos).is(crop)
                && crop.getAge(level.getBlockState(pos)) == 0, "Planting consumes exactly one dry bean");
        for (int i = 0; i < 8 && !crop.isMaxAge(level.getBlockState(pos)); i++) {
            crop.growCrops(level, pos, level.getBlockState(pos));
        }
        helper.assertTrue(crop.isMaxAge(level.getBlockState(pos)), "Bone meal growth reaches maturity");
        for (int age = 0; age <= crop.getMaxAge(); age++) {
            var drops = Block.getDrops(crop.getStateForAge(age), level, pos, null);
            int pods = drops.stream().filter(s -> s.is(TofuFarming.POD)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(drops.stream().filter(s -> s.is(TofuFarming.SEED)).mapToInt(ItemStack::getCount).sum() == 1,
                    "Replanting seed at age " + age);
            helper.assertTrue(age == 7 ? pods >= 2 && pods <= 4 : pods == 0, "Pod yield at age " + age);
        }
        var recipes = level.getServer().getRecipeManager();
        var input = CraftingInput.of(1, 1, List.of(new ItemStack(TofuFarming.POD)));
        var beans = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
        helper.assertTrue(beans.is(TofuFarming.GREEN) && beans.getCount() == 2, "Shelling one pod yields two green beans");
        var green = new SingleRecipeInput(beans);
        var dry = recipes.getRecipeFor(RecipeType.SMELTING, green, level).orElseThrow().value().assemble(green);
        helper.assertTrue(dry.is(TofuFarming.SEED) && dry.getCount() == 1 && crop.asItem() == dry.getItem(),
                "Dried bean can plant the same crop");
        helper.succeed();
    }
}
