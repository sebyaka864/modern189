package modern189.fml;

import java.util.ArrayList;
import java.util.HashMap;

import gnu.trove.map.TIntObjectMap;
import gnu.trove.map.hash.TIntObjectHashMap;

/** What {@link FixesTransformer} puts into Chisels & Bits, whose blocks are 4096 bits each. */
public final class FixesBits {
    private static final int STATES = 65536;
    private static final Object NULL = new Object();

    private FixesBits() {
    }

    /** A flat piece of a chiseled block's surface, all of one kind; the mod's FaceRegion. */
    public interface Region {
        /** True when the other piece continued this one, which now covers both. */
        boolean joins(Object other);
    }

    /**
     * Joins the pieces of one plane. The mod began again at the first pair after every two it joined. Only the pairs with the
     * joined piece can have changed, so only those are asked again, in the same order: the same pieces come out, in the same places.
     */
    public static void join(ArrayList<Object> pieces) {
        for (int at = 0; at < pieces.size() - 1; ) {
            Region piece = (Region) pieces.get(at);
            int last = pieces.size() - 1, other = at + 1;
            while (other <= last && !piece.joins(pieces.get(other))) {
                other++;
            }
            if (other > last) {
                at++;
                continue;
            }
            drop(pieces, other);
            for (int before = 0; before < at; before++) {
                if (((Region) pieces.get(before)).joins(pieces.get(at))) {
                    drop(pieces, at);
                    at = before;
                    before = -1;
                }
            }
        }
    }

    private static void drop(ArrayList<Object> pieces, int at) {
        int last = pieces.size() - 1;
        pieces.set(at, pieces.get(last));
        pieces.remove(last);
    }

    /** What the mod knows of each block state, asked for every bit: read without a lock, from a list. */
    public static final class States<V> extends TIntObjectHashMap<V> {
        private volatile Object[] list = new Object[4096];

        @Override
        @SuppressWarnings("unchecked")
        public V get(int state) {
            if (state < 0 || state >= STATES) {
                synchronized (this) {
                    return super.get(state);
                }
            }
            Object[] now = list;
            Object known = state < now.length ? now[state] : null;
            return known == NULL ? null : (V) known;
        }

        @Override
        public boolean containsKey(int state) {
            if (state < 0 || state >= STATES) {
                synchronized (this) {
                    return super.containsKey(state);
                }
            }
            Object[] now = list;
            return state < now.length && now[state] != null;
        }

        @Override
        public synchronized V put(int state, V value) {
            if (state >= 0 && state < STATES) {
                Object[] now = list;
                if (state >= now.length) {
                    now = java.util.Arrays.copyOf(now, Integer.highestOneBit(state) * 2);
                }
                now[state] = value == null ? NULL : value;
                list = now;
            }
            return super.put(state, value);
        }

        @Override
        public synchronized V remove(int state) {
            if (state >= 0 && state < list.length) {
                list[state] = null;
            }
            return super.remove(state);
        }

        @Override
        public synchronized void clear() {
            super.clear();
            list = new Object[4096];
        }
    }

    public static <V> TIntObjectMap<V> states(TIntObjectMap<V> empty) {
        return new States<V>();
    }

    /** Filled by every thread that builds chunks: in a plain HashMap an answer could be lost, and the game crashed. */
    public static final class Shared<K, V> extends HashMap<K, V> {
        @Override
        public synchronized V get(Object key) {
            return super.get(key);
        }

        @Override
        public synchronized boolean containsKey(Object key) {
            return super.containsKey(key);
        }

        @Override
        public synchronized V put(K key, V value) {
            return super.put(key, value);
        }

        @Override
        public synchronized void clear() {
            super.clear();
        }
    }
}
