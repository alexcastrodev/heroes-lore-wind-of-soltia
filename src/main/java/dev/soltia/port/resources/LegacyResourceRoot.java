package dev.soltia.port.resources;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

public final class LegacyResourceRoot {
    private static final String CLASSPATH_PREFIX = "legacy/";

    private LegacyResourceRoot() {
    }

    public static LegacyResourceRoot of(Path ignoredFallback) {
        return new LegacyResourceRoot();
    }

    public static LegacyResourceRoot discover(Path ignoredStart) {
        return new LegacyResourceRoot();
    }

    public Path rootPath() {
        return null;
    }

    public boolean exists(String relativePath) {
        try (InputStream stream = classpathStream(sanitize(relativePath))) {
            return stream != null;
        } catch (IOException ignored) {
            return false;
        }
    }

    public byte[] readBytes(String relativePath) throws IOException {
        String sanitized = sanitize(relativePath);
        try (InputStream stream = classpathStream(sanitized)) {
            if (stream == null) {
                throw new IOException("Legacy resource not found on classpath: " + sanitized);
            }
            return readAll(stream);
        }
    }

    public Optional<byte[]> readBytesIfPresent(String relativePath) throws IOException {
        if (!exists(relativePath)) {
            return Optional.empty();
        }
        return Optional.of(readBytes(relativePath));
    }

    public InputStream openStream(String relativePath) throws IOException {
        String sanitized = sanitize(relativePath);
        InputStream stream = classpathStream(sanitized);
        if (stream == null) {
            throw new IOException("Legacy resource not found on classpath: " + sanitized);
        }
        return stream;
    }

    public Path resolve(String relativePath) {
        throw new UnsupportedOperationException(
            "Legacy resources are read from the classpath; use openStream/readBytes instead: " + relativePath
        );
    }

    private static InputStream classpathStream(String sanitized) {
        ClassLoader loader = LegacyResourceRoot.class.getClassLoader();
        InputStream stream = loader.getResourceAsStream(CLASSPATH_PREFIX + sanitized);
        if (stream != null) {
            return stream;
        }
        return LegacyResourceRoot.class.getResourceAsStream("/" + CLASSPATH_PREFIX + sanitized);
    }

    private static String sanitize(String relativePath) {
        Objects.requireNonNull(relativePath, "relativePath");
        return relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;
    }

    private static byte[] readAll(InputStream stream) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(Math.max(256, stream.available()));
        byte[] chunk = new byte[8192];
        int read;
        while ((read = stream.read(chunk)) >= 0) {
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }
}
