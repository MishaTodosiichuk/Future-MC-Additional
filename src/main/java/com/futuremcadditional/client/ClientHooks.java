package com.futuremcadditional.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** Код, який виконується лише на клієнті (щоб не завантажувати GUI на сервері). */
public class ClientHooks {
    public static void openBook(EntityPlayer player, ItemStack book) {
        if (book.getItem() == Items.WRITTEN_BOOK) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiScreenBook(player, book, false));
        }
    }
}
