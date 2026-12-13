package dev.riichicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.riichicraft.Riichicraft;
import dev.riichicraft.region.tofu.SoyBatch;
import dev.riichicraft.region.tofu.SoyStation;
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

final class SoyStationRenderer implements BlockEntityRenderer<SoyBatch, SoyStationRenderer.State> {
    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState movingPart = new ItemStackRenderState();
        float angle;
    }

    static void initialize() {
        BlockEntityRenderers.register(SoyStation.TYPE, context -> new SoyStationRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(SoyBatch batch, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(batch, state, partial, camera, overlay);
        state.movingPart.clear();
        boolean tub = batch.getBlockState().is(SoyStation.TUB);
        String part;
        if (tub) {
            if (!batch.hasWater() && batch.beans() == 0) return;
            part = !batch.hasWater() ? "dry" : batch.beans() == 0 ? "water"
                    : batch.ready() ? "ready" : "soaking";
        } else {
            part = batch.beans() > 0 ? "loaded" : batch.hasOkara() ? "residue" : "runner";
        }
        state.angle = tub ? 0 : (batch.progress() + (batch.moving() ? partial : 0)) * 10.8F;
        var stack = new ItemStack(SoyStation.MILL);
        stack.set(DataComponents.ITEM_MODEL, Riichicraft.id("mill/" + part));
        var client = Minecraft.getInstance();
        client.getItemModelResolver().updateForTopItem(state.movingPart, stack, ItemDisplayContext.NONE, client.level, null, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        state.movingPart.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
