package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCake;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Цілий ванільний торт зі свічкою (ставиться ПКМ свічкою по неторканому торту).
 * Шматок з'їдається як у звичайного торта; тоді свічка випадає, а блок стає ванільним тортом.
 */
public class BlockCandleCake extends Block {
    private static final AxisAlignedBB AABB = BlockCandle.box(1, 0, 1, 15, 8, 15);
    private static final double[][] WICK = { { 0.5, 1.0, 0.5 } };

    private final BlockCandle candle;

    public BlockCandleCake(BlockCandle candle) {
        super(Material.CAKE);
        this.candle = candle;
        this.setSoundType(SoundType.CLOTH);
        this.setDefaultState(this.blockState.getBaseState().withProperty(BlockCandle.LIT, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockCandle.LIT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(BlockCandle.LIT, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockCandle.LIT) ? 1 : 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return state.getValue(BlockCandle.LIT) ? 3 : 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        boolean lit = state.getValue(BlockCandle.LIT);
        if (BlockCandle.isIgniter(stack)) {
            if (lit || !player.canPlayerEdit(pos, facing, stack)) {
                return false;
            }
            BlockCandle.useIgniter(world, pos, player, stack);
            if (!world.isRemote) {
                world.setBlockState(pos, state.withProperty(BlockCandle.LIT, true), 3);
            }
            return true;
        }
        // клік по самій свічці (вище торта) порожньою рукою гасить її
        if (lit && stack.isEmpty() && hand == EnumHand.MAIN_HAND && hitY > 0.5F && player.canPlayerEdit(pos, facing, stack)) {
            BlockCandle.extinguish(world, pos, player, WICK);
            if (!world.isRemote) {
                world.setBlockState(pos, state.withProperty(BlockCandle.LIT, false), 3);
            }
            return true;
        }
        if (!player.canEat(false)) {
            return world.isRemote && stack.isEmpty(); // як у ванільного торта
        }
        player.addStat(StatList.CAKE_SLICES_EATEN);
        player.getFoodStats().addStats(2, 0.1F);
        if (!world.isRemote) {
            spawnAsEntity(world, pos, new ItemStack(this.candle));
        }
        world.setBlockState(pos, Blocks.CAKE.getDefaultState().withProperty(BlockCake.BITES, 1), 3);
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (state.getValue(BlockCandle.LIT)) {
            BlockCandle.flames(world, pos, rand, WICK);
        }
    }

    private static boolean canStay(World world, BlockPos pos) {
        return world.getBlockState(pos.down()).getMaterial().isSolid();
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && canStay(world, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!canStay(world, pos)) {
            this.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    /** Як у ванілі: з торта зі свічкою випадає лише свічка. */
    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this.candle);
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(Items.CAKE);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return 14; // цілий торт
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}
