package com.futuremcadditional.block;

import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

public class ModTrapDoor extends BlockTrapDoor {
    public ModTrapDoor() {
        this(Material.WOOD, SoundType.WOOD);
    }

    public ModTrapDoor(Material material, SoundType sound) {
        super(material);
        this.setSoundType(sound);
    }

    @Override
    public void updateTick(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
                           net.minecraft.block.state.IBlockState state, java.util.Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
