package com.futuremcadditional.tileentity;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Полиця: 3 предмети. */
public class TileEntityShelf extends TileEntitySlots {
    /** Предмети на полиці малюються лише ближче 20 блоків (ваніль — 64): дрібні моделі далі не видно. */
    private static final double RENDER_DISTANCE_SQ = 20.0D * 20.0D;

    public TileEntityShelf() {
        super(3);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return RENDER_DISTANCE_SQ;
    }
}
