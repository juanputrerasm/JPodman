package com.mtm2.jpodman;

import com.mtm2.jpodman.io.MonsterExeDetector;
import com.mtm2.jpodman.io.PeProductVersionReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PeProductVersionReaderTest {
    @TempDir
    Path tempDir;

    @Test
    void readsTheProductVersionStringFromAVersionResource() throws IOException {
        assertEquals(Optional.of("2.0.52.4"), PeProductVersionReader.fromBytes(fakeExecutable("2.0.52.4")));
    }

    @Test
    void returnsEmptyWithoutAVersionResource() {
        assertTrue(PeProductVersionReader.fromBytes("MZ no resource".getBytes(StandardCharsets.ISO_8859_1)).isEmpty());
    }

    @Test
    void detectorTellsCommunityPatch4FromCommunityPatch3OnAnyPlatform() throws IOException {
        Files.write(tempDir.resolve("monster.exe"), fakeExecutable("2.0.52.4"));
        GameInstall cp4 = MonsterExeDetector.detect(tempDir);
        assertEquals("Community patch 4 version 2.0.52.4", cp4.versionLabel());
        assertEquals(TrackRules.CP4, cp4.trackRules());

        Files.write(tempDir.resolve("monster.exe"), fakeExecutable("2.0.52.0"));
        GameInstall cp3 = MonsterExeDetector.detect(tempDir);
        assertEquals("Community patch 3 version 2.0.52.0", cp3.versionLabel());
        assertEquals(TrackRules.CP3, cp3.trackRules());
    }

    @Test
    void unknownEngineUsesCommunityPatch4TrackRules() throws IOException {
        Files.writeString(tempDir.resolve("monster.exe"), "");
        assertEquals(TrackRules.CP4, MonsterExeDetector.detect(tempDir).trackRules());
    }

    /** A String structure as a version resource stores it: key, terminator, padding, value. */
    private static byte[] fakeExecutable(String version) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("MZ".getBytes(StandardCharsets.ISO_8859_1));
        out.write(new byte[30]);
        out.write(new byte[] {0x30, 0x00, 0x09, 0x00, 0x01, 0x00});
        out.write("ProductVersion\0".getBytes(StandardCharsets.UTF_16LE));
        out.write(new byte[2]);
        out.write((version + "\0").getBytes(StandardCharsets.UTF_16LE));
        out.write(new byte[16]);
        return out.toByteArray();
    }
}
