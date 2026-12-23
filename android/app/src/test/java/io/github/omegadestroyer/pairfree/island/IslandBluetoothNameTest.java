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
    @Test void appleGenerationsAndChineseAliases() {
        for (String s : new String[]{"AirPods 2", "AirPods ２", "AirPods (2nd generation)", "小张的 AirPods (第二代)", "AirPods 二代"})
            assertEquals(5, IslandModels.identify(s),s);
        for (String s : new String[]{"AirPods3","AirPods (3rd generation)", "AirPods (第 3 代)", "AirPods 三代"})
            assertEquals(6, IslandModels.identify(s),s);
        for (String s : new String[]{"AirPods", "AirPods (2)", "AirPods (3)", "AirPods 4", "AirPods Pro 2",
                "AirPods Max 2", "AirPods Pro (第三代)", "AirPods 3 Pro", "AirPods 22"})
            assertEquals(-1, IslandModels.identify(s),s);
    }

    @Test void speakersAndHuaweiVariantsStaySeparate() {
        assertEquals(4,IslandModels.identify("JBL GO 3"));
        assertEquals(4,IslandModels.identify("JBL GO3"));
        assertEquals(7,IslandModels.identify("HUAWEI FreeClip 2"));
        assertEquals(7,IslandModels.identify("华为 FreeClip２"));
        for (String s : new String[]{"Go 3", "JBL GO 4", "JBL GO 30", "LE_JBL GO 3", "JBL GO 3 Plus",
                "FreeClip", "FreeClip 2 S", "FreeClip 2 典藏版", "HUAWEI FreeClip 2 (Collector’s Edition)"})
            assertEquals(-1,IslandModels.identify(s),s);
    }

    @Test void aConfirmedGenerationDoesNotOverrideOtherHardware() {
        var choices=java.util.Map.of("device6","one","device5","two","device3","speaker");
        assertEquals(6,IslandModels.resolve("AirPods",null,"one",choices));
        assertEquals(5,IslandModels.resolve("AirPods","AirPods (2)","two",choices));
        assertEquals(-1,IslandModels.resolve("AirPods","AirPods (2)","other",choices));
        assertEquals(1,IslandModels.resolve("WH-1000XM3","AirPods 2","one",choices));
        assertEquals(-1,IslandModels.resolve("AirPods Pro 2","AirPods 3","one",choices));
        assertEquals(-1,IslandModels.resolve("Other speaker","Acton III","speaker",choices));
        assertEquals(-1,IslandModels.resolve("LE_AirPods 2","AirPods 2","two",choices));
    }
}
