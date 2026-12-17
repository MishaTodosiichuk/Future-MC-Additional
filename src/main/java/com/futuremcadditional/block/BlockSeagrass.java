package com.futuremcadditional.block;

import java.util.Random;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShears;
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

/** Морська трава. Росте лише у воді, ножицями можна зібрати. Кістяне борошно -> висока морська трава. */
public class BlockSeagrass extends Block implements IGrowable {

    private static final AxisAlignedBB AABB = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.75D, 0.875D);

    public BlockSeagrass() {
        super(Material.WATER);
        this.setSoundType(SoundType.PLANT);
        this.setLightOpacity(1); // фактична непрозорість — як у води (getLightOpacity)
        this.setTickRandomly(true); // перерахунок застарілого світла (randomTick)
        this.setDefaultState(this.blockState.getBaseState().withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(BlockWaterloggable.SURFACE, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockLiquid.LEVEL, BlockWaterloggable.SURFACE);
    }

    /** У верхньому блоці води поверхня малюється на ванільній висоті 8/9, а не на весь блок. */
    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(BlockWaterloggable.SURFACE, BlockWaterloggable.isSurface(world, pos));
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState();
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return 0;
    }

    // ---- форма та рендер ----
    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
        return NULL_AABB;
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
    public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
        return true;
    }

    @Override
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
    public void randomTick(World world, BlockPos pos, IBlockState state, Random rand) {
        WaterPlants.relight(world, pos);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("deprecation")
    public int getPackedLightmapCoords(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterPlants.waterLight(world, pos);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return WaterPlants.shouldRenderWaterSide(world, pos, side);
    }

    // ---- розміщення ----
    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return WaterPlants.isWaterSource(world.getBlockState(pos)) && WaterPlants.hasSolidTop(world, pos.down());
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!WaterPlants.hasSolidTop(world, pos.down())) {
            WaterPlants.setWater(world, pos);
        }
    }

    @Override
    public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
        return true;
    }

    // ---- руйнування: залишається вода ----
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
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    /** Без ножиць нічого не випадає (як у ванілі). */
    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
        if (!world.isRemote && stack.getItem() instanceof ItemShears) {
            spawnAsEntity(world, pos, new ItemStack(ModBlocks.SEAGRASS, this.shearedCount()));
        }
    }

    protected int shearedCount() {
        return 1;
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(ModBlocks.SEAGRASS);
    }

    // ---- кістяне борошно ----
    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return WaterPlants.isWaterSource(world.getBlockState(pos.up()));
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        IBlockState tall = ModBlocks.TALL_SEAGRASS.getDefaultState();
        world.setBlockState(pos, tall.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 2);
        world.setBlockState(pos.up(), tall.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
    }
}
