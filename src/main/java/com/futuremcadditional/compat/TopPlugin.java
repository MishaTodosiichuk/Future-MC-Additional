package com.futuremcadditional.compat;

import java.util.function.Function;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.Copper;
import com.futuremcadditional.tileentity.TileEntityDecoratedPot;
import com.futuremcadditional.tileentity.TileEntityLectern;
import com.futuremcadditional.tileentity.TileEntitySlots;

import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import mcjty.theoneprobe.api.TextStyleClass;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * Підказки The One Probe: стадія окиснення й віск міді, сторінка кафедри, вміст полиць і горщика. Клас створює сам
 * The One Probe (IMC getTheOneProbe), тож без нього він не завантажується.
 */
public final class TopPlugin implements Function<ITheOneProbe, Void>, IProbeInfoProvider {
    private static final String KEY = FutureMCAdditional.MODID + ".top.";
    private static final String[] STAGES = { "unaffected", "exposed", "weathered", "oxidized" };

    @Override
    public Void apply(ITheOneProbe probe) {
        probe.registerProvider(this);
        return null;
    }

    @Override
    public String getID() {
        return FutureMCAdditional.MODID + ":info";
    }

    /** Текст перекладає клієнт: підказку складає сервер. */
    private static String tr(String key) {
        return IProbeInfo.STARTLOC + KEY + key + IProbeInfo.ENDLOC;
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo info, EntityPlayer player, World world, IBlockState state, IProbeHitData data) {
        Block block = state.getBlock();
        Integer age = Copper.AGE.get(block);
        if (age != null) {
            info.text(TextStyleClass.LABEL + tr("oxidation") + " " + TextStyleClass.INFO + tr(STAGES[age & 3]));
            if (Copper.UNWAX.containsKey(block)) {
                info.text(TextStyleClass.OK + tr("waxed"));
            }
            return;
        }
        if (block instanceof com.futuremcadditional.block.BlockCreakingHeart) {
            info.text(TextStyleClass.LABEL + tr("heart") + " " + TextStyleClass.INFO
                    + tr("heart." + state.getValue(com.futuremcadditional.block.BlockCreakingHeart.STATE).getName()));
            return;
        }
        TileEntity te = world.getTileEntity(data.getPos());
        if (te instanceof TileEntityLectern) {
            TileEntityLectern lectern = (TileEntityLectern) te;
            if (!lectern.getBook().isEmpty()) {
                info.horizontal().item(lectern.getBook()).itemLabel(lectern.getBook());
                info.text(TextStyleClass.LABEL + tr("page") + " " + TextStyleClass.INFO + (lectern.getPage() + 1) + " / "
                        + Math.max(1, lectern.getPageCount()));
            }
        } else if (mode == ProbeMode.NORMAL) { // присівши (EXTENDED), вміст показує сам The One Probe
            if (te instanceof TileEntityDecoratedPot) {
                ItemStack stack = ((TileEntityDecoratedPot) te).getStack();
                if (!stack.isEmpty()) {
                    info.horizontal().item(stack).itemLabel(stack);
                }
            } else if (te instanceof TileEntitySlots) {
                TileEntitySlots slots = (TileEntitySlots) te;
                IProbeInfo row = null;
                for (int i = 0; i < slots.size(); i++) {
                    if (!slots.getStack(i).isEmpty()) {
                        row = row == null ? info.horizontal() : row;
                        row.item(slots.getStack(i));
                    }
                }
            }
        }
    }
}
