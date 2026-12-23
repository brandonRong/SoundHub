// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.content.Context;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

import static io.github.omegadestroyer.pairfree.island.IslandModels.*;

/** Independent of vendor control sessions, with a fresh route check before every action. */
public final class MediaActivity extends IslandPage {
    private AudioManager audio;
    private String address;
    private int slot;
    private TextView route, volume, down, up;
    private final ArrayList<View> playback = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable update = this::refresh;
    private MediaOutput.Watch watch;
    private PodMeter meter;

    public static void open(Context context, int slot, String address) {
        context.startActivity(new Intent(context, MediaActivity.class).putExtra("slot", slot).putExtra("address", address));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        address = getIntent().getStringExtra("address");
        slot = getIntent().getIntExtra("slot", -1);
        if (slot < 0 || slot >= COUNT || !BluetoothAdapter.checkBluetoothAddress(address)) {
            finish(); return;
        }
        audio = getSystemService(AudioManager.class);
        title("媒体控制");
        LinearLayout header = group(20);
        add(header, label(BRAND[slot], 12, pine, true), 0);
        add(header, label(NAME[slot], 25, ink, true), 4);
        header.addView(new IslandArt(this, slot), lp(-1, 146, 14));
        route = label("", 14, secondary, true);
        route.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(header, route, 14);
        LinearLayout group = group(12);
        add(group, label("手机媒体音量", 16, ink, true), 0);
        LinearLayout levels = row(false);
        down = button("−", pine, mint, () -> adjust(AudioManager.ADJUST_LOWER));
        up = button("+", pine, mint, () -> adjust(AudioManager.ADJUST_RAISE));
        down.setContentDescription("降低一级媒体音量");
        up.setContentDescription("提高一级媒体音量");
        levels.addView(down, lp(58,-2,0));
        volume = label("—", 20, ink, true);
        volume.setGravity(Gravity.CENTER);
        levels.addView(volume, flex());
        levels.addView(up, lp(58,-2,0));
        add(group, levels, 12);
        LinearLayout transport = row(false);
        mediaButton(transport, "上一首", KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        mediaButton(transport, "播放/暂停", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        mediaButton(transport, "下一首", KeyEvent.KEYCODE_MEDIA_NEXT);
        add(group, transport, 16);
        add(group, label("仅在系统媒体输出匹配时启用。按键控制手机当前播放器，切歌等操作取决于播放器支持情况。", 13, secondary, false), 14);
        if (isAirPods(slot)) {
            meter = new PodMeter(this, slot);
            add(body, label("专用通道可用时，请在耳机控制页查看分耳电量。开盖估算无需打开专用通道。", 13, secondary, false), 12);
        }
        LinearLayout tools = row(false);
        tools.addView(button("切换输出", paper, pine, () -> MediaOutput.choose(this)), flex());
        tools.addView(new Space(this), lp(8,1,0));
        tools.addView(button("重新检查输出", pine, mint, this::refresh), flex());
        add(body, tools, 16);
        add(body, button("蓝牙设置", pine, tint, this::bluetoothSettings), 10);
        IslandLog.record(this, slot, IslandLog.Event.MEDIA);
    }

    private void mediaButton(LinearLayout parent, String text, int code) {
        if (!playback.isEmpty()) parent.addView(new Space(this), lp(6,1,0));
        TextView key = button(text, paper, pine, () -> send(code));
        key.setPadding(dp(2),0,dp(2),0);
        key.setTextSize(compact ? 12 : 14);
        LinearLayout.LayoutParams p = flex();
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) p.weight = 1.42f;
        parent.addView(key, p);
        playback.add(key);
    }

    @Override protected void onStart() {
        super.onStart();
        if (audio == null) return;
        if (meter != null) meter.visible(true);
        watch = new MediaOutput.Watch(this, this::refresh);
        refresh();
    }
    @Override protected void onResume() {
        super.onResume();
        refresh();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refresh();
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (meter != null && request == PodMeter.PERMISSION) meter.afterPermission();
    }
    @Override protected void onStop() {
        if (watch != null) { watch.close(); watch = null; }
        if (meter != null) meter.visible(false);
        main.removeCallbacks(update);
        super.onStop();
    }
    @Override public boolean onKeyUp(int key, KeyEvent event) {
        boolean result = super.onKeyUp(key, event);
        if (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) main.postDelayed(update, 150);
        return result;
    }

    boolean matchesOutput() {
        return address != null && address.equalsIgnoreCase(MediaOutput.address(this));
    }

    private static void enable(View view, boolean on) {
        view.setEnabled(on);
        view.setAlpha(on ? 1f : .38f);
    }
    private boolean refresh() {
        if (audio == null || route == null) return false;
        boolean active = matchesOutput();
        if (meter != null) meter.output(active);
        route.setText(active ? "当前媒体输出与设备匹配" : "无法确认此设备为媒体输出，请在系统中选择后重试");
        route.setTextColor(active ? pine : secondary);
        int stream = AudioManager.STREAM_MUSIC;
        int value = audio.getStreamVolume(stream), max = audio.getStreamMaxVolume(stream);
        boolean fixed = audio.isVolumeFixed();
        volume.setText(!active ? "—" : fixed ? "音量固定" : value + " / " + max);
        enable(down, active && !fixed && value > audio.getStreamMinVolume(stream));
        enable(up, active && !fixed && value < max);
        for (View key : playback) enable(key, active);
        return active;
    }

    private boolean guard() {
        if (refresh()) return true;
        IslandLog.record(this, slot, IslandLog.Event.WRONG_ROUTE);
        message("媒体输出已变化，操作已取消");
        return false;
    }
    private void adjust(int direction) {
        if (!guard() || audio.isVolumeFixed()) return;
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
            IslandLog.record(this, slot, IslandLog.Event.VOLUME);
            refresh();
            main.postDelayed(update, 200);
        } catch (SecurityException e) { rejected(); }
    }
    private void send(int code) {
        if (!guard()) return;
        try {
            long t = SystemClock.uptimeMillis();
            audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0));
            audio.dispatchMediaKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0));
            IslandLog.record(this, slot, IslandLog.Event.KEY);
        } catch (SecurityException e) { rejected(); }
    }
    private void rejected() {
        IslandLog.record(this, slot, IslandLog.Event.MEDIA_ERROR);
        message("系统未允许此操作");
        refresh();
    }
}
