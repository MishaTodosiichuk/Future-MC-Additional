package com.futuremcadditional.world;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.BlockAzalea;
import com.futuremcadditional.block.BlockBigDripleaf;
import com.futuremcadditional.block.BlockCaveVines;
import com.futuremcadditional.block.BlockSmallDripleaf;
import com.futuremcadditional.block.BlockWaterloggable;
import com.futuremcadditional.block.Dripleaf;
import com.futuremcadditional.block.WaterPlants;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Пишні печери (lush_caves): мох, азалії, печерні ліани з ягодами, спорові квітки, глиняні калюжі з краплелистом, а над ними
 * на поверхні — азалія з корінням. Алгоритми й кількості — з 26.x, перераховані на висоту печер 1.12. Біомів під
 * землею в 1.12 немає, тож їх місце — плями шуму. Плями ґрунту сягають 8 блоків від центру, тобто лише готових чанків.
 */
public final class LushCaves {
    private static final AreaNoise AREA = new AreaNoise(0x1054CL, 170.0D);

    /** Висоти печер 1.12; у 26.x спроби рівномірно розкидані по 320 блоках висоти. */
    private static final int MIN_Y = 5, MAX_Y = 56, STEPS = 12;

    private LushCaves() {}

    static boolean isLush(World world, BlockPos pos) {
        return AREA.above(world, pos, ModConfig.lushCavesShare) > 0.0D;
    }

    @SubscribeEvent
    public static void onPopulate(PopulateChunkEvent.Post event) {
        World world = event.getWorld();
        if (!ModConfig.lushCaves || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        BlockPos corner = new BlockPos(event.getChunkX() * 16 + 8, 0, event.getChunkZ() * 16 + 8);
        if (!isLush(world, corner.add(8, 0, 8))) {
            return;
        }
        Random rand = Archaeology.random(world, event.getChunkX(), event.getChunkZ(), 0x1054CL);
        for (int i = 0; i < 20; i++) {
            mossCeiling(world, scan(world, corner, true, rand), rand);
        }
        for (int i = 0; i < 30; i++) {
            BlockPos p = scan(world, corner, true, rand);
            if (p != null) {
                int roll = rand.nextInt(15);
                vines(world, p, 1 + rand.nextInt(roll < 2 ? 20 : roll < 5 ? 3 : 7), rand);
            }
        }
        for (int i = 0; i < 10; i++) {
            clay(world, scan(world, corner, false, rand), rand);
        }
        for (int i = 0; i < 20; i++) {
            mossFloor(world, scan(world, corner, false, rand), rand);
        }
        for (int i = 0; i < 4; i++) {
            BlockPos p = scan(world, corner, true, rand);
            if (p != null && ModBlocks.SPORE_BLOSSOM.canPlaceBlockAt(world, p)) {
                world.setBlockState(p, ModBlocks.SPORE_BLOSSOM.getDefaultState(), 2);
            }
        }
        if (rand.nextInt(4) == 0) {
            azaleaTree(world, scan(world, corner, true, rand), rand);
        }
    }

    /** environment_scan: з випадкової порожньої точки вгору чи вниз до поверхні печери; null — не знайшлося. */
    private static BlockPos scan(World world, BlockPos corner, boolean ceiling, Random rand) {
        // 1..14: пляма сягає 8 блоків, а перевірка сусідів — ще одного; далі чанки можуть бути не готові
        BlockPos p = corner.add(1 + rand.nextInt(14), MIN_Y + rand.nextInt(MAX_Y - MIN_Y + 1), 1 + rand.nextInt(14));
        for (int i = 0; i < STEPS && p.getY() > 1; i++) {
            if (!world.isAirBlock(p)) {
                return null;
            }
            BlockPos next = ceiling ? p.up() : p.down();
            if (world.getBlockState(next).isFullCube()) {
                return p;
            }
            p = next;
        }
        return null;
    }

    private static void mossFloor(World world, BlockPos origin, Random rand) {
        if (origin == null) {
            return;
        }
        for (BlockPos ground : GroundPatch.place(world, origin, ModBlocks.MOSS_BLOCK.getDefaultState(), GroundPatch.MOSS,
                4 + rand.nextInt(4), 4 + rand.nextInt(4), false, 1, 0.0F, 5, 0.3F, rand)) {
            BlockPos p = ground.up();
            if (rand.nextFloat() >= 0.8F || !world.isAirBlock(p)) {
                continue;
            }
            int roll = rand.nextInt(96);
            if (roll < 4) {
                world.setBlockState(p, ModBlocks.FLOWERING_AZALEA.getDefaultState(), 2);
            } else if (roll < 11) {
                world.setBlockState(p, ModBlocks.AZALEA.getDefaultState(), 2);
            } else if (roll < 36) {
                world.setBlockState(p, ModBlocks.MOSS_CARPET.getDefaultState(), 2);
            } else if (roll < 86) {
                world.setBlockState(p, Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS), 2);
            } else if (world.isAirBlock(p.up())) {
                Blocks.DOUBLE_PLANT.placeAt(world, p, BlockDoublePlant.EnumPlantType.GRASS, 2);
            }
        }
    }

    private static void mossCeiling(World world, BlockPos origin, Random rand) {
        if (origin == null) {
            return;
        }
        for (BlockPos ground : GroundPatch.place(world, origin, ModBlocks.MOSS_BLOCK.getDefaultState(), GroundPatch.MOSS,
                4 + rand.nextInt(4), 4 + rand.nextInt(4), true, 1 + rand.nextInt(2), 0.0F, 5, 0.3F, rand)) {
            if (rand.nextFloat() < 0.08F) {
                vines(world, ground.down(), 1 + (rand.nextInt(6) < 5 ? rand.nextInt(4) : 1 + rand.nextInt(7)), rand);
            }
        }
    }

    private static void vines(World world, BlockPos top, int length, Random rand) {
        BlockCaveVines vines = (BlockCaveVines) ModBlocks.CAVE_VINES;
        if (!world.isAirBlock(top) || !vines.canStay(world, top)) {
            return;
        }
        BlockPos p = top;
        for (int i = 0; i < length && p.getY() > 1 && world.isAirBlock(p); i++) {
            world.setBlockState(p, vines.getDefaultState().withProperty(BlockCaveVines.BERRIES, rand.nextInt(5) == 0), 2);
            p = p.down();
        }
    }

    /** Глина: порівну сухої та калюж. Вода стає лише там, де її з усіх боків тримають блоки, тож нікуди не тече. */
    private static void clay(World world, BlockPos origin, Random rand) {
        if (origin == null) {
            return;
        }
        boolean pool = rand.nextBoolean();
        List<BlockPos> surface = GroundPatch.place(world, origin, Blocks.CLAY.getDefaultState(), GroundPatch.LUSH,
                4 + rand.nextInt(4), 4 + rand.nextInt(4), false, 3, 0.8F, pool ? 5 : 2, 0.7F, rand);
        if (pool) {
            Set<BlockPos> water = new HashSet<>();
            for (BlockPos p : surface) {
                if (holds(world, p)) {
                    water.add(p);
                }
            }
            for (BlockPos p : water) {
                world.setBlockState(p, Blocks.WATER.getDefaultState(), 2);
            }
            surface.retainAll(water);
        }
        for (BlockPos p : surface) {
            if (rand.nextFloat() < (pool ? 0.1F : 0.05F)) {
                dripleaf(world, pool ? p : p.up(), rand);
            }
        }
    }

    private static boolean holds(World world, BlockPos p) {
        for (EnumFacing f : EnumFacing.VALUES) {
            if (f != EnumFacing.UP) {
                BlockPos q = p.offset(f);
                if (world.getBlockState(q).getBlockFaceShape(world, q, f.getOpposite()) != BlockFaceShape.SOLID) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean water(World world, BlockPos p) {
        return WaterPlants.isWaterSource(world.getBlockState(p));
    }

    private static void dripleaf(World world, BlockPos p, Random rand) {
        EnumFacing facing = EnumFacing.Plane.HORIZONTAL.random(rand);
        if (rand.nextInt(5) == 0) {
            boolean wet = water(world, p);
            if ((wet || world.isAirBlock(p)) && world.isAirBlock(p.up())) {
                IBlockState small = ModBlocks.SMALL_DRIPLEAF.getDefaultState().withProperty(BlockBigDripleaf.FACING, facing);
                world.setBlockState(p, small.withProperty(BlockSmallDripleaf.HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
                        .withProperty(BlockWaterloggable.WATERLOGGED, wet), 2);
                world.setBlockState(p.up(), small.withProperty(BlockSmallDripleaf.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
            }
            return;
        }
        int stems = rand.nextInt(3) < 2 ? rand.nextInt(5) : 0, room = 0;
        while (room <= stems && (world.isAirBlock(p.up(room)) || water(world, p.up(room)))) {
            room++;
        }
        for (int i = 0; i < room; i++) {
            BlockPos q = p.up(i);
            boolean wet = water(world, q);
            world.setBlockState(q, i == room - 1 ? Dripleaf.head(wet, facing) : Dripleaf.stem(wet, facing), 2);
        }
    }

    /** Азалія на поверхні, від якої коріння в земляному стовпі тягнеться до стелі печери: так пишну печеру видно згори. */
    private static void azaleaTree(World world, BlockPos ceiling, Random rand) {
        if (ceiling == null) {
            return;
        }
        BlockPos top = world.getTopSolidOrLiquidBlock(ceiling);
        IBlockState here = world.getBlockState(top);
        Block ground = world.getBlockState(top.down()).getBlock();
        if (ground != Blocks.GRASS && ground != Blocks.DIRT || here.getMaterial().isLiquid() || !here.getBlock().isReplaceable(world, top)) {
            return;
        }
        ((BlockAzalea) ModBlocks.AZALEA).grow(world, rand, top, ModBlocks.AZALEA.getDefaultState());
        if (world.getBlockState(top).getBlock() != Blocks.LOG) {
            return; // дереву забракло місця
        }
        IBlockState rooted = ModBlocks.ROOTED_DIRT.getDefaultState();
        for (int y = ceiling.getY() + 1; y < top.getY(); y++) {
            BlockPos p = new BlockPos(ceiling.getX(), y, ceiling.getZ());
            for (int i = 0; i < 20; i++) {
                BlockPos q = p.add(rand.nextInt(3) - rand.nextInt(3), 0, rand.nextInt(3) - rand.nextInt(3));
                IBlockState s = world.getBlockState(q);
                if (s.getBlock() != Blocks.GRASS && GroundPatch.LUSH.test(s)) {
                    world.setBlockState(q, rooted, 2);
                }
            }
        }
        for (int i = 0; i < 20; i++) {
            BlockPos q = ceiling.add(rand.nextInt(3) - rand.nextInt(3), rand.nextInt(2) - rand.nextInt(2), rand.nextInt(3) - rand.nextInt(3));
            if (world.isAirBlock(q) && ModBlocks.HANGING_ROOTS.canPlaceBlockAt(world, q)) {
                world.setBlockState(q, ModBlocks.HANGING_ROOTS.getDefaultState(), 2);
            }
        }
    }
}
