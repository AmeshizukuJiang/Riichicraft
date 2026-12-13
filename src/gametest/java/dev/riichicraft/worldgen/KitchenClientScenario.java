package dev.riichicraft.worldgen;

import dev.riichicraft.region.tofu.TofuBatch;
import dev.riichicraft.region.tofu.SoyStation;
import dev.riichicraft.region.tofu.SoyStationGameTests;
import dev.riichicraft.region.tofu.TofuStation;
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
import net.minecraft.world.phys.BlockHitResult;
import org.lwjgl.glfw.GLFW;

import static dev.riichicraft.worldgen.TerrainProbe.require;

@SuppressWarnings("UnstableApiUsage")
final class KitchenClientScenario {
    private static final BlockPos PRESS = new BlockPos(8, 201, 8);
    private static final BlockPos POT = PRESS.east().above();

    static void run(ClientGameTestContext context, Path root) throws IOException {
        var settings = TerrainPrototypeClientGameTest.properties(context, root, "riichicraft-kitchen-test");
        int paused, savedHeat;
        try (var server = context.worldBuilder().adjustSettings(ui -> ui.setSeed("42")).createServer(settings);
             var connection = server.connect()) {
            connection.waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 9.8 201 11.3 160 21");
            connection.waitForChunksRender();
            server.runCommand("fill 4 200 3 12 200 12 riichicraft:cut_tofu_bricks");
            server.runCommand("setblock 8 201 8 riichicraft:tofu_press");
            server.runCommand("setblock 9 201 8 minecraft:campfire");
            server.runCommand("setblock 9 202 8 riichicraft:soy_pot[on_firepit=true]");
            server.runCommand("gamemode survival @a");
            server.runOnServer(s -> {
                var player = connection.getServerPlayer();
                SoyStationGameTests.use(player, POT, new ItemStack(SoyStation.RAW_MILK));
                SoyStationGameTests.use(player, PRESS, new ItemStack(TofuStation.SOFT));
            });
            focus(context, connection);
            context.getInput().holdMouseFor(GLFW.GLFW_MOUSE_BUTTON_RIGHT, 46);
            context.waitTicks(10);
            paused = progress(server);
            require(paused > 0 && paused < 100, "Right mouse advances press");
            context.waitTicks(10);
            require(progress(server) == paused, "Release stops press");
            shot(context, "press");
            server.runCommand("setblock 9 201 8 minecraft:campfire[lit=false]");
            int cold = server.computeOnServer(s -> ((TofuBatch)s.overworld().getBlockEntity(POT)).elapsed());
            require(cold > 0 && cold < 400, "Captured partly heated pot");
            context.waitTicks(8);
            server.runCommand("save-all flush");
            savedHeat = cold;
        }
        try (var server = new TestDedicatedServerContextImpl(context, DedicatedServerImplUtil.start(context, settings));
             var connection = server.connect()) {
            connection.waitForChunksRender();
            require(progress(server) == paused, "Restore press progress");
            server.runOnServer(s -> require(((TofuBatch)s.overworld().getBlockEntity(POT)).elapsed() == savedHeat,
                    "Restore pot at same elapsed heat"));
            server.runCommand("setblock 9 201 8 minecraft:soul_campfire");
            focus(context, connection);
            context.getInput().holdMouseFor(GLFW.GLFW_MOUSE_BUTTON_RIGHT, 120);
            context.waitTicks(10);
            require(stage(server, PRESS) == TofuBatch.Stage.FIRM, "Hold does not take the result");
            context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            context.waitTicks(10);
            require(stage(server, PRESS) == TofuBatch.Stage.EMPTY, "Second click collects firm tofu");
            server.runOnServer(s -> require(connection.getServerPlayer().getInventory().countItem(TofuStation.FIRM) == 1, "One pressed portion"));
            server.runCommand("setblock 10 202 10 riichicraft:cut_tofu_bricks");
            server.runCommand("tp @a 10.5 203 10.5 155 46");
            connection.waitForClientboundPackets();
            context.waitTicks(8);
            context.getInput().lookAt(POT);
            context.waitTicks(6);
            shot(context, "heating");
            server.waitFor(s -> ((TofuBatch)s.overworld().getBlockEntity(POT)).stage() == TofuBatch.Stage.COOKED, 500);
            server.runOnServer(s -> SoyStationGameTests.use(connection.getServerPlayer(), POT, new ItemStack(TofuStation.STARTER)));
            context.waitTicks(12);
            shot(context, "setting");
            server.waitFor(s -> ((TofuBatch)s.overworld().getBlockEntity(POT)).stage() == TofuBatch.Stage.CURDS, 300);
            context.waitTicks(8);
            shot(context, "curds");
            server.runOnServer(s -> {
                var player = connection.getServerPlayer();
                SoyStationGameTests.use(player, POT, ItemStack.EMPTY);
                require(player.getInventory().countItem(TofuStation.SOFT) == 2, "Two soft tofu");
            });
            System.out.println("Kitchen TCP passed, resumed press at " + paused + " and pot at " + savedHeat);
        }
        context.waitFor(c -> c.level == null && c.player == null);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
        context.waitTick();
    }

    private static void shot(ClientGameTestContext context, String name) {
        context.runOnClient(c -> { c.gui.toastManager().clear(); c.gui.hud.getChat().clearMessages(true); });
        context.takeScreenshot("riichicraft-kitchen-" + name);
    }

    private static TofuBatch.Stage stage(TestDedicatedServerContext server, BlockPos pos) {
        return server.computeOnServer(s -> ((TofuBatch)s.overworld().getBlockEntity(pos)).stage());
    }

    private static int progress(TestDedicatedServerContext server) {
        return server.computeOnServer(s -> ((TofuBatch)s.overworld().getBlockEntity(PRESS)).elapsed());
    }

    private static void focus(ClientGameTestContext context, TestDedicatedServerConnection connection) {
        connection.waitForClientboundPackets();
        context.waitTicks(10);
        context.getInput().lookAt(PRESS);
        context.waitTicks(5);
        context.runOnClient(c -> require(c.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(PRESS)
                && c.player.getMainHandItem().isEmpty(), "Empty hand faces press"));
    }
}
