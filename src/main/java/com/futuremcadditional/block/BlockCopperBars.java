package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.BlockPane;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Мідні ґрати (як залізні), окиснюються. */
public class BlockCopperBars extends BlockPane {
    public BlockCopperBars() {
        super(Material.IRON, true);
        this.setSoundType(SoundType.METAL);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT_MIPPED;
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
