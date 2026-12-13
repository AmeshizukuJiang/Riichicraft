package dev.riichicraft.worldgen;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.riichicraft.Riichicraft;
import java.io.IOException;
import net.minecraft.tags.TagKey;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** Real data-pack definitions and dynamic biomes, independent of their placeholder colours. */
public final class TerrainRegistryGameTests {
    @GameTest
    public void terrainDefinitionUsesRegionalBiomes(GameTestHelper helper) throws IOException {
        var server = helper.getLevel().getServer();
        var registries = server.registryAccess();
        var resource = server.getResourceManager().getResourceOrThrow(Riichicraft.id("dimension/terrain_test.json"));
        LevelStem definition;
        // GameTestServer bakes FLAT against an empty LEVEL_STEM registry, ignoring
        // datapackDimensions. Decode the shipped resource against its real WORLDGEN
        // registries here; actual level creation and travel use the dedicated suite.
        try (var reader = resource.openAsReader()) {
            definition = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, registries),
                    JsonParser.parseReader(reader)).getOrThrow();
        }
        var generator = definition.generator();
        helper.assertTrue(generator instanceof NoiseBasedChunkGenerator, "Terrain uses the native noise chunk generator");
        helper.assertTrue(generator.getBiomeSource() instanceof MultiNoiseBiomeSource, "Regions use the native multi-noise biome source");
        var biomes = generator.getBiomeSource().possibleBiomes();
        var keys = biomes.stream().map(TerrainProbe::biomeId).collect(Collectors.toSet());
        helper.assertTrue(keys.size() == 32 && keys.containsAll(TerrainProbe.BIOMES), "All regional biomes must be selectable");
        var biomeRegistry = registries.lookupOrThrow(Registries.BIOME);
        for (var biome : biomes) {
            helper.assertTrue(biomeRegistry.getValueOrThrow(biome.unwrapKey().orElseThrow()) == biome.value(),
                    "The dimension references the actual dynamically registered biome");
            String theme = TerrainProbe.biomeId(biome).split("/")[1];
            var tag = TagKey.create(Registries.BIOME, Riichicraft.id("regions/" + theme));
            helper.assertTrue(biome.is(tag) && biomeRegistry.getOrThrow(tag).size() == 2, "Invalid regional tag " + theme);
            var settings = biome.value().getGenerationSettings();
            int features = settings.features().stream().mapToInt(stage -> stage.size()).sum();
            helper.assertTrue(!settings.getCarvers().iterator().hasNext() && features == (theme.equals("tofu") ? 8 : 0),
                    "Only the two White Hills biomes receive local landscape and vegetation features");
        }
        helper.assertTrue(generator.getMinY() == 0 && generator.getGenDepth() == 256 && generator.getSeaLevel() == 72,
                "The isolated prototype has its own bounded terrain and water level");
        helper.assertTrue(definition.type().value().minY() == 0 && definition.type().value().height() == 256,
                "Dimension bounds match the terrain generator");
        GeographySurvey.verify(registries);
        helper.succeed();
    }
}
