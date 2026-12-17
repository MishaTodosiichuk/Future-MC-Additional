package com.futuremcadditional.tileentity;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/** Зберігає книгу, що лежить на кафедрі. */
public class TileEntityLectern extends TileEntity {
    private ItemStack book = ItemStack.EMPTY;

    public ItemStack getBook() {
        return book;
    }

    public void setBook(ItemStack stack) {
        this.book = stack;
        this.markDirty();
        if (this.world != null) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.book = new ItemStack(compound.getCompoundTag("Book"));
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setTag("Book", this.book.writeToNBT(new NBTTagCompound()));
        return compound;
    }

    /** Не перестворювати тайл-ентіті при зміні has_book, інакше книга губиться. */
    @Override
    public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
                                 IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    // Синхронізація з клієнтом. Усім — книга без сторінок (для рендеру досить), щоб кафедри з книгами не роздували
    // пакет чанка. Повну книгу отримує лише гравець, який її відкриває (getOpenPacket).
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound compound = super.writeToNBT(new NBTTagCompound());
        compound.setTag("Book", TileEntitySlots.forClient(this.book).writeToNBT(new NBTTagCompound()));
        return compound;
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    /** Пакет для одного гравця: повна книга й прапорець «відкрити». */
    public SPacketUpdateTileEntity getOpenPacket() {
        NBTTagCompound compound = this.writeToNBT(new NBTTagCompound());
        compound.setBoolean("Open", true);
        return new SPacketUpdateTileEntity(this.pos, 0, compound);
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        NBTTagCompound compound = pkt.getNbtCompound();
        this.readFromNBT(compound);
        if (compound.getBoolean("Open") && !this.book.isEmpty()) {
            com.futuremcadditional.FutureMCAdditional.proxy.openBook(null, this.book);
        }
    }
}
