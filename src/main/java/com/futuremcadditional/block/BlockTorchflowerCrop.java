package com.futuremcadditional.block;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Посів смолоскипника: дві стадії на ріллі, далі розпускається у квітку (як у ванілі). */
public class BlockTorchflowerCrop extends BlockCrops {
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 2);
    private static final AxisAlignedBB[] AABB = { BlockCandle.box(5, 0, 5, 11, 6, 11), BlockCandle.box(5, 0, 5, 11, 10, 11),
            BlockCandle.box(5, 0, 5, 11, 10, 11) };

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AGE);
    }

    @Override
    protected PropertyInteger getAgeProperty() {
        return AGE;
    }

    @Override
    public int getMaxAge() {
        return 2;
    }

    /** Стадія 2 — це вже квітка. Через withAge проходять і природний ріст, і кістяне борошно. */
    @Override
    public IBlockState withAge(int age) {
        return age >= 2 ? ModBlocks.TORCHFLOWER.getDefaultState() : super.withAge(age);
    }

    @Override
    protected int getBonemealAgeIncrease(World world) {
        return 1;
    }

    @Override
    protected Item getSeed() {
        return ModBlocks.TORCHFLOWER_SEEDS;
    }

    @Override
    protected Item getCrop() {
        return ModBlocks.TORCHFLOWER_SEEDS;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB[Math.min(state.getValue(AGE), 2)];
    }
}
