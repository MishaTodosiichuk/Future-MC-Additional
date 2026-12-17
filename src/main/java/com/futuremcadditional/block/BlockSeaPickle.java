package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Морський огірок: 1-4 штуки в блоці (ПКМ огірком по огірку додає ще один).
 * Світиться лише під водою: 6 / 9 / 12 / 15 залежно від кількості, як у ванілі.
 */
public class BlockSeaPickle extends BlockWaterloggable {
    public static final PropertyInteger PICKLES = PropertyInteger.create("pickles", 1, 4);

    private static final AxisAlignedBB[] AABB = {
            new AxisAlignedBB(6 / 16D, 0, 6 / 16D, 10 / 16D, 6 / 16D, 10 / 16D),
            new AxisAlignedBB(3 / 16D, 0, 3 / 16D, 13 / 16D, 6 / 16D, 13 / 16D),
            new AxisAlignedBB(2 / 16D, 0, 2 / 16D, 14 / 16D, 6 / 16D, 14 / 16D),
            new AxisAlignedBB(2 / 16D, 0, 2 / 16D, 14 / 16D, 7 / 16D, 14 / 16D) };

    public BlockSeaPickle() {
        super(Material.PLANTS, MapColor.GREEN);
        this.setSoundType(SoundType.SLIME);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState()).withProperty(PICKLES, 1));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, PICKLES, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(PICKLES, (meta & 3) + 1).withProperty(WATERLOGGED, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(PICKLES) - 1) | (state.getValue(WATERLOGGED) ? 4 : 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return state.getValue(WATERLOGGED) ? 3 + 3 * state.getValue(PICKLES) : 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB[state.getValue(PICKLES) - 1];
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && WaterPlants.hasSolidTop(world, pos.down());
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!WaterPlants.hasSolidTop(world, pos.down())) {
            this.breakWithDrops(world, pos, state);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(PICKLES);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }
}
