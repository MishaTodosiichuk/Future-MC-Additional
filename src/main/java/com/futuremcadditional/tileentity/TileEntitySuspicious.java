package com.futuremcadditional.tileentity;

import javax.annotation.Nullable;

import com.futuremcadditional.block.BlockSuspicious;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;

/**
 * Підозрілий пісок / гравій (BrushableBlockEntity у 26.4): таблиця здобичі розгортається при першому розчищенні,
 * 10 успішних помахів щіткою (не частіше ніж раз на 10 тіків) — і предмет випадає, а блок стає звичайним.
 * Якщо не чистити 40 тіків, прогрес повертається на 2 помахи кожні 4 тіки.
 */
public class TileEntitySuspicious extends TileEntity {
    private static final int COOLDOWN = 10, RESET_AFTER = 40, REQUIRED = 10;

    private int brushCount;
    private long resetAt, cooldownEnds;
    private ItemStack item = ItemStack.EMPTY;
    @Nullable private EnumFacing hitDirection;
    @Nullable private ResourceLocation lootTable;
    private long lootSeed;

    public void setLootTable(ResourceLocation table, long seed) {
        this.lootTable = table;
        this.lootSeed = seed;
        this.markDirty();
    }

    public ItemStack getItem() {
        return this.item;
    }

    @Nullable
    public EnumFacing getHitDirection() {
        return this.hitDirection;
    }

    /** Предмет видно лише під час чищення щіткою: такий блок рендер пропускає ще до перевірки видимості й освітлення. */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0 && this.hitDirection != null && !this.item.isEmpty();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        return new net.minecraft.util.math.AxisAlignedBB(this.pos.add(-1, -1, -1), this.pos.add(2, 2, 2)); // із запасом; без запитів до блока щокадру
    }

    /** Один помах щіткою (сервер). true — блок розчищено, щітка зношується. */
    public boolean brush(long time, EntityPlayer player, EnumFacing side) {
        if (this.hitDirection == null) {
            this.hitDirection = side;
            this.sync();
        }
        this.resetAt = time + RESET_AFTER;
        if (time < this.cooldownEnds) {
            return false;
        }
        this.cooldownEnds = time + COOLDOWN;
        this.unpackLoot(player);
        int before = completion();
        if (++this.brushCount >= REQUIRED) {
            this.complete(player);
            return true;
        }
        this.world.scheduleUpdate(this.pos, this.getBlockType(), 2);
        if (completion() != before) {
            this.setDusted(completion());
        }
        return false;
    }

    /** Заплановане оновлення: прогрес згасає, коли щітку відвели. */
    public void checkReset() {
        long time = this.world.getTotalWorldTime();
        if (this.brushCount != 0 && time >= this.resetAt) {
            int before = completion();
            this.brushCount = Math.max(0, this.brushCount - 2);
            if (completion() != before) {
                this.setDusted(completion());
            }
            this.resetAt = time + 4;
        }
        if (this.brushCount == 0) {
            if (this.hitDirection != null) {
                this.hitDirection = null;
                this.sync();
            }
            this.resetAt = 0;
            this.cooldownEnds = 0;
        } else {
            this.world.scheduleUpdate(this.pos, this.getBlockType(), 2);
        }
    }

    private int completion() {
        return this.brushCount == 0 ? 0 : this.brushCount < 3 ? 1 : this.brushCount < 6 ? 2 : 3;
    }

    private void setDusted(int dusted) {
        IBlockState state = this.world.getBlockState(this.pos);
        if (state.getBlock() instanceof BlockSuspicious) {
            // TileEntity лишається: shouldRefresh не пересоздає його при зміні DUSTED
            this.world.setBlockState(this.pos, state.withProperty(BlockSuspicious.DUSTED, dusted), 3);
        }
    }

    private void unpackLoot(EntityPlayer player) {
        if (this.lootTable == null || !(this.world instanceof WorldServer)) {
            return;
        }
        LootTable table = this.world.getLootTableManager().getLootTableFromLocation(this.lootTable);
        LootContext.Builder ctx = new LootContext.Builder((WorldServer) this.world).withLuck(player.getLuck()).withPlayer(player);
        java.util.List<ItemStack> loot = table.generateLootForPools(
                this.lootSeed == 0L ? this.world.rand : new java.util.Random(this.lootSeed), ctx.build());
        this.item = loot.isEmpty() ? ItemStack.EMPTY : loot.get(0);
        this.lootTable = null;
        this.markDirty();
        this.sync(); // клієнт малює предмет, що проступає з блока
    }

    private void complete(EntityPlayer player) {
        this.unpackLoot(player);
        IBlockState state = this.world.getBlockState(this.pos);
        BlockSuspicious block = state.getBlock() instanceof BlockSuspicious ? (BlockSuspicious) state.getBlock() : null;
        if (!this.item.isEmpty()) {
            EnumFacing dir = this.hitDirection == null ? EnumFacing.UP : this.hitDirection;
            double size = 0.25D, range = 1.0D - size;
            double x = this.pos.getX() + dir.getFrontOffsetX() + 0.5D * range + size / 2.0D;
            double y = this.pos.getY() + dir.getFrontOffsetY() + 0.5D + size / 2.0D;
            double z = this.pos.getZ() + dir.getFrontOffsetZ() + 0.5D * range + size / 2.0D;
            EntityItem drop = new EntityItem(this.world, x, y, z, this.item.splitStack(this.world.rand.nextInt(21) + 10));
            drop.motionX = drop.motionY = drop.motionZ = 0.0D;
            this.world.spawnEntity(drop);
            if (player instanceof EntityPlayerMP && isSherd(drop.getItem())) {
                com.futuremcadditional.advancement.MechanicTrigger.award(player, "brush_sherd");
            }
        }
        this.item = ItemStack.EMPTY;
        if (block != null) {
            // levelEvent 3008 у 26.4: частинки блока і звук завершення
            ((WorldServer) this.world).spawnParticle(EnumParticleTypes.BLOCK_DUST, this.pos.getX() + 0.5D, this.pos.getY() + 0.5D,
                    this.pos.getZ() + 0.5D, 20, 0.3D, 0.3D, 0.3D, 0.05D, net.minecraft.block.Block.getStateId(state));
            this.world.playSound(null, this.pos, block.completedSound(), SoundCategory.PLAYERS, 1.0F, 1.0F);
            this.world.setBlockState(this.pos, block.turnsInto().getDefaultState(), 3);
        }
    }

    private static boolean isSherd(ItemStack stack) {
        return stack.getItem().getRegistryName() != null && stack.getItem().getRegistryName().getResourcePath().endsWith("_pottery_sherd");
    }

    private void sync() {
        if (this.world != null && !this.world.isRemote) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
        }
    }

    /** Зміна DUSTED не пересоздає TileEntity — здобич і прогрес лишаються. */
    @Override
    public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, IBlockState oldState,
            IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.lootTable = tag.hasKey("LootTable", 8) ? new ResourceLocation(tag.getString("LootTable")) : null;
        this.lootSeed = tag.getLong("LootTableSeed");
        this.item = tag.hasKey("item", 10) ? new ItemStack(tag.getCompoundTag("item")) : ItemStack.EMPTY;
        this.hitDirection = tag.hasKey("hit_direction", 99) ? EnumFacing.getFront(tag.getInteger("hit_direction")) : null;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (this.lootTable != null) {
            tag.setString("LootTable", this.lootTable.toString());
            if (this.lootSeed != 0L) {
                tag.setLong("LootTableSeed", this.lootSeed);
            }
        }
        if (!this.item.isEmpty()) {
            tag.setTag("item", this.item.writeToNBT(new NBTTagCompound()));
        }
        return tag;
    }

    /** Клієнту — лише те, що треба для малювання: напрям і предмет (без таблиці здобичі й зерна). */
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        if (this.hitDirection != null) {
            tag.setInteger("hit_direction", this.hitDirection.getIndex());
        }
        if (!this.item.isEmpty()) {
            tag.setTag("item", TileEntitySlots.forClient(this.item).writeToNBT(new NBTTagCompound()));
        }
        return tag;
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        NBTTagCompound tag = pkt.getNbtCompound();
        this.item = tag.hasKey("item", 10) ? new ItemStack(tag.getCompoundTag("item")) : ItemStack.EMPTY;
        this.hitDirection = tag.hasKey("hit_direction", 99) ? EnumFacing.getFront(tag.getInteger("hit_direction")) : null;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.item = tag.hasKey("item", 10) ? new ItemStack(tag.getCompoundTag("item")) : ItemStack.EMPTY;
        this.hitDirection = tag.hasKey("hit_direction", 99) ? EnumFacing.getFront(tag.getInteger("hit_direction")) : null;
    }
}
