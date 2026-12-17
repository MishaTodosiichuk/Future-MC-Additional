package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Висока (двоблочна) морська трава. */
public class BlockTallSeagrass extends BlockSeagrass {
    public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF =
            PropertyEnum.create("half", BlockDoublePlant.EnumBlockHalf.class);
    private static final AxisAlignedBB TALL_AABB = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 1.0D, 0.875D);

    public BlockTallSeagrass() {
        super();
        this.setDefaultState(this.blockState.getBaseState()
                .withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER).withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(BlockWaterloggable.SURFACE, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, HALF, BlockLiquid.LEVEL, BlockWaterloggable.SURFACE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(HALF,
                (meta & 1) == 1 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER ? 1 : 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return TALL_AABB;
    }

    private boolean isLower(IBlockState state) {
        return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER;
    }

    private boolean canStay(World world, BlockPos pos, IBlockState state) {
        if (this.isLower(state)) {
            IBlockState up = world.getBlockState(pos.up());
            return up.getBlock() == this && !this.isLower(up) && WaterPlants.hasSolidTop(world, pos.down());
        }
        IBlockState down = world.getBlockState(pos.down());
        return down.getBlock() == this && this.isLower(down);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return false; // з'являється лише від кістяного борошна
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!this.canStay(world, pos, state)) {
            WaterPlants.setWater(world, pos);
        }
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        BlockPos other = this.isLower(state) ? pos.up() : pos.down();
        super.removedByPlayer(state, world, pos, player, willHarvest);
        if (world.getBlockState(other).getBlock() == this) {
            WaterPlants.setWater(world, other);
        }
        return true;
    }

    @Override
    protected int shearedCount() {
        return 2;
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return false;
    }
}
