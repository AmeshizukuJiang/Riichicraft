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
    public void silkbirchGrowthAndWood(GameTestHelper helper) {
        var level = helper.getLevel();
        var log = dev.riichicraft.region.tofu.Silkbirch.LOG;
        var seed = (net.minecraft.world.level.block.SaplingBlock)dev.riichicraft.region.tofu.Silkbirch.SAPLING;
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(2, 24, 2));
        // The default GameTest enclosure has a barrier roof. Keep the canopy above it.
        level.setBlockAndUpdate(pos.below(),dev.riichicraft.region.tofu.TofuBlocks.SILKEN.defaultBlockState());
        var ready = seed.defaultBlockState().setValue(net.minecraft.world.level.block.SaplingBlock.STAGE,1);
        level.setBlockAndUpdate(pos,ready);
        level.setBlockAndUpdate(pos.above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        seed.advanceTree(level,pos,ready,level.getRandom());
        helper.assertTrue(level.getBlockState(pos).is(seed),"Blocked sapling must survive");
        level.removeBlock(pos.above(),false);
        seed.advanceTree(level,pos,ready,level.getRandom());
        helper.assertTrue(level.getBlockState(pos).is(log),"Sapling grows on silken rock");
        var input = net.minecraft.world.item.crafting.CraftingInput.of(1,1,java.util.List.of(new net.minecraft.world.item.ItemStack(log)));
        var planks = level.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                input, level).orElseThrow().value().assemble(input);
        helper.assertTrue(planks.getCount()==4 && planks.is(net.minecraft.tags.ItemTags.PLANKS),"Four usable planks");
        for (var p : net.minecraft.core.BlockPos.betweenClosed(pos.offset(-3,-1,-3),pos.offset(3,9,3))) {
            if (level.getBlockState(p).is(log) || level.getBlockState(p).is(dev.riichicraft.region.tofu.Silkbirch.LEAVES)
                    || p.equals(pos.below())) level.removeBlock(p,false);
        }
        helper.succeed();
    }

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
            helper.assertTrue(!settings.getCarvers().iterator().hasNext() && features == (theme.equals("tofu") ? 7 : 0),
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
