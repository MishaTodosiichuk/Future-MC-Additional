package com.futuremcadditional.block;

import java.util.Random;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Азалія (звичайна та квітуча). Кістяне борошно з шансом 45% вирощує азалієве дерево. */
public class BlockAzalea extends BlockBush implements IGrowable {

    public BlockAzalea() {
        super(Material.PLANTS);
        this.setSoundType(SoundType.PLANT);
    }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b == Blocks.CLAY
                || b == ModBlocks.MOSS_BLOCK || b == ModBlocks.PALE_MOSS_BLOCK;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return FULL_BLOCK_AABB;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
        return FULL_BLOCK_AABB; // на азалії можна стояти, як у ванілі
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    // ---- кістяне борошно ----
    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return world.isAirBlock(pos.up());
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return rand.nextFloat() < 0.45F;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        int height = 4 + rand.nextInt(2);
        for (int i = 1; i <= height + 1; i++) {
            if (!world.isAirBlock(pos.up(i))) {
                return;
            }
        }
        IBlockState log = Blocks.LOG.getDefaultState(); // дубова колода, як у ванілі
        for (int i = 0; i < height; i++) {
            world.setBlockState(pos.up(i), log, 3);
        }
        for (int dy = height - 2; dy <= height + 1; dy++) {
            int r = dy >= height ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r && (r == 1 && dy == height + 1 || rand.nextInt(2) == 0)) {
                        continue;
                    }
                    BlockPos p = pos.add(dx, dy, dz);
                    if (world.isAirBlock(p) || world.getBlockState(p).getMaterial() == Material.PLANTS) {
                        Block leaves = rand.nextInt(4) == 0 ? ModBlocks.FLOWERING_AZALEA_LEAVES : ModBlocks.AZALEA_LEAVES;
                        world.setBlockState(p, leaves.getDefaultState()
                                .withProperty(BlockLeaves.DECAYABLE, true).withProperty(BlockLeaves.CHECK_DECAY, false), 3);
                    }
                }
            }
        }
        if (world.getBlockState(pos.down()).getBlock() == Blocks.GRASS) {
            world.setBlockState(pos.down(), Blocks.DIRT.getDefaultState(), 3);
        }
    }
}
