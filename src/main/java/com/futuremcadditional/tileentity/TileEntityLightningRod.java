package com.futuremcadditional.tileentity;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Без тіку і без даних: лише щоб сервер знав, де стоять громовідводи (додається при завантаженні чанка). */
public class TileEntityLightningRod extends TileEntity {
    private static final Map<World, Set<BlockPos>> RODS = new WeakHashMap<>();

    public static Set<BlockPos> rods(World world) {
        Set<BlockPos> s = RODS.get(world);
        return s == null ? Collections.emptySet() : s;
    }

    @Override
    public void onLoad() {
        if (!this.world.isRemote) {
            RODS.computeIfAbsent(this.world, w -> new java.util.HashSet<>()).add(this.pos.toImmutable());
        }
    }

    private void forget() {
        if (this.world != null && !this.world.isRemote) {
            Set<BlockPos> s = RODS.get(this.world);
            if (s != null) {
                s.remove(this.pos);
            }
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.forget();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        this.forget();
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, net.minecraft.block.state.IBlockState oldState,
                                 net.minecraft.block.state.IBlockState newState) {
        // окиснення / вощення міняє блок на інший громовідвід — TileEntity лишається
        return !(newState.getBlock() instanceof com.futuremcadditional.block.BlockLightningRod);
    }
}
