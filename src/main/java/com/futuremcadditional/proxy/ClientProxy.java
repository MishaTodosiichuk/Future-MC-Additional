package com.futuremcadditional.proxy;

import com.futuremcadditional.client.ClientHooks;
import com.futuremcadditional.client.DryFoliageColor;
import com.futuremcadditional.client.LecternRenderer;
import com.futuremcadditional.client.ModSignRenderer;
import com.futuremcadditional.client.ShelfRenderer;
import com.futuremcadditional.registry.ModBlocks;
import com.futuremcadditional.tileentity.TileEntityLectern;
import com.futuremcadditional.tileentity.TileEntityModSign;
import com.futuremcadditional.tileentity.TileEntityShelf;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.fml.client.registry.ClientRegistry;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityModSign.class, new ModSignRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityShelf.class, new ShelfRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityLectern.class, new LecternRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(com.futuremcadditional.tileentity.TileEntitySuspicious.class,
                new com.futuremcadditional.client.SuspiciousRenderer());
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.futuremcadditional.entity.EntityGlowItemFrame.class, com.futuremcadditional.client.RenderGlowItemFrame::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.futuremcadditional.entity.EntityModBoat.class, com.futuremcadditional.client.RenderModBoat::new);
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.futuremcadditional.entity.EntityModChestBoat.class, com.futuremcadditional.client.RenderModBoat::new);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.client.BrushAnimation.class);
    }

    @Override
    public void postInit() {
    }

    @Override
    public void init() {
        // вода навколо морських рослин (і крапельного каменю у воді) фарбується як звичайна вода біому
        List<Block> watery = new ArrayList<>(Arrays.asList(ModBlocks.SEAGRASS, ModBlocks.TALL_SEAGRASS, ModBlocks.SEA_PICKLE,
                ModBlocks.POINTED_DRIPSTONE, ModBlocks.SULFUR_SPIKE, ModBlocks.HANGING_ROOTS, ModBlocks.GLOW_LICHEN, ModBlocks.KELP, ModBlocks.RESIN_CLUMP, ModBlocks.BIG_DRIPLEAF, ModBlocks.BIG_DRIPLEAF_WATERLOGGED,
                ModBlocks.BIG_DRIPLEAF_STEM, ModBlocks.SMALL_DRIPLEAF));
        for (Block[] group : new Block[][] { ModBlocks.CORAL_PLANTS, ModBlocks.DEAD_CORAL_PLANTS, ModBlocks.CORAL_FANS,
                ModBlocks.DEAD_CORAL_FANS, ModBlocks.CORAL_WALL_FANS, ModBlocks.DEAD_CORAL_WALL_FANS }) {
            watery.addAll(Arrays.asList(group));
        }
        Minecraft.getMinecraft().getBlockColors().registerBlockColorHandler(
                (state, world, pos, tintIndex) -> world != null && pos != null
                        ? BiomeColorHelper.getWaterColorAtPos(world, pos) : -1,
                watery.toArray(new Block[0]));
        // кущ і стебла польових квітів — колір трави; опале листя — колір сухого листя
        Minecraft mc = Minecraft.getMinecraft();
        mc.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> grass(world, pos),
                ModBlocks.BUSH, ModBlocks.WILDFLOWERS, ModBlocks.PINK_PETALS);
        mc.getItemColors().registerItemColorHandler((stack, tintIndex) -> grass(null, null), ModBlocks.BUSH);
        // листя мангра: колір листя біому, у руках — ванільний сталий 0x92C648
        mc.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> world != null && pos != null
                ? BiomeColorHelper.getFoliageColorAtPos(world, pos) : 0x92C648, ModBlocks.TREE_LEAVES[1]);
        mc.getItemColors().registerItemColorHandler((stack, tintIndex) -> 0x92C648, ModBlocks.TREE_LEAVES[1]);
        ((net.minecraft.client.resources.IReloadableResourceManager) mc.getResourceManager())
                .registerReloadListener(DryFoliageColor.INSTANCE);
        mc.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> DryFoliageColor.INSTANCE.get(world, pos),
                ModBlocks.LEAF_LITTER);
    }

    private static int grass(net.minecraft.world.IBlockAccess world, net.minecraft.util.math.BlockPos pos) {
        return world != null && pos != null ? BiomeColorHelper.getGrassColorAtPos(world, pos)
                : net.minecraft.world.ColorizerGrass.getGrassColor(0.5D, 1.0D);
    }

    @Override
    public void openLectern(net.minecraft.util.math.BlockPos pos, ItemStack book, int page) {
        ClientHooks.openLectern(pos, book, page);
    }

    @Override
    public void playAtPlayer(net.minecraft.util.SoundEvent sound, net.minecraft.util.SoundCategory category) {
        net.minecraft.client.Minecraft.getMinecraft().getSoundHandler().playSound(new net.minecraft.client.audio.PositionedSoundRecord(
                sound.getSoundName(), category, 1.0F, 1.0F, false, 0, net.minecraft.client.audio.ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F));
    }

    @Override
    public void spawnGlow(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, int kind) {
        com.futuremcadditional.client.ParticleGlow.spawnOnFaces(world, pos, kind == 0 ? com.futuremcadditional.client.ParticleGlow.WAX_ON
                : kind == 1 ? com.futuremcadditional.client.ParticleGlow.WAX_OFF : com.futuremcadditional.client.ParticleGlow.SCRAPE);
    }

    @Override
    public void spawnCopperFlame(net.minecraft.world.World world, double x, double y, double z) {
        net.minecraft.client.Minecraft.getMinecraft().effectRenderer.addEffect(new com.futuremcadditional.client.ParticleCopperFlame(world, x, y, z));
    }
}
