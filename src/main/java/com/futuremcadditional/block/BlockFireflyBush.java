package com.futuremcadditional.block;

import java.util.Random;

import com.futuremcadditional.client.ParticleFirefly;

import net.minecraft.block.IGrowable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Кущ зі світлячками: трохи світиться (2), у темряві / вночі навколо літають світлячки; борошно розсаджує. */
public class BlockFireflyBush extends BlockSimpleFlower implements IGrowable {
    public BlockFireflyBush() {
        super(BlockCandle.box(0, 0, 0, 16, 16, 16));
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return 2;
    }

    @Override
    public EnumOffsetType getOffsetType() {
        return EnumOffsetType.NONE;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        // дзижчання вночі під відкритим небом (FireflyBushBlock.animateTick у 26.4)
        if (rand.nextInt(30) == 0 && com.futuremcadditional.ModConfig.ambientSounds && world.provider.isSurfaceWorld() && world.calculateSkylightSubtracted(1.0F) >= 4
                && world.getPrecipitationHeight(pos).getY() <= pos.getY()) {
            world.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    com.futuremcadditional.registry.ModSounds.get("block.firefly_bush.idle"),
                    net.minecraft.util.SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
        BlockPos up = pos.up();
        int sky = world.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, up) - world.calculateSkylightSubtracted(1.0F);
        if (Math.max(sky, world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, up)) > 13) {
            return; // удень світлячків не видно
        }
        if (rand.nextFloat() >= 0.75F) {
            return;
        }
        net.minecraft.world.biome.Biome biome = world.getBiome(pos);
        if (world.getRainStrength(1.0F) > 0.2F && (biome.canRain() || biome.getEnableSnow())) {
            return; // у дощ і снігопад світлячки ховаються (у пустелі опадів немає — там літають)
        }
        double x = pos.getX() + rand.nextDouble() * 10.0D - 5.0D;
        double y = pos.getY() + rand.nextDouble() * 5.0D;
        double z = pos.getZ() + rand.nextDouble() * 10.0D - 5.0D;
        Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleFirefly(world, x, y, z));
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random rand, BlockPos pos, IBlockState state) {
        for (int i = 0; i < 8; i++) {
            BlockPos p = pos.add(rand.nextInt(3) - 1, rand.nextInt(3) - 1, rand.nextInt(3) - 1);
            if (world.isAirBlock(p) && this.canPlaceBlockAt(world, p)) {
                world.setBlockState(p, this.getDefaultState(), 3);
                return;
            }
        }
    }
}
