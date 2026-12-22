package com.futuremcadditional.tileentity;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Зберігає книгу, що лежить на кафедрі, і відкриту сторінку (для компаратора, як у 1.14+). */
public class TileEntityLectern extends TileEntity {
    private ItemStack book = ItemStack.EMPTY;

    /** Книгу малює окремий рендер лише на кафедрі з книгою: такий блок рендер пропускає ще до перевірки видимості й освітлення. */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0 && !this.book.isEmpty();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        return new net.minecraft.util.math.AxisAlignedBB(this.pos.add(-1, -1, -1), this.pos.add(2, 2, 2)); // із запасом; без запитів до блока щокадру
    }
    private int page;
    /** Імпульс редстоуну після перегортання (2 тіки, BlockLectern.signalPageChange). На диск не пишеться. */
    public boolean powered;

    public ItemStack getBook() {
        return book;
    }

    public void setBook(ItemStack stack) {
        this.book = stack;
        this.page = 0;
        this.markDirty();
        if (this.world != null) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
            this.world.updateComparatorOutputLevel(this.pos, state.getBlock());
        }
    }

    public int getPage() {
        return this.page;
    }

    /** Кількість сторінок (сервер знає повну книгу; клієнти — лише обкладинку). */
    public int getPageCount() {
        NBTTagCompound tag = this.book.getTagCompound();
        return tag == null ? 0 : tag.getTagList("pages", net.minecraftforge.common.util.Constants.NBT.TAG_STRING).tagCount();
    }

    private int clampPage(int wanted) {
        return Math.max(0, Math.min(wanted, Math.max(this.getPageCount() - 1, 0)));
    }

    /** Гравець перегорнув сторінку (сервер). */
    public void setPage(int wanted) {
        int p = this.clampPage(wanted);
        if (p != this.page && !this.book.isEmpty()) {
            this.page = p;
            this.markDirty();
            com.futuremcadditional.block.BlockLectern.signalPageChange(this.world, this.pos);
        }
    }

    /** Сигнал компаратора, як у 26.4: 1..15 за тим, наскільки далеко відкрита книга. */
    public int getRedstoneSignal() {
        if (this.book.isEmpty()) {
            return 0;
        }
        int count = this.getPageCount();
        float progress = count > 1 ? (float) this.page / (count - 1.0F) : 1.0F;
        return net.minecraft.util.math.MathHelper.floor(progress * 14.0F) + 1;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.book = new ItemStack(compound.getCompoundTag("Book"));
        this.page = Math.max(0, compound.getInteger("Page")); // сервер зберігає вже обмежену setPage сторінку
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setTag("Book", this.book.writeToNBT(new NBTTagCompound()));
        compound.setInteger("Page", this.page);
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
            com.futuremcadditional.FutureMCAdditional.proxy.openLectern(this.pos, this.book, this.page);
        }
    }
}
