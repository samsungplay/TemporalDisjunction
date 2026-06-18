package com.infiniteplay.temporaldisjunction.mixin.client;


import com.google.common.collect.Multimap;
import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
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
import org.objectweb.asm.Opcodes;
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
                TemporalDisjunctionMod.LOGGER.info(
                        "rewind_sound reverse_channel_started sound={} frameOffset={} looping={}",
                        sound.getPath(), frameOffset, soundInstance.isLooping()
                );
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
                if (!soundInstance.isRelative()) {
                    int pointer = ((ISource) source).getPointer();
                    int bufferID = AL10.alGetSourcei(pointer, AL10.AL_BUFFER);
                    int bufferSize = AL10.alGetBufferi(bufferID, AL10.AL_SIZE);
                    int frequency = AL10.alGetBufferi(bufferID, AL10.AL_FREQUENCY);
                    int channels = AL10.alGetBufferi(bufferID, AL10.AL_CHANNELS);
                    int bitsPerSample = AL10.alGetBufferi(bufferID, AL10.AL_BITS);

                    double duration = ((double) bufferSize) / (frequency * channels * ((float) bitsPerSample / (float) 8));


                    saveSound(soundInstance, (long) (duration * 1000), -1);

                } else {
                    //TemporalDisjunctionMod.LOGGER.info(" a looping sound !" + soundInstance.getIdentifier());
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
                        TemporalDisjunctionMod.LOGGER.info(
                                "rewind_sound reverse_stream_started sound={} frameOffset={}",
                                sound.getPath(), frameOffset
                        );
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
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);
        field.set(region);
        if (region != null && !region.isRewind
                && sound.isLooping() && !(sound instanceof SessionSoundInstance)) {
            info.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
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


    @WrapOperation(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;canPlaySound()Z")
    )
    private boolean modifyCanPlay(TickableSoundInstance tickableSoundInstance, Operation<Boolean> original) {
        Vec3 soundPos = new Vec3(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ());
        if (!TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos)) {
            return true;
        }
        return original.call(tickableSoundInstance);
    }

    @WrapWithCondition(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;tick()V", ordinal = 0)
    )
    private boolean modifyTickableSoundInstanceTick(TickableSoundInstance tickableSoundInstance) {
        Vec3 soundPos = new Vec3(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ());
        adjustableTickableSoundInstance.set(tickableSoundInstance);
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos);
    }

    @WrapOperation(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;isStopped()Z")
    )
    private boolean modifyIsTickableSoundInstanceDone(TickableSoundInstance instance, Operation<Boolean> original) {
        Vec3 soundPos = new Vec3(instance.getX(), instance.getY(), instance.getZ());

        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos) && original.call(instance);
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
    private ThreadLocal<Float> adjustedVolume = new ThreadLocal<>();
    @Unique
    private ThreadLocal<Float> adjustedPitch = new ThreadLocal<>();
    @Unique
    private ThreadLocal<SoundInstance> adjustableTickableSoundInstance = new ThreadLocal<>();


    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculatePitch(Lnet/minecraft/client/resources/sounds/SoundInstance;)F")
    )
    private float modifyAdjustedPitch(float original) {
        adjustedPitch.set(original);
        return original;
    }

    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F")
    )
    private float modifyAdjustedVolume(float original) {
        adjustedVolume.set(original);
        return original;
    }

    @WrapOperation(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/ChannelAccess$ChannelHandle;execute(Ljava/util/function/Consumer;)V")
    )
    private void modifySourceRun(ChannelAccess.ChannelHandle instance, Consumer<Channel> action, Operation<Void> original) {

        final Float adjustedVolumeValue = adjustedVolume.get();
        final Float adjustedPitchValue = adjustedPitch.get();
        final SoundInstance soundInstance = adjustableTickableSoundInstance.get();
        adjustedPitch.remove();
        adjustedVolume.remove();
        adjustableTickableSoundInstance.remove();
        if (soundInstance == null || adjustedVolumeValue == null || adjustedPitchValue == null) {
            original.call(instance, action);
            return;
        }
        final float volume = adjustedVolumeValue;
        final float pitch = adjustedPitchValue;

        Consumer<Channel> sourceConsumer = (source) -> {
            DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
            if (field != null && !field.isRewind
                    && soundInstance.isLooping() && !(soundInstance instanceof SessionSoundInstance)) {
                source.stop();
                return;
            }
            //adjust tickable sound sources
            source.setVolume(volume);
            source.setPitch(pitch * (field == null ? 1.0f : Math.abs(field.getTimeMultiplier())));
            source.setSelfPosition(new Vec3(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        };

        original.call(instance, sourceConsumer);
    }

    @Unique
    private ThreadLocal<SoundInstance> tickSoundInstance = new ThreadLocal<>();

    @Inject(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Ljava/util/Map$Entry;getValue()Ljava/lang/Object;", ordinal = 0, shift = At.Shift.AFTER),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private void afterGetValue(CallbackInfo ci, Iterator iterator, Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> entry) {
        tickSoundInstance.set(entry.getKey());

    }


    @Inject(at = @At(value = "RETURN"), method = "tickInGameSound")
    private void onTickEnd(CallbackInfo ci) {
        tickSoundInstance.remove();
        adjustedPitch.remove();
        adjustedVolume.remove();
        adjustableTickableSoundInstance.remove();
    }


    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD, ordinal = 0)
    )
    private int modifyGetTicks(int original) {
        SoundInstance tickableSoundInstance = tickSoundInstance.get();
        if (tickableSoundInstance == null) {
            return original;
        }
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }

        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD, ordinal = 1)
    )
    private int modifyGetTicks2(int original) {
        SoundInstance tickableSoundInstance = tickSoundInstance.get();
        if (tickableSoundInstance == null) {
            return original;
        }
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @Unique
    private static File temporaldisjunction$reversePath(Sound sound) throws IOException {
        return ReverseSoundCache.get(sound.getPath())
                .map(java.nio.file.Path::toFile)
                .orElseThrow(() -> new IOException("Reverse asset was not eagerly cached: " + sound.getPath()));
    }

    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 2)
    )
    private Object modifyNext(Object original) {
        Map.Entry<SoundInstance, Integer> entry = (Map.Entry<SoundInstance, Integer>) original;
        tickSoundInstance.set(entry.getKey());
        return original;
    }

    @ModifyExpressionValue(
            method = "tickInGameSound",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD, ordinal = 2)
    )
    private int modifyGetTicks3(int original) {


        SoundInstance tickableSoundInstance = tickSoundInstance.get();
        if (tickableSoundInstance == null) {
            return original;
        }


        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }


        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @Unique
    ThreadLocal<SoundInstance> delayedSoundInstance = new ThreadLocal<>();

    @Inject(
            method = "playDelayed",
            at = @At(value = "HEAD")
    )
    private void onPlayWithDelay(SoundInstance sound, int delay, CallbackInfo ci) {
        delayedSoundInstance.set(sound);
    }

    @ModifyExpressionValue(
            method = "playDelayed",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks4(int original) {
        SoundInstance soundInstance = delayedSoundInstance.get();
        delayedSoundInstance.remove();
        if (soundInstance == null) {
            return original;
        }
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @ModifyExpressionValue(
            method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks5(int original) {
        SoundInstance soundInstance = this.soundInstance.get();
        if (soundInstance == null) {
            return original;
        }
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @Unique
    private ThreadLocal<SoundInstance> testedSoundInstance = new ThreadLocal<>();

    @Inject(
            at = @At(value = "HEAD"),
            method = "isActive"
    )
    private void onIsPlaying(SoundInstance sound, CallbackInfoReturnable<Boolean> cir) {
        testedSoundInstance.set(sound);
    }

    @ModifyExpressionValue(
            method = "isActive",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks6(int original) {
        SoundInstance soundInstance = testedSoundInstance.get();
        testedSoundInstance.remove();
        if (soundInstance == null) {
            return original;
        }
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }


    @WrapWithCondition(
            method = "tickInGameSound",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sounds/SoundEngine;tickCount:I", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifyIncrementTick(SoundEngine instance, int value) {
        for (String dimension : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.keySet()) {
            TemporalDisjunctionUnitClient.dimensionRegionsClientMap.putIfAbsent(dimension, new ConcurrentHashMap<>());
            for (DisjunctionField field : TemporalDisjunctionUnitClient.dimensionRegionsClientMap.get(dimension).values()) {
                DisjunctionFieldClient clientField = (DisjunctionFieldClient) field;
                int renderCalls = clientField.renderCalls;
                if (TemporalDisjunctionMod.currentRenderK < Math.min(renderCalls, 20) && !clientField.isRewind) {
                    clientField.soundTicks++;
                }
            }
        }
        return TemporalDisjunctionMod.currentRenderK < TemporalDisjunctionMod.i;
    }


}
