package com.blamejared.controlling;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiKeyBindingList;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

/** Which rows of Controls are shown, and in what order. */
final class KeyFilter {
    enum Show {
        ALL("options.showAll"), CONFLICTS("options.showConflicts"), UNBOUND("options.showNone");

        final String label;

        Show(String label) {
            this.label = label;
        }
    }

    enum Sort {
        NONE("options.sortNone"), AZ("options.sortAZ"), ZA("options.sortZA");

        final String label;

        Sort(String label) {
            this.label = label;
        }
    }

    String text = "";
    Show show = Show.ALL;
    Sort sort = Sort.NONE;

    IGuiListEntry[] apply(IGuiListEntry[] all, KeyBinding[] keys) {
        if (text.trim().isEmpty() && show == Show.ALL && sort == Sort.NONE) {
            return all;
        }
        String wanted = text.trim().toLowerCase(Locale.ROOT);
        boolean oneKey = false;
        for (KeyBinding key : keys) {
            oneKey |= wanted.length() == 1 && wanted.equals(keyName(key));
        }
        List<IGuiListEntry> rows = new ArrayList<>();
        IGuiListEntry heading = null;
        for (IGuiListEntry entry : all) {
            if (entry instanceof GuiKeyBindingList.CategoryEntry) {
                heading = entry;
            } else if (entry instanceof GuiKeyBindingList.KeyEntry && fits((GuiKeyBindingList.KeyEntry) entry, wanted, oneKey, keys)) {
                if (heading != null && sort == Sort.NONE) {
                    rows.add(heading);
                    heading = null;
                }
                rows.add(entry);
            }
        }
        if (sort != Sort.NONE) {
            Comparator<IGuiListEntry> byName = Comparator.comparing(entry -> ((GuiKeyBindingList.KeyEntry) entry).keyDesc, String.CASE_INSENSITIVE_ORDER);
            rows.sort(sort == Sort.AZ ? byName : byName.reversed());
        }
        return rows.toArray(new IGuiListEntry[0]);
    }

    /** One letter that names a key finds what is on that key. Anything else is looked for in names, groups and keys. */
    private boolean fits(GuiKeyBindingList.KeyEntry entry, String wanted, boolean oneKey, KeyBinding[] keys) {
        KeyBinding key = entry.keybinding;
        if (show == Show.UNBOUND && key.getKeyCode() != 0 || show == Show.CONFLICTS && sharing(key, keys).isEmpty()) {
            return false;
        }
        return oneKey ? wanted.equals(keyName(key)) : entry.keyDesc.toLowerCase(Locale.ROOT).contains(wanted)
                || I18n.format(key.getKeyCategory()).toLowerCase(Locale.ROOT).contains(wanted) || keyName(key).contains(wanted);
    }

    /** The others on the same key. */
    static List<KeyBinding> sharing(KeyBinding key, KeyBinding[] keys) {
        List<KeyBinding> others = new ArrayList<>();
        for (KeyBinding other : keys) {
            if (other != key && key.getKeyCode() != 0 && other.getKeyCode() == key.getKeyCode()) {
                others.add(other);
            }
        }
        return others;
    }

    private static String keyName(KeyBinding key) {
        return GameSettings.getKeyDisplayString(key.getKeyCode()).toLowerCase(Locale.ROOT);
    }
}
