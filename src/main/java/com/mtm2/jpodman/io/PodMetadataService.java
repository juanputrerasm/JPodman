package com.mtm2.jpodman.io;

import com.mtm2.jpodman.TrackRules;
import com.mtm2.jpodman.io.PodDisplayNameResolver.PodMetadata;
import com.mtm2.jpodman.io.pod.PodArchive;
import com.mtm2.jpodman.io.pod.PodArchiveReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Reads and caches track/truck metadata from POD files. Which situation files are
 * one track depends on the engine's {@link TrackRules}; changing them drops the cache.
 */
public final class PodMetadataService {
    /** Shown after a track name when it is a track format version 6 ({@code .SI3}) track. */
    public static final String VERSION_6_MARK = "v6";
    /** Shown after a track name when its level carries Community Patch 4 race rules ({@code .CPX}). */
    public static final String RACE_RULES_MARK = "CP4 rules";

    private final PodArchiveReader reader = new PodArchiveReader();
    private final Map<Path, CacheEntry> cache = new HashMap<>();
    private volatile TrackRules trackRules;

    /** Uses {@link TrackRules#CP4}, the rules of the newest known engine. */
    public PodMetadataService() {
        this(TrackRules.CP4);
    }

    public PodMetadataService(TrackRules trackRules) {
        this.trackRules = trackRules == null ? TrackRules.CP4 : trackRules;
    }

    public TrackRules trackRules() {
        return trackRules;
    }

    /** Switches the rules (for a newly detected engine) and drops the cache when they change. */
    public synchronized void setTrackRules(TrackRules rules) {
        TrackRules next = rules == null ? TrackRules.CP4 : rules;
        if (next != trackRules) {
            trackRules = next;
            cache.clear();
        }
    }

    public String displayLabel(Path gameRoot, String mountPath) {
        Path podPath = PodDiscoveryService.resolveMountedPath(gameRoot, mountPath);
        PodMetadata metadata = metadataFor(podPath);
        return PodDisplayNameResolver.displayLabel(mountPath, metadata);
    }

    public PodMetadata metadataFor(Path podPath) {
        try {
            Path normalized = podPath.toAbsolutePath().normalize();
            if (!Files.isRegularFile(normalized)) {
                return PodMetadata.empty();
            }
            long size = Files.size(normalized);
            FileTime modified = Files.getLastModifiedTime(normalized);
            TrackRules rules = trackRules;
            synchronized (this) {
                CacheEntry cached = cache.get(normalized);
                if (cached != null && cached.size == size && cached.modified.equals(modified) && cached.rules == rules) {
                    return cached.metadata;
                }
            }
            PodMetadata metadata = readMetadata(normalized, rules);
            synchronized (this) {
                cache.put(normalized, new CacheEntry(size, modified, rules, metadata));
            }
            return metadata;
        } catch (IOException | RuntimeException ex) {
            return PodMetadata.empty();
        }
    }

    public synchronized void clear() {
        cache.clear();
    }

    private PodMetadata readMetadata(Path podPath, TrackRules rules) throws IOException {
        PodArchive archive = reader.read(podPath);
        // Every situation file counts as a resource. Under CP3 rules a stem shipped as
        // both .SIT and .SI2 is one track: CP3 plays the .SI2, so its name is shown.
        // Under CP4 rules every .SIT, .SI2 and .SI3 is its own track.
        List<PodArchive.Entry> trackEntries = new ArrayList<>();
        Set<String> si2Keys = new HashSet<>();
        for (PodArchive.Entry entry : archive.getEntries()) {
            if (TrackScriptNames.isTrackScript(entry.name())) {
                trackEntries.add(entry);
                if (TrackScriptNames.isSi2(entry.name())) {
                    si2Keys.add(TrackScriptNames.resourceKey(entry.title(), rules));
                }
            }
        }
        List<String> tracks = new ArrayList<>();
        List<String> trackResourceTitles = new ArrayList<>();
        for (PodArchive.Entry entry : trackEntries) {
            trackResourceTitles.add(entry.title());
            if (rules.mergesSi2WithSit()
                    && TrackScriptNames.isSit(entry.name())
                    && si2Keys.contains(TrackScriptNames.resourceKey(entry.title(), rules))) {
                continue;
            }
            byte[] bytes = archive.getEntryBytes(entry);
            tracks.add(markedTrackName(archive, entry, bytes));
        }
        List<String> trucks = new ArrayList<>();
        List<String> truckResourceTitles = new ArrayList<>();
        for (PodArchive.Entry entry : archive.getEntriesByExtension(".trk")) {
            trucks.add(TrkTruckNameParser.displayName(archive.getEntryBytes(entry), entry.name()));
            truckResourceTitles.add(entry.title());
        }
        return new PodMetadata(tracks, trucks, trackResourceTitles, truckResourceTitles);
    }

    /**
     * The track's name, followed by "(v6)" for a {@code .SI3} track and "(CP4 rules)" when
     * {@code WORLD\<level>.CPX} sits in this archive beside {@code LEVELS\<level>.LVL}:
     * CP4 counts a {@code .CPX} only in the same archive as the level.
     */
    private static String markedTrackName(PodArchive archive, PodArchive.Entry entry, byte[] bytes) {
        String name = SitTrackNameParser.displayName(bytes, entry.name());
        List<String> marks = new ArrayList<>();
        if (TrackScriptNames.isSi3(entry.name())) {
            marks.add(VERSION_6_MARK);
        }
        String level = SitTrackNameParser.levelName(bytes);
        if (level != null && hasEntry(archive, "LEVELS", level + ".LVL") && hasEntry(archive, "WORLD", level + ".CPX")) {
            marks.add(RACE_RULES_MARK);
        }
        return marks.isEmpty() ? name : name + " (" + String.join(", ", marks) + ")";
    }

    private static boolean hasEntry(PodArchive archive, String folder, String title) {
        String wanted = (folder + "/" + title).toUpperCase(Locale.ROOT);
        for (PodArchive.Entry entry : archive.getEntries()) {
            String name = entry.name().replace('\\', '/').toUpperCase(Locale.ROOT);
            while (name.startsWith("/")) {
                name = name.substring(1);
            }
            if (name.equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    private record CacheEntry(long size, FileTime modified, TrackRules rules, PodMetadata metadata) {}
}
