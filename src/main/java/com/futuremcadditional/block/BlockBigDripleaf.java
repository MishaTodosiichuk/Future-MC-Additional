package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Листок великого краплелиста. Коли на нього стати, він нахиляється (за 10 тиків — частково,
 * ще за 10 — повністю, і тоді крізь нього падаєш), за 100 тиків повертається. Сигнал редстоуну
 * тримає його рівним. Кістяне борошно додає ще один блок стебла.
 * Варіант "у воді" — окремий блок (waterlogged=true), бо напрямок + нахил займають усі 4 біти метаданих.
 */
public class BlockBigDripleaf extends BlockWaterloggable implements IGrowable {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyEnum<Tilt> TILT = PropertyEnum.create("tilt", Tilt.class);

    private static final AxisAlignedBB LEAF = BlockCandle.box(0, 11, 0, 16, 15, 16);
    private static final AxisAlignedBB LEAF_PARTIAL = BlockCandle.box(0, 11, 0, 16, 13, 16);
    private static final int MAX_HEIGHT = 26;

    private final boolean wet;

    public BlockBigDripleaf(boolean wet) {
        super(Material.PLANTS, MapColor.GREEN);
        this.wet = wet;
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.withWaterDefaults(this.blockState.getBaseState())
                .withProperty(WATERLOGGED, wet).withProperty(FACING, EnumFacing.NORTH).withProperty(TILT, Tilt.NONE));
    }

    public enum Tilt implements IStringSerializable {
        NONE("none"), UNSTABLE("unstable"), PARTIAL("partial"), FULL("full");

        private final String name;

        Tilt(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return this.name;
        }
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, TILT, WATERLOGGED, SURFACE, BlockLiquid.LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(TILT, Tilt.values()[(meta >> 2) & 3]);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(TILT).ordinal() << 2);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        EnumFacing f = placer != null ? placer.getHorizontalFacing().getOpposite() : EnumFacing.NORTH;
        return Dripleaf.head(WaterPlants.isWaterSource(world.getBlockState(pos)), f);
    }

    // ---------------- форма ----------------

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return LEAF;
    }

    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (state.getValue(TILT)) {
            case FULL:
                return NULL_AABB;
            case PARTIAL:
                return LEAF_PARTIAL;
            default:
                return LEAF;
        }
    }

    // ---------------- опора / стебло ----------------

    private static boolean canStay(World world, BlockPos pos) {
        BlockPos below = pos.down();
        IBlockState s = world.getBlockState(below);
        return Dripleaf.isStem(s) || Dripleaf.isHead(s) || Dripleaf.isBigSoil(world, below, s);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos) && canStay(world, pos);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        // новий листок поверх старого: старий стає стеблом
        IBlockState below = world.getBlockState(pos.down());
        if (Dripleaf.isHead(below)) {
            world.setBlockState(pos.down(), Dripleaf.stem(below.getValue(WATERLOGGED), below.getValue(FACING)), 3);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (world.isRemote) {
            return;
        }
        if (!canStay(world, pos)) {
            this.breakWithDrops(world, pos, state);
            return;
        }
        IBlockState above = world.getBlockState(pos.up());
        if (Dripleaf.isHead(above) || Dripleaf.isStem(above)) {
            world.setBlockState(pos, Dripleaf.stem(state.getValue(WATERLOGGED), state.getValue(FACING)), 3);
            return;
        }
        if (state.getValue(TILT) != Tilt.NONE && world.isBlockIndirectlyGettingPowered(pos) > 0) {
            this.setTilt(world, pos, state, Tilt.NONE);
        }
    }

    // ---------------- нахил ----------------

    @Override
    public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!world.isRemote && state.getValue(TILT) == Tilt.NONE && entity.onGround
                && entity.posY > pos.getY() + 0.6875D && world.isBlockIndirectlyGettingPowered(pos) == 0) {
            this.setTilt(world, pos, state, Tilt.UNSTABLE);
            world.scheduleUpdate(pos, this, 10);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (world.isRemote) {
            return;
        }
        if (world.isBlockIndirectlyGettingPowered(pos) > 0) {
            this.setTilt(world, pos, state, Tilt.NONE);
            return;
        }
        switch (state.getValue(TILT)) {
            case UNSTABLE:
                this.setTilt(world, pos, state, Tilt.PARTIAL);
                world.scheduleUpdate(pos, this, 10);
                break;
            case PARTIAL:
                this.setTilt(world, pos, state, Tilt.FULL);
                world.scheduleUpdate(pos, this, 100);
                break;
            case FULL:
                this.setTilt(world, pos, state, Tilt.NONE);
                break;
            default:
                break;
        }
    }

    private void setTilt(World world, BlockPos pos, IBlockState state, Tilt tilt) {
        world.setBlockState(pos, state.withProperty(TILT, tilt), 3);
        if (tilt == Tilt.PARTIAL || tilt == Tilt.FULL) {
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get("block.big_dripleaf.tilt_down"), SoundCategory.BLOCKS, 1.0F,
                    0.8F + world.rand.nextFloat() * 0.4F);
        } else if (tilt == Tilt.NONE) {
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get("block.big_dripleaf.tilt_up"), SoundCategory.BLOCKS, 1.0F,
                    0.8F + world.rand.nextFloat() * 0.4F);
        }
    }

    // ---------------- ріст ----------------

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        IBlockState above = world.getBlockState(pos.up());
        if (!world.isAirBlock(pos.up()) && !WaterPlants.isWaterSource(above)) {
            return false;
        }
        int h = 1;
        while (h < MAX_HEIGHT && Dripleaf.isStem(world.getBlockState(pos.down(h)))) {
            h++;
        }
        return h < MAX_HEIGHT;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        boolean water = WaterPlants.isWaterSource(world.getBlockState(pos.up()));
        world.setBlockState(pos.up(), Dripleaf.head(water, state.getValue(FACING)), 3); // старий листок стане стеблом
    }

    // ---------------- випадіння ----------------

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

    @Override
    protected ItemStack getSilkTouchDrop(IBlockState state) {
        return new ItemStack(ModBlocks.BIG_DRIPLEAF);
    }
}
