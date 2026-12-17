package com.futuremcadditional.network;

import com.futuremcadditional.FutureMCAdditional;
import com.futuremcadditional.block.BlockLectern;
import com.futuremcadditional.tileentity.TileEntityLectern;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Мережевий канал мода. Поки що одне повідомлення: гравець перегорнув сторінку книги на кафедрі. */
public final class ModNetwork {
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(FutureMCAdditional.MODID);

    private ModNetwork() {}

    public static void init() {
        CHANNEL.registerMessage(LecternPage.Handler.class, LecternPage.class, 0, Side.SERVER);
    }

    /** Клієнт -> сервер: нова сторінка книги на кафедрі (для компаратора й імпульсу редстоуну, як у 1.14+). */
    public static class LecternPage implements IMessage {
        private BlockPos pos = BlockPos.ORIGIN;
        private int page;

        public LecternPage() {}

        public LecternPage(BlockPos pos, int page) {
            this.pos = pos;
            this.page = page;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.pos = BlockPos.fromLong(buf.readLong());
            this.page = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(this.pos.toLong());
            buf.writeInt(this.page);
        }

        public static class Handler implements IMessageHandler<LecternPage, IMessage> {
            @Override
            public IMessage onMessage(LecternPage msg, MessageContext ctx) {
                EntityPlayerMP player = ctx.getServerHandler().player;
                WorldServer world = player.getServerWorld();
                world.addScheduledTask(() -> {
                    // лише той, кому сервер сам відкрив цю книгу, і поруч із кафедрою; сторінку TE обмежує сам
                    if (!BlockLectern.isReading(player, msg.pos) || !world.isBlockLoaded(msg.pos)
                            || player.getDistanceSqToCenter(msg.pos) > 8.0D * 8.0D) {
                        return;
                    }
                    TileEntity te = world.getTileEntity(msg.pos);
                    if (te instanceof TileEntityLectern) {
                        ((TileEntityLectern) te).setPage(msg.page);
                    }
                });
                return null;
            }
        }
    }
}
