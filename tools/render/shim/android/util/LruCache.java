package android.util;
public class LruCache<K, V> { private final java.util.LinkedHashMap<K, V> m = new java.util.LinkedHashMap<>(16, 0.75f, true); public LruCache(int max) {}
 protected int sizeOf(K k, V v) { return 1; } public V get(K k) { return m.get(k); } public V put(K k, V v) { return m.put(k, v); } public void evictAll() { m.clear(); } public V remove(K k){return m.remove(k);} }
