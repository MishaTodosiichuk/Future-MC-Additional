package com.futuremcadditional.event;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.DecoratedPotRecipe;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryEmpty;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Горщики з черепками: рецепт і черепки як скарб у скринях споруд (археології в 1.12 немає). */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID)
public final class PotEvents {
    /** Скрині, у яких трапляються черепки (≈ кожна третя). */
    private static final ResourceLocation[] TABLES = { LootTableList.CHESTS_SIMPLE_DUNGEON, LootTableList.CHESTS_DESERT_PYRAMID,
            LootTableList.CHESTS_JUNGLE_TEMPLE, LootTableList.CHESTS_ABANDONED_MINESHAFT, LootTableList.CHESTS_STRONGHOLD_CORRIDOR,
            LootTableList.CHESTS_IGLOO_CHEST, LootTableList.CHESTS_WOODLAND_MANSION, LootTableList.CHESTS_VILLAGE_BLACKSMITH };

    private PotEvents() {
    }

    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        event.getRegistry().register(new DecoratedPotRecipe());
    }

    /** Горщик із чотирьох черепків (жодної цеглини) — досягнення «Дбайлива реставрація». */
    @SubscribeEvent
    public static void onCrafted(net.minecraftforge.fml.common.gameevent.PlayerEvent.ItemCraftedEvent event) {
        net.minecraft.item.ItemStack out = event.crafting;
        if (out.isEmpty() || out.getItem() != net.minecraft.item.Item.getItemFromBlock(ModBlocks.DECORATED_POT)
                || out.getTagCompound() == null) {
            return;
        }
        String[] sides = com.futuremcadditional.tileentity.TileEntityDecoratedPot.readSherds(out.getTagCompound().getCompoundTag("BlockEntityTag"));
        if (sides == null) {
            return;
        }
        for (String side : sides) {
            if (com.futuremcadditional.tileentity.TileEntityDecoratedPot.BRICK.equals(side)) {
                return;
            }
        }
        com.futuremcadditional.advancement.MechanicTrigger.award(event.player, "sherd_pot");
    }

    @SubscribeEvent
    public static void onLootLoad(LootTableLoadEvent event) {
        boolean ours = false;
        for (ResourceLocation t : TABLES) {
            ours |= t.equals(event.getName());
        }
        if (!ours) {
            return;
        }
        int n = ModBlocks.SHERD_ITEMS.length;
        LootEntry[] entries = new LootEntry[n + 1];
        for (int i = 0; i < n; i++) {
            entries[i] = new LootEntryItem(ModBlocks.SHERD_ITEMS[i], 1, 0, new LootFunction[0], new LootCondition[0],
                    FutureMCAdditional.MODID + ":" + ModBlocks.SHERDS[i] + "_pottery_sherd");
        }
        entries[n] = new LootEntryEmpty(n * 2, 0, new LootCondition[0], FutureMCAdditional.MODID + ":no_sherd");
        event.getTable().addPool(new LootPool(entries, new LootCondition[0], new RandomValueRange(1), new RandomValueRange(0),
                FutureMCAdditional.MODID + "_sherds"));
    }
}
