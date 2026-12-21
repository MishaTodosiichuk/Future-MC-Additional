package com.futuremcadditional.compat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.world.Archaeology;
import com.futuremcadditional.world.OceanRuins;

import jeresources.api.IDungeonRegistry;
import jeresources.api.IJERAPI;
import jeresources.api.JERPlugin;
import net.minecraft.util.ResourceLocation;

/** Just Enough Resources: здобич археології й океанських руїн з шансами на вкладці скринь. Поле API заповнює сам JER у preInit. */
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
        List<ResourceLocation> tables = new ArrayList<>(Arrays.asList(Archaeology.TABLES));
        tables.add(OceanRuins.CHEST_SMALL);
        tables.add(OceanRuins.CHEST_BIG);
        tables.addAll(Arrays.asList(com.futuremcadditional.world.AbandonedCamps.TABLES));
        for (ResourceLocation table : tables) {
            String category = table.toString();
            dungeons.registerCategory(category, FutureMCAdditional.MODID + ".jer." + table.getResourcePath().replace('/', '.'));
            dungeons.registerChest(category, table);
        }
    }
}
