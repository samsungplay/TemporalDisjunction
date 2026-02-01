package com.infiniteplay.temporaldisjunction;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

public class DisjunctionFieldIndex {
    private static final int CELL_SIZE = 32;

    // Spatial index: maps 2D grid cell keys to sets of DisjunctionFields
    private final ConcurrentMap<Long, Set<DisjunctionField>> spatialIndex = new ConcurrentHashMap<>();

    // Tracks which cells each region was inserted into (by region ID)
    private final ConcurrentMap<String, Set<Long>> regionCellMap = new ConcurrentHashMap<>();

    // Lock per region ID
    private final ConcurrentMap<String, Object> regionLocks = new ConcurrentHashMap<>();

    public void insert(DisjunctionField field) {
        Object lock = regionLocks.computeIfAbsent(field.id, k -> new Object());

        synchronized (lock) {
            Set<Long> cellKeys = computeTouchedCells(field.box);
            regionCellMap.put(field.id, cellKeys);

            for (Long key : cellKeys) {
                spatialIndex.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(field);
            }
        }
    }

    public void remove(DisjunctionField field) {
        Object lock = regionLocks.computeIfAbsent(field.id, k -> new Object());

        synchronized (lock) {
            Set<Long> cells = regionCellMap.remove(field.id);
            if (cells == null) return;

            for (Long cellKey : cells) {
                Set<DisjunctionField> fields = spatialIndex.get(cellKey);
                if (fields != null) {
                    fields.remove(field);
                    if (fields.isEmpty()) {
                        spatialIndex.remove(cellKey, Collections.emptySet());
                    }
                }
            }

            // Optional: clean up lock entry
            regionLocks.remove(field.id);
        }
    }

    public void update(DisjunctionField field) {
        Object lock = regionLocks.computeIfAbsent(field.id, k -> new Object());

        synchronized (lock) {
            // Use previous box to know what cells to remove from
            Set<Long> prevCells = regionCellMap.remove(field.id);
            if (prevCells != null) {
                for (Long cellKey : prevCells) {
                    Set<DisjunctionField> fields = spatialIndex.get(cellKey);
                    if (fields != null) {
                        fields.remove(field);
                        if (fields.isEmpty()) {
                            spatialIndex.remove(cellKey, Collections.emptySet());
                        }
                    }
                }
            }

            // Reinsert with new box
            Set<Long> newCells = computeTouchedCells(field.box);
            regionCellMap.put(field.id, newCells);
            for (Long key : newCells) {
                spatialIndex.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(field);
            }
        }
    }

    public List<DisjunctionField> query(Vec3d pos, String dimension) {
        long key = getCellKey(pos.x, pos.z);
        Set<DisjunctionField> candidates = spatialIndex.getOrDefault(key, Collections.emptySet());

        return candidates.stream()
                .filter(f -> f.dimension.equals(dimension) && f.contains(pos))
                .collect(Collectors.toList());
    }

    public List<DisjunctionField> queryIgnoreY(Vec3d pos, String dimension) {
        long key = getCellKey(pos.x, pos.z);
        Set<DisjunctionField> candidates = spatialIndex.getOrDefault(key, Collections.emptySet());

        return candidates.stream()
                .filter(f -> f.dimension.equals(dimension))
                .collect(Collectors.toList());
    }

    public void clear() {
        spatialIndex.clear();
        regionCellMap.clear();
        regionLocks.clear();
    }

    // --- Utility Methods ---

    private static Set<Long> computeTouchedCells(Box box) {
        int minX = (int) Math.floor(box.minX / CELL_SIZE);
        int maxX = (int) Math.floor(box.maxX / CELL_SIZE);
        int minZ = (int) Math.floor(box.minZ / CELL_SIZE);
        int maxZ = (int) Math.floor(box.maxZ / CELL_SIZE);

        Set<Long> keys = new HashSet<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                keys.add(getCellKey(x, z));
            }
        }
        return keys;
    }

    private static long getCellKey(double x, double z) {
        int cellX = (int) Math.floor(x / CELL_SIZE);
        int cellZ = (int) Math.floor(z / CELL_SIZE);
        return getCellKey(cellX, cellZ);
    }

    private static long getCellKey(int cellX, int cellZ) {
        return (((long) cellX) << 32) | (cellZ & 0xFFFFFFFFL);
    }

    public int size() {
        return spatialIndex.size() + regionCellMap.size() + regionLocks.size();
    }
}
