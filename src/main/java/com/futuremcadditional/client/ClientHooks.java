package com.futuremcadditional.client;

import com.futuremcadditional.network.ModNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/** Код, який виконується лише на клієнті (щоб не завантажувати GUI на сервері). */
public class ClientHooks {
    /** Книга прийшла пакетом від кафедри: відкрити на збереженій сторінці. */
    public static void openLectern(BlockPos pos, ItemStack book, int page) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && book.getItem() == Items.WRITTEN_BOOK) {
            mc.displayGuiScreen(new LecternBook(mc.player, book, pos, page));
        }
    }

    /**
     * Книга на кафедрі: ваніль 1.12 гортає сторінки лише на клієнті, тож нову сторінку надсилаємо серверу
     * (компаратор і імпульс редстоуну, як у 1.14+). Перевіряємо щотіку — так ловимо і кнопки, і клік-події тексту.
     */
    static class LecternBook extends GuiScreenBook {
        private static final String CURR_PAGE = "field_146484_x"; // GuiScreenBook.currPage
        private final BlockPos pos;
        private int sent;

        LecternBook(EntityPlayer player, ItemStack book, BlockPos pos, int page) {
            super(player, book, false);
            this.pos = pos;
            this.sent = page;
            try {
                ObfuscationReflectionHelper.setPrivateValue(GuiScreenBook.class, this, page, CURR_PAGE);
            } catch (RuntimeException ignored) {
                this.sent = 0; // не вийшло — книга відкриється на першій сторінці, як раніше
            }
        }

        @Override
        public void updateScreen() {
            super.updateScreen();
            int page;
            try {
                page = ObfuscationReflectionHelper.getPrivateValue(GuiScreenBook.class, this, CURR_PAGE);
            } catch (RuntimeException e) {
                return;
            }
            if (page != this.sent) {
                this.sent = page;
                ModNetwork.CHANNEL.sendToServer(new ModNetwork.LecternPage(this.pos, page));
            }
        }
    }
}
