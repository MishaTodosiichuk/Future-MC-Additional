package com.futuremcadditional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class AdditionalTab extends CreativeTabs {
    /** Будівельні блоки. Усі предмети мода належать цій вкладці (так їх бачить пошук і JEI), а інші вкладки
     *  показують свою частину — розподіл за назвою в rank(). */
    public static final AdditionalTab TAB = new AdditionalTab("futuremc_additional", 0);
    public static final AdditionalTab COPPER = new AdditionalTab("futuremc_additional_copper", 1);
    public static final AdditionalTab NATURE = new AdditionalTab("futuremc_additional_nature", 2);
    public static final AdditionalTab FUNCTIONAL = new AdditionalTab("futuremc_additional_functional", 3);

    /** Назва предмета -> {вкладка, порядок}. */
    private static Map<String, int[]> rank;
    private final int index;

    private static void add(Map<String, int[]> map, int tab, String n) {
        map.putIfAbsent(n, new int[] { tab, map.size() });
    }

    /** Будується при першому відкритті вкладки (не в static: ModBlocks у цей момент ще ініціалізується). */
    private static Map<String, int[]> rank() {
        if (rank != null) {
            return rank;
        }
        Map<String, int[]> r = new HashMap<>();
        // ---------- 0: будівельні ----------
        String[][] stoneSets = {
                { "deepslate", "cobbled_deepslate", "cobbled_deepslate_stairs", "cobbled_deepslate_slab", "cobbled_deepslate_wall",
                        "chiseled_deepslate", "polished_deepslate", "polished_deepslate_stairs", "polished_deepslate_slab",
                        "polished_deepslate_wall", "deepslate_bricks", "cracked_deepslate_bricks", "deepslate_bricks_stairs",
                        "deepslate_bricks_slab", "deepslate_bricks_wall", "deepslate_tiles", "cracked_deepslate_tiles",
                        "deepslate_tiles_stairs", "deepslate_tiles_slab", "deepslate_tiles_wall" },
                { "tuff", "tuff_stairs", "tuff_slab", "tuff_wall", "chiseled_tuff", "polished_tuff", "polished_tuff_stairs",
                        "polished_tuff_slab", "polished_tuff_wall", "tuff_bricks", "tuff_bricks_stairs", "tuff_bricks_slab",
                        "tuff_bricks_wall", "chiseled_tuff_bricks" },
                { "granite_stairs", "granite_slab", "granite_wall", "polished_granite_stairs", "polished_granite_slab" },
                { "calcite", "calcite_stairs", "calcite_slab", "calcite_wall", "polished_calcite", "polished_calcite_stairs",
                        "polished_calcite_slab", "polished_calcite_wall", "polished_calcite_bricks", "polished_calcite_brick_stairs",
                        "polished_calcite_brick_slab", "polished_calcite_brick_wall", "calcite_pillar" },
                { "sulfur", "sulfur_stairs", "sulfur_slab", "sulfur_wall", "chiseled_sulfur", "polished_sulfur", "polished_sulfur_stairs",
                        "polished_sulfur_slab", "polished_sulfur_wall", "sulfur_bricks", "sulfur_brick_stairs", "sulfur_brick_slab", "sulfur_brick_wall" },
                { "cinnabar", "cinnabar_stairs", "cinnabar_slab", "cinnabar_wall", "chiseled_cinnabar", "polished_cinnabar", "polished_cinnabar_stairs",
                        "polished_cinnabar_slab", "polished_cinnabar_wall", "cinnabar_bricks", "cinnabar_brick_stairs", "cinnabar_brick_slab", "cinnabar_brick_wall" },
                { "packed_mud", "mud_bricks", "mud_brick_stairs", "mud_brick_slab", "mud_brick_wall" },
                { "snow_bricks", "snow_brick_stairs", "snow_brick_slab", "snow_brick_wall" },
                { "resin_block", "resin_bricks", "resin_brick_stairs", "resin_brick_slab", "resin_brick_wall", "chiseled_resin_bricks" },
                { "amethyst_block", "tinted_glass", "dried_kelp_block" },
                { "stone_stairs", "diorite_stairs", "polished_diorite_stairs", "andesite_stairs", "polished_andesite_stairs",
                        "mossy_cobblestone_stairs", "mossy_stone_brick_stairs", "smooth_sandstone_stairs", "cut_sandstone_slab",
                        "smooth_red_sandstone_stairs", "cut_red_sandstone_slab", "prismarine_stairs", "prismarine_brick_stairs",
                        "dark_prismarine_stairs", "end_stone_brick_stairs", "end_stone_brick_slab", "cracked_nether_bricks",
                        "chiseled_nether_bricks", "red_nether_brick_stairs", "red_nether_brick_slab", "quartz_bricks",
                        "smooth_quartz_stairs", "smooth_quartz_slab", "smooth_basalt", "packed_ice_bricks",
                        "packed_ice_brick_stairs", "packed_ice_brick_slab", "packed_ice_brick_wall", "chiseled_packed_ice" },
                { "bamboo_block", "stripped_bamboo_block", "bamboo_planks", "bamboo_stairs", "bamboo_slab", "bamboo_mosaic",
                        "bamboo_mosaic_stairs", "bamboo_mosaic_slab", "bamboo_fence", "bamboo_fence_gate", "bamboo_door",
                        "bamboo_trapdoor", "bamboo_pressure_plate", "bamboo_button" } };
        for (String[] set : stoneSets) {
            for (String n : set) {
                add(r, 0, n);
            }
        }
        for (String kind : new String[] { "_wool_stairs", "_wool_slab", "_concrete_stairs", "_concrete_slab" }) {
            for (String c : ModBlocks.COLORS) {
                add(r, 0, c + kind);
            }
        }
        for (String w : ModBlocks.TREES) {
            for (String n : new String[] { w + "_log", w + "_wood", "stripped_" + w + "_log", "stripped_" + w + "_wood",
                    w + "_planks", w + "_stairs", w + "_slab", w + "_fence", w + "_fence_gate", w + "_door", w + "_trapdoor",
                    w + "_pressure_plate", w + "_button" }) {
                add(r, 0, n);
            }
        }
        for (String kind : new String[] { "button", "pressure_plate" }) {
            for (String wood : ModBlocks.WOODS) {
                add(r, 0, wood + "_" + kind);
            }
        }
        // ---------- 1: мідь ----------
        add(r, 1, "copper_torch");
        for (String kind : new String[] { "cut_copper", "cut_copper_stairs", "cut_copper_slab", "chiseled_copper", "copper_grate",
                "copper_bulb", "copper_door", "copper_trapdoor", "copper_bars", "copper_chain", "copper_lantern", "lightning_rod" }) {
            for (String w : new String[] { "", "waxed_" }) {
                for (String st : ModBlocks.COPPER_STAGES) {
                    add(r, 1, w + st + kind);
                }
            }
        }
        // ---------- 2: природні ----------
        for (String n : new String[] { "mud", "rooted_dirt", "moss_block", "moss_carpet", "pale_moss_block", "pale_moss_carpet",
                "pale_hanging_moss", "dripstone_block", "pointed_dripstone", "potent_sulfur", "sulfur_spike",
                "budding_amethyst", "small_amethyst_bud",
                "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster", "resin_clump", "creaking_heart" }) {
            add(r, 2, n);
        }
        for (int i = 0; i < ModBlocks.TREES.length; i++) {
            add(r, 2, ModBlocks.TREE_LEAF_NAMES[i]);
            if ("poplar".equals(ModBlocks.TREES[i])) {
                add(r, 2, "orange_poplar_leaves");
                add(r, 2, "red_poplar_leaves");
            }
            add(r, 2, ModBlocks.TREE_SAPLING_NAMES[i]);
            if ("mangrove".equals(ModBlocks.TREES[i])) {
                add(r, 2, "mangrove_roots");
                add(r, 2, "muddy_mangrove_roots");
            }
        }
        for (String n : new String[] { "azalea_leaves", "flowering_azalea_leaves", "azalea", "flowering_azalea",
                "short_dry_grass", "tall_dry_grass", "bush", "red_shrub", "firefly_bush", "wildflowers", "pink_petals", "leaf_litter",
                "torchflower", "torchflower_seeds", "cactus_flower", "glow_lichen", "glow_berries", "hanging_roots",
                "small_dripleaf", "big_dripleaf", "shelf_mushroom", "spore_blossom", "open_eyeblossom", "closed_eyeblossom",
                "pitcher_pod", "pitcher_plant", "seagrass", "sea_pickle", "kelp" }) {
            add(r, 2, n);
        }
        for (String prefix : new String[] { "", "dead_" }) {
            for (String kind : new String[] { "coral_block", "coral", "coral_fan" }) {
                for (String c : ModBlocks.CORALS) {
                    add(r, 2, prefix + c + "_" + kind);
                }
            }
        }
        // ---------- 3: функціональні та предмети ----------
        for (String kind : new String[] { "sign", "hanging_sign", "shelf" }) {
            for (String wood : ModBlocks.WOODS) {
                add(r, 3, wood + "_" + kind);
            }
        }
        for (String kind : new String[] { "_boat", "_chest_boat" }) {
            for (String wood : ModBlocks.TREES) {
                add(r, 3, wood + kind);
            }
        }
        for (String n : new String[] { "chiseled_bookshelf", "lectern", "decorated_pot", "brush", "suspicious_sand", "suspicious_gravel",
                "straw_bed",
                "ochre_froglight", "verdant_froglight", "pearlescent_froglight", "candle" }) {
            add(r, 3, n);
        }
        for (String n : ModBlocks.SHERDS) {
            add(r, 3, n + "_pottery_sherd");
        }
        for (String c : ModBlocks.CANDLE_COLORS) {
            if (!c.isEmpty()) {
                add(r, 3, c + "_candle");
            }
        }
        for (String n : new String[] { "glow_item_frame", "glow_ink_sac", "spyglass", "amethyst_shard", "resin_brick", "dried_kelp" }) {
            add(r, 3, n);
        }
        rank = r;
        return rank;
    }

    private AdditionalTab(String label, int index) {
        super(label);
        this.index = index;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ItemStack getTabIconItem() {
        switch (this.index) {
            case 1: return new ItemStack(ModBlocks.COPPER_BULB[0]);
            case 2: return new ItemStack(ModBlocks.TREE_SAPLINGS[0]);
            case 3: return new ItemStack(ModBlocks.DECORATED_POT);
            default: return new ItemStack(Item.getItemFromBlock(ModBlocks.DEEPSLATE_BRICKS));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void displayAllRelevantItems(NonNullList<ItemStack> list) {
        Map<String, int[]> rank = rank();
        NonNullList<ItemStack> all = NonNullList.create();
        for (Item item : Item.REGISTRY) {
            if (FutureMCAdditional.MODID.equals(item.getRegistryName().getResourceDomain())) {
                item.getSubItems(TAB, all);
            }
        }
        int[] unknown = { 0, Integer.MAX_VALUE }; // невідомі (якщо з'являться) — у кінець будівельної вкладки
        for (ItemStack s : all) {
            if (rank.getOrDefault(s.getItem().getRegistryName().getResourcePath(), unknown)[0] == this.index) {
                list.add(s);
            }
        }
        list.sort(Comparator.comparingInt((ItemStack s) -> rank.getOrDefault(
                s.getItem().getRegistryName().getResourcePath(), unknown)[1]));
    }
}
