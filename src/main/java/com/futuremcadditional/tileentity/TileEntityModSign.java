package com.futuremcadditional.tileentity;

import java.util.List;

import com.futuremcadditional.sign.SignLook;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Табличка з дерева мода (звичайна або висяча). Як у 1.20: текст з обох боків, колір і світіння для кожного боку,
 * віск (після нього табличку не можна редагувати чи фарбувати). Текст можна редагувати повторно (ПКМ порожньою рукою).
 * <p>
 * Ванільний редактор уміє правити лише signText, тому для зворотного боку сервер на час редагування міняє
 * передній і зворотний тексти місцями (swapped) і повертає їх, щойно прийде новий текст (markDirty).
 */
public class TileEntityModSign extends TileEntitySign implements SignLook {

    /** Максимальна відстань (у квадраті) від гравця до таблички, з якої сервер приймає новий текст. */
    private static final double MAX_EDIT_DISTANCE_SQ = 8.0D * 8.0D;

    public final ITextComponent[] backText = { new TextComponentString(""), new TextComponentString(""),
            new TextComponentString(""), new TextComponentString("") };
    private EnumDyeColor color = EnumDyeColor.BLACK, backColor = EnumDyeColor.BLACK;
    private boolean glowing, backGlowing, waxed;
    /** Тексти обміняно для редагування зворотного боку (див. опис класу). */
    private boolean swapped;

    /**
     * Ванільний сервер приймає текст від клієнта, якщо getIsEditable() == true і getPlayer() — цей гравець,
     * але не перевіряє відстань. Тому на сервері дозволяємо лише одне редагування після відкриття
     * редактора (див. markDirty) і лише поруч із табличкою. На клієнті — завжди true (екран редагування).
     */
    @Override
    public boolean getIsEditable() {
        if (this.world == null || this.world.isRemote) {
            return true;
        }
        EntityPlayer p = this.getPlayer();
        return !this.waxed && p != null && !p.isDead && p.world == this.world
                && p.getDistanceSqToCenter(this.pos) <= MAX_EDIT_DISTANCE_SQ;
    }

    /** Сервер викликає markDirty одразу після запису тексту з пакета — закриваємо сесію редагування. */
    @Override
    public void markDirty() {
        super.markDirty();
        if (this.world != null && !this.world.isRemote) {
            this.setPlayer(null);
            this.unswap();
        }
    }

    // ---- зворотний бік ----

    /** Перед редагуванням зворотного боку (сервер). */
    public void swapForBack() {
        if (!this.swapped) {
            this.swapTexts();
            this.swapped = true;
        }
    }

    /** Повертає тексти на місця (якщо редагування зворотного боку перервалось, наприклад гравець вийшов). */
    public void unswap() {
        if (this.swapped) {
            this.swapTexts();
            this.swapped = false;
        }
    }

    private void swapTexts() {
        for (int i = 0; i < 4; i++) {
            ITextComponent t = this.signText[i];
            this.signText[i] = this.backText[i];
            this.backText[i] = t;
        }
    }

    public boolean isSwapped() {
        return this.swapped;
    }

    /** Текст боку так, як його треба показувати (з урахуванням обміну на час редагування). */
    public ITextComponent[] getText(boolean back) {
        return back != this.swapped ? this.backText : this.signText;
    }

    // ---- колір, світіння, віск ----

    @Override
    public EnumDyeColor getColor(boolean back) {
        return back ? this.backColor : this.color;
    }

    @Override
    public boolean isGlowing(boolean back) {
        return back ? this.backGlowing : this.glowing;
    }

    @Override
    public boolean isWaxed() {
        return this.waxed;
    }

    @Override
    public void setLook(boolean back, EnumDyeColor c, boolean glow, boolean wax) {
        if (back) {
            this.backColor = c;
            this.backGlowing = glow;
        } else {
            this.color = c;
            this.glowing = glow;
        }
        this.waxed = wax;
        if (this.world != null && !this.world.isRemote) {
            super.markDirty(); // без закриття сесії редагування (див. markDirty)
            this.sync();
        }
    }

    public void sync() {
        IBlockState st = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, st, st, 3);
    }

    // ---- NBT: на диск — завжди у звичайному порядку; клієнту — як є, з прапорцем обміну ----

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        boolean was = this.swapped;
        this.unswap();
        this.writeAll(tag);
        if (was) {
            this.swapForBack();
        }
        return tag;
    }

    private void writeAll(NBTTagCompound tag) {
        super.writeToNBT(tag);
        for (int i = 0; i < 4; i++) {
            tag.setString("BackText" + (i + 1), ITextComponent.Serializer.componentToJson(this.backText[i]));
        }
        tag.setString("Color", this.color.getName());
        tag.setBoolean("GlowingText", this.glowing);
        tag.setString("BackColor", this.backColor.getName());
        tag.setBoolean("BackGlowingText", this.backGlowing);
        tag.setBoolean("Waxed", this.waxed);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = new NBTTagCompound();
        this.writeAll(tag);
        tag.setBoolean("Swapped", this.swapped);
        return tag;
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 9, this.getUpdateTag());
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        for (int i = 0; i < 4; i++) {
            String json = tag.getString("BackText" + (i + 1));
            ITextComponent c = null;
            if (!json.isEmpty()) {
                try {
                    c = ITextComponent.Serializer.jsonToComponent(json);
                } catch (Exception e) {
                    c = new TextComponentString(json);
                }
            }
            this.backText[i] = c != null ? c : new TextComponentString("");
        }
        this.color = color(tag.getString("Color"));
        this.glowing = tag.getBoolean("GlowingText");
        this.backColor = color(tag.getString("BackColor"));
        this.backGlowing = tag.getBoolean("BackGlowingText");
        this.waxed = tag.getBoolean("Waxed");
        this.swapped = tag.getBoolean("Swapped");
    }

    private static EnumDyeColor color(String name) {
        for (EnumDyeColor c : EnumDyeColor.values()) {
            if (c.getName().equals(name)) {
                return c;
            }
        }
        return EnumDyeColor.BLACK;
    }

    /**
     * Використовується лише екраном редагування ванільної таблички для повороту превʼю.
     * Наш рендерер бере напрям з блоку, тому тут завжди 0 (табличка дивиться на гравця).
     */
    @Override
    public int getBlockMetadata() {
        return 0;
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    // ---- кеш рядків для рендеру (лише клієнт) ----
    // Розбиття й форматування тексту раніше виконувалося щокадру для кожної таблички.
    // Тепер — лише коли змінився сам рядок (новий об'єкт після редагування чи пакета) або ширина.
    private final ITextComponent[] renderSource = new ITextComponent[8];
    private final String[] renderText = new String[8];
    private final int[] renderWidth = new int[8];
    private int renderMaxWidth = -1;

    /** Готовий до малювання рядок (порожній, якщо нема що малювати). */
    @SideOnly(Side.CLIENT)
    public String getRenderText(boolean back, int line, int maxWidth, FontRenderer fr) {
        int k = this.refresh(back, line, maxWidth, fr);
        return this.renderText[k];
    }

    @SideOnly(Side.CLIENT)
    public int getRenderWidth(boolean back, int line, int maxWidth, FontRenderer fr) {
        int k = this.refresh(back, line, maxWidth, fr);
        return this.renderWidth[k];
    }

    @SideOnly(Side.CLIENT)
    private int refresh(boolean back, int line, int maxWidth, FontRenderer fr) {
        if (maxWidth != this.renderMaxWidth) {
            java.util.Arrays.fill(this.renderSource, null);
            java.util.Arrays.fill(this.renderText, null);
            this.renderMaxWidth = maxWidth;
        }
        int k = (back ? 4 : 0) + line;
        ITextComponent src = this.getText(back)[line];
        if (this.renderText[k] != null && this.renderSource[k] == src) {
            return k;
        }
        String s = "";
        if (src != null) {
            List<ITextComponent> list = GuiUtilRenderComponents.splitText(src, maxWidth, fr, false, true);
            s = list != null && !list.isEmpty() ? list.get(0).getFormattedText() : "";
        }
        this.renderSource[k] = src;
        this.renderText[k] = s;
        this.renderWidth[k] = s.isEmpty() ? 0 : fr.getStringWidth(s);
        return k;
    }
}
