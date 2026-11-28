package com.mtm2.jpodman;

import com.mtm2.jpodman.io.PodMetadataService;
import com.mtm2.jpodman.io.PodResourceConflictService;
import com.mtm2.jpodman.io.PodResourceConflictService.ConflictResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodResourceConflictServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void detectsSi2ConflictsAcrossPods() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("WORLD/DEMO.SI2")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("TRACKS/DEMO.si2")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertEquals(List.of("DEMO.SI2"), result.conflictsFor("one.pod"));
        assertEquals(List.of("DEMO.SI2"), result.conflictsFor("two.pod"));
        assertEquals(List.of("DEMO.SI2"), result.conflictingResourceTitles());
    }

    @Test
    void si2ConflictsWithTheSitOfTheSameStemBecauseCommunityPatch3PlaysTheSi2() throws IOException {
        writePod(tempDir.resolve("hd.pod"), List.of(entry("WORLD/DEMO.SI2")));
        writePod(tempDir.resolve("legacy.pod"), List.of(entry("WORLD/DEMO.SIT")));
        writePod(tempDir.resolve("other.pod"), List.of(entry("WORLD/OTHER.SIT")));

        ConflictResult result = detect(TrackRules.CP3, "hd.pod", "legacy.pod", "other.pod");

        assertEquals(List.of("DEMO.SI2"), result.conflictsFor("hd.pod"));
        assertEquals(List.of("DEMO.SIT"), result.conflictsFor("legacy.pod"));
        assertEquals(List.of(), result.conflictsFor("other.pod"));
        assertEquals(List.of("DEMO.SI2 / DEMO.SIT"), result.conflictingResourceTitles());
        assertEquals(1, result.conflictCount());
    }

    @Test
    void underCommunityPatch4SitSi2AndSi3OfOneStemAreDifferentTracks() throws IOException {
        writePod(tempDir.resolve("hd.pod"), List.of(entry("WORLD/DEMO.SI2")));
        writePod(tempDir.resolve("legacy.pod"), List.of(entry("WORLD/DEMO.SIT")));
        writePod(tempDir.resolve("v6.pod"), List.of(entry("WORLD/DEMO.SI3")));

        ConflictResult result = detect(TrackRules.CP4, "hd.pod", "legacy.pod", "v6.pod");

        assertFalse(result.hasConflicts());
        assertEquals(3, result.trackCount());
    }

    @Test
    void si3NeverJoinsTheSitAndSi2UnderCommunityPatch3() throws IOException {
        writePod(tempDir.resolve("v6.pod"), List.of(entry("WORLD/DEMO.SI3")));
        writePod(tempDir.resolve("legacy.pod"), List.of(entry("WORLD/DEMO.SIT"), entry("WORLD/DEMO.SI2")));

        assertFalse(detect(TrackRules.CP3, "v6.pod", "legacy.pod").hasConflicts());
    }

    @Test
    void detectsSi3ConflictsAcrossPods() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("WORLD/BIG.SI3")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("WORLD/big.si3")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertEquals(List.of("BIG.SI3"), result.conflictingResourceTitles());
        assertEquals(List.of("BIG.SI3"), result.conflictsFor("two.pod"));
    }

    @Test
    void podShippingBothSitAndSi2OfOneStemDoesNotConflictWithItself() throws IOException {
        writePod(tempDir.resolve("dual.pod"), List.of(entry("WORLD/DEMO.SIT"), entry("WORLD/DEMO.SI2")));

        assertFalse(detect(TrackRules.CP3, "dual.pod").hasConflicts());
        assertFalse(detect(TrackRules.CP4, "dual.pod").hasConflicts());
    }

    @Test
    void warnsWhenTheMountedTracksPassTheCommunityPatch4Limit() throws IOException {
        List<PodEntry> many = new java.util.ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            many.add(entry("T" + i + ".SIT"));
        }
        writePod(tempDir.resolve("many.pod"), many);
        writePod(tempDir.resolve("more.pod"), List.of(
                entry("A.SIT"), entry("A.SI2"), entry("A.SI3"), entry("B.TRK")));
        List<PodEntry> rest = new java.util.ArrayList<>();
        for (int i = 0; i < 46; i++) {
            rest.add(entry("R" + i + ".SI3"));
        }
        writePod(tempDir.resolve("rest.pod"), rest);

        ConflictResult atLimit = detect(TrackRules.CP4, "many.pod", "more.pod", "rest.pod");
        assertEquals(2049, atLimit.trackCount());
        assertTrue(atLimit.exceedsTrackLimit());
        assertTrue(atLimit.trackLimitWarning().contains("2,049 tracks"));
        assertTrue(atLimit.trackLimitWarning().contains("keeps the first 2,048"));

        ConflictResult underLimit = detect(TrackRules.CP4, "many.pod", "rest.pod");
        assertFalse(underLimit.exceedsTrackLimit());
        assertEquals("", underLimit.trackLimitWarning());

        assertFalse(detect(TrackRules.CP3, "many.pod", "more.pod", "rest.pod").exceedsTrackLimit());
    }

    @Test
    void detectsSameSitTitleInDifferentPodsIgnoringFolders() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("WORLD/DEMO.SIT")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("TRACKS/DEMO.SIT")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertEquals(List.of("DEMO.SIT"), result.conflictsFor("one.pod"));
        assertEquals(List.of("DEMO.SIT"), result.conflictsFor("two.pod"));
        assertEquals(1, result.conflictCount());
    }

    @Test
    void matchesResourceTitlesCaseInsensitively() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("WORLD/demo.sit")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("TRACKS/DEMO.SIT")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertEquals(List.of("DEMO.SIT"), result.conflictsFor("one.pod"));
        assertEquals(List.of("DEMO.SIT"), result.conflictsFor("two.pod"));
    }

    @Test
    void keepsSitAndTrkTitlesDistinct() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("DEMO.SIT")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("DEMO.TRK")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertFalse(result.hasConflicts());
    }

    @Test
    void ignoresDuplicateTitleInsideSinglePodOnly() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("A/DEMO.SIT"), entry("B/DEMO.SIT")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("OTHER.SIT")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertFalse(result.hasConflicts());
    }

    @Test
    void listsEveryConflictingTitleForOffendingPod() throws IOException {
        writePod(tempDir.resolve("one.pod"), List.of(entry("A.SIT"), entry("B.TRK"), entry("LOCAL.SIT")));
        writePod(tempDir.resolve("two.pod"), List.of(entry("A.SIT"), entry("B.TRK")));

        ConflictResult result = detect("one.pod", "two.pod");

        assertEquals(List.of("A.SIT", "B.TRK"), result.conflictsFor("one.pod"));
        assertEquals(List.of("A.SIT", "B.TRK"), result.conflictsFor("two.pod"));
        assertEquals(2, result.conflictCount());
    }

    private ConflictResult detect(String... entries) {
        return detect(TrackRules.CP4, entries);
    }

    private ConflictResult detect(TrackRules rules, String... entries) {
        return new PodResourceConflictService().detect(tempDir, List.of(entries), new PodMetadataService(rules));
    }

    private static PodEntry entry(String name) {
        String extension = name.toUpperCase().endsWith(".TRK") ? ".TRK" : ".SIT";
        String text = extension.equals(".TRK") ? "truckName\n" + name + "\n" : "x\n!Race Track Name\n" + name + "\n";
        return new PodEntry(name, text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static void writePod(Path path, List<PodEntry> entries) throws IOException {
        int headerSize = 84;
        int tableSize = entries.size() * 40;
        int dataOffset = headerSize + tableSize;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeIntLE(out, entries.size());
        out.write(new byte[80]);
        int offset = dataOffset;
        for (PodEntry entry : entries) {
            byte[] name = entry.name().getBytes(StandardCharsets.ISO_8859_1);
            byte[] nameField = new byte[32];
            System.arraycopy(name, 0, nameField, 0, Math.min(name.length, nameField.length));
            out.write(nameField);
            writeIntLE(out, entry.bytes().length);
            writeIntLE(out, offset);
            offset += entry.bytes().length;
        }
        for (PodEntry entry : entries) {
            out.write(entry.bytes());
        }
        Files.write(path, out.toByteArray());
    }

    private static void writeIntLE(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    private record PodEntry(String name, byte[] bytes) {}
}
