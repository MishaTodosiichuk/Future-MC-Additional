package com.futuremcadditional.block;

import com.futuremcadditional.tileentity.TileEntityShelf;

import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Полиця (як у 1.21.9): тонкий блок на 3 предмети. ПКМ по слоту з предметом у руці — поміняти
 * предмет у руці з предметом на полиці, порожньою рукою — забрати.
 */
public class BlockShelf extends BlockFacingWood {
    public static final PropertyDirection FACING = BlockFacingWood.FACING;
    private static final AxisAlignedBB[] AABB = new AxisAlignedBB[4];

    static {
        // індекс = getHorizontalIndex(): south, west, north, east; задня стінка протилежна лицю
        AABB[EnumFacing.NORTH.getHorizontalIndex()] = new AxisAlignedBB(0, 0, 11 / 16D, 1, 1, 1);
        AABB[EnumFacing.SOUTH.getHorizontalIndex()] = new AxisAlignedBB(0, 0, 0, 1, 1, 5 / 16D);
        AABB[EnumFacing.WEST.getHorizontalIndex()] = new AxisAlignedBB(11 / 16D, 0, 0, 1, 1, 1);
        AABB[EnumFacing.EAST.getHorizontalIndex()] = new AxisAlignedBB(0, 0, 0, 5 / 16D, 1, 1);
    }

    public BlockShelf() {
        super();
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex();
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return AABB[state.getValue(FACING).getHorizontalIndex()];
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
        return face == state.getValue(FACING).getOpposite() ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityShelf();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        EnumFacing front = state.getValue(FACING);
        if (facing != front || !player.capabilities.allowEdit) {
            return false; // у пригодницькому режимі предмети з полиць не беруть і не кладуть
        }
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityShelf)) {
            return false;
        }
        TileEntityShelf shelf = (TileEntityShelf) te;
        double t = alongFront(front, hitX, hitZ);
        int slot = t > 1 / 6D ? 0 : (t < -1 / 6D ? 2 : 1);
        ItemStack held = player.getHeldItem(hand);
        ItemStack inSlot = shelf.getStack(slot);
        if (held.isEmpty() && inSlot.isEmpty()) {
            return false;
        }
        if (!world.isRemote) {
            shelf.setStack(slot, held.copy());
            player.setHeldItem(hand, inSlot);
            world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(held.isEmpty() ? "block.shelf.take_item"
                    : inSlot.isEmpty() ? "block.shelf.place_item" : "block.shelf.single_swap"), SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityShelf) {
            ((TileEntityShelf) te).dropAll();
        }
        super.breakBlock(world, pos, state);
    }
}
