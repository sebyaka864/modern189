package m189pvp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import m189pvp.feature.BlockOutline;
import m189pvp.feature.ChatTimestamps;
import m189pvp.feature.CompactChat;
import m189pvp.feature.Crosshair;
import m189pvp.feature.DurabilityTooltip;
import m189pvp.feature.Fullbright;
import m189pvp.feature.HitParticles;
import m189pvp.feature.NickHider;
import m189pvp.feature.ScreenshotClipboard;
import m189pvp.feature.TimeChanger;
import m189pvp.feature.ToggleSprint;
import m189pvp.feature.Zoom;
import m189pvp.hud.ArmorHud;
import m189pvp.hud.ClockHud;
import m189pvp.hud.ComboHud;
import m189pvp.hud.CompassHud;
import m189pvp.hud.CoordinatesHud;
import m189pvp.hud.CpsHud;
import m189pvp.hud.FpsHud;
import m189pvp.hud.ItemCounterHud;
import m189pvp.hud.KeystrokesHud;
import m189pvp.hud.MemoryHud;
import m189pvp.hud.PingHud;
import m189pvp.hud.PotionHud;
import m189pvp.hud.ReachHud;
import m189pvp.hud.ServerHud;
import m189pvp.hud.SpeedHud;

/** Every module, in the menu's order. */
public final class Modules {
    public static final HudStyle style = new HudStyle();
    public static final ToggleSprint toggleSprint = new ToggleSprint();
    public static final Zoom zoom = new Zoom();
    public static final Fullbright fullbright = new Fullbright();
    public static final Crosshair crosshair = new Crosshair();
    public static final BlockOutline outline = new BlockOutline();
    public static final ChatTimestamps timestamps = new ChatTimestamps();
    public static final DurabilityTooltip durability = new DurabilityTooltip();
    public static final ScreenshotClipboard clipboard = new ScreenshotClipboard();
    public static final TimeChanger time = new TimeChanger();
    public static final HitParticles particles = new HitParticles();
    public static final NickHider nickHider = new NickHider();
    public static final CompactChat compactChat = new CompactChat();

    public static final List<Module> all = Collections.unmodifiableList(new ArrayList<Module>(java.util.Arrays.asList(
            style, new FpsHud(), new CpsHud(), new KeystrokesHud(), new ArmorHud(), new PotionHud(), new CoordinatesHud(),
            new PingHud(), new ClockHud(), new ServerHud(), new ComboHud(), new ReachHud(), new SpeedHud(),
            new MemoryHud(), new ItemCounterHud(), new CompassHud(), toggleSprint, zoom, fullbright, crosshair, outline, timestamps, durability, clipboard,
            compactChat, time, particles, nickHider)));

    private Modules() {
    }

    public static List<HudModule> hud() {
        List<HudModule> list = new ArrayList<HudModule>();
        for (Module module : all) {
            if (module instanceof HudModule) {
                list.add((HudModule) module);
            }
        }
        return list;
    }

    public static Module get(String id) {
        for (Module module : all) {
            if (module.id.equals(id)) {
                return module;
            }
        }
        return null;
    }
}
