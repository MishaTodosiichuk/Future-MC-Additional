package com.futuremcadditional;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** config/futuremc_additional.cfg — перемикачі для авторів збірок. */
@Config(modid = FutureMCAdditional.MODID)
@Config.LangKey("futuremc_additional.config.title")
public class ModConfig {

    @Config.Comment({ "Ванільні рецепти таблички, дерев'яної кнопки, натискної плити й люка приймають будь-які дошки.",
            "Якщо true — вони перестають спрацьовувати лише тоді, коли в сітці дошки однієї породи, для якої",
            "цей мод має свій рецепт (ялина, береза, джунглі, акація, темний дуб, бамбук). Дошки інших модів",
            "і змішані дошки працюють як у ванілі. false — ванільні рецепти не чіпаються взагалі." })
    @Config.RequiresMcRestart
    public static boolean exclusiveWoodRecipes = true;

    @Config.Comment("Додати рецепти глибокосланцю, туфу, кальциту та граніту в каменеріз Future MC.")
    @Config.RequiresMcRestart
    public static boolean futureMcStonecutter = true;

    @Config.Comment({ "Додаткові записи OreDictionary: cobbled_deepslate -> cobblestone (як у ванілі 1.17+:",
            "кам'яні інструменти, піч), листя азалії -> treeLeaves." })
    @Config.RequiresMcRestart
    public static boolean extraOreDictionary = true;

    @Config.Comment({ "Падаюче листя з ванільних дерев і мангра, як у 26.x (лише на клієнті, сервер не навантажує).",
            "Вишня, блідий дуб і тополя мають свої пелюстки/листочки незалежно від цього перемикача." })
    public static boolean fallingLeaves = true;

    @Config.Comment({ "Листя вишні, мангра, блідого дуба й тополі зрідка саме перевіряє, чи є поруч колода, і опадає без неї.",
            "Потрібно лише для світів, де дерева рубали до версії з виправленим опаданням листя (тоді воно",
            "лишалося висіти). Додає постійне навантаження на сервер, тож увімкніть, доки старе листя не зникне." })
    public static boolean recheckOrphanLeaves = false;

    @Config.Comment({ "Аметистові жеоди у звичайному світі: в середньому одна на стільки чанків (як у 26.x — 24).",
            "0 — вимкнути. Діє лише на нові чанки." })
    @Config.RangeInt(min = 0, max = 10000)
    public static int amethystGeodeChance = 24;

    @Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
    public static class Sync {
        @SubscribeEvent
        public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (FutureMCAdditional.MODID.equals(event.getModID())) {
                ConfigManager.sync(FutureMCAdditional.MODID, Config.Type.INSTANCE);
            }
        }
    }
}
