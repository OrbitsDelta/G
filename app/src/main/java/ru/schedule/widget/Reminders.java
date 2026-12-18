package ru.schedule.widget;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** Напоминания: считаем ближайшее срабатывание (как remNext в HTML), ставим один будильник, показываем уведомление. */
public class Reminders {
    static final String ACT = "ru.schedule.widget.REM";
    static final String CH = "rem";
    static final long STALE = 15 * 60000L;   // старше 15 минут — уже не напоминаем

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("w", Context.MODE_PRIVATE); }

    static JSONObject cfg(Context c) {
        try { return new JSONObject(sp(c).getString("cfg", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static Calendar at(Calendar day, String tm) {
        Calendar c = (Calendar) day.clone();
        int m = Renderer.toMin(tm);
        c.set(Calendar.HOUR_OF_DAY, m / 60); c.set(Calendar.MINUTE, m % 60); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    static Calendar midnight(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    /** Ближайшее срабатывание строго после after (мс) или -1. */
    static long next(JSONObject cfg, JSONObject r, long after) {
        String k = r.optString("k", "week"), tm = r.optString("tm", "08:00");
        Calendar base = midnight(after);
        if (k.equals("once")) {
            try {
                String[] p = r.optString("d", "").split("-");
                Calendar d = Calendar.getInstance();
                d.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 0, 0, 0);
                d.set(Calendar.MILLISECOND, 0);
                long t = at(d, tm).getTimeInMillis();
                return t > after ? t : -1;
            } catch (Exception e) { return -1; }
        }
        if (k.equals("week")) {
            JSONArray days = r.optJSONArray("days");
            if (days == null) return -1;
            for (int i = 0; i < 8; i++) {
                Calendar d = (Calendar) base.clone();
                d.add(Calendar.DAY_OF_MONTH, i);
                int wd = d.get(Calendar.DAY_OF_WEEK) - 1;
                boolean has = false;
                for (int j = 0; j < days.length(); j++) if (days.optInt(j, -1) == wd) has = true;
                if (!has) continue;
                long t = at(d, tm).getTimeInMillis();
                if (t > after) return t;
            }
            return -1;
        }
        if (k.equals("digest")) {
            /* утренняя сводка — только в дни, когда есть уроки */
            for (int i = 0; i < 40; i++) {
                Calendar d = (Calendar) base.clone();
                d.add(Calendar.DAY_OF_MONTH, i);
                d.set(Calendar.HOUR_OF_DAY, 12);
                Renderer.Day o = Renderer.onDate(cfg, d);
                if (o.l.isEmpty()) continue;
                long t = at(d, tm).getTimeInMillis();
                if (t > after) return t;
            }
            return -1;
        }
        /* «за N минут до первого урока» — учитываем замены и праздники */
        int m = r.optInt("m", 30);
        for (int i = 0; i < 40; i++) {
            Calendar d = (Calendar) base.clone();
            d.add(Calendar.DAY_OF_MONTH, i);
            d.set(Calendar.HOUR_OF_DAY, 12);
            Renderer.Day o = Renderer.onDate(cfg, d);
            if (!o.l.isEmpty()) {
                long t = at(d, o.l.get(0).s).getTimeInMillis() - m * 60000L;
                if (t > after) return t;
            }
        }
        return -1;
    }

    /** Ближайшее среди включённых; в out[0] — само напоминание. */
    static long soonest(JSONObject cfg, long after, JSONObject[] out) {
        JSONArray a = cfg.optJSONArray("rem");
        long best = -1;
        JSONObject dg = cfg.optJSONObject("digest");
        if (dg != null && dg.optBoolean("on", false)) {
            try {
                JSONObject r = new JSONObject();
                r.put("k", "digest"); r.put("id", "digest"); r.put("on", true); r.put("tm", dg.optString("tm", "07:30"));
                long t = next(cfg, r, after);
                if (t > 0) { best = t; if (out != null) out[0] = r; }
            } catch (Exception ignored) { }
        }
        if (a == null) return best;
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.optJSONObject(i);
            if (r == null || !r.optBoolean("on", false)) continue;
            long t = next(cfg, r, after);
            if (t > 0 && (best < 0 || t < best)) { best = t; if (out != null) out[0] = r; }
        }
        return best;
    }

    static String sig(JSONObject cfg) {
        JSONArray a = cfg.optJSONArray("rem");
        JSONObject d = cfg.optJSONObject("digest");
        return (a == null ? "" : a.toString()) + "|" + (d == null ? "" : d.toString());
    }

    /** Страница сохранила настройки: если список напоминаний изменился — начинаем отсчёт с текущего момента. */
    public static void onSaved(Context c, JSONObject cfg) {
        SharedPreferences s = sp(c);
        String sg = sig(cfg);
        if (!sg.equals(s.getString("rsig", null))) {
            s.edit().putString("rsig", sg).putLong("rcur", System.currentTimeMillis()).apply();
        }
        schedule(c);
    }

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACT);
        return PendingIntent.getBroadcast(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            SharedPreferences s = sp(c);
            long cur = s.getLong("rcur", 0);
            if (cur == 0) { cur = System.currentTimeMillis(); s.edit().putLong("rcur", cur).apply(); }
            long t = soonest(cfg(c), cur, null);
            if (t < 0) { am.cancel(pi(c)); return; }
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c));
        } catch (Throwable ignored) { }
    }

    /** Сработал будильник (или перезагрузка/смена времени): показываем всё, что подошло, и ставим следующий. */
    public static void fire(Context c) {
        try {
            SharedPreferences s = sp(c);
            JSONObject cfg = cfg(c);
            long now = System.currentTimeMillis(), cur = s.getLong("rcur", 0);
            if (cur == 0) cur = now;
            JSONObject[] who = new JSONObject[1];
            for (int n = 0; n < 200; n++) {
                long t = soonest(cfg, cur, who);
                if (t < 0 || t > now) break;
                cur = t;
                if (now - t <= STALE && who[0] != null) notify(c, cfg, who[0], t);
            }
            s.edit().putLong("rcur", cur).apply();
        } catch (Throwable ignored) { }
        schedule(c);
    }

    static String plural(int n) {
        int m = n % 100, k = n % 10;
        if (m >= 11 && m <= 14) return "уроков";
        return k == 1 ? "урок" : (k >= 2 && k <= 4 ? "урока" : "уроков");
    }

    static void notify(Context c, JSONObject cfg, JSONObject r, long t) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
                NotificationChannel ch = new NotificationChannel(CH, "Напоминания", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title = r.optString("t", "").trim();
            if (title.length() == 0) title = "Напоминание";
            String big = null;
            if (r.optString("k", "").equals("digest")) {
                Calendar td = Calendar.getInstance();
                td.set(Calendar.HOUR_OF_DAY, 12);
                Renderer.Day o = Renderer.onDate(cfg, td);
                if (o.l.isEmpty()) return;
                boolean room = cfg.optBoolean("showRoom", true);
                StringBuilder sb = new StringBuilder();
                for (Renderer.L l : o.l) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(l.s).append("  ").append(l.n.length() > 0 ? l.n : "Урок");
                    if (room && l.r.length() > 0) sb.append(" · каб. ").append(l.r);
                }
                big = sb.toString();
                title = "Сегодня " + o.l.size() + " " + plural(o.l.size()) + (o.chg ? " · замена" : "");
            }
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(t);
            String body = big != null ? big.split("\n")[0] : r.optString("k", "").equals("first")
                    ? "Скоро первый урок" : String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
            android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new android.app.Notification.Builder(c, CH) : new android.app.Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(body)
                    .setContentIntent(pi).setAutoCancel(true).setWhen(t).setShowWhen(true)
                    .setCategory(android.app.Notification.CATEGORY_REMINDER);
            if (big != null) b.setStyle(new android.app.Notification.BigTextStyle().bigText(big));
            if (Build.VERSION.SDK_INT < 26) b.setPriority(android.app.Notification.PRIORITY_HIGH).setDefaults(android.app.Notification.DEFAULT_ALL);
            nm.notify((r.optString("id", "r").hashCode() * 31) ^ (int) (t / 60000L), b.build());
        } catch (Throwable ignored) { }
    }
}
