// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IslandBluetoothNameTest {
    @Test void chineseAndRomanNamesSelectTheSameDevice() {
        assertEquals(0, IslandModels.identify("Bose QuietComfort Earbuds Ⅱ"));
        assertEquals(0, IslandModels.identify("Bose 消噪耳塞Ⅱ"));
        assertEquals(0, IslandModels.identify("Bose 消噪耳塞　II"));
        assertEquals(3, IslandModels.identify("Marshall Acton Ⅲ"));
    }

    @Test void fullWidthAliasesKeepHeadphonesAndEarbudsDistinct() {
        assertEquals(1, IslandModels.identify("ＷＨ－１０００ＸＭ３"));
        assertEquals(2, IslandModels.identify("ＷＦ－１０００ＸＭ３"));
    }

    @Test void normalizationDoesNotAdmitLeTwinsOrOtherGenerations() {
        for (String name : new String[] { "ＬＥ＿ＷＦ－１０００ＸＭ３", "Bose 消噪耳塞 Ⅲ",
                "Bose QuietComfort Ultra Earbuds Ⅱ", "ACTON Ⅱ", "ACTON Ⅳ", "WH-1000XM30" }) {
            assertEquals(-1, IslandModels.identify(name), name);
        }
    }
}
