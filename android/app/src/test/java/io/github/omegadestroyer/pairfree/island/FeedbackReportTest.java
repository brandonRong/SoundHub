// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackReportTest {
    @Test void prefillKeepsChineseAndUrlDelimitersInsideTheExpectedFields() {
        String text = "切歌后 + & 100% # ? 连接🚲\n音量没变";
        FeedbackReport draft = FeedbackReport.prepare(text,"1.1",36,List.of("event"),true);
        URI url = URI.create(draft.url);
        assertEquals("https",url.getScheme());
        assertEquals("github.com",url.getHost());
        assertEquals("/brandonRong/SoundHub/issues/new",url.getPath());
        String[] params = url.getRawQuery().split("&");
        assertEquals(2,params.length);
        assertEquals("title="+draft.title,URLDecoder.decode(params[0], StandardCharsets.UTF_8));
        assertEquals("body="+draft.body,URLDecoder.decode(params[1], StandardCharsets.UTF_8));
        assertTrue(draft.body.contains(text));
        assertEquals(1,draft.included);
    }

    @Test void longLogTrimsOnlyOlderWholeEntriesAndKeepsAllUserText() {
        String note="耳".repeat(FeedbackReport.MAX_DESCRIPTION-2)+"🙂";
        ArrayList<String> events=new ArrayList<>();
        for(int i=0;i<80;i++)events.add("设备 "+i+"，控制通道打开失败");
        FeedbackReport draft=FeedbackReport.prepare(note,"1.1",36,events,true);
        assertTrue(draft.url.length()<=FeedbackReport.MAX_LINK);
        assertTrue(draft.body.startsWith(note));
        assertTrue(draft.included>0 && draft.included<80);
        assertFalse(draft.body.contains(events.get(0)));
        assertTrue(draft.body.contains(String.join("\n",events.subList(80-draft.included,80))));
        assertTrue(draft.body.endsWith("~~~"));
    }

    @Test void omittingEventsLeavesNoJournalInTheLink() {
        FeedbackReport skip=FeedbackReport.prepare("用户描述","1.1",36,List.of("UNWANTED"),false);
        assertEquals(0,skip.included);
        assertFalse(skip.body.contains("UNWANTED"));
        assertFalse(skip.url.contains("UNWANTED"));
    }
}
