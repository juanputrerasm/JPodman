package com.mtm2.jpodman;

import com.mtm2.jpodman.io.TrkTruckNameParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrkTruckNameParserTest {
    @Test
    void extractsMtm1TruckNameLabel() {
        assertEquals("Bigfoot 15", TrkTruckNameParser.displayName(bytes("truckName\nBigfoot 15\n"), "TRUCK/BIGFOOT.TRK"));
    }

    @Test
    void extractsMtm2TruckNameLabel() {
        assertEquals("Carolina Crusher HD", TrkTruckNameParser.displayName(bytes("MTM2 truckName\nCarolina Crusher HD\n"), "TRUCK/CC.TRK"));
    }

    @Test
    void readsAnMtm22DestructibleTruck() {
        assertEquals("Total Destruction", TrkTruckNameParser.displayName(
                bytes("MTM2.2 truckName\r\nTotal Destruction\r\ntruckModelBaseName\r\ntdframe\r\n"), "TRUCK/TDESTR21.TR2"));
        assertEquals("TDESTR21", TrkTruckNameParser.displayName(bytes(""), "TRUCK/TDESTR21.TR2"));
    }

    @Test
    void extractsCommunityPatchMtm21TruckNameLabel() {
        assertEquals("Grave Digger HD", TrkTruckNameParser.displayName(
                bytes("MTM2.1 truckName\r\nGrave Digger HD\r\ntruckModelBaseName\r\ngravedig\r\n"), "TRUCK/GRAVEDIG.TRK"));
    }

    @Test
    void extractsMtm2HeaderPositionalName() {
        assertEquals("Snake Bite", TrkTruckNameParser.displayName(bytes("MTM2.1\nSnake Bite\ntruckModelBaseName\n"), "TRUCK/SNAKE.TRK"));
    }

    @Test
    void fallsBackToEntryTitle() {
        assertEquals("UNKNOWN", TrkTruckNameParser.displayName(bytes("truckName\n"), "TRUCK/UNKNOWN.TRK"));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }
}
