// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import static io.github.omegadestroyer.pairfree.island.ActonProtocol.*;

/**
 * One foreground client, one acknowledged operation in flight. Android dispatches callbacks
 * to our main handler. Late callbacks from a closed client must never affect a new selection.
 */
@SuppressLint("MissingPermission")
@SuppressWarnings("deprecation")
final class ActonLink extends BluetoothGattCallback implements AutoCloseable {
    interface Listener {
        void ready(Reading reading, String message);
        void disconnected(String reason);
    }

    private enum Step { CLOSED, CONNECT, SERVICES, LIMIT_READ, LEVEL_READ, TONE_READ,
        CHECK_LEVEL, CHECK_TONE, WRITE_LEVEL, WRITE_TONE, READY }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private final Runnable timeout = () -> fail("控制连接超时。请关闭 Marshall Bluetooth，再试试查找控制端。");
    private BluetoothGatt client;
    private BluetoothGattCharacteristic limit, level, tone;
    private Step step = Step.CLOSED;
    private Reading latest;
    private Knob pending;
    private Tone preset;
    private int requested;
    private int currentVolume;
    private boolean changedOnSpeaker;

    ActonLink(Listener listener) { this.listener = listener; }

    void connect(Context context, BluetoothDevice device) {
        close();
        expect(Step.CONNECT);
        run(() -> {
            client = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE,
                    BluetoothDevice.PHY_LE_1M_MASK, ui);
            return client != null;
        });
    }

    void refresh() {
        if (step == Step.READY) read(level, Step.LEVEL_READ);
    }

    void set(Knob knob, int value) {
        if (step != Step.READY) return;
        requested = knob.checked(value);
        pending = knob;
        if (knob == Knob.LEVEL) read(level, Step.CHECK_LEVEL);
        else read(tone, Step.CHECK_TONE);
    }

    void applyTone(Tone desired) {
        if (step != Step.READY || desired == null) return;
        preset = desired;
        read(tone, Step.CHECK_TONE);
    }

    private void expect(Step next) {
        step = next;
        ui.removeCallbacks(timeout);
        if (next != Step.READY && next != Step.CLOSED) {
            ui.postDelayed(timeout, next == Step.CONNECT ? 12000 : 6500);
        }
    }

    private interface Attempt { boolean start(); }

    private void run(Attempt op) {
        try {
            if (!op.start()) fail("音箱正忙，请稍后重连。");
        } catch (SecurityException e) {
            fail("请在应用权限中允许访问附近的设备。");
        } catch (IllegalStateException | IllegalArgumentException e) {
            fail("无法使用蓝牙，请确认手机和音箱均已开启。");
        }
    }

    private void read(BluetoothGattCharacteristic target, Step next) {
        expect(next);
        run(() -> client.readCharacteristic(target));
    }

    private void write(BluetoothGattCharacteristic target, byte[] bytes, Step next) {
        expect(next);
        run(() -> {
            int type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
            if (Build.VERSION.SDK_INT >= 33) {
                return client.writeCharacteristic(target, bytes, type) == BluetoothStatusCodes.SUCCESS;
            }
            target.setWriteType(type);
            return target.setValue(bytes) && client.writeCharacteristic(target);
        });
    }

    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
        if (g != client) return;
        if (status != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
            fail("控制连接已断开。请确认音箱已开机，也可以单独查找控制端。");
        } else if (state == BluetoothProfile.STATE_CONNECTED && step == Step.CONNECT) {
            expect(Step.SERVICES);
            run(g::discoverServices);
        }
    }

    private static boolean supports(BluetoothGattCharacteristic channel, int properties) {
        return channel != null && (channel.getProperties() & properties) == properties;
    }

    @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
        if (g != client || step != Step.SERVICES) return;
        BluetoothGattService control = g.getService(SERVICE);
        if (status != BluetoothGatt.GATT_SUCCESS || control == null) {
            fail("未发现 Acton III 控制服务，请查找音箱的蓝牙控制端。");
            return;
        }
        limit = control.getCharacteristic(LIMIT);
        level = control.getCharacteristic(VOLUME);
        tone = control.getCharacteristic(TONE);
        int r = BluetoothGattCharacteristic.PROPERTY_READ;
        int rw = r | BluetoothGattCharacteristic.PROPERTY_WRITE;
        if (!supports(limit, r) || !supports(level, rw) || !supports(tone, rw)) {
            fail("当前音箱的控制接口不兼容，请使用 Marshall Bluetooth。");
            return;
        }
        read(limit, Step.LIMIT_READ);
    }

    @Override public void onServiceChanged(BluetoothGatt g) {
        if (g == client) fail("音箱服务已更新，请重新连接。");
    }

    @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
        onCharacteristicRead(g, c, c.getValue(), status);
    }

    @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] bytes, int status) {
        if (g != client) return;
        if (status != BluetoothGatt.GATT_SUCCESS) {
            fail("无法读取音箱设置，请关闭 Marshall Bluetooth 后重连。");
            return;
        }
        try {
            if (step == Step.LIMIT_READ && c == limit) {
                validateLimit(bytes);
                read(level, Step.LEVEL_READ);
            } else if (step == Step.LEVEL_READ && c == level) {
                currentVolume = single(bytes);
                read(tone, Step.TONE_READ);
            } else if (step == Step.TONE_READ && c == tone) {
                latest = new Reading(currentVolume, bytes);
                boolean mismatch = preset != null ? !preset.same(latest) : pending != null && latest.at(pending) != requested;
                String message = changedOnSpeaker ? "旋钮刚刚有变化，已刷新读数，请重新调节。"
                        : mismatch ? "音箱返回的值与设置不同，已显示实际读数。"
                        : preset != null ? "已核对音色，" + preset.label() + "。"
                        : pending != null ? "已确认" + pending.label + "设置。" : "已同步音箱读数。";
                pending = null;
                preset = null;
                changedOnSpeaker = false;
                expect(Step.READY);
                listener.ready(latest, message);
            } else if (step == Step.CHECK_LEVEL && c == level) {
                // Do not undo a physical mute or a recent turn of the volume knob.
                if (single(bytes) != latest.level) {
                    changedOnSpeaker = true;
                    read(level, Step.LEVEL_READ);
                } else {
                    write(level, new byte[] { Knob.LEVEL.checked(requested) }, Step.WRITE_LEVEL);
                }
            } else if (step == Step.CHECK_TONE && c == tone) {
                validateTone(bytes);
                if (preset != null) {
                    if (latest.bass != bytes[0] || latest.treble != bytes[4]) {
                        changedOnSpeaker = true;
                        read(level, Step.LEVEL_READ);
                    } else if (preset.same(latest)) {
                        read(level, Step.LEVEL_READ);
                    } else {
                        write(tone, preset.applyTo(bytes), Step.WRITE_TONE);
                    }
                } else {
                    int index = pending == Knob.BASS ? 0 : 4;
                    if (bytes[index] != latest.at(pending)) {
                        changedOnSpeaker = true;
                        read(level, Step.LEVEL_READ);
                    } else {
                        // Preserve any recent movement of the other physical knob.
                        write(tone, setTone(bytes, pending, requested), Step.WRITE_TONE);
                    }
                }
            }
        } catch (IllegalArgumentException e) {
            fail("返回的档位或音色格式与已知固件不一致，已停止控制。");
        }
    }

    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
        if (g != client || !((c == level && step == Step.WRITE_LEVEL) || (c == tone && step == Step.WRITE_TONE))) return;
        if (status != BluetoothGatt.GATT_SUCCESS) {
            fail("音箱未确认这次调节，请重连核对。");
            return;
        }
        read(level, Step.LEVEL_READ);
    }

    private void fail(String reason) {
        close();
        listener.disconnected(reason);
    }

    @Override public void close() {
        expect(Step.CLOSED);
        BluetoothGatt old = client;
        client = null;
        limit = level = tone = null;
        latest = null;
        pending = null;
        preset = null;
        changedOnSpeaker = false;
        if (old != null) {
            try { old.disconnect(); } catch (SecurityException | IllegalStateException ignored) { /* permission revoked or adapter off */ }
            try { old.close(); } catch (SecurityException | IllegalStateException ignored) { /* permission revoked or adapter off */ }
        }
    }
}
