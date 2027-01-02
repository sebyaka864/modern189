package modern189.fml;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** What {@link FixesTransformer} puts in place of the lists of Blood Magic that only grew. */
public final class FixesMaps {
    private FixesMaps() {
    }

    /** Forgets what nobody uses any more, and may be used by the game and its server at once. The fields ask for a HashMap. */
    public static final class Passing<K, V> extends HashMap<K, V> {
        private final Map<K, V> known = Collections.synchronizedMap(new WeakHashMap<K, V>());

        @Override
        public V get(Object key) {
            return known.get(key);
        }

        @Override
        public boolean containsKey(Object key) {
            return known.containsKey(key);
        }

        @Override
        public V put(K key, V value) {
            return known.put(key, value);
        }

        @Override
        public V remove(Object key) {
            return known.remove(key);
        }

        @Override
        public void clear() {
            known.clear();
        }

        @Override
        public int size() {
            return known.size();
        }

        @Override
        public boolean isEmpty() {
            return known.isEmpty();
        }

        @Override
        public Set<K> keySet() {
            return known.keySet();
        }

        @Override
        public Collection<V> values() {
            return known.values();
        }

        @Override
        public Set<Map.Entry<K, V>> entrySet() {
            return known.entrySet();
        }
    }

    /**
     * By dimension, and for each server its own: one world's entries were taken for the next one's. A world that is closed still
     * saves while the next one loads, so it goes by the server's thread; any other thread sees the newest server's.
     */
    public static final class PerServer<V> extends ConcurrentHashMap<Integer, V> {
        private final Map<Thread, Map<Object, V>> servers = new WeakHashMap<Thread, Map<Object, V>>();
        private Map<Object, V> newest = new ConcurrentHashMap<Object, V>();

        private synchronized Map<Object, V> mine() {
            Thread thread = Thread.currentThread();
            if (!"Server thread".equals(thread.getName())) {
                return newest;
            }
            Map<Object, V> own = servers.get(thread);
            if (own == null) {
                own = new ConcurrentHashMap<Object, V>();
                servers.put(thread, own);
                newest = own;
            }
            return own;
        }

        @Override
        public V get(Object dimension) {
            return mine().get(dimension);
        }

        @Override
        public boolean containsKey(Object dimension) {
            return mine().containsKey(dimension);
        }

        @Override
        public V put(Integer dimension, V value) {
            return mine().put(dimension, value);
        }

        @Override
        public V remove(Object dimension) {
            return mine().remove(dimension);
        }
    }
}
