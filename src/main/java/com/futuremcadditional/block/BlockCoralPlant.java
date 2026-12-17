package com.futuremcadditional.block;

import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Корал або віяло коралу на підлозі. Живий корал поза водою за кілька секунд мертвіє.
 */
public class BlockCoralPlant extends BlockWaterloggable {
    private static final AxisAlignedBB PLANT_AABB = new AxisAlignedBB(2 / 16D, 0, 2 / 16D, 14 / 16D, 15 / 16D, 14 / 16D);
    private static final AxisAlignedBB FAN_AABB = new AxisAlignedBB(2 / 16D, 0, 2 / 16D, 14 / 16D, 4 / 16D, 14 / 16D);

    private final boolean fan;
    protected Block dead; // null — уже мертвий

    public BlockCoralPlant(MapColor color, boolean fan) {
        super(Material.PLANTS, color);
        this.fan = fan;
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState()));
    }

    public void setDead(Block dead) {
        this.dead = dead;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(WATERLOGGED, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(WATERLOGGED) ? 1 : 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return this.fan ? FAN_AABB : PLANT_AABB;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
        return true;
    }

    // ---- опора ----
    protected boolean canStay(World world, BlockPos pos, IBlockState state) {
        return WaterPlants.hasSolidTop(world, pos.down());
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && WaterPlants.hasSolidTop(world, pos.down());
    }

    // ---- відмирання поза водою ----
    private void scheduleDeath(World world, BlockPos pos, IBlockState state) {
        if (this.dead != null && !state.getValue(WATERLOGGED)) {
            world.scheduleUpdate(pos, this, 60 + world.rand.nextInt(40));
        }
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        this.scheduleDeath(world, pos, state);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!this.canStay(world, pos, state)) {
            this.breakWithDrops(world, pos, state);
            return;
        }
        this.scheduleDeath(world, pos, state);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (this.dead != null && !state.getValue(WATERLOGGED)) {
            world.setBlockState(pos, this.toDead(state), 2);
        }
    }

    protected IBlockState toDead(IBlockState state) {
        return this.dead.getDefaultState().withProperty(WATERLOGGED, state.getValue(WATERLOGGED));
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }
}
