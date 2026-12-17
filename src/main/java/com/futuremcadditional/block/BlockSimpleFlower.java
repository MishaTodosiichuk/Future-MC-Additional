package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Квітка на землі / траві / багні; випадає сама собою. */
public class BlockSimpleFlower extends BlockModBush {
    private final AxisAlignedBB box;

    public BlockSimpleFlower(AxisAlignedBB box) {
        super(Material.PLANTS, SoundType.PLANT);
        this.box = box;
    }

    @Override
    protected boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state) {
        return isGrassSoil(world, below, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return this.box.offset(state.getOffset(source, pos));
    }

    @Override
    public Block.EnumOffsetType getOffsetType() {
        return Block.EnumOffsetType.XZ;
    }
}
