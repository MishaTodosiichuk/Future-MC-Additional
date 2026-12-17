package com.futuremcadditional.entity;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModBlocks;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Світляна рамка: як звичайна, але сама рамка й предмет у ній завжди світяться (повна яскравість). */
public class EntityGlowItemFrame extends EntityItemFrame implements IEntityAdditionalSpawnData {

    public EntityGlowItemFrame(World world) {
        super(world);
    }

    public EntityGlowItemFrame(World world, BlockPos pos, EnumFacing facing) {
        super(world, pos, facing);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getBrightnessForRender() {
        return 0xF000F0;
    }

    @Override
    public float getBrightness() {
        return 1.0F;
    }

    @Override
    public ItemStack getPickedResult(RayTraceResult target) {
        ItemStack held = this.getDisplayedItem();
        return held.isEmpty() ? new ItemStack(ModBlocks.GLOW_ITEM_FRAME) : held.copy();
    }

    /** Як у EntityItemFrame, але випадає світляна рамка. */
    @Override
    public void dropItemOrSelf(@Nullable Entity breaker, boolean dropSelf) {
        if (!this.world.getGameRules().getBoolean("doEntityDrops")) {
            return;
        }
        ItemStack held = this.getDisplayedItem();
        if (breaker instanceof EntityPlayer && ((EntityPlayer) breaker).capabilities.isCreativeMode) {
            this.forgetMap(held);
            return;
        }
        if (dropSelf) {
            this.entityDropItem(new ItemStack(ModBlocks.GLOW_ITEM_FRAME), 0.0F);
        }
        if (!held.isEmpty()) {
            held = held.copy();
            this.forgetMap(held);
            this.entityDropItem(held, 0.0F);
        }
    }

    private void forgetMap(ItemStack stack) {
        if (!stack.isEmpty() && stack.getItem() instanceof ItemMap) {
            MapData data = ((ItemMap) stack.getItem()).getMapData(stack, this.world);
            if (data != null) {
                data.mapDecorations.remove("frame-" + this.getEntityId());
            }
        }
        if (!stack.isEmpty()) {
            stack.setItemFrame(null);
        }
    }

    /** Звук встановлення грає сервер ще до появи рамки на клієнті, тож його задаємо тут (решту — client/SoundReplacer). */
    @Override
    public void playPlaceSound() {
        this.playSound(com.futuremcadditional.registry.ModSounds.get("entity.glow_item_frame.place"), 1.0F, 1.0F);
    }

    // FML створює сутність на клієнті конструктором (World) — напрям і блок передаємо окремо
    @Override
    public void writeSpawnData(ByteBuf buf) {
        buf.writeByte(this.facingDirection.getHorizontalIndex());
        buf.writeLong(this.hangingPosition.toLong());
    }

    @Override
    public void readSpawnData(ByteBuf buf) {
        EnumFacing facing = EnumFacing.getHorizontal(buf.readByte());
        this.hangingPosition = BlockPos.fromLong(buf.readLong());
        this.updateFacingWithBoundingBox(facing);
    }
}
