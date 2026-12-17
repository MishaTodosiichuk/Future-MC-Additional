package com.futuremcadditional.block;

import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

public class ModPressurePlate extends BlockPressurePlate {
    public ModPressurePlate() {
        super(Material.WOOD, BlockPressurePlate.Sensitivity.EVERYTHING);
        this.setSoundType(SoundType.WOOD);
    }
}
