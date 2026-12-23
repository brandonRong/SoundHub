// SPDX-License-Identifier: GPL-3.0-only
// Independent Java implementation. Interoperability reference for firmware 8.2.2:
// https://github.com/anpct/marshall-acton3-ble (MIT, Copyright (c) 2026 anpct).
package io.github.omegadestroyer.pairfree.island;

import java.util.UUID;
import java.util.regex.Pattern;

/** Only the known Acton III audio controls. Fail closed if a different firmware uses another layout. */
final class ActonProtocol {
    static final UUID SERVICE = UUID.fromString("0000fccd-0000-1000-8000-00805f9b34fb");
    static final UUID LIMIT = UUID.fromString("00000008-1337-1dea-feed-c0ffee70c0de");
    static final UUID VOLUME = UUID.fromString("00000007-1337-1dea-feed-c0ffee70c0de");
    static final UUID TONE = UUID.fromString("0000000f-1337-1dea-feed-c0ffee70c0de");
    private static final Pattern NAME = Pattern.compile(
            "(?:bluetoothle|ble|le)?(?:marshall)?acton(?:iii|3|ⅲ)(?:bluetoothle|ble|le)?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    enum Knob {
        LEVEL("音量", 31), BASS("低音", 10), TREBLE("高音", 10);
        final String label;
        final int max;
        Knob(String label, int max) { this.label = label; this.max = max; }

        byte checked(int value) {
            if (value < 0 || value > max) throw new IllegalArgumentException("Out of range");
            return (byte) value;
        }
    }

    static boolean matches(String name) {
        return name != null && NAME.matcher(name.replaceAll("[\\s_\\-()\\[\\]]", "")).matches();
    }

    static int single(byte[] packet) {
        if (packet == null || packet.length != 1) throw new IllegalArgumentException("Unexpected volume");
        return Knob.LEVEL.checked(packet[0] & 255);
    }

    static void validateLimit(byte[] packet) {
        if (single(packet) != Knob.LEVEL.max) throw new IllegalArgumentException("Unknown scale");
    }

    static void validateTone(byte[] tone) {
        if (tone == null || tone.length != 5 || tone[1] != -1 || tone[2] != -1 || tone[3] != -1) {
            throw new IllegalArgumentException("Unexpected equalizer");
        }
        Knob.BASS.checked(tone[0] & 255);
        Knob.TREBLE.checked(tone[4] & 255);
    }

    static byte[] setTone(byte[] fresh, Knob knob, int value) {
        validateTone(fresh);
        if (knob != Knob.BASS && knob != Knob.TREBLE) throw new IllegalArgumentException("Not a tone control");
        byte[] packet = fresh.clone();
        packet[knob == Knob.BASS ? 0 : 4] = knob.checked(value);
        return packet;
    }

    /** A tone never contains a volume. Both bands share one acknowledgement. */
    static final class Tone {
        final int bass, treble;
        Tone(int bass, int treble) {
            this.bass = Knob.BASS.checked(bass);
            this.treble = Knob.TREBLE.checked(treble);
        }
        boolean same(Reading other) { return bass == other.bass && treble == other.treble; }
        String label() { return "低音 " + bass + "  ·  高音 " + treble; }
        int encode() { return bass * 11 + treble; }
        static Tone decode(int code) {
            return code < 0 || code > 120 ? null : new Tone(code / 11, code % 11);
        }
        byte[] applyTo(byte[] fresh) {
            validateTone(fresh);
            byte[] next = fresh.clone();
            next[0] = (byte) bass;
            next[4] = (byte) treble;
            return next;
        }
    }

    static final class Reading {
        final int level;
        final int bass;
        final int treble;

        Reading(int level, byte[] tone) {
            validateTone(tone);
            this.level = Knob.LEVEL.checked(level);
            bass = tone[0];
            treble = tone[4];
        }

        int at(Knob knob) {
            if (knob == Knob.LEVEL) return level;
            return knob == Knob.BASS ? bass : treble;
        }
    }

    private ActonProtocol() {}
}
