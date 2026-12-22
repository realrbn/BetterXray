package dev.betterxray.bundle;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Properties;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Unpacks the Better X-Ray build for the running loader and Minecraft version from the all-in-one jar.
 * {@code index.properties} (written by bundle/build.gradle.kts) maps {@code <loader>.<minecraft>} to the
 * nested jar and that jar's path to its SHA-256. Fabric does not need this: its loader picks the matching
 * nested jar from {@code fabric.mod.json} by itself.
 */
final class BundledBuild {
    static final String NAME = "Better X-Ray bundle";
    private static final Logger LOGGER = LoggerFactory.getLogger(NAME);
    private static final String INDEX = "/META-INF/betterxray/index.properties";

    private BundledBuild() {}

    /**
     * Returns the unpacked jar below {@code <game>/.cache/betterxray}. An unsupported Minecraft version gets
     * the newest build: its own dependency entry then makes the loader show its usual "requires Minecraft …" error.
     */
    static Path unpack(String loader, String minecraft, Path gameDir) throws IOException {
        Properties index = new Properties();
        try (InputStream in = open(INDEX)) {
            index.load(in);
        }
        String entry = index.getProperty(loader + "." + minecraft);
        if (entry == null) {
            entry = index.getProperty(loader + ".newest");
            LOGGER.error("No {} build for Minecraft {} in this jar", loader, minecraft);
        }
        String hash = index.getProperty(entry);
        Path cache = gameDir.resolve(".cache").resolve("betterxray");
        Path jar = cache.resolve(hash.substring(0, 16)).resolve(entry.substring(entry.lastIndexOf('/') + 1));
        if (!Files.isRegularFile(jar) || !hash.equals(sha256(jar))) {
            Files.createDirectories(jar.getParent());
            // Never leave a half-written jar under the final name (crash, second game instance).
            Path partial = Files.createTempFile(jar.getParent(), "unpack", ".tmp");
            try {
                try (InputStream in = open("/" + entry)) {
                    Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
                }
                Files.move(partial, jar, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(partial);
            }
        }
        deleteOthers(cache, jar.getParent());
        LOGGER.info("Using {} for {} {}", jar.getFileName(), loader, minecraft);
        return jar;
    }

    private static InputStream open(String path) throws IOException {
        InputStream in = BundledBuild.class.getResourceAsStream(path);
        if (in == null) throw new IOException("Missing " + path + " in the Better X-Ray jar");
        return in;
    }

    private static String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest)) {
                in.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Removes builds unpacked by earlier mod versions; files still in use by another instance stay. */
    private static void deleteOthers(Path cache, Path current) {
        try (Stream<Path> dirs = Files.list(cache)) {
            for (Path dir : dirs.filter(d -> !d.equals(current) && Files.isDirectory(d)).toList()) {
                try (Stream<Path> files = Files.list(dir)) {
                    for (Path file : files.toList()) Files.deleteIfExists(file);
                    Files.deleteIfExists(dir);
                } catch (IOException e) {
                    LOGGER.debug("Could not delete the old build {}", dir, e);
                }
            }
        } catch (IOException e) {
            LOGGER.debug("Could not list {}", cache, e);
        }
    }
}
