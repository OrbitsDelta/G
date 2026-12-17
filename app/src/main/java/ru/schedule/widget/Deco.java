package ru.schedule.widget;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Праздничное оформление виджета. Геометрия повторяет DECO из HTML-версии. */
public class Deco {
    static final String[] BULB = {"#ff4d4d", "#ffd34d", "#4dd0ff", "#6dff7a", "#ff7ad9"};

    static long seed;
    static double rnd() { seed = (seed * 1664525L + 1013904223L) % 4294967296L; return seed / 4294967296.0; }

    static int ca(String hex, double a) {
        int c = Color.parseColor(hex);
        return Color.argb((int) Math.round(Math.max(0, Math.min(1, a)) * 255), Color.red(c), Color.green(c), Color.blue(c));
    }

    static Paint fillP(int color) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.FILL); p.setColor(color); return p; }

    static Paint strokeP(int color, float w, boolean round) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(Math.max(.5f, w));
        if (round) { p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND); }
        return p;
    }

    static void circ(Canvas c, float x, float y, float r, Paint p) { c.drawCircle(x, y, r, p); }

    static void glow(Canvas c, float x, float y, float r, String col, double a) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(x, y, Math.max(1f, r), ca(col, a), ca(col, 0), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
    }

    static Path star(float x, float y, float r, float r2, int n) {
        Path p = new Path();
        for (int i = 0; i < n * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / n, rr = i % 2 == 1 ? r2 : r;
            float px = (float) (x + Math.cos(a) * rr), py = (float) (y + Math.sin(a) * rr);
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.close();
        return p;
    }

    static void sparkle(Canvas c, float x, float y, float r, Paint p) {
        Path s = new Path();
        s.moveTo(x, y - r); s.lineTo(x + r * .22f, y - r * .22f); s.lineTo(x + r, y); s.lineTo(x + r * .22f, y + r * .22f);
        s.lineTo(x, y + r); s.lineTo(x - r * .22f, y + r * .22f); s.lineTo(x - r, y); s.lineTo(x - r * .22f, y - r * .22f);
        s.close();
        c.drawPath(s, p);
    }

    static void oval(Canvas c, float x, float y, float rx, float ry, Paint p) { c.drawOval(new RectF(x - rx, y - ry, x + rx, y + ry), p); }

    static float gy(float x, float W, float u) {
        float f = (x / (W / 3f)) % 1f;
        return 1.3f * u + 3.2f * u * (float) Math.sin(Math.PI * f);
    }

    public static void draw(Canvas c, String kind, float W, float H, float u) {
        if (kind == null) return;
        if (kind.equals("ny")) ny(c, W, H, u);
        else if (kind.equals("xmas")) xmas(c, W, H, u);
        else if (kind.equals("def")) def(c, W, H, u);
        else if (kind.equals("mar8")) mar8(c, W, H, u);
        else if (kind.equals("may1")) may1(c, W, H, u);
        else if (kind.equals("may9")) may9(c, W, H, u);
        else if (kind.equals("tri")) tri(c, W, H, u);
    }

    static void ny(Canvas c, float W, float H, float u) {
        seed = 7;
        int i;
        for (i = 0; i < 16; i++) {
            double al = .3 + rnd() * .4;
            float x = (float) (rnd() * W), y = (float) (rnd() * H), r = (float) ((.35 + rnd() * .55) * u);
            circ(c, x, y, r, fillP(Color.argb((int) Math.round(al * 255), 255, 255, 255)));
        }
        /* мишура внизу */
        for (int k = 0; k < 2; k++) {
            Path p = new Path();
            for (float x = 0; x <= W; x += u * .8f) {
                float y = H - 2.7f * u + (float) Math.sin(x / (u * 3.4f) + k * 2.2) * 1.25f * u;
                if (x == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            c.drawPath(p, strokeP(Color.parseColor(k == 1 ? "#ff8fcf" : "#ffd86b"), .9f * u, true));
        }
        Paint sp = fillP(ca("#ffffff", .9));
        for (i = 0; i < 6; i++) {
            float sx = W * (.09f + .17f * i);
            sparkle(c, sx, H - 2.7f * u + (float) Math.sin(sx / (u * 3.4f)) * 1.25f * u, 1.3f * u, sp);
        }
        /* гирлянда сверху */
        Path g = new Path();
        for (float x = 0; x <= W; x += u) {
            float y = gy(x, W, u);
            if (x == 0) g.moveTo(x, y); else g.lineTo(x, y);
        }
        c.drawPath(g, strokeP(ca("#0a1e12", .85), .5f * u, false));
        for (i = 0; i < 10; i++) {
            float bx = W * (i + .5f) / 10f, by = gy(bx, W, u) + .3f * u;
            String col = BULB[i % 5];
            glow(c, bx, by + 1.9f * u, 4.6f * u, col, .55);
            c.drawRect(bx - .55f * u, by - .2f * u, bx + .55f * u, by + .8f * u, fillP(0xFF1B1B1B));
            oval(c, bx, by + 1.9f * u, 1.15f * u, 1.65f * u, fillP(Color.parseColor(col)));
            circ(c, bx - .35f * u, by + 1.3f * u, .3f * u, fillP(ca("#ffffff", .75)));
        }
    }

    static void xmas(Canvas c, float W, float H, float u) {
        glow(c, W * .88f, H * 1.02f, 26 * u, "#ffb347", .4);
        float[][] P = {{.07f, .2f, 3.4f}, {.93f, .13f, 2.5f}, {.52f, .9f, 2f}, {.97f, .78f, 3.2f}, {.2f, .9f, 1.7f}, {.72f, .08f, 1.7f}, {.35f, .12f, 1.3f}};
        Paint gold = fillP(Color.parseColor("#ffd86b"));
        for (float[] q : P) {
            float x = W * q[0], y = H * q[1], r = q[2] * u;
            glow(c, x, y, r * 2.6f, "#ffd86b", .3);
            c.drawPath(star(x, y, r, r * .45f, 5), gold);
        }
    }

    static void def(Canvas c, float W, float H, float u) {
        Path big = star(W * .88f, H * .3f, 17 * u, 7 * u, 5);
        c.drawPath(big, fillP(ca("#ffffff", .06)));
        c.drawPath(big, strokeP(ca("#ffffff", .16), .8f * u, true));
        float[][] P = {{.06f, .15f}, {.92f, .86f}, {.55f, .93f}, {.4f, .08f}};
        Paint p = fillP(ca("#ffeca0", .8));
        for (float[] q : P) c.drawPath(star(W * q[0], H * q[1], 2.2f * u, .9f * u, 5), p);
    }

    static void mar8(Canvas c, float W, float H, float u) {
        float[][] P = {{.93f, .2f, 7.5f}, {.04f, .86f, 6.5f}, {.9f, .9f, 4.8f}, {.14f, .1f, 3.6f}, {.6f, .94f, 3f}};
        Paint pet = fillP(ca("#ffffff", .3)), mid = fillP(ca("#ffd666", .95));
        for (float[] q : P) {
            float x = W * q[0], y = H * q[1], r = q[2] * u;
            for (int k = 0; k < 5; k++) {
                double a = -Math.PI / 2 + k * 1.2566;
                circ(c, (float) (x + Math.cos(a) * r * .55), (float) (y + Math.sin(a) * r * .55), r * .42f, pet);
            }
            circ(c, x, y, r * .28f, mid);
        }
    }

    static void may1(Canvas c, float W, float H, float u) {
        Object[][] B = {{.92f, .56f, "#ff5d5d"}, {.97f, .3f, "#ffe14d"}, {.8f, .42f, "#ffffff"}, {.69f, .68f, "#54b6ff"}};
        for (Object[] b : B) {
            float x = W * (Float) b[0], y = H * (Float) b[1], rx = 3.4f * u, ry = 4.4f * u;
            Path s = new Path();
            s.moveTo(x, y + ry); s.quadTo(x + 1.6f * u, y + ry + 4 * u, x - .6f * u, y + ry + 8 * u);
            c.drawPath(s, strokeP(ca("#ffffff", .7 * .82), .3f * u, false));
            Paint f = fillP(ca((String) b[2], .82));
            oval(c, x, y, rx, ry, f);
            c.save();
            c.rotate(-28.6f, x - rx * .35f, y - ry * .35f);
            oval(c, x - rx * .35f, y - ry * .35f, rx * .25f, ry * .35f, fillP(ca("#ffffff", .45 * .82)));
            c.restore();
        }
    }

    static void may9(Canvas c, float W, float H, float u) {
        String[] cols = {"#F58A1F", "#101010", "#F58A1F", "#101010", "#F58A1F"};
        for (int i = 0; i < 5; i++) c.drawRect(0, i * .86f * u, W, i * .86f * u + .86f * u + .5f, fillP(Color.parseColor(cols[i])));
        float[][] F = {{.07f, .82f, 7f}, {.62f, .9f, 5f}};
        Paint ln = strokeP(ca("#ffd86b", .65), .35f * u, true), dot = fillP(ca("#ffd86b", .9));
        for (float[] f : F) {
            float x = W * f[0], y = H * f[1], r = f[2] * u;
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6, co = Math.cos(a), si = Math.sin(a);
                c.drawLine((float) (x + co * r * .35), (float) (y + si * r * .35), (float) (x + co * r), (float) (y + si * r), ln);
                circ(c, (float) (x + co * r * 1.12), (float) (y + si * r * 1.12), .35f * u, dot);
            }
        }
        Path st = star(W - 9 * u, 13 * u, 6.2f * u, 2.6f * u, 5);
        c.drawPath(st, fillP(Color.parseColor("#e53935")));
        c.drawPath(st, strokeP(Color.parseColor("#ffd86b"), .4f * u, true));
    }

    static void tri(Canvas c, float W, float H, float u) {
        String[] cols = {"#ffffff", "#1c57a5", "#d52b1e"};
        for (int i = 0; i < 3; i++) c.drawRect(0, i * 1.45f * u, W, i * 1.45f * u + 1.45f * u + .5f, fillP(Color.parseColor(cols[i])));
    }
}
