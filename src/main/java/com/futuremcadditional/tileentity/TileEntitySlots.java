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
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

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

    // ---- лійки й труби (IItemHandler), як Container у 26.4 ----

    /** Чи слот приймає такий предмет (лійки, труби). */
    protected boolean accepts(ItemStack stack) {
        return true;
    }

    /** Скільки предметів уміщує слот. */
    protected int slotLimit() {
        return 64;
    }

    /** Слот змінила лійка чи труба. */
    protected void setStackByHandler(int slot, ItemStack stack) {
        this.setStack(slot, stack);
    }

    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return TileEntitySlots.this.items.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return TileEntitySlots.this.items.get(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !TileEntitySlots.this.accepts(stack)) {
                return stack;
            }
            ItemStack in = TileEntitySlots.this.items.get(slot);
            if (!in.isEmpty() && !ItemHandlerHelper.canItemStacksStack(in, stack)) {
                return stack;
            }
            int limit = Math.min(this.getSlotLimit(slot), stack.getMaxStackSize());
            int room = limit - in.getCount();
            if (room <= 0) {
                return stack;
            }
            int moved = Math.min(room, stack.getCount());
            if (!simulate) {
                ItemStack next = stack.copy();
                next.setCount(in.getCount() + moved);
                TileEntitySlots.this.setStackByHandler(slot, next);
            }
            if (moved == stack.getCount()) {
                return ItemStack.EMPTY;
            }
            ItemStack rest = stack.copy();
            rest.shrink(moved);
            return rest;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack in = TileEntitySlots.this.items.get(slot);
            if (amount <= 0 || in.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int n = Math.min(amount, in.getCount());
            ItemStack out = in.copy();
            out.setCount(n);
            if (!simulate) {
                ItemStack left = in.copy();
                left.shrink(n);
                TileEntitySlots.this.setStackByHandler(slot, left.isEmpty() ? ItemStack.EMPTY : left);
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return TileEntitySlots.this.slotLimit();
        }
    };

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, facing);
    }

    @Override
    @Nullable
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.handler);
        }
        return super.getCapability(capability, facing);
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
}
