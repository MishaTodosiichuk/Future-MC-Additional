package com.futuremcadditional.sign;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.tileentity.TileEntityModSign;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Колір/світіння/віск для чужих табличок (ваніль, Future MC): зберігається як capability у NBT таблички (ForgeCaps),
 * тож потрапляє і в збереження, і в пакет оновлення таблички без власної мережі.
 */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
public class VanillaSignLook implements SignLook, ICapabilitySerializable<NBTTagCompound> {
    @CapabilityInject(VanillaSignLook.class)
    public static Capability<VanillaSignLook> CAP = null;
    private static final ResourceLocation KEY = new ResourceLocation(FutureMCAdditional.MODID, "sign_look");

    /**
     * Клієнт: таблички, щойно прочитані з пакета/чанка. SignLookClient переносить текст пофарбованих у shown і малює
     * його сам, а рідний рендер (і пакетний рендер Devilica) бачить порожню табличку.
     */
    public static final java.util.Set<TileEntitySign> CLIENT_PENDING =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Клієнт: справжній текст пофарбованої таблички (рядки вже обрізані до ширини) і їхня ширина. */
    public String[] shownLines;
    public int[] shownWidths;

    private final TileEntitySign sign;
    private EnumDyeColor color = EnumDyeColor.BLACK;
    private boolean glowing, waxed;

    public VanillaSignLook(TileEntitySign sign) {
        this.sign = sign;
    }

    public static void register() {
        CapabilityManager.INSTANCE.register(VanillaSignLook.class, new Capability.IStorage<VanillaSignLook>() {
            @Override
            public NBTBase writeNBT(Capability<VanillaSignLook> c, VanillaSignLook i, EnumFacing s) {
                return i.serializeNBT();
            }

            @Override
            public void readNBT(Capability<VanillaSignLook> c, VanillaSignLook i, EnumFacing s, NBTBase nbt) {
                i.deserializeNBT((NBTTagCompound) nbt);
            }
        }, () -> new VanillaSignLook(null));
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<TileEntity> event) {
        if (event.getObject() instanceof TileEntitySign && !(event.getObject() instanceof TileEntityModSign)) {
            event.addCapability(KEY, new VanillaSignLook((TileEntitySign) event.getObject()));
        }
    }

    /** Чи текст треба малювати не ванільним рендером (колір не чорний або світиться). */
    public boolean isCustom() {
        return this.glowing || this.color != EnumDyeColor.BLACK;
    }

    @Override
    public EnumDyeColor getColor(boolean back) {
        return this.color;
    }

    @Override
    public boolean isGlowing(boolean back) {
        return this.glowing;
    }

    @Override
    public boolean isWaxed() {
        return this.waxed;
    }

    @Override
    public void setLook(boolean back, EnumDyeColor color, boolean glowing, boolean waxed) {
        this.color = color;
        this.glowing = glowing;
        this.waxed = waxed;
        if (this.sign != null && this.sign.getWorld() != null && !this.sign.getWorld().isRemote) {
            if (waxed) {
                lock(this.sign);
            }
            this.sign.markDirty();
            IBlockState st = this.sign.getWorld().getBlockState(this.sign.getPos());
            this.sign.getWorld().notifyBlockUpdate(this.sign.getPos(), st, st, 3);
        }
    }

    /**
     * Сервер: закрити табличку для редагування. Ванільний обробник CPacketUpdateSign приймає текст, лише якщо
     * isEditable == true, тож навощену табличку не перепише навіть мод, що відкриває редактор повторно.
     */
    public static void lock(TileEntitySign sign) {
        sign.setPlayer(null);
        try {
            ObfuscationReflectionHelper.setPrivateValue(TileEntitySign.class, sign, false, "field_145916_j"); // isEditable
        } catch (RuntimeException e) {
            if (!lockWarned) {
                lockWarned = true;
                FutureMCAdditional.log().warn("Не вдалося заблокувати редагування навощеної таблички: {}", e.toString());
            }
        }
    }

    private static boolean lockWarned;

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CAP;
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        return capability == CAP ? CAP.cast(this) : null;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Color", this.color.getName());
        t.setBoolean("GlowingText", this.glowing);
        t.setBoolean("Waxed", this.waxed);
        return t;
    }

    @Override
    public void deserializeNBT(NBTTagCompound t) {
        this.color = EnumDyeColor.BLACK;
        for (EnumDyeColor c : EnumDyeColor.values()) {
            if (c.getName().equals(t.getString("Color"))) {
                this.color = c;
            }
        }
        this.glowing = t.getBoolean("GlowingText");
        this.waxed = t.getBoolean("Waxed");
        if (this.sign != null && net.minecraftforge.fml.common.FMLCommonHandler.instance().getEffectiveSide().isClient()) {
            CLIENT_PENDING.add(this.sign); // текст таблички читається вже після capability
        }
    }
}
