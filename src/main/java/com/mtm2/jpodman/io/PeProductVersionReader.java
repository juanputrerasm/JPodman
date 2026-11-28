package com.mtm2.jpodman.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Reads the ProductVersion string of a PE executable's version resource without the
 * Windows API, so the engine can be told apart on any platform. The resource stores
 * each string as a UTF-16LE key, its terminator, padding to a 32-bit boundary and the
 * UTF-16LE value; the last {@code ProductVersion} key in the file is taken.
 */
public final class PeProductVersionReader {
    private static final long MAX_FILE_SIZE = 64L * 1024 * 1024;
    private static final int MAX_VALUE_CHARS = 64;
    private static final byte[] KEY = "ProductVersion\0".getBytes(StandardCharsets.UTF_16LE);

    private PeProductVersionReader() {}

    public static Optional<String> readProductVersion(Path executable) {
        try {
            if (!Files.isRegularFile(executable) || Files.size(executable) > MAX_FILE_SIZE) {
                return Optional.empty();
            }
            return fromBytes(Files.readAllBytes(executable));
        } catch (IOException | RuntimeException ex) {
            return Optional.empty();
        }
    }

    public static Optional<String> fromBytes(byte[] bytes) {
        int index = lastIndexOf(bytes, KEY);
        if (index < 0) {
            return Optional.empty();
        }
        int position = index + KEY.length;
        while (position + 1 < bytes.length && bytes[position] == 0 && bytes[position + 1] == 0) {
            position += 2;
        }
        StringBuilder value = new StringBuilder();
        while (position + 1 < bytes.length && value.length() < MAX_VALUE_CHARS) {
            char c = (char) ((bytes[position] & 0xFF) | ((bytes[position + 1] & 0xFF) << 8));
            if (c == 0) {
                break;
            }
            value.append(c);
            position += 2;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }

    private static int lastIndexOf(byte[] bytes, byte[] needle) {
        outer:
        for (int i = bytes.length - needle.length; i >= 0; i--) {
            for (int j = 0; j < needle.length; j++) {
                if (bytes[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
