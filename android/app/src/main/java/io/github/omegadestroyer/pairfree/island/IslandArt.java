// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.omegadestroyer.pairfree.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Picture;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** Product photograph, or a built-in vector portrait in builds without private assets. */
public final class IslandArt extends View {
    private final Picture art = new Picture();
    private final RectF bounds = new RectF();
    private final Path mask = new Path();
    private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final int slot;
    private IslandPhotos.Image image;
    private int request;

    public IslandArt(Context c, int device) {
        super(c);
        slot = device;
        GradientDrawable backdrop = new GradientDrawable();
        backdrop.setColor(0xfff0f3f1);
        backdrop.setCornerRadius(15 * getResources().getDisplayMetrics().density);
        setBackground(backdrop);
        setClipToOutline(true);
        // The card already announces the device name. Keep its illustration decorative.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        Canvas canvas = art.beginRecording(180, 168);
        try {
            Drawing d = new Drawing(canvas);
            switch (device) {
                case 0: d.quietComfort(); break;
                case 1: d.headphones(); break;
                case 2: d.sonyBuds(); break;
                case 3: d.speaker(); break;
                case 4: d.portable(); break;
                case 5: case 6: d.pods(device == 6); break;
                case 7: d.clips(); break;
                default: throw new IllegalArgumentException("Unknown device");
            }
        } finally {
            art.endRecording();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        reload();
    }

    void reload() {
        int id = ++request;
        image = IslandPhotos.cached(slot);
        invalidate();
        if (image != null) return;
        Context app = getContext().getApplicationContext();
        IslandPhotos.IO.execute(() -> {
            IslandPhotos.Image loaded = IslandPhotos.load(app, slot);
            post(() -> {
                if (id != request || !isAttachedToWindow()) return;
                image = loaded;
                invalidate();
            });
        });
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        super.onSizeChanged(w,h,oldWidth,oldHeight);
        float radius = 15 * getResources().getDisplayMetrics().density;
        mask.reset();
        mask.addRoundRect(0,0,w,h,radius,radius,Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (image != null && image.bitmap != null) {
            int saveImage = c.save();
            c.clipPath(mask);
            if (!image.custom) {
                int edge = image.bitmap.getPixel(0, 0);
                c.drawColor(android.graphics.Color.alpha(edge) < 245 ? 0xffffffff : edge);
            }
            int w = image.source == null ? image.bitmap.getWidth() : image.source.width();
            int h = image.source == null ? image.bitmap.getHeight() : image.source.height();
            float factor = Math.min((float)getWidth() / w, (float)getHeight() / h);
            float x = (getWidth() - w * factor) / 2, y = (getHeight() - h * factor) / 2;
            bounds.set(x, y, getWidth() - x, getHeight() - y);
            c.drawBitmap(image.bitmap, image.source, bounds, imagePaint);
            c.restoreToCount(saveImage);
            return;
        }
        float s = Math.min(getWidth() / 180f, getHeight() / 168f);
        if (s <= 0) return;
        int save = c.save();
        c.translate((getWidth() - 180 * s) * .5f, (getHeight() - 168 * s) * .5f);
        c.scale(s, s);
        c.drawPicture(art);
        c.restoreToCount(save);
    }

    // Record the materials and paths once. Scrolling needs no bitmap or shader allocation.
    private static final class Drawing {
        final Canvas c;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        static final int INK = 0xFF0E1012, RIM = 0xFF727779, GOLD = 0xFFE5B47E;
        Drawing(Canvas canvas) {
            c = canvas;
            p.setTextAlign(Paint.Align.CENTER);
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        void color(int argb) {
            p.setShader(null);
            p.setColor(argb);
        }

        void ramp(float x1, float y1, float x2, float y2, int... colors) {
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(x1, y1, x2, y2, colors, null, Shader.TileMode.CLAMP));
        }

        void box(float x, float y, float w, float h, float radius) {
            c.drawRoundRect(x, y, x + w, y + h, radius, radius, p);
        }

        void oval(float x, float y, float rx, float ry) {
            c.drawOval(x - rx, y - ry, x + rx, y + ry, p);
        }

        void label(String text, String face, int style, float size, float x, float y) {
            p.setTypeface(Typeface.create(face, style));
            p.setTextSize(size);
            c.drawText(text, x, y, p);
        }

        void shadow(float x, float y, float w, float h) {
            c.save();
            c.translate(x, y);
            c.scale(w, h);
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(0, 0, 1, 0x590D1B19, 0x000D1B19, Shader.TileMode.CLAMP));
            oval(0, 0, 1, 1);
            c.restore();
        }

        void quietComfort() {
            for (int side : new int[]{-1, 1}) {
                float x = 90 + side * 42;
                shadow(x, 137, 40, 8);
                c.save();
                c.translate(x, 80);
                c.rotate(side * 19);
                c.save();
                c.scale(-side, 1);
                // Silicone tip and the outer stabilising band.
                ramp(25, -24, 32, 12, 0xFF7D8182, 0xFF31363B, INK);
                box(14, -25, 30, 33, 13);
                color(0xFF191D21);
                oval(40, -9, 4, 12);
                ramp(-25, -42, 21, 24, RIM, 0xFF353B40, INK);
                oval(4, -11, 31, 37);
                ramp(-25, -30, 23, 12, 0xFFB5BBBD, 0xFF1C2025, 0xFF414548, INK);
                oval(2, -10, 28, 34);
                color(0xFF0D1012);
                oval(-1, -9, 25, 32);
                c.restore();
                c.translate(side * 7, 5);
                ramp(-20, -45, 18, 31, 0xFFB8BBBE, 0xFF454A4E, INK, 0xFF363B3C);
                box(-21, -46, 42, 93, 21);
                color(INK);
                box(-19.5f, -44, 39, 87, 20);
                ramp(-19, -27, 16, 14, 0xFF606669, 0xFF33373B, 0xFF202427);
                box(-18, -43, 36, 84, 18);
                color(0xFF121416);
                box(-6, -34, 12, 3, 1.5f);
                box(-5, 30, 10, 3, 1.5f);
                c.rotate(-90);
                color(0xFFD9DADB);
                label("BOSE", "sans-serif-black", Typeface.BOLD_ITALIC, 11, 0, 4);
                c.restore();
            }
        }

        void headphones() {
            shadow(90, 150, 82, 10);
            Path band = new Path();
            band.moveTo(23, 93);
            band.cubicTo(5, -7, 175, -7, 157, 93);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(17);
            color(RIM);
            c.drawPath(band, p);
            ramp(0, 10, 0, 84, 0xFF565A60, 0xFF28292D, INK, 0xFF393A3F);
            p.setStrokeWidth(15);
            c.drawPath(band, p);
            p.setStyle(Paint.Style.FILL);
            for (int side : new int[]{-1, 1}) {
                c.save();
                c.translate(90 + side * 50, 108);
                c.rotate(side * 23);
                c.scale(side, 1);
                // Recessed cushions, swivel, cup and touch plate.
                ramp(-34, -13, 1, 5, 0xFF47484C, 0xFF151619, 0xFF09090B);
                box(-33, -33, 38, 76, 17);
                ramp(-35, -10, -17, 0, 0xFF0E0D11, 0xFF393C40, INK);
                oval(-25, 5, 8, 26);
                ramp(-2, -55, 16, -32, RIM, 0xFF29292C, 0xFF121214);
                box(0, -55, 17, 44, 7);
                color(INK);
                box(0, -48, 17, 2, 1);
                ramp(-22, 6, 29, -2, 0xFF2F3035, 0xFF111214, 0xFF48494E, 0xFF74757A);
                oval(4, 2, 26, 41);
                ramp(-7, -34, 23, 24, 0xFF73747B, 0xFF393A40, 0xFF202025);
                oval(10, 2, 19, 38);
                color(GOLD);
                box(11, -24, 4, 13, 2);
                color(INK);
                box(12, -22, 2, 9, 1);
                c.restore();
                c.save();
                c.translate(90 + side * 66, 71);
                c.rotate(-side * 74);
                color(GOLD);
                label("SONY", "serif", Typeface.BOLD, 7, 0, 2);
                c.restore();
            }
        }

        void sonyBuds() {
            shadow(90, 123, 85, 17);
            // The broad copper lid is characteristic of the WF-1000XM3 charging case.
            ramp(33, 59, 147, 62, 0xFF706D70, 0xFF38373A, 0xFF252426, 0xFF111013);
            box(32, 36, 116, 83, 26);
            color(INK);
            box(32, 44, 116, 16, 4);
            ramp(32, 45, 147, 48, 0xFF885334, 0xFFE3B889, 0xFFC88A5F, 0xFF875334);
            box(32, 32, 116, 26, 7);
            ramp(80, 26, 96, 47, 0xFFFFDBAE, 0xFFCE9468);
            oval(90, 36, 58, 10);
            color(0xFF67442F);
            label("SONY", "serif", Typeface.BOLD, 10, 90, 40);
            color(0xFFE5AA82);
            box(83, 63, 14, 2, 1);
            for (int side : new int[]{-1, 1}) {
                float x = 90 + side * 44;
                shadow(x, 142, 40, 8);
                c.save();
                c.translate(x, 109);
                c.rotate(-side * 30);
                c.scale(side, 1);
                ramp(-26, 6, -16, 27, RIM, 0xFF282729, INK);
                oval(-19, 20, 17, 14);
                ramp(-36, -22, -2, 20, 0xFF88898B, 0xFF47484A, INK);
                box(-35, -23, 74, 48, 24);
                ramp(-27, -20, -4, 20, 0xFF4C4D51, 0xFF19191A);
                box(-33, -21, 70, 39, 20);
                color(0xFF171619);
                oval(16, -1, 17, 17);
                ramp(6, -17, 24, 12, 0xFF888789, 0xFF3D3C40, 0xFF242327);
                oval(16, -1, 15.5f, 15.5f);
                color(GOLD);
                oval(-21, 8, 3.4f, 3.4f);
                color(INK);
                oval(-21, 8, 2, 2);
                c.scale(side, 1);
                color(GOLD);
                label("SONY", "serif", Typeface.BOLD, 8, -15 * side, -2);
                c.restore();
            }
        }

        void portable() {
            shadow(92, 133, 83, 11);
            c.save();
            c.rotate(-9, 90, 85);
            color(INK);
            box(4, 45, 46, 32, 14);
            color(0xffe1e9e5);
            box(11, 52, 28, 18, 10);
            ramp(29, 39, 142, 145, 0xff60656a, 0xff181a1e, INK);
            box(26, 36, 144, 98, 31);
            color(0x44747980);
            for (int x = 46; x < 152; x += 4) c.drawLine(x, 45, x, 124, p);
            color(0xffc7c7c5);
            label("JBL", "sans-serif-condensed", Typeface.BOLD, 42, 99, 99);
            c.restore();
        }

        void pods(boolean third) {
            shadow(90, 146, 72, 9);
            float w = third ? 63 : 49;
            ramp(90-w, 69, 90+w, 112, 0xffd1d6da, 0xffffffff, 0xffe9ebed, 0xffbabfc7);
            box(90-w, 18, w*2, 75, 30);
            color(0xffcbd2da);
            box(97-w, 25, w*2-14, 57, 26);
            for (int side : new int[]{-1, 1}) {
                float x = 90 + side * (third ? 26 : 21);
                ramp(x-21, 29, x+18, 68, 0xffb5bbc6, 0xffffffff, 0xfffafcff, 0xffc0c5cd);
                box(x-8, 48, 16, 56, 8);
                oval(x, 47, third ? 22 : 19, third ? 19 : 21);
                color(INK);
                oval(x+side*6, 45, third ? 7 : 5, 6);
            }
            ramp(90-w, 80, 90+w, 96, 0xffb7bfc7, 0xfffcfdfe, 0xffffffff, 0xffcdd1d8);
            box(90-w, 72, w*2, 72, 25);
            box(90-w, 72, w*2, 33, 6);
            color(0xff51be61);
            oval(90, 86, 2, 2);
        }

        void clips() {
            shadow(90, 132, 82, 9);
            for (int side : new int[]{-1, 1}) {
                c.save();
                c.translate(90 + 44 * side, 80);
                c.rotate(-side * 22);
                color(0xff6389af);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(10);
                c.drawArc(-27, -36, 27, 36, side > 0 ? -90 : 90, 180, false, p);
                p.setStyle(Paint.Style.FILL);
                for (int y : new int[]{-32, 29}) {
                    ramp(-23, y-20, 12, y+20, 0xff6e94b9, 0xffe3f4ff, 0xffb6d4ec, 0xff567ea1);
                    oval(0, y, y < 0 ? 23 : 19, 20);
                    if (y > 0) { color(0xff3d5671); oval(0, y, 9, 6); }
                }
                c.restore();
            }
        }

        void speaker() {
            shadow(90, 135, 90, 11);
            color(INK);
            box(29, 125, 16, 11, 3);
            box(135, 125, 16, 11, 3);
            ramp(90, 31, 90, 49, 0xFF818383, 0xFF424346, INK);
            box(10, 34, 160, 85, 13);
            ramp(19, 38, 166, 40, 0xFF49484A, 0xFF141516, 0xFF454749);
            box(26, 37, 128, 7, 3);
            for (int x : new int[]{62, 82, 102}) {
                color(INK);
                box(x - 5, 32, 10, 10, 2);
                color(GOLD);
                oval(x, 32, 5, 1.8f);
            }
            color(0xFFE6734F);
            box(37, 39, 7, 2, 1);
            color(GOLD);
            box(142, 32, 3, 10, 1);
            ramp(89, 45, 89, 132, 0xFF858483, 0xFF373738, 0xFF151516, 0xFF090A0B);
            box(10, 45, 160, 87, 11);
            color(INK);
            box(16, 51, 148, 75, 6);
            ramp(18, 52, 162, 125, 0xFF333230, 0xFF262625, 0xFF121312);
            box(18, 53, 144, 71, 5);
            // Simulate the grille weave underneath the brass trim.
            p.setStrokeWidth(1.5f);
            color(0x756F695E);
            for (int x = 21; x < 161; x += 4) c.drawLine(x, 55, x, 119, p);
            color(0x76090706);
            for (int y = 56; y < 120; y += 4) c.drawLine(19, y, 161, y, p);
            ramp(19, 119, 161, 122, 0xFF966F44, 0xFFF9D89F, 0xFFC09561, 0xFFF1D294);
            box(19, 119, 142, 4, 2);
            color(INK);
            label("Marshall", "cursive", Typeface.BOLD_ITALIC, 24, 91, 96);
            color(0xFFF9DDA3);
            label("Marshall", "cursive", Typeface.BOLD_ITALIC, 24, 90, 94);
        }
    }
}
