package yalter.mousetweaks;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.Properties;

import net.minecraftforge.common.config.Config;

/**
 * Filled in by modern189's Forge. Another Forge ignores the annotations, and the file of the old Mouse Tweaks is all
 * there is. That file is only read: its values are where the settings start from.
 */
@Config(modid = MouseTweaks.MODID, name = "mouse_tweaks")
public final class TweakConfig {
    private static final Properties OLD = read(new File("config", "MouseTweaks.cfg"));

    @Config.Name("Right drag")
    @Config.Comment("Hold the right button and drag an item: one goes in each slot, and again when you pass a second time.")
    public static boolean rightDrag = was("RMBTweak");

    @Config.Name("Left drag with an item")
    @Config.Comment("Hold the left button with an item and drag: the same items join the ones you hold. With shift, they move to the other inventory.")
    public static boolean leftDragWithItem = was("LMBTweakWithItem");

    @Config.Name("Left drag without an item")
    @Config.Comment("Hold shift and the left button and drag: every item you pass moves to the other inventory.")
    public static boolean leftDragWithoutItem = was("LMBTweakWithoutItem");

    @Config.Name("Wheel")
    @Config.Comment("Scroll over an item: down moves it to the other inventory one by one, up brings it back.")
    public static boolean wheel = was("WheelTweak");

    @Config.Name("Wheel and shift")
    @Config.Comment("When the wheel moves items.")
    public static WithShift wheelWithShift = WithShift.ALWAYS;

    @Config.Name("Wheel takes from")
    @Config.Comment("Which slot of the other inventory the wheel takes from.")
    public static Order wheelOrder = "0".equals(OLD.getProperty("WheelSearchOrder")) ? Order.FIRST_SLOT : Order.LAST_SLOT;

    @Config.Name("Wheel direction")
    @Config.Comment("BY_POSITION: items go the way you scroll, to the inventory above or below.")
    public static Direction wheelDirection = Direction.DOWN_MOVES_AWAY;

    @Config.Name("One item at a time")
    @Config.Comment("For a touchpad or a wheel that moves too many items at once.")
    public static boolean oneItem = false;

    public enum WithShift {
        ALWAYS, ONLY_WITH_SHIFT, ONLY_WITHOUT_SHIFT
    }

    public enum Order {
        FIRST_SLOT, LAST_SLOT
    }

    public enum Direction {
        DOWN_MOVES_AWAY, UP_MOVES_AWAY, BY_POSITION, BY_POSITION_INVERTED
    }

    private TweakConfig() {
    }

    private static boolean was(String name) {
        return !"0".equals(OLD.getProperty(name));
    }

    static Properties read(File file) {
        Properties old = new Properties();
        if (file.isFile()) {
            try (Reader in = new FileReader(file)) {
                old.load(in);
            } catch (IOException | IllegalArgumentException e) {
                old.clear();
            }
        }
        return old;
    }
}
