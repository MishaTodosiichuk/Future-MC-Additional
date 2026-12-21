package com.futuremcadditional.registry;

import java.util.Map;

import org.apache.logging.log4j.Logger;

import com.futuremcadditional.ModConfig;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;

/** Переплавка, OreDictionary, горючість (крафтові рецепти — у resources/assets/futuremc_additional/recipes/*.json). */
public final class ModRecipes {

    /** Можливі назви предмета бамбуку в моді Future MC. */
    private static final String[] FUTUREMC_BAMBOO = { "futuremc:bamboo", "futuremc:bamboo_item" };

    public static void init(Logger log) {
        GameRegistry.addSmelting(ModBlocks.COBBLED_DEEPSLATE, new ItemStack(ModBlocks.DEEPSLATE), 0.1F);
        GameRegistry.addSmelting(ModBlocks.KELP, new ItemStack(ModBlocks.DRIED_KELP), 0.1F);
        GameRegistry.addSmelting(ModBlocks.RESIN_CLUMP, new ItemStack(ModBlocks.RESIN_BRICK), 0.1F);
        // у 1.12 цих рослин у світі немає: суха трава й опале листя — це висушені в печі трава й листя
        GameRegistry.addSmelting(new ItemStack(Blocks.TALLGRASS, 1, 1), new ItemStack(ModBlocks.SHORT_DRY_GRASS), 0.1F);
        GameRegistry.addSmelting(new ItemStack(Blocks.DOUBLE_PLANT, 1, 2), new ItemStack(ModBlocks.TALL_DRY_GRASS), 0.1F);
        GameRegistry.addSmelting(new ItemStack(Blocks.LEAVES, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(ModBlocks.LEAF_LITTER, 4), 0.1F);
        GameRegistry.addSmelting(new ItemStack(Blocks.LEAVES2, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(ModBlocks.LEAF_LITTER, 4), 0.1F);
        GameRegistry.addSmelting(ModBlocks.DEEPSLATE_BRICKS, new ItemStack(ModBlocks.CRACKED_DEEPSLATE_BRICKS), 0.1F);
        GameRegistry.addSmelting(ModBlocks.DEEPSLATE_TILES, new ItemStack(ModBlocks.CRACKED_DEEPSLATE_TILES), 0.1F);
        GameRegistry.addSmelting(ModBlocks.SEA_PICKLE,
                new ItemStack(Items.DYE, 1, EnumDyeColor.LIME.getDyeDamage()), 0.1F);

        GameRegistry.addSmelting(Blocks.NETHER_BRICK, new ItemStack(ModBlocks.CRACKED_NETHER_BRICKS), 0.1F);
        Item basalt = Item.getByNameOrId("futuremc:basalt");
        if (basalt != null) {
            GameRegistry.addSmelting(new ItemStack(basalt, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(ModBlocks.SMOOTH_BASALT), 0.1F);
        }

        // віск для міді: стільник Future MC, віск і будь-які соти Forestry (усі дають віск у центрифузі)
        for (String id : new String[] { "futuremc:honeycomb", "forestry:beeswax" }) {
            Item wax = Item.getByNameOrId(id);
            if (wax != null) {
                OreDictionary.registerOre(com.futuremcadditional.block.Copper.WAX_ORE, wax);
            }
        }
        Item combs = Item.getByNameOrId("forestry:bee_combs");
        if (combs != null) {
            OreDictionary.registerOre(com.futuremcadditional.block.Copper.WAX_ORE, new ItemStack(combs, 1, OreDictionary.WILDCARD_VALUE));
        }
        OreDictionary.registerOre("plankWood", ModBlocks.BAMBOO_PLANKS);
        OreDictionary.registerOre("slabWood", ModBlocks.BAMBOO_SLAB);
        OreDictionary.registerOre("stairWood", ModBlocks.BAMBOO_STAIRS);
        OreDictionary.registerOre("fenceWood", ModBlocks.BAMBOO_FENCE);
        OreDictionary.registerOre("fenceGateWood", ModBlocks.BAMBOO_FENCE_GATE);
        for (int i = 0; i < ModBlocks.TREES.length; i++) {
            for (Block wood : new Block[] { ModBlocks.TREE_LOGS[i], ModBlocks.TREE_WOODS[i], ModBlocks.STRIPPED_TREE_LOGS[i],
                    ModBlocks.STRIPPED_TREE_WOODS[i] }) {
                OreDictionary.registerOre("logWood", wood);
                GameRegistry.addSmelting(wood, new ItemStack(Items.COAL, 1, 1), 0.15F);
            }
            OreDictionary.registerOre("plankWood", ModBlocks.TREE_PLANKS[i]);
            OreDictionary.registerOre("slabWood", ModBlocks.TREE_SLABS[i]);
            OreDictionary.registerOre("stairWood", ModBlocks.TREE_STAIRS[i]);
            OreDictionary.registerOre("fenceWood", ModBlocks.TREE_FENCES[i]);
            OreDictionary.registerOre("fenceGateWood", ModBlocks.TREE_FENCE_GATES[i]);
            OreDictionary.registerOre("treeSapling", ModBlocks.TREE_SAPLINGS[i]);
            OreDictionary.registerOre("treeLeaves", ModBlocks.TREE_LEAVES[i]);
        }
        OreDictionary.registerOre("treeLeaves", ModBlocks.POPLAR_LEAVES[1]);
        OreDictionary.registerOre("treeLeaves", ModBlocks.POPLAR_LEAVES[2]);
        if (ModConfig.extraOreDictionary) {
            OreDictionary.registerOre("cobblestone", ModBlocks.COBBLED_DEEPSLATE);
            OreDictionary.registerOre("treeLeaves", ModBlocks.AZALEA_LEAVES);
            OreDictionary.registerOre("treeLeaves", ModBlocks.FLOWERING_AZALEA_LEAVES);
        }
        boolean found = false;
        for (String id : FUTUREMC_BAMBOO) {
            Item bamboo = Item.REGISTRY.getObject(new ResourceLocation(id));
            if (bamboo != null) {
                OreDictionary.registerOre("bamboo", bamboo);
                log.info("Бамбук з Future MC знайдено: {}", id);
                found = true;
            }
        }
        if (!found) {
            log.warn("Предмет бамбуку з Future MC не знайдено — блок бамбуку не можна буде скрафтити");
        }

        for (Map.Entry<Block, int[]> e : ModBlocks.FLAMMABLE.entrySet()) {
            Blocks.FIRE.setFireInfo(e.getKey(), e.getValue()[0], e.getValue()[1]);
        }
    }

    private ModRecipes() {}
}
