package com.infiniteplay.temporaldisjunction.sound;

import net.minecraft.server.level.ServerLevel;

import java.util.stream.Stream;

@FunctionalInterface
public interface PersistentSoundProvider {
    Stream<DesiredSoundSession> collect(ServerLevel level);
}
