package ru.schedule.widget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Рисует виджет в картинку. Логика «что показать» — копия рантайма из HTML-версии. */
public class Renderer {
    static final String[] SHORT = {"Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};
    static final String[] SHORTL = {"вс", "пн", "вт", "ср", "чт", "пт", "сб"};
    static final String[] MON = {"янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек"};
    static final String[] DAYS = {"ВОСКРЕСЕНЬЕ", "ПОНЕДЕЛЬНИК", "ВТОРНИК", "СРЕДА", "ЧЕТВЕРГ", "ПЯТНИЦА", "СУББОТА"};

    static class L { String n = "", i = "", r = "", s = "0:0", e = "0:0"; int a, b; }
    static class Day { List<L> l = new ArrayList<L>(); boolean chg; Holiday hol; }
    static class St {
        String head = "", tag = "", icon = "", name = "", room = "", time = "", foot = "", pct = "", ntitle = "ДАЛЕЕ", ntag = "";
        float p;
        boolean hol;       // большой праздничный вид (каникулы / праздник)
        Holiday theme;     // праздник сегодня (если включено оформление)
        List<L> nl = new ArrayList<L>();
    }

    /* ---------- данные ---------- */
    static int toMin(String s) {
        try {
            String[] a = String.valueOf(s).split(":");
            return Integer.parseInt(a[0].trim()) * 60 + (a.length > 1 ? Integer.parseInt(a[1].trim()) : 0);
        } catch (Exception e) { return 0; }
    }

    static List<L> parse(JSONArray arr) {
        List<L> out = new ArrayList<L>();
        if (arr == null) return out;
        for (int k = 0; k < arr.length(); k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o == null) continue;
            L l = new L();
            l.n = o.optString("n", ""); l.i = o.optString("i", ""); l.r = o.optString("r", "");
            l.s = o.optString("s", "0:0"); l.e = o.optString("e", "0:0");
            l.a = toMin(l.s); l.b = toMin(l.e);
            out.add(l);
        }
        Collections.sort(out, new Comparator<L>() { public int compare(L x, L y) { return x.a - y.a; } });
        return out;
    }

    static Day onDate(JSONObject cfg, Calendar dt) {
        Day d = new Day();
        String key = String.format(Locale.US, "%04d-%02d-%02d", dt.get(Calendar.YEAR), dt.get(Calendar.MONTH) + 1, dt.get(Calendar.DAY_OF_MONTH));
        JSONObject ch = cfg.optJSONObject("changes");
        JSONObject c = ch == null ? null : ch.optJSONObject(key);
        if (c != null && c.optJSONArray("l") != null) { d.l = parse(c.optJSONArray("l")); d.chg = true; return d; }
        if (cfg.optBoolean("holCancel", true)) {
            Holiday h = Holiday.of(dt);
            if (h != null) { d.hol = h; return d; }
        }
        JSONObject sc = cfg.optJSONObject("schedule");
        d.l = parse(sc == null ? null : sc.optJSONArray(String.valueOf(dt.get(Calendar.DAY_OF_WEEK) - 1)));
        return d;
    }

    static final String VS = "✂✉☎☀☘⚙⚑⚛❄♥♠♣♦⚗⌛⚡";

    /** Иконка-символ: убираем служебные селекторы и просим у знаков с «эмодзи»-видом текстовый вариант. */
    static String ico(String s) {
        if (s == null) return "";
        s = s.replace("\uFE0E", "").replace("\uFE0F", "");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            b.append(ch);
            if (VS.indexOf(ch) >= 0) b.append('\uFE0E');
        }
        return b.toString();
    }

    static String dur(int n) {
        n = Math.max(0, n);
        if (n >= 60) { int h = n / 60, m = n % 60; return h + " ч" + (m > 0 ? " " + m + " мин" : ""); }
        return n + " мин";
    }

    static String rm(L l, boolean show) { return show && l.r != null && l.r.length() > 0 ? "каб. " + l.r : ""; }

    static St state(JSONObject cfg, Calendar now) {
        St st = new St();
        if (cfg.length() == 0) {
            st.head = "РАСПИСАНИЕ"; st.icon = "✎"; st.name = "Открой приложение"; st.time = "чтобы загрузить уроки";
            return st;
        }
        boolean showRoom = cfg.optBoolean("showRoom", true);
        int min = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        Calendar base = (Calendar) now.clone();
        base.set(Calendar.HOUR_OF_DAY, 12); base.set(Calendar.MINUTE, 0); base.set(Calendar.SECOND, 0); base.set(Calendar.MILLISECOND, 0);
        Day od = onDate(cfg, base);
        List<L> list = od.l;
        st.tag = od.chg ? "ЗАМЕНА" : "";
        Holiday theme = cfg.optBoolean("holTheme", true) ? Holiday.of(base) : null;
        st.theme = theme;
        L cur = null;
        List<L> nxt = new ArrayList<L>();
        for (L l : list) {
            if (l.a <= min && min < l.b) cur = l;
            else if (l.a > min) nxt.add(l);
        }
        if (cur != null) {
            int i = list.indexOf(cur);
            st.head = "СЕЙЧАС · " + (i + 1) + " УРОК";
            st.icon = cur.i.length() > 0 ? cur.i : "✎";
            st.name = cur.n.length() > 0 ? cur.n : "Урок";
            st.room = rm(cur, showRoom); st.time = cur.s + "–" + cur.e;
            st.p = cur.b > cur.a ? (float) (min - cur.a) / (cur.b - cur.a) : 0;
            st.foot = "осталось " + dur(cur.b - min);
            st.pct = Math.round(st.p * 100) + "%";
            st.nl = new ArrayList<L>(list.subList(i + 1, list.size()));
        } else if (!nxt.isEmpty()) {
            L n0 = nxt.get(0);
            int j = list.indexOf(n0);
            int pe = j > 0 ? list.get(j - 1).b : -1;
            st.head = j > 0 ? "ПЕРЕМЕНА" : "СКОРО";
            st.icon = n0.i.length() > 0 ? n0.i : "✎";
            st.name = n0.n.length() > 0 ? n0.n : "Урок";
            st.room = rm(n0, showRoom); st.time = n0.s + "–" + n0.e;
            st.p = (pe >= 0 && n0.a > pe) ? (float) (min - pe) / (n0.a - pe) : 0;
            st.foot = "урок через " + dur(n0.a - min);
            st.pct = "в " + n0.s;
            st.nl = new ArrayList<L>(nxt.subList(1, nxt.size()));
        } else {
            Day nd = null; int ni = 0; Calendar ndt = null;
            for (int i = 1; i <= 40 && nd == null; i++) {
                Calendar dt = (Calendar) base.clone();
                dt.add(Calendar.DAY_OF_MONTH, i);
                Day o = onDate(cfg, dt);
                if (!o.l.isEmpty()) { nd = o; ni = i; ndt = dt; }
            }
            Holiday hv = (list.isEmpty() && theme != null) ? theme : null;
            if (hv != null) {
                st.hol = true;
                st.head = hv.label; st.icon = hv.ico; st.name = hv.big; st.time = hv.sub;
                st.p = hv.vac ? (float) (hv.idx + 1) / hv.total : (float) min / 1440f;
                if (nd != null) {
                    int w = ndt.get(Calendar.DAY_OF_WEEK) - 1;
                    st.foot = "уроки с " + ndt.get(Calendar.DAY_OF_MONTH) + " " + MON[ndt.get(Calendar.MONTH)] + ", " + SHORTL[w];
                    st.pct = ni == 1 ? "завтра" : "через " + ni + " дн.";
                    st.ntitle = hv.vac ? "ПОСЛЕ КАНИКУЛ" : (ni == 1 ? "ЗАВТРА" : DAYS[w]);
                    st.ntag = nd.chg ? "ЗАМЕНА" : "";
                    st.nl = nd.l;
                }
            } else {
                boolean any = !list.isEmpty();
                st.head = any ? "УРОКИ ВСЁ" : (od.chg ? "НЕТ УРОКОВ" : (od.hol != null ? "ПРАЗДНИК" : "ВЫХОДНОЙ"));
                st.icon = any ? (min >= 1080 ? "☾" : "✓") : (od.hol != null ? od.hol.ico : "❀");
                st.name = any ? "На сегодня всё" : "Без уроков";
                if (od.hol != null) st.time = od.hol.sub;
                if (nd != null) {
                    int w = ndt.get(Calendar.DAY_OF_WEEK) - 1;
                    st.ntitle = ni == 1 ? "ЗАВТРА" : DAYS[w];
                    if (od.hol == null) st.time = (ni == 1 ? "Завтра" : SHORT[w]) + " · " + nd.l.get(0).s;
                    st.foot = "первый: " + (nd.l.get(0).n.length() > 0 ? nd.l.get(0).n : "урок");
                    st.ntag = nd.chg ? "ЗАМЕНА" : "";
                    st.nl = nd.l;
                } else if (od.hol == null) st.time = "Расписание пусто";
                st.p = any ? 1 : 0;
            }
        }
        return st;
    }

    /* ---------- рисование ---------- */
    static TextPaint tp(float size, int alpha, boolean bold, float spacing) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(Color.WHITE);
        p.setAlpha(alpha);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setLetterSpacing(spacing);
        return p;
    }

    static float lh(TextPaint p) { Paint.FontMetrics f = p.getFontMetrics(); return f.descent - f.ascent; }

    /** Строка с обрезкой «…»; yTop — верх строки. Возвращает ширину. */
    static float text(Canvas c, String s, float x, float yTop, float maxW, TextPaint p) {
        if (s == null || s.length() == 0 || maxW <= 0) return 0;
        CharSequence t = TextUtils.ellipsize(s, p, maxW, TextUtils.TruncateAt.END);
        c.drawText(t, 0, t.length(), x, yTop - p.getFontMetrics().ascent, p);
        return p.measureText(t, 0, t.length());
    }

    static float fill(Canvas c, RectF r, float rad, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawRoundRect(r, rad, rad, p);
        return r.width();
    }

    /** Таблетка с текстом; возвращает её ширину. */
    static float pill(Canvas c, String s, float x, float yTop, float maxW, float size, float padX, float padY, int bg, boolean bold) {
        TextPaint p = tp(size, 255, bold, 0f);
        float h = lh(p) + 2 * padY;
        float tw = Math.min(p.measureText(s), Math.max(0, maxW - 2 * padX));
        float w = tw + 2 * padX;
        fill(c, new RectF(x, yTop, x + w, yTop + h), h / 2f, bg);
        text(c, s, x + padX, yTop + padY, tw + 1, p);
        return w;
    }

    static float pillH(float size, float padY) { return lh(tp(size, 255, true, 0f)) + 2 * padY; }

    static StaticLayout layout(String s, TextPaint p, int w, int maxLines) {
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.max(1, w))
                .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build();
    }

    static int color(String s, int def) { try { return Color.parseColor(s); } catch (Exception e) { return def; } }

    public static Bitmap render(JSONObject cfg, int W, int H, float density, boolean sysDark) {
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        St st = state(cfg, Calendar.getInstance());
        int c1 = color(cfg.optString("c1", "#D18B20"), 0xFFD18B20), c2 = color(cfg.optString("c2", "#794000"), 0xFF794000);
        if (st.theme != null) { c1 = Color.parseColor(st.theme.c1); c2 = Color.parseColor(st.theme.c2); }
        else if (cfg.optBoolean("autoColor", false)) {
            String um = cfg.optString("uiMode", "auto");
            boolean dk = um.equals("dark") || (!um.equals("light") && sysDark);
            Calendar nw = Calendar.getInstance();
            double hr = nw.get(Calendar.HOUR_OF_DAY) + nw.get(Calendar.MINUTE) / 60.0;
            c1 = Holiday.tint(c1, dk, hr, .12, .8); c2 = Holiday.tint(c2, dk, hr, .07, .6);
        }
        boolean showNext = cfg.optBoolean("showNext", true), showProg = cfg.optBoolean("showProgress", true), showRoom = cfg.optBoolean("showRoom", true);
        float rad = Math.min((float) cfg.optDouble("r", 22) * density, Math.min(W, H) / 2f);

        /* фон */
        Path clip = new Path();
        clip.addRoundRect(new RectF(0, 0, W, H), rad, rad, Path.Direction.CW);
        c.clipPath(clip);
        double ang = Math.toRadians(115);
        float dx = (float) Math.sin(ang), dy = (float) -Math.cos(ang), len = Math.abs(W * dx) + Math.abs(H * dy), cx = W / 2f, cy = H / 2f;
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(cx - dx * len / 2, cy - dy * len / 2, cx + dx * len / 2, cy + dy * len / 2, c1, c2, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, bg);
        Paint gl = new Paint(Paint.ANTI_ALIAS_FLAG);
        gl.setShader(new RadialGradient(W * .12f, 0, Math.max(W, H) * .55f, 0x38FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, gl);
        Paint bd = new Paint(Paint.ANTI_ALIAS_FLAG);
        bd.setStyle(Paint.Style.STROKE); bd.setStrokeWidth(Math.max(1f, density)); bd.setColor(0x30FFFFFF);
        c.drawRoundRect(new RectF(.5f * density, .5f * density, W - .5f * density, H - .5f * density), rad, rad, bd);

        /* режим и единица измерения (аналог --u из CSS) */
        boolean sq = (float) W / H <= 1.25f;
        boolean two = !sq && showNext;
        float u = sq ? W / 100f * 1.85f : Math.min(W / 100f, H / 50f);
        if (st.theme != null) Deco.draw(c, st.theme.deco(), W, H, u);
        float[] pd = st.theme != null ? st.theme.pad() : new float[]{5f, 5f};
        float pad = 5 * u, x0 = pad, y0 = pd[0] * u, x1 = W - pad, y1 = H - pd[1] * u, gap = 4 * u;
        float totalW = x1 - x0;
        float leftW = two ? (totalW - gap) * 1.25f / 2.15f : totalW;
        float rightX = x0 + leftW + gap;

        /* заголовок */
        boolean hasTag = st.tag.length() > 0;
        TextPaint hp = tp((hasTag ? 2.9f : 3.3f) * u, 224, true, hasTag ? .07f : .12f);
        float hlh = lh(hp), tagSize = hp.getTextSize() * .64f, tagPad = .5f * u;
        float tagW = hasTag ? pill(c, st.tag, 0, -9999, 1e6f, tagSize, 1.7f * u, tagPad, 0x42FFFFFF, true) : 0;
        float hw = text(c, st.head, x0, y0, leftW - (hasTag ? tagW + 1.6f * u : 0), hp);
        if (hasTag) pill(c, st.tag, x0 + hw + 1.6f * u, y0 + (hlh - pillH(tagSize, tagPad)) / 2f, leftW, tagSize, 1.7f * u, tagPad, 0x42FFFFFF, true);

        /* низ: подпись, процент, прогресс, «далее» */
        TextPaint fp = tp(3.3f * u, 255, true, 0f), fp2 = tp(3.3f * u, 204, true, 0f);
        float bottom = y1;
        boolean nline = sq && showNext && H >= 190 * density && !st.nl.isEmpty();
        if (nline) {
            TextPaint np = tp(3.2f * u, 224, true, 0f);
            bottom -= Math.max(lh(np), pillH(2.9f * u, .4f * u));
            L n0 = st.nl.get(0);
            String rr = showRoom && n0.r.length() > 0 ? n0.r : "";
            float rw = rr.length() > 0 ? pill(c, rr, 0, -9999, 19 * u, 2.9f * u, 1.6f * u, .4f * u, 0x42FFFFFF, true) : 0;
            text(c, "Далее · " + n0.s + " " + n0.n, x0, bottom, leftW - rw - 1.6f * u, np);
            if (rr.length() > 0) pill(c, rr, x0 + leftW - rw, bottom, 19 * u, 2.9f * u, 1.6f * u, .4f * u, 0x42FFFFFF, true);
            bottom -= 1.6f * u;
        }
        float fh = lh(fp);
        bottom -= fh;
        float pw = fp2.measureText(st.pct);
        float fAvail = leftW - pw - 8 * density;
        for (float k = 1f; k > .75f && fp.measureText(st.foot) > fAvail; k -= .05f) fp.setTextSize(3.3f * u * k);
        text(c, st.foot, x0, bottom, fAvail, fp);
        text(c, st.pct, x0 + leftW - pw, bottom, pw + 2, fp2);
        bottom -= 1.7f * u;
        if (showProg) {
            float bh = 1.6f * u;
            bottom -= bh;
            fill(c, new RectF(x0, bottom, x0 + leftW, bottom + bh), bh / 2, 0x30000000);
            float fw = leftW * Math.max(0f, Math.min(1f, st.p));
            if (fw > 0) fill(c, new RectF(x0, bottom, x0 + Math.max(fw, bh), bottom + bh), bh / 2, 0xFFFFFFFF);
        }
        float footTop = bottom;

        /* урок: иконка + название + кабинет и время */
        float aTop = y0 + hlh + 1.5f * u, avail = Math.max(1, footTop - 1.5f * u - aTop);
        float isz = (sq ? 12 : 16) * u, textX = x0 + isz + 3.2f * u, textW = x0 + leftW - textX;
        StaticLayout lay = null;
        float ns = 6.2f * u;
        for (float k = 1f; k >= .5f; k -= .05f) {
            TextPaint np = tp(ns * k, 255, true, -.01f);
            boolean words = true;
            for (String w : st.name.split("\\s+")) if (np.measureText(w) > textW) words = false;
            lay = layout(st.name, np, (int) textW, 4);
            float need = lay.getHeight() + 1.2f * u + pillH(3.5f * u, .5f * u);
            if (words && lay.getLineCount() <= 2 && need <= avail) break;
        }
        lay = layout(st.name, (TextPaint) lay.getPaint(), (int) textW, 2);
        float mh = pillH(3.5f * u, .5f * u);
        StaticLayout metaLay = null;
        if (st.hol && st.room.length() == 0) {
            TextPaint mp = tp(3.5f * u, 224, true, 0f);
            metaLay = layout(st.time, mp, (int) textW, 2);
            mh = metaLay.getHeight();
        }
        float blockH = lay.getHeight() + 1.2f * u + mh, rowH = Math.max(isz, blockH);
        float yRow = aTop + Math.max(0, (avail - rowH) / 2f);
        float iy = yRow + (rowH - isz) / 2f;
        fill(c, new RectF(x0, iy, x0 + isz, iy + isz), (sq ? 4 : 5) * u, 0x26FFFFFF);
        TextPaint ep = tp((sq ? 6.4f : 8.2f) * u, 255, false, 0f);
        ep.setTextAlign(Paint.Align.CENTER);
        String icoS = ico(st.icon);
        float icoMax = isz * .84f, icoBase = ep.getTextSize();
        for (float k = 1f; k > .3f && ep.measureText(icoS) > icoMax; k -= .04f) ep.setTextSize(icoBase * k);
        Paint.FontMetrics fm = ep.getFontMetrics();
        c.drawText(icoS, x0 + isz / 2f, iy + isz / 2f - (fm.ascent + fm.descent) / 2f, ep);
        float ty = yRow + (rowH - blockH) / 2f;
        c.save();
        c.translate(textX, ty);
        lay.draw(c);
        c.restore();
        float my = ty + lay.getHeight() + 1.2f * u, mx = textX;
        if (metaLay != null) {
            c.save(); c.translate(textX, my); metaLay.draw(c); c.restore();
        } else {
        if (st.room.length() > 0) mx += pill(c, st.room, mx, my, textW, 3.5f * u, 1.9f * u, .5f * u, 0x42FFFFFF, true) + 1.8f * u;
        TextPaint tmp = tp(3.5f * u, 224, true, 0f);
        text(c, st.time, mx, my + (mh - lh(tmp)) / 2f, textX + textW - mx, tmp);
        }

        /* правая панель «Далее» */
        if (two) {
            float px = 3.6f * u;
            RectF pr = new RectF(rightX, y0, x1, y1);
            fill(c, pr, 5 * u, 0x22000000);
            c.save();
            c.clipRect(pr);
            float ix = rightX + px, iw = x1 - rightX - 2 * px, y = y0 + px;
            TextPaint tp0 = tp(2.9f * u, 191, true, .14f);
            float tl = lh(tp0), nts = tp0.getTextSize() * .64f * 1.0f;
            float ntw = 0;
            if (st.ntag.length() > 0) ntw = pill(c, st.ntag, 0, -9999, 1e6f, 2.9f * u * .64f, 1.7f * u, .5f * u, 0x42FFFFFF, true) + 1.8f * u;
            float tw0 = text(c, st.ntitle, ix, y, iw - ntw, tp0);
            if (st.ntag.length() > 0) pill(c, st.ntag, ix + tw0 + 1.8f * u, y + (tl - pillH(2.9f * u * .64f, .5f * u)) / 2f, iw, 2.9f * u * .64f, 1.7f * u, .5f * u, 0x42FFFFFF, true);
            y += tl + 2.4f * u;
            int maxItems = 3;
            if (H <= 120 * density) maxItems = 2;
            boolean rooms = false;
            int shown = Math.min(maxItems, st.nl.size());
            for (int k = 0; k < shown; k++) if (showRoom && st.nl.get(k).r.length() > 0) rooms = true;
            if (rooms && (float) W / H >= 1.8f) maxItems = 2;
            if (st.nl.isEmpty()) {
                text(c, "Больше уроков нет", ix, y, iw, tp(3.6f * u, 178, true, 0f));
            }
            for (int k = 0; k < st.nl.size() && k < maxItems; k++) {
                L l = st.nl.get(k);
                String nm = l.n.length() > 0 ? l.n : "Урок";
                String r = showRoom && l.r.length() > 0 ? l.r : "";
                if (rooms) {
                    TextPaint np = tp(3.6f * u, 255, true, 0f), tm = tp(3f * u, 184, true, 0f);
                    float h1 = lh(np), h2 = Math.max(lh(tm), r.length() > 0 ? pillH(2.9f * u, .4f * u) : 0);
                    if (y + h1 + .5f * u + h2 > y1 - px + 1) break;
                    text(c, nm, ix, y, iw, np);
                    float ry = y + h1 + .5f * u;
                    float w1 = text(c, l.s, ix, ry + (h2 - lh(tm)) / 2f, iw, tm);
                    if (r.length() > 0) pill(c, r, ix + w1 + 1.8f * u, ry, Math.min(19 * u, iw - w1 - 1.8f * u), 2.9f * u, 1.6f * u, .4f * u, 0x42FFFFFF, true);
                    y += h1 + .5f * u + h2 + 2.2f * u;
                } else {
                    TextPaint np = tp(3.6f * u, 255, true, 0f), tm = tp(3.6f * u, 184, true, 0f);
                    float h1 = lh(np);
                    if (y + h1 > y1 - px + 1) break;
                    float tw1 = tm.measureText("00:00");
                    text(c, l.s, ix, y, tw1 + 2, tm);
                    text(c, nm, ix + tw1 + 2.6f * u, y, iw - tw1 - 2.6f * u, np);
                    y += h1 + 2.4f * u;
                }
            }
            c.restore();
        }
        return bm;
    }
}
