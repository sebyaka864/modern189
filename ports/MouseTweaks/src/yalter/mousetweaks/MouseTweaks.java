package yalter.mousetweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The name is the one 1.8.9 had it under: other mods look for it. */
@Mod(modid = MouseTweaks.MODID, name = "Mouse Tweaks", useMetadata = true, clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class MouseTweaks {
    public static final String MODID = "MouseTweaks";

    private GuiScreen screen;
    private Tweaks tweaks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** Only what the screen itself got: a click or a turn of the wheel that another mod took is not ours too. */
    @SubscribeEvent
    public void mouse(GuiScreenEvent.MouseInputEvent.Post event) {
        if (!follow(event.gui)) {
            return;
        }
        int button = Mouse.getEventButton();
        if (button == 0 || button == 1) {
            tweaks.press(button, Mouse.getEventButtonState());
        }
        tweaks.turn(Mouse.getEventDWheel());
    }

    /** Whoever took it, a button that is up is not held any more. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void released(GuiScreenEvent.MouseInputEvent.Pre event) {
        int button = Mouse.getEventButton();
        if (tweaks != null && event.gui == screen && (button == 0 || button == 1) && !Mouse.getEventButtonState()) {
            tweaks.press(button, false);
        }
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START && follow(mc.currentScreen) && mc.thePlayer != null) {
            tweaks.frame(Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT));
        }
    }

    /** What was held when another screen opened says nothing about this one. */
    private boolean follow(GuiScreen now) {
        if (now != screen) {
            screen = now;
            Slots slots = Slots.of(now);
            tweaks = slots == null ? null : new Tweaks(slots);
        }
        return tweaks != null;
    }
}
