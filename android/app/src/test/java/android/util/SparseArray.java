// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package android.util;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

/**
 * Unit tests only (never in the app): a working stand-in for Android's SparseArray, whose JVM stub
 * always reports size 0. Media3's Matroska extractor keeps its tracks in one.
 */
public class SparseArray<E> implements Cloneable {
    private final TreeMap<Integer, E> map = new TreeMap<>();

    public SparseArray() {}

    public SparseArray(int initialCapacity) {}

    public E get(int key) { return map.get(key); }

    public E get(int key, E valueIfKeyNotFound) { return map.containsKey(key) ? map.get(key) : valueIfKeyNotFound; }

    public void put(int key, E value) { map.put(key, value); }

    public void append(int key, E value) { map.put(key, value); }

    public void remove(int key) { map.remove(key); }

    public void delete(int key) { map.remove(key); }

    public boolean contains(int key) { return map.containsKey(key); }

    public int size() { return map.size(); }

    public void clear() { map.clear(); }

    public int keyAt(int index) { return new ArrayList<>(map.keySet()).get(index); }

    public E valueAt(int index) { return new ArrayList<>(map.values()).get(index); }

    public int indexOfKey(int key) {
        int i = 0;
        for (Map.Entry<Integer, E> entry : map.entrySet()) {
            if (entry.getKey() == key) return i;
            i++;
        }
        return -1;
    }
}
