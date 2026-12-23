// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class FeedbackActivity extends IslandPage {
    private static final int EXPORT = 71;
    private TextView pause, log, count;
    private EditText description;
    private CheckBox include;
    private String exportText, version;
    private List<String> snapshot;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException ignored) { version = null; }
        if (version == null || version.trim().isEmpty()) version = "开发版";
        title("日志反馈");
        LinearLayout form = group(18);
        add(form, label("遇到了什么问题？", 18, ink, true), 0);
        description = new EditText(this);
        description.setHint("例如，FreeClip 2 能听歌，打开控制却一直重连");
        description.setTextColor(ink);
        description.setHintTextColor(secondary);
        description.setTextSize(15);
        description.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        description.setFilters(new InputFilter[]{new InputFilter.LengthFilter(FeedbackReport.MAX_DESCRIPTION)});
        description.setBackground(shape(paper, 14));
        description.setGravity(Gravity.TOP | Gravity.START);
        description.setPadding(dp(14),dp(12),dp(14),dp(12));
        description.setMinLines(3);
        description.setMaxLines(6);
        description.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        add(form, description, 12);
        include = new CheckBox(this);
        include.setText("附上最近的连接与操作记录");
        include.setTextColor(ink);
        include.setTextSize(14);
        include.setMinHeight(dp(48));
        include.setChecked(saved == null || saved.getBoolean("include", true));
        add(form, include, 8);
        add(form, label("提交后所有人可见。请勿填写真实姓名、联系方式、设备地址或其他隐私。", 13, warm, false), 4);
        add(form, button("预览反馈", paper, pine, this::preview), 16);
        add(form, button("我的反馈记录", pine, mint, () -> browser(FeedbackReport.ISSUES + "?q=is%3Aissue+author%3A%40me")), 8);
        LinearLayout journal = group(14);
        count = label("", 16, ink, true);
        add(journal, count, 0);
        add(journal, label("仅保留最近 80 条事件，包含本机时间和型号。不读取系统日志、音乐、照片或自定义名称。", 13, secondary, false), 8);
        pause = button("暂停记录", pine, mint, () -> {
            IslandLog.enable(this, !IslandLog.enabled(this)); refresh();
        });
        TextView clear = button("清空日志", warm, tint, () -> new AlertDialog.Builder(this)
                .setTitle("清空本机事件？").setMessage("已导出的文件和已提交的反馈不受影响。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d,w) -> { IslandLog.clear(this); refresh(); }).show());
        pair(journal, pause, clear);
        pair(journal, button("复制日志", pine, mint, () -> copy(localText())),
                button("导出文本", pine, mint, this::export));
        log = label("", 12, secondary, false);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        add(journal, log, 14);
        if (saved != null) {
            exportText = saved.getString("export");
            description.setText(saved.getString("description", ""));
        }
        refresh();
    }

    private void pair(LinearLayout parent, View a, View b) {
        LinearLayout buttons = row(false);
        buttons.addView(a, flex());
        buttons.addView(new Space(this), lp(8, 1, 0));
        buttons.addView(b, flex());
        add(parent, buttons, 10);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("export", exportText);
        out.putString("description", description.getText().toString());
        out.putBoolean("include", include.isChecked());
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        snapshot = IslandLog.entries(this);
        boolean enabled = IslandLog.enabled(this);
        count.setText("本机日志  ·  " + snapshot.size() + " 条" + (enabled ? "" : "  ·  已暂停"));
        log.setText(snapshot.isEmpty() ? "暂无记录" : String.join("\n", snapshot));
        pause.setText(enabled ? "暂停记录" : "继续记录");
    }
    private String localText() {
        refresh();
        return "声屿 " + version + " · Android API " + Build.VERSION.SDK_INT + " · PairFree "
                + FeedbackReport.BASE + "\n" + log.getText();
    }
    private void copy(String text) {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("声屿", text));
            message("已复制");
        }
    }
    private void preview() {
        if (description.getText().toString().trim().isEmpty()) {
            description.setError("请用一句话描述问题");
            description.requestFocus();
            return;
        }
        refresh();
        FeedbackReport draft = FeedbackReport.prepare(description.getText().toString(),
                version, Build.VERSION.SDK_INT, snapshot, include.isChecked());
        String note = "将交给浏览器并发往 GitHub，链接可能保留在浏览记录中。在 brandonRong/SoundHub 点提交后公开。";
        if (include.isChecked() && draft.included < snapshot.size())
            note += "\n链接长度有限，只附最近 " + draft.included + " 条。完整日志可单独导出。";
        new AlertDialog.Builder(this).setTitle("公开反馈预览")
                .setMessage(note + "\n\n标题\n" + draft.title + "\n\n正文\n" + draft.body)
                .setPositiveButton("打开 GitHub", (d,w) -> browser(draft.url))
                .setNegativeButton("返回编辑", null)
                .setNeutralButton("复制内容", (d,w) -> copy(draft.title + "\n\n" + draft.body)).show();
    }

    private void export() {
        exportText = localText();
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                    .putExtra(Intent.EXTRA_TITLE, "SoundHub-log-" + System.currentTimeMillis() + ".txt"), EXPORT);
        } catch (ActivityNotFoundException | SecurityException e) {
            exportText = null;
            message("无法打开文件选择器，可改用复制日志");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT) return;
        String snapshotText = exportText;
        exportText = null;
        if (result != RESULT_OK || data == null || data.getData() == null || snapshotText == null) return;
        Uri uri = data.getData();
        ContentResolver resolver = getContentResolver();
        new Thread(() -> {
            boolean done = false;
            try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("No destination");
                out.write(snapshotText.getBytes(StandardCharsets.UTF_8));
                done = true;
            } catch (IOException | RuntimeException e) { done = false; }
            boolean saved = done;
            runOnUiThread(() -> { if (!isDestroyed()) message(saved ? "已保存日志" : "未能保存日志"); });
        }, "soundhub-text-export").start();
    }
}
