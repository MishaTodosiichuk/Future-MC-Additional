package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Мідний ліхтар: стоїть або висить (під блоком чи ланцюгом), світить на 15, окиснюється. */
public class BlockCopperLantern extends Block {
    public static final PropertyBool HANGING = PropertyBool.create("hanging");
    private static final AxisAlignedBB STANDING = new AxisAlignedBB(5 / 16D, 0, 5 / 16D, 11 / 16D, 9 / 16D, 11 / 16D);
    private static final AxisAlignedBB HANGS = new AxisAlignedBB(5 / 16D, 1 / 16D, 5 / 16D, 11 / 16D, 10 / 16D, 11 / 16D);

    public BlockCopperLantern(MapColor color) {
        super(Material.IRON, color);
        this.setSoundType(SoundType.METAL);
        this.setLightLevel(1.0F);
        this.setDefaultState(this.blockState.getBaseState().withProperty(HANGING, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, HANGING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(HANGING, (meta & 1) == 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HANGING) ? 1 : 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return state.getValue(HANGING) ? HANGS : STANDING;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    private static boolean canHang(World world, BlockPos pos) {
        BlockPos up = pos.up();
        IBlockState s = world.getBlockState(up);
        return s.getBlockFaceShape(world, up, EnumFacing.DOWN) != BlockFaceShape.UNDEFINED
                && s.getBlockFaceShape(world, up, EnumFacing.DOWN) != BlockFaceShape.BOWL;
    }

    private static boolean canStand(World world, BlockPos pos) {
        BlockPos down = pos.down();
        IBlockState s = world.getBlockState(down);
        BlockFaceShape f = s.getBlockFaceShape(world, down, EnumFacing.UP);
        return f != BlockFaceShape.UNDEFINED && f != BlockFaceShape.BOWL || s.getBlock().canPlaceTorchOnTop(s, world, down);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && (canStand(world, pos) || canHang(world, pos));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        boolean hang = facing == EnumFacing.DOWN ? canHang(world, pos) : !canStand(world, pos);
        return this.getDefaultState().withProperty(HANGING, hang);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (state.getValue(HANGING) ? !canHang(world, pos) : !canStand(world, pos)) {
            world.destroyBlock(pos, true);
        }
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
