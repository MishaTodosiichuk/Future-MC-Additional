package com.futuremcadditional.block;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;

/** Блок-колона (кальцитова колона, блок бамбуку). */
public class ModPillar extends BlockRotatedPillar {
    public ModPillar(Material material, MapColor color, SoundType sound) {
        super(material, color);
        this.setSoundType(sound);
    }
}
