package squeek.appleskin;

import net.minecraftforge.common.config.Config;

/** Filled in by modern189's Forge. Another Forge ignores the annotations, and the defaults below apply. */
@Config(modid = AppleSkin.MODID)
public final class SkinConfig {
    @Config.Name("Saturation")
    @Config.Comment("Outlines the hunger bar with the saturation you have.")
    public static boolean saturation = true;

    @Config.Name("Food in hand")
    @Config.Comment("The food you hold blinks on the hunger bar, as much as eating it would add.")
    public static boolean heldFood = true;

    @Config.Name("Exhaustion")
    @Config.Comment("Fills up behind the hunger bar until the next point is lost. On a server, it needs the mod there too.")
    public static boolean exhaustion = true;

    @Config.Name("Food tooltips")
    @Config.Comment("Shows hunger and saturation under the tooltip of food.")
    public static Tooltips tooltips = Tooltips.ALWAYS;

    @Config.Name("F3 screen")
    @Config.Comment("Adds a line with hunger, saturation and exhaustion.")
    public static boolean debugScreen = true;

    public enum Tooltips {
        ALWAYS, WITH_SHIFT, NEVER
    }

    private SkinConfig() {
    }
}
