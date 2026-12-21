package com.futuremcadditional.world;

import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockFlowerbed;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Вишневі гаї в горах і мангрові зарості на болотах. Окремих біомів 26.x у 1.12 немає, тож гай — це пляма плавного шуму
 * всередині ванільного біому. Дерева ті самі, що й із саджанців (ModTrees).
 */
public final class GroveGenerator {
    private static long noiseSeed;
    private static NoiseGeneratorPerlin noise;

    private GroveGenerator() {}

    private static synchronized double noise(World world, BlockPos pos) {
        if (noise == null || noiseSeed != world.getSeed()) {
            noiseSeed = world.getSeed();
            noise = new NoiseGeneratorPerlin(new Random(noiseSeed ^ 0x64085L), 1);
        }
        return noise.getValue(pos.getX() / 110.0D, pos.getZ() / 110.0D);
    }

    private static boolean mountains(Biome b) {
        return b == Biomes.EXTREME_HILLS || b == Biomes.EXTREME_HILLS_WITH_TREES || b == Biomes.EXTREME_HILLS_EDGE
                || b == Biomes.MUTATED_EXTREME_HILLS || b == Biomes.MUTATED_EXTREME_HILLS_WITH_TREES;
    }

    private static boolean swamp(Biome b) {
        return b == Biomes.SWAMPLAND || b == Biomes.MUTATED_SWAMPLAND;
    }

    @SubscribeEvent
    public static void onPopulate(PopulateChunkEvent.Post event) {
        World world = event.getWorld();
        if (!ModConfig.cherryGroves && !ModConfig.mangroves || world.provider.getDimension() != 0
                || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        BlockPos corner = new BlockPos(event.getChunkX() * 16 + 8, 0, event.getChunkZ() * 16 + 8);
        BlockPos middle = corner.add(8, 0, 8);
        Biome biome = world.getBiome(middle);
        boolean cherry = ModConfig.cherryGroves && mountains(biome);
        boolean mangrove = ModConfig.mangroves && swamp(biome);
        if (!cherry && !mangrove || noise(world, middle) < 0.35D) {
            return;
        }
        Random rand = Archaeology.random(world, event.getChunkX(), event.getChunkZ(), 0x7EE5L);
        for (int i = cherry ? 4 : 7; i > 0; i--) {
            // крона сягає 8 блоків: з відступом 3 дерево не виходить за вже існуючі чанки
            BlockPos p = world.getTopSolidOrLiquidBlock(corner.add(3 + rand.nextInt(10), 0, 3 + rand.nextInt(10)));
            Block ground = world.getBlockState(p.down()).getBlock();
            if (cherry) {
                if (ground == Blocks.GRASS && world.isAirBlock(p)) {
                    ModTrees.grow(ModTrees.Type.CHERRY, ModBlocks.TREE_SAPLINGS[0], world, p, rand);
                }
            } else if ((ground == Blocks.GRASS || ground == Blocks.DIRT || ground == Blocks.CLAY || ground == Blocks.SAND)
                    && world.getBlockState(p.up(2)).getMaterial() != Material.WATER) { // не глибше двох блоків води
                ModTrees.grow(ModTrees.Type.MANGROVE, ModBlocks.TREE_SAPLINGS[1], world, p, rand);
            }
        }
        if (cherry) {
            petals(world, corner, rand);
        }
    }

    private static void petals(World world, BlockPos corner, Random rand) {
        BlockFlowerbed petals = (BlockFlowerbed) ModBlocks.PINK_PETALS;
        for (int i = 0; i < 40; i++) {
            BlockPos p = world.getTopSolidOrLiquidBlock(corner.add(rand.nextInt(16), 0, rand.nextInt(16)));
            if (world.isAirBlock(p) && world.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
                world.setBlockState(p, petals.getDefaultState().withProperty(BlockFlowerbed.FACING, EnumFacing.getHorizontal(rand.nextInt(4)))
                        .withProperty(petals.amount(), 1 + rand.nextInt(4)), 2);
            }
        }
    }
}
