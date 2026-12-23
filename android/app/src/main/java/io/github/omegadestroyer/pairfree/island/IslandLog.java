// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Only known event codes and catalogue slots enter this journal. No arbitrary log text. */
public final class IslandLog {
    public enum Event {
        PERMISSION_GRANTED("已授权附近设备"), NO_PERMISSION("缺少蓝牙权限"), BLUETOOTH_OFF("蓝牙关闭"),
        OPEN("打开设备"), PAIR("未找到匹配设备"), BIND("手动关联"), UNBIND("解除关联"),
        CONNECTING("开始连接"), CONNECTED("控制通道已连接"), RECONNECTING("尝试重连"),
        IDLE("控制已断开"), COULD_NOT_OPEN("控制通道打开失败"), LOST("连接中断"),
        NO_SCAN_PERMISSION("缺少扫描权限"), NEEDS_NEWER_ANDROID("系统不支持此通道"),
        HIDDEN_BY_ANDROID("系统限制控制通道"), NOT_FOUND("未发现设备"),
        ACTON_READ("读回音箱设置"), ACTON_WRITE("请求调整音箱"), ACTON_ERROR("音箱控制断开"),
        MEDIA("打开媒体控制"), WRONG_ROUTE("媒体输出未匹配"), MEDIA_ERROR("媒体操作被系统拒绝"),
        KEY("请求播放控制"), VOLUME("请求调整媒体音量"), PRESET("请求切换音效或场景"),
        POWER_READ("已读到设备电量"), PRESET_MATCH("读回设置与请求一致"), PRESET_TIMEOUT("尚未读到目标设置"),
        PRESET_UNAVAILABLE("设备状态已变，取消快捷调节");
        final String text;
        Event(String text) { this.text = text; }
    }

    private static final int LIMIT = 80;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);
    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("island-diagnostics", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled", true); }
    static synchronized void enable(Context c, boolean value) { prefs(c).edit().putBoolean("enabled", value).apply(); }
    static synchronized void clear(Context c) { prefs(c).edit().remove("entries").apply(); }

    public static synchronized void record(Context c, int slot, Event event) {
        if (!enabled(c)) return;
        String model = slot >= 0 && slot < IslandModels.COUNT ? IslandModels.NAME[slot] : "声屿";
        List<String> entries = entries(c);
        entries.add(LocalTime.now().format(TIME) + "  " + model + "  " + event.text);
        if (entries.size() > LIMIT) entries.remove(0);
        prefs(c).edit().putString("entries", String.join("\n", entries)).apply();
    }

    static synchronized List<String> entries(Context c) {
        ArrayList<String> entries = new ArrayList<>();
        String raw = prefs(c).getString("entries", "");
        if (!raw.isEmpty()) java.util.Collections.addAll(entries, raw.split("\n"));
        return entries;
    }
    private IslandLog() {}
}
