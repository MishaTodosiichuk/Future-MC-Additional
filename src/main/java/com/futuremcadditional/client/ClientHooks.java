package com.futuremcadditional.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** Код, який виконується лише на клієнті (щоб не завантажувати GUI на сервері). */
public class ClientHooks {
    /** player == null — локальний гравець (книга прийшла пакетом від кафедри). */
    public static void openBook(EntityPlayer player, ItemStack book) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer reader = player != null ? player : mc.player;
        if (reader != null && book.getItem() == Items.WRITTEN_BOOK) {
            mc.displayGuiScreen(new GuiScreenBook(reader, book, false));
        }
    }
}
