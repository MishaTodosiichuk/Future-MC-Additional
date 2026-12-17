package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Стебло великого краплелиста: тримається, лише поки під ним ґрунт / стебло, а над ним стебло / листок. */
public class BlockBigDripleafStem extends BlockWaterloggable implements IGrowable {
    private static final AxisAlignedBB AABB = BlockCandle.box(5, 0, 5, 11, 16, 11);
    private static final int MAX_HEIGHT = 26;

    public BlockBigDripleafStem() {
        super(Material.PLANTS, MapColor.GREEN);
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState()).withProperty(BlockBigDripleaf.FACING, EnumFacing.NORTH));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockBigDripleaf.FACING, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(BlockBigDripleaf.FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(WATERLOGGED, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockBigDripleaf.FACING).getHorizontalIndex() | (state.getValue(WATERLOGGED) ? 4 : 0);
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

    private static boolean canStay(World world, BlockPos pos) {
        BlockPos below = pos.down();
        IBlockState b = world.getBlockState(below);
        IBlockState a = world.getBlockState(pos.up());
        return (Dripleaf.isStem(b) || Dripleaf.isBigSoil(world, below, b)) && (Dripleaf.isStem(a) || Dripleaf.isHead(a));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!world.isRemote && !canStay(world, pos)) {
            this.breakWithDrops(world, pos, state);
        }
    }

    private static BlockPos findHead(World world, BlockPos pos) {
        BlockPos p = pos.up();
        for (int i = 0; i < MAX_HEIGHT && Dripleaf.isStem(world.getBlockState(p)); i++) {
            p = p.up();
        }
        return Dripleaf.isHead(world.getBlockState(p)) ? p : null;
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        BlockPos head = findHead(world, pos);
        return head != null && ((IGrowable) ModBlocks.BIG_DRIPLEAF).canGrow(world, head, world.getBlockState(head), isClient);
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        BlockPos head = findHead(world, pos);
        if (head != null) {
            ((IGrowable) ModBlocks.BIG_DRIPLEAF).grow(world, rand, head, world.getBlockState(head));
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(ModBlocks.BIG_DRIPLEAF);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(ModBlocks.BIG_DRIPLEAF);
    }
}
