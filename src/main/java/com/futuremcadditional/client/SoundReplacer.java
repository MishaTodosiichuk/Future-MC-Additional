package com.futuremcadditional.client;

import java.util.List;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.entity.EntityGlowItemFrame;
import com.futuremcadditional.registry.ModSounds;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Двері, люки, хвіртки, кнопки й натискні плити в 1.12 грають звуки дерева чи заліза за матеріалом, з різних місць
 * (гравець, редстоун, селяни). Тут, на клієнті, такий звук від вишневого, бамбукового чи мідного блока мода
 * замінюється звуком 26.4. Так само звуки рамки для предметів біля світляної рамки — її власними.
 */
@Mod.EventBusSubscriber(modid = FutureMCAdditional.MODID, value = Side.CLIENT)
public final class SoundReplacer {
    private SoundReplacer() {}

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        if (!com.futuremcadditional.ModConfig.blockSounds) {
            return;
        }
        ISound sound = event.getSound();
        World world = Minecraft.getMinecraft().world;
        if (sound == null || world == null) {
            return;
        }
        ResourceLocation id = sound.getSoundLocation();
        if (!"minecraft".equals(id.getResourceDomain())) {
            return;
        }
        String name = id.getResourcePath();
        String replaced = name.startsWith("entity.itemframe.") ? glowFrame(world, sound, name) : block(world, sound, name);
        if (replaced != null) {
            SoundEvent e = ModSounds.get(replaced);
            float pitch = name.endsWith(".open") || name.endsWith(".close") ? 0.9F + world.rand.nextFloat() * 0.1F : 1.0F;
            event.setResultSound(new PositionedSoundRecord(e.getSoundName(), sound.getCategory(), 1.0F, pitch, false, 0,
                    ISound.AttenuationType.LINEAR, sound.getXPosF(), sound.getYPosF(), sound.getZPosF()));
        }
    }

    /** Ванільний звук дерев'яного/залізного механізму -> звук 26.4 для блока мода в цій точці, або null. */
    private static String block(World world, ISound sound, String name) {
        String kind, action;
        if (name.startsWith("block.wooden_door.") || name.startsWith("block.iron_door.")) {
            kind = "door";
        } else if (name.startsWith("block.wooden_trapdoor.") || name.startsWith("block.iron_trapdoor.")) {
            kind = "trapdoor";
        } else if (name.startsWith("block.fence_gate.")) {
            kind = "fence_gate";
        } else if (name.startsWith("block.wood_button.")) {
            kind = "button";
        } else if (name.startsWith("block.wood_pressureplate.")) {
            kind = "pressure_plate";
        } else {
            return null;
        }
        action = name.substring(name.lastIndexOf('.') + 1); // open / close / click_on / click_off
        BlockPos pos = new BlockPos(sound.getXPosF(), sound.getYPosF(), sound.getZPosF());
        Block block = world.getBlockState(pos).getBlock();
        ResourceLocation reg = block.getRegistryName();
        if (reg == null || !FutureMCAdditional.MODID.equals(reg.getResourceDomain())) {
            return null;
        }
        String path = reg.getResourcePath();
        if (path.endsWith("copper_door") || path.endsWith("copper_trapdoor")) {
            return "block.copper_" + kind + "." + action;
        }
        String wood = path.startsWith("cherry_") ? "cherry_wood" : path.startsWith("bamboo_") ? "bamboo_wood" : null;
        return wood != null && path.endsWith(kind) ? "block." + wood + "_" + kind + "." + action : null;
    }

    /** Звук рамки для предметів, якщо поруч світляна рамка: entity.itemframe.x -> entity.glow_item_frame.x. */
    private static String glowFrame(World world, ISound sound, String name) {
        double x = sound.getXPosF(), y = sound.getYPosF(), z = sound.getZPosF();
        List<EntityGlowItemFrame> near = world.getEntitiesWithinAABB(EntityGlowItemFrame.class,
                new AxisAlignedBB(x - 0.6D, y - 0.6D, z - 0.6D, x + 0.6D, y + 0.6D, z + 0.6D));
        return near.isEmpty() ? null : "entity.glow_item_frame." + name.substring("entity.itemframe.".length());
    }
}
