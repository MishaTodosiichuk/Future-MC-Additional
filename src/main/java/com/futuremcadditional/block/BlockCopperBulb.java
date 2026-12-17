package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Мідна лампа: кожен новий сигнал редстоуну перемикає світло; яскравість падає з окисненням. */
public class BlockCopperBulb extends CopperBlock {
    public static final PropertyBool LIT = PropertyBool.create("lit");
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    private final int light;

    public BlockCopperBulb(MapColor color, int light) {
        super(color, false);
        this.light = light;
        this.setDefaultState(this.blockState.getBaseState().withProperty(LIT, false).withProperty(POWERED, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, LIT, POWERED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(LIT, (meta & 1) != 0).withProperty(POWERED, (meta & 2) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(LIT) ? 1 : 0) | (state.getValue(POWERED) ? 2 : 0);
    }

    @Override
    public int getLightValue(IBlockState state) {
        return state.getValue(LIT) ? this.light : 0;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        this.check(world, pos, state);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        this.check(world, pos, state);
    }

    private void check(World world, BlockPos pos, IBlockState state) {
        if (world.isRemote) {
            return;
        }
        boolean powered = world.isBlockPowered(pos);
        if (powered != state.getValue(POWERED)) {
            IBlockState ns = state.withProperty(POWERED, powered);
            if (powered) {
                ns = ns.cycleProperty(LIT);
                world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(ns.getValue(LIT) ? "block.copper_bulb.turn_on" : "block.copper_bulb.turn_off"),
                        SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
            world.setBlockState(pos, ns, 3);
        }
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return state.getValue(LIT) ? 15 : 0;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
