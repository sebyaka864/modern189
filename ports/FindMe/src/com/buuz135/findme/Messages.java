package com.buuz135.findme;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BlockPos;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A client asks for an item, and the server answers even when it found none. */
final class Messages {
    static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(FindMe.MODID);

    private Messages() {
    }

    static void init() {
        CHANNEL.registerMessage(OnAsk.class, Ask.class, 0, Side.SERVER);
        CHANNEL.registerMessage(OnAnswer.class, Answer.class, 1, Side.CLIENT);
    }

    public static class Ask implements IMessage {
        ItemStack wanted;

        public Ask() {
        }

        Ask(ItemStack wanted) {
            this.wanted = wanted;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            new PacketBuffer(buf).writeItemStackToBuffer(wanted);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            try {
                wanted = new PacketBuffer(buf).readItemStackFromBuffer();
            } catch (IOException e) {
                wanted = null;
            }
        }
    }

    public static class Answer implements IMessage {
        int radius;
        List<BlockPos> found = new ArrayList<>();

        public Answer() {
        }

        Answer(int radius, List<BlockPos> found) {
            this.radius = radius;
            this.found = found;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(radius);
            for (BlockPos pos : found) {
                buf.writeLong(pos.toLong());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            radius = buf.readUnsignedByte();
            while (buf.readableBytes() >= 8 && found.size() < Search.MOST_FOUND) {
                found.add(BlockPos.fromLong(buf.readLong()));
            }
        }
    }

    public static class OnAsk implements IMessageHandler<Ask, IMessage> {
        /** When each player last asked, in the player's own ticks: the server answers four times a second at most. */
        private static final Map<EntityPlayerMP, Integer> LAST = new WeakHashMap<>();

        @Override
        public IMessage onMessage(final Ask ask, MessageContext context) {
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            player.getServerForPlayer().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    Integer last = LAST.get(player);
                    if (ask.wanted == null || ask.wanted.getItem() == null || last != null && player.ticksExisted - last < 5) {
                        return;
                    }
                    LAST.put(player, player.ticksExisted);
                    int radius = Math.max(0, Math.min(Search.MOST_RADIUS, FindMeConfig.radius));
                    CHANNEL.sendTo(new Answer(radius, Search.around(player, ask.wanted, radius)), player);
                }
            });
            return null;
        }
    }

    public static class OnAnswer implements IMessageHandler<Answer, IMessage> {
        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(final Answer answer, MessageContext context) {
            Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    Finder.INSTANCE.answered(answer);
                }
            });
            return null;
        }
    }
}
