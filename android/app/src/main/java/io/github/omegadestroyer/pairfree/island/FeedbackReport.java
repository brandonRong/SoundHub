// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The preview and the browser must use the very same snapshot, even if the connection changes. */
public final class FeedbackReport {
    public static final String GITCODE_PROJECT = "https://gitcode.com/brandonRong/SoundHub";
    public static final String GITCODE_ISSUES = GITCODE_PROJECT + "/issues";
    public static final String GITCODE_NEW = GITCODE_ISSUES + "/new";
    public static final String PROJECT = "https://github.com/brandonRong/SoundHub";
    public static final String ISSUES = PROJECT + "/issues";
    public static final String UPSTREAM = "https://github.com/Omega-Destroyer/PairFree";
    public static final String BASE = "v0.31.0";
    enum Channel { GITCODE, GITHUB }

    static final int MAX_LINK = 6000;
    static final int MAX_DESCRIPTION = 240;
    final String title, body, url;
    final int included;
    private FeedbackReport(Channel channel, String title, String body, int included) {
        this.title = title;
        this.body = body;
        this.included = included;
        // The GitCode link deliberately carries no diagnostic data, including in the title.
        this.url = channel == Channel.GITCODE ? GITCODE_NEW
                : ISSUES + "/new?title=" + encode(title) + "&body=" + encode(body);
    }
    private static String encode(String value) {
        try { return URLEncoder.encode(value, StandardCharsets.UTF_8.name()); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }

    static FeedbackReport prepare(Channel channel, String description, String version, int api,
                                  List<String> entries, boolean include) {
        String text = description.trim();
        String shortTitle = text.replaceAll("\\s+", " ");
        if (shortTitle.codePointCount(0, shortTitle.length()) > 44)
            shortTitle = shortTitle.substring(0, shortTitle.offsetByCodePoints(0, 44)) + "…";
        String title = "[声屿] " + (shortTitle.isEmpty() ? "使用反馈" : shortTitle);
        String header = (text.isEmpty() ? "请补充遇到的问题和操作步骤。" : text)
                + "\n\n声屿 " + version + " · Android API " + api + " · PairFree " + BASE;
        if (!include || entries.isEmpty()) return new FeedbackReport(channel, title, header, 0);
        if (channel == Channel.GITCODE)
            return new FeedbackReport(channel, title, withLog(header, entries), entries.size());

        FeedbackReport best = new FeedbackReport(channel, title, header, 0);
        for (int i = entries.size() - 1; i >= 0; i--) {
            List<String> recent = entries.subList(i, entries.size());
            FeedbackReport more = new FeedbackReport(channel, title, withLog(header, recent), recent.size());
            if (more.url.length() > MAX_LINK) break;
            best = more;
        }
        return best;
    }

    private static String withLog(String header, List<String> entries) {
        return header + "\n\n最近 " + entries.size() + " 条本机事件\n~~~text\n"
                + String.join("\n", entries) + "\n~~~";
    }
}
