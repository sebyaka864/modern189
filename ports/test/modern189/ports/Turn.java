package modern189.ports;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.client.Minecraft;

/** Lets the ports' tests share one start of the game: one at a time, in the same world, and the last closes it. */
public final class Turn {
    private static final Deque<Object> WAITING = new ArrayDeque<>();

    private Turn() {
    }

    public static void join(Object test) {
        WAITING.add(test);
    }

    public static boolean of(Object test) {
        return WAITING.peek() == test;
    }

    public static void done(Object test) {
        WAITING.remove(test);
        if (WAITING.isEmpty()) {
            Minecraft.getMinecraft().shutdown();
        }
    }
}
