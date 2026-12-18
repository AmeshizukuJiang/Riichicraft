package dev.riichicraft.client;

import net.fabricmc.api.ClientModInitializer;

public final class RiichicraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SoyStationRenderer.initialize();
        RiceMachineRenderer.initialize();
        TofuStationRenderer.initialize();
        SeatRenderer.initialize();
        TableCamera.initialize();
        TableInteractionClient.initialize();
        LobbyClient.initialize();
        TableDisplayClient.initialize();
    }
}
