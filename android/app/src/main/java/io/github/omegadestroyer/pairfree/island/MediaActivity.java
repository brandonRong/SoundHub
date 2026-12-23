// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

import static io.github.omegadestroyer.pairfree.island.IslandModels.*;

/** The phone owns playback. Do not send the Go 3 commands intended for JBL headphones. */
public final class MediaActivity extends IslandPage {
    private AudioManager audio;
    private String address;
    private int slot;
    private TextView route, volume, down, up;
    private final ArrayList<View> playback = new ArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable update = this::refresh;
    private final AudioDeviceCallback devices = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { refresh(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { refresh(); }
    };
    private final AudioManager.AudioPlaybackCallback players = new AudioManager.AudioPlaybackCallback() {
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) { refresh(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        address = getIntent().getStringExtra("address");
        slot = getIntent().getIntExtra("slot", -1);
        if ((slot != GO && !isAirPods(slot)) || !BluetoothAdapter.checkBluetoothAddress(address)) {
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
        if (isAirPods(slot)) add(body, label("此页可直接控制媒体。耳机电量等功能另需 Apple 控制通道，一加手机通常需要 Android 16 或更高版本。", 13, secondary, false), 15);
        add(body, button("蓝牙设置", paper, pine, this::bluetoothSettings), 16);
        add(body, button("重新检查输出", pine, mint, this::refresh), 10);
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
        audio.registerAudioDeviceCallback(devices, main);
        audio.registerAudioPlaybackCallback(players, main);
        refresh();
    }
    @Override protected void onStop() {
        if (audio != null) {
            audio.unregisterAudioDeviceCallback(devices);
            audio.unregisterAudioPlaybackCallback(players);
        }
        main.removeCallbacks(update);
        super.onStop();
    }
    @Override public boolean onKeyUp(int key, KeyEvent event) {
        boolean result = super.onKeyUp(key, event);
        if (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) main.postDelayed(update, 150);
        return result;
    }

    boolean matchesOutput() {
        if (audio == null || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            return false;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                AudioAttributes music = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
                List<AudioDeviceInfo> outputs = audio.getAudioDevicesForAttributes(music);
                return outputs.size() == 1 && matches(outputs.get(0));
            }
            MediaRouter router = getSystemService(MediaRouter.class);
            if (router == null || router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO).getDeviceType()
                    != MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH) return false;
            AudioDeviceInfo only = null;
            for (AudioDeviceInfo device : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (device.getType() != AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) continue;
                if (only != null) return false;
                only = device;
            }
            return only != null && matches(only);
        } catch (SecurityException | IllegalStateException e) { return false; }
    }

    private boolean matches(AudioDeviceInfo info) {
        return info.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP && address.equalsIgnoreCase(info.getAddress());
    }

    private static void enable(View view, boolean on) {
        view.setEnabled(on);
        view.setAlpha(on ? 1f : .38f);
    }
    private boolean refresh() {
        if (audio == null || route == null) return false;
        boolean active = matchesOutput();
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
