package com.futuremcadditional.compat;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.world.Archaeology;

import jeresources.api.IDungeonRegistry;
import jeresources.api.IJERAPI;
import jeresources.api.JERPlugin;
import net.minecraft.util.ResourceLocation;

/** Just Enough Resources: здобич археології з шансами на вкладці скринь. Поле API заповнює сам JER у preInit. */
public final class JerPlugin {
    @JERPlugin
    public static IJERAPI api;

    private JerPlugin() {}

    public static void register() {
        if (api == null) {
            FutureMCAdditional.log().warn("Just Enough Resources не передав свій API: здобич археології в ньому не показано");
            return;
        }
        IDungeonRegistry dungeons = api.getDungeonRegistry();
        for (ResourceLocation table : Archaeology.TABLES) {
            String category = table.toString();
            dungeons.registerCategory(category, FutureMCAdditional.MODID + ".jer." + table.getResourcePath().replace('/', '.'));
            dungeons.registerChest(category, table);
        }
    }
}
