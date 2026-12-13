package dev.riichicraft;

import dev.riichicraft.block.ModBlocks;
import dev.riichicraft.region.rice.RiceFarming;
import dev.riichicraft.region.tofu.TofuBlocks;
import dev.riichicraft.region.tofu.WhiteHillsFeature;
import dev.riichicraft.region.tofu.Silkbirch;
import dev.riichicraft.region.tofu.WorkshopDetail;
import dev.riichicraft.region.tofu.TofuFarming;
import dev.riichicraft.region.tofu.SoyStation;
import dev.riichicraft.region.tofu.TofuStation;
import dev.riichicraft.item.ModItems;
import dev.riichicraft.entity.ModEntities;
import dev.riichicraft.network.LobbyNetworking;
import dev.riichicraft.server.LobbyService;
import dev.riichicraft.worldgen.TerrainTestCommands;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Riichicraft implements ModInitializer {
    public static final String MOD_ID = "riichicraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModEntities.initialize();
        ModBlocks.initialize();
        ModItems.initialize();
        LobbyNetworking.initialize();
        LobbyService.initialize();
        TofuBlocks.initialize();
        TofuFarming.initialize();
        RiceFarming.initialize();
        Silkbirch.initialize();
        WorkshopDetail.initialize();
        WhiteHillsFeature.initialize();
        SoyStation.initialize();
        TofuStation.initialize();
        TerrainTestCommands.initialize();
        LOGGER.info("Riichicraft initialized");
    }
}
