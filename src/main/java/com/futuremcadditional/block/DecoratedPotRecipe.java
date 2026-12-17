package com.futuremcadditional.block;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityDecoratedPot;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * DecoratedPotRecipe з 26.x: ромб із чотирьох цеглин чи черепків у сітці 3×3.
 * Верхня клітинка — задня грань, ліва — ліва, права — права, нижня — передня.
 */
public class DecoratedPotRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private static final int[] SLOTS = { 1, 3, 5, 7 };

    public DecoratedPotRecipe() {
        this.setRegistryName(new ResourceLocation(FutureMCAdditional.MODID, "decorated_pot_sherds"));
    }

    private static boolean ingredient(ItemStack s) {
        if (s.getItem() == Items.BRICK) {
            return true;
        }
        for (Item it : ModBlocks.SHERD_ITEMS) {
            if (s.getItem() == it) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        if (inv.getWidth() != 3 || inv.getHeight() != 3) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStackInSlot(i);
            boolean side = i == 1 || i == 3 || i == 5 || i == 7;
            if (side ? !ingredient(s) : !s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        String[] sides = new String[4];
        for (int k = 0; k < 4; k++) {
            sides[k] = String.valueOf(inv.getStackInSlot(SLOTS[k]).getItem().getRegistryName());
        }
        return TileEntityDecoratedPot.potStack(sides);
    }

    @Override
    public boolean canFit(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return new ItemStack(ModBlocks.DECORATED_POT);
    }

    @Override
    public boolean isDynamic() {
        return true; // у книзі рецептів не показуємо (там є звичайний рецепт з цеглин)
    }
}
