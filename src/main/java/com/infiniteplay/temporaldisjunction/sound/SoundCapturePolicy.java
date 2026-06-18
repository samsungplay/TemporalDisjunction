package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class SoundCapturePolicy {
    private static final Set<Identifier> excludedSounds = ConcurrentHashMap.newKeySet();
    private static volatile Predicate<Identifier> additionalExclusion = id -> false;

    private SoundCapturePolicy() {
    }

    public static boolean shouldCapture(Identifier soundId, SoundSource source) {
        return source != SoundSource.UI
                && source != SoundSource.MUSIC
                && !excludedSounds.contains(soundId)
                && !additionalExclusion.test(soundId);
    }

    public static void exclude(Identifier soundId) {
        excludedSounds.add(soundId);
    }

    public static void setAdditionalExclusion(Predicate<Identifier> predicate) {
        additionalExclusion = predicate == null ? id -> false : predicate;
    }
}
