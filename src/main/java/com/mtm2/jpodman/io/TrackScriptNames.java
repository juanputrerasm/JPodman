package com.mtm2.jpodman.io;

import com.mtm2.jpodman.TrackRules;

import java.util.Locale;

/**
 * Naming rules for track situation files. Community Patch 3 writes a track that
 * needs its engine as {@code <stem>.SI2} instead of {@code .SIT}; a stock install only
 * lists {@code .SIT}, so it never sees one. Community Patch 4 adds {@code <stem>.SI3},
 * a track in track format version 6, written in the same text format as a {@code .SI2}.
 * How the spellings of one stem relate depends on the engine: see {@link TrackRules}.
 */
public final class TrackScriptNames {
    public static final String SIT_EXTENSION = ".SIT";
    public static final String SI2_EXTENSION = ".SI2";
    public static final String SI3_EXTENSION = ".SI3";

    private TrackScriptNames() {}

    public static boolean isTrackScript(String name) {
        return isSit(name) || isSi2(name) || isSi3(name);
    }

    public static boolean isSit(String name) {
        return hasExtension(name, SIT_EXTENSION);
    }

    public static boolean isSi2(String name) {
        return hasExtension(name, SI2_EXTENSION);
    }

    /** A track format version 6 situation file. */
    public static boolean isSi3(String name) {
        return hasExtension(name, SI3_EXTENSION);
    }

    /** The situation extension of a name ({@code .SIT}, {@code .SI2} or {@code .SI3}), or null. */
    public static String extensionOf(String name) {
        if (isSit(name)) {
            return SIT_EXTENSION;
        }
        if (isSi2(name)) {
            return SI2_EXTENSION;
        }
        return isSi3(name) ? SI3_EXTENSION : null;
    }

    /**
     * The upper-case file name used to compare resources under the given rules. Under
     * {@link TrackRules#CP3} {@code DEMO.SIT} and {@code DEMO.SI2} share the key
     * {@code DEMO.SIT}; under {@link TrackRules#CP4}, and for any other name, the key
     * is the file name itself.
     */
    public static String resourceKey(String title, TrackRules rules) {
        String key = title.trim().toUpperCase(Locale.ROOT);
        return rules.mergesSi2WithSit() && key.endsWith(SI2_EXTENSION)
                ? key.substring(0, key.length() - SI2_EXTENSION.length()) + SIT_EXTENSION
                : key;
    }

    private static boolean hasExtension(String name, String extension) {
        return name != null && name.toUpperCase(Locale.ROOT).endsWith(extension);
    }
}
