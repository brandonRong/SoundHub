package io.github.omegadestroyer.pairfree.island;
import java.util.Arrays;
import static io.github.omegadestroyer.pairfree.island.ActonProtocol.*;

public class ActonChecks {
    static int checks;
    static void check(boolean ok) { if (!ok) throw new AssertionError("failed at " + checks); checks++; }
    static void reject(Runnable invalid) {
        try { invalid.run(); } catch (IllegalArgumentException expected) { checks++; return; }
        throw new AssertionError("accepted invalid input");
    }
    public static void main(String... args) {
        for (String s : new String[]{"ACTON III","LE_ACTON III","Marshall Acton 3","Marshall Acton Ⅲ [LE]"}) check(matches(s));
        for (String s : new String[]{null,"ACTON II","ACTON IV","ACTON III other","HEDDON","Sony WH-1000XM3"}) check(!matches(s));
        for (int level=0; level<256; level++) {
            byte[] packet = {(byte) level};
            if (level == 31) { validateLimit(packet); checks++; }
            else reject(() -> validateLimit(packet));
            if (level < 32) check(single(packet) == level);
            else reject(() -> single(packet));
        }
        reject(() -> single(null));
        reject(() -> single(new byte[2]));
        byte[] valid = {4,-1,-1,-1,8};
        reject(() -> validateTone(null));
        reject(() -> validateTone(new byte[4]));
        reject(() -> validateTone(new byte[6]));
        reject(() -> validateTone(new byte[]{0,-1,-1,0,0}));
        reject(() -> validateTone(new byte[]{11,-1,-1,-1,0}));
        reject(() -> validateTone(new byte[]{8,-1,-1,-1,-1}));
        reject(() -> setTone(valid, Knob.BASS, -1));
        reject(() -> setTone(valid, Knob.TREBLE, 11));
        reject(() -> setTone(valid, Knob.LEVEL, 3));
        reject(() -> Knob.LEVEL.checked(32));
        reject(() -> Knob.LEVEL.checked(-1));
        for (byte bass=0; bass<=10; bass++) for (byte treble=0; treble<=10; treble++) {
            byte[] tune = {bass,-1,-1,-1,treble};
            for (byte request=0; request<=10; request++) {
                byte[] before = tune.clone();
                byte[] a = setTone(tune, Knob.BASS, request);
                byte[] b = setTone(tune, Knob.TREBLE, request);
                check(Arrays.equals(tune,before));
                check(Arrays.equals(a,new byte[]{request,-1,-1,-1,treble}));
                check(Arrays.equals(b,new byte[]{bass,-1,-1,-1,request}));
                check(new Reading(31,a).at(Knob.BASS) == request);
                check(new Reading(0,b).at(Knob.TREBLE) == request);
            }
        }
        System.out.println("Acton III protocol and model matching: PASS " + checks + " assertions.");
    }
}
