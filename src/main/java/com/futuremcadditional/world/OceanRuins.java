package com.futuremcadditional.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Океанські руїни (OceanRuinPieces у 26.x). Структури — з 26.4, переведені у формат 1.12 (tools/gen_resources.py):
 * холодні з кам'яної цегли з підозрілим гравієм і теплі з пісковику з підозрілим піском. Утоплеників у 1.12 немає.
 * <p>
 * Кожна частина вміщується в область заповнення одного чанка (16×16): велика руїна займає її всю, а малі навколо неї
 * стоять кожна у своєму сусідньому чанку. Тому нові чанки ніколи не підвантажуються.
 */
public final class OceanRuins {
    public static final ResourceLocation CHEST_SMALL = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "chests/underwater_ruin_small"));
    public static final ResourceLocation CHEST_BIG = LootTableList.register(new ResourceLocation(FutureMCAdditional.MODID, "chests/underwater_ruin_big"));

    /** Сітка 26.x: одна спроба на квадрат oceanRuinsSpacing (20) чанків, не ближче 8 чанків одна від одної. */
    private static final int SEPARATION = 8;
    private static final long SALT = 14357621L;
    private static final int[] BIG_COLD = { 1, 2, 3, 8 }, BIG_WARM = { 4, 5, 6, 7 };
    /** Скільки підозрілих блоків у кожній частині (CappedProcessor у 26.x). */
    private static final int SUSPICIOUS = 5;

    private OceanRuins() {}

    @SubscribeEvent(priority = EventPriority.HIGH) // до рослин і коралів (OceanGenerator)
    public static void onPopulate(PopulateChunkEvent.Post event) {
        World world = event.getWorld();
        if (!ModConfig.oceanRuins || !(world instanceof WorldServer) || world.provider.getDimension() != 0
                || world.getWorldType() == WorldType.FLAT || !world.getWorldInfo().isMapFeaturesEnabled()) {
            return;
        }
        int cx = event.getChunkX(), cz = event.getChunkZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (isStart(world, cx + dx, cz + dz)) {
                    generate((WorldServer) world, cx + dx, cz + dz, cx, cz);
                    return; // дві руїни ближче 8 чанків не бувають
                }
            }
        }
    }

    /** Чи є цей чанк центром руїни. Залежить лише від seed світу й біому. */
    static boolean isStart(World world, int cx, int cz) {
        return isGridStart(world, cx, cz, ModConfig.oceanRuinsSpacing, SEPARATION, SALT) && OceanGenerator.isOcean(world.getBiomeProvider().getBiome(new BlockPos(cx * 16 + 16, 0, cz * 16 + 16)));
    }

    /** Сітка структур 26.x (random_spread): в кожному квадраті spacing×spacing чанків одна точка. */
    static boolean isGridStart(World world, int cx, int cz, int spacing, int separation, long salt) {
        int gx = Math.floorDiv(cx, spacing), gz = Math.floorDiv(cz, spacing);
        Random rand = new Random(gx * 341873128712L + gz * 132897987541L + world.getSeed() + salt);
        return cx == gx * spacing + rand.nextInt(spacing - separation) && cz == gz * spacing + rand.nextInt(spacing - separation);
    }

    /** Частина руїни, що припадає на чанк (cx, cz), коли центр — (sx, sz). */
    private static void generate(WorldServer world, int sx, int sz, int cx, int cz) {
        Random start = Archaeology.random(world, sx, sz, SALT); // спільний для всіх частин
        boolean big = start.nextFloat() < 0.3F;
        boolean cluster = big && start.nextFloat() < 0.9F;
        boolean warm = OceanGenerator.isWarm(world, new BlockPos(sx * 16 + 16, 0, sz * 16 + 16));
        Random rand = Archaeology.random(world, cx, cz, SALT + 1);
        BlockPos corner = new BlockPos(cx * 16 + 8, 0, cz * 16 + 8);
        if (sx == cx && sz == cz) {
            piece(world, corner, big, warm, rand);
        } else if (cluster) {
            // 4–8 малих руїн у восьми сусідніх чанках
            List<Integer> around = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                if (i != 4) {
                    around.add(i);
                }
            }
            Collections.shuffle(around, start);
            int index = around.indexOf((cx - sx + 1) * 3 + cz - sz + 1);
            if (index < 4 + start.nextInt(5) && OceanGenerator.isOcean(world.getBiome(corner.add(8, 0, 8)))) {
                piece(world, corner, false, warm, rand);
            }
        }
    }

    private static void piece(WorldServer world, BlockPos corner, boolean big, boolean warm, Random rand) {
        Rotation rotation = Rotation.values()[rand.nextInt(4)];
        String[] names;
        float[] integrity;
        float whole = big ? 0.9F : 0.8F;
        String prefix = big ? "big_" : "";
        if (warm) {
            int n = big ? BIG_WARM[rand.nextInt(4)] : 1 + rand.nextInt(8);
            names = new String[] { prefix + "warm_" + n };
            integrity = new float[] { whole };
        } else { // три шари одного плану: цегла, тріснута, замшіла
            int n = big ? BIG_COLD[rand.nextInt(4)] : 1 + rand.nextInt(8);
            names = new String[] { prefix + "brick_" + n, prefix + "cracked_" + n, prefix + "mossy_" + n };
            integrity = new float[] { whole, 0.7F, 0.5F };
        }
        BlockPos size = template(world, names[0]).transformedSize(rotation);
        BlockPos min = corner.add(rand.nextInt(17 - size.getX()), 0, rand.nextInt(17 - size.getZ()));
        int y = floor(world, min, size);
        if (y < 2 || world.getBlockState(new BlockPos(min.getX() + size.getX() / 2, y, min.getZ() + size.getZ() / 2)).getMaterial() != Material.WATER) {
            return; // острівець чи берег
        }
        min = new BlockPos(min.getX(), y, min.getZ());
        for (int i = 0; i < names.length; i++) {
            Template t = template(world, names[i]);
            PlacementSettings settings = new PlacementSettings().setRotation(rotation).setIntegrity(integrity[i]).setRandom(rand);
            BlockPos origin = t.getZeroPositionWithTransform(min, Mirror.NONE, rotation);
            t.addBlocksToWorld(world, origin, settings, 2);
            for (Map.Entry<BlockPos, String> marker : t.getDataBlocks(origin, settings).entrySet()) {
                if ("chest".equals(marker.getValue())) {
                    chest(world, marker.getKey(), big ? CHEST_BIG : CHEST_SMALL, rand);
                }
            }
        }
        if (ModConfig.archaeology) {
            suspicious(world, min, size, warm, rand);
        }
    }

    private static Template template(WorldServer world, String name) {
        return world.getStructureTemplateManager().getTemplate(world.getMinecraftServer(),
                new ResourceLocation(FutureMCAdditional.MODID, "underwater_ruin/" + name));
    }

    private static void chest(World world, BlockPos pos, ResourceLocation table, Random rand) {
        world.setBlockState(pos, Blocks.CHEST.correctFacing(world, pos, Blocks.CHEST.getDefaultState()), 2);
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityChest) {
            ((TileEntityChest) te).setLootTable(table, rand.nextLong());
        }
    }

    /** Висота, як OceanRuinPiece.getHeight: дно в куті, а над урвищем — найнижча точка під руїною. */
    private static int floor(World world, BlockPos min, BlockPos size) {
        int y = OceanGenerator.floor(world, min).getY();
        int lowest = 512, below = 0;
        for (BlockPos p : BlockPos.getAllInBox(min, min.add(size.getX() - 1, 0, size.getZ() - 1))) {
            int h = Math.min(y, OceanGenerator.floor(world, p).getY()) - 1;
            lowest = Math.min(lowest, h);
            if (h < y - 3) {
                below++;
            }
        }
        return y - 1 - lowest > 2 && below > size.getX() - 3 ? lowest + 1 : y;
    }

    private static void suspicious(World world, BlockPos min, BlockPos size, boolean warm, Random rand) {
        Block from = warm ? Blocks.SAND : Blocks.GRAVEL;
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos p : BlockPos.getAllInBox(min, min.add(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            IBlockState state = world.getBlockState(p);
            if (state.getBlock() == from && Archaeology.replaceable(world, p)) {
                spots.add(p);
            }
        }
        Collections.shuffle(spots, rand);
        for (BlockPos p : spots.subList(0, Math.min(SUSPICIOUS, spots.size()))) {
            Archaeology.place(world, p, warm ? ModBlocks.SUSPICIOUS_SAND : ModBlocks.SUSPICIOUS_GRAVEL,
                    warm ? Archaeology.OCEAN_RUIN_WARM : Archaeology.OCEAN_RUIN);
        }
    }
}
