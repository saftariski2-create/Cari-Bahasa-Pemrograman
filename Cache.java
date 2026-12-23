package caribahasa;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

/** Cache di memori dengan masa berlaku (TTL, detik). */
public final class Cache {

    private static final Map<String, Entry> STORE = new ConcurrentHashMap<>();

    private static final class Entry {
        final long expiresAt;
        final Object value;

        Entry(Object value, long ttlSeconds) {
            this.value = value;
            this.expiresAt = System.currentTimeMillis() + ttlSeconds * 1000L;
        }

        boolean expired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    private Cache() {
    }

    public static Object get(String key) {
        Entry e = STORE.get(key);
        if (e == null) return null;
        if (e.expired()) {
            STORE.remove(key);
            return null;
        }
        return e.value;
    }

    public static void set(String key, Object value, long ttlSeconds) {
        STORE.put(key, new Entry(value, ttlSeconds));
    }

    /** Ambil dari cache; kalau kosong/kadaluarsa, jalankan producer lalu simpan. */
    public static Object wrap(String key, long ttlSeconds, Callable<Object> producer) throws Exception {
        Object cached = get(key);
        if (cached != null) return cached;
        Object value = producer.call();
        if (value != null) set(key, value, ttlSeconds);
        return value;
    }

    public static int size() {
        return STORE.size();
    }

    public static void clear() {
        STORE.clear();
    }
}
