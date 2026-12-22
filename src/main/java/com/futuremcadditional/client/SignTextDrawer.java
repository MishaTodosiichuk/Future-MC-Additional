package com.futuremcadditional.client;

import com.futuremcadditional.item.ItemSpyglass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Малює рядки таблички як SignRenderer 26.x: колір барвника, світіння з обведенням. */
@SideOnly(Side.CLIENT)
public final class SignTextDrawer {
    /** DyeColor.textColor з 26.x (у 1.12 такого поля немає). */
    private static final int[] TEXT_COLOR = { 0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080,
            0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0xA0522D, 0x00FF00, 0xFF0000, 0x000000 };

    private SignTextDrawer() {
    }

    private static int scale(int rgb, double k) {
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    /** Колір тексту (без обведення). */
    public static int textColor(EnumDyeColor color, boolean glow) {
        int base = TEXT_COLOR[color.getMetadata()];
        return glow ? base : scale(base, 0.4D);
    }

    /**
     * Чи видно з камери бік таблички. deg — поворот блока (як у GlStateManager.rotate(-deg, 0, 1, 0)), бік дивиться
     * на +z до повороту; plane — відстань площини тексту від центру блока вздовж нормалі боку. relX/relZ — центр
     * блока відносно сутності камери (як x + 0.5 у TESR). Із запасом, щоб ніколи не сховати видимий текст.
     */
    public static boolean sideVisible(double relX, double relZ, float deg, boolean back, double plane) {
        Vec3d cam = ActiveRenderInfo.getCameraPosition();
        double rad = Math.toRadians(deg);
        double nx = -Math.sin(rad), nz = Math.cos(rad);
        if (back) {
            nx = -nx;
            nz = -nz;
        }
        return (cam.x - relX) * nx + (cam.z - relZ) * nz - plane > -0.125D;
    }

    /** Чи малювати текст на такій відстані (квадрат) від сутності камери — див. ModConfig.signTextDistance. */
    public static boolean inTextRange(double distSq) {
        int d = com.futuremcadditional.ModConfig.signTextDistance;
        return d <= 0 || distSq <= (double) d * d;
    }

    /** Обведення світного тексту — як у 26.x: ближче 16 блоків, у підзорну трубу, а чорний текст завжди. */
    public static boolean outlineVisible(BlockPos pos, EnumDyeColor color) {
        if (color == EnumDyeColor.BLACK) {
            return true;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        if (player != null && mc.gameSettings.thirdPersonView == 0 && player.isHandActive()
                && player.getActiveItemStack().getItem() instanceof ItemSpyglass) {
            return true;
        }
        Entity view = mc.getRenderViewEntity();
        return view == null || view.getDistanceSqToCenter(pos) < 256.0D;
    }

    /**
     * lines — готові (вже обрізані) рядки, widths — їхня ширина. editLine — рядок, що редагується (-1 — жоден).
     * Матриця вже має бути в просторі тексту таблички.
     */
    public static void draw(FontRenderer fr, String[] lines, int[] widths, int lineHeight, int editLine,
                            EnumDyeColor color, boolean glow, boolean outlined) {
        int base = TEXT_COLOR[color.getMetadata()];
        int textColor = glow ? base : scale(base, 0.4D);
        int outline = base == 0 ? 0xF0EBCC : scale(base, 0.4D);
        float lastX = OpenGlHelper.lastBrightnessX, lastY = OpenGlHelper.lastBrightnessY;
        GlStateManager.depthMask(false);
        if (glow) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        }
        int n = lines.length;
        for (int j = 0; j < n; j++) {
            String s = lines[j];
            int w = widths[j];
            if (j == editLine) {
                s = "> " + s + " <"; // лише під час редагування
                w = fr.getStringWidth(s);
            } else if (s.isEmpty()) {
                continue;
            }
            int x = -w / 2, y = j * lineHeight - n * lineHeight / 2;
            if (glow && outlined) { // 8 копій — лише коли обведення видно
                String plain = TextFormatting.getTextWithoutFormattingCodes(s);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (dx != 0 || dy != 0) {
                            fr.drawString(plain, x + dx, y + dy, outline);
                        }
                    }
                }
            }
            fr.drawString(s, x, y, textColor);
        }
        if (glow) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
        }
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
