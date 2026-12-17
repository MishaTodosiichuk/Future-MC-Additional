package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.client.ParticleSpore;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Спорова квітка: висить під твердим блоком; з неї падають спори, а довкола в повітрі ширяють інші. */
public class BlockSporeBlossom extends Block {
    private static final AxisAlignedBB AABB = BlockCandle.box(2, 13, 2, 14, 16, 14);

    public BlockSporeBlossom() {
        super(Material.PLANTS, MapColor.PINK);
        this.setSoundType(SoundType.PLANT);
    }

    private static boolean canStay(IBlockAccess world, BlockPos pos) {
        BlockPos above = pos.up();
        return world.getBlockState(above).getBlockFaceShape(world, above, EnumFacing.DOWN) == BlockFaceShape.SOLID;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && !world.getBlockState(pos).getMaterial().isLiquid() && canStay(world, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
        if (!canStay(world, pos)) {
            world.destroyBlock(pos, true);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        Minecraft mc = Minecraft.getMinecraft();
        // спора, що падає з квітки
        mc.effectRenderer.addEffect(new ParticleSpore(world, pos.getX() + 0.3 + rand.nextDouble() * 0.4, pos.getY() + 0.7,
                pos.getZ() + 0.3 + rand.nextDouble() * 0.4, true));
        // спори в повітрі довкола (у ванілі — до 10 блоків)
        for (int i = 0; i < 14; i++) {
            BlockPos p = pos.add(rand.nextInt(21) - 10, -rand.nextInt(10), rand.nextInt(21) - 10);
            if (world.isAirBlock(p)) {
                mc.effectRenderer.addEffect(new ParticleSpore(world, p.getX() + rand.nextDouble(), p.getY() + rand.nextDouble(),
                        p.getZ() + rand.nextDouble(), false));
            }
        }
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
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}
