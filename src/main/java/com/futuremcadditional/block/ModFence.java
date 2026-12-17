package com.futuremcadditional.block;

import net.minecraft.block.BlockFence;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;

public class ModFence extends BlockFence {
    public ModFence(MapColor color) {
        super(Material.WOOD, color);
        this.setSoundType(SoundType.WOOD);
    }
}
