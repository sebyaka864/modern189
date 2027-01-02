package squeek.appleskin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.FoodStats;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.handshake.NetworkDispatcher;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Tells players with the mod what the game keeps on the server: exhaustion, and saturation above 0. */
public class FoodSync {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(AppleSkin.MODID);
    /** One pixel of the bar. */
    private static final float STEP = Food.MAX_EXHAUSTION / 81;
    /** What each player with the mod was told last. */
    final Map<UUID, Levels> told = new HashMap<>();

    static void init() {
        CHANNEL.registerMessage(Handler.class, Levels.class, 0, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(new FoodSync());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP && hasMod((EntityPlayerMP) event.player)) {
            forget(event.player);
        }
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        told.remove(event.player.getUniqueID());
    }

    // The client makes a new player for both, with nothing in it.
    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        again(event.player);
    }

    @SubscribeEvent
    public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        again(event.player);
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != Side.SERVER) {
            return;
        }
        Levels last = told.get(event.player.getUniqueID());
        FoodStats stats = event.player.getFoodStats();
        if (last != null && last.differs(stats.getSaturationLevel(), stats.foodExhaustionLevel)) {
            Levels now = new Levels(stats.getSaturationLevel(), stats.foodExhaustionLevel);
            told.put(event.player.getUniqueID(), now);
            CHANNEL.sendTo(now, (EntityPlayerMP) event.player);
        }
    }

    private void again(EntityPlayer player) {
        if (told.containsKey(player.getUniqueID())) {
            forget(player);
        }
    }

    private void forget(EntityPlayer player) {
        told.put(player.getUniqueID(), new Levels(Float.NaN, Float.NaN));
    }

    private static boolean hasMod(EntityPlayerMP player) {
        NetworkDispatcher dispatcher = NetworkDispatcher.get(player.playerNetServerHandler.netManager);
        try {
            return dispatcher != null && dispatcher.getModList().containsKey(AppleSkin.MODID);
        } catch (NullPointerException e) {
            return false; // Forge's getter fails for a client without Forge.
        }
    }

    public static class Levels implements IMessage {
        private float saturation;
        private float exhaustion;

        public Levels() {
        }

        Levels(float saturation, float exhaustion) {
            this.saturation = saturation;
            this.exhaustion = exhaustion;
        }

        /** True for NaN too. */
        boolean differs(float saturation, float exhaustion) {
            return saturation != this.saturation || !(Math.abs(exhaustion - this.exhaustion) < STEP);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeFloat(saturation);
            buf.writeFloat(exhaustion);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            saturation = buf.readFloat();
            exhaustion = buf.readFloat();
        }
    }

    public static class Handler implements IMessageHandler<Levels, IMessage> {
        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(final Levels levels, MessageContext context) {
            final Minecraft mc = Minecraft.getMinecraft();
            mc.addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    if (mc.thePlayer != null) {
                        mc.thePlayer.getFoodStats().setFoodSaturationLevel(levels.saturation);
                        mc.thePlayer.getFoodStats().foodExhaustionLevel = levels.exhaustion;
                    }
                }
            });
            return null;
        }
    }
}
