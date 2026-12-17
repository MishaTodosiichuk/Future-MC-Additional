package com.futuremcadditional.tileentity;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Простий тайл-ентіті з кількома слотами, які синхронізуються з клієнтом (для рендеру). */
public abstract class TileEntitySlots extends TileEntity {
    protected final NonNullList<ItemStack> items;

    protected TileEntitySlots(int size) {
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public int size() {
        return this.items.size();
    }

    public ItemStack getStack(int slot) {
        return this.items.get(slot);
    }

    public void setStack(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        this.onChanged();
    }

    protected void onChanged() {
        this.markDirty();
        if (this.world != null && !this.world.isRemote) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
            this.world.updateComparatorOutputLevel(this.pos, state.getBlock());
        }
    }

    public void dropAll() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                InventoryHelper.spawnItemStack(this.world, this.pos.getX(), this.pos.getY(), this.pos.getZ(), stack);
            }
        }
        this.items.clear();
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.items.clear();
        ItemStackHelper.loadAllItems(compound, this.items);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        ItemStackHelper.saveAllItems(compound, this.items, true);
        return compound;
    }

    /**
     * Клієнту — лише те, що потрібно для рендеру: без сторінок книг, вмісту шалкерів тощо. Інакше кілька полиць
     * з книгами чи набитими шалкерами роздувають пакет чанка понад 2 МБ і гравців викидає з сервера.
     */
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound compound = super.writeToNBT(new NBTTagCompound());
        NonNullList<ItemStack> light = NonNullList.withSize(this.items.size(), ItemStack.EMPTY);
        for (int i = 0; i < this.items.size(); i++) {
            light.set(i, forClient(this.items.get(i)));
        }
        ItemStackHelper.saveAllItems(compound, light, true);
        return compound;
    }

    /** Найбільший NBT предмета (у символах toString), який ще надсилаємо клієнту як є. */
    private static final int MAX_CLIENT_TAG = 1024;

    /** Копія предмета для клієнта: без важких тегів; якщо решта NBT все одно велика — без NBT взагалі. */
    public static ItemStack forClient(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTagCompound()) {
            return stack;
        }
        ItemStack copy = stack.copy();
        NBTTagCompound tag = copy.getTagCompound();
        tag.removeTag("pages");
        tag.removeTag("BlockEntityTag");
        tag.removeTag("Items");
        if (tag.hasNoTags() || tag.toString().length() > MAX_CLIENT_TAG) {
            copy.setTagCompound(null);
        }
        return copy;
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        this.readFromNBT(pkt.getNbtCompound());
        if (this.world != null) {
            this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
        }
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
}
