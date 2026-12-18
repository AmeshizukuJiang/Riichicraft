package dev.riichicraft.worldgen;

import dev.riichicraft.region.rice.RiceFarming;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class RiceClientScenario {
    static void run(ClientGameTestContext context, Path root) throws IOException {
        for (String seed : new String[]{"42","20261020"}) runSeed(context,root,seed);
    }

    private static void runSeed(ClientGameTestContext context, Path root, String seed) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context,root,"riichicraft-rice-test-"+seed);
        var hashes = new LinkedHashMap<BlockPos,String>();
        var drops = new LinkedHashMap<BlockPos,Direction>();
        var farm = new BlockPos(0,130,0);
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed(seed)).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            for (String biome : new String[]{"golden_fields","canal_paddies"}) {
                var center = server.computeOnServer(s -> locate(s.getLevel(TerrainTestDimension.LEVEL),biome));
                WorkshopClientScenario.shot(context,server,connection,center.above(47),center,seed+"-"+biome);
                var counts = new Survey();
                for (int dx=-2;dx<=2;dx++) {
                    int column = dx;
                    server.runOnServer(s -> {
                        var level = s.getLevel(TerrainTestDimension.LEVEL);
                        for (int dz=-2;dz<=2;dz++) counts.scan(level,center.offset(column*16,0,dz*16),biome);
                    });
                    context.waitTick();
                }
                System.out.println("Rice survey " + seed + " " + biome + " " + center + " " + counts);
                require(counts.soil>300 && counts.wild>0 && counts.sedge>0 && counts.iris>0 && counts.water>0,"Complete rice habitat");
                drops.putAll(counts.drops);
                if (!counts.drops.isEmpty()) {
                    var site = counts.drops.firstEntry();
                    var lip = site.getKey();
                    var down = site.getValue();
                    hashes.put(lip,server.computeOnServer(s -> hash(s.getLevel(TerrainTestDimension.LEVEL),lip)));
                    WorkshopClientScenario.shot(context,server,connection,
                            lip.relative(down,3).relative(down.getClockWise()).above(),lip,seed+"-"+biome+"-drop");
                    context.waitTicks(60);
                    server.runOnServer(s -> {
                        var level = s.getLevel(TerrainTestDimension.LEVEL);
                        counts.drops.forEach((p,d) -> {
                            require(drop(level,p)==d,"Unstable flow " + p);
                            require(level.getChunkAt(p).getFluidTicks().count()==0,"Pending water ticks " + p);
                        });
                        require(hashes.get(lip).equals(hash(level,lip)),"Water changed after settling");
                    });
                    // Remove and restore the actual source with neighbour updates, like a player edit.
                    var inlet = lip.relative(down.getOpposite());
                    server.runOnServer(s -> s.getLevel(TerrainTestDimension.LEVEL)
                            .setBlockAndUpdate(inlet,Blocks.CLAY.defaultBlockState()));
                    context.waitTicks(30);
                    server.runOnServer(s -> {
                        var level = s.getLevel(TerrainTestDimension.LEVEL);
                        require(level.getFluidState(lip).isEmpty(),"Water suspended after closure "+lip);
                        require(level.getFluidState(lip.relative(down).below()).isSource(),"Drained lower channel");
                        level.setBlockAndUpdate(inlet,Blocks.WATER.defaultBlockState());
                    });
                    context.waitTicks(40);
                    server.runOnServer(s -> {
                        var level = s.getLevel(TerrainTestDimension.LEVEL);
                        require(drop(level,lip)==down && hashes.get(lip).equals(hash(level,lip)),
                                "Reopened chute differs "+lip);
                        require(level.getChunkAt(lip).getFluidTicks().count()==0,"Flow did not settle after reopening");
                    });
                    System.out.println("Rice restored "+seed+" "+lip);
                }
                var shore = counts.shore;
                require(shore != null,"Irrigation channel spans a chunk boundary");
                WorkshopClientScenario.shot(context,server,connection,shore.offset(5,3,7),shore,seed+"-"+biome+"-bank");
                for (var p : new BlockPos[]{center,shore,shore.east()})
                    hashes.put(p,server.computeOnServer(s -> hash(s.getLevel(TerrainTestDimension.LEVEL),p)));
            }
            require(!drops.isEmpty(),"No spillway in either survey "+seed);
            // Isolated display plot away from the measured terrain. Also exercise crop state persistence.
            WorkshopClientScenario.shot(context,server,connection,farm.above(12),farm,seed+"-plot-before");
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                for (int x=-1;x<=8;x++) for (int z=-1;z<=5;z++) {
                    var p = farm.offset(x,0,z);
                    level.setBlockAndUpdate(p.below(),Blocks.CLAY.defaultBlockState());
                    level.setBlockAndUpdate(p,RiceFarming.SILT.defaultBlockState());
                }
                for (int x=0;x<8;x++) {
                    var p = farm.east(x);
                    level.setBlockAndUpdate(p.south(),Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(p.south(3),Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(p,Blocks.FARMLAND.defaultBlockState());
                    level.setBlockAndUpdate(p.above(),RiceFarming.NURSERY.getStateForAge(x));
                    level.setBlockAndUpdate(p.south(2).above(),RiceFarming.RICE.getStateForAge(x));
                    level.setBlockAndUpdate(p.south(4).above(),RiceFarming.RICE.getStateForAge(x));
                }
                level.setBlockAndUpdate(farm.west().above(),RiceFarming.RICE.getStateForAge(3));
            });
            WorkshopClientScenario.shot(context,server,connection,farm.offset(4,4,8),farm.offset(4,1,2),seed+"-rice-growth");
            server.runCommand("save-all flush");
        }
        try (var server = new TestDedicatedServerContextImpl(context,DedicatedServerImplUtil.start(context,settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                drops.forEach((p,d) -> require(drop(level,p)==d,"Reloaded flow "+p));
                hashes.forEach((p,h) -> require(h.equals(hash(level,p)),"Changed on reload " + p));
                require(level.getBlockState(farm.west().above())==RiceFarming.RICE.getStateForAge(3),"Dry crop retains age");
            });
            System.out.println("Rice reload passed " + seed + " " + hashes.size());
        }
        context.waitFor(c -> c.level==null && c.player==null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
        var reverse = TerrainPrototypeClientGameTest.properties(context,root,"riichicraft-rice-reverse-"+seed);
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed(seed)).createServer(reverse)) {
            for (var p : hashes.sequencedKeySet().reversed()) {
                server.runOnServer(s -> require(hashes.get(p).equals(hash(s.getLevel(TerrainTestDimension.LEVEL),p)),
                        "Mismatch in reversed requests " + p));
            }
            System.out.println("Rice reverse passed " + seed + " " + hashes.size());
        }
        context.waitFor(c -> c.level==null && c.player==null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }

    private static Direction drop(ServerLevel level, BlockPos p) {
        var lip = level.getBlockState(p);
        var foot = level.getBlockState(p.below());
        require(lip.is(Blocks.WATER) && lip.getValue(LiquidBlock.LEVEL)==1 &&
                foot.is(Blocks.WATER) && foot.getValue(LiquidBlock.LEVEL)==8 &&
                level.getBlockState(p.below(2)).is(Blocks.CLAY),"Broken chute "+p+" "+lip+" "+foot);
        for (var d : Direction.Plane.HORIZONTAL) {
            if (!level.getFluidState(p.relative(d.getOpposite())).isSource()
                    || !level.isEmptyBlock(p.relative(d))
                    || !level.getFluidState(p.relative(d).below()).isSource()) continue;
            for (var side : new Direction[]{d.getClockWise(),d.getCounterClockWise()}) {
                var wall = p.relative(side);
                require(level.getBlockState(wall).isSolidRender() && level.getBlockState(wall.below()).is(Blocks.CLAY),
                        "Open side "+wall);
            }
            return d;
        }
        throw new AssertionError("No outlet "+p);
    }

    private static String hash(ServerLevel level, BlockPos p) {
        return TerrainProbe.measure(level,level.getChunkAt(p)).hash();
    }

    // First broad, dry patch on a reproducible expanding grid, independent of screenshot quality.
    private static BlockPos locate(ServerLevel level, String biome) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        String id = "riichicraft:regions/rice/" + biome;
        for (int r=0;r<=48;r++) for (int i=-r;i<=r;i++) for (int j=-r;j<=r;j++) {
            if (Math.max(Math.abs(i),Math.abs(j))!=r) continue;
            int x=i*32+8,z=j*32+8;
            boolean inside=true;
            for (int dx=-24;dx<=24 && inside;dx+=24) for (int dz=-24;dz<=24;dz+=24) {
                var entry = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x+dx),20,
                        QuartPos.fromBlock(z+dz),source.randomState().sampler());
                if (!TerrainProbe.biomeId(entry).equals(id)) { inside=false; break; }
            }
            if (!inside) continue;
            int y=generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,level,source.randomState())-1;
            if (y>=level.getSeaLevel()+1) return new BlockPos(x,y,z);
        }
        throw new AssertionError("No dry area " + id);
    }

    private static final class Survey {
        int soil,water,wild,sedge,iris;
        BlockPos shore;
        final LinkedHashMap<BlockPos,Direction> drops = new LinkedHashMap<>();
        void scan(ServerLevel level,BlockPos center,String biome) {
            var chunk=level.getChunkAt(center);
            for (int x=0;x<16;x++) for (int z=0;z<16;z++) {
                int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                if (top<level.getSeaLevel()) continue;
                var p=new BlockPos(chunk.getPos().getMinBlockX()+x,top,chunk.getPos().getMinBlockZ()+z);
                var state=chunk.getBlockState(p);
                boolean channel=state.is(Blocks.WATER);
                var ground=state.is(RiceFarming.WILD)||state.is(RiceFarming.SEDGE)||state.is(RiceFarming.IRIS)?p.below():p;
                if (!TerrainProbe.biomeId(level.getBiome(ground)).endsWith("/"+biome)) continue;
                if (channel && !state.getFluidState().isSource()) {
                    drops.put(p,drop(level,p));
                } else if (channel) {
                    require(state.getFluidState().isSource() && chunk.getBlockState(p.below()).is(Blocks.CLAY),"Lined channel");
                    for (var side:Direction.Plane.HORIZONTAL) require(!level.isEmptyBlock(p.relative(side)),"Leaking bank");
                    water++;
                    if (shore==null && x==15 && level.getBlockState(p.east()).is(Blocks.WATER)) shore=p;
                } else {
                    require(chunk.getBlockState(ground).is(biome.equals("golden_fields")?RiceFarming.BANK:RiceFarming.SILT),"Correct bank");
                    soil++;
                    if (state.is(RiceFarming.WILD)) wild++;
                    if (state.is(RiceFarming.SEDGE)) sedge++;
                    if (state.is(RiceFarming.IRIS)) iris++;
                }
            }
        }

        @Override public String toString() {
            return "soil="+soil+" water="+water+" wild="+wild+" sedge="+sedge+" iris="+iris+" seam="+shore+" drops="+drops.size()+" first="+drops.firstEntry();
        }
    }
}
