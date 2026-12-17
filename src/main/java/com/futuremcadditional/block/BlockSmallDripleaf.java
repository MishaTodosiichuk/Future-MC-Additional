package com.futuremcadditional.block;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;

/**
 * Малий краплелист (два блоки заввишки). Росте на глині або моху, а на землі / траві / багні — лише у воді.
 * Випадає від ножиць / шовкового дотику; кістяне борошно перетворює його на великий краплелист.
 */
public class BlockSmallDripleaf extends BlockWaterloggable implements IGrowable, IShearable {
    public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = BlockDoublePlant.HALF;
    private static final AxisAlignedBB AABB = BlockCandle.box(2, 0, 2, 14, 13, 14);

    public BlockSmallDripleaf() {
        super(Material.PLANTS, MapColor.GREEN);
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState())
                .withProperty(BlockBigDripleaf.FACING, EnumFacing.NORTH).withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockBigDripleaf.FACING, HALF, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(BlockBigDripleaf.FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(HALF, (meta & 4) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER)
                .withProperty(WATERLOGGED, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockBigDripleaf.FACING).getHorizontalIndex()
                | (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER ? 4 : 0) | (state.getValue(WATERLOGGED) ? 8 : 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    // ---------------- розміщення ----------------

    private static boolean soilOk(World world, BlockPos lower, boolean inWater) {
        BlockPos below = lower.down();
        IBlockState s = world.getBlockState(below);
        Block b = s.getBlock();
        if (b == Blocks.CLAY || b == ModBlocks.MOSS_BLOCK) {
            return true;
        }
        return inWater && BlockModBush.isGrassSoil(world, below, s);
    }

    private static boolean free(World world, BlockPos pos) {
        return world.isAirBlock(pos) || WaterPlants.isWaterSource(world.getBlockState(pos));
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        IBlockState here = world.getBlockState(pos);
        return here.getBlock().isReplaceable(world, pos) && free(world, pos.up())
                && soilOk(world, pos, WaterPlants.isWaterSource(here));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        EnumFacing f = placer != null ? placer.getHorizontalFacing().getOpposite() : EnumFacing.NORTH;
        return super.getStateForPlacement(world, pos, facing, hitX, hitY, hitZ, meta, placer).withProperty(BlockBigDripleaf.FACING, f);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        world.setBlockState(pos.up(), state.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER)
                .withProperty(WATERLOGGED, WaterPlants.isWaterSource(world.getBlockState(pos.up()))), 3);
    }

    private boolean canStay(World world, BlockPos pos, IBlockState state) {
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
            IBlockState b = world.getBlockState(pos.down());
            return b.getBlock() == this && b.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER;
        }
        IBlockState a = world.getBlockState(pos.up());
        return a.getBlock() == this && a.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER
                && soilOk(world, pos, state.getValue(WATERLOGGED));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!world.isRemote && !this.canStay(world, pos, state)) {
            this.removeKeepingWater(world, pos, state); // друга половина вже пішла — без випадіння
        }
    }

    // ---------------- ріст у великий краплелист ----------------

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        BlockPos lower = state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER ? pos : pos.down();
        EnumFacing f = state.getValue(BlockBigDripleaf.FACING);
        int want = 2 + rand.nextInt(4); // разом з листком 2-5 блоків
        int h = 2;                      // місце малого краплелиста вже є
        while (h < want && free(world, lower.up(h))) {
            h++;
        }
        // ставимо без оновлень сусідів, щоб проміжні стани не ламали рослину
        for (int i = 0; i < h; i++) {
            BlockPos p = lower.up(i);
            boolean water = Dripleaf.hasWater(world.getBlockState(p));
            world.setBlockState(p, i == h - 1 ? Dripleaf.head(water, f) : Dripleaf.stem(water, f), 2);
        }
    }

    // ---------------- випадіння ----------------

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    protected ItemStack getSilkTouchDrop(IBlockState state) {
        return new ItemStack(this);
    }

    @Override
    public boolean isShearable(ItemStack item, IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
    }
}
