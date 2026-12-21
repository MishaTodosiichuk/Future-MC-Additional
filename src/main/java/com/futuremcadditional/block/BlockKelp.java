package com.futuremcadditional.block;

import java.util.Random;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Ламінарія (один блок замість kelp + kelp_plant): завжди у воді, верхній блок — "кінчик" (TIP, обчислюється).
 * Кінчик сам росте вгору до 25 блоків; без опори знизу ламінарія ламається й випадає.
 */
public class BlockKelp extends Block implements IGrowable {
    public static final PropertyBool TIP = PropertyBool.create("tip");
    /** Дорослий кінчик (ламінарія з генерації світу): вгору не росте. У 26.x це AGE 25. */
    public static final PropertyBool GROWN = PropertyBool.create("grown");
    private static final AxisAlignedBB AABB = BlockCandle.box(2, 0, 2, 14, 16, 14);
    private static final int MAX_LENGTH = 25;
    private static final float GROW_CHANCE = 0.14F;

    public BlockKelp() {
        super(Material.WATER);
        this.setSoundType(SoundType.PLANT);
        this.setLightOpacity(1); // фактична непрозорість — як у води (getLightOpacity)
        this.setTickRandomly(true);
        this.setDefaultState(this.blockState.getBaseState().withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(BlockWaterloggable.SURFACE, false).withProperty(TIP, true).withProperty(GROWN, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockLiquid.LEVEL, BlockWaterloggable.SURFACE, TIP, GROWN);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(BlockWaterloggable.SURFACE, BlockWaterloggable.isSurface(world, pos))
                .withProperty(TIP, world.getBlockState(pos.up()).getBlock() != this);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(GROWN, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(GROWN) ? 1 : 0;
    }

    // ---- форма та рендер (як у морської трави) ----
    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Nullable
    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
        return NULL_AABB;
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
    public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return com.futuremcadditional.client.WaterLayerModel.renderInLayer(layer); // див. WaterLayerModel
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightOpacity(IBlockState state) {
        return WaterPlants.waterOpacity();
    }

    @Override
    public int getLightOpacity(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterPlants.waterOpacity();
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("deprecation")
    public int getPackedLightmapCoords(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterPlants.waterLight(world, pos);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("deprecation")
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return WaterPlants.shouldRenderWaterSide(world, pos, side);
    }

    // ---- розміщення та опора ----
    private boolean hasSupport(IBlockAccess world, BlockPos pos) {
        BlockPos below = pos.down();
        IBlockState s = world.getBlockState(below);
        return s.getBlock() == this || WaterPlants.hasSolidTop(world, below);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return WaterPlants.isWaterSource(world.getBlockState(pos)) && this.hasSupport(world, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!world.isRemote && !this.hasSupport(world, pos)) {
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.KELP));
            WaterPlants.setWater(world, pos);
        }
    }

    @Override
    public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
        return false;
    }

    // ---- руйнування: залишається вода, випадає ламінарія ----
    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        this.onBlockHarvested(world, pos, state, player);
        WaterPlants.setWater(world, pos);
        return true;
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        WaterPlants.setWater(world, pos);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
        if (!world.isRemote && !player.capabilities.isCreativeMode) {
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.KELP));
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(ModBlocks.KELP);
    }

    // ---- ріст ----
    private int lengthBelow(World world, BlockPos pos) {
        int n = 1;
        BlockPos p = pos;
        while (n <= MAX_LENGTH && world.getBlockState(p.down()).getBlock() == this) {
            p = p.down();
            n++;
        }
        return n;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        WaterPlants.relight(world, pos);
        BlockPos above = pos.up();
        if (!state.getValue(GROWN) && rand.nextFloat() < GROW_CHANCE && WaterPlants.isWaterSource(world.getBlockState(above))
                && this.lengthBelow(world, pos) < MAX_LENGTH) {
            world.setBlockState(above, this.getDefaultState(), 2);
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        BlockPos top = pos;
        for (int i = 0; i < MAX_LENGTH && world.getBlockState(top.up()).getBlock() == this; i++) {
            top = top.up();
        }
        return WaterPlants.isWaterSource(world.getBlockState(top.up()));
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        BlockPos top = pos;
        for (int i = 0; i < MAX_LENGTH && world.getBlockState(top.up()).getBlock() == this; i++) {
            top = top.up();
        }
        if (WaterPlants.isWaterSource(world.getBlockState(top.up()))) {
            world.setBlockState(top.up(), this.getDefaultState(), 2);
        }
    }
}
