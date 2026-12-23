// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.text.Normalizer;
import java.util.Locale;

/** Slots are labels, never evidence of a live device. Prefer the remote name over a local alias. */
public final class IslandModels {
    public static final String[] BRAND = {"BOSE", "SONY", "SONY", "MARSHALL"};
    public static final String[] NAME = {"QC Earbuds II", "WH-1000XM3", "WF-1000XM3", "Acton III"};
    static final String[] APP = {"Bose", "Sony | Sound Connect", "Sony | Sound Connect", "Marshall Bluetooth"};
    static final String[] PACKAGE = {"com.bose.bosemusic", "com.sony.songpal.mdr", "com.sony.songpal.mdr", "com.zoundindustries.marshallbt"};
    static final String[] DETAIL = {
        "在声屿里调节消噪模式、低中高音和触控。ActiveSense、专属校准和固件更新请用 Bose。",
        "在声屿里调节降噪、环境声和均衡器。自动场景、语音包和固件更新请用 Sound Connect。",
        "在声屿里查看双耳电量，调节环境声、触控和音效。自动场景、语音包和固件更新请用 Sound Connect。",
        "在声屿里调节音量、低音和高音。摆位补偿和固件更新请用 Marshall Bluetooth。"
    };
    public static int identify(String raw) {
        if (raw == null) return -1;
        // Chinese Bluetooth names may use a single Roman numeral (Ⅱ, Ⅲ) or full-width letters.
        String name = Normalizer.normalize(raw, Normalizer.Form.NFKC).toUpperCase(Locale.ROOT);
        String v = name.replaceAll("[^A-Z0-9]", "");
        if (v.startsWith("LE") || v.contains("ULTRA")) return -1;
        if (v.matches(".*(?:QUIETCOMFORT|QC)(?:EARBUDS|EB)(?:II|2)(?![I0-9]).*")
                || v.matches(".*BOSE(?:QC|QUIETCOMFORT)(?:II|2)EARBUDS.*")
                || name.matches(".*消噪耳塞\\s*(?:II(?![IV0-9])|二代).*")) return 0;
        if (v.matches(".*WH1000XM3(?![0-9]).*")) return 1;
        if (v.matches(".*WF1000XM3(?![0-9]).*")) return 2;
        if (v.matches(".*ACTON(?:III|3)(?![IV0-9]).*")) return 3;
        return -1;
    }
    private IslandModels() {}
}
