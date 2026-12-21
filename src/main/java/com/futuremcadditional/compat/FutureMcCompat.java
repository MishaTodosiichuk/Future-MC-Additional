package com.futuremcadditional.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.Logger;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.block.ModSlab;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;

/**
 * Інтеграція з Future MC. Через рефлексію: компіляція не залежить від jar Future MC,
 * а зміна його API в іншій версії лише вимикає інтеграцію з попередженням у лозі.
 */
public final class FutureMcCompat {
    public static final String MODID = "futuremc";

    public static void init(Logger log) {
        if (!Loader.isModLoaded(MODID)) {
            return;
        }
        hideDuplicates(log);
        if (ModConfig.futureMcStonecutter) {
            addStonecutterRecipes(log);
        }
    }

    /** Блок Future MC з такою назвою, якщо його ввімкнено в конфігу Future MC, інакше null. */
    public static Item futureItem(String name) {
        Item item = Item.REGISTRY.getObject(new ResourceLocation(MODID, name));
        return item;
    }

    /**
     * Гранітний мур є і в Future MC (newWalls.granite). Наш блок лишається зареєстрованим, щоб не зламати
     * світи, але ховається з творчої вкладки; рецепт крафту вимикається умовою в granite_wall.json,
     * а granite_wall_to_futuremc.json перетворює наш мур на мур Future MC.
     */
    private static void hideDuplicates(Logger log) {
        if (futureItem("granite_wall") != null) {
            ModBlocks.GRANITE_WALL.setCreativeTab(null);
            log.info("Future MC має власний гранітний мур — futuremc_additional:granite_wall приховано");
        }
    }

    // ================= каменеріз =================

    private static final List<Object[]> RECIPES = new ArrayList<>();

    private static void addStonecutterRecipes(Logger log) {
        RECIPES.clear();
        Block[] cobbled = { ModBlocks.COBBLED_DEEPSLATE, ModBlocks.COBBLED_DEEPSLATE_STAIRS, ModBlocks.COBBLED_DEEPSLATE_SLAB, ModBlocks.COBBLED_DEEPSLATE_WALL };
        Block[] polishedDs = { ModBlocks.POLISHED_DEEPSLATE, ModBlocks.POLISHED_DEEPSLATE_STAIRS, ModBlocks.POLISHED_DEEPSLATE_SLAB, ModBlocks.POLISHED_DEEPSLATE_WALL };
        Block[] dsBricks = { ModBlocks.DEEPSLATE_BRICKS, ModBlocks.DEEPSLATE_BRICKS_STAIRS, ModBlocks.DEEPSLATE_BRICKS_SLAB, ModBlocks.DEEPSLATE_BRICKS_WALL };
        Block[] dsTiles = { ModBlocks.DEEPSLATE_TILES, ModBlocks.DEEPSLATE_TILES_STAIRS, ModBlocks.DEEPSLATE_TILES_SLAB, ModBlocks.DEEPSLATE_TILES_WALL };
        chain(new Block[][] { cobbled, polishedDs, dsBricks, dsTiles });
        cut(ModBlocks.COBBLED_DEEPSLATE, ModBlocks.CHISELED_DEEPSLATE);

        Block[] tuff = { ModBlocks.TUFF, ModBlocks.TUFF_STAIRS, ModBlocks.TUFF_SLAB, ModBlocks.TUFF_WALL };
        Block[] polishedTuff = { ModBlocks.POLISHED_TUFF, ModBlocks.POLISHED_TUFF_STAIRS, ModBlocks.POLISHED_TUFF_SLAB, ModBlocks.POLISHED_TUFF_WALL };
        Block[] tuffBricks = { ModBlocks.TUFF_BRICKS, ModBlocks.TUFF_BRICKS_STAIRS, ModBlocks.TUFF_BRICKS_SLAB, ModBlocks.TUFF_BRICKS_WALL };
        chain(new Block[][] { tuff, polishedTuff, tuffBricks });
        cut(ModBlocks.TUFF, ModBlocks.CHISELED_TUFF);
        for (Block in : new Block[] { ModBlocks.TUFF, ModBlocks.POLISHED_TUFF, ModBlocks.TUFF_BRICKS }) {
            cut(in, ModBlocks.CHISELED_TUFF_BRICKS);
        }

        chain(new Block[][] { { ModBlocks.SULFUR, ModBlocks.SULFUR_STAIRS, ModBlocks.SULFUR_SLAB, ModBlocks.SULFUR_WALL },
                { ModBlocks.POLISHED_SULFUR, ModBlocks.POLISHED_SULFUR_STAIRS, ModBlocks.POLISHED_SULFUR_SLAB, ModBlocks.POLISHED_SULFUR_WALL },
                { ModBlocks.SULFUR_BRICKS, ModBlocks.SULFUR_BRICK_STAIRS, ModBlocks.SULFUR_BRICK_SLAB, ModBlocks.SULFUR_BRICK_WALL } });
        cut(ModBlocks.SULFUR, ModBlocks.CHISELED_SULFUR);
        chain(new Block[][] { { ModBlocks.CINNABAR, ModBlocks.CINNABAR_STAIRS, ModBlocks.CINNABAR_SLAB, ModBlocks.CINNABAR_WALL },
                { ModBlocks.POLISHED_CINNABAR, ModBlocks.POLISHED_CINNABAR_STAIRS, ModBlocks.POLISHED_CINNABAR_SLAB, ModBlocks.POLISHED_CINNABAR_WALL },
                { ModBlocks.CINNABAR_BRICKS, ModBlocks.CINNABAR_BRICK_STAIRS, ModBlocks.CINNABAR_BRICK_SLAB, ModBlocks.CINNABAR_BRICK_WALL } });
        cut(ModBlocks.CINNABAR, ModBlocks.CHISELED_CINNABAR);

        Block[] calcite = { ModBlocks.CALCITE, ModBlocks.CALCITE_STAIRS, ModBlocks.CALCITE_SLAB, ModBlocks.CALCITE_WALL };
        Block[] polishedCalcite = { ModBlocks.POLISHED_CALCITE, ModBlocks.POLISHED_CALCITE_STAIRS, ModBlocks.POLISHED_CALCITE_SLAB, ModBlocks.POLISHED_CALCITE_WALL };
        Block[] calciteBricks = { ModBlocks.POLISHED_CALCITE_BRICKS, ModBlocks.POLISHED_CALCITE_BRICK_STAIRS, ModBlocks.POLISHED_CALCITE_BRICK_SLAB, ModBlocks.POLISHED_CALCITE_BRICK_WALL };
        chain(new Block[][] { calcite, polishedCalcite, calciteBricks });
        chain(new Block[][] { { ModBlocks.MUD_BRICKS, ModBlocks.MUD_BRICK_STAIRS, ModBlocks.MUD_BRICK_SLAB, ModBlocks.MUD_BRICK_WALL } });
        chain(new Block[][] { { ModBlocks.RESIN_BRICKS, ModBlocks.RESIN_BRICK_STAIRS, ModBlocks.RESIN_BRICK_SLAB, ModBlocks.RESIN_BRICK_WALL } });
        cut(ModBlocks.RESIN_BRICKS, ModBlocks.CHISELED_RESIN_BRICKS);
        // мідь: блок міді зі збірки (будь-якого мода) → різана мідь і далі; кожна стадія — свій ланцюжок
        for (int i = 0; i < 8; i++) {
            chain(new Block[][] { { ModBlocks.CUT_COPPER[i], ModBlocks.CUT_COPPER_STAIRS[i], ModBlocks.CUT_COPPER_SLAB[i] } });
            cut(ModBlocks.CUT_COPPER[i], ModBlocks.CHISELED_COPPER[i]);
        }
        { // OreIngredient читає список OreDictionary в момент перевірки, тож порядок завантаження модів не важливий
            Ingredient copper = new net.minecraftforge.oredict.OreIngredient("blockCopper");
            RECIPES.add(new Object[] { copper, new ItemStack(ModBlocks.CUT_COPPER[0], 4) });
            RECIPES.add(new Object[] { copper, new ItemStack(ModBlocks.CUT_COPPER_STAIRS[0], 4) });
            RECIPES.add(new Object[] { copper, new ItemStack(ModBlocks.CUT_COPPER_SLAB[0], 8) });
            RECIPES.add(new Object[] { copper, new ItemStack(ModBlocks.CHISELED_COPPER[0], 4) });
        }
        cut(ModBlocks.CALCITE, ModBlocks.CALCITE_PILLAR);
        cut(ModBlocks.POLISHED_CALCITE, ModBlocks.CALCITE_PILLAR);

        ItemStack granite = new ItemStack(Blocks.STONE, 1, 1);
        ItemStack polishedGranite = new ItemStack(Blocks.STONE, 1, 2);
        cut(granite, ModBlocks.GRANITE_STAIRS);
        cut(granite, ModBlocks.GRANITE_SLAB);
        if (futureItem("granite_wall") == null) {
            cut(granite, ModBlocks.GRANITE_WALL); // інакше Future MC сам ріже граніт у свій мур
        }
        for (ItemStack in : new ItemStack[] { granite, polishedGranite }) {
            cut(in, ModBlocks.POLISHED_GRANITE_STAIRS);
            cut(in, ModBlocks.POLISHED_GRANITE_SLAB);
        }

        addVariations();

        try {
            Class<?> cls = Class.forName("thedarkcolour.futuremc.recipe.stonecutter.StonecutterRecipes");
            Object instance = cls.getField("INSTANCE").get(null);
            Method add = cls.getMethod("addRecipe", Ingredient.class, ItemStack.class);
            for (Object[] r : RECIPES) {
                add.invoke(instance, r[0], r[1]);
            }
            log.info("Додано {} рецептів каменеріза Future MC", RECIPES.size());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.warn("Не вдалося додати рецепти каменеріза Future MC (інша версія мода?): {}", e.toString());
        }
        RECIPES.clear();
    }

    /** Сходи й плити з ванільних блоків і блоків Future MC. */
    private static void addVariations() {
        for (int i = 0; i < ModBlocks.COLORS.length; i++) {
            cut(new ItemStack(Blocks.CONCRETE, 1, i), ModBlocks.CONCRETE_STAIRS[i]);
            cut(new ItemStack(Blocks.CONCRETE, 1, i), ModBlocks.CONCRETE_SLABS[i]);
        }
        cut(new ItemStack(Blocks.STONE, 1, 0), ModBlocks.STONE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 3), ModBlocks.DIORITE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 3), ModBlocks.POLISHED_DIORITE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 4), ModBlocks.POLISHED_DIORITE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 5), ModBlocks.ANDESITE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 5), ModBlocks.POLISHED_ANDESITE_STAIRS);
        cut(new ItemStack(Blocks.STONE, 1, 6), ModBlocks.POLISHED_ANDESITE_STAIRS);
        cut(Blocks.MOSSY_COBBLESTONE, ModBlocks.MOSSY_COBBLESTONE_STAIRS);
        cut(new ItemStack(Blocks.STONEBRICK, 1, 1), ModBlocks.MOSSY_STONE_BRICK_STAIRS);
        cut(new ItemStack(Blocks.PRISMARINE, 1, 0), ModBlocks.PRISMARINE_STAIRS);
        cut(new ItemStack(Blocks.PRISMARINE, 1, 1), ModBlocks.PRISMARINE_BRICK_STAIRS);
        cut(new ItemStack(Blocks.PRISMARINE, 1, 2), ModBlocks.DARK_PRISMARINE_STAIRS);
        for (Block in : new Block[] { Blocks.END_STONE, Blocks.END_BRICKS }) {
            cut(in, ModBlocks.END_STONE_BRICK_STAIRS);
            cut(in, ModBlocks.END_STONE_BRICK_SLAB);
        }
        cut(Blocks.RED_NETHER_BRICK, ModBlocks.RED_NETHER_BRICK_STAIRS);
        cut(Blocks.RED_NETHER_BRICK, ModBlocks.RED_NETHER_BRICK_SLAB);
        cut(Blocks.NETHER_BRICK, ModBlocks.CHISELED_NETHER_BRICKS);
        cut(new ItemStack(Blocks.QUARTZ_BLOCK, 1, 0), ModBlocks.QUARTZ_BRICKS);
        cut(new ItemStack(Blocks.SANDSTONE, 1, 0), ModBlocks.CUT_SANDSTONE_SLAB);
        cut(new ItemStack(Blocks.SANDSTONE, 1, 2), ModBlocks.CUT_SANDSTONE_SLAB);
        cut(new ItemStack(Blocks.RED_SANDSTONE, 1, 0), ModBlocks.CUT_RED_SANDSTONE_SLAB);
        cut(new ItemStack(Blocks.RED_SANDSTONE, 1, 2), ModBlocks.CUT_RED_SANDSTONE_SLAB);
        future("smooth_quartz", ModBlocks.SMOOTH_QUARTZ_STAIRS, ModBlocks.SMOOTH_QUARTZ_SLAB);
        future("smooth_sandstone", ModBlocks.SMOOTH_SANDSTONE_STAIRS);
        future("smooth_red_sandstone", ModBlocks.SMOOTH_RED_SANDSTONE_STAIRS);
        cut(Blocks.PACKED_ICE, ModBlocks.PACKED_ICE_BRICKS);
        for (Block in : new Block[] { Blocks.PACKED_ICE, ModBlocks.PACKED_ICE_BRICKS }) {
            for (Block out : new Block[] { ModBlocks.PACKED_ICE_BRICK_STAIRS, ModBlocks.PACKED_ICE_BRICK_SLAB, ModBlocks.PACKED_ICE_BRICK_WALL,
                    ModBlocks.CHISELED_PACKED_ICE }) {
                cut(in, out);
            }
        }
    }

    private static void future(String input, Block... outputs) {
        Item item = futureItem(input);
        for (Block out : outputs) {
            if (item != null) {
                cut(new ItemStack(item), out);
            }
        }
    }

    /** Кожен рівень (повний блок, сходи, плита, мур) ріжеться в свої варіанти й у всі наступні рівні. */
    private static void chain(Block[][] tiers) {
        for (int i = 0; i < tiers.length; i++) {
            Block input = tiers[i][0];
            for (int j = i; j < tiers.length; j++) {
                for (int k = 0; k < tiers[j].length; k++) {
                    if (j == i && k == 0) {
                        continue; // блок сам у себе
                    }
                    cut(input, tiers[j][k]);
                }
            }
        }
    }

    private static void cut(Block input, Block output) {
        cut(new ItemStack(input), output);
    }

    private static void cut(ItemStack input, Block output) {
        int count = output instanceof ModSlab ? 2 : 1;
        RECIPES.add(new Object[] { Ingredient.fromStacks(input), new ItemStack(output, count) });
    }

    private FutureMcCompat() {}
}
