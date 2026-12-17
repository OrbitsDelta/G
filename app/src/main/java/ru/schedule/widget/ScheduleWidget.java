package ru.schedule.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

import org.json.JSONObject;

public class ScheduleWidget extends AppWidgetProvider {
    static final String TICK = "ru.schedule.widget.TICK";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent == null ? null : intent.getAction();
        if (a == null) return;
        if (a.equals(TICK) || a.equals(Intent.ACTION_BOOT_COMPLETED) || a.equals(Intent.ACTION_MY_PACKAGE_REPLACED)
                || a.equals(Intent.ACTION_TIME_CHANGED) || a.equals(Intent.ACTION_TIMEZONE_CHANGED) || a.equals(Intent.ACTION_DATE_CHANGED)) {
            updateAll(ctx);
        }
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) { updateAll(ctx); }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle o) { updateOne(ctx, m, id); }

    @Override
    public void onEnabled(Context ctx) { arm(ctx); }

    @Override
    public void onDisabled(Context ctx) { cancel(ctx); }

    static int[] ids(Context ctx, AppWidgetManager m) {
        return m.getAppWidgetIds(new ComponentName(ctx, ScheduleWidget.class));
    }

    public static void updateAll(Context ctx) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(ctx);
            int[] ids = ids(ctx, m);
            for (int id : ids) updateOne(ctx, m, id);
            if (ids.length > 0) arm(ctx); else cancel(ctx);
        } catch (Throwable ignored) { }
    }

    static void updateOne(Context ctx, AppWidgetManager m, int id) {
        try {
            float d = ctx.getResources().getDisplayMetrics().density;
            Bundle o = m.getAppWidgetOptions(id);
            boolean land = ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
            int wdp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int hdp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (wdp <= 0) wdp = 250;
            if (hdp <= 0) hdp = 110;
            int W = Math.round(wdp * d), H = Math.round(hdp * d);
            double px = (double) W * H, dens = d;
            if (px > 700000d) {
                double k = Math.sqrt(700000d / px);
                W = Math.max(1, (int) (W * k)); H = Math.max(1, (int) (H * k)); dens = d * k;
            }
            SharedPreferences sp = ctx.getSharedPreferences("w", Context.MODE_PRIVATE);
            JSONObject cfg;
            try { cfg = new JSONObject(sp.getString("cfg", "{}")); } catch (Exception e) { cfg = new JSONObject(); }
            Bitmap bm = Renderer.render(cfg, W, H, (float) dens,
                    (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget);
            rv.setImageViewBitmap(R.id.wimg, bm);
            Intent open = new Intent(ctx, MainActivity.class);
            rv.setOnClickPendingIntent(R.id.wimg, PendingIntent.getActivity(ctx, 1, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, rv);
        } catch (Throwable ignored) { }
    }

    static PendingIntent tickIntent(Context ctx) {
        Intent i = new Intent(ctx, ScheduleWidget.class).setAction(TICK);
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Будильник раз в минуту: каждый раз ставим следующий (точные будильники не нужны — хватает неточного). */
    static void arm(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            long t = (System.currentTimeMillis() / 60000L + 1) * 60000L + 500L;
            am.setAndAllowWhileIdle(AlarmManager.RTC, t, tickIntent(ctx));
        } catch (Throwable ignored) { }
    }

    static void cancel(Context ctx) {
        try {
            ((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE)).cancel(tickIntent(ctx));
        } catch (Throwable ignored) { }
    }
}
