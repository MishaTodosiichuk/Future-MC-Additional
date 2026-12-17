package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.common.IPlantable;

/** Багно: у ньому трохи грузнеш (зіткнення на 14/16 висоти), на ньому ростуть рослини, як на землі. */
public class BlockMud extends Block {
    private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0, 0, 0, 1, 14 / 16D, 1);

    public BlockMud() {
        super(Material.GROUND, MapColor.CYAN_STAINED_HARDENED_CLAY);
        this.setSoundType(SoundType.SLIME);
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return COLLISION;
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing direction, IPlantable plantable) {
        return plantable.getPlantType(world, pos.offset(direction)) == EnumPlantType.Plains
                || super.canSustainPlant(state, world, pos, direction, plantable);
    }
}
