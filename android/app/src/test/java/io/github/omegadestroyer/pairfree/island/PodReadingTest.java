// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PodReadingTest {
    private byte[] ad(int product, int buds, int box) {
        byte[] bytes = new byte[31];
        bytes[0]=30;bytes[1]=-1;bytes[2]=0x4c;bytes[4]=7;bytes[5]=25;bytes[6]=1;
        bytes[7]=(byte)product;bytes[8]=32;bytes[10]=(byte)buds;bytes[11]=(byte)box;
        return bytes;
    }

    @Test void filtersBothGenerationsOtherProductsAndEveryTruncation() {
        var two = ad(15, 0x83, 0x46);
        var three = ad(19, 0x5A, 0xFF);
        assertNull(PodReading.decode(5, three));
        assertNull(PodReading.decode(6, two));
        assertNull(PodReading.decode(5, ad(14, 0x61, 0x12)));
        assertNull(PodReading.decode(6, ad(20, 0x61, 0x12)));
        for (int i = 0; i < two.length; i++) assertNull(PodReading.decode(5, Arrays.copyOf(two, i)));
        assertEquals("双耳约 30% / 80%  ·  盒约 60%", PodReading.decode(5, two).summary());
        assertEquals("双耳约 50% / 100%  ·  盒未上报", PodReading.decode(6, three).summary());
        two[5]=24;
        assertNull(PodReading.decode(5,two));
    }

    @Test void flagOrOrderChangeNeverAssignsUnreliableSides() {
        byte[] bytes = new byte[42];
        bytes[0]=4; bytes[1]=-1; bytes[2]=0x4c; bytes[4]=0x12;
        System.arraycopy(ad(19,0x0A,0x12),0,bytes,5,31);
        bytes[36]=4;bytes[37]=-1;bytes[38]=0x4c;bytes[40]=0x12;
        PodReading.Window w=new PodReading.Window();
        w.accept("1",PodReading.decode(6,bytes));
        assertFalse(w.result().contains("%"));
        bytes[14]=0x40;bytes[15]=(byte)0xA0;
        w.accept("1",PodReading.decode(6,bytes));
        assertEquals("双耳约 0% / 100%  ·  盒约 20%", w.result());
    }

    @Test void ambiguousAndUnknownDataDoNotMasqueradeAsRealReadings() {
        PodReading.Window w = new PodReading.Window();
        var one = PodReading.decode(5,ad(15,0xfa,0xdf));
        w.accept("A",one);
        w.accept("A",one);
        assertEquals("单耳约 100%  ·  盒未上报", w.result());
        w.accept("A",PodReading.decode(5,ad(15,0xff,0xff)));
        assertFalse(w.result().contains("%"));
        w.accept("B",one);
        w.accept("A",one);
        w.accept("A",one);
        assertTrue(w.result().contains("多个同型号"));
        assertFalse(w.result().contains("%"));
    }
}
