package com.futuremcadditional.block;

import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;

/** Сходи: матеріал, міцність і звук беруться з базового блоку. */
public class ModStairs extends BlockStairs {
    public ModStairs(IBlockState baseState) {
        super(baseState);
        this.useNeighborBrightness = true;
    }
}
