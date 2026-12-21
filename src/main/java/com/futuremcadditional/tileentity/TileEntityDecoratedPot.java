package com.futuremcadditional.tileentity;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/** Вміст горщика (1.20.3+): один стос одного предмета (до 64). Лійки й компаратори працюють. */
public class TileEntityDecoratedPot extends TileEntity {
    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            TileEntityDecoratedPot.this.markDirty();
        }
    };

    /** Грані як у 26.x: 0 — задня, 1 — ліва, 2 — права, 3 — передня; значення — ід предмета (цеглина або черепок). */
    public static final String BRICK = "minecraft:brick";
    private final String[] sherds = { BRICK, BRICK, BRICK, BRICK };

    public String[] getSherds() {
        return this.sherds.clone();
    }

    /** Ключ для моделі: чотири ідентифікатори через кому. */
    public String sherdKey() {
        return String.join(",", this.sherds);
    }

    public static NBTTagCompound sherdsTag(String[] sides) {
        NBTTagCompound t = new NBTTagCompound();
        net.minecraft.nbt.NBTTagList l = new net.minecraft.nbt.NBTTagList();
        for (String s : sides) {
            l.appendTag(new net.minecraft.nbt.NBTTagString(s));
        }
        t.setTag("sherds", l);
        return t;
    }

    /**
     * Дозволено лише цеглину чи черепок мода: інакше горщик з підробленим NBT (креатив, команди) при розбитті
     * видавав би будь-які предмети (наприклад, алмазні блоки).
     */
    private static boolean valid(String id) {
        if (BRICK.equals(id)) {
            return true;
        }
        for (net.minecraft.item.Item it : com.futuremcadditional.registry.ModBlocks.SHERD_ITEMS) {
            if (String.valueOf(it.getRegistryName()).equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Грані з NBT (BlockEntityTag предмета або блока); null — немає. */
    public static String[] readSherds(NBTTagCompound t) {
        if (t == null || !t.hasKey("sherds", 9)) {
            return null;
        }
        net.minecraft.nbt.NBTTagList l = t.getTagList("sherds", 8);
        String[] r = { BRICK, BRICK, BRICK, BRICK };
        for (int i = 0; i < 4 && i < l.tagCount(); i++) {
            r[i] = valid(l.getStringTagAt(i)) ? l.getStringTagAt(i) : BRICK;
        }
        return r;
    }

    /** Предмет горщика з цими гранями (без NBT, якщо всі — цеглини). */
    public static ItemStack potStack(String[] sides) {
        ItemStack st = new ItemStack(com.futuremcadditional.registry.ModBlocks.DECORATED_POT);
        boolean plain = true;
        for (String s : sides) {
            plain &= BRICK.equals(s);
        }
        if (!plain) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag("BlockEntityTag", sherdsTag(sides));
            st.setTagCompound(tag);
        }
        return st;
    }

    public ItemStack getStack() {
        return this.items.getStackInSlot(0);
    }

    /** Покласти один предмет з руки; true — поклали. */
    public boolean insertOne(ItemStack from) {
        ItemStack one = from.copy();
        one.setCount(1);
        if (!this.items.insertItem(0, one, false).isEmpty()) {
            return false;
        }
        from.shrink(1);
        return true;
    }

    public int comparator() {
        ItemStack s = this.getStack();
        if (s.isEmpty()) {
            return 0;
        }
        return 1 + (int) (14.0F * s.getCount() / Math.min(64, s.getMaxStackSize())); // з округленням донизу, як у Container
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.items.deserializeNBT(tag.getCompoundTag("Items"));
        String[] r = readSherds(tag);
        if (r != null) {
            System.arraycopy(r, 0, this.sherds, 0, 4);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setTag("Items", this.items.serializeNBT());
        tag.merge(sherdsTag(this.sherds));
        return tag;
    }

    // клієнту потрібні грані (для моделі)
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound t = super.writeToNBT(new NBTTagCompound()); // координати, без вмісту
        t.merge(sherdsTag(this.sherds));
        return t;
    }

    @Override
    public net.minecraft.network.play.server.SPacketUpdateTileEntity getUpdatePacket() {
        return new net.minecraft.network.play.server.SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(net.minecraft.network.NetworkManager net, net.minecraft.network.play.server.SPacketUpdateTileEntity pkt) {
        this.handleUpdateTag(pkt.getNbtCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        String[] r = readSherds(tag);
        if (r != null) {
            System.arraycopy(r, 0, this.sherds, 0, 4);
        }
        if (this.world != null && this.world.isRemote) {
            this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
        }
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.items);
        }
        return super.getCapability(capability, facing);
    }
}
