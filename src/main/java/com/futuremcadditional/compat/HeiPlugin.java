package com.futuremcadditional.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.registry.ModBlocks;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.VanillaTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * HEI / JEI: сторінки «Інформація» для механік, яких не видно з рецептів (кістяне борошно, віск, сокира тощо).
 * Тексти — у мовних файлах (futuremc_additional.jei.*), їх пише tools/gen_resources.py. Клас завантажує лише HEI/JEI.
 */
@JEIPlugin
public class HeiPlugin implements IModPlugin {
    private static final String KEY = FutureMCAdditional.MODID + ".jei.";

    @Override
    public void register(IModRegistry registry) {
        info(registry, "cactus_flower", p -> p.equals("cactus_flower"));
        info(registry, "mangrove_propagule", p -> p.equals("mangrove_propagule"));
        info(registry, "seagrass", p -> p.equals("seagrass") || p.equals("tall_seagrass"));
        info(registry, "mud", p -> p.equals("mud"));
        info(registry, "rooted_dirt", p -> p.equals("rooted_dirt") || p.equals("hanging_roots"));
        info(registry, "stripping", p -> p.endsWith("_log") && !p.startsWith("stripped_") || p.endsWith("_wood") && !p.startsWith("stripped_")
                || p.equals("bamboo_block"));
        info(registry, "sign", p -> p.endsWith("_sign") && !p.contains("_wall_"));
        info(registry, "glow_ink_sac", p -> p.equals("glow_ink_sac"));
        info(registry, "copper", p -> (p.contains("copper") || p.contains("lightning_rod")) && !p.equals("copper_torch"));
        info(registry, "lightning_rod", p -> p.endsWith("lightning_rod"));
        info(registry, "candle", p -> p.endsWith("candle"));
        info(registry, "lectern", p -> p.equals("lectern"));
        info(registry, "straw_bed", p -> p.equals("straw_bed"));
        info(registry, "creaking_heart", p -> p.equals("creaking_heart"));
        info(registry, "chiseled_bookshelf", p -> p.equals("chiseled_bookshelf"));
        info(registry, "shelf", p -> p.endsWith("_shelf"));
        info(registry, "decorated_pot", p -> p.equals("decorated_pot"));
        info(registry, "pottery_sherd", p -> p.endsWith("_pottery_sherd"));
        info(registry, "amethyst", p -> p.equals("budding_amethyst") || p.endsWith("amethyst_bud") || p.equals("amethyst_cluster"));
        info(registry, "glow_berries", p -> p.equals("glow_berries"));
        info(registry, "eyeblossom", p -> p.endsWith("eyeblossom"));
        info(registry, "big_dripleaf", p -> p.equals("big_dripleaf"));
        info(registry, "glow_item_frame", p -> p.equals("glow_item_frame"));
        info(registry, "brush", p -> p.equals("brush"));
        info(registry, "chest_boat", p -> p.endsWith("_chest_boat"));
        info(registry, "potent_sulfur", p -> p.equals("potent_sulfur"));
        info(registry, "sulfur", p -> p.equals("sulfur") || p.equals("cinnabar") || p.equals("sulfur_spike"));
        info(registry, "suspicious", p -> p.startsWith("suspicious_"));
    }

    /** Сторінка з текстом futuremc_additional.jei.&lt;key&gt; для всіх предметів мода, чия реєстрова назва підходить. */
    private static void info(IModRegistry registry, String key, Predicate<String> path) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Item item : ModBlocks.ITEMS) {
            if (item.getRegistryName() != null && path.test(item.getRegistryName().getResourcePath())) {
                stacks.add(new ItemStack(item));
            }
        }
        if (!stacks.isEmpty()) {
            registry.addIngredientInfo(stacks, VanillaTypes.ITEM, KEY + key);
        }
    }
}
