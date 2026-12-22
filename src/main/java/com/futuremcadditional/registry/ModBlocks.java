package com.futuremcadditional.registry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.AdditionalTab;
import com.futuremcadditional.block.BlockAzalea;
import com.futuremcadditional.block.BlockAzaleaLeaves;
import com.futuremcadditional.block.BlockCeilingHangingSign;
import com.futuremcadditional.block.BlockCoralBlock;
import com.futuremcadditional.block.BlockCoralPlant;
import com.futuremcadditional.block.BlockCoralWallFan;
import com.futuremcadditional.block.BlockChiseledBookshelf;
import com.futuremcadditional.block.BlockHangingSignBase;
import com.futuremcadditional.block.BlockLectern;
import com.futuremcadditional.block.BlockMoss;
import com.futuremcadditional.block.BlockMossCarpet;
import com.futuremcadditional.block.BlockBigDripleaf;
import com.futuremcadditional.block.BlockBigDripleafStem;
import com.futuremcadditional.block.BlockCandle;
import com.futuremcadditional.block.BlockShelfMushroom;
import com.futuremcadditional.block.BlockSmallDripleaf;
import com.futuremcadditional.block.BlockFlowerbed;
import com.futuremcadditional.block.BlockHangingRoots;
import com.futuremcadditional.block.BlockLeafLitter;
import com.futuremcadditional.block.BlockModPlant;
import com.futuremcadditional.block.BlockMud;
import com.futuremcadditional.block.BlockPaleHangingMoss;
import com.futuremcadditional.block.BlockWildflowers;
import com.futuremcadditional.block.BlockCandleCake;
import com.futuremcadditional.block.BlockPointedDripstone;
import com.futuremcadditional.block.BlockSeaPickle;
import com.futuremcadditional.block.BlockSeagrass;
import com.futuremcadditional.block.BlockShelf;
import com.futuremcadditional.block.BlockTallSeagrass;
import com.futuremcadditional.block.BlockWallHangingSign;
import com.futuremcadditional.block.ModBlock;
import com.futuremcadditional.block.ModButton;
import com.futuremcadditional.block.ModDoor;
import com.futuremcadditional.block.ModFence;
import com.futuremcadditional.block.ModFenceGate;
import com.futuremcadditional.block.ModPillar;
import com.futuremcadditional.block.ModPressurePlate;
import com.futuremcadditional.block.ModSlab;
import com.futuremcadditional.block.ModStairs;
import com.futuremcadditional.block.ModStandingSign;
import com.futuremcadditional.block.ModTrapDoor;
import com.futuremcadditional.block.ModWall;
import com.futuremcadditional.block.ModWallSign;
import com.futuremcadditional.item.ItemCoralFan;
import com.futuremcadditional.item.ItemModSign;
import com.futuremcadditional.item.ItemStackableBlock;
import com.futuremcadditional.item.ItemGlowLichen;
import com.futuremcadditional.block.BlockCopperBulb;
import com.futuremcadditional.block.BlockMangroveRoots;
import com.futuremcadditional.block.BlockModLeaves;
import com.futuremcadditional.block.BlockModLog;
import com.futuremcadditional.block.BlockModSapling;
import com.futuremcadditional.world.ModTrees;
import com.futuremcadditional.block.BlockGlowLichen;
import com.futuremcadditional.block.Copper;
import com.futuremcadditional.block.CopperBlock;
import com.futuremcadditional.block.CopperStairs;
import com.futuremcadditional.block.BlockSimpleFlower;
import com.futuremcadditional.block.BlockTorchflowerCrop;
import com.futuremcadditional.block.BlockCactusFlower;
import com.futuremcadditional.block.BlockFireflyBush;
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemStack;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockStone;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemSlab;

public final class ModBlocks {
    public static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();
    /** Властивості, які не потрапляють у blockstate-файли (для StateMap на клієнті). */
    public static final Map<Block, IProperty<?>[]> IGNORED_PROPERTIES = new LinkedHashMap<>();
    /** Дерев'яні блоки, що горять: блок -> {encouragement, flammability}. */
    public static final Map<Block, int[]> FLAMMABLE = new LinkedHashMap<>();

    public static final String[] WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "bamboo", "cherry", "mangrove", "pale_oak", "poplar", "crimson", "warped" };

    // ================= глибокосланець, туф, кальцит =================
    public static final Block DEEPSLATE = stone(new com.futuremcadditional.block.BlockDeepStone() {
        @Override
        public Item getItemDropped(IBlockState state, Random rand, int fortune) {
            return Item.getItemFromBlock(COBBLED_DEEPSLATE); // без Silk Touch падає бруківка
        }
    }, "deepslate", 3.0F, 6.0F);
    public static final Block COBBLED_DEEPSLATE = stone(new Block(Material.ROCK), "cobbled_deepslate", 3.5F, 6.0F);
    public static final Block POLISHED_DEEPSLATE = stone(new Block(Material.ROCK), "polished_deepslate", 3.5F, 6.0F);
    public static final Block DEEPSLATE_BRICKS = stone(new Block(Material.ROCK), "deepslate_bricks", 3.5F, 6.0F);
    public static final Block CRACKED_DEEPSLATE_BRICKS = stone(new Block(Material.ROCK), "cracked_deepslate_bricks", 3.5F, 6.0F);
    public static final Block DEEPSLATE_TILES = stone(new Block(Material.ROCK), "deepslate_tiles", 3.5F, 6.0F);
    public static final Block CRACKED_DEEPSLATE_TILES = stone(new Block(Material.ROCK), "cracked_deepslate_tiles", 3.5F, 6.0F);
    public static final Block CHISELED_DEEPSLATE = stone(new Block(Material.ROCK), "chiseled_deepslate", 3.5F, 6.0F);
    public static final Block CALCITE = stone(new Block(Material.ROCK), "calcite", 0.75F, 0.75F);
    public static final Block TUFF = stone(new com.futuremcadditional.block.BlockDeepStone(), "tuff", 1.5F, 6.0F);
    public static final Block POLISHED_TUFF = stone(new Block(Material.ROCK), "polished_tuff", 1.5F, 6.0F);
    public static final Block TUFF_BRICKS = stone(new Block(Material.ROCK), "tuff_bricks", 1.5F, 6.0F);
    public static final Block CHISELED_TUFF = stone(new Block(Material.ROCK), "chiseled_tuff", 1.5F, 6.0F);
    public static final Block CHISELED_TUFF_BRICKS = stone(new Block(Material.ROCK), "chiseled_tuff_bricks", 1.5F, 6.0F);

    public static final Block POLISHED_CALCITE = stone(new Block(Material.ROCK), "polished_calcite", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_BRICKS = stone(new Block(Material.ROCK), "polished_calcite_bricks", 0.75F, 0.75F);
    public static final Block CALCITE_PILLAR = stone(new ModPillar(Material.ROCK, MapColor.QUARTZ, SoundType.STONE), "calcite_pillar", 0.75F, 0.75F);

    // ---- сходи ----
    public static final Block COBBLED_DEEPSLATE_STAIRS = stone(new ModStairs(COBBLED_DEEPSLATE.getDefaultState()), "cobbled_deepslate_stairs", 3.5F, 6.0F);
    public static final Block POLISHED_DEEPSLATE_STAIRS = stone(new ModStairs(POLISHED_DEEPSLATE.getDefaultState()), "polished_deepslate_stairs", 3.5F, 6.0F);
    public static final Block DEEPSLATE_BRICKS_STAIRS = stone(new ModStairs(DEEPSLATE_BRICKS.getDefaultState()), "deepslate_bricks_stairs", 3.5F, 6.0F);
    public static final Block DEEPSLATE_TILES_STAIRS = stone(new ModStairs(DEEPSLATE_TILES.getDefaultState()), "deepslate_tiles_stairs", 3.5F, 6.0F);
    public static final Block TUFF_STAIRS = stone(new ModStairs(TUFF.getDefaultState()), "tuff_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_TUFF_STAIRS = stone(new ModStairs(POLISHED_TUFF.getDefaultState()), "polished_tuff_stairs", 1.5F, 6.0F);
    public static final Block TUFF_BRICKS_STAIRS = stone(new ModStairs(TUFF_BRICKS.getDefaultState()), "tuff_bricks_stairs", 1.5F, 6.0F);

    // ---- напівблоки ----
    public static final Block COBBLED_DEEPSLATE_SLAB = stoneSlab("cobbled_deepslate_slab", 3.5F, 6.0F);
    public static final Block POLISHED_DEEPSLATE_SLAB = stoneSlab("polished_deepslate_slab", 3.5F, 6.0F);
    public static final Block DEEPSLATE_BRICKS_SLAB = stoneSlab("deepslate_bricks_slab", 3.5F, 6.0F);
    public static final Block DEEPSLATE_TILES_SLAB = stoneSlab("deepslate_tiles_slab", 3.5F, 6.0F);
    public static final Block TUFF_SLAB = stoneSlab("tuff_slab", 1.5F, 6.0F);
    public static final Block POLISHED_TUFF_SLAB = stoneSlab("polished_tuff_slab", 1.5F, 6.0F);
    public static final Block TUFF_BRICKS_SLAB = stoneSlab("tuff_bricks_slab", 1.5F, 6.0F);

    // ---- мури ----
    public static final Block COBBLED_DEEPSLATE_WALL = stone(new ModWall(COBBLED_DEEPSLATE), "cobbled_deepslate_wall", 3.5F, 6.0F);
    public static final Block POLISHED_DEEPSLATE_WALL = stone(new ModWall(POLISHED_DEEPSLATE), "polished_deepslate_wall", 3.5F, 6.0F);
    public static final Block DEEPSLATE_BRICKS_WALL = stone(new ModWall(DEEPSLATE_BRICKS), "deepslate_bricks_wall", 3.5F, 6.0F);
    public static final Block DEEPSLATE_TILES_WALL = stone(new ModWall(DEEPSLATE_TILES), "deepslate_tiles_wall", 3.5F, 6.0F);
    public static final Block TUFF_WALL = stone(new ModWall(TUFF), "tuff_wall", 1.5F, 6.0F);
    public static final Block POLISHED_TUFF_WALL = stone(new ModWall(POLISHED_TUFF), "polished_tuff_wall", 1.5F, 6.0F);
    public static final Block TUFF_BRICKS_WALL = stone(new ModWall(TUFF_BRICKS), "tuff_bricks_wall", 1.5F, 6.0F);

    // ================= граніт =================
    private static final IBlockState GRANITE = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
    private static final IBlockState POLISHED_GRANITE = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE_SMOOTH);
    public static final Block GRANITE_STAIRS = stone(new ModStairs(GRANITE), "granite_stairs", 1.5F, 6.0F);
    public static final Block GRANITE_SLAB = stoneSlab("granite_slab", 1.5F, 6.0F);
    public static final Block GRANITE_WALL = stone(new ModWall(Blocks.STONE), "granite_wall", 1.5F, 6.0F);
    public static final Block POLISHED_GRANITE_STAIRS = stone(new ModStairs(POLISHED_GRANITE), "polished_granite_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_GRANITE_SLAB = stoneSlab("polished_granite_slab", 1.5F, 6.0F);

    // ================= кальцит: сходи, напівблоки, мури =================
    public static final Block CALCITE_STAIRS = stone(new ModStairs(CALCITE.getDefaultState()), "calcite_stairs", 0.75F, 0.75F);
    public static final Block CALCITE_SLAB = stoneSlab("calcite_slab", 0.75F, 0.75F);
    public static final Block CALCITE_WALL = stone(new ModWall(CALCITE), "calcite_wall", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_STAIRS = stone(new ModStairs(POLISHED_CALCITE.getDefaultState()), "polished_calcite_stairs", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_SLAB = stoneSlab("polished_calcite_slab", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_WALL = stone(new ModWall(POLISHED_CALCITE), "polished_calcite_wall", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_BRICK_STAIRS = stone(new ModStairs(POLISHED_CALCITE_BRICKS.getDefaultState()), "polished_calcite_brick_stairs", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_BRICK_SLAB = stoneSlab("polished_calcite_brick_slab", 0.75F, 0.75F);
    public static final Block POLISHED_CALCITE_BRICK_WALL = stone(new ModWall(POLISHED_CALCITE_BRICKS), "polished_calcite_brick_wall", 0.75F, 0.75F);

    // ================= море =================
    public static final Block SEA_PICKLE = register(new BlockSeaPickle(), "sea_pickle", 0.0F, 0.0F, null, true);
    public static final Block SEAGRASS = register(new BlockSeagrass(), "seagrass", 0.0F, 0.0F, null, true);
    public static final Block TALL_SEAGRASS = register(new BlockTallSeagrass(), "tall_seagrass", 0.0F, 0.0F, null, false);

    // ================= мох =================
    public static final Block MOSS_BLOCK = register(new BlockMoss(false), "moss_block", 0.1F, 0.1F, "shovel", true);
    public static final Block MOSS_CARPET = register(new BlockMossCarpet(false), "moss_carpet", 0.1F, 0.1F, null, true);
    public static final Block PALE_MOSS_BLOCK = register(new BlockMoss(true), "pale_moss_block", 0.1F, 0.1F, "shovel", true);
    public static final Block PALE_MOSS_CARPET = register(new BlockMossCarpet(true), "pale_moss_carpet", 0.1F, 0.1F, null, true);

    // ================= азалія =================
    public static final Block AZALEA_LEAVES = register(new BlockAzaleaLeaves(), "azalea_leaves", 0.2F, 0.2F, null, true);
    public static final Block FLOWERING_AZALEA_LEAVES = register(new BlockAzaleaLeaves(), "flowering_azalea_leaves", 0.2F, 0.2F, null, true);
    public static final Block AZALEA = register(new BlockAzalea(), "azalea", 0.0F, 0.0F, null, true);
    public static final Block FLOWERING_AZALEA = register(new BlockAzalea(), "flowering_azalea", 0.0F, 0.0F, null, true);

    public static final Block COPPER_TORCH = register(new com.futuremcadditional.block.BlockCopperTorch(), "copper_torch", 0.0F, 0.0F, null, true);

    // ================= жаб'ячі ліхтарі, горщик =================
    public static final Block OCHRE_FROGLIGHT = register(new com.futuremcadditional.block.ModPillar(Material.GLASS, MapColor.SAND, SoundType.GLASS),
            "ochre_froglight", 0.3F, 0.3F, null, true).setLightLevel(1.0F);
    public static final Block VERDANT_FROGLIGHT = register(new com.futuremcadditional.block.ModPillar(Material.GLASS, MapColor.GRASS, SoundType.GLASS),
            "verdant_froglight", 0.3F, 0.3F, null, true).setLightLevel(1.0F);
    public static final Block PEARLESCENT_FROGLIGHT = register(new com.futuremcadditional.block.ModPillar(Material.GLASS, MapColor.PINK, SoundType.GLASS),
            "pearlescent_froglight", 0.3F, 0.3F, null, true).setLightLevel(1.0F);
    public static final Block DECORATED_POT = register(new com.futuremcadditional.block.BlockDecoratedPot(), "decorated_pot", 0.0F, 0.0F, null, true);

    // ================= аметист =================
    public static final Block AMETHYST_BLOCK = stone(new com.futuremcadditional.block.BlockAmethyst(),
            "amethyst_block", 1.5F, 1.5F);
    public static final Block BUDDING_AMETHYST = stone(new com.futuremcadditional.block.BlockBuddingAmethyst(), "budding_amethyst", 1.5F, 1.5F);
    public static final Block SMALL_AMETHYST_BUD = stone(new com.futuremcadditional.block.BlockAmethystCluster(3, 4, 1, false),
            "small_amethyst_bud", 1.5F, 1.5F);
    public static final Block MEDIUM_AMETHYST_BUD = stone(new com.futuremcadditional.block.BlockAmethystCluster(4, 3, 2, false),
            "medium_amethyst_bud", 1.5F, 1.5F);
    public static final Block LARGE_AMETHYST_BUD = stone(new com.futuremcadditional.block.BlockAmethystCluster(5, 3, 4, false),
            "large_amethyst_bud", 1.5F, 1.5F);
    public static final Block AMETHYST_CLUSTER = stone(new com.futuremcadditional.block.BlockAmethystCluster(7, 3, 5, true),
            "amethyst_cluster", 1.5F, 1.5F);
    public static final Block TINTED_GLASS = register(new com.futuremcadditional.block.BlockTintedGlass(), "tinted_glass", 0.3F, 0.3F, null, true);
    public static final Item AMETHYST_SHARD = item(new Item(), "amethyst_shard");
    public static final Item SPYGLASS = item(new com.futuremcadditional.item.ItemSpyglass(), "spyglass");
    public static final Item GLOW_INK_SAC = item(new Item(), "glow_ink_sac");
    public static final Item GLOW_ITEM_FRAME = item(new com.futuremcadditional.item.ItemGlowItemFrame(), "glow_item_frame");

    // ================= археологія (1.20) =================
    public static final Block SUSPICIOUS_SAND = register(new com.futuremcadditional.block.BlockSuspicious(Blocks.SAND, "sand",
            net.minecraft.block.material.MapColor.SAND), "suspicious_sand", 0.25F, 0.25F, "shovel", true);
    public static final Block SUSPICIOUS_GRAVEL = register(new com.futuremcadditional.block.BlockSuspicious(Blocks.GRAVEL, "gravel",
            net.minecraft.block.material.MapColor.STONE), "suspicious_gravel", 0.25F, 0.25F, "shovel", true);
    public static final Item BRUSH = item(new com.futuremcadditional.item.ItemBrush(), "brush");
    /** Гончарні черепки (узори для граней горщика). */
    public static final String[] SHERDS = { "angler", "archer", "arms_up", "blade", "brewer", "burn", "danger", "explorer",
            "flow", "friend", "guster", "heart", "heartbreak", "howl", "miner", "mourner", "plenty", "prize", "scrape", "sheaf",
            "shelter", "skull", "snort" };
    public static final Item[] SHERD_ITEMS = sherds();

    private static Item[] sherds() {
        Item[] r = new Item[SHERDS.length];
        for (int i = 0; i < r.length; i++) {
            r[i] = item(new Item(), SHERDS[i] + "_pottery_sherd");
        }
        return r;
    }

    // ================= корали (індекс = CORALS) =================
    public static final String[] CORALS = { "tube", "brain", "bubble", "fire", "horn" };
    private static final MapColor[] CORAL_COLORS = { MapColor.BLUE, MapColor.PINK, MapColor.PURPLE, MapColor.RED, MapColor.YELLOW };
    public static final Block[] CORAL_BLOCKS = new Block[CORALS.length];
    public static final Block[] DEAD_CORAL_BLOCKS = new Block[CORALS.length];
    public static final Block[] CORAL_PLANTS = new Block[CORALS.length];
    public static final Block[] DEAD_CORAL_PLANTS = new Block[CORALS.length];
    public static final Block[] CORAL_FANS = new Block[CORALS.length];
    public static final Block[] DEAD_CORAL_FANS = new Block[CORALS.length];
    public static final Block[] CORAL_WALL_FANS = new Block[CORALS.length];
    public static final Block[] DEAD_CORAL_WALL_FANS = new Block[CORALS.length];

    static {
        ((BlockAzaleaLeaves) AZALEA_LEAVES).setSapling(AZALEA);
        ((BlockAzaleaLeaves) FLOWERING_AZALEA_LEAVES).setSapling(FLOWERING_AZALEA);
        FLAMMABLE.put(AZALEA_LEAVES, new int[] { 30, 60 });
        FLAMMABLE.put(FLOWERING_AZALEA_LEAVES, new int[] { 30, 60 });
        FLAMMABLE.put(AZALEA, new int[] { 30, 60 });
        FLAMMABLE.put(FLOWERING_AZALEA, new int[] { 30, 60 });
        IGNORED_PROPERTIES.put(AZALEA_LEAVES, new IProperty<?>[] { BlockLeaves.CHECK_DECAY, BlockLeaves.DECAYABLE });
        IGNORED_PROPERTIES.put(FLOWERING_AZALEA_LEAVES, new IProperty<?>[] { BlockLeaves.CHECK_DECAY, BlockLeaves.DECAYABLE });

        for (int i = 0; i < CORALS.length; i++) {
            String c = CORALS[i];
            MapColor color = CORAL_COLORS[i];
            BlockCoralBlock deadBlock = stone(new BlockCoralBlock(MapColor.GRAY), "dead_" + c + "_coral_block", 1.5F, 6.0F);
            BlockCoralBlock block = stone(new BlockCoralBlock(color), c + "_coral_block", 1.5F, 6.0F);
            block.setDead(deadBlock);
            CORAL_BLOCKS[i] = block;
            DEAD_CORAL_BLOCKS[i] = deadBlock;

            BlockCoralPlant deadPlant = register(new BlockCoralPlant(MapColor.GRAY, false), "dead_" + c + "_coral", 0.0F, 0.0F, null, true);
            BlockCoralPlant plant = register(new BlockCoralPlant(color, false), c + "_coral", 0.0F, 0.0F, null, true);
            plant.setDead(deadPlant);
            CORAL_PLANTS[i] = plant;
            DEAD_CORAL_PLANTS[i] = deadPlant;

            BlockCoralPlant deadFan = register(new BlockCoralPlant(MapColor.GRAY, true), "dead_" + c + "_coral_fan", 0.0F, 0.0F, null, false);
            BlockCoralPlant fan = register(new BlockCoralPlant(color, true), c + "_coral_fan", 0.0F, 0.0F, null, false);
            BlockCoralWallFan deadWall = register(new BlockCoralWallFan(MapColor.GRAY, deadFan), "dead_" + c + "_coral_wall_fan", 0.0F, 0.0F, null, false);
            BlockCoralWallFan wall = register(new BlockCoralWallFan(color, fan), c + "_coral_wall_fan", 0.0F, 0.0F, null, false);
            fan.setDead(deadFan);
            wall.setDead(deadWall);
            fanItem(fan, wall);
            fanItem(deadFan, deadWall);
            CORAL_FANS[i] = fan;
            DEAD_CORAL_FANS[i] = deadFan;
            CORAL_WALL_FANS[i] = wall;
            DEAD_CORAL_WALL_FANS[i] = deadWall;
            for (Block b : new Block[] { plant, deadPlant, fan, deadFan, wall, deadWall }) {
                IGNORED_PROPERTIES.put(b, new IProperty<?>[] { BlockLiquid.LEVEL });
            }
        }
    }

    // ================= бамбук (сам бамбук — з мода Future MC) =================
    public static final Block BAMBOO_BLOCK = wood(new ModPillar(Material.WOOD, MapColor.YELLOW, SoundType.WOOD), "bamboo_block", 2.0F, 3.0F, 5, 5);
    public static final Block STRIPPED_BAMBOO_BLOCK = wood(new ModPillar(Material.WOOD, MapColor.YELLOW, SoundType.WOOD), "stripped_bamboo_block", 2.0F, 3.0F, 5, 5);
    public static final Block BAMBOO_PLANKS = wood(new ModBlock(Material.WOOD, MapColor.YELLOW, SoundType.WOOD), "bamboo_planks", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_MOSAIC = wood(new ModBlock(Material.WOOD, MapColor.YELLOW, SoundType.WOOD), "bamboo_mosaic", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_STAIRS = wood(new ModStairs(BAMBOO_PLANKS.getDefaultState()), "bamboo_stairs", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_SLAB = woodSlab("bamboo_slab");
    public static final Block BAMBOO_MOSAIC_STAIRS = wood(new ModStairs(BAMBOO_MOSAIC.getDefaultState()), "bamboo_mosaic_stairs", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_MOSAIC_SLAB = woodSlab("bamboo_mosaic_slab");
    public static final Block BAMBOO_FENCE = wood(new ModFence(MapColor.YELLOW), "bamboo_fence", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_FENCE_GATE = wood(new ModFenceGate(), "bamboo_fence_gate", 2.0F, 3.0F, 5, 20);
    public static final Block BAMBOO_DOOR = door("bamboo_door");
    public static final Block BAMBOO_TRAPDOOR = wood(new ModTrapDoor(), "bamboo_trapdoor", 3.0F, 3.0F, 0, 0);

    // ================= таблички, кнопки, натискні плити, полиці (індекс = WOODS) =================
    public static final Block[] SIGNS = new Block[WOODS.length];
    public static final Block[] WALL_SIGNS = new Block[WOODS.length];
    public static final Block[] HANGING_SIGNS = new Block[WOODS.length];
    public static final Block[] WALL_HANGING_SIGNS = new Block[WOODS.length];
    /** null для дуба (є у грі) й незерських порід (є у Future MC); таблички незерських порід — теж null. */
    public static final Block[] BUTTONS = new Block[WOODS.length];
    public static final Block[] PRESSURE_PLATES = new Block[WOODS.length];
    public static final Block[] SHELVES = new Block[WOODS.length];
    public static final Item[] SIGN_ITEMS = new Item[WOODS.length];
    public static final Item[] HANGING_SIGN_ITEMS = new Item[WOODS.length];

    static {
        for (int i = 0; i < WOODS.length; i++) {
            String w = WOODS[i];
            boolean nether = "crimson".equals(w) || "warped".equals(w); // решту з цих порід уже має Future MC
            if (!nether) {
                ModStandingSign sign = register(new ModStandingSign(), w + "_sign", 1.0F, 1.0F, "axe", false);
                ModWallSign wallSign = register(new ModWallSign(), w + "_wall_sign", 1.0F, 1.0F, "axe", false);
                ItemModSign signItem = item(new ItemModSign(sign, wallSign, false), w + "_sign");
                sign.setItem(signItem);
                wallSign.setItem(signItem);
                SIGNS[i] = sign;
                SIGN_ITEMS[i] = signItem;
                WALL_SIGNS[i] = wallSign;
            }

            BlockHangingSignBase hanging = register(new BlockCeilingHangingSign(), w + "_hanging_sign", 1.0F, 1.0F, "axe", false);
            BlockHangingSignBase wallHanging = register(new BlockWallHangingSign(), w + "_wall_hanging_sign", 1.0F, 1.0F, "axe", false);
            ItemModSign hangingItem = item(new ItemModSign(hanging, wallHanging, true), w + "_hanging_sign");
            hanging.setItem(hangingItem);
            wallHanging.setItem(hangingItem);
            HANGING_SIGNS[i] = hanging;
            HANGING_SIGN_ITEMS[i] = hangingItem;
            WALL_HANGING_SIGNS[i] = wallHanging;

            if (!"oak".equals(w) && !nether) {
                BUTTONS[i] = register(new ModButton(), w + "_button", 0.5F, 0.5F, "axe", true);
                PRESSURE_PLATES[i] = register(new ModPressurePlate(), w + "_pressure_plate", 0.5F, 0.5F, "axe", true);
            }
            SHELVES[i] = wood(new BlockShelf(), w + "_shelf", 2.0F, 3.0F, nether ? 0 : 30, 20);
        }
        IGNORED_PROPERTIES.put(SEAGRASS, new IProperty<?>[] { BlockLiquid.LEVEL });
        IGNORED_PROPERTIES.put(TALL_SEAGRASS, new IProperty<?>[] { BlockLiquid.LEVEL });
        IGNORED_PROPERTIES.put(SEA_PICKLE, new IProperty<?>[] { BlockLiquid.LEVEL });
        IGNORED_PROPERTIES.put(BAMBOO_DOOR, new IProperty<?>[] { BlockDoor.POWERED });
        IGNORED_PROPERTIES.put(BAMBOO_FENCE_GATE, new IProperty<?>[] { BlockFenceGate.POWERED });
    }

    // ================= свічки й торти зі свічкою (0 — звичайна, далі кольори в порядку барвників) =================
    public static final String[] CANDLE_COLORS = { "", "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black" };
    public static final Block[] CANDLES = new Block[CANDLE_COLORS.length];
    public static final Block[] CANDLE_CAKES = new Block[CANDLE_COLORS.length];

    static {
        for (int i = 0; i < CANDLE_COLORS.length; i++) {
            String name = CANDLE_COLORS[i].isEmpty() ? "candle" : CANDLE_COLORS[i] + "_candle";
            BlockCandle candle = register(new BlockCandle(), name, 0.1F, 0.1F, null, true);
            BlockCandleCake cake = register(new BlockCandleCake(candle), name + "_cake", 0.5F, 0.5F, null, false);
            candle.setCake(cake);
            CANDLES[i] = candle;
            CANDLE_CAKES[i] = cake;
        }
    }

    // ================= крапельний камінь =================
    public static final Block DRIPSTONE_BLOCK = stone(new ModBlock(Material.ROCK, MapColor.BROWN_STAINED_HARDENED_CLAY, SoundType.STONE),
            "dripstone_block", 1.5F, 1.0F);
    public static final Block POINTED_DRIPSTONE = stone(new BlockPointedDripstone(), "pointed_dripstone", 1.5F, 3.0F);

    static {
        IGNORED_PROPERTIES.put(POINTED_DRIPSTONE, new IProperty<?>[] { BlockLiquid.LEVEL });
    }

    // ================= сірка й кіновар (26.x) =================
    public static final Block SULFUR = stone(new com.futuremcadditional.block.BlockDeepStone(MapColor.YELLOW), "sulfur", 1.5F, 6.0F);
    public static final Block POLISHED_SULFUR = stone(new ModBlock(Material.ROCK, MapColor.YELLOW, SoundType.STONE), "polished_sulfur", 1.5F, 6.0F);
    public static final Block SULFUR_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.YELLOW, SoundType.STONE), "sulfur_bricks", 1.5F, 6.0F);
    public static final Block CHISELED_SULFUR = stone(new ModBlock(Material.ROCK, MapColor.YELLOW, SoundType.STONE), "chiseled_sulfur", 1.5F, 6.0F);
    public static final Block SULFUR_STAIRS = stone(new ModStairs(SULFUR.getDefaultState()), "sulfur_stairs", 1.5F, 6.0F);
    public static final Block SULFUR_SLAB = stoneSlab("sulfur_slab", 1.5F, 6.0F);
    public static final Block SULFUR_WALL = stone(new ModWall(SULFUR), "sulfur_wall", 1.5F, 6.0F);
    public static final Block POLISHED_SULFUR_STAIRS = stone(new ModStairs(POLISHED_SULFUR.getDefaultState()), "polished_sulfur_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_SULFUR_SLAB = stoneSlab("polished_sulfur_slab", 1.5F, 6.0F);
    public static final Block POLISHED_SULFUR_WALL = stone(new ModWall(POLISHED_SULFUR), "polished_sulfur_wall", 1.5F, 6.0F);
    public static final Block SULFUR_BRICK_STAIRS = stone(new ModStairs(SULFUR_BRICKS.getDefaultState()), "sulfur_brick_stairs", 1.5F, 6.0F);
    public static final Block SULFUR_BRICK_SLAB = stoneSlab("sulfur_brick_slab", 1.5F, 6.0F);
    public static final Block SULFUR_BRICK_WALL = stone(new ModWall(SULFUR_BRICKS), "sulfur_brick_wall", 1.5F, 6.0F);
    public static final Block CINNABAR = stone(new com.futuremcadditional.block.BlockDeepStone(MapColor.RED), "cinnabar", 1.5F, 6.0F);
    public static final Block POLISHED_CINNABAR = stone(new ModBlock(Material.ROCK, MapColor.RED, SoundType.STONE), "polished_cinnabar", 1.5F, 6.0F);
    public static final Block CINNABAR_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.RED, SoundType.STONE), "cinnabar_bricks", 1.5F, 6.0F);
    public static final Block CHISELED_CINNABAR = stone(new ModBlock(Material.ROCK, MapColor.RED, SoundType.STONE), "chiseled_cinnabar", 1.5F, 6.0F);
    public static final Block CINNABAR_STAIRS = stone(new ModStairs(CINNABAR.getDefaultState()), "cinnabar_stairs", 1.5F, 6.0F);
    public static final Block CINNABAR_SLAB = stoneSlab("cinnabar_slab", 1.5F, 6.0F);
    public static final Block CINNABAR_WALL = stone(new ModWall(CINNABAR), "cinnabar_wall", 1.5F, 6.0F);
    public static final Block POLISHED_CINNABAR_STAIRS = stone(new ModStairs(POLISHED_CINNABAR.getDefaultState()), "polished_cinnabar_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_CINNABAR_SLAB = stoneSlab("polished_cinnabar_slab", 1.5F, 6.0F);
    public static final Block POLISHED_CINNABAR_WALL = stone(new ModWall(POLISHED_CINNABAR), "polished_cinnabar_wall", 1.5F, 6.0F);
    public static final Block CINNABAR_BRICK_STAIRS = stone(new ModStairs(CINNABAR_BRICKS.getDefaultState()), "cinnabar_brick_stairs", 1.5F, 6.0F);
    public static final Block CINNABAR_BRICK_SLAB = stoneSlab("cinnabar_brick_slab", 1.5F, 6.0F);
    public static final Block CINNABAR_BRICK_WALL = stone(new ModWall(CINNABAR_BRICKS), "cinnabar_brick_wall", 1.5F, 6.0F);
    public static final Block POTENT_SULFUR = stone(new com.futuremcadditional.block.BlockPotentSulfur(), "potent_sulfur", 1.5F, 6.0F);
    public static final Block SULFUR_SPIKE = stone(new com.futuremcadditional.block.BlockSulfurSpike(), "sulfur_spike", 1.5F, 3.0F);

    static {
        IGNORED_PROPERTIES.put(SULFUR_SPIKE, new IProperty<?>[] { BlockLiquid.LEVEL });
        IGNORED_PROPERTIES.put(POTENT_SULFUR, new IProperty<?>[] { com.futuremcadditional.block.BlockPotentSulfur.STATE });
    }

    // ================= багно =================
    public static final Block MUD = register(new BlockMud(), "mud", 0.5F, 0.5F, "shovel", true);
    public static final Block PACKED_MUD = register(new ModBlock(Material.GROUND, MapColor.DIRT, SoundType.GROUND),
            "packed_mud", 1.0F, 3.0F, "pickaxe", true);
    public static final Block MUD_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.SILVER_STAINED_HARDENED_CLAY, SoundType.STONE),
            "mud_bricks", 1.5F, 3.0F);
    public static final Block MUD_BRICK_STAIRS = stone(new ModStairs(MUD_BRICKS.getDefaultState()), "mud_brick_stairs", 1.5F, 3.0F);
    public static final Block MUD_BRICK_SLAB = stoneSlab("mud_brick_slab", 1.5F, 3.0F);
    public static final Block MUD_BRICK_WALL = stone(new ModWall(MUD_BRICKS), "mud_brick_wall", 1.5F, 3.0F);

    // ================= сніжна цегла (26.x): міцність 0.6, лише лопатою =================
    public static final Block SNOW_BRICKS = register(new ModBlock(Material.CRAFTED_SNOW, MapColor.SNOW, SoundType.SNOW),
            "snow_bricks", 0.6F, 0.6F, "shovel", true);
    public static final Block SNOW_BRICK_STAIRS = register(new ModStairs(SNOW_BRICKS.getDefaultState()), "snow_brick_stairs", 0.6F, 0.6F, "shovel", true);
    public static final Block SNOW_BRICK_SLAB = slab("snow_brick_slab", 0.6F, 0.6F, Material.CRAFTED_SNOW, SoundType.SNOW, "shovel");
    public static final Block SNOW_BRICK_WALL = register(new ModWall(SNOW_BRICKS), "snow_brick_wall", 0.6F, 0.6F, "shovel", true);

    // ================= сходи й плити з вовни та бетону (26.x; індекс = COLORS = метадані вовни) =================
    public static final String[] COLORS = { "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black" };
    public static final Block[] WOOL_STAIRS = new Block[COLORS.length];
    public static final Block[] WOOL_SLABS = new Block[COLORS.length];
    public static final Block[] CONCRETE_STAIRS = new Block[COLORS.length];
    public static final Block[] CONCRETE_SLABS = new Block[COLORS.length];

    static {
        for (int i = 0; i < COLORS.length; i++) {
            net.minecraft.item.EnumDyeColor dye = net.minecraft.item.EnumDyeColor.byMetadata(i);
            MapColor color = MapColor.getBlockColor(dye);
            String c = COLORS[i];
            WOOL_STAIRS[i] = register(new ModStairs(Blocks.WOOL.getStateFromMeta(i)), c + "_wool_stairs", 0.8F, 0.8F, null, true);
            WOOL_SLABS[i] = slab(c + "_wool_slab", 0.8F, 0.8F, Material.CLOTH, color, SoundType.CLOTH, null);
            Block doubleSlab = BLOCKS.get(BLOCKS.size() - 1);
            for (Block b : new Block[] { WOOL_STAIRS[i], WOOL_SLABS[i], doubleSlab }) {
                FLAMMABLE.put(b, new int[] { 30, 60 }); // як вовна
            }
            CONCRETE_STAIRS[i] = stone(new ModStairs(Blocks.CONCRETE.getStateFromMeta(i)), c + "_concrete_stairs", 1.8F, 1.8F);
            CONCRETE_SLABS[i] = slab(c + "_concrete_slab", 1.8F, 1.8F, Material.ROCK, color, SoundType.STONE, "pickaxe");
        }
    }

    // ================= варіації ванільних блоків, яких немає ні в 1.12, ні у Future MC =================
    public static final Block STONE_STAIRS = stone(new ModStairs(Blocks.STONE.getDefaultState()), "stone_stairs", 1.5F, 6.0F);
    public static final Block DIORITE_STAIRS = stone(new ModStairs(Blocks.STONE.getStateFromMeta(3)), "diorite_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_DIORITE_STAIRS = stone(new ModStairs(Blocks.STONE.getStateFromMeta(4)), "polished_diorite_stairs", 1.5F, 6.0F);
    public static final Block ANDESITE_STAIRS = stone(new ModStairs(Blocks.STONE.getStateFromMeta(5)), "andesite_stairs", 1.5F, 6.0F);
    public static final Block POLISHED_ANDESITE_STAIRS = stone(new ModStairs(Blocks.STONE.getStateFromMeta(6)), "polished_andesite_stairs", 1.5F, 6.0F);
    public static final Block MOSSY_COBBLESTONE_STAIRS = stone(new ModStairs(Blocks.MOSSY_COBBLESTONE.getDefaultState()), "mossy_cobblestone_stairs", 2.0F, 6.0F);
    public static final Block MOSSY_STONE_BRICK_STAIRS = stone(new ModStairs(Blocks.STONEBRICK.getStateFromMeta(1)), "mossy_stone_brick_stairs", 1.5F, 6.0F);
    public static final Block PRISMARINE_STAIRS = stone(new ModStairs(Blocks.PRISMARINE.getStateFromMeta(0)), "prismarine_stairs", 1.5F, 6.0F);
    public static final Block PRISMARINE_BRICK_STAIRS = stone(new ModStairs(Blocks.PRISMARINE.getStateFromMeta(1)), "prismarine_brick_stairs", 1.5F, 6.0F);
    public static final Block DARK_PRISMARINE_STAIRS = stone(new ModStairs(Blocks.PRISMARINE.getStateFromMeta(2)), "dark_prismarine_stairs", 1.5F, 6.0F);
    public static final Block END_STONE_BRICK_STAIRS = stone(new ModStairs(Blocks.END_BRICKS.getDefaultState()), "end_stone_brick_stairs", 3.0F, 9.0F);
    public static final Block END_STONE_BRICK_SLAB = slab("end_stone_brick_slab", 3.0F, 9.0F, Material.ROCK, MapColor.SAND, SoundType.STONE, "pickaxe");
    public static final Block RED_NETHER_BRICK_STAIRS = stone(new ModStairs(Blocks.RED_NETHER_BRICK.getDefaultState()), "red_nether_brick_stairs", 2.0F, 6.0F);
    public static final Block RED_NETHER_BRICK_SLAB = slab("red_nether_brick_slab", 2.0F, 6.0F, Material.ROCK, MapColor.NETHERRACK, SoundType.STONE, "pickaxe");
    public static final Block SMOOTH_QUARTZ_STAIRS = stone(new ModStairs(Blocks.QUARTZ_BLOCK.getDefaultState()), "smooth_quartz_stairs", 2.0F, 6.0F);
    public static final Block SMOOTH_QUARTZ_SLAB = slab("smooth_quartz_slab", 2.0F, 6.0F, Material.ROCK, MapColor.QUARTZ, SoundType.STONE, "pickaxe");
    public static final Block SMOOTH_SANDSTONE_STAIRS = stone(new ModStairs(Blocks.SANDSTONE.getDefaultState()), "smooth_sandstone_stairs", 2.0F, 6.0F);
    public static final Block SMOOTH_RED_SANDSTONE_STAIRS = stone(new ModStairs(Blocks.RED_SANDSTONE.getDefaultState()), "smooth_red_sandstone_stairs", 2.0F, 6.0F);
    public static final Block CUT_SANDSTONE_SLAB = slab("cut_sandstone_slab", 2.0F, 6.0F, Material.ROCK, MapColor.SAND, SoundType.STONE, "pickaxe");
    public static final Block CUT_RED_SANDSTONE_SLAB = slab("cut_red_sandstone_slab", 2.0F, 6.0F, Material.ROCK, MapColor.ADOBE, SoundType.STONE, "pickaxe");
    public static final Block CRACKED_NETHER_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.NETHERRACK, SoundType.STONE), "cracked_nether_bricks", 2.0F, 6.0F);
    public static final Block CHISELED_NETHER_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.NETHERRACK, SoundType.STONE), "chiseled_nether_bricks", 2.0F, 6.0F);
    public static final Block QUARTZ_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.QUARTZ, SoundType.STONE), "quartz_bricks", 0.8F, 0.8F);
    public static final Block SMOOTH_BASALT = stone(new ModBlock(Material.ROCK, MapColor.BLACK, SoundType.STONE), "smooth_basalt", 1.25F, 4.2F);
    // цегла з твердого льоду (26.x): не тане й не слизька
    public static final Block PACKED_ICE_BRICKS = stone(new ModBlock(Material.PACKED_ICE, MapColor.ICE, SoundType.GLASS), "packed_ice_bricks", 0.5F, 0.5F);
    public static final Block PACKED_ICE_BRICK_STAIRS = stone(new ModStairs(PACKED_ICE_BRICKS.getDefaultState()), "packed_ice_brick_stairs", 0.5F, 0.5F);
    public static final Block PACKED_ICE_BRICK_SLAB = slab("packed_ice_brick_slab", 0.5F, 0.5F, Material.PACKED_ICE, MapColor.ICE, SoundType.GLASS, "pickaxe");
    public static final Block PACKED_ICE_BRICK_WALL = stone(new ModWall(PACKED_ICE_BRICKS), "packed_ice_brick_wall", 0.5F, 0.5F);
    public static final Block CHISELED_PACKED_ICE = stone(new ModBlock(Material.PACKED_ICE, MapColor.ICE, SoundType.GLASS), "chiseled_packed_ice", 0.5F, 0.5F);

    // ================= солом'яне ліжко (26.x) =================
    public static final Block STRAW_BED = register(new com.futuremcadditional.block.BlockStrawBed(), "straw_bed", 0.2F, 0.2F, null, false);
    public static final Item STRAW_BED_ITEM = item(new com.futuremcadditional.item.ItemStrawBed(), "straw_bed");

    static {
        IGNORED_PROPERTIES.put(STRAW_BED, new IProperty<?>[] { net.minecraft.block.BlockBed.OCCUPIED });
        FLAMMABLE.put(STRAW_BED, new int[] { 60, 20 }); // як сніп сіна
    }

    // ================= рослини 1.17-1.21 =================
    public static final Block SHORT_DRY_GRASS = plant(new BlockModPlant(BlockCandle.box(2, 0, 2, 14, 10, 14), true, true), "short_dry_grass");
    public static final Block TALL_DRY_GRASS = plant(new BlockModPlant(BlockCandle.box(1, 0, 1, 15, 16, 15), true, true), "tall_dry_grass");
    public static final Block BUSH = plant(new BlockModPlant(BlockCandle.box(2, 0, 2, 14, 13, 14), false, false), "bush");
    public static final Block RED_SHRUB = plant(new BlockModPlant(BlockCandle.box(2, 0, 2, 14, 13, 14), false, false) {
        @Override
        public Item getItemDropped(IBlockState state, java.util.Random rand, int fortune) {
            return Item.getItemFromBlock(this); // на відміну від куща, випадає й без ножиць
        }
    }, "red_shrub");
    public static final Block WILDFLOWERS = plant(new BlockWildflowers(), "wildflowers");
    public static final Block PINK_PETALS = plant(new BlockWildflowers(), "pink_petals");
    public static final Block LEAF_LITTER = plant(new BlockLeafLitter(), "leaf_litter");
    public static final Block PALE_HANGING_MOSS = plant(new BlockPaleHangingMoss(), "pale_hanging_moss");
    public static final Block HANGING_ROOTS = plant(new BlockHangingRoots(), "hanging_roots");

    // ================= краплелисти =================
    public static final Block BIG_DRIPLEAF = plant(new BlockBigDripleaf(false), "big_dripleaf");
    /** Той самий листок у воді (без предмета: у метаданих немає місця для "у воді"). */
    public static final Block BIG_DRIPLEAF_WATERLOGGED = register(new BlockBigDripleaf(true), "big_dripleaf_waterlogged", 0.1F, 0.1F, null, false);
    public static final Block BIG_DRIPLEAF_STEM = register(new BlockBigDripleafStem(), "big_dripleaf_stem", 0.1F, 0.1F, null, false);
    public static final Block SMALL_DRIPLEAF = plant(new BlockSmallDripleaf(), "small_dripleaf");
    public static final Block SHELF_MUSHROOM = register(new BlockShelfMushroom(), "shelf_mushroom", 0.2F, 0.2F, "axe", true);
    public static final Block GLOW_LICHEN = plant(new BlockGlowLichen(), "glow_lichen");
    public static final Block TORCHFLOWER = plant(new BlockSimpleFlower(BlockCandle.box(5, 0, 5, 11, 10, 11)), "torchflower");
    public static final Block TORCHFLOWER_CROP = register(new BlockTorchflowerCrop(), "torchflower_crop", 0.0F, 0.0F, null, false);
    public static final Item TORCHFLOWER_SEEDS = item(new ItemSeeds(TORCHFLOWER_CROP, Blocks.FARMLAND), "torchflower_seeds");
    public static final Block CACTUS_FLOWER = plant(new BlockCactusFlower(), "cactus_flower");
    public static final Block FIREFLY_BUSH = plant(new BlockFireflyBush(), "firefly_bush");
    public static final Block CAVE_VINES = register(new com.futuremcadditional.block.BlockCaveVines(), "cave_vines", 0.0F, 0.0F, null, false);
    public static final Item GLOW_BERRIES = item(new com.futuremcadditional.item.ItemGlowBerries(
            (com.futuremcadditional.block.BlockCaveVines) CAVE_VINES), "glow_berries");

    static {
        FLAMMABLE.put(CAVE_VINES, new int[] { 15, 60 });
    }

    // ================= спорова квітка, вкорінена земля, очоцвіт, ламінарія, глечикова рослина =================
    public static final Block SPORE_BLOSSOM = plant(new com.futuremcadditional.block.BlockSporeBlossom(), "spore_blossom");
    public static final Block ROOTED_DIRT = register(new com.futuremcadditional.block.BlockRootedDirt(), "rooted_dirt", 0.5F, 0.5F, "shovel", true);
    public static final Block OPEN_EYEBLOSSOM = plant(new com.futuremcadditional.block.BlockEyeblossom(true), "open_eyeblossom");
    public static final Block CLOSED_EYEBLOSSOM = plant(new com.futuremcadditional.block.BlockEyeblossom(false), "closed_eyeblossom");
    public static final Block KELP = register(new com.futuremcadditional.block.BlockKelp(), "kelp", 0.0F, 0.0F, null, true);
    public static final Item DRIED_KELP = item(new net.minecraft.item.ItemFood(1, 0.3F, false) {
        @Override
        public int getMaxItemUseDuration(ItemStack stack) {
            return 16; // їсться вдвічі швидше, як у ванілі
        }
    }, "dried_kelp");
    public static final Block DRIED_KELP_BLOCK = register(new ModBlock(Material.GRASS, MapColor.GREEN, SoundType.PLANT),
            "dried_kelp_block", 0.5F, 2.5F, "hoe", true);
    public static final Block PITCHER_PLANT = plant(new com.futuremcadditional.block.BlockTallFlower(), "pitcher_plant");
    public static final Block PITCHER_CROP = register(new com.futuremcadditional.block.BlockPitcherCrop(), "pitcher_crop", 0.0F, 0.0F, null, false);
    public static final Item PITCHER_POD = item(new ItemSeeds(PITCHER_CROP, Blocks.FARMLAND), "pitcher_pod");

    static {
        IGNORED_PROPERTIES.put(KELP, new IProperty<?>[] { BlockLiquid.LEVEL, com.futuremcadditional.block.BlockKelp.GROWN });
        FLAMMABLE.put(DRIED_KELP_BLOCK, new int[] { 30, 60 });
    }

    // ================= смола =================
    public static final Block RESIN_CLUMP = register(new BlockGlowLichen(MapColor.ADOBE, SoundType.SLIME, 0, false, false),
            "resin_clump", 0.0F, 0.0F, null, true);
    public static final Block RESIN_BLOCK = register(new ModBlock(Material.CLAY, MapColor.ADOBE, SoundType.SLIME),
            "resin_block", 0.0F, 0.0F, null, true);
    public static final Block CREAKING_HEART = register(new com.futuremcadditional.block.BlockCreakingHeart(),
            "creaking_heart", 10.0F, 10.0F, "axe", true);
    public static final Item RESIN_BRICK = item(new Item(), "resin_brick");
    public static final Block RESIN_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.ADOBE, SoundType.STONE),
            "resin_bricks", 1.5F, 6.0F);
    public static final Block RESIN_BRICK_STAIRS = stone(new ModStairs(RESIN_BRICKS.getDefaultState()), "resin_brick_stairs", 1.5F, 6.0F);
    public static final Block RESIN_BRICK_SLAB = stoneSlab("resin_brick_slab", 1.5F, 6.0F);
    public static final Block RESIN_BRICK_WALL = stone(new ModWall(RESIN_BRICKS), "resin_brick_wall", 1.5F, 6.0F);
    public static final Block CHISELED_RESIN_BRICKS = stone(new ModBlock(Material.ROCK, MapColor.ADOBE, SoundType.STONE),
            "chiseled_resin_bricks", 1.5F, 6.0F);

    static {
        IGNORED_PROPERTIES.put(RESIN_CLUMP, new IProperty<?>[] { BlockLiquid.LEVEL });
    }

    // ================= мідь (лише декоративна; база — мідь зі збірки через OreDictionary) =================
    // індекс у масивах: waxed * 4 + стадія (0 звичайна, 1 exposed, 2 weathered, 3 oxidized)
    public static final String[] COPPER_STAGES = { "", "exposed_", "weathered_", "oxidized_" };
    private static final MapColor[] COPPER_COLORS = { MapColor.ADOBE, MapColor.SILVER, MapColor.CYAN, MapColor.DIAMOND };
    private static final int[] BULB_LIGHT = { 15, 12, 8, 4 };
    public static final Block[] CUT_COPPER = new Block[8];
    public static final Block[] CUT_COPPER_STAIRS = new Block[8];
    public static final Block[] CUT_COPPER_SLAB = new Block[8];
    public static final Block[] CUT_COPPER_DOUBLE_SLAB = new Block[8];
    public static final Block[] CHISELED_COPPER = new Block[8];
    public static final Block[] COPPER_GRATE = new Block[8];
    public static final Block[] COPPER_BULB = new Block[8];
    public static final Block[] COPPER_DOOR = new Block[8];
    public static final Block[] COPPER_TRAPDOOR = new Block[8];
    public static final Block[] COPPER_CHAIN = new Block[8];
    public static final Block[] COPPER_LANTERN = new Block[8];
    public static final Block[] COPPER_BARS = new Block[8];
    public static final Block[] LIGHTNING_ROD = new Block[8];

    static {
        for (int w = 0; w < 2; w++) {
            for (int st = 0; st < 4; st++) {
                int i = w * 4 + st;
                String p = (w == 1 ? "waxed_" : "") + COPPER_STAGES[st];
                MapColor c = COPPER_COLORS[st];
                CUT_COPPER[i] = stone(new CopperBlock(c, false), p + "cut_copper", 3.0F, 6.0F);
                CUT_COPPER_STAIRS[i] = stone(new CopperStairs(CUT_COPPER[i].getDefaultState()), p + "cut_copper_stairs", 3.0F, 6.0F);
                CUT_COPPER_SLAB[i] = slab(p + "cut_copper_slab", 3.0F, 6.0F, Material.IRON, SoundType.METAL, "pickaxe");
                CUT_COPPER_DOUBLE_SLAB[i] = BLOCKS.get(BLOCKS.size() - 1);
                CHISELED_COPPER[i] = stone(new CopperBlock(c, false), p + "chiseled_copper", 3.0F, 6.0F);
                COPPER_GRATE[i] = stone(new CopperBlock(c, true), p + "copper_grate", 3.0F, 6.0F);
                COPPER_BULB[i] = stone(new BlockCopperBulb(c, BULB_LIGHT[st]), p + "copper_bulb", 3.0F, 6.0F);
                COPPER_CHAIN[i] = stone(new com.futuremcadditional.block.BlockCopperChain(c), p + "copper_chain", 5.0F, 6.0F);
                COPPER_LANTERN[i] = stone(new com.futuremcadditional.block.BlockCopperLantern(c), p + "copper_lantern", 3.5F, 3.5F);
                COPPER_BARS[i] = stone(new com.futuremcadditional.block.BlockCopperBars(), p + "copper_bars", 5.0F, 6.0F);
                LIGHTNING_ROD[i] = stone(new com.futuremcadditional.block.BlockLightningRod(c), p + "lightning_rod", 3.0F, 6.0F);
                ModDoor door = register(new ModDoor(Material.ROCK, SoundType.METAL), p + "copper_door", 3.0F, 6.0F, "pickaxe", false);
                door.setItem(item(new ItemDoor(door), p + "copper_door"));
                COPPER_DOOR[i] = door;
                COPPER_TRAPDOOR[i] = stone(new ModTrapDoor(Material.ROCK, SoundType.METAL), p + "copper_trapdoor", 3.0F, 6.0F);
                IGNORED_PROPERTIES.put(door, new IProperty<?>[] { BlockDoor.POWERED });
            }
        }
        for (Block[] set : new Block[][] { CUT_COPPER, CUT_COPPER_STAIRS, CUT_COPPER_SLAB, CUT_COPPER_DOUBLE_SLAB,
                CHISELED_COPPER, COPPER_GRATE, COPPER_BULB, COPPER_DOOR, COPPER_TRAPDOOR, COPPER_CHAIN, COPPER_LANTERN, COPPER_BARS,
                LIGHTNING_ROD }) {
            Copper.link(new Block[] { set[0], set[1], set[2], set[3] }, new Block[] { set[4], set[5], set[6], set[7] });
        }
    }

    // ================= нові породи: вишня, мангр, блідий дуб (індекс = TREES) =================
    public static final String[] TREES = { "cherry", "mangrove", "pale_oak", "poplar" };
    public static final String[] TREE_SAPLING_NAMES = { "cherry_sapling", "mangrove_propagule", "pale_oak_sapling", "poplar_sapling" };
    /** Назви листя (у тополі — жовте; ще є помаранчеве й червоне, див. POPLAR_LEAVES). */
    public static final String[] TREE_LEAF_NAMES = { "cherry_leaves", "mangrove_leaves", "pale_oak_leaves", "yellow_poplar_leaves" };
    /** Жовте, помаранчеве, червоне листя тополі. */
    public static final Block[] POPLAR_LEAVES = new Block[3];
    private static final MapColor[] TREE_PLANK_COLORS = { MapColor.WHITE_STAINED_HARDENED_CLAY, MapColor.RED, MapColor.QUARTZ, MapColor.SAND };
    private static final MapColor[] TREE_BARK_COLORS = { MapColor.GRAY_STAINED_HARDENED_CLAY, MapColor.BROWN, MapColor.STONE, MapColor.SILVER };
    public static final Block[] TREE_LOGS = new Block[TREES.length];
    public static final Block[] STRIPPED_TREE_LOGS = new Block[TREES.length];
    public static final Block[] TREE_WOODS = new Block[TREES.length];
    public static final Block[] STRIPPED_TREE_WOODS = new Block[TREES.length];
    public static final Block[] TREE_PLANKS = new Block[TREES.length];
    public static final Block[] TREE_STAIRS = new Block[TREES.length];
    public static final Block[] TREE_SLABS = new Block[TREES.length];
    public static final Block[] TREE_FENCES = new Block[TREES.length];
    public static final Block[] TREE_FENCE_GATES = new Block[TREES.length];
    public static final Block[] TREE_DOORS = new Block[TREES.length];
    public static final Block[] TREE_TRAPDOORS = new Block[TREES.length];
    public static final Block[] TREE_LEAVES = new Block[TREES.length];
    public static final Block[] TREE_SAPLINGS = new Block[TREES.length];
    /** Колода/деревина -> обтесана (сокира). */
    public static final Map<Block, Block> STRIPPED = new HashMap<>();
    public static final Block MANGROVE_ROOTS;
    public static final Block MUDDY_MANGROVE_ROOTS;

    static {
        String[] particles = { "cherry", null, "pale_oak", "yellow_poplar" };
        int[] chance = { 10, 1, 40, 30 };
        ModTrees.Type[] types = { ModTrees.Type.CHERRY, ModTrees.Type.MANGROVE, ModTrees.Type.PALE_OAK, ModTrees.Type.POPLAR };
        for (int i = 0; i < TREES.length; i++) {
            String w = TREES[i];
            MapColor bark = TREE_BARK_COLORS[i], plank = TREE_PLANK_COLORS[i];
            TREE_LOGS[i] = wood(new BlockModLog(bark), w + "_log", 2.0F, 2.0F, 5, 5);
            TREE_WOODS[i] = wood(new BlockModLog(bark), w + "_wood", 2.0F, 2.0F, 5, 5);
            STRIPPED_TREE_LOGS[i] = wood(new BlockModLog(plank), "stripped_" + w + "_log", 2.0F, 2.0F, 5, 5);
            STRIPPED_TREE_WOODS[i] = wood(new BlockModLog(plank), "stripped_" + w + "_wood", 2.0F, 2.0F, 5, 5);
            STRIPPED.put(TREE_LOGS[i], STRIPPED_TREE_LOGS[i]);
            STRIPPED.put(TREE_WOODS[i], STRIPPED_TREE_WOODS[i]);
            TREE_PLANKS[i] = wood(new ModBlock(Material.WOOD, plank, SoundType.WOOD), w + "_planks", 2.0F, 3.0F, 5, 20);
            TREE_STAIRS[i] = wood(new ModStairs(TREE_PLANKS[i].getDefaultState()), w + "_stairs", 2.0F, 3.0F, 5, 20);
            TREE_SLABS[i] = woodSlab(w + "_slab");
            TREE_FENCES[i] = wood(new ModFence(plank), w + "_fence", 2.0F, 3.0F, 5, 20);
            TREE_FENCE_GATES[i] = wood(new ModFenceGate(), w + "_fence_gate", 2.0F, 3.0F, 5, 20);
            TREE_DOORS[i] = door(w + "_door");
            TREE_TRAPDOORS[i] = wood(new ModTrapDoor(), w + "_trapdoor", 3.0F, 3.0F, 0, 0);
            TREE_SAPLINGS[i] = plant(types[i] == ModTrees.Type.MANGROVE ? new com.futuremcadditional.block.BlockMangrovePropagule()
                    : new BlockModSapling(types[i]), TREE_SAPLING_NAMES[i]);
            boolean poplar = "poplar".equals(w);
            for (int c = 0; c < (poplar ? 3 : 1); c++) {
                String color = new String[] { "yellow", "orange", "red" }[c];
                BlockModLeaves leaves = register(new BlockModLeaves(poplar ? color + "_poplar" : particles[i], chance[i]),
                        poplar ? color + "_poplar_leaves" : TREE_LEAF_NAMES[i], 0.2F, 0.2F, null, true);
                if (c == 0) {
                    TREE_LEAVES[i] = leaves;
                }
                if (poplar) {
                    POPLAR_LEAVES[c] = leaves;
                }
                leaves.setSapling(TREE_SAPLINGS[i]);
                FLAMMABLE.put(leaves, new int[] { 30, 60 });
                IGNORED_PROPERTIES.put(leaves, new IProperty<?>[] { BlockLeaves.CHECK_DECAY, BlockLeaves.DECAYABLE });
            }
            IGNORED_PROPERTIES.put(TREE_SAPLINGS[i], new IProperty<?>[] { BlockModSapling.STAGE });
            IGNORED_PROPERTIES.put(TREE_DOORS[i], new IProperty<?>[] { BlockDoor.POWERED });
            IGNORED_PROPERTIES.put(TREE_FENCE_GATES[i], new IProperty<?>[] { BlockFenceGate.POWERED });
        }
        MANGROVE_ROOTS = wood(new BlockMangroveRoots(), "mangrove_roots", 0.7F, 0.7F, 5, 20);
        MUDDY_MANGROVE_ROOTS = register(new ModPillar(Material.GROUND, MapColor.BROWN, SoundType.GROUND),
                "muddy_mangrove_roots", 0.7F, 0.7F, "shovel", true);
    }

    static {
        for (Block b : new Block[] { HANGING_ROOTS, GLOW_LICHEN, BIG_DRIPLEAF, BIG_DRIPLEAF_WATERLOGGED, BIG_DRIPLEAF_STEM, SMALL_DRIPLEAF }) {
            IGNORED_PROPERTIES.put(b, new IProperty<?>[] { BlockLiquid.LEVEL });
        }
        BIG_DRIPLEAF.setHardness(0.1F);
    }

    public static final Block CHISELED_BOOKSHELF = wood(new BlockChiseledBookshelf(), "chiseled_bookshelf", 1.5F, 1.5F, 30, 20);

    // ================= човни (індекс = TREES) і рослини в горщиках =================
    public static final Item[] BOATS = new Item[TREES.length];
    public static final Item[] CHEST_BOATS = new Item[TREES.length];
    /** Рослина мода -> ванільний горщик із нею. */
    public static final Map<Block, Block> POTTED = new LinkedHashMap<>();

    static {
        for (int i = 0; i < TREES.length; i++) {
            BOATS[i] = item(new com.futuremcadditional.item.ItemModBoat(i, false), TREES[i] + "_boat");
            CHEST_BOATS[i] = item(new com.futuremcadditional.item.ItemModBoat(i, true), TREES[i] + "_chest_boat");
            potted(TREE_SAPLINGS[i], TREE_SAPLING_NAMES[i]);
        }
        potted(AZALEA, "azalea_bush");
        potted(FLOWERING_AZALEA, "flowering_azalea_bush");
        potted(TORCHFLOWER, "torchflower");
        potted(OPEN_EYEBLOSSOM, "open_eyeblossom");
        potted(CLOSED_EYEBLOSSOM, "closed_eyeblossom");
    }

    private static void potted(Block plant, String name) {
        POTTED.put(plant, register(new com.futuremcadditional.block.BlockPotted(plant), "potted_" + name, 0.0F, 0.0F, null, false));
    }

    // ================= кафедра =================
    public static final Block LECTERN = register(new BlockLectern(), "lectern", 2.5F, 2.5F, "axe", true);

    // ================= допоміжне =================
    private static <T extends Block> T stone(T block, String name, float hardness, float resistance) {
        return register(block, name, hardness, resistance, "pickaxe", true);
    }

    private static <T extends Block> T wood(T block, String name, float hardness, float resistance,
                                            int encouragement, int flammability) {
        register(block, name, hardness, resistance, "axe", true);
        if (encouragement > 0) {
            FLAMMABLE.put(block, new int[] { encouragement, flammability });
        }
        return block;
    }

    private static <T extends Block> T register(T block, String name, float hardness, float resistance,
                                                String tool, boolean withItem) {
        block.setRegistryName(FutureMCAdditional.MODID, name);
        block.setUnlocalizedName(FutureMCAdditional.MODID + "." + name);
        block.setHardness(hardness);
        block.setResistance(resistance);
        if (tool != null) {
            block.setHarvestLevel(tool, 0);
        }
        BLOCKS.add(block);
        if (withItem) {
            block.setCreativeTab(AdditionalTab.TAB);
            ItemBlock item;
            if (block instanceof BlockSeaPickle) {
                item = new ItemStackableBlock(block, BlockSeaPickle.PICKLES);
            } else if (block instanceof BlockCandle) {
                item = new ItemStackableBlock(block, BlockCandle.CANDLES);
            } else if (block instanceof BlockGlowLichen) {
                item = new ItemGlowLichen((BlockGlowLichen) block);
            } else if (block instanceof BlockFlowerbed) {
                item = new ItemStackableBlock(block, ((BlockFlowerbed) block).amount());
            } else {
                item = new ItemBlock(block);
            }
            item.setRegistryName(block.getRegistryName());
            ITEMS.add(item);
        }
        return block;
    }

    /** Рослина: ламається миттєво, горить як трава. */
    private static <T extends Block> T plant(T block, String name) {
        register(block, name, 0.0F, 0.0F, null, true);
        FLAMMABLE.put(block, new int[] { 60, 100 });
        return block;
    }

    private static <T extends Item> T item(T item, String name) {
        item.setRegistryName(FutureMCAdditional.MODID, name);
        item.setUnlocalizedName(FutureMCAdditional.MODID + "." + name);
        item.setCreativeTab(AdditionalTab.TAB);
        ITEMS.add(item);
        return item;
    }

    private static void fanItem(Block floor, Block wall) {
        floor.setCreativeTab(AdditionalTab.TAB);
        ItemCoralFan item = new ItemCoralFan(floor, wall);
        item.setRegistryName(floor.getRegistryName());
        ITEMS.add(item);
    }

    private static Block door(String name) {
        ModDoor door = register(new ModDoor(), name, 3.0F, 3.0F, "axe", false);
        ItemDoor item = item(new ItemDoor(door), name);
        door.setItem(item);
        return door;
    }

    private static Block stoneSlab(String name, float hardness, float resistance) {
        return slab(name, hardness, resistance, Material.ROCK, SoundType.STONE, "pickaxe");
    }

    private static Block woodSlab(String name) {
        Block b = slab(name, 2.0F, 3.0F, Material.WOOD, SoundType.WOOD, "axe");
        FLAMMABLE.put(b, new int[] { 5, 20 });
        return b;
    }

    private static Block slab(String name, float hardness, float resistance, Material material, SoundType sound, String tool) {
        return slab(name, hardness, resistance, material, material.getMaterialMapColor(), sound, tool);
    }

    private static Block slab(String name, float hardness, float resistance, Material material, MapColor color, SoundType sound, String tool) {
        ModSlab.Half half = new ModSlab.Half(material, color, sound);
        ModSlab.Full full = new ModSlab.Full(material, color, sound);
        half.half = half;
        full.half = half;
        register(half, name, hardness, resistance, tool, false);
        half.setCreativeTab(AdditionalTab.TAB);
        register(full, name.replace("_slab", "_double_slab"), hardness, resistance, tool, false);
        ItemSlab item = new ItemSlab(half, half, full);
        item.setRegistryName(half.getRegistryName());
        ITEMS.add(item);
        return half;
    }

    private ModBlocks() {}
}
