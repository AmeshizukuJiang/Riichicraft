package dev.riichicraft.worldgen;

import dev.riichicraft.Riichicraft;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext;
import net.minecraft.world.level.levelgen.RandomState;

/** Sample the seeded vanilla router at cell corners, independently of FULL chunk probes. */
final class GeographySurvey {
    private static final int SIZE = 513;
    private static final int STEP = 8;

    static void verify(RegistryAccess registries) throws IOException {
        var key = ResourceKey.create(Registries.NOISE_SETTINGS, Riichicraft.id("terrain_test"));
        var output = Files.createDirectories(Path.of("geography-survey"));
        for (long seed : new long[] {20261020L, 42L, -7046029254386353131L}) {
            var density = RandomState.create(registries, key, seed).router().finalDensity();
            var map = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
            int wet = 0, deep = 0, high = 0;
            for (int z = 0; z < SIZE; z++) {
                for (int x = 0; x < SIZE; x++) {
                    var point = new SinglePointContext((x - SIZE / 2) * STEP, 0, (z - SIZE / 2) * STEP);
                    // This prototype's density at Y=0 is H/16. Solid iff density > 0.
                    int top = (int) Math.ceil(density.compute(point) * 16) - 1;
                    if (top < 71) wet++;
                    if (top < 51) deep++;
                    if (top >= 120) high++;
                    map.setRGB(x, z, colour(top));
                }
            }
            int total = SIZE * SIZE;
            System.out.println("Geography " + seed + " wet=" + wet + " deep=" + deep + " high=" + high + " total=" + total);
            ImageIO.write(map, "png", output.resolve(seed + ".png").toFile());
            TerrainProbe.require(wet > total / 20 && wet < total * 4 / 5 && high > 0,
                    "Survey needs substantial water, dry land and uplands for " + seed);
        }
    }

    private static int colour(int top) {
        if (top < 51) return 0x19406C;
        if (top < 65) return 0x266C9E;
        if (top < 71) return 0x50ADC5;
        if (top < 75) return 0xE6D295;
        if (top < 90) return 0x98BA73;
        if (top < 110) return 0x537F59;
        if (top < 135) return 0xA68867;
        if (top < 155) return 0xD5BE9D;
        return 0xF6F0DE;
    }
}
