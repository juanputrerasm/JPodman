package com.mtm2.jpodman;

/**
 * How the detected engine builds its track list from the mounted archives.
 *
 * <p>{@link #CP3}: Community Patch 3 and every older build. A {@code <stem>.SI2} is
 * played in place of the {@code <stem>.SIT}, so the two spellings of a stem are one
 * track and they clash across PODs.
 *
 * <p>{@link #CP4}: Community Patch 4 2.0.52.4 and later. The list is one pass over the
 * mounted archives in pod.ini order, taking {@code .SIT}, {@code .SI2} and {@code .SI3}
 * situations as they come with no merging by stem: a track is known by its file name
 * with its extension, so {@code FOO.SIT}, {@code FOO.SI2} and {@code FOO.SI3} are three
 * tracks. At most {@link #CP4_TRACK_LIMIT} are listed; CP4 keeps the first ones.
 * These rules come from the CP4 developer's notes for 2.0.52.4 (he provided no source
 * code), restated in OpenMTM2 docs/CP4_ENGINE_UPDATES.md sections 1 and 6.
 */
public enum TrackRules {
    CP3,
    CP4;

    public static final int CP4_TRACK_LIMIT = 2048;

    /** True when a {@code .SIT} and a {@code .SI2} of one stem are the same track. */
    public boolean mergesSi2WithSit() {
        return this == CP3;
    }

    /** The track list limit, or -1 when none is known. */
    public int trackLimit() {
        return this == CP4 ? CP4_TRACK_LIMIT : -1;
    }
}
