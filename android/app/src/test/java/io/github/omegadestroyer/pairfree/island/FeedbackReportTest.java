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
        FeedbackReport draft = FeedbackReport.prepare(FeedbackReport.Channel.GITHUB, text,"1.3",36,List.of("event"),true);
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
        FeedbackReport draft=FeedbackReport.prepare(FeedbackReport.Channel.GITHUB, note,"1.3",36,events,true);
        assertTrue(draft.url.length()<=FeedbackReport.MAX_LINK);
        assertTrue(draft.body.startsWith(note));
        assertTrue(draft.included>0 && draft.included<80);
        assertFalse(draft.body.contains(events.get(0)));
        assertTrue(draft.body.contains(String.join("\n",events.subList(80-draft.included,80))));
        assertTrue(draft.body.endsWith("~~~"));
    }

    @Test void gitCodeKeepsAllEventsOffTheUrlAndDoesNotApplyGithubLengthLimit() {
        ArrayList<String> events = new ArrayList<>();
        for (int i=0; i<80; i++) events.add("FreeClip 2  控制通道断开 " + i);
        String text = "连接 #+& 电量⚡\n重新连接";
        FeedbackReport draft = FeedbackReport.prepare(FeedbackReport.Channel.GITCODE, text, "1.3", 36, events, true);
        assertEquals("https://gitcode.com/brandonRong/SoundHub/issues/new", draft.url);
        assertEquals(80, draft.included);
        assertTrue(draft.body.startsWith(text));
        assertTrue(draft.body.contains(String.join("\n", events)));
        assertFalse(draft.title.contains("\n"));
        assertNotEquals(draft.url, FeedbackReport.prepare(FeedbackReport.Channel.GITHUB, text, "1.3", 36, events, true).url);
    }

    @Test void omittingEventsLeavesNoJournalInEitherDraft() {
        for (FeedbackReport.Channel target : FeedbackReport.Channel.values()) {
            FeedbackReport skip=FeedbackReport.prepare(target,"用户描述","1.3",36,List.of("UNWANTED"),false);
            assertEquals(0,skip.included);
            assertFalse(skip.body.contains("UNWANTED"));
            assertFalse(skip.url.contains("UNWANTED"));
            assertFalse(skip.body.contains("条本机事件"));
        }
    }
}
