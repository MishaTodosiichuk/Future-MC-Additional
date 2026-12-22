package com.futuremcadditional.world;

import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockCreakingHeart;
import com.futuremcadditional.block.BlockFlowerbed;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenBush;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Гаї з дерев 26.x: вишні в горах, мангри на болотах, бліді дуби в темному лісі, тополі в плямистому лісі.
 * Решти біомів 26.x у 1.12 немає, тож їхній гай — це пляма плавного шуму всередині ванільного біому. Дерева ті самі, що й
 * із саджанців (ModTrees).
 */
public final class GroveGenerator {
    private static final AreaNoise AREA = new AreaNoise(0x64085L, 110.0D);
    /** Плямистий ліс 26.x — повноцінний біом, тож його плями більші. */
    private static final AreaNoise POPLAR_AREA = poplarArea();

    static AreaNoise poplarArea() {
        return new AreaNoise(0xDA991EDL, 200.0D);
    }

    private enum Grove { CHERRY, MANGROVE, PALE_OAK, POPLAR }

    private GroveGenerator() {}

    private static Grove kind(Biome b) {
        if (b == Biomes.EXTREME_HILLS || b == Biomes.EXTREME_HILLS_WITH_TREES || b == Biomes.EXTREME_HILLS_EDGE
                || b == Biomes.MUTATED_EXTREME_HILLS || b == Biomes.MUTATED_EXTREME_HILLS_WITH_TREES) {
            return ModConfig.cherryGroves ? Grove.CHERRY : null;
        }
        if (b == Biomes.SWAMPLAND || b == Biomes.MUTATED_SWAMPLAND) {
            return ModConfig.mangroves ? Grove.MANGROVE : null;
        }
        if (b == Biomes.ROOFED_FOREST || b == Biomes.MUTATED_ROOFED_FOREST) {
            return ModConfig.paleGardens ? Grove.PALE_OAK : null;
        }
        if (b == BiomeDappledForest.INSTANCE || b == Biomes.PLAINS && !ModConfig.dappledForest) {
            return ModConfig.poplarGroves ? Grove.POPLAR : null;
        }
        return null;
    }

    /** Який гай займає область заповнення чанка; null — ніякий. */
    private static Grove at(World world, int chunkX, int chunkZ) {
        if (world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT) {
            return null;
        }
        return at(world, new BlockPos(chunkX * 16 + 16, 0, chunkZ * 16 + 16));
    }

    private static Grove at(World world, BlockPos pos) {
        Biome biome = world.getBiome(pos);
        Grove grove = kind(biome);
        if (grove == null || biome == BiomeDappledForest.INSTANCE) {
            return grove; // біом уже визначив, де гай
        }
        double above = grove == Grove.POPLAR ? POPLAR_AREA.above(world, pos, ModConfig.poplarGrovesShare)
                : AREA.above(world, pos, grove == Grove.PALE_OAK ? ModConfig.paleGardensShare
                        : grove == Grove.CHERRY ? ModConfig.cherryGrovesShare : ModConfig.grovesShare);
        return above > 0.0D ? grove : null;
    }

    /** У лісових гаях ванільні дерева поступаються місцем: інакше для наших не лишилося б просвітів (TERRAIN_GEN_BUS). */
    public static final class VanillaTrees {
        private VanillaTrees() {}

        @SubscribeEvent
        public static void onDecorate(DecorateBiomeEvent.Decorate event) {
            if (event.getType() != DecorateBiomeEvent.Decorate.EventType.TREE) {
                return;
            }
            Grove grove = at(event.getWorld(), event.getChunkPos().x, event.getChunkPos().z);
            if (grove == Grove.PALE_OAK || grove == Grove.POPLAR) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    @SubscribeEvent
    public static void onPopulate(PopulateChunkEvent.Post event) {
        World world = event.getWorld();
        Grove grove = at(world, event.getChunkX(), event.getChunkZ());
        if (grove == null) {
            return;
        }
        BlockPos corner = new BlockPos(event.getChunkX() * 16 + 8, 0, event.getChunkZ() * 16 + 8);
        Random rand = Archaeology.random(world, event.getChunkX(), event.getChunkZ(), 0x7EE5L);
        switch (grove) {
            case CHERRY:
                for (int i = 0; i < 4; i++) {
                    BlockPos p = spot(world, corner, rand);
                    if (onGrass(world, p)) {
                        ModTrees.grow(ModTrees.Type.CHERRY, ModBlocks.TREE_SAPLINGS[0], world, p, rand);
                    }
                }
                flowerbed(world, corner, (BlockFlowerbed) ModBlocks.PINK_PETALS, 40, rand);
                break;
            case MANGROVE:
                for (int i = 0; i < 7; i++) {
                    BlockPos p = spot(world, corner, rand);
                    Block ground = world.getBlockState(p.down()).getBlock();
                    if ((ground == Blocks.GRASS || ground == Blocks.DIRT || ground == Blocks.CLAY || ground == Blocks.SAND)
                            && world.getBlockState(p.up(2)).getMaterial() != Material.WATER) { // не глибше двох блоків води
                        ModTrees.grow(ModTrees.Type.MANGROVE, ModBlocks.TREE_SAPLINGS[1], world, p, rand);
                    }
                }
                break;
            case PALE_OAK:
                paleGarden(world, corner, rand);
                break;
            default:
                if (!event.isHasVillageGenerated()) { // на рівнинах стоять села: не садити дерева в хати
                    dappledForest(world, corner, rand);
                    redShrub(world, corner, rand);
                }
                break;
        }
    }

    /** Крона сягає 8 блоків: з відступом 3 дерево не виходить за вже існуючі чанки. */
    private static BlockPos spot(World world, BlockPos corner, Random rand) {
        return world.getTopSolidOrLiquidBlock(corner.add(3 + rand.nextInt(10), 0, 3 + rand.nextInt(10)));
    }

    /** Трава під ногами; низька рослинність на місці дерева не заважає. */
    private static boolean onGrass(World world, BlockPos p) {
        IBlockState here = world.getBlockState(p);
        return world.getBlockState(p.down()).getBlock() == Blocks.GRASS && !here.getMaterial().isLiquid()
                && here.getBlock().isReplaceable(world, p);
    }

    /** Блідий сад: дуби 2×2, плями блідого моху, зрідка — очоцвіти (вдень закриті). */
    private static void paleGarden(World world, BlockPos corner, Random rand) {
        Block sapling = ModBlocks.TREE_SAPLINGS[2];
        for (int i = 0; i < 16; i++) { // сітка 4×4, як у темному лісі
            BlockPos base = world.getTopSolidOrLiquidBlock(corner.add(1 + i % 4 * 4 + rand.nextInt(3), 0, 1 + i / 4 * 4 + rand.nextInt(3)));
            boolean fits = true;
            for (BlockPos q : BlockPos.getAllInBox(base, base.add(1, 0, 1))) {
                fits &= onGrass(world, q);
            }
            if (!fits) {
                continue;
            }
            for (BlockPos q : BlockPos.getAllInBox(base, base.add(1, 0, 1))) {
                world.setBlockState(q, sapling.getDefaultState(), 2);
            }
            ModTrees.grow(ModTrees.Type.PALE_OAK, sapling, world, base, rand);
            for (BlockPos q : BlockPos.getAllInBox(base, base.add(1, 0, 1))) {
                if (world.getBlockState(q).getBlock() == sapling) {
                    world.setBlockState(q, Blocks.AIR.getDefaultState(), 2); // дереву забракло місця
                }
            }
            if (rand.nextInt(10) == 0) { // як pale_oak_creaking у 26.x: серце в стовбурі кожного десятого дуба
                creakingHeart(world, base, rand);
            }
        }
        BlockPos p = world.getTopSolidOrLiquidBlock(corner.add(4 + rand.nextInt(8), 0, 4 + rand.nextInt(8)));
        for (BlockPos ground : GroundPatch.place(world, p, ModBlocks.PALE_MOSS_BLOCK.getDefaultState(), GroundPatch.MOSS,
                2 + rand.nextInt(3), 2 + rand.nextInt(3), false, 1, 0.0F, 5, 0.75F, rand)) {
            BlockPos q = ground.up();
            if (rand.nextFloat() >= 0.3F || !world.isAirBlock(q)) {
                continue;
            }
            int roll = rand.nextInt(60);
            if (roll < 25) {
                world.setBlockState(q, ModBlocks.PALE_MOSS_CARPET.getDefaultState(), 2);
            } else if (roll < 50) {
                world.setBlockState(q, Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS), 2);
            } else if (world.isAirBlock(q.up())) {
                Blocks.DOUBLE_PLANT.placeAt(world, q, BlockDoublePlant.EnumPlantType.GRASS, 2);
            }
        }
        if (rand.nextInt(8) == 0) {
            BlockPos center = corner.add(rand.nextInt(16), 0, rand.nextInt(16));
            for (int i = 0; i < 24; i++) {
                BlockPos q = world.getTopSolidOrLiquidBlock(center.add(rand.nextInt(8) - rand.nextInt(8), 0, rand.nextInt(8) - rand.nextInt(8)));
                if (world.isAirBlock(q) && world.getBlockState(q.down()).getBlock() == Blocks.GRASS) {
                    world.setBlockState(q, ModBlocks.CLOSED_EYEBLOSSOM.getDefaultState(), 2);
                }
            }
        }
    }

    /** Серце скрипня замість колоди стовбура, між двома колодами (як CreakingHeartDecorator). */
    static boolean creakingHeart(World world, BlockPos base, Random rand) {
        java.util.List<BlockPos> spots = new java.util.ArrayList<>();
        for (BlockPos q : BlockPos.getAllInBox(base.up(), base.add(1, 12, 1))) {
            if (BlockCreakingHeart.paleLog(world.getBlockState(q), EnumFacing.Axis.Y)
                    && BlockCreakingHeart.paleLog(world.getBlockState(q.up()), EnumFacing.Axis.Y)
                    && BlockCreakingHeart.paleLog(world.getBlockState(q.down()), EnumFacing.Axis.Y)) {
                spots.add(q.toImmutable());
            }
        }
        if (spots.isEmpty()) {
            return false;
        }
        BlockPos p = spots.get(rand.nextInt(spots.size()));
        world.setBlockState(p, ModBlocks.CREAKING_HEART.getDefaultState().withProperty(BlockCreakingHeart.STATE, BlockCreakingHeart.State.DORMANT), 2);
        world.scheduleUpdate(p, ModBlocks.CREAKING_HEART, 20); // уночі одразу прокинеться
        return true;
    }

    /** Плямистий ліс 26.x: 6 спроб на чанк — тополі трьох кольорів, повалені стовбури, зрідка ялина. */
    private static void dappledForest(World world, BlockPos corner, Random rand) {
        for (int i = 0; i < 6; i++) {
            // крона сягає 7 блоків, повалений стовбур — теж, тож підходить будь-яке місце області
            BlockPos p = world.getTopSolidOrLiquidBlock(corner.add(rand.nextInt(16), 0, rand.nextInt(16)));
            if (!onGrass(world, p) || at(world, p) != Grove.POPLAR || AbandonedCamps.reserved(world, p)) {
                continue;
            }
            int roll = rand.nextInt(677);
            if (roll < 530) {
                ModTrees.poplar(ModBlocks.TREE_SAPLINGS[3], world, p, ModBlocks.POPLAR_LEAVES[roll < 200 ? 2 : roll < 440 ? 1 : 0], rand);
                if (!world.getBlockState(p).getBlock().isReplaceable(world, p)) {
                    litter(world, p, 4, 96, 3, rand);
                    litter(world, p, 2, 150, 4, rand);
                }
            } else if (roll < 557) {
                new WorldGenTaiga2(false).generate(world, rand, p);
            } else {
                ModTrees.fallenPoplar(world, p, rand);
            }
        }
        if (rand.nextInt(2) == 0) {
            new WorldGenBush(Blocks.BROWN_MUSHROOM).generate(world, rand,
                    world.getHeight(corner.add(rand.nextInt(16), 0, rand.nextInt(16))));
        }
    }

    /** patch_red_shrub: до восьми кущиків навколо випадкової точки. */
    private static void redShrub(World world, BlockPos corner, Random rand) {
        BlockPos center = corner.add(rand.nextInt(16), 0, rand.nextInt(16));
        for (int i = 0; i < 8; i++) {
            BlockPos p = world.getTopSolidOrLiquidBlock(center.add(rand.nextInt(8) - rand.nextInt(8), 0, rand.nextInt(8) - rand.nextInt(8)));
            if (world.isAirBlock(p) && ModBlocks.RED_SHRUB.canPlaceBlockAt(world, p)) {
                world.setBlockState(p, ModBlocks.RED_SHRUB.getDefaultState(), 2);
            }
        }
    }

    /** PlaceOnGroundDecorator: опале листя навколо стовбура, до двох блоків вище чи нижче. */
    private static void litter(World world, BlockPos trunk, int radius, int tries, int maxAmount, Random rand) {
        BlockFlowerbed plant = (BlockFlowerbed) ModBlocks.LEAF_LITTER;
        for (int i = 0; i < tries; i++) {
            BlockPos p = trunk.add(rand.nextInt(radius * 2 + 1) - radius, rand.nextInt(5) - 1, rand.nextInt(radius * 2 + 1) - radius);
            if (!world.isAirBlock(p)) {
                continue;
            }
            Block ground = world.getBlockState(p.down()).getBlock();
            if (ground == Blocks.GRASS || ground == Blocks.DIRT) {
                world.setBlockState(p, plant.getDefaultState().withProperty(BlockFlowerbed.FACING, EnumFacing.getHorizontal(rand.nextInt(4)))
                        .withProperty(plant.amount(), 1 + rand.nextInt(maxAmount)), 2);
            }
        }
    }

    private static void flowerbed(World world, BlockPos corner, BlockFlowerbed plant, int tries, Random rand) {
        for (int i = 0; i < tries; i++) {
            BlockPos p = world.getTopSolidOrLiquidBlock(corner.add(rand.nextInt(16), 0, rand.nextInt(16)));
            if (world.isAirBlock(p) && world.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
                world.setBlockState(p, plant.getDefaultState().withProperty(BlockFlowerbed.FACING, EnumFacing.getHorizontal(rand.nextInt(4)))
                        .withProperty(plant.amount(), 1 + rand.nextInt(4)), 2);
            }
        }
    }
}
