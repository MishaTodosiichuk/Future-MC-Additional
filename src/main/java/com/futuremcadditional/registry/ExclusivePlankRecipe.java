package com.futuremcadditional.registry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

/**
 * Копія чужого (ванільного) рецепта з дошками (ShapedRecipes або ShapedOreRecipe), яка поводиться так само, але поступається рецептам цього мода:
 * не спрацьовує, коли всі дошки в сітці — одна «зайнята» порода (наприклад, лише ялинові дошки -> ялинова табличка
 * з futuremc_additional). Дошки інших модів, змішані дошки й усе інше працюють як раніше.
 * Наслідує ShapedOreRecipe, тож JEI/HEI, CraftTweaker і GroovyScript бачать його як звичайний рецепт.
 */
public class ExclusivePlankRecipe extends ShapedOreRecipe {
    private final List<ItemStack> claimed;

    public ExclusivePlankRecipe(IShapedRecipe original, List<ItemStack> claimed) {
        super(original.getGroup().isEmpty() ? null : new net.minecraft.util.ResourceLocation(original.getGroup()),
                original.getRecipeOutput(), primer(original));
        this.claimed = new ArrayList<>(claimed);
        setRegistryName(original.getRegistryName());
    }

    private static CraftingHelper.ShapedPrimer primer(IShapedRecipe r) {
        CraftingHelper.ShapedPrimer p = new CraftingHelper.ShapedPrimer();
        p.width = r.getRecipeWidth();
        p.height = r.getRecipeHeight();
        p.mirrored = isMirrored(r);
        p.input = r.getIngredients();
        return p;
    }

    /** Поле protected, а Forge-класи не обфусковані — читаємо напряму. */
    private static boolean isMirrored(IShapedRecipe r) {
        if (!(r instanceof ShapedOreRecipe)) {
            return true; // ShapedRecipes завжди перевіряє й дзеркальний варіант
        }
        try {
            java.lang.reflect.Field f = ShapedOreRecipe.class.getDeclaredField("mirrored");
            f.setAccessible(true);
            return f.getBoolean(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true; // так у всіх ванільних рецептах
        }
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        return super.matches(inv, world) && !isSingleClaimedWood(inv);
    }

    private boolean isSingleClaimedWood(InventoryCrafting inv) {
        ItemStack only = ItemStack.EMPTY;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (s.isEmpty() || isStick(s)) {
                continue;
            }
            if (only.isEmpty()) {
                only = s;
            } else if (!OreDictionary.itemMatches(only, s, true)) {
                return false; // змішані дошки — ванільна поведінка
            }
        }
        if (only.isEmpty()) {
            return false;
        }
        for (ItemStack c : claimed) {
            if (OreDictionary.itemMatches(c, only, true)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStick(ItemStack s) {
        for (int id : OreDictionary.getOreIDs(s)) {
            if ("stickWood".equals(OreDictionary.getOreName(id))) {
                return true;
            }
        }
        return false;
    }
}
