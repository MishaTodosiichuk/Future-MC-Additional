package com.futuremcadditional.client;

import java.lang.reflect.Field;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockHangingSignBase;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityModSign;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Екран редагування висячої таблички як HangingSignEditScreen у 26.x: плаский малюнок таблички (балка, ланцюги, дошка)
 * збільшений у 4.5 раза, текст поверх нього, рядок до 60 пікселів.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public class GuiEditHangingSign extends GuiEditSign {
    private static final int MAX_WIDTH = 60;
    private static Field signField, lineField;
    private final TileEntityModSign sign;
    private final ResourceLocation texture;
    private int ticks;

    public GuiEditHangingSign(TileEntityModSign sign, String wood) {
        super(sign);
        this.sign = sign;
        this.texture = new ResourceLocation(FutureMCAdditional.MODID, "textures/gui/hanging_signs/" + wood + ".png");
    }

    @SubscribeEvent
    public static void onOpen(GuiOpenEvent event) {
        if (!(event.getGui() instanceof GuiEditSign) || event.getGui() instanceof GuiEditHangingSign) {
            return;
        }
        TileEntitySign te = (TileEntitySign) get(event.getGui(), signField());
        if (!(te instanceof TileEntityModSign) || te.getWorld() == null) {
            return;
        }
        Block block = te.getWorld().getBlockState(te.getPos()).getBlock();
        if (!(block instanceof BlockHangingSignBase)) {
            return;
        }
        for (int i = 0; i < ModBlocks.WOODS.length; i++) {
            if (block == ModBlocks.HANGING_SIGNS[i] || block == ModBlocks.WALL_HANGING_SIGNS[i]) {
                event.setGui(new GuiEditHangingSign((TileEntityModSign) te, ModBlocks.WOODS[i]));
                return;
            }
        }
    }

    // приватні поля GuiEditSign: tileSign і editLine (друге int-поле; перше — лічильник кадрів)
    private static Field signField() {
        if (signField == null) {
            for (Field f : GuiEditSign.class.getDeclaredFields()) {
                if (f.getType() == TileEntitySign.class) {
                    f.setAccessible(true);
                    signField = f;
                }
            }
        }
        return signField;
    }

    private static Field lineField() {
        if (lineField == null) {
            int n = 0;
            for (Field f : GuiEditSign.class.getDeclaredFields()) {
                if (f.getType() == int.class && n++ == 1) {
                    f.setAccessible(true);
                    lineField = f;
                }
            }
        }
        return lineField;
    }

    private static Object get(Object o, Field f) {
        try {
            return f == null ? null : f.get(o);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private int editLine() {
        Object v = get(this, lineField());
        // & 3: якщо поле визначилось не те (інший порядок полів у збірці), не впасти з ArrayIndexOutOfBounds
        return v instanceof Integer ? (Integer) v & 3 : 0;
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.ticks++;
    }

    @Override
    protected void keyTyped(char c, int key) throws java.io.IOException {
        int line = this.editLine();
        ITextComponent before = this.sign.signText[line];
        super.keyTyped(c, key);
        ITextComponent after = this.sign.signText[line];
        if (after != null && this.fontRenderer.getStringWidth(after.getUnformattedText()) > MAX_WIDTH) {
            this.sign.signText[line] = before; // у висячої таблички рядок коротший
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        this.sign.lineBeingEdited = -1; // інакше на табличці у світі лишаються «> <»
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRenderer, I18n.format("futuremc_additional.hanging_sign.edit"), this.width / 2, 40, 0xFFFFFF);
        int cx = this.width / 2, cy = this.height / 2;
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        Minecraft.getMinecraft().getTextureManager().bindTexture(this.texture);
        Gui.drawModalRectWithCustomSizedTexture(cx - 36, cy - 72, 0, 0, 72, 72, 72, 72);
        int line = this.editLine();
        com.futuremcadditional.tileentity.TileEntityModSign ms = (com.futuremcadditional.tileentity.TileEntityModSign) this.sign;
        int textColor = SignTextDrawer.textColor(ms.getColor(ms.isSwapped()), ms.isGlowing(ms.isSwapped()));
        for (int i = 0; i < 4; i++) {
            ITextComponent t = this.sign.signText[i];
            String s = t == null ? "" : t.getUnformattedText();
            if (i == line && this.ticks / 6 % 2 == 0) {
                s = "> " + s + " <";
            }
            this.fontRenderer.drawString(s, cx - this.fontRenderer.getStringWidth(s) / 2, cy - 40 + i * 9, textColor);
        }
        for (GuiButton b : this.buttonList) {
            b.drawButton(this.mc, mouseX, mouseY, partialTicks);
        }
    }
}
