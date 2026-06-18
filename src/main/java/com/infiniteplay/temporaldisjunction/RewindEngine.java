package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.sound.ServerSoundTimeline;
import com.infiniteplay.temporaldisjunction.sound.ServerLevelEventTimeline;
import com.infiniteplay.temporaldisjunction.sound.ServerSoundSessionTimeline;
import com.infiniteplay.temporaldisjunction.sound.ServerAuxiliarySoundTimeline;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class RewindEngine {

    public static Map<String, LRUMultiMap<MemoryBundle>> entireMap = new ConcurrentHashMap<>();
    public static Map<String, LRUMultiMap<MemoryBundle>> globalMap = new ConcurrentHashMap<>();

    public static int maxSaveTime = -1;

    public static int maxEntriesPerKey;

    public static MemoryBundle latestMemoryBundle;

    private static final AtomicLong nextSequence = new AtomicLong();
    private static final ThreadLocal<Boolean> replaying = ThreadLocal.withInitial(() -> false);

    public static boolean isReplaying() {
        return replaying.get();
    }

    public static void remember(String dimension, long time, MemoryBundle memory) {

        if(maxSaveTime == -1) {
            return;
        }
        try {
            memory.setRewindSequence(nextSequence.incrementAndGet());
            latestMemoryBundle = memory;
            entireMap.putIfAbsent(dimension, new LRUMultiMap<>(maxSaveTime, maxEntriesPerKey));
            LRUMultiMap<MemoryBundle> map = entireMap.get(dimension);
            map.put(time, memory);
        } catch (ArrayIndexOutOfBoundsException e) {

        }

    }

    public static void rememberGlobal(String dimension, long time, MemoryBundle memory) {
        if (maxSaveTime == -1) {
            return;
        }

        memory.setRewindSequence(nextSequence.incrementAndGet());
        latestMemoryBundle = memory;
        globalMap.putIfAbsent(dimension, new LRUMultiMap<>(maxSaveTime, maxEntriesPerKey));
        globalMap.get(dimension).put(time, memory);
    }

    //load & rewind here
    public static void load(String dimension, long time, DisjunctionField region) {
        region.beginRewindStep();
        long crossedTime = time + 1L;
        ServerSoundTimeline.replayCrossing(dimension, crossedTime, region);
        ServerParticleTimeline.replayCrossing(dimension, crossedTime, region);
        ServerLevelEventTimeline.replayCrossing(dimension, crossedTime, region);
        ServerSoundSessionTimeline.replayCrossing(dimension, region.id, crossedTime);

        BoundedConcurrentDeque<MemoryBundle> localDeque = getDeque(entireMap, dimension, time);
        BoundedConcurrentDeque<MemoryBundle> globalDeque = getDeque(globalMap, dimension, time);
        ObjectArrayList<ReplayEntry> entries = new ObjectArrayList<>();
        if (localDeque != null) {
            for (MemoryBundle memory : localDeque.getDeque()) {
                entries.add(new ReplayEntry(memory, true));
            }
        }
        if (globalDeque != null) {
            for (MemoryBundle memory : globalDeque.getDeque()) {
                entries.add(new ReplayEntry(memory, false));
            }
        }
        entries.sort(Comparator.comparingLong((ReplayEntry entry) ->
                entry.memory().getRewindSequence()).reversed());

        ObjectArrayList<MemoryBundle> localToRemove = new ObjectArrayList<>();
        replaying.set(true);
        try {
            for (ReplayEntry entry : entries) {
                if (entry.memory().rewind(TemporalDisjunctionMod.instance.serverInstance, region, time)
                        && entry.local()) {
                    localToRemove.add(entry.memory());
                }
            }
        } finally {
            replaying.set(false);
        }
        if (localDeque != null && !localToRemove.isEmpty()) {
            localDeque.getDeque().removeAll(localToRemove);
        }
        ServerAuxiliarySoundTimeline.replayCrossing(dimension, crossedTime, region);

        region.endRewindStep();
    }

    private static BoundedConcurrentDeque<MemoryBundle> getDeque(
            Map<String, LRUMultiMap<MemoryBundle>> maps,
            String dimension,
            long time
    ) {
        LRUMultiMap<MemoryBundle> map = maps.get(dimension);
        return map == null ? null : map.get(time);
    }

    private record ReplayEntry(MemoryBundle memory, boolean local) {
    }

    public static void clear() {
        entireMap.clear();
        globalMap.clear();
        ServerSoundTimeline.clear();
        ServerParticleTimeline.clear();
        ServerLevelEventTimeline.clear();
        ServerSoundSessionTimeline.clear();
        ServerAuxiliarySoundTimeline.clear();
    }
    public static long size() {

        long size = 0;

        for (String key : entireMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = entireMap.get(key);
            size += map.keyCount();
        }
//        for (String key : globalMap.keySet()) {
//            size += globalMap.get(key).keyCount();
//        }

        return size;
    }

    public static long totalSize() {
        long size = 0;

        for (String key : entireMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = entireMap.get(key);
            size += map.totalValueCount();
        }
        for (String key : globalMap.keySet()) {
            size += globalMap.get(key).totalValueCount();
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
        for (String key : globalMap.keySet()) {
            LRUMultiMap<MemoryBundle> map = globalMap.get(key);
            totalValueCount += map.totalValueCount();
            totalKeyCount += map.keyCount();
        }

        return totalKeyCount == 0 ? 0 : totalValueCount / totalKeyCount;
    }

    public static void setMaxSaveTime(int seconds) {
        maxSaveTime = seconds * 20;
        Config.setMaxRewindSaveLimit(seconds);
        clear();
    }

    public static void setMaxEntriesPerKey(int maxEntriesPerKey) {
        RewindEngine.maxEntriesPerKey = maxEntriesPerKey;
        Config.setMaxEventsPerTickLimit(maxEntriesPerKey);
        clear();
    }
}
