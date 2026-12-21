package com.futuremcadditional.block;

import com.google.common.base.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Природний камінь глибин (глибокосланець, туф): руди, що генеруються в камені, генеруються й у ньому. */
public class BlockDeepStone extends Block {
    public BlockDeepStone() {
        super(Material.ROCK);
    }

    @Override
    public boolean isReplaceableOreGen(IBlockState state, IBlockAccess world, BlockPos pos, Predicate<IBlockState> target) {
        return target.apply(state) || target.apply(Blocks.STONE.getDefaultState());
    }
}
