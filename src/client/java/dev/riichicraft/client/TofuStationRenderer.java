package dev.riichicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.riichicraft.Riichicraft;
import dev.riichicraft.region.tofu.TofuBatch;
import dev.riichicraft.region.tofu.TofuStation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class TofuStationRenderer implements BlockEntityRenderer<TofuBatch, TofuStationRenderer.State> {
    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState movingPart = new ItemStackRenderState();
        final ItemStackRenderState food = new ItemStackRenderState();
        float compression;
    }

    static void initialize() {
        BlockEntityRenderers.register(TofuStation.TYPE, context -> new TofuStationRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(TofuBatch batch, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(batch, state, partial, camera, overlay);
        state.movingPart.clear();
        state.food.clear();
        state.compression = 0;
        if (batch.getBlockState().is(TofuStation.POT)) {
            if (batch.stage() != TofuBatch.Stage.EMPTY)
                load(state.food, batch.stage().name().toLowerCase(java.util.Locale.ROOT));
        } else {
            load(state.movingPart, "plate");
            if (batch.stage() == TofuBatch.Stage.PRESSING) {
                load(state.food, "soft");
                state.compression = batch.elapsed() / 100F;
            } else if (batch.stage() == TofuBatch.Stage.FIRM) {
                load(state.food, "firm");
                state.compression = 1;
            }
        }
    }

    private void load(ItemStackRenderState target, String name) {
        var stack = new ItemStack(TofuStation.PRESS);
        stack.set(DataComponents.ITEM_MODEL, Riichicraft.id("kitchen/" + name));
        var client = Minecraft.getInstance();
        client.getItemModelResolver().updateForTopItem(target, stack, ItemDisplayContext.NONE, client.level, null, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.pushPose();
        pose.translate(0, -state.compression * 3.8F / 16, 0);
        state.movingPart.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        if (state.compression < 1) {
            pose.translate(0, -6F / 16, 0);
            pose.scale(1, 1 - Math.max(0, state.compression * 3.8F - 2) / 4, 1);
            pose.translate(0, 6F / 16, 0);
        }
        state.food.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
