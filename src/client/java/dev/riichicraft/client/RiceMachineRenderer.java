package dev.riichicraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.riichicraft.Riichicraft;
import dev.riichicraft.region.rice.RiceDrive;
import dev.riichicraft.region.rice.RiceMachine;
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

final class RiceMachineRenderer implements BlockEntityRenderer<RiceDrive, RiceMachineRenderer.State> {
    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState movingPart = new ItemStackRenderState();
        float angle;
        boolean wheel, across;
    }

    static void initialize() {
        BlockEntityRenderers.register(RiceMachine.TYPE, context -> new RiceMachineRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(RiceDrive batch, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(batch, state, partial, camera, overlay);
        state.movingPart.clear();
        state.wheel = batch.getBlockState().is(RiceMachine.WHEEL);
        state.across = batch.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS)
                == net.minecraft.core.Direction.Axis.X;
        state.angle = batch.angle(partial);
        String part = state.wheel ? "paddle" : batch.white() > 0 ? "finished"
                : batch.brown() > 0 ? "brown" : batch.grain() > 0 ? "grain" : "runner";
        var stack = new ItemStack(RiceMachine.MILL);
        stack.set(DataComponents.ITEM_MODEL, Riichicraft.id("rice/" + part));
        var client = Minecraft.getInstance();
        client.getItemModelResolver().updateForTopItem(state.movingPart, stack, ItemDisplayContext.NONE, client.level, null, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (state.wheel) {
            if (state.across) pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
            for (int i = 0; i < 12; i++) {
                state.movingPart.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(30));
            }
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(state.angle));
            state.movingPart.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        pose.popPose();
    }
}
