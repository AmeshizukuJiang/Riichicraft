package dev.riichicraft.worldgen;

import dev.riichicraft.region.tofu.SoyBatch;
import dev.riichicraft.region.tofu.SoyStation;
import dev.riichicraft.region.tofu.SoyStationGameTests;
import dev.riichicraft.region.tofu.TofuFarming;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import org.lwjgl.glfw.GLFW;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class MillClientScenario {
    private static final BlockPos MILL = new BlockPos(8, 201, 8);
    private static final BlockPos TUB = MILL.east();

    static void run(ClientGameTestContext context, Path root) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context, root, "riichicraft-mill-test");
        int paused;
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed("42")).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 9.8 201 11.3 160 21");
            connection.waitForChunksRender();
            server.runCommand("fill 4 200 3 12 200 12 riichicraft:cut_tofu_bricks");
            server.runCommand("setblock 8 201 8 riichicraft:stone_mill");
            server.runCommand("setblock 9 201 8 riichicraft:soaking_tub");
            server.runCommand("gamemode survival @a");
            server.runOnServer(s -> {
                var player = connection.getServerPlayer();
                SoyStationGameTests.use(player, TUB, new ItemStack(TofuFarming.SEED, 4));
                SoyStationGameTests.use(player, TUB, new ItemStack(Items.WATER_BUCKET));
                SoyStationGameTests.use(player, MILL, new ItemStack(SoyStation.SOAKED));
            });
            focus(context, connection);
            context.getInput().holdMouseFor(GLFW.GLFW_MOUSE_BUTTON_RIGHT, 28);
            context.waitTicks(10);
            paused = progress(server);
            require(paused > 0 && paused < 100, "Actual right mouse advances mill");
            context.waitTicks(10);
            require(progress(server) == paused, "Release must stop grinding");
            context.runOnClient(c -> { c.gui.toastManager().clear(); c.gui.hud.getChat().clearMessages(true); });
            context.takeScreenshot("riichicraft-mill-paused");
            server.runCommand("save-all flush");
        }
        try (var server = new TestDedicatedServerContextImpl(context, DedicatedServerImplUtil.start(context, settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            require(progress(server) == paused, "Partial milling survives restart without offline grinding");
            server.runOnServer(s -> {
                var soak = (SoyBatch)s.overworld().getBlockEntity(TUB);
                require(soak.beans() == 4 && soak.hasWater() && soak.progress() > 0 && soak.progress() < 600,
                        "Tub retains beans, water and pending progress");
            });
            focus(context, connection);
            context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            try {
                context.waitTicks(125);
                System.out.println("Mill after hold, server progress " + progress(server) + ", client "
                        + context.computeOnClient(c -> ((SoyBatch)c.level.getBlockEntity(MILL)).progress()));
                server.runOnServer(s -> require(((SoyBatch)s.overworld().getBlockEntity(MILL)).hasOkara(),
                        "Server must retain okara while use is held"));
                context.waitFor(c -> c.level.getBlockEntity(MILL) instanceof SoyBatch mill && mill.hasOkara(), 100);
            } finally {
                context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            }
            context.waitTicks(8);
            context.runOnClient(c -> { c.gui.toastManager().clear(); c.gui.hud.getChat().clearMessages(true); });
            context.takeScreenshot("riichicraft-mill-finished");
            context.getInput().lookAt(TUB);
            context.waitTicks(5);
            context.takeScreenshot("riichicraft-soaking-tub");
            server.runOnServer(s -> {
                var player = connection.getServerPlayer();
                SoyStationGameTests.use(player, MILL, new ItemStack(Items.BUCKET));
                require(player.getMainHandItem().is(SoyStation.RAW_MILK), "Milk after restart");
            });
            server.runOnServer(s -> {
                var player = connection.getServerPlayer();
                SoyStationGameTests.use(player, MILL, ItemStack.EMPTY);
                require(player.getInventory().countItem(SoyStation.OKARA) == 1, "Separate pickup after release");
            });
            System.out.println("Mill TCP passed, paused and restored at tick " + paused);
        }
        context.waitFor(c -> c.level == null && c.player == null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }

    private static int progress(TestDedicatedServerContext server) {
        return server.computeOnServer(s -> ((SoyBatch)s.overworld().getBlockEntity(MILL)).progress());
    }

    private static void focus(ClientGameTestContext context, TestDedicatedServerConnection connection) {
        connection.waitForClientboundPackets();
        context.waitTicks(10);
        context.getInput().lookAt(MILL);
        context.waitTicks(5);
        context.runOnClient(c -> require(c.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(MILL)
                && c.player.getMainHandItem().isEmpty(), "Empty hand faces mill"));
    }
}
