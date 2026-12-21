package com.futuremcadditional.world;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;

import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.layer.GenLayer;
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
        // у 1.12 текстура води вже синя, і колір біому її множить: #375154, поділений на звичайний #3F76E4
        super(new BiomeProperties("Dappled Forest").setBaseHeight(0.125F).setHeightVariation(0.05F).setTemperature(0.6F)
                .setRainfall(0.6F).setWaterColor(0xDEAF5E));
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

    /** Мапи біомів світу: [0] — у клітинках 4×4 (рельєф, споруди), [1] — поблочна (TERRAIN_GEN_BUS). */
    @SubscribeEvent
    public static void onBiomeGens(WorldTypeEvent.InitBiomeGens event) {
        GenLayer[] gens = event.getNewBiomeGens().clone();
        gens[0] = new Layer(gens[0], event.getSeed(), 4);
        gens[1] = new Layer(gens[1], event.getSeed(), 1);
        event.setNewBiomeGens(gens);
    }

    private static final class Layer extends GenLayer {
        private final long worldSeed;
        private final int cell;
        private final AreaNoise area = GroveGenerator.poplarArea();

        Layer(GenLayer parent, long worldSeed, int cell) {
            super(1L);
            this.parent = parent;
            this.worldSeed = worldSeed;
            this.cell = cell;
        }

        @Override
        public int[] getInts(int x, int z, int width, int depth) {
            int[] in = this.parent.getInts(x, z, width, depth);
            if (!ModConfig.poplarGroves || !ModConfig.dappledForest) {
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
