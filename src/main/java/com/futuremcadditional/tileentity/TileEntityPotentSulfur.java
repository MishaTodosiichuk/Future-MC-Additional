package com.futuremcadditional.tileentity;

import java.util.Random;

import com.futuremcadditional.block.BlockPotentSulfur;
import com.futuremcadditional.block.BlockPotentSulfur.State;
import com.futuremcadditional.block.WaterPlants;
import com.futuremcadditional.registry.ModSounds;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Газ і гейзер концентрованої сірки: проміжки, сила й дальність — з PotentSulfurBlockEntity 26.4. */
public class TileEntityPotentSulfur extends TileEntity implements ITickable {
    private static final int MAX_WATER = 4, NAUSEA_TICKS = 80;
    /** Секунди до перемикання спокій/виверження; -1 — ще не обрано. */
    private int countdown = -1;

    /** Чи вивергається зараз (на сервері — з BlockPotentSulfur.setState); null — ще не читали стан блока. */
    private Boolean erupting;

    public void resetCountdown() {
        this.countdown = -1;
        this.markDirty();
    }

    /** Стан блока змінився (сервер): виверження перевіряється щотіку, решта — раз на 10 тіків. */
    public void stateChanged(State next) {
        this.erupting = next.erupts();
    }

    @Override
    public void update() {
        if (!this.world.isRemote && Boolean.FALSE.equals(this.erupting) && this.world.getTotalWorldTime() % 10L != 0L) {
            return; // спокійний чи сухий блок: без читання стану щотіку
        }
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof BlockPotentSulfur)) {
            return;
        }
        State now = state.getValue(BlockPotentSulfur.STATE);
        this.erupting = now.erupts(); // інший шлях зміни стану (команда тощо) підхопиться щонайпізніше за 10 тіків
        if (now == State.DRY) {
            return;
        }
        long time = this.world.getTotalWorldTime();
        if (!now.erupts() && time % 10L != 0L) {
            return; // газ і відлік рахуються рідше
        }
        int water = this.waterAbove();
        if (water == 0) {
            return; // над водою блок, що не пускає ні газу, ні струменя
        }
        BlockPos surface = this.pos.up(water);
        if (now.erupts()) {
            int height = this.freeHeight(surface, water);
            this.launch(surface, water, height);
            if (this.world.isRemote) {
                this.plume(surface, height, now, time);
            }
        } else if (this.world.isRemote) {
            if (time % 20L == 0L) {
                gas(this.world, surface);
            }
        } else {
            this.nausea(surface);
        }
        if (!this.world.isRemote && (now == State.DORMANT || now == State.ERUPTING) && time % 20L == 0L) {
            this.countDown(state, now, water);
        }
    }

    private void countDown(IBlockState state, State now, int water) {
        Random rand = this.world.rand;
        if (this.countdown < 0) {
            this.countdown = now == State.DORMANT ? 10 * (water - 1) + MathHelper.getInt(rand, 15, 30) : water - 1 + MathHelper.getInt(rand, 1, 2);
        }
        if (--this.countdown <= 0) {
            BlockPotentSulfur.setState(this.world, this.pos, state, now == State.DORMANT ? State.ERUPTING : State.DORMANT);
        }
        // без markDirty щосекунди: інакше чанк із гейзером записувався б на диск при кожному автозбереженні
    }

    /** Скільки джерел води над блоком (до чотирьох); 0 — над ними щось тверде. */
    private int waterAbove() {
        int n = 0;
        while (n < MAX_WATER && WaterPlants.isWaterSource(this.world.getBlockState(this.pos.up(n + 1)))) {
            n++;
        }
        return n > 0 && this.passable(this.pos.up(n + 1)) ? n : 0;
    }

    private boolean passable(BlockPos p) {
        IBlockState s = this.world.getBlockState(p);
        return s.getCollisionBoundingBox(this.world, p) == null;
    }

    private int freeHeight(BlockPos surface, int water) {
        int h = 0;
        while (h < 6 * water && this.passable(surface.up(h + 1))) {
            h++;
        }
        return h;
    }

    /** Гравця рухає його клієнт, решту сутностей — сервер. */
    private void launch(BlockPos surface, int water, int height) {
        AxisAlignedBB column = new AxisAlignedBB(this.pos.up()).union(new AxisAlignedBB(surface.up(height)));
        double top = 0.3D + 0.1D * water;
        for (Entity e : this.world.getEntitiesWithinAABB(Entity.class, column)) {
            boolean player = e instanceof EntityPlayer;
            if (player && (((EntityPlayer) e).isSpectator() || ((EntityPlayer) e).capabilities.isFlying)) {
                continue;
            }
            e.fallDistance = 0.0F;
            if ((player ? ((EntityPlayer) e).isUser() : !this.world.isRemote) && e.motionY < top) {
                e.motionY += 0.2D;
                e.isAirBorne = true;
            }
        }
    }

    private void nausea(BlockPos surface) {
        Vec3d source = new Vec3d(surface).addVector(0.5D, 0.5D, 0.5D);
        for (EntityLivingBase e : this.world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(surface).grow(2.5D))) {
            Vec3d eyes = e.getPositionEyes(1.0F);
            if (e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator() || eyes.squareDistanceTo(source) > 9.0D) {
                continue;
            }
            // газ стелиться над водою: дихають ним ті, чия голова просто над нею
            BlockPos head = new BlockPos(eyes);
            if (this.world.getBlockState(head.down()).getMaterial() != Blocks.WATER.getDefaultState().getMaterial() || !this.passable(head)) {
                continue;
            }
            RayTraceResult wall = this.world.rayTraceBlocks(source, eyes, false, true, false);
            if (wall == null || wall.typeOfHit != RayTraceResult.Type.BLOCK) {
                e.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, NAUSEA_TICKS, 0, true, true));
            }
        }
    }

    // ---------------- вигляд (клієнт): власних частинок 26.x у 1.12 немає, тож пара й бризки ванільні ----------------

    private static void gas(World world, BlockPos surface) {
        for (int i = 0; i < 6; i++) {
            world.spawnParticle(EnumParticleTypes.SPELL_MOB, surface.getX() - 1.0D + world.rand.nextDouble() * 3.0D,
                    surface.getY() + 1.0D + world.rand.nextDouble() * 0.4D, surface.getZ() - 1.0D + world.rand.nextDouble() * 3.0D,
                    0.82D, 0.80D, 0.35D); // для цієї частинки три останні числа — колір
        }
    }

    private void plume(BlockPos surface, int height, State now, long time) {
        Random r = this.world.rand;
        for (int i = 0; i < 6; i++) {
            double up = r.nextDouble() * r.nextDouble() * height; // внизу густіше
            this.world.spawnParticle(EnumParticleTypes.CLOUD, surface.getX() + 0.25D + r.nextDouble() * 0.5D, surface.getY() + 0.9D + up,
                    surface.getZ() + 0.25D + r.nextDouble() * 0.5D, r.nextGaussian() * 0.02D, 0.35D + r.nextDouble() * 0.25D, r.nextGaussian() * 0.02D);
        }
        for (int i = 0; i < 8; i++) {
            this.world.spawnParticle(EnumParticleTypes.WATER_SPLASH, surface.getX() + r.nextDouble(), surface.getY() + 1.0D + r.nextDouble() * height * 0.6D,
                    surface.getZ() + r.nextDouble(), r.nextGaussian() * 0.1D, 0.3D, r.nextGaussian() * 0.1D);
        }
        if (time % 40L == 0L) {
            this.world.playSound(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D,
                    ModSounds.get(now == State.CONTINUOUS ? "block.potent_sulfur.geyser_continuous_eruption_active" : "block.potent_sulfur.geyser_eruption_active"),
                    SoundCategory.BLOCKS, 1.0F, 1.0F, false);
        }
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("countdown", this.countdown);
        return super.writeToNBT(tag);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.countdown = tag.hasKey("countdown", 99) ? tag.getInteger("countdown") : -1;
    }
}
