package com.futuremcadditional.block;

import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;

/** Сірчаний шпичак (26.x): поводиться як крапельний камінь, але росте лише під сіркою й не довше двох блоків. */
public class BlockSulfurSpike extends BlockPointedDripstone {
    public BlockSulfurSpike() {
        super(MapColor.YELLOW);
    }

    @Override
    protected int maxGrowthLength() {
        return 2;
    }

    @Override
    protected Block growthBase() {
        return ModBlocks.SULFUR;
    }
}
