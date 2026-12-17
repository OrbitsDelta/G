package ru.schedule.widget;

import java.util.Calendar;

/** Государственные праздники и авто-палитра. Копия holidayOf / effColors из HTML — менять синхронно. */
public class Holiday {
    String k, label, big, sub, c1, c2, ico;
    boolean vac;
    int idx, total;

    static Holiday mk(String k, String label, String big, String sub, boolean vac, String c1, String c2, String ico) {
        Holiday h = new Holiday();
        h.k = k; h.label = label; h.big = big; h.sub = sub; h.vac = vac; h.c1 = c1; h.c2 = c2; h.ico = ico;
        return h;
    }

    static Holiday of(Calendar dt) {
        int m = dt.get(Calendar.MONTH) + 1, d = dt.get(Calendar.DAY_OF_MONTH);
        if ((m == 12 && d >= 31) || (m == 1 && d <= 10)) {
            int idx = m == 12 ? 0 : d;
            Holiday h;
            if (m == 1 && d == 7) h = mk("xmas", "РОЖДЕСТВО", "КАНИКУЛЫ", "С Рождеством!", true, "#A3213A", "#3B0712", "★");
            else h = mk("ny", "НОВЫЙ ГОД", "КАНИКУЛЫ", m == 12 ? "С наступающим Новым годом!" : (d == 1 ? "С Новым годом!" : "Весёлых каникул!"), true, "#2C4EA8", "#0A1232", "❄");
            h.idx = idx; h.total = 11;
            return h;
        }
        if (m == 2 && d == 23) return mk("def", "ПРАЗДНИК", "23 ФЕВРАЛЯ", "С Днём защитника Отечества!", false, "#5E8048", "#1D3217", "★");
        if (m == 3 && d == 8) return mk("mar8", "ПРАЗДНИК", "8 МАРТА", "С Международным женским днём!", false, "#F0629A", "#7A1F8C", "✿");
        if (m == 5 && d == 1) return mk("may1", "ПРАЗДНИК", "1 МАЯ", "С Праздником Весны и Труда!", false, "#3FA66B", "#14588F", "☀");
        if (m == 5 && d == 9) return mk("may9", "ПРАЗДНИК", "9 МАЯ", "С Днём Победы!", false, "#4C4C4C", "#0F0F0F", "★");
        if (m == 6 && d == 12) return mk("jun12", "ПРАЗДНИК", "12 ИЮНЯ", "С Днём России!", false, "#2F6FD0", "#0E2C6E", "⚑");
        if (m == 11 && d == 4) return mk("nov4", "ПРАЗДНИК", "4 НОЯБРЯ", "С Днём народного единства!", false, "#D2453A", "#6B1413", "⚑");
        return null;
    }

    /** Вид оформления для праздника (как DKIND в HTML). */
    String deco() { return k.equals("jun12") || k.equals("nov4") ? "tri" : k; }

    /** Вертикальные отступы содержимого в единицах u (как PAD в HTML): {верх, низ}. */
    float[] pad() {
        String d = deco();
        if (d.equals("ny")) return new float[]{8f, 7f};
        if (d.equals("may9") || d.equals("tri")) return new float[]{7.2f, 5f};
        return new float[]{5f, 5f};
    }

    /* ---------- авто-палитра ---------- */
    static double[] toHsl(int col) {
        double r = ((col >> 16) & 255) / 255.0, g = ((col >> 8) & 255) / 255.0, b = (col & 255) / 255.0;
        double mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), l = (mx + mn) / 2, s = 0, h = 0;
        if (mx != mn) {
            double d = mx - mn;
            s = l > .5 ? d / (2 - mx - mn) : d / (mx + mn);
            h = mx == r ? (g - b) / d + (g < b ? 6 : 0) : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
            h *= 60;
        }
        return new double[]{h, s, l};
    }

    static double hue(double p, double q, double t) {
        if (t < 0) t += 1; if (t > 1) t -= 1;
        if (t < 1.0 / 6) return p + (q - p) * 6 * t;
        if (t < .5) return q;
        if (t < 2.0 / 3) return p + (q - p) * (2.0 / 3 - t) * 6;
        return p;
    }

    static int fromHsl(double[] a) {
        double h = (((a[0] % 360) + 360) % 360) / 360, s = a[1], l = a[2], r, g, b;
        if (s == 0) { r = g = b = l; }
        else {
            double q = l < .5 ? l * (1 + s) : l + s - l * s, p = 2 * l - q;
            r = hue(p, q, h + 1.0 / 3); g = hue(p, q, h); b = hue(p, q, h - 1.0 / 3);
        }
        return 0xFF000000 | (cl(r) << 16) | (cl(g) << 8) | cl(b);
    }

    static int cl(double v) { return (int) Math.round(Math.max(0, Math.min(1, v)) * 255); }

    static int tint(int c, boolean dark, double hr, double lo, double hi) {
        double dayn = (1 + Math.cos((hr - 13) / 24 * 2 * Math.PI)) / 2;
        double sr = Math.exp(-Math.pow((hr - 7) / 2, 2)), ss = Math.exp(-Math.pow((hr - 19) / 2, 2));
        double dh = 8 * sr - 10 * ss, lk = .64 + .40 * dayn, sk = .82 + .18 * dayn;
        if (dark) lk *= .9;
        double[] a = toHsl(c);
        a[0] += dh; a[1] = Math.min(1, a[1] * sk); a[2] = Math.max(lo, Math.min(hi, a[2] * lk));
        return fromHsl(a);
    }
}
