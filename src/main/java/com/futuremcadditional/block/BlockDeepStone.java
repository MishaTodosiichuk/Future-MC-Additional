package com.futuremcadditional.block;

import com.google.common.base.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** Природний камінь глибин (глибокосланець, туф, сірка, кіновар): руди, що генеруються в камені, генеруються й у ньому. */
public class BlockDeepStone extends Block {
    public BlockDeepStone() {
        super(Material.ROCK);
    }

    public BlockDeepStone(MapColor color) {
        super(Material.ROCK, color);
    }

    @Override
    public boolean isReplaceableOreGen(IBlockState state, IBlockAccess world, BlockPos pos, Predicate<IBlockState> target) {
        return target.apply(state) || target.apply(Blocks.STONE.getDefaultState());
    }
}
