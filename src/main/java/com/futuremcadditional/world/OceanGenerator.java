package com.futuremcadditional.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockCoralWallFan;
import com.futuremcadditional.block.BlockKelp;
import com.futuremcadditional.block.BlockSeaPickle;
import com.futuremcadditional.block.BlockTallSeagrass;
import com.futuremcadditional.block.BlockWaterloggable;
import com.futuremcadditional.block.WaterPlants;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Океанська рослинність і коралові рифи за алгоритмами 26.x (kelp, seagrass, sea_pickle, coral_tree / claw / mushroom).
 * Теплого океану в 1.12 немає, тож «теплі» ділянки звичайного океану визначає плавний шум: там рифи й морські огірки,
 * деінде — ламінарія. Усе — у межах чанків, що вже існують; блоки ставляться без оновлення сусідів.
 */
public final class OceanGenerator {
    private static final AreaNoise WARM = new AreaNoise(0x57A12L, 500.0D);
    private static final AreaNoise KELP = new AreaNoise(0x4E1BL, 80.0D);

    private OceanGenerator() {}

    /** Наскільки тепла ця ділянка океану: > 0 — риф. */
    private static double warmth(World world, BlockPos pos) {
        double warm = WARM.above(world, pos, ModConfig.coralReefsShare);
        return warm > 0.0D && nearSnow(world, pos) ? 0.0D : warm;
    }

    /**
     * Чи є снігові біоми ближче ніж за 200 блоків. Океан у 1.12 один на всі широти, тож про холод судимо з берегів.
     * Питаємо генератор біомів, а не світ: чанки при цьому не завантажуються.
     */
    private static boolean nearSnow(World world, BlockPos pos) {
        for (int r = 0; r <= 192; r += 64) {
            for (int i = 0; i < (r == 0 ? 1 : 8); i++) {
                double a = Math.PI * i / 4.0D;
                BlockPos p = pos.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                if (isFrozen(world.getBiomeProvider().getBiome(p, Biomes.PLAINS))) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean isOcean(Biome biome) {
        return BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN);
    }

    static boolean isWarm(World world, BlockPos pos) {
        Biome biome = world.getBiome(pos);
        return isOcean(biome) && !isFrozen(biome) && warmth(world, pos) > 0.0D;
    }

    private static boolean isFrozen(Biome biome) {
        return biome == Biomes.FROZEN_OCEAN || biome.isSnowyBiome() || biome.getDefaultTemperature() < 0.15F;
    }

    @SubscribeEvent(priority = EventPriority.LOW) // після руїн (OceanRuins)
    public static void onPopulate(PopulateChunkEvent.Post event) {
        World world = event.getWorld();
        if (!ModConfig.oceanPlants && !ModConfig.coralReefs || world.provider.getDimension() != 0
                || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        BlockPos corner = new BlockPos(event.getChunkX() * 16 + 8, 0, event.getChunkZ() * 16 + 8);
        BlockPos middle = corner.add(8, 0, 8);
        Biome biome = world.getBiome(middle);
        if (!isOcean(biome) || isFrozen(biome)) {
            return;
        }
        Random rand = Archaeology.random(world, event.getChunkX(), event.getChunkZ(), 0x0CEA7L);
        double warm = warmth(world, middle);
        if (warm > 0.0D && ModConfig.coralReefs) {
            int reefs = 1 + (int) (warm * 16.0D);
            for (int i = 0; i < reefs; i++) {
                coral(world, floor(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16))), rand);
            }
            if (rand.nextInt(16) == 0) {
                pickles(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16)), rand);
            }
        }
        if (ModConfig.oceanPlants) {
            seagrass(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16)), biome == Biomes.DEEP_OCEAN ? 0.8F : 0.3F, rand);
            double k = KELP.above(world, middle, 50);
            if (warm <= 0.0D && k > 0.0D) {
                for (int i = (int) Math.ceil(k * 80.0D * ModConfig.oceanPlantsDensity / 100.0D); i > 0; i--) {
                    kelp(world, floor(world, corner.add(rand.nextInt(16), 0, rand.nextInt(16))), rand);
                }
            }
        }
    }

    /** Перший блок над дном (вода чи повітря). */
    static BlockPos floor(World world, BlockPos column) {
        return world.getTopSolidOrLiquidBlock(column);
    }

    private static boolean water(World world, BlockPos pos) {
        return WaterPlants.isWaterSource(world.getBlockState(pos));
    }

    /** Зсув з трикутним розподілом -7…7, як trapezoid у 26.x. */
    private static BlockPos spread(BlockPos c, Random rand) {
        return c.add(rand.nextInt(8) - rand.nextInt(8), 0, rand.nextInt(8) - rand.nextInt(8));
    }

    private static void seagrass(World world, BlockPos center, float tallChance, Random rand) {
        for (int i = 48 * ModConfig.oceanPlantsDensity / 100; i > 0; i--) {
            BlockPos p = floor(world, spread(center, rand));
            if (!water(world, p) || !WaterPlants.hasSolidTop(world, p.down())) {
                continue;
            }
            if (rand.nextFloat() < tallChance) {
                if (water(world, p.up())) {
                    IBlockState tall = ModBlocks.TALL_SEAGRASS.getDefaultState();
                    world.setBlockState(p, tall.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 2);
                    world.setBlockState(p.up(), tall.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
                }
            } else {
                world.setBlockState(p, ModBlocks.SEAGRASS.getDefaultState(), 2);
            }
        }
    }

    /** Стебло 1–10 блоків, не до самої поверхні. Кінчик дорослий: далі не росте, доки його не зрізати. */
    private static void kelp(World world, BlockPos p, Random rand) {
        if (!water(world, p) || !WaterPlants.hasSolidTop(world, p.down())) {
            return;
        }
        int height = 1 + rand.nextInt(10);
        IBlockState body = ModBlocks.KELP.getDefaultState();
        for (int i = 0; i < height && water(world, p) && water(world, p.up()); i++) {
            boolean last = i == height - 1 || !water(world, p.up(2));
            world.setBlockState(p, last ? body.withProperty(BlockKelp.GROWN, true) : body, 2);
            if (last) {
                return;
            }
            p = p.up();
        }
    }

    private static void pickles(World world, BlockPos center, Random rand) {
        for (int i = 0; i < 20; i++) {
            BlockPos p = floor(world, spread(center, rand));
            if (water(world, p) && WaterPlants.hasSolidTop(world, p.down())) {
                world.setBlockState(p, pickle(rand), 2);
            }
        }
    }

    private static IBlockState wet(Block block) {
        return block.getDefaultState().withProperty(BlockWaterloggable.WATERLOGGED, true);
    }

    private static IBlockState pickle(Random rand) {
        return wet(ModBlocks.SEA_PICKLE).withProperty(BlockSeaPickle.PICKLES, 1 + rand.nextInt(4));
    }

    // ---- корали: CoralFeature і його форми у 26.x ----
    private static void coral(World world, BlockPos origin, Random rand) {
        if (!water(world, origin)) {
            return;
        }
        IBlockState block = ModBlocks.CORAL_BLOCKS[rand.nextInt(ModBlocks.CORAL_BLOCKS.length)].getDefaultState();
        switch (rand.nextInt(3)) {
            case 0: tree(world, origin, block, rand); break;
            case 1: claw(world, origin, block, rand); break;
            default: mushroom(world, origin, block, rand); break;
        }
    }

    private static boolean isCoralPlant(IBlockState state) {
        return Arrays.asList(ModBlocks.CORAL_PLANTS).contains(state.getBlock()) || Arrays.asList(ModBlocks.CORAL_FANS).contains(state.getBlock());
    }

    private static boolean coralBlock(World world, BlockPos pos, IBlockState block, Random rand) {
        BlockPos above = pos.up();
        if (!water(world, pos) && !isCoralPlant(world.getBlockState(pos)) || !water(world, above)) {
            return false;
        }
        world.setBlockState(pos, block, 2);
        if (rand.nextFloat() < 0.25F) {
            Block[] kind = rand.nextBoolean() ? ModBlocks.CORAL_PLANTS : ModBlocks.CORAL_FANS;
            world.setBlockState(above, wet(kind[rand.nextInt(kind.length)]), 2);
        } else if (rand.nextFloat() < 0.05F) {
            world.setBlockState(above, pickle(rand), 2);
        }
        for (EnumFacing f : EnumFacing.HORIZONTALS) {
            if (rand.nextFloat() < 0.2F && water(world, pos.offset(f))) {
                world.setBlockState(pos.offset(f), wet(ModBlocks.CORAL_WALL_FANS[rand.nextInt(ModBlocks.CORAL_WALL_FANS.length)])
                        .withProperty(BlockCoralWallFan.FACING, f), 2);
            }
        }
        return true;
    }

    private static void tree(World world, BlockPos origin, IBlockState block, Random rand) {
        BlockPos p = origin;
        int trunk = 1 + rand.nextInt(3);
        for (int i = 0; i < trunk; i++) {
            if (!coralBlock(world, p, block, rand)) {
                return;
            }
            p = p.up();
        }
        List<EnumFacing> dirs = new ArrayList<>(Arrays.asList(EnumFacing.HORIZONTALS));
        Collections.shuffle(dirs, rand);
        for (EnumFacing dir : dirs.subList(0, 2 + rand.nextInt(3))) {
            BlockPos q = p.offset(dir);
            int length = 2 + rand.nextInt(5), straight = 0;
            for (int i = 0; i < length && coralBlock(world, q, block, rand); i++) {
                straight++;
                q = q.up();
                if (i == 0 || straight >= 2 && rand.nextFloat() < 0.25F) {
                    q = q.offset(dir);
                    straight = 0;
                }
            }
        }
    }

    private static void claw(World world, BlockPos origin, IBlockState block, Random rand) {
        if (!coralBlock(world, origin, block, rand)) {
            return;
        }
        EnumFacing dir = EnumFacing.Plane.HORIZONTAL.random(rand);
        List<EnumFacing> sides = new ArrayList<>(Arrays.asList(dir, dir.rotateY(), dir.rotateYCCW()));
        Collections.shuffle(sides, rand);
        for (EnumFacing side : sides.subList(0, 2 + rand.nextInt(2))) {
            BlockPos p = origin.offset(side);
            int first = 1 + rand.nextInt(2), length;
            EnumFacing move;
            if (side == dir) {
                move = dir;
                length = 2 + rand.nextInt(3);
            } else {
                p = p.up();
                move = rand.nextBoolean() ? side : EnumFacing.UP;
                length = 3 + rand.nextInt(3);
            }
            for (int i = 0; i < first && coralBlock(world, p, block, rand); i++) {
                p = p.offset(move);
            }
            p = p.offset(move.getOpposite()).up();
            for (int i = 0; i < length; i++) {
                p = p.offset(dir);
                if (!coralBlock(world, p, block, rand)) {
                    break;
                }
                if (rand.nextFloat() < 0.25F) {
                    p = p.up();
                }
            }
        }
    }

    private static void mushroom(World world, BlockPos origin, IBlockState block, Random rand) {
        int h = 3 + rand.nextInt(3), w = 3 + rand.nextInt(3), d = 3 + rand.nextInt(3), sink = 1 + rand.nextInt(3);
        for (int x = 0; x <= w; x++) {
            for (int y = 0; y <= h; y++) {
                for (int z = 0; z <= d; z++) {
                    boolean ex = x == 0 || x == w, ey = y == 0 || y == h, ez = z == 0 || z == d;
                    boolean edge = ex && ey || ex && ez || ey && ez;
                    if (!edge && (ex || ey || ez) && rand.nextFloat() >= 0.1F) {
                        coralBlock(world, origin.add(x, y - sink, z), block, rand);
                    }
                }
            }
        }
    }
}
