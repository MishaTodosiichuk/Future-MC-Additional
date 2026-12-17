package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWall;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

public class ModWall extends BlockWall {
    public ModWall(Block baseBlock) {
        super(baseBlock);
    }

    @Override
    public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> items) {
        // ванільний BlockWall додає ще "моховий" варіант - нам він не потрібен
        items.add(new ItemStack(this));
    }
}
