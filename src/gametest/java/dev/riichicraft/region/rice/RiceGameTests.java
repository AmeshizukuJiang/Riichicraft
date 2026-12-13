package dev.riichicraft.region.rice;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class RiceGameTests {
    @GameTest
    public void nurseryAndPaddy(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var p = h.absolutePos(new BlockPos(2,2,2));
        checkDrops(h,p,RiceFarming.WILD.defaultBlockState(),RiceFarming.GRAIN,1,1);
        for (boolean nursery : new boolean[]{true,false}) {
            CropBlock crop = nursery ? RiceFarming.NURSERY : RiceFarming.RICE;
            var floor = nursery ? Blocks.FARMLAND.defaultBlockState() : RiceFarming.SILT.defaultBlockState();
            var start = crop.getStateForAge(0);
            level.setBlockAndUpdate(p.below(),floor);
            var stack = new ItemStack(nursery ? RiceFarming.GRAIN : RiceFarming.SEEDLING);
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(p.below()).add(0,0.5,0),Direction.UP,p.below(),false);
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(level.getBlockState(p)==start && stack.isEmpty(),"Plant one item with a survival player");
            h.assertTrue(start.canSurvive(level,p),"Correct soil");
            h.assertTrue(!(nursery?RiceFarming.RICE:RiceFarming.NURSERY).defaultBlockState().canSurvive(level,p),"Reject wrong stage");
            checkDrops(h,p,start,nursery?RiceFarming.GRAIN:RiceFarming.SEEDLING,1,1);
            var water = nursery ? p.below() : p.below().east();
            var wet = nursery ? floor.setValue(BlockStateProperties.MOISTURE,7) : Blocks.WATER.defaultBlockState();
            level.setBlockAndUpdate(water,wet);
            h.assertTrue(crop.isValidBonemealTarget(level,p,start),"Irrigated");
            crop.growCrops(level,p,start);
            var paused = level.getBlockState(p);
            h.assertTrue(crop.getAge(paused)>0 && !crop.isMaxAge(paused),"Partial growth");
            level.setBlockAndUpdate(water,nursery?floor:Blocks.DIRT.defaultBlockState());
            crop.growCrops(level,p,paused);
            h.assertTrue(!crop.isValidBonemealTarget(level,p,paused) && level.getBlockState(p)==paused,"Dry plot keeps age");
            level.setBlockAndUpdate(water,wet);
            for (int i=0;i<5 && !crop.isMaxAge(level.getBlockState(p));i++) crop.growCrops(level,p,level.getBlockState(p));
            var ripe = level.getBlockState(p);
            h.assertTrue(crop.isMaxAge(ripe),"Rewatering resumes growth");
            checkDrops(h,p,ripe,nursery?RiceFarming.SEEDLING:RiceFarming.GRAIN,2,nursery?2:4);
            level.removeBlock(p,false);
        }
        h.succeed();
    }

    private static void checkDrops(GameTestHelper h, BlockPos p, BlockState state, Item item, int min, int max) {
        var stacks = Block.getDrops(state,h.getLevel(),p,null);
        h.assertTrue(stacks.size()==1 && stacks.getFirst().is(item)
                && stacks.getFirst().getCount()>=min && stacks.getFirst().getCount()<=max,"Harvest " + state);
    }
}
