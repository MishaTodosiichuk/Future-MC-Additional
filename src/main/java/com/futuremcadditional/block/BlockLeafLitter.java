package com.futuremcadditional.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Опале листя: 1-4 частини, лежить на будь-якому твердому верху. Колір — з мапи сухого листя біому. */
public class BlockLeafLitter extends BlockFlowerbed {
    public static final PropertyInteger SEGMENT_AMOUNT = PropertyInteger.create("segment_amount", 1, 4);

    public BlockLeafLitter() {
        super(Material.PLANTS, SoundType.PLANT, BlockCandle.box(0, 0, 0, 16, 1, 16));
    }

    @Override
    public PropertyInteger amount() {
        return SEGMENT_AMOUNT;
    }

    @Override
    protected boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state) {
        return state.getBlockFaceShape(world, below, EnumFacing.UP) == BlockFaceShape.SOLID;
    }
}
