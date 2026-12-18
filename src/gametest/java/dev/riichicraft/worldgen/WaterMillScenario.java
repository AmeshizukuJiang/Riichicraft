package dev.riichicraft.worldgen;

import dev.riichicraft.region.rice.RiceDrive;
import dev.riichicraft.region.rice.RiceMachine;
import dev.riichicraft.region.rice.RiceFarming;
import dev.riichicraft.region.tofu.SoyStationGameTests;
import dev.riichicraft.region.tofu.TofuStation;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class WaterMillScenario {
    private static final BlockPos HUB = new BlockPos(-428,73,-20);
    private static final BlockPos MILL = HUB.east();
    private static final BlockPos INLET = HUB.below().north();
    private static final BlockPos POT = MILL.east(2);

    private static RiceDrive mill(ServerLevel level) {
        level.getChunkAt(MILL);
        return (RiceDrive)level.getBlockEntity(MILL);
    }

    static void run(ClientGameTestContext context, Path root) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context,root,"riichicraft-water-mill");
        int paused;
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed("42")).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            WorkshopClientScenario.shot(context,server,connection,HUB.offset(-5,2,4),HUB,"channel");
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(level.getFluidState(INLET).isSource() && !level.getFluidState(HUB.below()).isSource(),
                        "Use the natural spillway");
                for (int z=-1; z<=1; z++) for (int y=0; y<=1; y++)
                    level.setBlockAndUpdate(HUB.offset(0,y,z),Blocks.AIR.defaultBlockState());
                for (int x=1;x<=4;x++) for (int z=-1;z<=1;z++)
                    level.setBlockAndUpdate(HUB.offset(x,-1,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(MILL,RiceMachine.MILL.defaultBlockState());
                var player = connection.getServerPlayer();
                player.setYRot(90);
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RiceMachine.WHEEL));
                var hit = new BlockHitResult(Vec3.atCenterOf(MILL),Direction.WEST,MILL,false);
                var placement = new UseOnContext(player,InteractionHand.MAIN_HAND,hit);
                level.setBlockAndUpdate(HUB.above(),Blocks.STONE.defaultBlockState());
                player.getMainHandItem().useOn(placement);
                require(!level.getBlockState(HUB).is(RiceMachine.WHEEL),"Reject obstructed placement");
                level.setBlockAndUpdate(HUB.above(),Blocks.AIR.defaultBlockState());
                player.getMainHandItem().useOn(placement);
                require(level.getBlockState(HUB).is(RiceMachine.WHEEL)
                        && level.getBlockState(HUB).getValue(BlockStateProperties.HORIZONTAL_AXIS)==Direction.Axis.X,
                        "Wheel item placement across the channel");
                level.setBlockAndUpdate(HUB.above(),Blocks.STONE.defaultBlockState());
                SoyStationGameTests.use(player,MILL,new ItemStack(RiceFarming.GRAIN));
                level.setBlockAndUpdate(POT.below(),Blocks.CAMPFIRE.defaultBlockState());
                level.setBlockAndUpdate(POT,TofuStation.POT.defaultBlockState());
                SoyStationGameTests.use(player,POT,new ItemStack(RiceMachine.BROWN));
                SoyStationGameTests.use(player,POT,new ItemStack(Items.WATER_BUCKET));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            });
            server.runCommand("gamemode spectator @a");
            context.waitTicks(15);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(mill(level).work()==0,"Blocked rim");
                level.setBlockAndUpdate(HUB.above(),Blocks.AIR.defaultBlockState());
            });
            context.waitTicks(32);
            WorkshopClientScenario.shot(context,server,connection,HUB.offset(-4,1,3),HUB,"turning");
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                var wheel = (RiceDrive)level.getBlockEntity(HUB);
                require(wheel.speed()<0 && mill(level).work()>0,"Water mill must turn south "+wheel.speed());
                level.setBlockAndUpdate(INLET,Blocks.CLAY.defaultBlockState());
            });
            context.waitTicks(30);
            paused = server.computeOnServer(s -> mill(s.getLevel(TerrainTestDimension.LEVEL)).work());
            context.waitTicks(15);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(paused>0 && mill(level).work()==paused && mill(level).speed()==0,"Stopped on closure");
            });
            server.runCommand("save-all flush");
        }
        try (var server = new TestDedicatedServerContextImpl(context,DedicatedServerImplUtil.start(context,settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(mill(level).work()==paused,"Water mill reload");
                level.setBlockAndUpdate(INLET,Blocks.WATER.defaultBlockState());
            });
            WorkshopClientScenario.shot(context,server,connection,HUB.offset(4,2,4),MILL,"resumed");
            context.waitTicks(345);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(mill(level).white()==1 && mill(level).grain()==0 && mill(level).brown()==0,
                        "Water mill output");
                level.setBlockAndUpdate(HUB.below(),Blocks.WATER.defaultBlockState());
            });
            context.waitTicks(15);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(level.getFluidState(HUB.below()).isSource() && ((RiceDrive)level.getBlockEntity(HUB)).speed()==0,
                        "Source water cannot drive the wheel");
                level.destroyBlock(HUB,false);
                var player = connection.getServerPlayer();
                player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                SoyStationGameTests.use(player,MILL,new ItemStack(RiceFarming.GRAIN));
            });
            context.waitTicks(30);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                require(mill(level).work()==0 && mill(level).grain()==1,"No power after wheel removal");
            });
            server.runCommand("gamemode spectator @a");
            context.waitTicks(55);
            WorkshopClientScenario.shot(context,server,connection,POT.offset(-1,1,3),POT,"cooked");
            System.out.println("Water mill TCP passed at work "+paused);
        }
        context.waitFor(c -> c.level == null && c.player == null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }
}
