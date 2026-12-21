package com.futuremcadditional;

import org.apache.logging.log4j.Logger;

import com.futuremcadditional.compat.FutureMcCompat;
import com.futuremcadditional.proxy.CommonProxy;
import com.futuremcadditional.registry.ModRecipes;
import com.futuremcadditional.tileentity.TileEntityChiseledBookshelf;
import com.futuremcadditional.tileentity.TileEntityLectern;
import com.futuremcadditional.tileentity.TileEntityModSign;
import com.futuremcadditional.tileentity.TileEntityShelf;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod(modid = FutureMCAdditional.MODID, name = "Future MC Additional", version = "1.15.0", acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:futuremc")
public class FutureMCAdditional {
    public static final String MODID = "futuremc_additional";

    @SidedProxy(clientSide = "com.futuremcadditional.proxy.ClientProxy", serverSide = "com.futuremcadditional.proxy.CommonProxy")
    public static CommonProxy proxy;

    private static Logger log;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        log = event.getModLog();
        GameRegistry.registerTileEntity(TileEntityLectern.class, new ResourceLocation(MODID, "lectern"));
        GameRegistry.registerTileEntity(TileEntityModSign.class, new ResourceLocation(MODID, "sign"));
        GameRegistry.registerTileEntity(TileEntityShelf.class, new ResourceLocation(MODID, "shelf"));
        GameRegistry.registerTileEntity(com.futuremcadditional.tileentity.TileEntityDecoratedPot.class, new ResourceLocation(MODID, "decorated_pot"));
        GameRegistry.registerTileEntity(com.futuremcadditional.tileentity.TileEntityLightningRod.class, new ResourceLocation(MODID, "lightning_rod"));
        GameRegistry.registerTileEntity(com.futuremcadditional.tileentity.TileEntitySuspicious.class, new ResourceLocation(MODID, "suspicious"));
        com.futuremcadditional.world.Archaeology.register();
        GameRegistry.registerTileEntity(com.futuremcadditional.tileentity.TileEntityPotentSulfur.class, new ResourceLocation(MODID, "potent_sulfur"));
        GameRegistry.registerTileEntity(TileEntityChiseledBookshelf.class, new ResourceLocation(MODID, "chiseled_bookshelf"));
        GameRegistry.registerTileEntity(com.futuremcadditional.tileentity.TileEntityGlowLichen.class, new ResourceLocation(MODID, "glow_lichen"));
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(new ResourceLocation(MODID, "glow_item_frame"),
                com.futuremcadditional.entity.EntityGlowItemFrame.class, MODID + ".glow_item_frame", 0, this, 160, Integer.MAX_VALUE, false);
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(new ResourceLocation(MODID, "boat"),
                com.futuremcadditional.entity.EntityModBoat.class, MODID + ".boat", 1, this, 80, 3, true);
        net.minecraftforge.fml.common.registry.EntityRegistry.registerModEntity(new ResourceLocation(MODID, "chest_boat"),
                com.futuremcadditional.entity.EntityModChestBoat.class, MODID + ".chest_boat", 2, this, 80, 3, true);
        com.futuremcadditional.sign.VanillaSignLook.register();
        com.futuremcadditional.network.ModNetwork.init();
        com.futuremcadditional.advancement.MechanicTrigger.register();
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ModRecipes.init(log);
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new com.futuremcadditional.world.GeodeGenerator(), 10);
        // якомога пізніше: після руд усіх модів
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new com.futuremcadditional.world.SulfurCaves(), 999999);
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new com.futuremcadditional.world.DeepslateGenerator(), 1000000);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.OceanRuins.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.TrailRuins.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.AbandonedCamps.class);
        net.minecraftforge.common.MinecraftForge.TERRAIN_GEN_BUS.register(com.futuremcadditional.world.AbandonedCamps.Lakes.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.OceanGenerator.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.GroveGenerator.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(com.futuremcadditional.world.LushCaves.class);
        net.minecraftforge.common.MinecraftForge.TERRAIN_GEN_BUS.register(com.futuremcadditional.world.GroveGenerator.VanillaTrees.class);
        net.minecraft.init.Blocks.FIRE.setFireInfo(com.futuremcadditional.registry.ModBlocks.WHITE_WOOL_STAIRS, 30, 60); // як вовна
        com.futuremcadditional.item.ItemModBoat.registerDispenser();
        com.futuremcadditional.world.BiomeDappledForest.init();
        net.minecraftforge.common.MinecraftForge.TERRAIN_GEN_BUS.register(com.futuremcadditional.world.BiomeDappledForest.class);
        FutureMcCompat.init(log);
        if (net.minecraftforge.fml.common.Loader.isModLoaded("theoneprobe")) {
            net.minecraftforge.fml.common.event.FMLInterModComms.sendFunctionMessage("theoneprobe", "getTheOneProbe",
                    "com.futuremcadditional.compat.TopPlugin");
        }
        proxy.init();
    }

    @Mod.EventHandler
    public void postInit(net.minecraftforge.fml.common.event.FMLPostInitializationEvent event) {
        if (net.minecraftforge.fml.common.Loader.isModLoaded("jeresources")) {
            com.futuremcadditional.compat.JerPlugin.register();
        }
        proxy.postInit();
    }

    public static Logger log() {
        return log != null ? log : org.apache.logging.log4j.LogManager.getLogger(MODID);
    }
}
