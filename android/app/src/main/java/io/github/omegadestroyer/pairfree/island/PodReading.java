// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

/**
 * Only the public, coarse power fields of a Proximity Pairing record. No identifiers,
 * payload suffixes or guesses about the primary bud's side are kept. Product numbers
 * are the two ordinary generations in data/apple/devices.json, little endian on air.
 * See SOUNDHUB.md for references and real-device limitations.
 */
final class PodReading {
    static final int APPLE = 0x004c;
    static int model(int slot) {
        if (slot == IslandModels.PODS2) return 0x200f;
        if (slot == IslandModels.PODS3) return 0x2013;
        throw new IllegalArgumentException("Unsupported earphones");
    }

    private final int low, high, box;

    private PodReading(int a, int b, int box) {
        this.low = Math.min(a, b);
        this.high = Math.max(a, b);
        this.box = box;
    }

    private static int level(int n) { return n <= 10 ? n * 10 : -1; }

    /** An AD record may contain more than one field for the Apple manufacturer. */
    static PodReading decode(int slot, byte[] bytes) {
        if (bytes == null || !IslandModels.isAirPods(slot)) return null;
        for (int start = 0; start < bytes.length; ) {
            int length = bytes[start++] & 255;
            if (length == 0 || length > bytes.length - start) break;
            int end = start + length;
            if (length >= 30 && (bytes[start] & 255) == 255 && bytes[start + 1] == APPLE && bytes[start + 2] == 0) {
                int i = start + 3;
                if (bytes[i] == 7 && bytes[i + 1] == 25 &&
                        ((bytes[i + 3] & 255) | ((bytes[i + 4] & 255) << 8)) == model(slot)) {
                    int buds = bytes[i + 6] & 255;
                    return new PodReading(level(buds >> 4), level(buds & 15), level(bytes[i + 7] & 15));
                }
            }
            start = end;
        }
        return null;
    }

    boolean known() { return high >= 0 || box >= 0; }

    String summary() {
        String buds = high < 0 ? "耳机未上报" : low < 0 ? "单耳约 " + high + "%"
                : "双耳约 " + low + "% / " + high + "%";
        return buds + "  ·  " + (box < 0 ? "盒未上报" : "盒约 " + box + "%");
    }

    /** Require multiple matching observations. A second source invalidates the whole reading. */
    static final class Window {
        private Object source;
        private PodReading recent;
        private int count;
        private boolean ambiguous;
        void accept(Object from, PodReading value) {
            if (from == null || value == null || ambiguous) return;
            if (source == null) source = from;
            if (!source.equals(from)) {
                ambiguous = true;
                recent = null;
                source = null;
                return;
            }
            if (!value.known()) { count = 0; recent = null; return; }
            count = recent != null && value.low == recent.low && value.high == recent.high && value.box == recent.box
                    ? count + 1 : 1;
            recent = value;
        }
        String result() {
            if (ambiguous) return "附近有多个同型号信号，无法区分。请远离其他耳机后重试。";
            if (count >= 2) return recent.summary();
            return source == null ? "未收到同型号电量广播，请靠近手机并打开充电盒。"
                    : "未收到稳定的电量数据，部分固件不会广播电量。";
        }
    }
}
