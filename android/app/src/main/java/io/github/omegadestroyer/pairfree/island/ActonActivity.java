// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;

import static io.github.omegadestroyer.pairfree.island.ActonProtocol.*;

/** Foreground-only control of the selected speaker, independent of its audio connection. */
@SuppressLint({"MissingPermission", "SetTextI18n"})
public final class ActonActivity extends Activity implements ActonLink.Listener {
    private static final int CONNECT = 41, SCAN = 42;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ActonLink link = new ActonLink(this);
    private final LinkedHashMap<String, BluetoothDevice> seen = new LinkedHashMap<>();
    private final SeekBar[] bars = new SeekBar[3];
    private final TextView[] amounts = new TextView[3];
    private BluetoothAdapter adapter;
    private BluetoothDevice speaker, peer;
    private BluetoothLeScanner scanner;
    private ScanCallback scan;
    private final Runnable finishSearch = this::showMatches;
    private String requested;
    private boolean visible, resumeLink;
    private Reading latest;
    private TextView state, message;
    private Button sync, find, tones, saveTone;
    private static final String[] FAVORITES = {"桌面", "客厅", "夜听"};
    private AlertDialog dialog;
    private int page, panel, ink, secondary, accent, onAccent, highlight, track;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        adapter = manager == null ? null : manager.getAdapter();
        requested = getIntent().getStringExtra("address");
        buildScreen();
        idle("请选择已配对的 Acton III。");
        resumeLink = requested != null;
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        if (resumeLink) {
            resumeLink = false;
            if (peer == null) begin(CONNECT);
            else if (allowed(Manifest.permission.BLUETOOTH_CONNECT)) attach(peer);
        }
    }

    @Override protected void onStop() {
        visible = false;
        resumeLink = peer != null && latest != null;
        if (dialog != null) dialog.dismiss();
        idle("控制已暂停，点按按钮重新连接。");
        super.onStop();
    }

    private boolean allowed(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void begin(int action) {
        if (!visible || isFinishing()) return;
        if (adapter == null) { idle("此设备不支持蓝牙。"); return; }
        if (!allowed(Manifest.permission.BLUETOOTH_CONNECT) ||
                (action == SCAN && !allowed(Manifest.permission.BLUETOOTH_SCAN))) {
            requestPermissions(action == SCAN
                    ? new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}
                    : new String[]{Manifest.permission.BLUETOOTH_CONNECT}, action);
            return;
        }
        try {
            if (!adapter.isEnabled()) { idle("请先开启手机蓝牙，再连接音箱。"); return; }
            if (action == SCAN && speaker != null) { startSearch(); return; }
            ArrayList<BluetoothDevice> paired = new ArrayList<>();
            for (BluetoothDevice d : adapter.getBondedDevices()) {
                if (!matches(d.getName())) continue;
                if (d.getAddress().equalsIgnoreCase(requested)) {
                    speaker = d;
                    attach(d);
                    return;
                }
                paired.add(d);
            }
            if (paired.isEmpty()) {
                idle("请先在系统蓝牙中配对 ACTON III，再回到这里选择音箱。");
            } else {
                choose(paired, false);
            }
        } catch (SecurityException | IllegalStateException e) {
            idle("无法读取配对列表，请检查蓝牙和附近设备权限。");
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != CONNECT && code != SCAN) return;
        if (!allowed(Manifest.permission.BLUETOOTH_CONNECT) ||
                (code == SCAN && !allowed(Manifest.permission.BLUETOOTH_SCAN))) {
            idle("请在系统的应用权限中允许访问附近的设备，再重试。");
        } else if (visible) {
            begin(code);
        } else {
            resumeLink = code == CONNECT;
        }
    }

    private static String suffix(BluetoothDevice device) {
        String address = device.getAddress();
        return address.substring(Math.max(0, address.length() - 5));
    }

    private void choose(ArrayList<BluetoothDevice> devices, boolean nearby) {
        String[] labels = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            labels[i] = "Acton III   ·   " + suffix(devices.get(i));
        }
        dialog = new AlertDialog.Builder(this)
                .setTitle(nearby ? "选择这台音箱的控制端" : "选择已配对的音箱")
                .setItems(labels, (d, which) -> {
                    BluetoothDevice next = devices.get(which);
                    if (nearby && !next.equals(speaker)) {
                        dialog = new AlertDialog.Builder(this)
                                .setTitle("确认是你的 Acton III")
                                .setMessage("音箱 " + suffix(speaker) + " 和控制端 " + suffix(next)
                                        + " 的蓝牙地址不同。请确认附近只有自己的这台 Acton III 开机，再连接。")
                                .setPositiveButton("确认连接", (alert, i) -> attach(next))
                                .setNegativeButton("取消", null).show();
                    } else {
                        speaker = next;
                        attach(next);
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void attach(BluetoothDevice device) {
        if (!visible || isFinishing() || speaker == null) return;
        stopSearch();
        try {
            if (!adapter.isEnabled() || speaker.getBondState() != BluetoothDevice.BOND_BONDED ||
                    !matches(speaker.getName())) {
                speaker = peer = null;
                idle("请检查蓝牙，并重新选择已配对的 Acton III。");
                return;
            }
            peer = device;
            requested = speaker.getAddress();
            latest = null;
            busy("正在连接", "正在读取音箱设置，请保持音箱开机。");
            link.connect(this, device);
        } catch (SecurityException | IllegalStateException e) {
            idle("无法连接，请检查蓝牙和附近设备权限。");
        }
    }

    // Some Acton III versions advertise the control radio at a separate address.
    // Only show matching models and only connect after an explicit selection.
    private void startSearch() {
        idle("请确认音箱已开机，并关闭 Marshall Bluetooth。");
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { idle("手机暂时无法搜索蓝牙设备。"); return; }
        seen.clear();
        scan = new ScanCallback() {
            @Override public void onScanResult(int type, ScanResult result) {
                if (scan != this || !visible || result == null || !result.isConnectable()) return;
                ScanRecord record = result.getScanRecord();
                BluetoothDevice d = result.getDevice();
                String name = record == null ? null : record.getDeviceName();
                try {
                    if (!matches(name == null ? d.getName() : name)) return;
                    seen.put(d.getAddress(), d);
                    message.setText("已找到 " + seen.size() + " 个候选控制端，搜索结束后请选择。");
                } catch (SecurityException e) {
                    idle("附近设备权限已关闭。");
                }
            }
            @Override public void onScanFailed(int code) {
                if (scan == this) idle("搜索未能启动，请稍后重试。");
            }
        };
        state.setText("查找中");
        find.setText("结束查找");
        sync.setEnabled(false);
        scanner.startScan(scan);
        ui.postDelayed(finishSearch, 7000);
    }

    private void stopSearch() {
        ui.removeCallbacks(finishSearch);
        ScanCallback callback = scan;
        scan = null;
        if (callback != null) {
            try { scanner.stopScan(callback); }
            catch (IllegalStateException | SecurityException ignored) { /* Bluetooth off or permission revoked. */ }
        }
        scanner = null;
        seen.clear();
    }

    private void showMatches() {
        ArrayList<BluetoothDevice> found = new ArrayList<>(seen.values());
        idle(found.isEmpty() ? "没有发现 Acton III。请靠近音箱，关闭原厂应用后重试。" : "请选择你确认属于这台音箱的控制端。");
        if (!found.isEmpty() && visible && !isFinishing()) choose(found, true);
    }

    private void idle(String reason) {
        stopSearch();
        link.close();
        latest = null;
        state.setText("未连接控制端");
        message.setText(reason);
        sync.setText(speaker == null ? "选择音箱" : "重新连接");
        sync.setEnabled(true);
        find.setText(speaker == null ? "蓝牙设置" : "查找控制端");
        find.setEnabled(true);
        controls(false);
    }

    private void busy(String status, String detail) {
        state.setText(status);
        message.setText(detail);
        sync.setEnabled(false);
        find.setEnabled(false);
        controls(false);
    }

    private void controls(boolean enabled) {
        for (Button key : new Button[]{tones, saveTone}) {
            key.setEnabled(enabled);
            key.setAlpha(enabled ? 1f : .4f);
        }
        for (Knob k : Knob.values()) {
            int i = k.ordinal();
            bars[i].setEnabled(enabled);
            bars[i].setAlpha(enabled ? 1f : .40f);
            bars[i].setProgress(latest == null ? 0 : latest.at(k));
            amounts[i].setText(latest == null ? "—" : latest.at(k) + " / " + k.max);
        }
    }

    @Override public void ready(Reading value, String detail) {
        IslandLog.record(this, IslandModels.ACTON, IslandLog.Event.ACTON_READ);
        latest = value;
        state.setText("控制已连接  ·  " + suffix(peer));
        message.setText(detail);
        sync.setText("刷新读数");
        sync.setEnabled(true);
        find.setText("断开控制");
        find.setEnabled(true);
        controls(true);
    }

    @Override public void disconnected(String reason) {
        IslandLog.record(this, IslandModels.ACTON, IslandLog.Event.ACTON_ERROR);
        idle(reason);
    }

    private void apply(Knob k, int value) {
        if (latest == null || value == latest.at(k) || !visible) return;
        if (k == Knob.LEVEL && value > latest.level && (value - latest.level >= 5 || value >= 24)) {
            Reading snapshot = latest;
            dialog = new AlertDialog.Builder(this)
                    .setTitle("确认提高音量")
                    .setMessage("音量将从 " + latest.level + " 档调至 " + value + " 档，共 31 档。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("调节音量", (d, i) -> {
                        if (visible && latest == snapshot) send(k, value);
                    })
                    .setOnDismissListener(d -> {
                        if (visible && latest == snapshot && sync.isEnabled()) controls(true);
                    }).show();
        } else send(k, value);
    }

    private String key(int i) { return "tone." + speaker.getAddress() + "." + i; }

    private Tone stored(int i) {
        return Tone.decode(getSharedPreferences("island", MODE_PRIVATE).getInt(key(i), -1));
    }

    private void save() {
        Reading snapshot = latest;
        if (!visible || speaker == null || snapshot == null || !saveTone.isEnabled()) return;
        Tone now = new Tone(snapshot.bass, snapshot.treble);
        String[] labels = new String[FAVORITES.length];
        for (int i = 0; i < labels.length; i++) {
            Tone old = stored(i);
            labels[i] = FAVORITES[i] + "   " + (old == null ? "尚未保存" : old.label());
        }
        dialog = new AlertDialog.Builder(this).setTitle("保存音色到本机")
                .setItems(labels, (d, i) -> {
                    if (!visible || latest != snapshot || !saveTone.isEnabled()) return;
                    Tone old = stored(i);
                    AlertDialog.Builder confirm = new AlertDialog.Builder(this)
                            .setTitle(FAVORITES[i] + "  ·  " + now.label())
                            .setMessage("只保存当前显示的低音和高音。" +
                                    (old == null ? "" : "原来的音色会被替换。"))
                            .setPositiveButton("保存", (a, n) -> {
                                if (!visible || latest != snapshot) return;
                                getSharedPreferences("island", MODE_PRIVATE).edit().putInt(key(i), now.encode()).apply();
                                message.setText("已在本机保存「" + FAVORITES[i] + "」。");
                            }).setNegativeButton("取消", null);
                    if (old != null) confirm.setNeutralButton("移除旧音色", (a, n) -> {
                        if (!visible || latest != snapshot) return;
                        getSharedPreferences("island", MODE_PRIVATE).edit().remove(key(i)).apply();
                        message.setText("已移除「" + FAVORITES[i] + "」。");
                    });
                    dialog = confirm.show();
                }).setNegativeButton("取消", null).show();
    }

    private void chooseTone() {
        Reading snapshot = latest;
        if (!visible || speaker == null || snapshot == null || !tones.isEnabled()) return;
        ArrayList<Tone> choices = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>();
        for (int i = 0; i < FAVORITES.length; i++) {
            Tone saved = stored(i);
            if (saved != null) { names.add(FAVORITES[i]); choices.add(saved); }
        }
        names.add("均衡"); choices.add(new Tone(5, 5));
        names.add("人声"); choices.add(new Tone(4, 6));
        names.add("低音"); choices.add(new Tone(7, 5));
        String[] labels = new String[names.size()];
        for (int i = 0; i < labels.length; i++) {
            Tone tone = choices.get(i);
            labels[i] = names.get(i) + "   " + tone.label() + (tone.same(snapshot) ? "  ✓" : "");
        }
        dialog = new AlertDialog.Builder(this).setTitle("选择音色  ·  音量保持不变")
                .setItems(labels, (d, i) -> {
                    if (!visible || latest != snapshot || !tones.isEnabled()) return;
                    busy("正在核对音色", "读取旋钮档位后，核对音箱返回的低音和高音。");
                    IslandLog.record(this, IslandModels.ACTON, IslandLog.Event.ACTON_WRITE);
                    link.applyTone(choices.get(i));
                }).setNegativeButton("取消", null).show();
    }

    private void send(Knob k, int value) {
        busy("正在确认", "正在核对音箱返回的" + k.label + "档位。");
        IslandLog.record(this, IslandModels.ACTON, IslandLog.Event.ACTON_WRITE);
        link.set(k, value);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private LinearLayout stack(int orientation) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(orientation);
        group.setGravity(Gravity.CENTER_VERTICAL);
        return group;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(radius));
        drawable.setColor(color);
        return drawable;
    }

    private void append(LinearLayout group, View view, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(margin);
        group.addView(view, lp);
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        text.setIncludeFontPadding(false);
        text.setLineSpacing(dp(3), 1f);
        return text;
    }

    private Button button(String value, boolean primary, View.OnClickListener click) {
        Button action = new Button(this);
        action.setAllCaps(false);
        action.setText(value);
        action.setMinWidth(0);
        action.setTextSize(15);
        action.setTextColor(primary ? onAccent : accent);
        action.setTypeface(null, Typeface.BOLD);
        action.setMinHeight(dp(50));
        action.setPadding(dp(8), dp(10), dp(8), dp(10));
        action.setStateListAnimator(null);
        action.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x28aaaaaa), shape(primary ? accent : panel, 18), null));
        action.setOnClickListener(click);
        return action;
    }

    private void buildScreen() {
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        page = dark ? 0xff101916 : 0xfff5f4ed;
        panel = dark ? 0xff1e2b27 : 0xfffffef9;
        ink = dark ? 0xffecf4ed : 0xff162d29;
        secondary = dark ? 0xffb9ccc3 : 0xff52645f;
        accent = dark ? 0xff92e3c0 : 0xff115443;
        onAccent = dark ? 0xff11382c : 0xffffffff;
        highlight = dark ? 0xffffb16d : 0xffb75117;
        track = dark ? 0xff44534d : 0xffe2e6e1;
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;

        ScrollView scroller = new ScrollView(this);
        scroller.setBackgroundColor(page);
        scroller.setFillViewport(true);
        scroller.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        LinearLayout body = stack(LinearLayout.VERTICAL);
        body.setGravity(Gravity.TOP);
        int outside = dp(20);
        body.setPadding(outside, dp(12), outside, dp(24));
        scroller.addView(body, new ScrollView.LayoutParams(-1, -2));

        LinearLayout header = stack(LinearLayout.HORIZONTAL);
        Button back = button("‹  返回", false, v -> finish());
        back.setBackground(shape(Color.TRANSPARENT, 0));
        header.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView title = label("声屿   /   音箱", 14, secondary, true);
        title.setGravity(Gravity.END);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        append(body, header, 0);

        LinearLayout hero = stack(LinearLayout.HORIZONTAL);
        hero.setBackground(shape(0xff153f35, 26));
        hero.setPadding(dp(20), dp(22), dp(16), dp(22));
        LinearLayout name = stack(LinearLayout.VERTICAL);
        TextView brand = label("MARSHALL", 12, 0xffd4ece2, true);
        brand.setLetterSpacing(.17f);
        append(name, brand, 0);
        append(name, label("Acton III", 28, 0xffffffff, true), 5);
        state = label("未连接控制端", 13, 0xffffc694, true);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        append(name, state, 12);
        hero.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        View speakerArt = new IslandArt(this, 3);
        int artWidth = getResources().getConfiguration().screenWidthDp < 370 ? 84 : 108;
        hero.addView(speakerArt, new LinearLayout.LayoutParams(dp(artWidth), dp(78)));
        append(body, hero, 10);

        message = label("", 14, secondary, false);
        message.setMinHeight(dp(42));
        message.setGravity(Gravity.CENTER_VERTICAL);
        append(body, message, 12);
        LinearLayout controls = stack(LinearLayout.VERTICAL);
        controls.setBackground(shape(panel, 24));
        controls.setPadding(dp(18), dp(18), dp(18), dp(10));
        for (Knob k : Knob.values()) addKnob(controls, k);
        append(body, controls, 10);

        LinearLayout presets = stack(LinearLayout.HORIZONTAL);
        tones = button("切换音色", false, view -> chooseTone());
        saveTone = button("保存音色", false, view -> save());
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1);
        right.setMarginStart(dp(10));
        presets.addView(tones, new LinearLayout.LayoutParams(0, -2, 1));
        presets.addView(saveTone, right);
        append(body, presets, 12);

        LinearLayout actions = stack(LinearLayout.HORIZONTAL);
        sync = button("选择音箱", true, view -> {
            if (latest != null) {
                busy("同步中", "正在读取音量和音色。");
                link.refresh();
            } else if (peer != null && allowed(Manifest.permission.BLUETOOTH_CONNECT)) {
                attach(peer);
            } else begin(CONNECT);
        });
        find = button("蓝牙设置", false, view -> {
            if (scan != null) showMatches();
            else if (latest != null) {
                peer = null;
                idle("控制已断开，音乐仍可通过系统蓝牙播放。");
            } else if (speaker == null) startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
            else begin(SCAN);
        });
        LinearLayout.LayoutParams other = new LinearLayout.LayoutParams(0, -2, 1);
        other.setMarginStart(dp(10));
        actions.addView(sync, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(find, other);
        append(body, actions, 10);

        append(body, button("手机媒体控制", false, v -> {
            String address = speaker == null ? requested : speaker.getAddress();
            if (BluetoothAdapter.checkBluetoothAddress(address)) MediaActivity.open(this, IslandModels.ACTON, address);
            else MediaOutput.choose(this);
        }), 10);

        append(body, label("使用提示", 15, ink, true), 24);
        append(body, label("转动旋钮后，先点「刷新读数」再保存。每台音箱可保存三组音色，切换时不会写入音量。离开此页会释放控制连接。", 14, secondary, false), 8);
        append(body, label("位置补偿与固件更新请使用 Marshall Bluetooth。", 14, secondary, false), 8);
        setContentView(scroller);
        getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : light, light);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void addKnob(LinearLayout card, Knob knob) {
        int index = knob.ordinal();
        LinearLayout row = stack(LinearLayout.HORIZONTAL);
        row.addView(label(knob.label, 17, ink, true), new LinearLayout.LayoutParams(0, -2, 1));
        amounts[index] = label("—", 16, accent, true);
        row.addView(amounts[index]);
        append(card, row, index == 0 ? 0 : 12);
        SeekBar bar = bars[index] = new SeekBar(this);
        bar.setMinHeight(dp(48));
        bar.setMax(knob.max);
        bar.setKeyProgressIncrement(1);
        bar.setContentDescription(knob.label);
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(track));
        bar.setThumbTintList(ColorStateList.valueOf(index == 0 ? highlight : accent));
        final boolean[] cancelled = {false};
        bar.setOnTouchListener((v, event) -> {
            cancelled[0] = event.getActionMasked() == MotionEvent.ACTION_CANCEL;
            return false;
        });
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            boolean dragging;
            @Override public void onStartTrackingTouch(SeekBar v) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar v) {
                dragging = false;
                if (!cancelled[0]) apply(knob, v.getProgress());
                else if (latest != null) controls(true);
            }
            @Override public void onProgressChanged(SeekBar v, int value, boolean user) {
                if (!user || latest == null) return;
                amounts[index].setText(value + " / " + knob.max);
                if (!dragging) apply(knob, value);
            }
        });
        append(card, bar, 0);
    }

}
