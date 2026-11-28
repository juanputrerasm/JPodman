package com.mtm2.jpodman.io;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/** Extracts display names from MTM and Evo .SIT/.SI2/.SI3 track files (one text format). */
public final class SitTrackNameParser {
    private static final String TRACK_NAME_LABEL = "Race Track Name";
    private static final byte[] TRAXXV1 = "TRAXXV1".getBytes(StandardCharsets.ISO_8859_1);
    private static final byte[] TRAXXV2 = "TRAXXV2".getBytes(StandardCharsets.ISO_8859_1);

    private SitTrackNameParser() {}

    public static String displayName(byte[] sitBytes, String entryName) {
        byte[] textBytes = stripTraxxTail(sitBytes == null ? new byte[0] : sitBytes);
        String text = new String(textBytes, StandardCharsets.ISO_8859_1)
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length - 1; i++) {
            if (TRACK_NAME_LABEL.equals(normalizedLabel(lines[i]))) {
                String name = lines[i + 1].trim();
                if (!name.isEmpty()) {
                    return name;
                }
            }
        }
        String extension = TrackScriptNames.extensionOf(entryName);
        return titleWithoutExtension(entryName, extension == null ? TrackScriptNames.SIT_EXTENSION : extension);
    }

    /**
     * The level a situation names: the first token of its first line, without any
     * folder, cut at the first dot ({@code valpo4.lvl} gives {@code VALPO4}). Null
     * when the first line is empty.
     */
    public static String levelName(byte[] sitBytes) {
        byte[] textBytes = stripTraxxTail(sitBytes == null ? new byte[0] : sitBytes);
        String text = new String(textBytes, StandardCharsets.ISO_8859_1);
        int end = 0;
        while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') {
            end++;
        }
        String[] tokens = text.substring(0, end).trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        String token = tokens[0];
        int slash = Math.max(token.lastIndexOf('/'), token.lastIndexOf('\\'));
        token = token.substring(slash + 1);
        int dot = token.indexOf('.');
        if (dot >= 0) {
            token = token.substring(0, dot);
        }
        return token.isEmpty() ? null : token.toUpperCase(Locale.ROOT);
    }

    /**
     * Evo label lines may use any combination of the decorative sigils used by
     * Terminal Reality's text formats. This is the same normalization rule as
     * OpenPhotex's Evo readers.
     */
    private static String normalizedLabel(String line) {
        String label = line.trim();
        int start = 0;
        while (start < label.length() && "!@#$%&".indexOf(label.charAt(start)) >= 0) {
            start++;
        }
        return label.substring(start).trim();
    }

    static byte[] stripTraxxTail(byte[] bytes) {
        int v1 = indexOf(bytes, TRAXXV1);
        int v2 = indexOf(bytes, TRAXXV2);
        int index = v1 < 0 ? v2 : (v2 < 0 ? v1 : Math.min(v1, v2));
        return index < 0 ? bytes : Arrays.copyOf(bytes, index);
    }

    static String titleWithoutExtension(String entryName, String extension) {
        String name = entryName == null ? "" : entryName;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        String title = slash >= 0 ? name.substring(slash + 1) : name;
        if (title.toUpperCase(Locale.ROOT).endsWith(extension)) {
            return title.substring(0, title.length() - extension.length());
        }
        return title;
    }

    private static int indexOf(byte[] bytes, byte[] needle) {
        if (needle.length == 0 || bytes.length < needle.length) {
            return -1;
        }
        outer:
        for (int i = 0; i <= bytes.length - needle.length; i++) {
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
