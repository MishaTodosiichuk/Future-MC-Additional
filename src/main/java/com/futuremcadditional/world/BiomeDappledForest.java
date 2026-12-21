package com.futuremcadditional.world;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;

import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.GenLayerBiome;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.event.terraingen.WorldTypeEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Плямистий ліс (dappled_forest, 26.x): помаранчева трава, тополі, червоні кущі. Стає на місце частини рівнин і
 * має їхній рельєф, тож у світах, створених без нього, на межі нових чанків не буває швів. Дерева садить GroveGenerator.
 */
public final class BiomeDappledForest extends Biome {
    public static final BiomeDappledForest INSTANCE = new BiomeDappledForest();

    private BiomeDappledForest() {
        // вода звичайна, хоч у 26.x тут #375154: річки в 1.12 — окремий синій біом, і вода іншого кольору лягала б
        // темними смугами вздовж їхніх берегів
        super(new BiomeProperties("Dappled Forest").setBaseHeight(0.125F).setHeightVariation(0.05F).setTemperature(0.6F)
                .setRainfall(0.6F));
        this.setRegistryName(FutureMCAdditional.MODID, "dappled_forest");
        this.spawnableCreatureList.add(new SpawnListEntry(EntityRabbit.class, 4, 2, 4));
        this.decorator.treesPerChunk = -999;
        this.decorator.extraTreeChance = 0.0F;
        this.decorator.flowersPerChunk = 0;
        this.decorator.grassPerChunk = 2;
    }

    public static void init() {
        BiomeDictionary.addTypes(INSTANCE, BiomeDictionary.Type.FOREST, BiomeDictionary.Type.SPARSE);
        BiomeManager.addSpawnBiome(INSTANCE);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getGrassColorAtPos(BlockPos pos) {
        return this.getModdedBiomeGrassColor(0xDF6827);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getFoliageColorAtPos(BlockPos pos) {
        return this.getModdedBiomeFoliageColor(0xE68E30);
    }

    /**
     * Ванільний ланцюг шарів роздає біоми клітинками по 256 блоків (GenLayerBiome), а далі лише збільшує їх і розмиває межі.
     * Рівнини замінюються саме там, тож ліс виходить суцільним і з природними краями. У світів з іншим ланцюгом такого
     * шару немає — тоді ліс вирізається з готової мапи плямами шуму.
     */
    @SubscribeEvent
    public static void onBiomeGens(WorldTypeEvent.InitBiomeGens event) {
        GenLayer[] gens = event.getNewBiomeGens().clone();
        try {
            if (wrapBiomeLayer(gens[0], event.getSeed(), Collections.newSetFromMap(new IdentityHashMap<>()))) {
                return; // gens[1] збільшує той самий ланцюг
            }
        } catch (IllegalAccessException e) {
            FutureMCAdditional.log().warn("Шар біомів недоступний, плямистий ліс буде плямами", e);
        }
        gens[0] = new Patches(gens[0], event.getSeed(), 4);
        gens[1] = new Patches(gens[1], event.getSeed(), 1);
        event.setNewBiomeGens(gens);
    }

    /** Шукає GenLayerBiome серед полів-попередників (без імен полів: вони в грі інші) і ставить Regions над ним. */
    private static boolean wrapBiomeLayer(GenLayer layer, long seed, Set<GenLayer> seen) throws IllegalAccessException {
        if (layer == null || !seen.add(layer)) {
            return false;
        }
        boolean found = false;
        for (Class<?> c = layer.getClass(); c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() != GenLayer.class || Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                f.setAccessible(true);
                GenLayer before = (GenLayer) f.get(layer);
                if (before instanceof GenLayerBiome) {
                    f.set(layer, new Regions(before, seed));
                    found = true;
                } else {
                    found |= wrapBiomeLayer(before, seed, seen);
                }
            }
        }
        return found;
    }

    private static boolean enabled() {
        return ModConfig.poplarGroves && ModConfig.dappledForest;
    }

    /** Замінює рівнини цілими клітинками; рішення спільне для квадрата 2×2 (512 блоків), щоб ліс не був надто малим. */
    private static final class Regions extends GenLayer {
        private final long worldSeed;

        Regions(GenLayer parent, long worldSeed) {
            super(1L);
            this.parent = parent;
            this.worldSeed = worldSeed;
        }

        @Override
        public int[] getInts(int x, int z, int width, int depth) {
            int[] in = this.parent.getInts(x, z, width, depth);
            if (!enabled()) {
                return in;
            }
            int plains = Biome.getIdForBiome(Biomes.PLAINS), dappled = Biome.getIdForBiome(INSTANCE);
            int[] out = IntCache.getIntCache(width * depth);
            for (int i = 0; i < width * depth; i++) {
                out[i] = in[i] == plains && this.chosen(x + i % width >> 1, z + i / width >> 1) ? dappled : in[i];
            }
            return out;
        }

        private boolean chosen(int cx, int cz) {
            long h = this.worldSeed ^ 0xDA991EDL ^ cx * 0x9E3779B97F4A7C15L ^ cz * 0xC2B2AE3D27D4EB4FL;
            h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
            h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
            return ((h ^ h >>> 31) >>> 1) % 100L < ModConfig.poplarGrovesShare;
        }
    }

    private static final class Patches extends GenLayer {
        private final long worldSeed;
        private final int cell;
        private final AreaNoise area = GroveGenerator.poplarArea();

        Patches(GenLayer parent, long worldSeed, int cell) {
            super(1L);
            this.parent = parent;
            this.worldSeed = worldSeed;
            this.cell = cell;
        }

        @Override
        public int[] getInts(int x, int z, int width, int depth) {
            int[] in = this.parent.getInts(x, z, width, depth);
            if (!enabled()) {
                return in;
            }
            int plains = Biome.getIdForBiome(Biomes.PLAINS), dappled = Biome.getIdForBiome(INSTANCE);
            int[] out = IntCache.getIntCache(width * depth);
            for (int i = 0; i < width * depth; i++) {
                out[i] = in[i] == plains && this.area.above(this.worldSeed, (x + i % width) * this.cell, (z + i / width) * this.cell,
                        ModConfig.poplarGrovesShare) > 0.0D ? dappled : in[i];
            }
            return out;
        }
    }
}
