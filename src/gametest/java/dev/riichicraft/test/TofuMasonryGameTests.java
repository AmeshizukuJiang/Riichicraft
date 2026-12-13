package dev.riichicraft.test;

import dev.riichicraft.region.tofu.TofuBlocks;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

public final class TofuMasonryGameTests {
    @GameTest
    public void tofuMasonry(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        for (Block rock : new Block[]{TofuBlocks.SILKEN, TofuBlocks.GOLDEN, TofuBlocks.LAYERED, TofuBlocks.DENSE}) {
            var input = CraftingInput.of(2, 2, Collections.nCopies(4, new ItemStack(rock)));
            var output = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input);
            helper.assertTrue(output.is(TofuBlocks.BRICKS.asItem()) && output.getCount() == 4, "Rock to bricks");
        }
        var brick = new SingleRecipeInput(new ItemStack(TofuBlocks.BRICKS));
        var yields = new HashMap<net.minecraft.world.item.Item, Integer>();
        for (var holder : recipes.getRecipes()) {
            if (holder.value() instanceof StonecutterRecipe recipe && recipe.matches(brick, level)) {
                var result = recipe.assemble(brick);
                yields.merge(result.getItem(), result.getCount(), Integer::sum);
            }
        }
        helper.assertTrue(yields.equals(Map.of(TofuBlocks.SLAB.asItem(), 2, TofuBlocks.STAIRS.asItem(), 1,
                TofuBlocks.CUT.asItem(), 1)), "Stonecutter should offer three distinct cuts without duplicate yields");
        for (var type : SlabType.values()) {
            var state = TofuBlocks.SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
            helper.assertTrue(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state)
                    && !new ItemStack(Items.WOODEN_AXE).isCorrectToolForDrops(state), "Pickaxe mining tag");
            var drops = Block.getDrops(state, level, helper.absolutePos(net.minecraft.core.BlockPos.ZERO), null);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(TofuBlocks.SLAB.asItem())
                    && drops.getFirst().getCount() == (type == SlabType.DOUBLE ? 2 : 1), "Slab drop count");
        }
        helper.succeed();
    }
}
