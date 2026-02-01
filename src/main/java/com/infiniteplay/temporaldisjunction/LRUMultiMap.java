package com.infiniteplay.temporaldisjunction;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedList;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.locks.ReentrantLock;

public class LRUMultiMap<T> {
    private final int maxKeys;
    private final Long2ObjectLinkedOpenHashMap<BoundedConcurrentDeque<T>> map;
    private final ReentrantLock lock = new ReentrantLock();
    private final int maxEntriesPerKey;

    public LRUMultiMap(int maxKeys, int maxEntriesPerKey) {
        this.maxKeys = maxKeys;
        this.map = new Long2ObjectLinkedOpenHashMap<>(16,0.75f);
        this.maxEntriesPerKey = maxEntriesPerKey;
    }

    public void forEach(long key) {

    }

    public void put(long key, T value) {
        lock.lock();
        try {
            BoundedConcurrentDeque<T> deque = map.computeIfAbsent(key, k -> new BoundedConcurrentDeque<>(maxEntriesPerKey));

            deque.addFirst(value);

            if (map.size() > maxKeys) {
                long oldestKey = map.firstLongKey();
                map.remove(oldestKey);
            }


        }
        finally {
            lock.unlock();
        }
    }


    public BoundedConcurrentDeque<T> get(long key) {
        lock.lock();
        try {
            return map.get(key);
        }
        finally {
            lock.unlock();
        }
    }

    public boolean containsKey(long key) {
        lock.lock();
        try {
            return map.containsKey(key);
        }
        finally {
            lock.unlock();
        }
    }

    public void clear() {
        lock.lock();
        try {
            map.clear();
        }
        finally {
            lock.unlock();
        }
    }

    public int keyCount() {
        lock.lock();
        try {
            return map.size();
        }
        finally {
            lock.unlock();
        }
    }

    public long totalValueCount() {
        lock.lock();
        try {
            return map.values().stream().mapToLong(BoundedConcurrentDeque::size).sum();
        }
        finally {
            lock.unlock();
        }
    }



}
