package dev.riichicraft.worldgen;

import dev.riichicraft.Riichicraft;
import dev.riichicraft.region.tofu.SoyBatch;
import dev.riichicraft.region.tofu.SoyStation;
import dev.riichicraft.region.tofu.SoyStationGameTests;
import dev.riichicraft.region.tofu.TofuBatch;
import dev.riichicraft.region.tofu.TofuFarming;
import dev.riichicraft.region.tofu.TofuStation;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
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

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class WorkshopClientScenario {
    record Site(BlockPos press, BlockPos center, Direction front, int crops) {}

    static void run(ClientGameTestContext context, Path root) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context, root, "riichicraft-workshop-test");
        settings.setProperty("generate-structures", "true");
        Site site;
        try (var server = context.worldBuilder().adjustSettings(ui -> { ui.setSeed("42"); ui.setGenerateStructures(true); }).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode spectator @a");
            site = server.computeOnServer(s -> {
                var level = s.getLevel(TerrainTestDimension.LEVEL);
                var tag = TagKey.create(Registries.STRUCTURE, Riichicraft.id("white_hills_workshop"));
                require(level.getSeed() == 42, "Workshop seed");
                var location = level.findNearestMapStructure(tag, new BlockPos(-430,80,354), 64, false);
                require(location != null, "Natural workshop found");
                System.out.println("Workshop located " + location);
                return inspect(level, location);
            });
            var center = site.center();
            shot(context, server, connection, center.above(21).relative(site.front().getOpposite(), 10), center.above(2), "roof");
            shot(context, server, connection, center.relative(site.front(), 18).above(2).relative(site.front().getClockWise(), 4), center.above(1), "front");
            shot(context, server, connection, center.relative(site.front(), 11), center.relative(site.front(), 5).above(2), "details");
            shot(context, server, connection, center.relative(site.front(), 3), site.press().relative(site.front(), 2), "interior");
            server.runCommand("gamemode survival @a");
            server.runOnServer(s -> {
                SoyStationGameTests.use(connection.getServerPlayer(), site.press(), new ItemStack(TofuStation.SOFT));
                checkPress(s.getLevel(TerrainTestDimension.LEVEL), site);
            });
            server.runCommand("save-all flush");
            Set<Integer> layouts = new HashSet<>();
            layouts.add(site.crops());
            // Fixed search origins from the exploration sweep keep the regression local.
            for (var origin : new BlockPos[]{new BlockPos(-1088,90,-2816), new BlockPos(-896,80,560)}) {
                Site other = server.computeOnServer(s -> {
                    var level = s.getLevel(TerrainTestDimension.LEVEL);
                    var tag = TagKey.create(Registries.STRUCTURE, Riichicraft.id("white_hills_workshop"));
                    var pos = level.findNearestMapStructure(tag, origin, 32, false);
                    require(pos != null, "Additional natural workshop");
                    return inspect(level, pos);
                });
                if (layouts.add(other.crops())) {
                    var eye = other.center().relative(other.front(), 16).relative(other.front().getClockWise(), 9).above(8);
                    server.runCommand("gamemode spectator @a");
                    shot(context, server, connection, eye, other.center().above(2), "layout-" + other.crops());
                }
                context.waitTicks(2);
            }
            require(layouts.equals(Set.of(28, 30, 46)), "All workshop garden sizes");
            server.runCommand("execute in riichicraft:terrain_test run tp @a " + center.getX() + " "
                    + center.getY() + " " + center.getZ());
            connection.waitForChunksRender(1200);
        }
        try (var server = new TestDedicatedServerContextImpl(context, DedicatedServerImplUtil.start(context, settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runOnServer(s -> checkPress(s.getLevel(TerrainTestDimension.LEVEL), site));
            System.out.println("Workshop TCP passed " + site);
        }
        context.waitFor(c -> c.level == null && c.player == null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }

    private static void checkPress(ServerLevel level, Site site) {
        require(level.getBlockEntity(site.press()) instanceof TofuBatch batch
                && batch.stage() == TofuBatch.Stage.PRESSING, "Generated press retains tofu");
    }

    private static Site inspect(ServerLevel level, BlockPos location) {
        BlockPos press = null, tub = null, mill = null;
        int details = 0;
        int stations = 0, plants = 0, stairs = 0;
        var key = ResourceKey.create(Registries.STRUCTURE, Riichicraft.id("white_hills_workshop"));
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(key);
        var start = level.getChunkAt(location).getAllStarts().get(structure);
        require(start != null && start.isValid(), "Natural workshop start");
        var box = start.getPieces().getFirst().getBoundingBox();
        System.out.println("Workshop box " + box);
        require(level.getBiome(box.getCenter()).is(TagKey.create(Registries.BIOME, Riichicraft.id("regions/tofu"))),
                "Workshop center belongs to White Hills");
        for (var p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(p);
            if (state.getBlock() instanceof dev.riichicraft.region.tofu.WorkshopDetail) details++;
            if (state.is(Blocks.STONE_BRICK_STAIRS)) {
                require(level.getBlockState(p.below()).is(Blocks.COBBLED_DEEPSLATE)
                        && level.getBlockState(p.above()).isAir(), "Supported clear entrance");
                stairs++;
            }
            if (state.is(TofuFarming.CROP)) {
                require(level.getBlockState(p.below()).is(Blocks.FARMLAND), "Farm soil");
                plants++;
            }
            if (state.is(SoyStation.TUB) || state.is(SoyStation.MILL)) {
                require(level.getBlockEntity(p) instanceof SoyBatch, "Working mill or tub");
                if (state.is(SoyStation.TUB)) tub = p.immutable();
                else mill = p.immutable();
                stations++;
            }
            if (state.is(TofuStation.PRESS) || state.is(TofuStation.POT)) {
                require(level.getBlockEntity(p) instanceof TofuBatch, "Working press or pot");
                if (state.is(TofuStation.PRESS)) press = p.immutable();
                else require(level.getBlockState(p.below()).is(Blocks.CAMPFIRE), "Hearth");
                stations++;
            }
        }
        System.out.println("Workshop stations=" + stations + " plants=" + plants + " press=" + press);
        require(stations == 4 && press != null && tub != null && mill != null && plants >= 22, "Complete workshop");
        require(details == 5, "Curtains, emblem, basket and rack");
        require(stairs == (plants == 28 ? 13 : 11), "Continuous front steps");
        var center = new BlockPos(box.getCenter().getX(), press.getY(), box.getCenter().getZ());
        var front = Direction.getNearest(tub.subtract(mill), Direction.NORTH);
        var entry = center;
        while (box.isInside(entry.relative(front))) entry = entry.relative(front);
        for (int step=1; step<=3; step++) {
            var p = entry.relative(front,step);
            require(!level.getBlockState(p).blocksMotion() && !level.getBlockState(p.above()).blocksMotion(),
                    "Clear approach outside front steps at " + p);
        }
        return new Site(press, center, front, plants);
    }

    static void shot(ClientGameTestContext context, TestDedicatedServerContext server,
                             TestDedicatedServerConnection connection, BlockPos eye, BlockPos focus, String name) {
        server.runCommand("execute in riichicraft:terrain_test run tp @a " + (eye.getX()+0.5) + " "
                + eye.getY() + " " + (eye.getZ()+0.5));
        connection.waitForClientboundPackets();
        context.waitTicks(12);
        context.getInput().lookAt(focus);
        connection.waitForChunksRender(1200);
        context.waitTicks(10);
        context.runOnClient(c -> { c.gui.toastManager().clear(); c.gui.hud.getChat().clearMessages(true); });
        context.takeScreenshot("riichicraft-workshop-" + name);
    }
}
