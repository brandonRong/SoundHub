// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;
import java.util.List;
import java.util.Locale;

/** A connection is not an active route. The shelf and each key press use this same check. */
public final class MediaOutput {
    private static final AudioAttributes MUSIC = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    static String address(Context context) {
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            return null;
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio == null) return null;
        try {
            AudioDeviceInfo target;
            if (Build.VERSION.SDK_INT >= 33) {
                List<AudioDeviceInfo> outputs = audio.getAudioDevicesForAttributes(MUSIC);
                if (outputs.size() != 1) return null;
                target = outputs.get(0);
            } else {
                MediaRouter router = context.getSystemService(MediaRouter.class);
                MediaRouter.RouteInfo route = router == null ? null : router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
                if (route == null || route.getDeviceType() != MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH) return null;
                target = null;
                for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                    if (!wireless(d)) continue;
                    if (target != null) return null;
                    target = d;
                }
            }
            if (target == null || !wireless(target)) return null;
            String raw = target.getAddress();
            if (raw == null) return null;
            String a = raw.toUpperCase(Locale.ROOT);
            if (!BluetoothAdapter.checkBluetoothAddress(a) || "02:00:00:00:00:00".equals(a)
                    || "00:00:00:00:00:00".equals(a)) return null;
            return a;
        } catch (SecurityException | IllegalStateException | UnsupportedOperationException e) {
            return null;
        }
    }

    private static boolean wireless(AudioDeviceInfo d) {
        int type = d.getType();
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET
                || type == AudioDeviceInfo.TYPE_BLE_SPEAKER;
    }

    /** Hand control to the foreground system UI. Do not switch or pair a device silently. */
    public static void choose(Context context) {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                if (MediaRouter2.getInstance(context).showSystemOutputSwitcher()) return;
            } catch (SecurityException | IllegalStateException | UnsupportedOperationException ignored) {
                // An OEM may disable the output picker.
            }
        }
        try { context.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(context, "请从手机控制中心切换媒体输出", Toast.LENGTH_LONG).show();
        }
    }

    /** UI-only observers. Selecting an already connected device need not add or remove a device. */
    static final class Watch implements AutoCloseable {
        private final AudioManager audio;
        private final MediaRouter router;
        private final Runnable changed;
        private boolean active;
        private final AudioDeviceCallback devices = new AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { update(); }
            @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { update(); }
        };
        private final AudioManager.AudioPlaybackCallback players = new AudioManager.AudioPlaybackCallback() {
            @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) { update(); }
        };
        private final MediaRouter.SimpleCallback routes = new MediaRouter.SimpleCallback() {
            @Override public void onRouteSelected(MediaRouter r, int type, MediaRouter.RouteInfo info) { update(); }
            @Override public void onRouteUnselected(MediaRouter r, int type, MediaRouter.RouteInfo info) { update(); }
            @Override public void onRouteVolumeChanged(MediaRouter r, MediaRouter.RouteInfo info) { update(); }
        };
        Watch(Context context, Runnable changed) {
            this.changed = changed;
            audio = context.getSystemService(AudioManager.class);
            router = context.getSystemService(MediaRouter.class);
            active = true;
            Handler main = new Handler(Looper.getMainLooper());
            if (audio != null) {
                audio.registerAudioDeviceCallback(devices, main);
                audio.registerAudioPlaybackCallback(players, main);
            }
            if (router != null) router.addCallback(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, routes);
        }
        private void update() { if (active) changed.run(); }
        @Override public void close() {
            if (!active) return;
            active = false;
            if (router != null) router.removeCallback(routes);
            if (audio != null) {
                audio.unregisterAudioDeviceCallback(devices);
                audio.unregisterAudioPlaybackCallback(players);
            }
        }
    }

    private MediaOutput() {}
}
