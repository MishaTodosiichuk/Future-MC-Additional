package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Брунькуватий аметист: випадковим тіком (1/5) на сусідній грані з'являється або підростає брунька. Не добувається. */
public class BlockBuddingAmethyst extends BlockAmethyst {
    public BlockBuddingAmethyst() {
        super();
        this.setTickRandomly(true);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (world.isRemote || rand.nextInt(5) != 0 || !world.isAreaLoaded(pos, 1)) { // не вантажимо сусідній чанк
            return;
        }
        EnumFacing dir = EnumFacing.random(rand);
        BlockPos to = pos.offset(dir);
        IBlockState s = world.getBlockState(to);
        Block next = null;
        if (world.isAirBlock(to)) {
            next = ModBlocks.SMALL_AMETHYST_BUD;
        } else if (s.getBlock() instanceof BlockAmethystCluster && s.getValue(BlockAmethystCluster.FACING) == dir) {
            Block b = s.getBlock();
            next = b == ModBlocks.SMALL_AMETHYST_BUD ? ModBlocks.MEDIUM_AMETHYST_BUD
                    : b == ModBlocks.MEDIUM_AMETHYST_BUD ? ModBlocks.LARGE_AMETHYST_BUD
                    : b == ModBlocks.LARGE_AMETHYST_BUD ? ModBlocks.AMETHYST_CLUSTER : null;
        }
        if (next != null) {
            world.setBlockState(to, next.getDefaultState().withProperty(BlockAmethystCluster.FACING, dir), 3);
        }
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return false;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }
}
