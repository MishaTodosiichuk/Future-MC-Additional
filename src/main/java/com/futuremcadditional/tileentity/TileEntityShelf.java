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

    /** Малювати є що лише на непорожній полиці: такий блок рендер пропускає ще до перевірки видимості й освітлення. */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0 && !this.isEmpty();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        return new net.minecraft.util.math.AxisAlignedBB(this.pos.add(-1, -1, -1), this.pos.add(2, 2, 2)); // із запасом; без запитів до блока щокадру
    }

    private boolean isEmpty() {
        for (int i = 0; i < this.size(); i++) {
            if (!this.getStack(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
