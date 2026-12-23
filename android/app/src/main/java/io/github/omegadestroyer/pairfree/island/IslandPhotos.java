// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Rect;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.LruCache;

import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static io.github.omegadestroyer.pairfree.island.IslandModels.PHOTO;

/** Single background queue so a reset cannot race an import or an outstanding read. */
final class IslandPhotos {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final LruCache<Integer, Image> cache = new LruCache<Integer, Image>(12 * 1024 * 1024) {
        @Override protected int sizeOf(Integer key, Image value) {
            return value.bitmap == null ? 1 : value.bitmap.getAllocationByteCount();
        }
    };
    static final class Image {
        final Bitmap bitmap;
        final Rect source;
        final boolean custom;
        Image(Bitmap bitmap, Rect source, boolean custom) {
            this.bitmap = bitmap;
            this.source = source;
            this.custom = custom;
        }
    }
    private static AtomicFile local(Context app, int slot) {
        return new AtomicFile(new File(app.getNoBackupFilesDir(), "photo-" + PHOTO[slot] + ".webp"));
    }
    static boolean custom(Context app, int slot) { return local(app, slot).getBaseFile().exists(); }
    static Image cached(int slot) { return cache.get(slot); }

    private static Bitmap decode(ImageDecoder.Source source) throws IOException {
        return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            if (info.isAnimated() || w < 1 || h < 1 || (long)w * h > 160_000_000L)
                throw new IllegalArgumentException("Choose a still photograph");
            int size = Math.max(w, h);
            if (size > 720) decoder.setTargetSize(Math.max(1, w * 720 / size), Math.max(1, h * 720 / size));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
    }

    /** Store pixels only. Never persist the source URI, filename, EXIF data or a gallery permission. */
    static void importFrom(Context app, int slot, Uri uri) throws IOException {
        if (!"content".equals(uri.getScheme())) throw new IOException("Unsupported photo URI");
        Bitmap copy = decode(ImageDecoder.createSource(app.getContentResolver(), uri));
        AtomicFile file = local(app, slot);
        FileOutputStream out = file.startWrite();
        try {
            if (!copy.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 75, out))
                throw new IOException("Cannot save photo");
            file.finishWrite(out);
        } catch (IOException | RuntimeException e) {
            file.failWrite(out);
            throw e;
        }
        cache.remove(slot);
    }
    static void reset(Context app, int slot) throws IOException {
        AtomicFile file = local(app, slot);
        file.delete();
        if (file.getBaseFile().exists()) throw new IOException("Photo remains");
        cache.remove(slot);
    }
    static Image load(Context app, int slot) {
        Image existing = cached(slot);
        if (existing != null) return existing;
        if (custom(app, slot)) {
            try {
                // Only this app writes the bounded 720px thumbnail. Use AtomicFile's recovery read.
                byte[] webp = local(app, slot).readFully();
                Bitmap bmp = decode(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(webp)));
                return keep(slot, bmp, null, true);
            } catch (IOException | RuntimeException ignored) {
                // A damaged replacement must not hide the built-in portrait or prevent a reset.
            }
        }
        String prefix = "devices/" + PHOTO[slot];
        try {
            Bitmap bmp = decode(ImageDecoder.createSource(app.getAssets(), prefix + ".photo"));
            return keep(slot, bmp, framing(app, prefix, bmp), false);
        } catch (IOException | RuntimeException ignored) {
            return keep(slot, null, null, false);
        }
    }

    // Optional left/top/right/bottom in thousandths. Keep a multi-colour catalogue photo intact.
    private static Rect framing(Context app, String prefix, Bitmap bmp) {
        try (DataInputStream in = new DataInputStream(app.getAssets().open(prefix + ".frame"))) {
            int w = bmp.getWidth(), h = bmp.getHeight();
            Rect rect = new Rect(in.readUnsignedShort() * w / 1000, in.readUnsignedShort() * h / 1000,
                    in.readUnsignedShort() * w / 1000, in.readUnsignedShort() * h / 1000);
            if (!rect.isEmpty() && rect.right <= w && rect.bottom <= h) return rect;
        } catch (IOException ignored) { /* No frame means show the entire image. */ }
        return null;
    }
    private static Image keep(int slot, Bitmap bmp, Rect rect, boolean custom) {
        Image result = new Image(bmp, rect, custom);
        cache.put(slot, result);
        return result;
    }
    private IslandPhotos() {}
}
