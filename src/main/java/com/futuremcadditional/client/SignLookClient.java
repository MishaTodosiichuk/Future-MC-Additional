package com.futuremcadditional.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.sign.VanillaSignLook;

import net.minecraft.block.BlockStandingSign;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Текст пофарбованих/світних ванільних табличок (і табличок Future MC). Рідні рендерери не чіпаємо — так зберігається
 * пакетний рендер Devilica для всіх табличок; у пофарбованих на клієнті текст прибирається з самої таблички й
 * малюється тут раз за кадр, із рядками, розбитими один раз при отриманні.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public final class SignLookClient {
    private static final ITextComponent EMPTY = new TextComponentString("");
    private static final double MAX_DIST_SQ = 64.0D * 64.0D;
    private static final Set<TileEntitySign> DRAW = Collections.newSetFromMap(new WeakHashMap<>());

    private SignLookClient() {
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || VanillaSignLook.CLIENT_PENDING.isEmpty()) {
            return;
        }
        List<TileEntitySign> pending = new ArrayList<>(VanillaSignLook.CLIENT_PENDING);
        VanillaSignLook.CLIENT_PENDING.clear();
        FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
        for (TileEntitySign sign : pending) {
            VanillaSignLook look = sign.getCapability(VanillaSignLook.CAP, null);
            if (look == null || !look.isCustom() || sign.signText.length != 4) {
                DRAW.remove(sign); // текст щойно прочитано заново — він на місці
                continue;
            }
            String[] lines = new String[4];
            int[] widths = new int[4];
            boolean any = false;
            for (int j = 0; j < 4; j++) {
                String s = "";
                if (sign.signText[j] != null) {
                    List<ITextComponent> l = GuiUtilRenderComponents.splitText(sign.signText[j], 90, fr, false, true);
                    s = l != null && !l.isEmpty() ? l.get(0).getFormattedText() : "";
                }
                lines[j] = s;
                widths[j] = fr.getStringWidth(s);
                any |= !s.isEmpty();
                sign.signText[j] = EMPTY;
            }
            look.shownLines = lines;
            look.shownWidths = widths;
            if (any) {
                DRAW.add(sign);
            } else {
                DRAW.remove(sign);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLast(RenderWorldLastEvent event) {
        if (DRAW.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null || mc.world == null) {
            return;
        }
        float pt = event.getPartialTicks();
        double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
        double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
        FontRenderer fr = mc.fontRenderer;
        mc.entityRenderer.enableLightmap();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        for (Iterator<TileEntitySign> it = DRAW.iterator(); it.hasNext();) {
            TileEntitySign sign = it.next();
            if (sign.isInvalid() || sign.getWorld() != mc.world) {
                it.remove();
                continue;
            }
            VanillaSignLook look = sign.getCapability(VanillaSignLook.CAP, null);
            BlockPos p = sign.getPos();
            if (look == null || look.shownLines == null || p.distanceSqToCenter(cx, cy, cz) > MAX_DIST_SQ
                    || !SignTextDrawer.inTextRange(p.distanceSqToCenter(cx, cy, cz))) {
                continue;
            }
            int meta = sign.getBlockMetadata();
            boolean standing = sign.getBlockType() instanceof BlockStandingSign;
            float deg = standing ? meta * 360 / 16.0F : meta == 2 ? 180.0F : meta == 4 ? 90.0F : meta == 5 ? -90.0F : 0.0F;
            double rx = p.getX() - cx + 0.5D, rz = p.getZ() - cz + 0.5D;
            if (!SignTextDrawer.sideVisible(rx, rz, deg, false, standing ? 0.046666667D : -0.390833333D)) {
                continue; // камера позаду таблички
            }
            int light = mc.world.getCombinedLight(p, 0);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
            GlStateManager.pushMatrix();
            GlStateManager.translate(rx, p.getY() - cy + 0.5D, rz);
            GlStateManager.rotate(-deg, 0.0F, 1.0F, 0.0F);
            if (!standing) {
                GlStateManager.translate(0.0F, -0.3125F, -0.4375F);
            }
            // те саме положення тексту, що й у TileEntitySignRenderer
            GlStateManager.translate(0.0F, 0.33333334F, 0.046666667F);
            GlStateManager.scale(0.010416667F, -0.010416667F, 0.010416667F);
            GlStateManager.glNormal3f(0.0F, 0.0F, -0.010416667F);
            EnumDyeColor color = look.getColor(false);
            boolean glow = look.isGlowing(false);
            SignTextDrawer.draw(fr, look.shownLines, look.shownWidths, 10, -1, color, glow,
                    glow && SignTextDrawer.outlineVisible(p, color));
            GlStateManager.popMatrix();
        }
        mc.entityRenderer.disableLightmap();
    }
}
