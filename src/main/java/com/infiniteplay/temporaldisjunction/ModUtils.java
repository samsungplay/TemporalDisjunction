package com.infiniteplay.temporaldisjunction;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.UUID;

public class ModUtils {

    public static long nextLong(long bound) {
        return (long) (Math.random() * (bound));
    }

    public static String toString(BlockPos pos) {
        return pos.getX() + "@" + pos.getY() + "@" + pos.getZ();
    }

    public static BlockPos fromString(String string) {
        String[] split = string.split("@");
        try {
            return new BlockPos(Integer.parseInt(split[0]), Integer.parseInt(split[1]), Integer.parseInt(split[2]));
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            return new BlockPos(0, 0, 0);
        }
    }

    public static void playSound(World world, SoundEvent sound, BlockPos pos) {
        if (world != null && !world.isClient())
            world.playSound(null, pos, sound, SoundCategory.PLAYERS, 1.0f, 1.0f);

    }

    public static boolean isUUID(String string) {
        try {
            UUID.fromString(string);
            return true;
        }
        catch (IllegalArgumentException e) {
            return false;
        }
    }


    public static float[] getRegionColorForTimeMultiplier(float multiplier, float maxVisualRange, float alpha) {
        alpha = Math.max(0f, Math.min(1f, alpha));

        maxVisualRange = Math.max(0.0001f, maxVisualRange);

        float[] color;

        if (multiplier == 1.0f) {
            color = new float[]{1f, 1f, 1f};
        } else if (multiplier >= 0f && multiplier < 1.0f) {
            float t = multiplier / 1.0f;
            color = lerpColor(new float[]{0f, 0.2f, 1f}, new float[]{1f, 1f, 1f}, t);
        } else if (multiplier > 1.0f) {
            float t = Math.min(1f, (multiplier - 1.0f) / (maxVisualRange - 1.0f));
            color = lerpColor(new float[]{1f, 1f, 1f}, new float[]{1f, 0.2f, 0f}, t);
        } else {
            float t = Math.min(1f, -multiplier / maxVisualRange);
            color = lerpColor(new float[]{1f, 1f, 1f}, new float[]{0f, 1f, 0f}, t);
        }


        return new float[]{color[0], color[1], color[2], alpha};
    }

    private static float[] lerpColor(float[] c1, float[] c2, float t) {
        float r = c1[0] + (c2[0] - c1[0]) * t;
        float g = c1[1] + (c2[1] - c1[1]) * t;
        float b = c1[2] + (c2[2] - c1[2]) * t;
        return new float[]{r, g, b};
    }
}
