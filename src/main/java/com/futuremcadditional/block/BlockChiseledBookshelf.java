package com.futuremcadditional.block;

import com.futuremcadditional.tileentity.TileEntityChiseledBookshelf;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Різьблена книжкова шафа: 6 слотів для книг, ПКМ по слоту — покласти/забрати книгу. */
public class BlockChiseledBookshelf extends BlockFacingWood {
    public static final PropertyBool[] SLOTS = new PropertyBool[6];

    static {
        for (int i = 0; i < 6; i++) {
            SLOTS[i] = PropertyBool.create("slot_" + i + "_occupied");
        }
    }

    public BlockChiseledBookshelf() {
        super();
        IBlockState state = this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
        for (PropertyBool p : SLOTS) {
            state = state.withProperty(p, false);
        }
        this.setDefaultState(state);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        IProperty<?>[] props = new IProperty<?>[7];
        props[0] = FACING;
        System.arraycopy(SLOTS, 0, props, 1, 6);
        return new BlockStateContainer(this, props);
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
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityChiseledBookshelf) {
            TileEntityChiseledBookshelf shelf = (TileEntityChiseledBookshelf) te;
            for (int i = 0; i < 6; i++) {
                state = state.withProperty(SLOTS[i], !shelf.getStack(i).isEmpty());
            }
        }
        return state;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityChiseledBookshelf();
    }

    public static boolean isBook(ItemStack stack) {
        Item i = stack.getItem();
        return i == Items.BOOK || i == Items.WRITABLE_BOOK || i == Items.WRITTEN_BOOK || i == Items.ENCHANTED_BOOK
                || i == Items.KNOWLEDGE_BOOK;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        EnumFacing front = state.getValue(FACING);
        if (facing != front || !player.capabilities.allowEdit) {
            return false; // у пригодницькому режимі предмети з полиць не беруть і не кладуть
        }
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileEntityChiseledBookshelf)) {
            return false;
        }
        TileEntityChiseledBookshelf shelf = (TileEntityChiseledBookshelf) te;
        double t = alongFront(front, hitX, hitZ);
        int col = t >= 2 / 16D ? 0 : (t >= -3 / 16D ? 1 : 2);
        int slot = (hitY >= 0.5F ? 0 : 3) + col;
        ItemStack held = player.getHeldItem(hand);
        ItemStack inSlot = shelf.getStack(slot);

        if (!inSlot.isEmpty()) {
            if (!world.isRemote) {
                shelf.setStackAndRemember(slot, ItemStack.EMPTY);
                if (!player.addItemStackToInventory(inSlot)) {
                    player.dropItem(inSlot, false);
                }
                world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(inSlot.getItem() == Items.ENCHANTED_BOOK ? "block.chiseled_bookshelf.pickup.enchanted"
                        : "block.chiseled_bookshelf.pickup"), SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
            return true;
        }
        if (isBook(held)) {
            if (!world.isRemote) {
                ItemStack one = held.copy();
                one.setCount(1);
                shelf.setStackAndRemember(slot, one);
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
                world.playSound(null, pos, com.futuremcadditional.registry.ModSounds.get(one.getItem() == Items.ENCHANTED_BOOK ? "block.chiseled_bookshelf.insert.enchanted"
                        : "block.chiseled_bookshelf.insert"), SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
            return true;
        }
        return false;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityChiseledBookshelf) {
            ((TileEntityChiseledBookshelf) te).dropAll();
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileEntityChiseledBookshelf ? ((TileEntityChiseledBookshelf) te).getLastSlot() + 1 : 0;
    }
}
