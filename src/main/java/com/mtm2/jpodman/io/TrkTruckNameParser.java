package com.mtm2.jpodman.io;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Extracts display names from MTM1, MTM2 and Community Patch "MTM2.1" TRK truck files and
 * "MTM2.2" TR2 destructible trucks.
 */
public final class TrkTruckNameParser {
    private static final String MTM1_HEADER = "truckName";
    private static final String MTM2_HEADER = "MTM2 truckName";
    /** The Community Patch header that turns on the patched engine's extended truck loading. */
    private static final String MTM21_HEADER = "MTM2.1 truckName";

    /** The header of a destructible truck (https://openmtm2.github.io/proposals/destructible-trucks-tr2). */
    private static final String MTM22_HEADER = "MTM2.2 truckName";
    static final String TRK_EXTENSION = ".TRK";
    static final String TR2_EXTENSION = ".TR2";

    private TrkTruckNameParser() {}

    public static boolean isTr2(String entryName) {
        return entryName != null && entryName.toUpperCase(Locale.ROOT).endsWith(TR2_EXTENSION);
    }

    public static boolean isTruck(String entryName) {
        return isTr2(entryName) || (entryName != null && entryName.toUpperCase(Locale.ROOT).endsWith(TRK_EXTENSION));
    }

    public static String displayName(byte[] trkBytes, String entryName) {
        List<String> lines = normalizedLines(trkBytes);
        if (lines.isEmpty()) {
            return fileTitle(entryName);
        }

        for (int i = 0; i < lines.size() - 1; i++) {
            String line = lines.get(i);
            if (isHeader(line)) {
                String name = lines.get(i + 1).trim();
                if (!name.isEmpty()) {
                    return name;
                }
            }
        }

        // Positional form: MTM2, MTM2.1 and MTM2.2 files put the name on the line after the version header.
        int index = 0;
        if (lines.get(index).toUpperCase(Locale.ROOT).startsWith("MTM2")) {
            index++;
        }
        if (index < lines.size()) {
            String name = lines.get(index).trim();
            if (!name.isEmpty() && !isHeader(name)) {
                return name;
            }
        }
        return fileTitle(entryName);
    }

    private static boolean isHeader(String line) {
        return MTM1_HEADER.equalsIgnoreCase(line)
                || MTM2_HEADER.equalsIgnoreCase(line)
                || MTM21_HEADER.equalsIgnoreCase(line)
                || MTM22_HEADER.equalsIgnoreCase(line);
    }

    private static String fileTitle(String entryName) {
        return SitTrackNameParser.titleWithoutExtension(entryName, isTr2(entryName) ? TR2_EXTENSION : TRK_EXTENSION);
    }

    private static List<String> normalizedLines(byte[] trkBytes) {
        String text = new String(trkBytes == null ? new byte[0] : trkBytes, StandardCharsets.ISO_8859_1)
                .replace("\0", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        String[] rawLines = text.split("\n");
        List<String> lines = new ArrayList<>();
        for (String rawLine : rawLines) {
            String line = rawLine.trim();
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }
}
