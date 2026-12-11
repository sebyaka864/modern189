package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.lwjgl.legacy.Modern189Config;
import org.lwjgl.opengl.Display;

/**
 * Reconnect after losing a server connection, no sound while the window is in the background, modern189's version in
 * the F3 screen, the zoom key, durability in tooltips, chat timestamps and an FPS counter. Registered on both the Forge
 * and the FML event bus.
 */
public class ClientExtras {
    static final int RECONNECT_BUTTON = 0x6d189013;
    private static final String GUI = "net.minecraft.client.gui.";

    /** The server of the last connection attempt; tests set it to show the button without connecting. */
    static volatile Object lastServer;
    static final boolean RECONNECT = Modern189Config.get("reconnectButton", true);
    static volatile boolean mute = Modern189Config.get("muteInBackground", false);

    private Object minecraft;
    private Field buttonId, buttonX, buttonY, buttonWidth, showDebug, settings, soundHandler, soundManager, soundSystem;
    private Method masterVolume;
    private boolean muted, soundUnavailable;

    private Object minecraft() throws ReflectiveOperationException {
        if (minecraft == null) {
            minecraft = Class.forName("net.minecraft.client.Minecraft").getMethod("func_71410_x").invoke(null);
        }
        return minecraft;
    }

    @SubscribeEvent
    public void onOpen(GuiOpenEvent event) {
        if (event.gui != null && event.gui.getClass().getName().equals("net.minecraft.client.multiplayer.GuiConnecting")) {
            try {
                Object server = minecraft().getClass().getMethod("func_147104_D").invoke(minecraft());
                if (server != null) {
                    lastServer = server;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("modern189: reconnect", e);
            }
        }
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!RECONNECT || lastServer == null || !event.gui.getClass().getName().equals(GUI + "GuiDisconnected")) {
            return;
        }
        try {
            buttonFields();
            for (Object b : event.buttonList) {
                if (buttonId.getInt(b) == 0) {
                    ((List<Object>) (List<?>) event.buttonList).add(Class.forName(GUI + "GuiButton")
                            .getConstructor(int.class, int.class, int.class, int.class, int.class, String.class)
                            .newInstance(RECONNECT_BUTTON, buttonX.getInt(b), buttonY.getInt(b) + 24, buttonWidth.getInt(b), 20,
                                    "Reconnect"));
                    return;
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: reconnect button", e);
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        try {
            buttonFields();
            if (buttonId.getInt(event.button) != RECONNECT_BUTTON || lastServer == null) {
                return;
            }
            Field parentField = event.gui.getClass().getDeclaredField("field_146307_h");
            parentField.setAccessible(true);
            Class<?> screen = Class.forName(GUI + "GuiScreen");
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
            Object connecting = Class.forName("net.minecraft.client.multiplayer.GuiConnecting")
                    .getConstructor(screen, mcClass, Class.forName("net.minecraft.client.multiplayer.ServerData"))
                    .newInstance(parentField.get(event.gui), minecraft(), lastServer);
            mcClass.getMethod("func_147108_a", screen).invoke(minecraft(), connecting);
            event.setCanceled(true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: reconnect", e);
        }
    }

    private void buttonFields() throws ReflectiveOperationException {
        if (buttonId == null) {
            Class<?> button = Class.forName(GUI + "GuiButton");
            buttonX = button.getField("field_146128_h");
            buttonY = button.getField("field_146129_i");
            buttonWidth = button.getDeclaredField("field_146120_f");
            buttonWidth.setAccessible(true);
            buttonId = button.getField("field_146127_k");
        }
    }

    /** Switches; tests turn them on and off. */
    static volatile boolean timestamps = Modern189Config.get("chatTimestamps", false);
    static volatile boolean durability = Modern189Config.get("durabilityTooltip", true);
    static volatile boolean showFps = Modern189Config.get("showFps", false);
    static volatile boolean testZoom;
    private static Object zoomKey;
    private Boolean smoothBeforeZoom;
    private Field chatMessage;

    /** OptiFine has its own zoom on C; without it, modern189's Zoom key (Controls, category modern189) does the same. */
    static void registerZoom() throws ReflectiveOperationException {
        if (!Modern189Config.get("zoomKey", true) || FMLClientHandler.instance().hasOptifine()) {
            return;
        }
        Class<?> keyBinding = Class.forName("net.minecraft.client.settings.KeyBinding");
        zoomKey = keyBinding.getConstructor(String.class, int.class, String.class).newInstance("Zoom", 46, "modern189");
        Class.forName("net.minecraftforge.fml.client.registry.ClientRegistry").getMethod("registerKeyBinding", keyBinding)
                .invoke(null, zoomKey);
    }

    /** While the zoom key is held in a world: a quarter of the field of view, with the smooth camera, as OptiFine does. */
    @SubscribeEvent
    public void onFov(EntityViewRenderEvent.FOVModifier event) {
        try {
            boolean zooming = testZoom || zoomKey != null && screenClosed()
                    && (Boolean) zoomKey.getClass().getMethod("func_151470_d").invoke(zoomKey);
            Object gameSettings = minecraft().getClass().getField("field_71474_y").get(minecraft());
            Field smooth = gameSettings.getClass().getField("field_74326_T");
            if (zooming) {
                if (smoothBeforeZoom == null) {
                    smoothBeforeZoom = smooth.getBoolean(gameSettings);
                    smooth.setBoolean(gameSettings, true);
                }
                event.setFOV(event.getFOV() / 4);
            } else if (smoothBeforeZoom != null) {
                smooth.setBoolean(gameSettings, smoothBeforeZoom);
                smoothBeforeZoom = null;
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: zoom", e);
        }
    }

    private boolean screenClosed() throws ReflectiveOperationException {
        return minecraft().getClass().getField("field_71462_r").get(minecraft()) == null;
    }

    /** Damaged tools and armour show what is left, as advanced tooltips (F3+H) do. */
    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        if (!durability || event.showAdvancedItemTooltips || event.itemStack == null) {
            return;
        }
        try {
            Object stack = event.itemStack;
            Class<?> item = stack.getClass();
            if ((Boolean) item.getMethod("func_77984_f").invoke(stack) && (Boolean) item.getMethod("func_77951_h").invoke(stack)) {
                int max = (Integer) item.getMethod("func_77958_k").invoke(stack);
                int left = max - (Integer) item.getMethod("func_77952_i").invoke(stack);
                event.toolTip.add("\u00a77Durability: " + left + " / " + max);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: durability tooltip", e);
        }
    }

    /** Chat lines start with the time they arrived; the action bar above the hotbar does not. */
    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (!timestamps || event.type == 2 || event.message == null) {
            return;
        }
        try {
            if (chatMessage == null) {
                chatMessage = ClientChatReceivedEvent.class.getField("message");
            }
            Class<?> component = Class.forName("net.minecraft.util.IChatComponent");
            Object stamp = Class.forName("net.minecraft.util.ChatComponentText").getConstructor(String.class).newInstance(
                    "\u00a77[" + new java.text.SimpleDateFormat("HH:mm").format(new java.util.Date()) + "]\u00a7r ");
            component.getMethod("func_150257_a", component).invoke(stamp, chatMessage.get(event));
            chatMessage.set(event, stamp);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: chat timestamps", e);
        }
    }

    @SubscribeEvent
    public void onDebugText(RenderGameOverlayEvent.Text event) {
        try {
            if (showDebug == null) {
                settings = minecraft().getClass().getField("field_71474_y");
                showDebug = Class.forName("net.minecraft.client.settings.GameSettings").getField("field_74330_P");
            }
            boolean debug = showDebug.getBoolean(settings.get(minecraft()));
            if (showFps && !debug) {
                event.left.add(Class.forName("net.minecraft.client.Minecraft").getMethod("func_175610_ah").invoke(null) + " FPS");
            }
            if (debug) {
                event.right.add("");
                event.right.add("modern189 " + Modern189Container.VERSION + ", LWJGL " + org.lwjgl.Sys.getVersion());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("modern189: F3 line", e);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (!mute && !muted || soundUnavailable || event.phase != TickEvent.Phase.END) {
            return;
        }
        boolean background = mute && (!Display.isActive() || testBackground);
        if (background || muted) {
            try {
                setMuted(background);
            } catch (ReflectiveOperationException e) {
                soundUnavailable = true;
                System.out.println("[modern189] mute in background off: " + e);
            }
        }
    }

    /** Tests stand in for another window having the focus. */
    static volatile boolean testBackground;

    /**
     * The sound library's master volume, which vanilla sets from the Master slider: 0 in the background (again each
     * tick, since a resource reload restarts the library), the slider's value once the window is back.
     */
    private void setMuted(boolean mute) throws ReflectiveOperationException {
        if (soundHandler == null) {
            soundHandler = minecraft().getClass().getDeclaredField("field_147127_av");
            soundHandler.setAccessible(true);
            soundManager = Class.forName("net.minecraft.client.audio.SoundHandler").getDeclaredField("field_147694_f");
            soundManager.setAccessible(true);
            soundSystem = Class.forName("net.minecraft.client.audio.SoundManager").getDeclaredField("field_148620_e");
            soundSystem.setAccessible(true);
        }
        Object handler = soundHandler.get(minecraft());
        Object system = handler == null ? null : soundSystem.get(soundManager.get(handler));
        if (system == null) {
            return;
        }
        if (masterVolume == null) {
            masterVolume = system.getClass().getMethod("setMasterVolume", float.class);
        }
        float volume = 0;
        if (!mute) {
            Class<?> category = Class.forName("net.minecraft.client.audio.SoundCategory");
            Object master = category.getField("MASTER").get(null);
            Object gameSettings = minecraft().getClass().getField("field_71474_y").get(minecraft());
            volume = (Float) gameSettings.getClass().getMethod("func_151438_a", category).invoke(gameSettings, master);
        }
        masterVolume.invoke(system, volume);
        muted = mute;
    }
}
