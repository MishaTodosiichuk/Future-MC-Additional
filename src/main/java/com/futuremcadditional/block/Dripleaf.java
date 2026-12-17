package com.futuremcadditional.block;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Спільне для великого й малого краплелиста. */
public final class Dripleaf {
    private Dripleaf() {}

    /** Ґрунт великого краплелиста: глина, мох, земля / трава / рілля, багно. */
    public static boolean isBigSoil(IBlockAccess world, BlockPos below, IBlockState state) {
        return state.getBlock() == Blocks.CLAY || BlockModBush.isGrassSoil(world, below, state);
    }

    public static boolean isHead(IBlockState s) {
        return s.getBlock() instanceof BlockBigDripleaf;
    }

    public static boolean isStem(IBlockState s) {
        return s.getBlock() == ModBlocks.BIG_DRIPLEAF_STEM;
    }

    /** Голова (листок) великого краплелиста: у воді — окремий блок, бо в метаданих немає місця. */
    public static IBlockState head(boolean water, EnumFacing facing) {
        Block b = water ? ModBlocks.BIG_DRIPLEAF_WATERLOGGED : ModBlocks.BIG_DRIPLEAF;
        return b.getDefaultState().withProperty(BlockBigDripleaf.FACING, facing)
                .withProperty(BlockWaterloggable.WATERLOGGED, water);
    }

    public static IBlockState stem(boolean water, EnumFacing facing) {
        return ModBlocks.BIG_DRIPLEAF_STEM.getDefaultState().withProperty(BlockBigDripleaf.FACING, facing)
                .withProperty(BlockWaterloggable.WATERLOGGED, water);
    }

    /** Вода в цій клітинці: джерело води або наш блок "у воді". */
    public static boolean hasWater(IBlockState s) {
        return WaterPlants.isWaterSource(s)
                || s.getBlock() instanceof BlockWaterloggable && s.getValue(BlockWaterloggable.WATERLOGGED);
    }
}
