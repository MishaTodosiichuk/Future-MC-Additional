package com.futuremcadditional.block;

import java.util.Random;

import net.minecraft.block.BlockDoor;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class ModDoor extends BlockDoor {
    private Item item = Items.AIR;

    public ModDoor() {
        this(Material.WOOD, SoundType.WOOD);
    }

    public ModDoor(Material material, SoundType sound) {
        super(material);
        this.setSoundType(sound);
    }

    public void setItem(Item item) {
        this.item = item;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return state.getValue(HALF) == BlockDoor.EnumDoorHalf.UPPER ? Items.AIR : this.item;
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(this.item);
    }

    @Override
    public void updateTick(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
                           net.minecraft.block.state.IBlockState state, java.util.Random rand) {
        Copper.tick(world, pos, state, rand);
    }
}
