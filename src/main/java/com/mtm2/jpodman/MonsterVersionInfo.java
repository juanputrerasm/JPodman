package com.mtm2.jpodman;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Parsed monster.exe ProductVersion metadata, suggested POD capacity and track list rules. */
public record MonsterVersionInfo(String productVersion, String label, int suggestedPodLimit, TrackRules trackRules) {
    private static final VersionNumber MTM2_RETAIL = VersionNumber.parse("2.0.41.0").orElseThrow();
    private static final VersionNumber MTM2_PATCHED = VersionNumber.parse("2.0.42.0").orElseThrow();
    /**
     * Community patch 3 raises the ceiling to 499. The threshold is 2.0.50.1 and
     * not 2.0.50.0, because community patch 2 reports exactly 2.0.50.0 and must
     * keep the older 199 limit. CP3's release build reports 2.0.52.0.
     */
    private static final VersionNumber COMMUNITY_PATCH_3 = VersionNumber.parse("2.0.50.1").orElseThrow();
    /**
     * Community patch 4's betas report 2.0.52.2 (betas 0.52 to 0.53 hotfix 4) and
     * 2.0.52.4 (beta 0.54), read from their version resources. Anything above CP3's
     * 2.0.52.0 is CP4. No CP4 POD limit is published, so CP3's 499 is kept.
     */
    private static final VersionNumber COMMUNITY_PATCH_4 = VersionNumber.parse("2.0.52.1").orElseThrow();
    /**
     * The first build with CP4's track list (SIT, SI2 and SI3 listed separately, at most
     * 2,048). The 2.0.52.2 betas carry no .SI3 name and the same .SIT/.SI2 names as CP3,
     * so they keep CP3's rules.
     */
    private static final VersionNumber COMMUNITY_PATCH_4_TRACKS = VersionNumber.parse("2.0.52.4").orElseThrow();

    public static Optional<MonsterVersionInfo> fromProductVersion(String productVersion) {
        Optional<VersionNumber> parsed = VersionNumber.parse(productVersion);
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        VersionNumber version = parsed.get();
        if (version.major() == 1) {
            return Optional.of(new MonsterVersionInfo(productVersion, "MTM1", 15, TrackRules.CP3));
        }
        if (version.compareTo(MTM2_RETAIL) < 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "MTM2 beta", 30, TrackRules.CP3));
        }
        if (version.compareTo(MTM2_RETAIL) == 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "MTM2 retail/trial", 30, TrackRules.CP3));
        }
        if (version.compareTo(MTM2_PATCHED) == 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "MTM2 patched", 99, TrackRules.CP3));
        }
        if (version.compareTo(COMMUNITY_PATCH_4_TRACKS) >= 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "Community patch 4", 499, TrackRules.CP4));
        }
        if (version.compareTo(COMMUNITY_PATCH_4) >= 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "Community patch 4 beta", 499, TrackRules.CP3));
        }
        if (version.compareTo(COMMUNITY_PATCH_3) >= 0) {
            return Optional.of(new MonsterVersionInfo(productVersion, "Community patch 3", 499, TrackRules.CP3));
        }
        return Optional.of(new MonsterVersionInfo(productVersion, "Community patch", 199, TrackRules.CP3));
    }

    public MonsterVersionInfo {
        trackRules = trackRules == null ? TrackRules.CP3 : trackRules;
    }

    public String displayLabel() {
        return label + " version " + productVersion;
    }

    private record VersionNumber(List<Integer> parts) implements Comparable<VersionNumber> {
        static Optional<VersionNumber> parse(String text) {
            if (text == null || text.isBlank()) {
                return Optional.empty();
            }
            String[] tokens = text.trim().split("\\.");
            List<Integer> parts = new ArrayList<>();
            for (String token : tokens) {
                try {
                    parts.add(Integer.parseInt(token));
                } catch (NumberFormatException ex) {
                    return Optional.empty();
                }
            }
            return parts.isEmpty() ? Optional.empty() : Optional.of(new VersionNumber(List.copyOf(parts)));
        }

        int major() {
            return parts.isEmpty() ? 0 : parts.get(0);
        }

        @Override
        public int compareTo(VersionNumber other) {
            int max = Math.max(parts.size(), other.parts.size());
            for (int i = 0; i < max; i++) {
                int left = i < parts.size() ? parts.get(i) : 0;
                int right = i < other.parts.size() ? other.parts.get(i) : 0;
                int comparison = Integer.compare(left, right);
                if (comparison != 0) {
                    return comparison;
                }
            }
            return 0;
        }
    }
}
