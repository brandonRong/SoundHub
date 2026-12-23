// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.*;
import java.io.IOException;

import static io.github.omegadestroyer.pairfree.island.IslandModels.*;

public final class PhotoActivity extends IslandPage {
    private static final int PICK = 25;
    private int slot;
    private IslandArt art;
    private TextView reset, select, sub;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        slot = getIntent().getIntExtra("slot", -1);
        if (slot < 0 || slot >= COUNT) { finish(); return; }
        title("设备照片");
        LinearLayout card = group(20);
        add(card, label(BRAND[slot], 12, pine, true), 0);
        add(card, label(NAME[slot], 22, ink, true), 4);
        art = new IslandArt(this, slot);
        card.addView(art, lp(-1, compact ? 186 : 235, 16));
        sub = label("", 13, secondary, false);
        sub.setGravity(Gravity.CENTER);
        add(card, sub, 12);
        select = button("从相册选择", paper, pine, this::choose);
        reset = button("恢复默认照片", pine, mint, () -> new AlertDialog.Builder(this)
                .setTitle("恢复默认照片？").setMessage("只移除声屿中的副本，相册原图不受影响。")
                .setNegativeButton("取消", null).setPositiveButton("恢复", (d, w) -> change(null)).show());
        add(body, select, 20);
        add(body, reset, 10);
        add(body, button("查看品牌资料", pine, tint, () -> browser(PRODUCT[slot])), 10);
        add(body, label("照片只用于本机显示。声屿只保留你选中的静态图片副本，不保留拍摄地点等信息，反馈中也不包含照片。", 13, secondary, false), 16);
        display();
    }

    private void display() {
        boolean custom = IslandPhotos.custom(this, slot);
        sub.setText(custom ? "我的照片" : "默认设备图");
        reset.setEnabled(custom);
        reset.setAlpha(custom ? 1f : .46f);
        select.setEnabled(true);
        art.reload();
    }

    private void choose() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), PICK);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) { /* Offer the system document picker. */ }
        }
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK);
        } catch (ActivityNotFoundException | SecurityException e) { message("没有可用的选图应用"); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK && result == RESULT_OK && data != null && data.getData() != null) change(data.getData());
    }

    private void change(Uri source) {
        select.setEnabled(false);
        reset.setEnabled(false);
        sub.setText("正在更新照片…");
        Context app = getApplicationContext();
        IslandPhotos.IO.execute(() -> {
            boolean saved;
            try {
                if (source == null) IslandPhotos.reset(app, slot);
                else IslandPhotos.importFrom(app, slot, source);
                saved = true;
            } catch (IOException | RuntimeException e) { saved = false; }
            boolean success = saved;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                display();
                if (!success) message(source == null ? "未能恢复默认照片" : "无法保存，请选择较小的静态图片重试");
            });
        });
    }
}
