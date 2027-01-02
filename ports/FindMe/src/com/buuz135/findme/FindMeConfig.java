package com.buuz135.findme;

import net.minecraftforge.common.config.Config;

/** Filled in by modern189's Forge. Another Forge ignores the annotations, and the defaults below apply. */
@Config(modid = FindMe.MODID)
public final class FindMeConfig {
    @Config.Name("Radius")
    @Config.Comment("How many blocks around a player are searched. On a server, its own setting counts. 0 finds nothing.")
    @Config.RangeInt(min = 0, max = Search.MOST_RADIUS)
    public static int radius = 8;

    @Config.Name("Seconds")
    @Config.Comment("How long the chests, and the item's slots inside them, stay marked.")
    @Config.RangeInt(min = 1, max = 120)
    public static int seconds = 15;

    private FindMeConfig() {
    }
}
