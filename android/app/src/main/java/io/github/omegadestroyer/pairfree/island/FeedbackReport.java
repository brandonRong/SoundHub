// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The preview and the browser must use the very same snapshot, even if the connection changes. */
public final class FeedbackReport {
    public static final String PROJECT = "https://github.com/brandonRong/SoundHub";
    public static final String ISSUES = PROJECT + "/issues";
    public static final String UPSTREAM = "https://github.com/Omega-Destroyer/PairFree";
    public static final String BASE = "v0.31.0";
    static final int MAX_LINK = 6000;
    static final int MAX_DESCRIPTION = 240;
    final String title, body, url;
    final int included;
    private FeedbackReport(String title, String body, int included) {
        this.title = title;
        this.body = body;
        this.included = included;
        this.url = ISSUES + "/new?title=" + encode(title) + "&body=" + encode(body);
    }
    private static String encode(String value) {
        try { return URLEncoder.encode(value, StandardCharsets.UTF_8.name()); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }

    static FeedbackReport prepare(String description, String version, int api, List<String> entries, boolean include) {
        String text = description.trim();
        String shortTitle = text.replaceAll("\\s+", " ");
        if (shortTitle.codePointCount(0, shortTitle.length()) > 44)
            shortTitle = shortTitle.substring(0, shortTitle.offsetByCodePoints(0, 44)) + "…";
        String title = "[声屿] " + (shortTitle.isEmpty() ? "使用反馈" : shortTitle);
        String header = (text.isEmpty() ? "请补充遇到的问题和操作步骤。" : text)
                + "\n\n声屿 " + version + " · Android API " + api + " · PairFree " + BASE;
        FeedbackReport best = new FeedbackReport(title, header, 0);
        if (!include) return best;
        for (int i = entries.size()-1; i >= 0; i--) {
            int size = entries.size() - i;
            String body = header + "\n\n最近 " + size + " 条本机事件\n" + "~~~text\n"
                    + String.join("\n", entries.subList(i, entries.size())) + "\n~~~";
            FeedbackReport more = new FeedbackReport(title, body, size);
            if (more.url.length() > MAX_LINK) break;
            best = more;
        }
        return best;
    }
}
