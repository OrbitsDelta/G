package ru.schedule.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView wv;
    private FrameLayout root;
    private int topDp = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window win = getWindow();
        win.setStatusBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) win.setDecorFitsSystemWindows(false);
        else win.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        wv = new WebView(this);
        wv.setBackgroundColor(0xFFF4DCB4);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFFF4DCB4);
        root.addView(wv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        /* Страница рисуется под строкой состояния (там плавное затемнение), снизу — отступ под навигацию и клавиатуру */
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int top, bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sb = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    android.graphics.Insets ime = in.getInsets(WindowInsets.Type.ime());
                    top = sb.top;
                    bottom = Math.max(sb.bottom, ime.bottom);
                } else {
                    top = in.getSystemWindowInsetTop();
                    bottom = in.getSystemWindowInsetBottom();
                }
                v.setPadding(0, 0, 0, bottom);
                topDp = Math.round(top / getResources().getDisplayMetrics().density);
                pushTop();
                return Build.VERSION.SDK_INT >= 30 ? WindowInsets.CONSUMED : in.consumeSystemWindowInsets();
            }
        });

        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= 29) s.setForceDark(WebSettings.FORCE_DARK_OFF);
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) { pushTop(); }
        });
        wv.addJavascriptInterface(new Bridge(getApplicationContext()), "AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
        root.requestApplyInsets();
    }

    private void pushTop() {
        if (wv != null && topDp >= 0) wv.evaluateJavascript("window.__setTop&&window.__setTop(" + topDp + ")", null);
    }

    class Bridge {
        private final Context ctx;
        Bridge(Context c) { ctx = c; }

        /** Страница передаёт всё расписание и настройки — виджет читает их отсюда. */
        @JavascriptInterface
        public void save(String json) {
            SharedPreferences sp = ctx.getSharedPreferences("w", Context.MODE_PRIVATE);
            if (json != null && !json.equals(sp.getString("cfg", null))) {
                sp.edit().putString("cfg", json).apply();
                ScheduleWidget.updateAll(ctx);
                try { Reminders.onSaved(ctx, new org.json.JSONObject(json)); } catch (Throwable ignored) { }
            }
        }

        /** Есть ли уже хотя бы один виджет на рабочем столе. */
        @JavascriptInterface
        public boolean hasWidget() {
            try { return ScheduleWidget.ids(ctx, AppWidgetManager.getInstance(ctx)).length > 0; } catch (Throwable t) { return false; }
        }

        /** Системное окно «Добавить виджет на главный экран?». false — лаунчер так не умеет. */
        @JavascriptInterface
        public boolean pinWidget() {
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(ctx);
                if (!m.isRequestPinAppWidgetSupported()) return false;
                return m.requestPinAppWidget(new ComponentName(ctx, ScheduleWidget.class), null, null);
            } catch (Throwable t) { return false; }
        }

        /** Разрешена ли работа в фоне (приложение не в списке оптимизации батареи). */
        @JavascriptInterface
        public boolean batteryOk() {
            try {
                PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                return pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
            } catch (Throwable t) { return true; }
        }

        /** Системное окно «Разрешить приложению всегда работать в фоне?» */
        @JavascriptInterface
        public void askBattery() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                    } catch (Throwable t) {
                        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
                        catch (Throwable t2) { openSettings(); }
                    }
                }
            });
        }

        /** Разрешены ли уведомления. */
        @JavascriptInterface
        public boolean notifOk() {
            try {
                android.app.NotificationManager nm = (android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (!nm.areNotificationsEnabled()) return false;
                if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
                return true;
            } catch (Throwable t) { return true; }
        }

        /** Системное окно «Разрешить уведомления?»; если уже отказано — открываем настройки уведомлений. */
        @JavascriptInterface
        public void askNotif() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        SharedPreferences p = getSharedPreferences("w", Context.MODE_PRIVATE);
                        boolean asked = p.getBoolean("notifAsked", false);
                        if (Build.VERSION.SDK_INT >= 33 && !asked) {
                            p.edit().putBoolean("notifAsked", true).apply();
                            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 11);
                        } else {
                            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                            startActivity(i);
                        }
                    } catch (Throwable t) { openSettings(); }
                }
            });
        }

        @JavascriptInterface
        public void appSettings() {
            runOnUiThread(new Runnable() { public void run() { openSettings(); } });
        }

        @JavascriptInterface
        public void refresh() { ScheduleWidget.updateAll(ctx); }

        /** Цвет фона под панелью навигации; значки строки состояния всегда светлые (под ними тёмное затемнение страницы). */
        @JavascriptInterface
        public void bar(final int r, final int g, final int bl, final boolean dark) {
            runOnUiThread(new Runnable() {
                public void run() {
                    int c = Color.rgb(r, g, bl);
                    getWindow().setNavigationBarColor(c);
                    View d = getWindow().getDecorView();
                    int f = d.getSystemUiVisibility() & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    d.setSystemUiVisibility(dark ? (f & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR) : (f | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
                    root.setBackgroundColor(c);
                    wv.setBackgroundColor(c);
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (wv != null && wv.canGoBack()) wv.goBack();
        else super.onBackPressed();
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } catch (Throwable ignored) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (wv != null) {
            wv.onResume();
            wv.evaluateJavascript("window.__resume&&window.__resume()", null);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (wv != null) wv.evaluateJavascript("window.__resume&&window.__resume()", null);
    }

    @Override
    protected void onPause() { if (wv != null) wv.onPause(); super.onPause(); }
}
