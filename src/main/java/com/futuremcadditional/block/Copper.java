package com.futuremcadditional.block;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Окиснення декоративної міді: 4 стадії + вощені варіанти. Кожна стадія — окремий блок з тими ж властивостями,
 * тож стан переноситься через meta. Базового мідного блоку й злитків тут немає — вони беруться зі збірки
 * (OreDictionary blockCopper / ingotCopper).
 */
public final class Copper {
    /** OreDictionary для воску: стільник Future MC, соти й віск Forestry (див. ModRecipes). */
    public static final String WAX_ORE = "futuremcAdditionalWax";

    /** Наступна стадія окиснення (лише для невощених). */
    public static final Map<Block, Block> NEXT = new HashMap<>();
    /** Попередня стадія (зішкрібання сокирою). */
    public static final Map<Block, Block> PREV = new HashMap<>();
    /** Невощений → вощений. */
    public static final Map<Block, Block> WAX = new HashMap<>();
    /** Вощений → невощений. */
    public static final Map<Block, Block> UNWAX = new HashMap<>();
    /** Стадія (0..3) кожного мідного блоку. */
    public static final Map<Block, Integer> AGE = new HashMap<>();

    private Copper() {
    }

    public static boolean isWax(net.minecraft.item.ItemStack stack) {
        if (stack.isEmpty() || !net.minecraftforge.oredict.OreDictionary.doesOreNameExist(WAX_ORE)) {
            return false;
        }
        int id = net.minecraftforge.oredict.OreDictionary.getOreID(WAX_ORE);
        for (int i : net.minecraftforge.oredict.OreDictionary.getOreIDs(stack)) {
            if (i == id) {
                return true;
            }
        }
        return false;
    }

    /** stages — 4 невощені стадії, waxed — 4 вощені. */
    public static void link(Block[] stages, Block[] waxed) {
        for (int i = 0; i < 4; i++) {
            AGE.put(stages[i], i);
            AGE.put(waxed[i], i);
            WAX.put(stages[i], waxed[i]);
            UNWAX.put(waxed[i], stages[i]);
            if (i < 3) {
                NEXT.put(stages[i], stages[i + 1]);
                stages[i].setTickRandomly(true);
            }
            if (i > 0) {
                PREV.put(stages[i], stages[i - 1]);
            }
        }
    }

    /** Випадковий тік: як у ванілі ~5.7% (для першої стадії ще ×0.75), без підрахунку сусідів. */
    public static void tick(World world, BlockPos pos, IBlockState state, Random rand) {
        Block next = NEXT.get(state.getBlock());
        if (next == null || world.isRemote) {
            return;
        }
        if (state.getBlock() instanceof BlockDoor && state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.UPPER) {
            return; // двері окиснюються по нижній половині (replace змінює обидві), інакше вдвічі швидше
        }
        float chance = 0.05688889F * (AGE.get(state.getBlock()) == 0 ? 0.75F : 1.0F);
        if (rand.nextFloat() < chance) {
            replace(world, pos, state, next);
        }
    }

    /** Замінює блок на інший варіант, зберігаючи стан; двері — обидві половини разом. */
    public static void replace(World world, BlockPos pos, IBlockState state, Block to) {
        Block from = state.getBlock();
        if (from instanceof BlockDoor) {
            BlockPos other = state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.UPPER ? pos.down() : pos.up();
            IBlockState os = world.getBlockState(other);
            if (os.getBlock() == from) {
                world.setBlockState(other, convert(os, to), 2);
            }
        }
        world.setBlockState(pos, convert(state, to), 2);
    }

    @SuppressWarnings("deprecation")
    private static IBlockState convert(IBlockState state, Block to) {
        return to.getStateFromMeta(state.getBlock().getMetaFromState(state));
    }
}
