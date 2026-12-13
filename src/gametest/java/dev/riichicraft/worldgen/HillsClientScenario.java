package dev.riichicraft.worldgen;

import dev.riichicraft.region.tofu.TofuBlocks;
import dev.riichicraft.region.tofu.TofuFarming;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class HillsClientScenario {
    static void run(ClientGameTestContext context, Path root) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context, root, "riichicraft-hills-test");
        var sites = new LinkedHashMap<String,BlockPos>();
        var hashes = new LinkedHashMap<BlockPos,String>();
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed("42")).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            for (var center : new BlockPos[]{new BlockPos(-1080,91,-2819), new BlockPos(-887,80,568)}) {
                WorkshopClientScenario.shot(context,server,connection,center.above(24),center,"survey-"+center.getX());
                for (int dx=-3; dx<=3; dx++) {
                    int x = dx;
                    server.runOnServer(s -> {
                        var level = s.getLevel(TerrainTestDimension.LEVEL);
                        for (int z=-3; z<=3; z++) survey(level,center.offset(x*16,0,z*16),sites);
                    });
                    context.waitTick();
                }
                System.out.println("Hills sample " + center + " " + sites);
            }
            require(sites.size()==5, "All five landscape features in reference windows");
            for (var entry : sites.entrySet()) {
                var p = entry.getValue();
                WorkshopClientScenario.shot(context,server,connection,p.offset(4,entry.getKey().equals("spring") ? 12 : 5,7),p,entry.getKey());
                hashes.put(p,server.computeOnServer(s -> hash(s.getLevel(TerrainTestDimension.LEVEL),p)));
            }
            server.runCommand("save-all flush");
        }
        try (var server = new TestDedicatedServerContextImpl(context, DedicatedServerImplUtil.start(context, settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runOnServer(s -> hashes.forEach((p,h) ->
                    require(h.equals(hash(s.getLevel(TerrainTestDimension.LEVEL),p)), "Landscape changed on reload " + p)));
            System.out.println("Hills TCP passed " + hashes.size());
        }
        context.waitFor(c -> c.level == null && c.player == null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }

    private static String hash(ServerLevel level, BlockPos p) {
        return TerrainProbe.measure(level,level.getChunkAt(p)).hash();
    }

    private static void survey(ServerLevel level, BlockPos center, Map<String,BlockPos> sites) {
        var chunk = level.getChunkAt(center);
        var pos = chunk.getPos();
        int beans = 0;
        BlockPos patch = null;
        for (int x=0; x<16; x++) for (int z=0; z<16; z++) {
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
            if (top < level.getSeaLevel()) continue;
            var p = new BlockPos(pos.getMinBlockX()+x,top,pos.getMinBlockZ()+z);
            var state = chunk.getBlockState(p);
            if (state.is(Blocks.WATER)) {
                require(state.getFluidState().isSource(), "Spring water source");
                for (var side : Direction.Plane.HORIZONTAL)
                    require(!level.isEmptyBlock(p.relative(side)), "Open bank");
                sites.putIfAbsent("spring",p);
            }
            if (state.is(Blocks.BIRCH_LEAVES)) sites.putIfAbsent("tree",p.below(3));
            if (state.is(TofuBlocks.DENSE) || state.is(TofuBlocks.LAYERED)) sites.putIfAbsent("bluff",p);
            if (state.is(Blocks.SPRUCE_SLAB) || state.is(TofuBlocks.SLAB)) sites.putIfAbsent("corner",p);
            if (state.is(TofuFarming.WILD)) { beans++; patch = p; }
        }
        if (beans > 22) sites.putIfAbsent("grove",patch);
    }
}
