package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.mixin.client.IWeighedSoundEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class ReverseSoundCache {
    private static final String CONVERTER_VERSION = "frame-reversal-v2";
    private static final Path ROOT = FabricLoader.getInstance().getGameDir()
            .resolve("rewindSounds")
            .resolve(CONVERTER_VERSION);
    private static final Map<Identifier, CacheEntry> entries = new ConcurrentHashMap<>();
    private static final AtomicBoolean preparing = new AtomicBoolean();
    private static volatile boolean ready;

    private ReverseSoundCache() {
    }

    public static boolean isPreparing() {
        return preparing.get();
    }

    public static boolean isReady() {
        return ready;
    }

    public static Optional<Path> get(Identifier concreteResourcePath) {
        CacheEntry entry = entries.get(concreteResourcePath);
        return entry == null || entry.status != GenerationStatus.READY
                ? Optional.empty()
                : Optional.of(entry.generatedFile);
    }

    public static Optional<CacheEntry> getEntry(Identifier concreteResourcePath) {
        CacheEntry entry = entries.get(concreteResourcePath);
        return entry == null || entry.status != GenerationStatus.READY
                ? Optional.empty()
                : Optional.of(entry);
    }

    public static void prepareAll(
            Minecraft client,
            Runnable onStart,
            Consumer<Float> onProgress,
            Runnable onComplete
    ) {
        if (!preparing.compareAndSet(false, true)) {
            return;
        }
        ready = false;
        onStart.run();

        Thread.ofVirtual().name("rewind-sound-cache").start(() -> {
            try {
                Files.createDirectories(ROOT);
                List<Sound> sounds = discoverConcreteSounds(client);
                int total = Math.max(1, sounds.size());
                int complete = 0;
                entries.clear();

                for (Sound sound : sounds) {
                    prepare(client, sound);
                    complete++;
                    onProgress.accept(complete * 100.0F / total);
                }
                ready = true;
                long readyEntries = entries.values().stream()
                        .filter(entry -> entry.status == GenerationStatus.READY)
                        .count();
                TemporalDisjunctionMod.LOGGER.info(
                        "rewind_sound cache_ready ready={} failed={} total={}",
                        readyEntries, entries.size() - readyEntries, entries.size()
                );
            } catch (Exception exception) {
                TemporalDisjunctionMod.LOGGER.error("Failed to eagerly prepare reverse sound cache", exception);
            } finally {
                preparing.set(false);
                onComplete.run();
            }
        });
    }

    private static List<Sound> discoverConcreteSounds(Minecraft client) {
        Set<Identifier> seen = new HashSet<>();
        Set<Weighted<Sound>> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Sound> sounds = new ArrayList<>();
        for (Identifier soundEventId : client.getSoundManager().getAvailableSounds()) {
            WeighedSoundEvents event = client.getSoundManager().getSoundEvent(soundEventId);
            collect(event, seen, visited, sounds);
        }
        return sounds;
    }

    private static void collect(
            Weighted<Sound> weighted,
            Set<Identifier> seen,
            Set<Weighted<Sound>> visited,
            List<Sound> sounds
    ) {
        if (weighted == null || !visited.add(weighted)) {
            return;
        }
        if (weighted instanceof Sound sound) {
            if (seen.add(sound.getPath())) {
                sounds.add(sound);
            }
            return;
        }
        if (weighted instanceof WeighedSoundEvents event) {
            for (Weighted<Sound> child : ((IWeighedSoundEvents) event).temporaldisjunction$getEntries()) {
                collect(child, seen, visited, sounds);
            }
        }
    }

    private static void prepare(Minecraft client, Sound sound) {
        Identifier concretePath = sound.getPath();
        Optional<Resource> resource = client.getResourceManager().getResource(concretePath);
        if (resource.isEmpty()) {
            entries.put(concretePath, CacheEntry.failed(concretePath));
            return;
        }

        try {
            byte[] encoded;
            try (var input = resource.get().open()) {
                encoded = input.readAllBytes();
            }
            String fingerprint = sha256(
                    CONVERTER_VERSION.getBytes(StandardCharsets.UTF_8),
                    concretePath.toString().getBytes(StandardCharsets.UTF_8),
                    resource.get().sourcePackId().getBytes(StandardCharsets.UTF_8),
                    encoded
            );
            Path directory = ROOT.resolve(fingerprint.substring(0, 2)).resolve(fingerprint);
            Path output = directory.resolve("reverse.ogg");
            Path metadata = directory.resolve("metadata.properties");
            Files.createDirectories(directory);

            if (!Files.isRegularFile(output) || !Files.isRegularFile(metadata)) {
                Path temporaryBase = directory.resolve("reverse-" + Thread.currentThread().threadId() + ".tmp");
                IOUtil.RewindMetadata audioMetadata = IOUtil.rewindOggFile(
                        new ByteArrayInputStream(encoded),
                        temporaryBase.toString()
                );
                Path generated = Path.of(temporaryBase + "_rewind.ogg");
                atomicMove(generated, output);
                Files.deleteIfExists(Path.of(temporaryBase + ".pcm"));
                Files.deleteIfExists(Path.of(temporaryBase + ".wav"));
                writeMetadata(metadata, concretePath, fingerprint, audioMetadata);
            }

            Properties cachedMetadata = new Properties();
            try (var input = Files.newInputStream(metadata)) {
                cachedMetadata.load(input);
            }

            entries.put(concretePath, new CacheEntry(
                    concretePath,
                    fingerprint,
                    output,
                    GenerationStatus.READY,
                    Long.parseLong(cachedMetadata.getProperty("durationFrames")),
                    Float.parseFloat(cachedMetadata.getProperty("sampleRate")),
                    Integer.parseInt(cachedMetadata.getProperty("channels")),
                    Integer.parseInt(cachedMetadata.getProperty("frameSize"))
            ));
        } catch (Exception exception) {
            entries.put(concretePath, CacheEntry.failed(concretePath));
            TemporalDisjunctionMod.LOGGER.warn("Could not cache reverse sound {}", concretePath, exception);
        }
    }

    private static void writeMetadata(
            Path metadata,
            Identifier concretePath,
            String fingerprint,
            IOUtil.RewindMetadata audio
    ) throws IOException {
        Properties properties = new Properties();
        properties.setProperty("converterVersion", CONVERTER_VERSION);
        properties.setProperty("resource", concretePath.toString());
        properties.setProperty("fingerprint", fingerprint);
        properties.setProperty("durationFrames", Long.toString(audio.durationFrames()));
        properties.setProperty("sampleRate", Float.toString(audio.sampleRate()));
        properties.setProperty("channels", Integer.toString(audio.channels()));
        properties.setProperty("frameSize", Integer.toString(audio.frameSize()));
        Path temporary = metadata.resolveSibling(metadata.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(temporary)) {
            properties.store(output, "Temporal Disjunction reverse sound cache");
        }
        atomicMove(temporary, metadata);
    }

    private static void atomicMove(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String sha256(byte[]... values) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (byte[] value : values) {
                digest.update(value);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public enum GenerationStatus {
        READY,
        FAILED
    }

    public record CacheEntry(
            Identifier concreteResourcePath,
            String fingerprint,
            Path generatedFile,
            GenerationStatus status,
            long durationFrames,
            float sampleRate,
            int channels,
            int frameSize
    ) {
        private static CacheEntry failed(Identifier path) {
            return new CacheEntry(path, "", null, GenerationStatus.FAILED, 0L, 0.0F, 0, 0);
        }
    }
}
