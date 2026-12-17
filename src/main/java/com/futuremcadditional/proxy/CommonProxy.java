package com.futuremcadditional.proxy;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public class CommonProxy {
    public void preInit() {
    }

    public void init() {
    }

    public void postInit() {
    }

    /** Відкрити книгу з кафедри (лише клієнт; на сервері нічого не робить). player == null — локальний гравець. */
    public void openBook(EntityPlayer player, ItemStack book) {
    }

    /** Частинки сяйва навколо блока (вощення міді тощо); на сервері нічого. color — ParticleGlow.WAX_ON/WAX_OFF/SCRAPE. */
    public void spawnGlow(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, int kind) {
    }

    /** Зелене полум'я мідного факела; на сервері нічого. */
    public void spawnCopperFlame(net.minecraft.world.World world, double x, double y, double z) {
    }
}
