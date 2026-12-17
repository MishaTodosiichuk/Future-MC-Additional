package com.futuremcadditional.block;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Листя азалії: опадає без колоди поруч, з шансом 1/20 дає азалію. */
public class BlockAzaleaLeaves extends BlockLeaves {
    private Block sapling;

    public BlockAzaleaLeaves() {
        super();
        this.leavesFancy = true;
        this.setSoundType(SoundType.PLANT);
        this.setDefaultState(this.blockState.getBaseState().withProperty(CHECK_DECAY, false).withProperty(DECAYABLE, false));
    }

    public void setSapling(Block sapling) {
        this.sapling = sapling;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, CHECK_DECAY, DECAYABLE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(DECAYABLE, (meta & 4) == 0).withProperty(CHECK_DECAY, (meta & 8) > 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int meta = 0;
        if (!state.getValue(DECAYABLE)) {
            meta |= 4;
        }
        if (state.getValue(CHECK_DECAY)) {
            meta |= 8;
        }
        return meta;
    }

    @Override
    public BlockPlanks.EnumType getWoodType(int meta) {
        return BlockPlanks.EnumType.OAK;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this.sapling);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    protected int getSaplingDropChance(IBlockState state) {
        return 20;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
    }

    /**
     * Як ванільне листя: «гарна» графіка — з дірками, «швидка» — суцільне. Налаштування беремо з ванільного
     * дубового листя (RenderGlobal оновлює лише його), на сервері воно завжди «швидке», як у ванілі.
     */
    private static boolean fancy() {
        return !net.minecraft.init.Blocks.LEAVES.isOpaqueCube(net.minecraft.init.Blocks.LEAVES.getDefaultState());
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return !fancy();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return fancy() ? BlockRenderLayer.CUTOUT_MIPPED : BlockRenderLayer.SOLID;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, net.minecraft.world.IBlockAccess world, BlockPos pos, net.minecraft.util.EnumFacing side) {
        this.leavesFancy = fancy();
        return super.shouldSideBeRendered(state, world, pos, side);
    }

    /** Поставлене гравцем листя не опадає (як ванільне: DECAYABLE=false). */
    @Override
    public IBlockState getStateForPlacement(net.minecraft.world.World world, BlockPos pos, net.minecraft.util.EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, net.minecraft.entity.EntityLivingBase placer, net.minecraft.util.EnumHand hand) {
        return this.getDefaultState().withProperty(DECAYABLE, false).withProperty(CHECK_DECAY, false);
    }
}
