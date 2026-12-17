package com.futuremcadditional.proxy;

import net.minecraft.item.ItemStack;

public class CommonProxy {
    public void preInit() {
    }

    public void init() {
    }

    public void postInit() {
    }

    /** Відкрити книгу з кафедри на сторінці page (лише клієнт; на сервері нічого не робить). */
    public void openLectern(net.minecraft.util.math.BlockPos pos, ItemStack book, int page) {
    }

    /** Частинки сяйва навколо блока (вощення міді тощо); на сервері нічого. color — ParticleGlow.WAX_ON/WAX_OFF/SCRAPE. */
    /** Звук у самого гравця, без загасання з відстанню (Level.playPlayerSound у 26.4). Лише клієнт. */
    public void playAtPlayer(net.minecraft.util.SoundEvent sound, net.minecraft.util.SoundCategory category) {
    }

    public void spawnGlow(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, int kind) {
    }

    /** Зелене полум'я мідного факела; на сервері нічого. */
    public void spawnCopperFlame(net.minecraft.world.World world, double x, double y, double z) {
    }
}
