package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.world.ModTrees;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Мангрова пропагула (26.x): звичайний саджанець на землі або звисає з мангрового листя (hanging) і дозріває
 * (age 0-4). Звисаюча з'являється від кісткового борошна на листі та на деревах, що виросли; випадає лише дозріла.
 * meta: звисаюча — 8 | age, інакше — STAGE.
 */
public class BlockMangrovePropagule extends BlockModSapling {
    public static final PropertyBool HANGING = PropertyBool.create("hanging");
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 4);
    private static final AxisAlignedBB[] HANGING_AABB = {
            new AxisAlignedBB(7 / 16D, 13 / 16D, 7 / 16D, 9 / 16D, 1, 9 / 16D),
            new AxisAlignedBB(7 / 16D, 10 / 16D, 7 / 16D, 9 / 16D, 1, 9 / 16D),
            new AxisAlignedBB(7 / 16D, 7 / 16D, 7 / 16D, 9 / 16D, 1, 9 / 16D),
            new AxisAlignedBB(7 / 16D, 3 / 16D, 7 / 16D, 9 / 16D, 1, 9 / 16D),
            new AxisAlignedBB(7 / 16D, 0, 7 / 16D, 9 / 16D, 1, 9 / 16D) };

    public BlockMangrovePropagule() {
        super(ModTrees.Type.MANGROVE);
        this.setDefaultState(this.blockState.getBaseState().withProperty(STAGE, 0).withProperty(HANGING, false).withProperty(AGE, 0));
    }

    public IBlockState hanging(int age) {
        return this.getDefaultState().withProperty(HANGING, true).withProperty(AGE, age);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, STAGE, HANGING, AGE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        if ((meta & 8) != 0) {
            return this.hanging(Math.min(4, meta & 7));
        }
        return this.getDefaultState().withProperty(STAGE, meta & 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HANGING) ? 8 | state.getValue(AGE) : state.getValue(STAGE);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return state.getValue(HANGING) ? HANGING_AABB[state.getValue(AGE)] : super.getBoundingBox(state, source, pos);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        if (state.getBlock() == this && state.getValue(HANGING)) {
            return world.getBlockState(pos.up()).getBlock() == ModBlocks.TREE_LEAVES[1];
        }
        return super.canBlockStay(world, pos, state);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!state.getValue(HANGING)) {
            super.updateTick(world, pos, state, rand);
            return;
        }
        this.checkAndDropBlock(world, pos, state);
        if (!world.isRemote && world.getBlockState(pos).getBlock() == this && state.getValue(AGE) < 4) {
            world.setBlockState(pos, state.withProperty(AGE, state.getValue(AGE) + 1), 2);
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return !state.getValue(HANGING) || state.getValue(AGE) < 4;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return state.getValue(HANGING) || super.canUseBonemeal(world, rand, pos, state);
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        if (state.getValue(HANGING)) {
            if (state.getValue(AGE) < 4) {
                world.setBlockState(pos, state.withProperty(AGE, state.getValue(AGE) + 1), 2);
            }
            return;
        }
        super.grow(world, rand, pos, state);
    }

    /** Недозріла звисаюча пропагула нічого не дає (як у ванілі). */
    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(HANGING) && state.getValue(AGE) < 4 ? 0 : 1;
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }
}
