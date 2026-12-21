package com.futuremcadditional.client;

import java.io.IOException;

import com.futuremcadditional.FutureMCAdditional;

import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.Biome;

/** Колір сухого листя (мапа dry_foliage з 1.21.5), за тим самим правилом, що й колір листя в 1.12. */
public final class DryFoliageColor implements IResourceManagerReloadListener {
    public static final DryFoliageColor INSTANCE = new DryFoliageColor();
    private static final ResourceLocation MAP = new ResourceLocation(FutureMCAdditional.MODID, "textures/colormap/dry_foliage.png");
    private static final int FALLBACK = 0xA0763A;

    private volatile int[] map;

    private DryFoliageColor() {}

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
        try {
            int[] m = TextureUtil.readImageData(manager, MAP);
            this.map = m.length == 65536 ? m : null;
        } catch (IOException | RuntimeException e) {
            FutureMCAdditional.log().warn("Не вдалося завантажити {}: {}", MAP, e.toString());
            this.map = null;
        }
    }

    private int lookup(double temperature, double humidity) {
        int[] m = this.map;
        if (m == null) {
            return FALLBACK;
        }
        temperature = MathHelper.clamp(temperature, 0.0D, 1.0D);
        humidity = MathHelper.clamp(humidity, 0.0D, 1.0D) * temperature;
        int i = (int) ((1.0D - temperature) * 255.0D);
        int j = (int) ((1.0D - humidity) * 255.0D);
        return m[j << 8 | i];
    }

    public int get(IBlockAccess world, BlockPos pos) {
        if (world == null || pos == null) {
            return this.lookup(0.5D, 1.0D);
        }
        Biome b = world.getBiome(pos);
        if (b == com.futuremcadditional.world.BiomeDappledForest.INSTANCE) {
            return 0x8C3A04;
        }
        return this.lookup(b.getTemperature(pos), b.getRainfall());
    }
}
