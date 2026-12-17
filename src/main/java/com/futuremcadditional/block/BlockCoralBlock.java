package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Блок коралу. Живий блок без води поруч (з будь-якого боку) за кілька секунд мертвіє.
 * Без "Шовкового дотику" з живого випадає мертвий блок, як у ванілі.
 */
public class BlockCoralBlock extends Block {
    private Block dead; // null — блок уже мертвий

    public BlockCoralBlock(MapColor color) {
        super(Material.ROCK, color);
        this.setSoundType(SoundType.STONE);
    }

    public void setDead(Block dead) {
        this.dead = dead;
    }

    public static boolean touchesWater(World world, BlockPos pos) {
        for (EnumFacing f : EnumFacing.values()) {
            if (world.getBlockState(pos.offset(f)).getMaterial() == Material.WATER) {
                return true;
            }
        }
        return false;
    }

    private void scheduleDeath(World world, BlockPos pos) {
        if (this.dead != null && !touchesWater(world, pos)) {
            world.scheduleUpdate(pos, this, 60 + world.rand.nextInt(40));
        }
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        this.scheduleDeath(world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        this.scheduleDeath(world, pos);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (this.dead != null && !touchesWater(world, pos)) {
            world.setBlockState(pos, this.dead.getDefaultState(), 2);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this.dead != null ? this.dead : this);
    }
}
