package com.infiniteplay.temporaldisjunction;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

public final class WorldBorderMemoryTracker {

    private static final Map<WorldBorder, ServerLevel> OWNERS = new WeakHashMap<>();

    private WorldBorderMemoryTracker() {
    }

    public static synchronized void register(ServerLevel level) {
        OWNERS.put(level.getWorldBorder(), level);
    }

    public static synchronized void unregister(ServerLevel level) {
        OWNERS.remove(level.getWorldBorder());
    }

    public static synchronized ServerLevel getOwner(WorldBorder worldBorder) {
        return OWNERS.get(worldBorder);
    }

    public static void rememberSetCenter(WorldBorder worldBorder, double oldCenterX, double oldCenterZ) {
        remember(worldBorder, "center", new Vec3(oldCenterX, 0.0D, oldCenterZ));
    }

    public static void rememberSetSize(WorldBorder worldBorder, double oldSize) {
        remember(worldBorder, "size", new Vec3(worldBorder.getCenterX(), 0.0D, worldBorder.getCenterZ()), oldSize);
    }

    public static void rememberLerpSize(WorldBorder worldBorder, double fromSize, double toSize, long lerpTime) {
        remember(
                worldBorder,
                "interpolate",
                new Vec3(worldBorder.getCenterX(), 0.0D, worldBorder.getCenterZ()),
                lerpTime,
                toSize,
                fromSize
        );
    }

    public static void rememberSetWarningTime(WorldBorder worldBorder, int oldWarningTime) {
        remember(worldBorder, "warningtime", new Vec3(worldBorder.getCenterX(), 0.0D, worldBorder.getCenterZ()), oldWarningTime);
    }

    public static void rememberSetWarningBlocks(WorldBorder worldBorder, int oldWarningBlocks) {
        remember(worldBorder, "warningblocks", new Vec3(worldBorder.getCenterX(), 0.0D, worldBorder.getCenterZ()), oldWarningBlocks);
    }

    private static void remember(WorldBorder worldBorder, String id, Vec3 pos, Object... content) {
        ServerLevel level = getOwner(worldBorder);
        if (level == null) {
            return;
        }

        String dimension = level.dimension().identifier().toString();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOfIgnoreY(pos, dimension);
        if (region != null && region.isRewind) {
            return;
        }

        long time = region == null ? level.getGameTime() : region.time;
        Object[] memoryContent = new Object[content.length + 3];
        memoryContent[0] = level.dimension();
        memoryContent[1] = id;
        memoryContent[2] = pos;
        System.arraycopy(content, 0, memoryContent, 3, content.length);
        RewindEngine.remember(dimension, time, new MemoryBundle(MemoryBundle.MemoryType.WORLD_BORDER_UPDATE, memoryContent));
    }
}
