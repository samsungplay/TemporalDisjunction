package com.infiniteplay.temporaldisjunction.mixin.client;


import com.google.common.collect.Multimap;
import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.*;
import net.minecraft.client.resources.sounds.*;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.slf4j.Logger;
import org.slf4j.Marker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import javax.sound.sampled.AudioFormat;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Mixin(SoundEngine.class)
public abstract class SoundSystemMixin {
    @Shadow
    private int tickCount;

    @Shadow
    @Final
    private List<TickableSoundInstance> queuedTickableSounds;


    @Shadow
    @Final
    private List<TickableSoundInstance> tickingSounds;


    @Shadow
    public abstract void stop(SoundInstance soundInstance);

    @Shadow
    private float calculatePitch(SoundInstance soundInstance) {
        return 0.0F;
    }

    @Shadow
    private float calculateVolume(SoundInstance soundInstance) {
        return 0.0F;
    }

    @Shadow
    @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;


    @Shadow
    @Final
    private Map<SoundInstance, Integer> soundDeleteTime;


    @Shadow
    @Final
    private static Marker MARKER;

    @Shadow
    @Final
    private Multimap<SoundSource, SoundInstance> instanceBySource;


    @Shadow
    private boolean loaded;


    @Shadow
    @Final
    private com.mojang.blaze3d.audio.Listener listener;

    @Shadow
    @Final
    private List<SoundEventListener> listeners;

    @Shadow
    private static boolean shouldLoopManually(SoundInstance soundInstance) {
        return false;
    }


    @Shadow
    @Final
    private ChannelAccess channelAccess;

    @Shadow
    @Final
    private SoundBufferLibrary soundBuffers;

    @Shadow
    @Final
    private static Set<Identifier> ONLY_WARN_ONCE;

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    @Final
    private SoundManager soundManager;

    @Shadow
    @Final
    private Map<SoundInstance, Integer> queuedSounds;

    @Shadow
    public abstract SoundEngine.PlayResult play(SoundInstance sound);


    @Inject(at = @At(value = "HEAD"), method = "stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V")
    private void onStop(SoundInstance soundInstance, CallbackInfo info) {
        // Authoritative persistent sessions own their lifecycle in ClientRewindSoundManager.
    }


    @Unique
    private void saveSound(SoundInstance soundInstance, long soundDuration, long soundDurationRemaining) {
        // Gameplay sounds are captured authoritatively on ServerLevel. Client reporting is intentionally disabled.
    }

    @Unique
    private ThreadLocal<DisjunctionField> field = new ThreadLocal<>();
    @Unique
    private ThreadLocal<ChannelAccess.ChannelHandle> sourceManager = new ThreadLocal<>();
    @Unique
    private ThreadLocal<SoundInstance> soundInstance = new ThreadLocal<>();


    @Inject(
            method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/ChannelAccess$ChannelHandle;execute(Ljava/util/function/Consumer;)V", shift = At.Shift.AFTER),
            locals = LocalCapture.CAPTURE_FAILSOFT
    )
    private void afterRunSource(SoundInstance soundInstance, CallbackInfoReturnable<SoundEngine.PlayResult> cir, WeighedSoundEvents weightedSoundSet, Identifier identifier, Sound sound2, float f, float g, SoundSource soundCategory, float h, float i, SoundInstance.Attenuation attenuationType, boolean bl, boolean bl2, Vec3 vec3d, boolean bl3, boolean bl4, CompletableFuture completableFuture, ChannelAccess.ChannelHandle sourceManager) {
        this.sourceManager.set(sourceManager);
    }

    @ModifyArgs(
            method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenAccept(Ljava/util/function/Consumer;)Ljava/util/concurrent/CompletableFuture;", ordinal = 0)
    )
    private void modifyPlaySoundBuffer(Args args) {


        ChannelAccess.ChannelHandle sourceManager = this.sourceManager.get();
        SoundInstance soundInstance = this.soundInstance.get();
        DisjunctionField region = this.field.get();
        if (sourceManager == null || soundInstance == null) {
            return;
        }
        RewindPlaybackSound managed =
                soundInstance instanceof RewindPlaybackSound rewindPlayback ? rewindPlayback : null;
        boolean reverseInField = managed == null && region != null && region.isRewind;
        if ((managed != null && managed.temporaldisjunction$isReverse()) || reverseInField) {
            Sound sound = soundInstance.getSound();
            if (sound == null) {
                return;
            }
            long frameOffset = managed == null ? 0L : managed.temporaldisjunction$frameOffset();
            Consumer<Object> reverseConsumer = ignored -> CompletableFuture.supplyAsync(() -> {
                try (InputStream input = new FileInputStream(temporaldisjunction$reversePath(sound))) {
                    JOrbisAudioStream stream = new JOrbisAudioStream(input);
                    return new SoundBuffer(stream.readAll(), stream.getFormat());
                } catch (IOException exception) {
                    throw new CompletionException(exception);
                }
            }, Util.ioPool()).thenAccept(reverseBuffer -> sourceManager.execute(source -> {
                if (soundInstance instanceof SessionSoundInstance sessionSound
                        && !ClientRewindSoundManager.isCurrentPlayback(sessionSound)) {
                    return;
                }
                source.attachStaticBuffer(reverseBuffer);
                AL10.alSourcei(
                        ((ISource) source).getPointer(),
                        AL11.AL_SAMPLE_OFFSET,
                        (int) Math.min(Integer.MAX_VALUE, frameOffset)
                );
                source.setLooping(soundInstance.isLooping());
                source.play();
            })).exceptionally(exception -> {
                LOGGER.error("Failed to attach reverse sound {}", sound.getPath(), exception);
                return null;
            });
            args.set(0, reverseConsumer);
            return;
        }
        if (soundInstance.getSource() == SoundSource.UI || soundInstance.getSource() == SoundSource.MUSIC) {
            return;
        }
        if ((soundInstance.getIdentifier().equals(ModSounds.linkSound)
                || soundInstance.getIdentifier().equals(ModSounds.errorSound) || soundInstance.getIdentifier().equals(ModSounds.registerSound))
        ) {
            return;
        }
        Consumer<Object> consumer = (staticSound) -> {
            sourceManager.execute((source) -> {
                if (soundInstance instanceof SessionSoundInstance sessionSound
                        && !ClientRewindSoundManager.isCurrentPlayback(sessionSound)) {
                    return;
                }
                source.attachStaticBuffer((SoundBuffer) staticSound);
                if (soundInstance instanceof RewindPlaybackSound playback) {
                    AL10.alSourcei(
                            ((ISource) source).getPointer(),
                            AL11.AL_SAMPLE_OFFSET,
                            (int) Math.min(Integer.MAX_VALUE, playback.temporaldisjunction$frameOffset())
                    );
                }
                if (region != null && !(soundInstance instanceof SessionSoundInstance)) {
                    float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                    source.setPitch(pitch * region.getTimeMultiplier());
                }
                source.play();
            });
        };

        args.set(0, consumer);
    }

    @ModifyArgs(
            method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenAccept(Ljava/util/function/Consumer;)Ljava/util/concurrent/CompletableFuture;", ordinal = 1)
    )
    private void modifyPlayStreamedSound(Args args) {
        ChannelAccess.ChannelHandle sourceManager = this.sourceManager.get();
        SoundInstance soundInstance = this.soundInstance.get();
        DisjunctionField region = this.field.get();
        if (sourceManager == null || soundInstance == null) {
            return;
        }
        RewindPlaybackSound managed =
                soundInstance instanceof RewindPlaybackSound rewindPlayback ? rewindPlayback : null;
        boolean reverseInField = managed == null && region != null && region.isRewind;
        if ((managed != null && managed.temporaldisjunction$isReverse()) || reverseInField) {
            Sound sound = soundInstance.getSound();
            if (sound == null) {
                return;
            }
            long frameOffset = managed == null ? 0L : managed.temporaldisjunction$frameOffset();
            Consumer<Object> reverseConsumer = forwardValue -> {
                if (forwardValue instanceof AudioStream forwardStream) {
                    try {
                        forwardStream.close();
                    } catch (IOException ignored) {
                    }
                }
                CompletableFuture.supplyAsync(() -> {
                    try {
                        InputStream input = new FileInputStream(temporaldisjunction$reversePath(sound));
                        return (AudioStream) (soundInstance.isLooping()
                                ? new LoopingAudioStream(JOrbisAudioStream::new, input)
                                : new JOrbisAudioStream(input));
                    } catch (IOException exception) {
                        throw new CompletionException(exception);
                    }
                }, Util.ioPool()).thenAccept(reverseStream -> {
                    if (soundInstance instanceof SessionSoundInstance sessionSound
                            && !ClientRewindSoundManager.isCurrentPlayback(sessionSound)) {
                        try {
                            reverseStream.close();
                        } catch (IOException ignored) {
                        }
                        return;
                    }
                    temporaldisjunction$skipFrames(
                            reverseStream,
                            frameOffset
                    );
                    sourceManager.execute(source -> {
                        if (soundInstance instanceof SessionSoundInstance sessionSound
                                && !ClientRewindSoundManager.isCurrentPlayback(sessionSound)) {
                            try {
                                reverseStream.close();
                            } catch (IOException ignored) {
                            }
                            return;
                        }
                        source.attachBufferStream(reverseStream);
                        source.play();
                    });
                }).exceptionally(exception -> {
                    LOGGER.error("Failed to attach reverse sound stream {}", sound.getPath(), exception);
                    return null;
                });
            };
            args.set(0, reverseConsumer);
            return;
        }
        if (soundInstance.getSource() == SoundSource.UI || soundInstance.getSource() == SoundSource.MUSIC) {
            return;
        }
        if ((soundInstance.getIdentifier().equals(ModSounds.linkSound)
                || soundInstance.getIdentifier().equals(ModSounds.errorSound) || soundInstance.getIdentifier().equals(ModSounds.registerSound))
        ) {
            return;
        }
        Consumer<Object> consumer = (stream) -> {
            AudioStream audioStream = (AudioStream) stream;
            sourceManager.execute((source) -> {
                if (soundInstance instanceof SessionSoundInstance sessionSound
                        && !ClientRewindSoundManager.isCurrentPlayback(sessionSound)) {
                    try {
                        audioStream.close();
                    } catch (IOException ignored) {
                    }
                    return;
                }

                long frameOffset = soundInstance instanceof RewindPlaybackSound playback
                        ? playback.temporaldisjunction$frameOffset() : 0L;
                temporaldisjunction$skipFrames(audioStream, frameOffset);

                source.attachBufferStream(audioStream);
                if (region != null && !(soundInstance instanceof SessionSoundInstance)) {
                    float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                    source.setPitch(pitch * region.getTimeMultiplier());
                }

                source.play();

//                                            TemporalDisjunctionMod.LOGGER.info("some streaming sound played (forward), pos = " + soundStartPosition + " id=" + soundInstance.getIdentifier());

            });
        };

        args.set(0, consumer);
    }


    @Inject(at = @At(value = "HEAD"), method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;", cancellable = true)
    private void onPlay(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> info) {

        this.soundInstance.set(sound);
        Vec3 pos = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        field.set(TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos));
    }

    @Inject(at = @At(value = "RETURN"), method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;")
    private void onPlayEnd(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        field.remove();
        sourceManager.remove();
        soundInstance.remove();
    }


    private static int getBufferSize(AudioFormat format, int time) {
        return (int) ((float) (time * format.getSampleSizeInBits()) / 8.0F * (float) format.getChannels() * format.getSampleRate());
    }

    @Unique
    private static void temporaldisjunction$skipFrames(AudioStream stream, long frames) {
        if (frames <= 0L) {
            return;
        }
        long bytesRemaining = frames * stream.getFormat().getFrameSize();
        try {
            while (bytesRemaining > 0L) {
                int request = (int) Math.min(bytesRemaining, 1_048_576L);
                java.nio.ByteBuffer skipped = stream.read(request);
                int read = skipped.remaining();
                if (read <= 0) {
                    break;
                }
                bytesRemaining -= read;
            }
        } catch (IOException exception) {
            LOGGER.error("Failed to seek authoritative sound stream", exception);
        }
    }


//    @WrapOperation(
//            method = "tickInGameSound",
//            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculatePitch(Lnet/minecraft/client/resources/sounds/SoundInstance;)F")
//    )
//    private float modifyAdjustedPitch(SoundSystem instance, SoundInstance sound, Operation<Float> original) {
//        Vec3 soundPos = new Vec3(sound.getX(), sound.getY(), sound.getZ());
//        DisjunctionField field = TemporalDisjunctionUnit.getDisjunctionFieldOfClient(soundPos);
//
//        return original.call(instance, sound) * (field == null ? 1.0f : field.getTimeMultiplier());
//    }

    @Unique
    private static File temporaldisjunction$reversePath(Sound sound) throws IOException {
        return ReverseSoundCache.get(sound.getPath())
                .map(java.nio.file.Path::toFile)
                .orElseThrow(() -> new IOException("Reverse asset was not eagerly cached: " + sound.getPath()));
    }
}
