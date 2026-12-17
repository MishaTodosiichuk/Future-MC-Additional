package com.futuremcadditional.block;

import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;

public class ModFenceGate extends BlockFenceGate {
    public ModFenceGate() {
        super(BlockPlanks.EnumType.JUNGLE);
        this.setSoundType(SoundType.WOOD);
    }
}
