package modern189.fml;

import java.util.HashSet;
import java.util.Set;

/**
 * modern189's own features must never take the game down: when one fails (usually because another mod changed the
 * screen or class it works on), the failure is logged once, with its stack trace, and the game goes on without it.
 */
final class Failures {
    private static final Set<String> reported = new HashSet<String>();

    private Failures() {
    }

    static synchronized void report(String feature, Throwable e) {
        if (reported.add(feature)) {
            System.out.println("[modern189] " + feature + " skipped: " + e);
            e.printStackTrace(System.out);
        }
    }
}
