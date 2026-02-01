package com.infiniteplay.temporaldisjunction;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class RewindEngine {

    public static Map<String, LRUMultiMap<MemoryBundle>> entireMap = new ConcurrentHashMap<>();

    public static int maxSaveTime = -1;

    public static int maxEntriesPerKey;

    public static MemoryBundle latestMemoryBundle;


    public static void remember(String dimension, long time, MemoryBundle memory) {

        if(maxSaveTime == -1) {
            return;
        }
        try {
            latestMemoryBundle = memory;
            entireMap.putIfAbsent(dimension, new LRUMultiMap<>(maxSaveTime, maxEntriesPerKey));
            LRUMultiMap<MemoryBundle> map = entireMap.get(dimension);
            map.put(time, memory);
        } catch (ArrayIndexOutOfBoundsException e) {

        }

    }

    //load & rewind here
    public static void load(String dimension, long time, DisjunctionField region) {


        LRUMultiMap<MemoryBundle> map = entireMap.get(dimension);

        if (map == null) return;

        BoundedConcurrentDeque<MemoryBundle> deque = map.get(time);

        if (deque == null) return;



        ObjectArrayList<MemoryBundle> toRemove = new ObjectArrayList<>();


        for (MemoryBundle memory : deque.getDeque()) {
            if (memory.rewind(TemporalDisjunctionMod.instance.serverInstance, region, time)) {
                toRemove.add(memory);
            }
        }
        if (!toRemove.isEmpty()) {
            deque.getDeque().removeAll(toRemove);
        }


    }


    public static long size() {

        long size = 0;

        for (String key : entireMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = entireMap.get(key);
            size += map.keyCount();
        }

        return size;
    }

    public static long totalSize() {
        long size = 0;

        for (String key : entireMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = entireMap.get(key);
            size += map.totalValueCount();
        }

        return size;
    }

    public static long averageSize() {
        long totalValueCount = 0;
        long totalKeyCount = 0;

        for (String key : entireMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = entireMap.get(key);
            totalValueCount += map.totalValueCount();
            totalKeyCount += map.keyCount();
        }

        return totalKeyCount == 0 ? 0 : totalValueCount / totalKeyCount;
    }

    public static void setMaxSaveTime(int seconds) {
        maxSaveTime = seconds * 20;
        Config.setMaxRewindSaveLimit(seconds);
        entireMap.clear();
    }

    public static void setMaxEntriesPerKey(int maxEntriesPerKey) {
        RewindEngine.maxEntriesPerKey = maxEntriesPerKey;
        Config.setMaxEventsPerTickLimit(maxEntriesPerKey);
        entireMap.clear();
    }
}
