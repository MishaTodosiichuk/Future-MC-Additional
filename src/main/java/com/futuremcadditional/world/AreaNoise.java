package com.futuremcadditional.world;

import java.util.Arrays;
import java.util.Random;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Плями плавного шуму, що заміняють біоми, яких у 1.12 немає (теплий океан, гаї, пишні печери). Залежать лише від
 * seed світу. Частка площі під плямами задається у відсотках: поріг шуму підбирається за вибіркою його значень.
 */
final class AreaNoise {
    private final long salt;
    private final double scale;

    private long seed;
    private NoiseGeneratorPerlin noise;
    private double[] sorted;

    /** @param scale розмір плями в блоках (приблизно) */
    AreaNoise(long salt, double scale) {
        this.salt = salt;
        this.scale = scale;
    }

    private synchronized NoiseGeneratorPerlin noise(long worldSeed) {
        if (this.noise == null || this.seed != worldSeed) {
            this.seed = worldSeed;
            this.noise = new NoiseGeneratorPerlin(new Random(this.seed ^ this.salt), 1);
            double[] v = new double[128 * 128];
            for (int i = 0; i < v.length; i++) {
                v[i] = this.noise.getValue((i & 127) * 0.73D, (i >> 7) * 0.73D);
            }
            Arrays.sort(v);
            this.sorted = v;
        }
        return this.noise;
    }

    /** Значення шуму над порогом: > 0 — усередині плями. Плями разом займають percent % площі. */
    double above(World world, BlockPos pos, int percent) {
        return this.above(world.getSeed(), pos.getX(), pos.getZ(), percent);
    }

    synchronized double above(long worldSeed, int x, int z, int percent) {
        double value = this.noise(worldSeed).getValue(x / this.scale, z / this.scale);
        if (percent <= 0) {
            return -1.0D;
        }
        int i = (int) ((100 - Math.min(percent, 100)) / 100.0D * this.sorted.length);
        return value - (i <= 0 ? -1.01D : this.sorted[Math.min(i, this.sorted.length - 1)]);
    }
}
