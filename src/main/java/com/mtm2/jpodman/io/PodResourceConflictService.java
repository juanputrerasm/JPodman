package com.mtm2.jpodman.io;

import com.mtm2.jpodman.TrackRules;
import com.mtm2.jpodman.io.PodDisplayNameResolver.PodMetadata;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Detects duplicate SIT/SI2/SI3/TRK resource titles across a POD mount list, and counts
 * the tracks the mounted set carries against the engine's track list limit.
 */
public final class PodResourceConflictService {
    /**
     * A resource counts as conflicting when two different PODs define it. Repeats inside
     * a single POD are ignored, and resources with different extensions do not collide
     * because the extension is part of the name. The exception, under {@link TrackRules#CP3}
     * only, is .SIT and .SI2: Community Patch 3 plays a .SI2 in place of the .SIT with the
     * same stem, so they collide. Community Patch 4 lists them as two tracks, and a .SI3
     * never collides with either. The rules are the metadata service's.
     */
    public ConflictResult detect(Path gameRoot, List<String> mountPaths, PodMetadataService metadataService) {
        // Resource key -> the PODs defining it, each with the file names it used for it.
        Map<String, Map<String, Set<String>>> podsByResource = new LinkedHashMap<>();
        Map<String, String> displayMountPathByKey = new LinkedHashMap<>();
        TrackRules rules = metadataService.trackRules();
        int trackCount = 0;

        for (String mountPath : mountPaths == null ? List.<String>of() : mountPaths) {
            if (mountPath == null || mountPath.isBlank()) {
                continue;
            }
            String podKey = normalize(mountPath);
            displayMountPathByKey.putIfAbsent(podKey, mountPath);
            Path podPath = PodDiscoveryService.resolveMountedPath(gameRoot, mountPath);
            PodMetadata metadata = metadataService.metadataFor(podPath);
            trackCount += metadata.trackResourceTitles().size();
            for (String title : metadata.resourceTitles()) {
                if (title == null || title.isBlank()) {
                    continue;
                }
                podsByResource
                        .computeIfAbsent(TrackScriptNames.resourceKey(title, rules), ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(podKey, ignored -> new TreeSet<>())
                        .add(title.trim().toUpperCase(Locale.ROOT));
            }
        }

        Map<String, List<String>> conflictsByPod = new LinkedHashMap<>();
        List<String> conflictingResourceTitles = new ArrayList<>();
        for (Map<String, Set<String>> pods : podsByResource.values()) {
            if (pods.size() < 2) {
                continue;
            }
            // One entry per clashing resource; under CP3 rules DEMO.SI2 against DEMO.SIT reads "DEMO.SI2 / DEMO.SIT".
            Set<String> allTitles = new TreeSet<>();
            pods.values().forEach(allTitles::addAll);
            conflictingResourceTitles.add(String.join(" / ", allTitles));
            for (Map.Entry<String, Set<String>> pod : pods.entrySet()) {
                conflictsByPod.computeIfAbsent(pod.getKey(), ignored -> new ArrayList<>()).addAll(pod.getValue());
            }
        }

        Map<String, List<String>> sortedConflicts = new LinkedHashMap<>();
        for (String podKey : displayMountPathByKey.keySet()) {
            List<String> conflicts = conflictsByPod.get(podKey);
            if (conflicts == null || conflicts.isEmpty()) {
                continue;
            }
            conflicts.sort(String.CASE_INSENSITIVE_ORDER);
            sortedConflicts.put(podKey, List.copyOf(conflicts));
        }
        conflictingResourceTitles.sort(String.CASE_INSENSITIVE_ORDER);
        return new ConflictResult(sortedConflicts, List.copyOf(conflictingResourceTitles), trackCount, rules);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().replace('\\', '/').toLowerCase(Locale.ROOT);
    }

    /**
     * @param trackCount every situation file ({@code .SIT}, {@code .SI2}, {@code .SI3}) in the
     *                   mounted PODs, counted as the engine's one pass takes them
     */
    public record ConflictResult(
            Map<String, List<String>> conflictsByPod,
            List<String> conflictingResourceTitles,
            int trackCount,
            TrackRules trackRules) {
        public ConflictResult {
            conflictsByPod = conflictsByPod == null ? Map.of() : Map.copyOf(conflictsByPod);
            conflictingResourceTitles = conflictingResourceTitles == null ? List.of() : List.copyOf(conflictingResourceTitles);
            trackRules = trackRules == null ? TrackRules.CP4 : trackRules;
        }

        /** True when the engine lists fewer tracks than the mounted PODs carry. */
        public boolean exceedsTrackLimit() {
            int limit = trackRules.trackLimit();
            return limit >= 0 && trackCount > limit;
        }

        /** The warning for {@link #exceedsTrackLimit()}, or an empty string. */
        public String trackLimitWarning() {
            if (!exceedsTrackLimit()) {
                return "";
            }
            int limit = trackRules.trackLimit();
            return String.format(Locale.ROOT,
                    "The mounted PODs carry %,d tracks (.SIT, .SI2 and .SI3 files).\n"
                            + "Community Patch 4 lists at most %,d and keeps the first %,d in pod.ini order;\n"
                            + "the other %,d will not be listed.",
                    trackCount, limit, limit, trackCount - limit);
        }

        public List<String> conflictsFor(String mountPath) {
            return conflictsByPod.getOrDefault(normalize(mountPath), List.of());
        }

        public int conflictCount() {
            return conflictingResourceTitles.size();
        }

        public boolean hasConflicts() {
            return !conflictingResourceTitles.isEmpty();
        }

        public String warningText() {
            List<String> titles = new ArrayList<>(conflictingResourceTitles);
            titles.sort(Comparator.naturalOrder());
            return String.join("\n", titles);
        }
    }
}
