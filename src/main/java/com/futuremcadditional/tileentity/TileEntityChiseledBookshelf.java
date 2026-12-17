package com.futuremcadditional.tileentity;

import net.minecraft.nbt.NBTTagCompound;

/** Різьблена книжкова шафа: 6 книг. Компаратор видає номер останнього зміненого слота. */
public class TileEntityChiseledBookshelf extends TileEntitySlots {
    private int lastSlot = -1;

    public TileEntityChiseledBookshelf() {
        super(6);
    }

    public int getLastSlot() {
        return this.lastSlot;
    }

    public void setStackAndRemember(int slot, net.minecraft.item.ItemStack stack) {
        this.lastSlot = slot;
        this.setStack(slot, stack);
    }

    // лійки: лише книги, по одній у слот; кожна зміна запам'ятовує слот для компаратора (як у 26.4)
    @Override
    protected boolean accepts(net.minecraft.item.ItemStack stack) {
        return com.futuremcadditional.block.BlockChiseledBookshelf.isBook(stack);
    }

    @Override
    protected int slotLimit() {
        return 1;
    }

    @Override
    protected void setStackByHandler(int slot, net.minecraft.item.ItemStack stack) {
        this.setStackAndRemember(slot, stack);
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.lastSlot = compound.hasKey("LastSlot") ? compound.getInteger("LastSlot") : -1;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setInteger("LastSlot", this.lastSlot);
        return compound;
    }
}
