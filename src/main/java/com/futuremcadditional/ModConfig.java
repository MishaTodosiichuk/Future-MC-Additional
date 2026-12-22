package com.futuremcadditional;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** config/futuremc_additional.cfg — перемикачі для авторів збірок (коментарі у файлі — англійською й українською). */
@Config(modid = FutureMCAdditional.MODID)
@Config.LangKey("futuremc_additional.config.title")
public class ModConfig {

    @Config.Comment({ "Vanilla sign, wooden button, pressure plate and trapdoor recipes accept any planks.",
            "If true, they only step aside when the grid holds planks of a single wood this mod has its own recipe for",
            "(spruce, birch, jungle, acacia, dark oak, bamboo). Planks from other mods and mixed planks work as in vanilla.",
            "false: vanilla recipes are not touched at all.",
            "",
            "Ванільні рецепти таблички, дерев'яної кнопки, натискної плити й люка приймають будь-які дошки.",
            "Якщо true — вони перестають спрацьовувати лише тоді, коли в сітці дошки однієї породи, для якої",
            "цей мод має свій рецепт (смерека, береза, джунглі, акація, темний дуб, бамбук). Дошки інших модів",
            "і змішані дошки працюють як у ванілі. false — ванільні рецепти не чіпаються взагалі." })
    @Config.LangKey("futuremc_additional.config.exclusiveWoodRecipes")
    @Config.RequiresMcRestart
    public static boolean exclusiveWoodRecipes = true;

    @Config.Comment({ "Add deepslate, tuff, calcite and granite recipes to the Future MC stonecutter.",
            "",
            "Додати рецепти глибокосланцю, туфу, кальциту та граніту в каменеріз Future MC." })
    @Config.LangKey("futuremc_additional.config.futureMcStonecutter")
    @Config.RequiresMcRestart
    public static boolean futureMcStonecutter = true;

    @Config.Comment({ "Extra OreDictionary entries: cobbled_deepslate -> cobblestone (as in vanilla 1.17+:",
            "stone tools, furnace), azalea leaves -> treeLeaves.",
            "",
            "Додаткові записи OreDictionary: cobbled_deepslate -> cobblestone (як у ванілі 1.17+:",
            "кам'яні інструменти, піч), листя азалії -> treeLeaves." })
    @Config.LangKey("futuremc_additional.config.extraOreDictionary")
    @Config.RequiresMcRestart
    public static boolean extraOreDictionary = true;

    @Config.Comment({ "Falling leaves from vanilla trees and mangrove, as in 26.x (client only, no server load).",
            "Cherry, pale oak and poplar drop their own petals/leaves regardless of this option.",
            "",
            "Падаюче листя з ванільних дерев і мангра, як у 26.x (лише на клієнті, сервер не навантажує).",
            "Вишня, блідий дуб і тополя мають свої пелюстки/листочки незалежно від цього перемикача." })
    @Config.LangKey("futuremc_additional.config.fallingLeaves")
    public static boolean fallingLeaves = true;

    @Config.Comment({ "Minecraft 26.4 sounds for this mod's blocks: breaking, placing and footsteps (calcite, amethyst, deepslate,",
            "copper, moss, woods...) and the sounds of its doors, trapdoors and glow item frames.",
            "Off: the blocks use the plain vanilla 1.12 sounds (stone, wood, grass...) and the amethyst chime is gone too.",
            "",
            "Звуки Minecraft 26.4 для блоків мода: ламання, встановлення й кроки (кальцит, аметист, глибокосланець, мідь,",
            "мох, дерева...) і звуки його дверей, люків і рамок, що світяться.",
            "Вимкнено: блоки звучать звичайними звуками 1.12 (камінь, дерево, трава...), зникає й дзвін аметисту." })
    @Config.LangKey("futuremc_additional.config.blockSounds")
    @Config.RequiresMcRestart
    public static boolean blockSounds = true;

    @Config.Comment({ "Chime when walking on amethyst blocks and budding amethyst, as in 26.x.",
            "",
            "Дзвін під час ходьби по аметистових і брунькуватих аметистових блоках, як у 26.x." })
    @Config.LangKey("futuremc_additional.config.amethystChime")
    public static boolean amethystChime = true;

    @Config.Comment({ "Ambient block sounds, as in 26.x: candle crackle, firefly bush at night, wind in dry grass,",
            "drips from pointed dripstone. Client only.",
            "",
            "Фонові звуки блоків, як у 26.x: потріскування свічок, кущ світлячків уночі, вітер у сухій траві,",
            "краплі з загостреного крапельника. Лише на клієнті." })
    @Config.LangKey("futuremc_additional.config.ambientSounds")
    public static boolean ambientSounds = true;

    @Config.Comment({ "Cherry, mangrove, pale oak and poplar leaves now and then check for a nearby log themselves and decay without one.",
            "Only needed for worlds where trees were cut before the leaf decay fix (the leaves were left hanging).",
            "Adds constant server load, so turn it on only until the old leaves are gone.",
            "",
            "Листя вишні, мангра, блідого дуба й тополі зрідка саме перевіряє, чи є поруч колода, і опадає без неї.",
            "Потрібно лише для світів, де дерева рубали до версії з виправленим опаданням листя (тоді воно",
            "лишалося висіти). Додає постійне навантаження на сервер, тож увімкніть, доки старе листя не зникне." })
    @Config.LangKey("futuremc_additional.config.recheckOrphanLeaves")
    public static boolean recheckOrphanLeaves = false;

    @Config.Comment({ "Suspicious sand in desert pyramids (in the walls of the shaft down to the treasure room) and under desert wells,",
            "as in 26.x, and suspicious blocks in ocean ruins. Off: all of these generate as in vanilla 1.12.",
            "Affects new chunks only.",
            "",
            "Підозрілий пісок у пустельних пірамідах (у стінах шахти до скарбниці) і під пустельними криницями, як у 26.x,",
            "і підозрілі блоки в океанських руїнах. Вимкнено: усе це генерується як у ванільній 1.12. Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.archaeology")
    public static boolean archaeology = true;

    @Config.Comment({ "Amethyst geodes in the overworld: on average one per this many chunks (26.x uses 24).",
            "0 disables them. Affects new chunks only.",
            "",
            "Аметистові жеоди у звичайному світі: в середньому одна на стільки чанків (як у 26.x — 24).",
            "0 — вимкнути. Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.amethystGeodeChance")
    @Config.RangeInt(min = 0, max = 10000)
    public static int amethystGeodeChance = 24;

    @Config.Comment({ "Kelp and seagrass in oceans.",
            "Affects new chunks only.",
            "",
            "Ламінарія й морська трава в океанах.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.oceanPlants")
    public static boolean oceanPlants = true;

    @Config.Comment({ "Coral reefs and sea pickles in some parts of oceans, away from snowy biomes (1.12 has no warm ocean biome).",
            "Affects new chunks only.",
            "",
            "Коралові рифи й морські огірки на окремих ділянках океанів, подалі від снігових біомів (теплого океану в 1.12 немає).",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.coralReefs")
    public static boolean coralReefs = true;

    @Config.Comment({ "Cherry groves in extreme hills.",
            "Affects new chunks only.",
            "",
            "Вишневі гаї в горах.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.cherryGroves")
    public static boolean cherryGroves = true;

    @Config.Comment({ "Mangrove thickets in swamps.",
            "Affects new chunks only.",
            "",
            "Мангрові зарості на болотах.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.mangroves")
    public static boolean mangroves = true;

    @Config.Comment({ "Deepslate instead of stone at the bottom of the overworld (below y 16) with patches of tuff. Ores are not affected.",
            "Affects new chunks only.",
            "",
            "Глибокосланець замість каменю внизу звичайного світу (нижче y 16) з покладами туфу. Руд це не зачіпає.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.deepslate")
    public static boolean deepslate = true;

    @Config.Comment({ "Ocean ruins with chests, suspicious gravel (stone ruins) and suspicious sand (sandstone ruins), as in 26.x.",
            "Off: suspicious gravel lies in small patches on the ocean floor instead. Affects new chunks only.",
            "",
            "Океанські руїни зі скринями, підозрілим гравієм (кам'яні) і підозрілим піском (з пісковику), як у 26.x.",
            "Вимкнено: підозрілий гравій лежить купками на дні океану. Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.oceanRuins")
    public static boolean oceanRuins = true;

    @Config.Comment({ "Pale gardens (pale oaks, pale moss, eyeblossoms) in roofed forests.",
            "Affects new chunks only.",
            "",
            "Бліді сади (бліді дуби, блідий мох, очоцвіти) в темних лісах.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.paleGardens")
    public static boolean paleGardens = true;

    @Config.Comment({ "Sparse poplar groves with leaf litter and fallen trees in plains, like the dappled forest of 26.x.",
            "Affects new chunks only.",
            "",
            "Рідкі тополині гаї з опалим листям і поваленими деревами на рівнинах, як плямистий ліс у 26.x.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.poplarGroves")
    public static boolean poplarGroves = true;

    @Config.Comment({ "How much of the swamps the mangrove groves cover, in percent.",
            "Affects new chunks only.",
            "",
            "Яку частину боліт займають мангрові гаї, у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.grovesShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int grovesShare = 26;

    @Config.Comment({ "How much of the oceans is warm (coral reefs, sandstone ruins instead of stone ones), in percent.",
            "Affects new chunks only.",
            "",
            "Яка частина океанів тепла (коралові рифи, руїни з пісковику замість кам'яних), у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.coralReefsShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int coralReefsShare = 10;

    @Config.Comment({ "Amount of kelp and seagrass in percent of the 26.x amount.",
            "Affects new chunks only.",
            "",
            "Кількість ламінарії й морської трави, у відсотках від кількості в 26.x.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.oceanPlantsDensity")
    @Config.RangeInt(min = 0, max = 300)
    public static int oceanPlantsDensity = 100;

    @Config.Comment({ "Average distance between ocean ruins in chunks (26.x: 20). Lower means more ruins.",
            "Affects new chunks only.",
            "",
            "Середня відстань між океанськими руїнами в чанках (у 26.x — 20). Менше число — більше руїн.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.oceanRuinsSpacing")
    @Config.RangeInt(min = 9, max = 500)
    public static int oceanRuinsSpacing = 20;

    @Config.Comment({ "Trail ruins with suspicious gravel under taigas, jungles and old birch forests, as in 26.x.",
            "Affects new chunks only.",
            "",
            "Руїни стежок із підозрілим гравієм під тайгою, джунглями й старими березовими лісами, як у 26.x.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.trailRuins")
    public static boolean trailRuins = true;

    @Config.Comment({ "Average distance between trail ruins in chunks (26.x: 34). Lower means more ruins.",
            "Affects new chunks only.",
            "",
            "Середня відстань між руїнами стежок у чанках (у 26.x — 34). Менше число — більше руїн.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.trailRuinsSpacing")
    @Config.RangeInt(min = 9, max = 500)
    public static int trailRuinsSpacing = 26;

    @Config.Comment({ "Lush caves: moss, azaleas, cave vines with glow berries, spore blossoms, clay pools with dripleaf.",
            "Affects new chunks only.",
            "",
            "Пишні печери: мох, азалії, печерні ліани зі світлоягодами, спорові квітки, глиняні калюжі з краплелистом.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.lushCaves")
    public static boolean lushCaves = true;

    @Config.Comment({ "How much of the overworld underground the lush caves cover, in percent.",
            "Affects new chunks only.",
            "",
            "Яку частину підземелля звичайного світу займають пишні печери, у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.lushCavesShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int lushCavesShare = 8;

    @Config.Comment({ "How much of the roofed forests the pale gardens cover, in percent.",
            "Affects new chunks only.",
            "",
            "Яку частину темних лісів займають бліді сади, у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.paleGardensShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int paleGardensShare = 8;

    @Config.Comment({ "How much of the plains the poplar groves cover, in percent.",
            "Affects new chunks only.",
            "",
            "Яку частину рівнин займають тополині гаї, у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.poplarGrovesShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int poplarGrovesShare = 12;

    @Config.Comment({ "Poplar groves are a biome of their own, the dappled forest: orange grass and red shrubs. If off, they are just groves in plains.",
            "Affects new chunks only.",
            "",
            "Тополині гаї — окремий біом, плямистий ліс: помаранчева трава й червоні кущі. Якщо вимкнути, це просто гаї на рівнинах.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.dappledForest")
    public static boolean dappledForest = true;

    @Config.Comment({ "Sulfur caves: bands of sulfur and cinnabar underground, gas pools, sulfur spikes and springs with geysers on the surface.",
            "Affects new chunks only.",
            "",
            "Сірчані печери: смуги сірки й кіновару під землею, озерця з газом, шпичаки, а на поверхні — джерела з гейзерами.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.sulfurCaves")
    public static boolean sulfurCaves = true;

    @Config.Comment({ "Percent of the world with sulfur caves.",
            "Affects new chunks only.",
            "",
            "Відсоток площі світу із сірчаними печерами.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.sulfurCavesShare")
    @Config.RangeInt(min = 1, max = 50)
    public static int sulfurCavesShare = 4;

    @Config.Comment({ "How much of the extreme hills the cherry groves cover, in percent.",
            "Affects new chunks only.",
            "",
            "Яку частину гір займають вишневі гаї, у відсотках.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.cherryGrovesShare")
    @Config.RangeInt(min = 0, max = 100)
    public static int cherryGrovesShare = 8;

    @Config.Comment({ "Average distance between abandoned camps inside a dappled forest, in chunks (26.x: 37). Lower means more camps.",
            "Affects new chunks only.",
            "",
            "Середня відстань між покинутими таборами в межах плямистого лісу, у чанках (у 26.x — 37). Менше число — більше таборів.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.abandonedCampsSpacing")
    @Config.RangeInt(min = 9, max = 500)
    public static int abandonedCampsSpacing = 37;

    @Config.Comment({ "Abandoned camps with tents, chests and barrels in dappled forests, as in 26.x.",
            "Affects new chunks only.",
            "",
            "Покинуті табори з наметами, скринями й бочками в плямистих лісах, як у 26.x.",
            "Діє лише на нові чанки." })
    @Config.LangKey("futuremc_additional.config.abandonedCamps")
    public static boolean abandonedCamps = true;

    @Config.Comment({ "Sign text is drawn only within this many blocks (client only). 0 means as in vanilla: up to 64 blocks.",
            "Lower it if a base with many signs drops FPS; the signs themselves stay visible.",
            "",
            "Текст табличок малюється лише ближче за стільки блоків (лише клієнт). 0 — як у ванілі, до 64 блоків.",
            "Зменште, якщо база з багатьма табличками знижує FPS; самі таблички лишаються видимими." })
    @Config.LangKey("futuremc_additional.config.signTextDistance")
    @Config.RangeInt(min = 0, max = 64)
    public static int signTextDistance = 0;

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
