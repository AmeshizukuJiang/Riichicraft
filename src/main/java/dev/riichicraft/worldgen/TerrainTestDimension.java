package dev.riichicraft.worldgen;

import dev.riichicraft.Riichicraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Stable identifiers shared by the terrain prototype, commands, and validation. */
public final class TerrainTestDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Riichicraft.id("terrain_test"));

    private TerrainTestDimension() {}
}
