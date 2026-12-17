package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.common.IPlantable;

/** Вкорінена земля: тримає рослини як земля; кістяне борошно вирощує під нею висяче коріння; мотика — земля + коріння. */
public class BlockRootedDirt extends ModBlock implements IGrowable {
    public BlockRootedDirt() {
        super(Material.GROUND, MapColor.DIRT, SoundType.GROUND);
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing direction, IPlantable plantable) {
        EnumPlantType t = plantable.getPlantType(world, pos.offset(direction));
        return t == EnumPlantType.Plains || super.canSustainPlant(state, world, pos, direction, plantable);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return world.isAirBlock(pos.down());
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        BlockPos below = pos.down();
        if (world.isAirBlock(below)) {
            world.setBlockState(below, ModBlocks.HANGING_ROOTS.getDefaultState(), 3);
        }
    }
}
