package com.futuremcadditional.sign;

import net.minecraft.item.EnumDyeColor;

/** Колір, світіння й віск тексту таблички (1.20). back — зворотний бік (є лише в табличках мода). */
public interface SignLook {
    EnumDyeColor getColor(boolean back);

    boolean isGlowing(boolean back);

    boolean isWaxed();

    /** Записує зміни й розсилає клієнтам (лише на сервері). */
    void setLook(boolean back, EnumDyeColor color, boolean glowing, boolean waxed);
}
