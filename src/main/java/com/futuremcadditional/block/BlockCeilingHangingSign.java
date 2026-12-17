package com.futuremcadditional.block;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Висяча табличка під блоком. Під повним блоком ланцюги прямі (4 напрямки),
 * під неповним (паркан, мур...) — ланцюги "V" і 16 напрямків.
 */
public class BlockCeilingHangingSign extends BlockHangingSignBase {
    public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 15);
    public static final PropertyBool ATTACHED = PropertyBool.create("attached");
    private static final AxisAlignedBB AABB = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 1.0D, 0.9375D);

    public BlockCeilingHangingSign() {
        super();
        this.setDefaultState(this.blockState.getBaseState().withProperty(ROTATION, 0).withProperty(ATTACHED, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, ROTATION, ATTACHED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(ROTATION, meta & 15);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(ROTATION);
    }

    public static boolean isAttachedTo(IBlockAccess world, BlockPos pos) {
        BlockPos up = pos.up();
        return world.getBlockState(up).getBlockFaceShape(world, up, EnumFacing.DOWN) != BlockFaceShape.SOLID;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(ATTACHED, isAttachedTo(world, pos));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Override
    protected boolean canStay(World world, BlockPos pos, IBlockState state) {
        return world.getBlockState(pos.up()).getMaterial().isSolid();
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(ROTATION, rot.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withProperty(ROTATION, mirrorIn.mirrorRotation(state.getValue(ROTATION), 16));
    }
}
