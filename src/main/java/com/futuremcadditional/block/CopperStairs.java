package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Мідні сходи: власне окиснення замість тіку базового блоку. */
public class CopperStairs extends ModStairs {
    public CopperStairs(IBlockState base) {
        super(base);
        this.setSoundType(SoundType.METAL);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        Copper.tick(world, pos, state, random);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
