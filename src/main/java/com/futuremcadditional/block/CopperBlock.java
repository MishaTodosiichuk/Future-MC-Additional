package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Повний мідний блок (різана, різьблена мідь, ґрати). */
public class CopperBlock extends ModBlock {
    private final boolean grate;

    public CopperBlock(MapColor color, boolean grate) {
        super(Material.IRON, color, net.minecraft.block.SoundType.METAL);
        this.grate = grate;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return !this.grate;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return !this.grate;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public BlockRenderLayer getBlockLayer() {
        return this.grate ? BlockRenderLayer.CUTOUT : BlockRenderLayer.SOLID;
    }

    @SideOnly(Side.CLIENT)
    @Override
    @SuppressWarnings("deprecation")
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        if (this.grate && world.getBlockState(pos.offset(side)).getBlock() == this) {
            return false; // як скло: між однаковими ґратами грані не малюємо
        }
        return super.shouldSideBeRendered(state, world, pos, side);
    }
}
