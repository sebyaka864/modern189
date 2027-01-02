package com.blamejared.controlling;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiKeyBindingList;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** A row over Done in the game's own Controls. The screen is not replaced, so what other mods do to it still works. */
public class ControlsSearch {
    private static final int ROW = 24;
    private static final int RESET_ALL = 201;
    private static final int MOST_LINES = 8;
    private static final int LEAST_SEARCH = 60;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final GuiButton show = new GuiButton(18901, 0, 0, 100, 20, "");
    private final GuiButton sort = new GuiButton(18902, 0, 0, 72, 20, "");
    /** Takes the click when Reset Keys is pressed once. */
    private final GuiButton asked = new GuiButton(18903, 0, 0, "");
    private GuiScreen screen;
    private GuiTextField search;
    private GuiButton reset;
    private boolean sure;
    /** "Sort: A->Z" and not only "A->Z". */
    private boolean named;
    /** The key whose press went into the search. */
    private int held;
    private KeyFilter filter;
    private IGuiListEntry[] all;

    /** Again after every change of the window's size: what was typed stays. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void open(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiControls)) {
            screen = null;
            return;
        }
        GuiButton done = null;
        reset = null;
        for (GuiButton button : event.buttonList) {
            done = button.id == 200 ? button : done;
            reset = button.id == RESET_ALL ? button : reset;
        }
        GuiKeyBindingList list = ((GuiControls) event.gui).keyBindingList;
        if (done == null || reset == null || list == null) {
            screen = null; // Another mod's screen.
            return;
        }
        if (screen != event.gui) {
            filter = new KeyFilter();
        }
        screen = event.gui;
        sure = false;
        all = list.listEntries;
        list.bottom -= ROW;
        int left = screen.width / 2 - 155, top = done.yPosition - ROW;
        named = widths(mc.fontRendererObj, true)[0] >= LEAST_SEARCH;
        int[] widths = widths(mc.fontRendererObj, named);
        search = new GuiTextField(0, mc.fontRendererObj, left + 1, top + 1, widths[0] - 2, 18);
        search.setText(filter.text);
        search.setFocused(true);
        show.width = widths[1];
        sort.width = widths[2];
        show.xPosition = left + widths[0] + 4;
        sort.xPosition = left + 310 - sort.width;
        show.yPosition = sort.yPosition = top;
        event.buttonList.add(show);
        event.buttonList.add(sort);
        Keyboard.enableRepeatEvents(true);
        refresh();
    }

    /** Of the search and the two buttons, which are as wide as their longest words in this language. */
    static int[] widths(FontRenderer font, boolean named) {
        int show = 100, sort = 72;
        for (KeyFilter.Show one : KeyFilter.Show.values()) {
            show = Math.max(show, font.getStringWidth(I18n.format(one.label)) + 8);
        }
        for (KeyFilter.Sort one : KeyFilter.Sort.values()) {
            sort = Math.max(sort, font.getStringWidth(sorting(one, named)) + 8);
        }
        return new int[] {310 - 8 - show - sort, show, sort};
    }

    private static String sorting(KeyFilter.Sort sort, boolean named) {
        return (named ? I18n.format("options.sort") + ": " : "") + I18n.format(sort.label);
    }

    @SubscribeEvent
    public void leave(GuiOpenEvent event) {
        if (here()) {
            Keyboard.enableRepeatEvents(false);
        }
    }

    private boolean here() {
        return screen != null && mc.currentScreen == screen;
    }

    private void refresh() {
        show.displayString = I18n.format(filter.show.label);
        sort.displayString = sorting(filter.sort, named);
        GuiKeyBindingList list = ((GuiControls) screen).keyBindingList;
        IGuiListEntry[] rows = filter.apply(all, mc.gameSettings.keyBindings);
        if (rows != list.listEntries) {
            list.listEntries = rows;
            list.scrollBy(-list.getAmountScrolled());
        }
    }

    // Not cancelled but given to another button: a mod that waits for the end of this click still hears of it.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void press(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!here()) {
            return;
        }
        boolean first = event.button == reset && !sure;
        reset.displayString = I18n.format(first ? "options.confirmReset" : "controls.resetAll");
        sure = first;
        if (first) {
            event.button = asked;
        }
    }

    @SubscribeEvent
    public void pressed(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (!here() || event.button != show && event.button != sort) {
            return;
        }
        if (event.button == show) {
            filter.show = KeyFilter.Show.values()[(filter.show.ordinal() + 1) % 3];
        } else {
            filter.sort = KeyFilter.Sort.values()[(filter.sort.ordinal() + 1) % 3];
        }
        refresh();
    }

    @SubscribeEvent
    public void key(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!here() || !Keyboard.getEventKeyState()) {
            return;
        }
        int key = Keyboard.getEventKey();
        if (Keyboard.isRepeatEvent() && key != held) {
            // Still down from being given to an action: not for the search, and Escape does not close the screen too.
            event.setCanceled(true);
            return;
        }
        held = -1;
        if (((GuiControls) screen).buttonId != null) {
            return;
        }
        if (key == Keyboard.KEY_ESCAPE && !search.getText().isEmpty()) {
            search.setText("");
        } else if (key == Keyboard.KEY_F && GuiScreen.isCtrlKeyDown()) {
            search.setFocused(true);
        } else if (key == Keyboard.KEY_ESCAPE || !search.textboxKeyTyped(Keyboard.getEventCharacter(), key)) {
            return;
        }
        held = key == Keyboard.KEY_ESCAPE ? -1 : key;
        typed();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void click(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!here() || ((GuiControls) screen).buttonId != null || !Mouse.getEventButtonState()) {
            return;
        }
        int x = Mouse.getEventX() * screen.width / mc.displayWidth;
        int y = screen.height - Mouse.getEventY() * screen.height / mc.displayHeight - 1;
        search.mouseClicked(x, y, Mouse.getEventButton());
        if (Mouse.getEventButton() == 1 && search.isFocused()) {
            search.setText("");
            typed();
        }
    }

    private void typed() {
        if (!search.getText().equals(filter.text)) {
            filter.text = search.getText();
            refresh();
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && here()) {
            search.updateCursorCounter();
        }
    }

    @SubscribeEvent
    public void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!here()) {
            return;
        }
        FontRenderer font = mc.fontRendererObj;
        GuiKeyBindingList list = ((GuiControls) screen).keyBindingList;
        search.drawTextBox();
        if (search.getText().isEmpty()) {
            font.drawStringWithShadow(I18n.format("options.search"), search.xPosition + 10, search.yPosition + 5, 0x808080);
        }
        if (list.listEntries.length == 0) {
            String nothing = I18n.format("controlling.nothing");
            font.drawStringWithShadow(nothing, (screen.width - font.getStringWidth(nothing)) / 2, (list.top + list.bottom) / 2 - 4, 0xA0A0A0);
        }
        // Not over the row's Reset, which it would cover.
        int row = event.mouseX < screen.width / 2 + 61 && list.isMouseYWithinSlotBounds(event.mouseY) ? list.getSlotIndexFromScreenCoords(event.mouseX, event.mouseY) : -1;
        if (row >= 0 && list.listEntries[row] instanceof GuiKeyBindingList.KeyEntry) {
            List<String> lines = about(((GuiKeyBindingList.KeyEntry) list.listEntries[row]).keybinding);
            if (!lines.isEmpty()) {
                GuiUtils.drawHoveringText(lines, event.mouseX, event.mouseY, screen.width, screen.height, -1, font);
                GlStateManager.disableLighting();
                RenderHelper.disableStandardItemLighting();
            }
        }
    }

    /** The group, when its heading is not over it, and what else is on the key. */
    List<String> about(KeyBinding key) {
        List<String> lines = new ArrayList<>();
        if (filter.sort != KeyFilter.Sort.NONE) {
            lines.add(I18n.format(key.getKeyCategory()));
        }
        List<KeyBinding> others = KeyFilter.sharing(key, mc.gameSettings.keyBindings);
        if (!others.isEmpty()) {
            lines.add(EnumChatFormatting.RED + I18n.format("controlling.also"));
        }
        for (KeyBinding other : others.subList(0, Math.min(MOST_LINES, others.size()))) {
            lines.add(I18n.format(other.getKeyDescription()) + EnumChatFormatting.GRAY + " (" + I18n.format(other.getKeyCategory()) + ")");
        }
        if (others.size() > MOST_LINES) {
            lines.add(EnumChatFormatting.GRAY + "+" + (others.size() - MOST_LINES));
        }
        return lines;
    }
}
