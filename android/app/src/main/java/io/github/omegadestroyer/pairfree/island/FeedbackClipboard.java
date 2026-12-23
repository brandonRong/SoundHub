// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;

/** Keep diagnostic text out of Android's clipboard preview. Never read the user's clipboard. */
public final class FeedbackClipboard {
    private FeedbackClipboard() {}

    public static boolean copy(Context context, String text) {
        ClipboardManager manager = context.getSystemService(ClipboardManager.class);
        if (manager == null || text.isEmpty()) return false;
        ClipData clip = ClipData.newPlainText("声屿", text);
        if (Build.VERSION.SDK_INT >= 33) {
            PersistableBundle flags = new PersistableBundle();
            flags.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(flags);
        }
        try {
            manager.setPrimaryClip(clip);
            return true;
        } catch (SecurityException denied) {
            return false;
        }
    }
}
