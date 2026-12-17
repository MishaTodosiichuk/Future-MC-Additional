package com.futuremcadditional.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;

/** Звичайний повний блок з потрібним звуком. */
public class ModBlock extends Block {
    public ModBlock(Material material, SoundType sound) {
        super(material);
        this.setSoundType(sound);
    }

    public ModBlock(Material material, MapColor color, SoundType sound) {
        super(material, color);
        this.setSoundType(sound);
    }
}
