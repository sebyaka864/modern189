package com.blamejared.controlling;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import modern189.ports.Headless;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiKeyBindingList;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Locale;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.GuiScreenEvent;
import org.lwjgl.input.Keyboard;

/** What the search, the filter and the order leave of a list of keys, with no window. */
public final class HeadlessTest {
    private static final List<IGuiListEntry> ALL = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<KeyBinding> KEYS = new ArrayList<>();
    private static boolean failed;

    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        Headless.set(I18n.class, null, "i18nLocale", new Locale());
        group("Movement");
        key("Walk Forwards", 17);
        key("Sprint", 29);
        key("Jump", 57);
        group("Empty");
        group("Map");
        key("Waypoint", 48);
        key("map zoom", 17);
        key("Hide", 0);

        check("everything", "", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, String.join(",", NAMES));
        check("name", " SPRI ", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "[Movement],Sprint");
        check("group", "movem", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "[Movement],Walk Forwards,Sprint,Jump");
        check("key", "space", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "[Movement],Jump");
        check("one-key", "w", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "[Movement],Walk Forwards,[Map],map zoom");
        check("letter-on-no-key", "j", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "[Movement],Jump");
        check("nothing", "zzz", KeyFilter.Show.ALL, KeyFilter.Sort.NONE, "");
        check("conflicts", "", KeyFilter.Show.CONFLICTS, KeyFilter.Sort.NONE, "[Movement],Walk Forwards,[Map],map zoom");
        check("unbound", "", KeyFilter.Show.UNBOUND, KeyFilter.Sort.NONE, "[Map],Hide");
        check("sorted", "", KeyFilter.Show.ALL, KeyFilter.Sort.AZ, "Hide,Jump,map zoom,Sprint,Walk Forwards,Waypoint");
        check("all-three", "map", KeyFilter.Show.CONFLICTS, KeyFilter.Sort.ZA, "map zoom");
        heldKey();
        widths();
        System.exit(failed ? 1 : 0);
    }

    private static void group(String name) throws Exception {
        ALL.add(Headless.allocate(GuiKeyBindingList.CategoryEntry.class));
        NAMES.add("[" + name + "]");
    }

    private static void key(String name, int code) throws Exception {
        String group = null;
        for (String n : NAMES) {
            group = n.startsWith("[") ? n.substring(1, n.length() - 1) : group;
        }
        GuiKeyBindingList.KeyEntry entry = Headless.allocate(GuiKeyBindingList.KeyEntry.class);
        Headless.set(GuiKeyBindingList.KeyEntry.class, entry, "keybinding", new KeyBinding(name, code, group));
        Headless.set(GuiKeyBindingList.KeyEntry.class, entry, "keyDesc", name);
        KEYS.add(entry.keybinding);
        ALL.add(entry);
        NAMES.add(name);
    }

    /** A key held on after it was given to an action stays out of the search, and its next press does not. */
    private static void heldKey() throws Exception {
        Minecraft mc = Headless.allocate(Minecraft.class);
        GuiControls screen = Headless.allocate(GuiControls.class);
        screen.keyBindingList = Headless.allocate(GuiKeyBindingList.class);
        IGuiListEntry[] all = ALL.toArray(new IGuiListEntry[0]);
        screen.keyBindingList.listEntries = all;
        mc.gameSettings = Headless.allocate(GameSettings.class);
        mc.gameSettings.keyBindings = KEYS.toArray(new KeyBinding[0]);
        mc.currentScreen = screen;
        Headless.set(Minecraft.class, null, "theMinecraft", mc);
        GuiTextField field = new GuiTextField(0, null, 0, 0, 100, 18);
        field.setFocused(true);
        ControlsSearch search = new ControlsSearch();
        Headless.set(ControlsSearch.class, search, "screen", screen);
        Headless.set(ControlsSearch.class, search, "search", field);
        Headless.set(ControlsSearch.class, search, "filter", new KeyFilter());
        Headless.set(ControlsSearch.class, search, "all", all);

        screen.buttonId = KEYS.get(5);
        boolean toTheGame = !press(search, screen, 'g', 34, false);
        screen.buttonId = null;
        boolean kept = press(search, screen, 'g', 34, true) && field.getText().isEmpty();
        boolean escape = press(search, screen, '\0', 1, true);
        boolean typed = press(search, screen, 's', 31, false) && press(search, screen, 's', 31, true) && field.getText().equals("ss");
        boolean clears = press(search, screen, '\0', 1, false) && field.getText().isEmpty() && screen.keyBindingList.listEntries == all;
        boolean closes = !press(search, screen, '\0', 1, false);
        result("held-key", toTheGame && kept && escape && typed && clears && closes,
                "to the game " + toTheGame + ", kept out " + kept + ", held Escape " + escape + ", typed " + typed + ", cleared " + clears + ", closes " + closes);
    }

    /** Whether the search took it. */
    private static boolean press(ControlsSearch search, GuiControls screen, char character, int key, boolean repeat) throws Exception {
        ByteBuffer event = ByteBuffer.allocate(18);
        event.putInt(key).put((byte) 1).putInt(character).putLong(0).put((byte) (repeat ? 1 : 0)).flip();
        Headless.set(Keyboard.class, null, "created", true);
        Headless.set(Keyboard.class, null, "repeat_enabled", true);
        Headless.set(Keyboard.class, null, "readBuffer", event);
        if (!Keyboard.next()) {
            throw new IllegalStateException("no event");
        }
        GuiScreenEvent.KeyboardInputEvent.Pre pre = new GuiScreenEvent.KeyboardInputEvent.Pre(screen) {
            @Override
            public boolean isCancelable() {
                return true; // Forge adds this as the class loads.
            }
        };
        search.key(pre);
        return pre.isCanceled();
    }

    /** The row in every language, in the game's own font. */
    private static void widths() throws Exception {
        FontRenderer font = Headless.allocate(FontRenderer.class);
        byte[] glyphs = new byte[65536];
        try (DataInputStream in = new DataInputStream(Minecraft.class.getResourceAsStream("/assets/minecraft/font/glyph_sizes.bin"))) {
            in.readFully(glyphs);
        }
        BufferedImage ascii = ImageIO.read(Minecraft.class.getResourceAsStream("/assets/minecraft/textures/font/ascii.png"));
        int[] letters = new int[256];
        for (int i = 0; i < 256; i++) {
            for (int x = 0; x < 8; x++) {
                for (int y = 0; y < 8; y++) {
                    letters[i] = ascii.getRGB(i % 16 * 8 + x, i / 16 * 8 + y) >>> 24 > 0 ? x + 2 : letters[i];
                }
            }
        }
        letters[' '] = 4;
        Headless.set(FontRenderer.class, font, "glyphWidth", glyphs);
        Headless.set(FontRenderer.class, font, "charWidth", letters);
        List<String> rows = new ArrayList<>();
        boolean fits = true;
        for (String language : "en_US en_CA en_PT de_DE es_ES fi_FI fr_FR hi_IN it_IT ja_JP ko_KR nl_NL pl_PL pt_BR ru_RU tr_TR uk_UA zh_CN zh_TW".split(" ")) {
            Map<String, String> words = new HashMap<>();
            for (String file : new String[] {"en_US", language}) {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(
                        new FileInputStream("ports/Controlling/resources/assets/controlling/lang/" + file + ".lang"), StandardCharsets.UTF_8))) {
                    for (String line; (line = in.readLine()) != null;) {
                        words.put(line.substring(0, line.indexOf('=')), line.substring(line.indexOf('=') + 1));
                    }
                }
            }
            Locale locale = new Locale();
            Headless.set(Locale.class, locale, "properties", words);
            Headless.set(I18n.class, null, "i18nLocale", locale);
            boolean named = ControlsSearch.widths(font, true)[0] >= 60;
            int[] row = ControlsSearch.widths(font, named);
            fits &= row[0] >= 60;
            rows.add(language + (named ? " " : " short ") + Arrays.toString(row));
        }
        result("widths", fits && rows.get(0).equals("en_US [130, 100, 72]"), rows.toString());
    }

    private static void result(String test, boolean ok, String more) {
        failed |= !ok;
        System.out.println("RESULT controls-" + test + (ok ? " PASS " : " FAIL ") + more);
    }

    private static void check(String test, String text, KeyFilter.Show show, KeyFilter.Sort sort, String wanted) {
        KeyFilter filter = new KeyFilter();
        filter.text = text;
        filter.show = show;
        filter.sort = sort;
        List<String> got = new ArrayList<>();
        for (IGuiListEntry entry : filter.apply(ALL.toArray(new IGuiListEntry[0]), KEYS.toArray(new KeyBinding[0]))) {
            got.add(NAMES.get(ALL.indexOf(entry)));
        }
        boolean ok = got.equals(wanted.isEmpty() ? new ArrayList<String>() : Arrays.asList(wanted.split(",")));
        result(test, ok, got.toString());
    }
}
