package com.futuremcadditional.world;

import java.util.Random;

import com.futuremcadditional.ModConfig;
import com.futuremcadditional.registry.ModBlocks;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.fml.common.IWorldGenerator;

/**
 * Глибокосланець замість каменю внизу світу й поклади туфу в ньому. Працює останнім з генераторів, коли руди вже на
 * місці; рудам сусідніх чанків, що згенеруються пізніше, глибокосланець і туф не заважають (isReplaceableOreGen).
 */
public class DeepslateGenerator implements IWorldGenerator {
    /** До цієї висоти — суцільно, від неї до TOP — дедалі рідше (у 26.x перехід теж 8 блоків). */
    private static final int FULL = 8, TOP = 16;

    @Override
    public void generate(Random rand, int chunkX, int chunkZ, World world, IChunkGenerator gen, IChunkProvider provider) {
        if (!ModConfig.deepslate || world.provider.getDimension() != 0 || world.getWorldType() == WorldType.FLAT) {
            return;
        }
        IBlockState stone = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.STONE);
        IBlockState deepslate = ModBlocks.DEEPSLATE.getDefaultState();
        int x0 = chunkX * 16 + 8, z0 = chunkZ * 16 + 8;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                Chunk chunk = world.getChunkFromBlockCoords(p.setPos(x0 + dx, 0, z0 + dz));
                for (int y = 1; y < TOP; y++) {
                    p.setPos(x0 + dx, y, z0 + dz);
                    if (chunk.getBlockState(p) == stone && (y <= FULL || rand.nextInt(TOP - FULL) >= y - FULL)) {
                        // напряму в чанк: непрозорість та сама, тож ні світло, ні сусідів перераховувати не треба
                        chunk.setBlockState(p, deepslate);
                    }
                }
            }
        }
        WorldGenMinable tuff = new WorldGenMinable(ModBlocks.TUFF.getDefaultState(), 40);
        for (int i = 0; i < 2; i++) { // WorldGenMinable сам додає 8 до x і z
            tuff.generate(world, rand, new BlockPos(chunkX * 16 + rand.nextInt(16), rand.nextInt(TOP), chunkZ * 16 + rand.nextInt(16)));
        }
    }
}
