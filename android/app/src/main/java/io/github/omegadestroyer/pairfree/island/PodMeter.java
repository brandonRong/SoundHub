// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.*;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Collections;
import java.util.List;

/** A single explicit eight-second reading, scoped to the foreground screen and active audio route. */
@SuppressLint({"MissingPermission", "SetTextI18n"})
final class PodMeter {
    static final int PERMISSION = 86;
    private final MediaActivity page;
    private final int slot;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView result, button;
    private BluetoothLeScanner scanner;
    private ScanCallback callback;
    private boolean enabled, visible;
    private PodReading.Window window;
    private final Runnable timeout = () -> { if (window != null) finish(window.result()); };

    PodMeter(MediaActivity page, int slot) {
        this.page = page;
        this.slot = slot;
        LinearLayout panel = page.group(12);
        page.add(panel, page.label("开盖估算电量", 16, page.ink, true), 0);
        result = page.label("", 14, page.pine, true);
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.add(panel, result, 10);
        page.add(panel, page.label("请在附近只有自己这副耳机时开盖。按型号接收 8 秒广播，无法核实归属。双耳按电量从低到高排列，不分左右，约每 10% 一档。", 13, page.secondary, false), 9);
        button = page.button("估算一次", page.pine, page.mint, this::tap);
        page.add(panel, button, 12);
        output(page.matchesOutput());
    }

    void visible(boolean shown) {
        visible = shown;
        if (!shown) stop();
    }

    void output(boolean active) {
        button.setEnabled(active);
        button.setAlpha(active ? 1f : .4f);
        if (!active) {
            stop();
        } else if (!enabled || result.getText().length() == 0) {
            result.setText("靠近手机，打开充电盒后点下方按钮");
        }
        enabled = active;
    }

    private boolean allowed() {
        return page.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
    }

    private void tap() {
        if (callback != null) { finish("已停止估算"); return; }
        if (!page.matchesOutput()) { output(false); return; }
        if (allowed()) start();
        else page.requestPermissions(new String[]{ Manifest.permission.BLUETOOTH_SCAN }, PERMISSION);
    }

    void afterPermission() {
        if (!allowed()) result.setText("需要附近设备扫描权限，播放控制仍可单独使用。");
        else if (visible && !page.isFinishing() && page.matchesOutput()) start();
    }

    private void start() {
        if (callback != null || !visible || !enabled || !allowed() || !page.matchesOutput()) return;
        BluetoothManager manager = page.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        try {
            scanner = adapter == null ? null : adapter.getBluetoothLeScanner();
            if (scanner == null) { finish("手机暂时无法读取蓝牙广播。"); return; }
            int id = PodReading.model(slot);
            ScanFilter model = new ScanFilter.Builder().setManufacturerData(PodReading.APPLE,
                    new byte[]{7, 25, 0, (byte)id, (byte)(id >> 8)}, new byte[]{-1,-1,0,-1,-1}).build();
            ScanSettings settings = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .setReportDelay(500).build();
            window = new PodReading.Window();
            long since = SystemClock.elapsedRealtimeNanos();
            callback = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult item) {
                    if (callback != this || item == null || item.getTimestampNanos() < since) return;
                    ScanRecord record = item.getScanRecord();
                    if (record != null) window.accept(item.getDevice(), PodReading.decode(slot, record.getBytes()));
                }
                @Override public void onBatchScanResults(List<ScanResult> batch) {
                    for (ScanResult item : batch) onScanResult(0, item);
                }
                @Override public void onScanFailed(int error) {
                    if (callback == this) finish("扫描未启动，请稍后重试。");
                }
            };
            button.setText("停止估算");
            button.setContentDescription(button.getText());
            result.setText("正在等待同型号电量广播…");
            main.postDelayed(timeout, 8000);
            scanner.startScan(Collections.singletonList(model), settings, callback);
        } catch (SecurityException | IllegalStateException | UnsupportedOperationException | IllegalArgumentException e) {
            finish("手机未允许读取蓝牙广播，请检查附近设备权限。");
        }
    }

    private void finish(String text) {
        stop();
        if (page.matchesOutput()) { enabled = true; result.setText(text); }
        else output(false);
    }

    void stop() {
        main.removeCallbacks(timeout);
        ScanCallback active = callback;
        callback = null;
        window = null;
        if (scanner != null && active != null) {
            try { scanner.stopScan(active); }
            catch (SecurityException | IllegalStateException | IllegalArgumentException ignored) { }
        }
        scanner = null;
        button.setText("估算一次");
        button.setContentDescription(button.getText());
        result.setText("切换到这副耳机后可估算");
        enabled = false;
    }
}
