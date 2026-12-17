package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Віяло коралу на стіні (ставиться предметом віяла на бік блоку). */
public class BlockCoralWallFan extends BlockCoralPlant {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    private static final AxisAlignedBB[] AABB = new AxisAlignedBB[4];

    static {
        AABB[EnumFacing.NORTH.getHorizontalIndex()] = new AxisAlignedBB(0, 4 / 16D, 5 / 16D, 1, 12 / 16D, 1);
        AABB[EnumFacing.SOUTH.getHorizontalIndex()] = new AxisAlignedBB(0, 4 / 16D, 0, 1, 12 / 16D, 11 / 16D);
        AABB[EnumFacing.WEST.getHorizontalIndex()] = new AxisAlignedBB(5 / 16D, 4 / 16D, 0, 1, 12 / 16D, 1);
        AABB[EnumFacing.EAST.getHorizontalIndex()] = new AxisAlignedBB(0, 4 / 16D, 0, 11 / 16D, 12 / 16D, 1);
    }

    private final Block floorFan;

    public BlockCoralWallFan(MapColor color, Block floorFan) {
        super(color, true);
        this.floorFan = floorFan;
        this.setDefaultState(this.getDefaultState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(WATERLOGGED, (meta & 4) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(WATERLOGGED) ? 4 : 0);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB[state.getValue(FACING).getHorizontalIndex()];
    }

    /** Блок, до якого прикріплене віяло, має мати суцільну грань. */
    public static boolean hasSupport(IBlockAccess world, BlockPos pos, EnumFacing facing) {
        BlockPos behind = pos.offset(facing.getOpposite());
        return world.getBlockState(behind).getBlockFaceShape(world, behind, facing) == BlockFaceShape.SOLID;
    }

    @Override
    protected boolean canStay(World world, BlockPos pos, IBlockState state) {
        return hasSupport(world, pos, state.getValue(FACING));
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return false; // ставиться лише предметом віяла
    }

    @Override
    protected IBlockState toDead(IBlockState state) {
        return super.toDead(state).withProperty(FACING, state.getValue(FACING));
    }

    @Override
    public Item getItemDropped(IBlockState state, java.util.Random rand, int fortune) {
        return Item.getItemFromBlock(this.floorFan);
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(this.floorFan);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
    }
}
