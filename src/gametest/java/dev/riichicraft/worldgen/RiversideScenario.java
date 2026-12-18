package dev.riichicraft.worldgen;

import dev.riichicraft.Riichicraft;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class RiversideScenario {
    record Site(BlockPos hub, Direction inland) {
        BlockPos at(int x,int y,int z) {
            return hub.relative(inland,x-3).relative(inland.getClockWise(),z-7).above(y-4);
        }
        RiceDrive mill(ServerLevel level) {
            return (RiceDrive)level.getBlockEntity(at(4,4,7));
        }
        void check(ServerLevel level) {
            var wheel = (RiceDrive)level.getBlockEntity(hub);
            require(wheel != null && wheel.speed()!=0,"Stopped wheel "+this);
            require(wheel.getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS)==inland.getAxis(),"Axle");
            require(level.getBlockState(at(10,5,10)).is(TofuStation.POT),"Missing pot");
            for (int z=0;z<=7;z++) for(int y=4;y<=5;y++)
                require(level.isEmptyBlock(at(8,y,z)),"Doorway "+at(8,y,z));
            for(int x=4;x<=8;x++) for(int y=4;y<=5;y++)
                require(level.isEmptyBlock(at(x,y,6)),"Mill access "+at(x,y,6));
            require(level.getFluidState(at(3,3,6)).isSource() && level.getBlockState(at(3,3,7)).is(Blocks.WATER)
                    && !level.getFluidState(at(3,3,7)).isSource(),"Intake");
            for (int x=0;x>=-5;x--) require(level.getFluidState(at(x,2,10)).isSource(),"Outfall "+at(x,2,10)+" "+level.getBlockState(at(x,2,10)));
        }
    }

    private static Site find(ServerLevel level,BlockPos start) {
        var tag = TagKey.create(Registries.STRUCTURE,Riichicraft.id("riverside_mill"));
        var pos = level.findNearestMapStructure(tag,start,96,false);
        require(pos!=null,"No riverside mill "+start);
        System.out.println("Riverside located "+pos);
        for(var p : BlockPos.betweenClosed(pos.offset(-16,level.getSeaLevel()+1-pos.getY(),-16),
                pos.offset(16,level.getSeaLevel()+1-pos.getY(),16))) {
            if (!level.getBlockState(p).is(RiceMachine.WHEEL)) continue;
            for(var d : Direction.Plane.HORIZONTAL)
                if (level.getBlockState(p.relative(d)).is(RiceMachine.MILL)) return new Site(p.immutable(),d);
        }
        throw new AssertionError("No mill at "+pos);
    }

    static void run(ClientGameTestContext context,Path root) throws IOException {
        for(String seed : new String[]{"42","20261020"}) test(context,root,seed);
    }

    private static void test(ClientGameTestContext context,Path root,String seed) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context,root,"riichicraft-riverside-"+seed);
        settings.setProperty("generate-structures","true");
        Site site;
        try(var server = context.worldBuilder().adjustSettings(ui -> {
            ui.setSeed(seed);
            ui.setGenerateStructures(true);
        }).createServer(settings); var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            site = server.computeOnServer(s -> find(s.getLevel(TerrainTestDimension.LEVEL),BlockPos.ZERO));
            System.out.println("Riverside "+seed+" "+site);
            WorkshopClientScenario.shot(context,server,connection,site.at(-7,6,-5),site.at(7,6,6),seed+"-quay");
            server.runOnServer(s -> site.check(s.getLevel(TerrainTestDimension.LEVEL)));
            WorkshopClientScenario.shot(context,server,connection,site.at(-4,5,11),site.at(4,5,7),seed+"-wheel");
            WorkshopClientScenario.shot(context,server,connection,site.at(10,5,8),site.at(5,5,6),seed+"-inside");
            WorkshopClientScenario.shot(context,server,connection,site.at(-6,21,-1),site.at(7,4,7),seed+"-river");
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> SoyStationGameTests.use(connection.getServerPlayer(),site.at(4,4,7),
                    new ItemStack(RiceFarming.GRAIN)));
            context.waitTicks(32);
            server.runOnServer(s -> require(site.mill(s.getLevel(TerrainTestDimension.LEVEL)).work()>0,"Grinding"));
            server.runCommand("save-all flush");
        }
        try(var server = new TestDedicatedServerContextImpl(context,DedicatedServerImplUtil.start(context,settings));
                var connection = server.connect()) {
            connection.waitForChunksRender();
            context.waitTicks(335);
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                site.check(level);
                require(site.mill(level).white()==1,"Finished after restart");
            });
            System.out.println("Riverside passed "+seed);
        }
        context.waitFor(c -> c.level==null && c.player==null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }
}
