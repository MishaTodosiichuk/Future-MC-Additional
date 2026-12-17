package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Блок, який може стояти у воді (морський огірок, корали).
 * WATERLOGGED зберігається в метаданих; SURFACE (над блоком немає води) обчислюється для моделі,
 * щоб вода у верхньому блоці мала ванільну висоту поверхні 8/9.
 * У стані обов'язково має бути також BlockLiquid.LEVEL (= 0) — ванільний код води читає його.
 */
public abstract class BlockWaterloggable extends Block {
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    public static final PropertyBool SURFACE = PropertyBool.create("surface");

    private final Material dryMaterial;

    protected BlockWaterloggable(Material dryMaterial, MapColor color) {
        super(dryMaterial, color);
        this.dryMaterial = dryMaterial;
        this.setLightOpacity(0);
    }

    protected IBlockState withWaterDefaults(IBlockState state) {
        return state.withProperty(WATERLOGGED, false).withProperty(SURFACE, false).withProperty(BlockLiquid.LEVEL, 0);
    }

    public static boolean isSurface(IBlockAccess world, BlockPos pos) {
        return world.getBlockState(pos.up()).getMaterial() != Material.WATER;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(SURFACE, isSurface(world, pos));
    }

    @Override
    @SuppressWarnings("deprecation")
    public Material getMaterial(IBlockState state) {
        return state.getValue(WATERLOGGED) ? Material.WATER : this.dryMaterial;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        return this.getDefaultState().withProperty(WATERLOGGED, WaterPlants.isWaterSource(world.getBlockState(pos)));
    }

    @Override
    public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
        return false;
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
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("deprecation")
    public int getPackedLightmapCoords(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(WATERLOGGED) ? WaterPlants.waterLight(world, pos) : super.getPackedLightmapCoords(state, world, pos);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        if (state.getValue(WATERLOGGED)) {
            return WaterPlants.shouldRenderWaterSide(world, pos, side);
        }
        return super.shouldSideBeRendered(state, world, pos, side);
    }

    /** Прибрати блок; якщо він стояв у воді — залишити джерело води. */
    protected void removeKeepingWater(World world, BlockPos pos, IBlockState state) {
        if (state.getValue(WATERLOGGED)) {
            WaterPlants.setWater(world, pos);
        } else {
            world.setBlockToAir(pos);
        }
    }

    protected void breakWithDrops(World world, BlockPos pos, IBlockState state) {
        this.dropBlockAsItem(world, pos, state, 0);
        this.removeKeepingWater(world, pos, state);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        this.onBlockHarvested(world, pos, state, player);
        this.removeKeepingWater(world, pos, state);
        return true;
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        this.removeKeepingWater(world, pos, world.getBlockState(pos));
        this.onBlockDestroyedByExplosion(world, pos, explosion);
    }
}
