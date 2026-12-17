package com.futuremcadditional.block;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Невелика рослина з власним правилом, на чому вона може рости. */
public abstract class BlockModBush extends BlockBush {
    protected BlockModBush(Material material, SoundType sound) {
        super(material);
        this.setSoundType(sound);
    }

    /** Чи може стояти на блоці below (стан state). */
    protected abstract boolean canPlaceOn(IBlockAccess world, BlockPos below, IBlockState state);

    /** Земля для звичайних рослин: трава / земля / рілля (і їхні аналоги з інших модів), наше багно та мох. */
    public static boolean isGrassSoil(IBlockAccess world, BlockPos below, IBlockState state) {
        Block b = state.getBlock();
        return b == ModBlocks.MUD || b == ModBlocks.MOSS_BLOCK || b == ModBlocks.PALE_MOSS_BLOCK
                || b.canSustainPlant(state, world, below, EnumFacing.UP, (BlockBush) Blocks.RED_FLOWER);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos)
                && this.canPlaceOn(world, below, world.getBlockState(below));
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        BlockPos below = pos.down();
        return this.canPlaceOn(world, below, world.getBlockState(below));
    }
}
