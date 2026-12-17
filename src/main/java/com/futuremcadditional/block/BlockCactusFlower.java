package com.futuremcadditional.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Квітка кактуса: на кактусі, ріллі або будь-якому верху, що тримає по центру (сама виростає на кактусах). */
public class BlockCactusFlower extends BlockModBush {
    private static final AxisAlignedBB AABB = BlockCandle.box(1, 0, 1, 15, 12, 15);

    public BlockCactusFlower() {
        super(Material.PLANTS, SoundType.PLANT);
    }

    @Override
    protected boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state) {
        if (state.getBlock() == Blocks.CACTUS || state.getBlock() == Blocks.FARMLAND) {
            return true;
        }
        BlockFaceShape s = state.getBlockFaceShape(world, below, EnumFacing.UP);
        return s != BlockFaceShape.UNDEFINED && s != BlockFaceShape.BOWL;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }
}
