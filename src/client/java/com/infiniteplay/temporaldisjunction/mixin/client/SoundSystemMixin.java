package com.infiniteplay.temporaldisjunction.mixin.client;


import com.google.common.collect.Multimap;
import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.openal.AL10;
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

@Mixin(SoundSystem.class)
public abstract class SoundSystemMixin {

    @Shadow
    private int ticks;

    @Shadow
    @Final
    private List<TickableSoundInstance> soundsToPlayNextTick;


    @Shadow
    @Final
    private List<TickableSoundInstance> tickingSounds;

    @Shadow
    public abstract void stop();

    @Shadow
    public abstract void stop(SoundInstance soundInstance);

    @Shadow
    protected abstract float getAdjustedPitch(SoundInstance soundInstance);

    @Shadow
    protected abstract float getAdjustedVolume(SoundInstance soundInstance);

    @Shadow
    @Final
    private Map<SoundInstance, Channel.SourceManager> sources;


    @Shadow
    @Final
    private Map<SoundInstance, Integer> soundEndTicks;


    @Shadow
    @Final
    private static Marker MARKER;

    @Shadow
    @Final
    private Multimap<SoundCategory, SoundInstance> sounds;


    @Shadow
    private boolean started;


    @Shadow
    @Final
    private SoundListener listener;

    @Shadow
    @Final
    private List<SoundInstanceListener> listeners;

    @Shadow
    protected static boolean shouldRepeatInstantly(SoundInstance soundInstance) {
        return false;
    }


    @Shadow
    @Final
    private Channel channel;

    @Shadow
    @Final
    private SoundLoader soundLoader;

    @Shadow
    @Final
    private static Set<Identifier> UNKNOWN_SOUNDS;

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    @Final
    private SoundManager soundManager;

    @Shadow
    @Final
    private Map<SoundInstance, Integer> soundStartTicks;

    @Shadow
    public abstract SoundSystem.PlayResult play(SoundInstance sound);


    @Inject(at = @At(value = "HEAD"), method = "stop(Lnet/minecraft/client/sound/SoundInstance;)V")
    private void onStop(SoundInstance soundInstance, CallbackInfo info) {

        TemporalDisjunctionModClient.loopingSoundPrevIsRewindMap.remove(soundInstance);

        Sound sound = soundInstance.getSound();
        long[] startTime = TemporalDisjunctionModClient.soundForwardPointsMap.getOrDefault(soundInstance, new long[]{
                -5L
        });

        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));

        if (region != null && region.isRewind) {
            return;
        }

        if (this.started && sound != null && this.sources.get(soundInstance) != null && sound.isStreamed() && startTime[0] != -5L) {
            long stopTime = Util.getMeasuringTimeMs();
            long currentTime = stopTime - startTime[0];
            TemporalDisjunctionModClient.soundForwardPointsMap.remove(soundInstance);
            sources.get(soundInstance).run((source) -> {
                AudioStream stream = ((ISource) source).getStream();

                if (stream instanceof OggAudioStream || stream instanceof RepeatingAudioStream) {

                    try {
                        long fullTime = (long) (OggStreamDurationExtractor.getDuration(sound.getIdentifier(), stream) * 1000);

                        if (fullTime > 0) {
                            saveSound(soundInstance, 0, fullTime - (currentTime % fullTime));
                        }

                        TemporalDisjunctionMod.LOGGER.info("sound's full time(streamed) was; " + (fullTime / 1000.0) + " seconds, saved at " + currentTime);


                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                }

            });
        }

    }


    @Unique
    private void saveSound(SoundInstance soundInstance, long soundDuration, long soundDurationRemaining) {

        if (soundInstance == null || soundInstance.getSound() == null) return;
        Identifier id = soundInstance.getSound().getIdentifier();

        if (id.equals(ModSounds.cornerSound) || id.equals(ModSounds.linkSound) || id.equals(ModSounds.registerSound) || id.equals(ModSounds.timeManipulationSound) || id.equals(ModSounds.errorSound))
            return;

//        //TemporalDisjunctionMod.LOGGER.info(soundInstance.getId().toString() + ": soundDuration remaining = " + (float)soundDurationRemaining/1000.0f);


        TemporalDisjunctionModClient.packetExecutor.schedule(() -> {

            if (MinecraftClient.getInstance().world != null && MinecraftClient.getInstance().player != null) {


                ClientWorld world = MinecraftClient.getInstance().world;


                PacketByteBuf packet = PacketByteBufs.create();

                packet.writeString("sound");

                packet.writeUuid(MinecraftClient.getInstance().player.getUuid());

                packet.writeString(world.getRegistryKey().getValue().toString());


                Vec3d pos = new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ());


//                //TemporalDisjunctionMod.LOGGER.info("sound played : " + soundInstance.getId() +"sound duration: "+ ((float)(soundDuration)/1000.0f) + " seconds ," + soundInstance.getCategory() + "," + pos + "," + soundInstance.getClass().getName()) ;


                if (pos.x != 0 && pos.y != 0 && pos.z != 0) {

                    packet.writeDouble(pos.x);
                    packet.writeDouble(pos.y);
                    packet.writeDouble(pos.z);


                    packet.writeString(soundInstance.getClass().getName());

                    packet.writeIdentifier(soundInstance.getId());

                    packet.writeString(soundInstance.getCategory().getName());

                    packet.writeFloat(soundInstance.getVolume());

                    packet.writeFloat(soundInstance.getPitch());

                    packet.writeBoolean(soundInstance.isRepeatable());

                    packet.writeInt(soundInstance.getRepeatDelay());

                    packet.writeString(soundInstance.getAttenuationType().name());

                    packet.writeBoolean(soundInstance.isRelative());

                    packet.writeLong(soundDurationRemaining);


                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));


                }


            }

        }, soundDuration, TimeUnit.MILLISECONDS);


    }

    @Unique
    private ThreadLocal<DisjunctionField> field = new ThreadLocal<>();
    @Unique
    private ThreadLocal<Channel.SourceManager> sourceManager = new ThreadLocal<>();
    @Unique
    private ThreadLocal<SoundInstance> soundInstance = new ThreadLocal<>();


    @Inject(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/Channel$SourceManager;run(Ljava/util/function/Consumer;)V", shift = At.Shift.AFTER),
            locals = LocalCapture.CAPTURE_FAILSOFT
    )
    private void afterRunSource(SoundInstance soundInstance, CallbackInfoReturnable<SoundSystem.PlayResult> cir, WeightedSoundSet weightedSoundSet, Identifier identifier, Sound sound2, float f, float g, SoundCategory soundCategory, float h, float i, SoundInstance.AttenuationType attenuationType, boolean bl, boolean bl2, Vec3d vec3d, boolean bl3, boolean bl4, CompletableFuture completableFuture, Channel.SourceManager sourceManager) {
        DisjunctionField region = field.get();
        Sound sound = soundInstance.getSound();
        this.sourceManager.set(sourceManager);
        if (region != null && region.isRewind && sound != null) {
            if (sound.isStreamed()) {
                boolean finalBl2 = bl3;
                CompletableFuture.supplyAsync(() -> {
                    try {
                        InputStream inputStream = new FileInputStream("rewindSounds" + File.separator + soundInstance.getId().toString().replace("/", "_").replace(":", "_") + "_rewind.ogg");

                        return (AudioStream) (finalBl2 ? new RepeatingAudioStream(OggAudioStream::new, inputStream) : new OggAudioStream(inputStream));
                    } catch (IOException var5) {
                        throw new CompletionException(var5);
                    }
                }, Util.getMainWorkerExecutor()).thenAccept((audioStream) -> {
                    sourceManager.run((source) -> {

                        long soundStartPosition = TemporalDisjunctionModClient.soundSeekMap.getOrDefault(soundInstance, 0L);
                        TemporalDisjunctionModClient.soundSeekMap.remove(soundInstance);


                        int bufferSize = getBufferSize(audioStream.getFormat(), (int) (soundStartPosition / 1000 + 3.5));


                        if (soundStartPosition > 0) {

                            try {
                                audioStream.read(bufferSize);


                            } catch (IOException var4) {
                                LOGGER.error("Failed to read from audio stream", var4);
                            }
//
                        }

                        source.setStream(audioStream);

                        float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                        source.setPitch(pitch * region.getTimeMultiplier());

                        source.play();

//                                            TemporalDisjunctionMod.LOGGER.info("some streaming sound played (rewind), pos = " + soundStartPosition + " id=" + soundInstance.getId());

                        //i.e. sound began to rewind at this point
                        float timeMultiplier = region.getTimeMultiplier();
                        TemporalDisjunctionModClient.soundRewindPointsMap.put(soundInstance, new long[]{
                                Util.getMeasuringTimeMs(),
                                soundStartPosition,
                                (long) (timeMultiplier * 1000)
                        });
                    });
                });

            } else {
                Map<Identifier, CompletableFuture<StaticSound>> loadedSounds = ((ISoundLoader) this.soundLoader).getLoadedSounds();

                Identifier key = sound.getLocation();

                key = Identifier.of(key.toString() + "_rewind");


                loadedSounds.computeIfAbsent(key, (id) -> {
                    return CompletableFuture.supplyAsync(() -> {


                        try {
                            InputStream inputStream;

                            inputStream = new FileInputStream("rewindSounds" + File.separator + soundInstance.getId().toString().replace("/", "_").replace(":", "_") + "_rewind.ogg");


                            OggAudioStream oggStream = new OggAudioStream(inputStream);

                            StaticSound staticSound = new StaticSound(oggStream.readAll(), oggStream.getFormat());

                            return staticSound;

                        } catch (Exception e) {
                            e.printStackTrace();
                        }

                        return null;

                    });
                }).thenAccept((staticSound -> {
                    if (staticSound != null) {
                        sourceManager.run((source -> {
                            try {

                                ;
                                source.setBuffer(staticSound);


                                float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                                source.setPitch(pitch * region.getTimeMultiplier());


                                source.play();

                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }));
                    }

                }));

            }
        }
    }

    @ModifyArgs(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenAccept(Ljava/util/function/Consumer;)Ljava/util/concurrent/CompletableFuture;", ordinal = 0)
    )
    private void modifyPlayStaticSound(Args args) {


        Channel.SourceManager sourceManager = this.sourceManager.get();
        SoundInstance soundInstance = this.soundInstance.get();
        DisjunctionField region = this.field.get();
        if (region != null && region.isRewind) {
            return;
        }
        if (soundInstance.getCategory() == SoundCategory.UI || soundInstance.getCategory() == SoundCategory.MUSIC) {
            return;
        }
        if ((soundInstance.getId().equals(ModSounds.linkSound)
                || soundInstance.getId().equals(ModSounds.errorSound) || soundInstance.getId().equals(ModSounds.registerSound))
        ) {
            return;
        }
        Consumer<Object> consumer = (staticSound) -> {
            sourceManager.run((source) -> {
                source.setBuffer((StaticSound) staticSound);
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
                    //TemporalDisjunctionMod.LOGGER.info(" a looping sound !" + soundInstance.getId());
                }

                if (region != null) {
                    float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                    source.setPitch(pitch * region.getTimeMultiplier());
                }
                source.play();
            });
        };

        args.set(0, consumer);
    }

    @ModifyArgs(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenAccept(Ljava/util/function/Consumer;)Ljava/util/concurrent/CompletableFuture;", ordinal = 1)
    )
    private void modifyPlayStreamedSound(Args args) {
        Channel.SourceManager sourceManager = this.sourceManager.get();
        SoundInstance soundInstance = this.soundInstance.get();
        DisjunctionField region = this.field.get();
        if (region != null && region.isRewind) {
            return;
        }
        if (soundInstance.getCategory() == SoundCategory.UI || soundInstance.getCategory() == SoundCategory.MUSIC) {
            return;
        }
        if ((soundInstance.getId().equals(ModSounds.linkSound)
                || soundInstance.getId().equals(ModSounds.errorSound) || soundInstance.getId().equals(ModSounds.registerSound))
        ) {
            return;
        }
        Consumer<Object> consumer = (stream) -> {
            AudioStream audioStream = (AudioStream) stream;
            sourceManager.run((source) -> {

                long soundStartPosition = TemporalDisjunctionModClient.soundSeekMap.getOrDefault(soundInstance, 0L);
                TemporalDisjunctionModClient.soundSeekMap.remove(soundInstance);


                int bufferSize = getBufferSize(audioStream.getFormat(), (int) ((double) soundStartPosition / 1000 + 3.5));

                if (soundStartPosition > 0) {

                    try {
                        audioStream.read(bufferSize);

                    } catch (IOException var4) {
                        LOGGER.error("Failed to read from audio stream", var4);
                    }
//
                }

                source.setStream(audioStream);
                if (region != null) {
                    float pitch = AL10.alGetSourcef(((ISource) source).getPointer(), AL10.AL_PITCH);
                    source.setPitch(pitch * region.getTimeMultiplier());
                }

                source.play();

//                                            TemporalDisjunctionMod.LOGGER.info("some streaming sound played (forward), pos = " + soundStartPosition + " id=" + soundInstance.getId());

                //i.e. sound began to play forwards at this point
                float timeMultiplier = region != null ? region.getTimeMultiplier() : 1.0f;
                TemporalDisjunctionModClient.soundForwardPointsMap.put(soundInstance, new long[]{
                        Util.getMeasuringTimeMs(),
                        soundStartPosition,
                        (long) (timeMultiplier * 1000),
                });

            });
        };

        args.set(0, consumer);
    }


    @Inject(at = @At(value = "HEAD"), method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;")
    private void onPlay(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> info) {

        this.soundInstance.set(sound);
        Vec3d pos = new Vec3d(sound.getX(), sound.getY(), sound.getZ());
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(pos);
        field.set(region);
    }

    @Inject(at = @At(value = "RETURN"), method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;")
    private void onPlayEnd(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        field.remove();
        sourceManager.remove();
        soundInstance.remove();
    }


    private static int getBufferSize(AudioFormat format, int time) {
        return (int) ((float) (time * format.getSampleSizeInBits()) / 8.0F * (float) format.getChannels() * format.getSampleRate());
    }


    @WrapOperation(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/TickableSoundInstance;canPlay()Z")
    )
    private boolean modifyCanPlay(TickableSoundInstance tickableSoundInstance, Operation<Boolean> original) {
        Vec3d soundPos = new Vec3d(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ());
        if (!TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos)) {
            return true;
        }
        return original.call(tickableSoundInstance);
    }

    @WrapWithCondition(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/TickableSoundInstance;tick()V", ordinal = 0)
    )
    private boolean modifyTickableSoundInstanceTick(TickableSoundInstance tickableSoundInstance) {
        Vec3d soundPos = new Vec3d(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ());
        adjustableTickableSoundInstance.set(tickableSoundInstance);
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos);
    }

    @WrapOperation(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/TickableSoundInstance;isDone()Z")
    )
    private boolean modifyIsTickableSoundInstanceDone(TickableSoundInstance instance, Operation<Boolean> original) {
        Vec3d soundPos = new Vec3d(instance.getX(), instance.getY(), instance.getZ());

        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, soundPos) && original.call(instance);
    }

//    @WrapOperation(
//            method = "tick()V",
//            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundSystem;getAdjustedPitch(Lnet/minecraft/client/sound/SoundInstance;)F")
//    )
//    private float modifyAdjustedPitch(SoundSystem instance, SoundInstance sound, Operation<Float> original) {
//        Vec3d soundPos = new Vec3d(sound.getX(), sound.getY(), sound.getZ());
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
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundSystem;getAdjustedPitch(Lnet/minecraft/client/sound/SoundInstance;)F")
    )
    private float modifyAdjustedPitch(float original) {
        adjustedPitch.set(original);
        return original;
    }

    @ModifyExpressionValue(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundSystem;getAdjustedVolume(Lnet/minecraft/client/sound/SoundInstance;)F")
    )
    private float modifyAdjustedVolume(float original) {
        adjustedVolume.set(original);
        return original;
    }

    @WrapOperation(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/Channel$SourceManager;run(Ljava/util/function/Consumer;)V")
    )
    private void modifySourceRun(Channel.SourceManager instance, Consumer<Source> action, Operation<Void> original) {

        Map<SoundInstance, Boolean> prevRegionRewindMap = TemporalDisjunctionModClient.loopingSoundPrevIsRewindMap;
        final float volume = adjustedVolume.get();
        final float pitch = adjustedPitch.get();
        final SoundInstance soundInstance = adjustableTickableSoundInstance.get();
        adjustedPitch.remove();
        adjustedVolume.remove();
        adjustableTickableSoundInstance.remove();

        Consumer<Source> sourceConsumer = (source) -> {
            DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
            boolean currentRewind = field != null && field.isRewind;
            prevRegionRewindMap.putIfAbsent(soundInstance, currentRewind);
            //adjust tickable sound sources
            source.setVolume(volume);
            source.setPitch(pitch * (field == null ? 1.0f : field.getTimeMultiplier()));
            source.setPosition(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
            Sound sound = soundInstance.getSound();

            //rewind sound if must
            if (sound != null && soundInstance.isRepeatable() && currentRewind != prevRegionRewindMap.get(soundInstance)) {
                try {
                    if (currentRewind) {
                        Map<Identifier, CompletableFuture<StaticSound>> loadedSounds = ((ISoundLoader) this.soundLoader).getLoadedSounds();
                        Identifier key = sound.getLocation();
                        key = Identifier.of(key.toString() + "_rewind");
                        loadedSounds.computeIfAbsent(key, (key2) -> CompletableFuture.supplyAsync(() -> {
                            try {
                                FileInputStream inputStream = new FileInputStream("rewindSounds" + File.separator + soundInstance.getId().toString().replace("/", "_").replace(":", "_") + "_rewind.ogg");
                                OggAudioStream oggAudioStream = new OggAudioStream(inputStream);
                                StaticSound staticSound = new StaticSound(oggAudioStream.readAll(), oggAudioStream.getFormat());
                                return staticSound;
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                            return null;
                        }, Util.getDownloadWorkerExecutor())).thenAccept((staticSound) -> {
                            instance.run((source1) -> {
                                source1.stop();
                                source1.setBuffer(staticSound);
                                source1.setLooping(true);
                                source1.setVolume(volume);
                                source1.setPitch(pitch * (field == null ? 1.0f : field.getTimeMultiplier()));
                                source1.setPosition(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
                                source1.play();
                                TemporalDisjunctionMod.LOGGER.info("Rewound sound loop manually!");
                            });
                        });
                    } else {
                        this.soundLoader.loadStatic(sound.getLocation()).thenAccept((staticSound) -> {
                            instance.run((source1) -> {
                                source1.stop();
                                source1.setBuffer(staticSound);
                                source1.setLooping(true);
                                source1.setVolume(volume);
                                source1.setPitch(pitch * (field == null ? 1.0f : field.getTimeMultiplier()));
                                source1.setPosition(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
                                source1.play();
                                TemporalDisjunctionMod.LOGGER.info("Forwarded looping sound manually : " + soundInstance.getId());
                            });
                        });
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            prevRegionRewindMap.put(soundInstance, currentRewind);

        };

        original.call(instance, sourceConsumer);
    }

    @Unique
    private ThreadLocal<SoundInstance> tickSoundInstance = new ThreadLocal<>();

    @Inject(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map$Entry;getValue()Ljava/lang/Object;", ordinal = 0, shift = At.Shift.AFTER),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private void afterGetValue(CallbackInfo ci, Iterator iterator, Map.Entry<SoundInstance, Channel.SourceManager> entry) {
        tickSoundInstance.set(entry.getKey());

    }


    @Inject(at = @At(value = "RETURN"), method = "tick()V")
    private void onTickEnd(CallbackInfo ci) {
        tickSoundInstance.remove();
    }


    @ModifyExpressionValue(
            method = "tick()V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 1)
    )
    private int modifyGetTicks(int original) {
        SoundInstance tickableSoundInstance = tickSoundInstance.get();
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }

        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @ModifyExpressionValue(
            method = "tick()V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 2)
    )
    private int modifyGetTicks2(int original) {
        SoundInstance tickableSoundInstance = tickSoundInstance.get();
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @ModifyExpressionValue(
            method = "tick()V",
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;", ordinal = 2)
    )
    private Object modifyNext(Object original) {
        Map.Entry<SoundInstance, Integer> entry = (Map.Entry<SoundInstance, Integer>) original;
        tickSoundInstance.set(entry.getKey());
        return original;
    }

    @ModifyExpressionValue(
            method = "tick()V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD, ordinal = 3)
    )
    private int modifyGetTicks3(int original) {


        SoundInstance tickableSoundInstance = tickSoundInstance.get();


        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(tickableSoundInstance.getX(), tickableSoundInstance.getY(), tickableSoundInstance.getZ()));
        if (field == null) {
            return original;
        }


        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @Unique
    ThreadLocal<SoundInstance> delayedSoundInstance = new ThreadLocal<>();

    @Inject(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V",
            at = @At(value = "HEAD")
    )
    private void onPlayWithDelay(SoundInstance sound, int delay, CallbackInfo ci) {
        delayedSoundInstance.set(sound);
    }

    @ModifyExpressionValue(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks4(int original) {
        SoundInstance soundInstance = delayedSoundInstance.get();
        delayedSoundInstance.remove();
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @ModifyExpressionValue(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks5(int original) {
        SoundInstance soundInstance = this.soundInstance.get();
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }

    @Unique
    private ThreadLocal<SoundInstance> testedSoundInstance = new ThreadLocal<>();

    @Inject(
            at = @At(value = "HEAD"),
            method = "isPlaying"
    )
    private void onIsPlaying(SoundInstance sound, CallbackInfoReturnable<Boolean> cir) {
        testedSoundInstance.set(sound);
    }

    @ModifyExpressionValue(
            method = "isPlaying",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.GETFIELD)
    )
    private int modifyGetTicks6(int original) {
        SoundInstance soundInstance = testedSoundInstance.get();
        testedSoundInstance.remove();
        DisjunctionField field = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(new Vec3d(soundInstance.getX(), soundInstance.getY(), soundInstance.getZ()));
        if (field == null) {
            return original;
        }
        return ((DisjunctionFieldClient) field).soundTicks;
    }


    @WrapWithCondition(
            method = "tick()V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/sound/SoundSystem;ticks:I", opcode = Opcodes.PUTFIELD, ordinal = 0)
    )
    private boolean modifyIncrementTick(SoundSystem instance, int value) {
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
