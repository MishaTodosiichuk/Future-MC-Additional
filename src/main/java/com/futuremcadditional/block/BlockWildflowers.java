package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Польові квіти: 1-4 у блоці; кістяне борошно додає квітку, а на повному блоці дає ще один предмет. */
public class BlockWildflowers extends BlockFlowerbed implements IGrowable {
    public static final PropertyInteger FLOWER_AMOUNT = PropertyInteger.create("flower_amount", 1, 4);

    public BlockWildflowers() {
        super(Material.PLANTS, SoundType.PLANT, BlockCandle.box(0, 0, 0, 16, 3, 16));
    }

    @Override
    public PropertyInteger amount() {
        return FLOWER_AMOUNT;
    }

    @Override
    protected boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state) {
        return isGrassSoil(world, below, state);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        int n = state.getValue(FLOWER_AMOUNT);
        if (n < 4) {
            world.setBlockState(pos, state.withProperty(FLOWER_AMOUNT, n + 1), 2);
        } else {
            spawnAsEntity(world, pos, new ItemStack(this));
        }
    }
}
