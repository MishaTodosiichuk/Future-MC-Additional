package com.futuremcadditional.block;

import javax.annotation.Nullable;

import com.futuremcadditional.registry.ModSounds;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Блок аметисту (і брунькуватий аметист): дзвенить, коли по ньому ходять (тег crystal_sound_blocks у 26.4). */
public class BlockAmethyst extends ModBlock {
    public BlockAmethyst() {
        super(Material.ROCK, MapColor.PURPLE, SoundType.GLASS);
    }

    @Override
    public SoundType getSoundType(IBlockState state, World world, BlockPos pos, @Nullable Entity entity) {
        ModSounds.AmethystChime.mark(entity);
        return super.getSoundType(state, world, pos, entity);
    }
}
