package ru.schedule.widget;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView wv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        wv = new WebView(this);
        wv.setBackgroundColor(0xFFF4DCB4);
        setContentView(wv, new ViewGroup.LayoutParams(-1, -1));
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= 29) s.setForceDark(WebSettings.FORCE_DARK_OFF);
        wv.setWebViewClient(new WebViewClient());
        wv.addJavascriptInterface(new Bridge(getApplicationContext()), "AndroidBridge");
        wv.loadUrl("file:///android_asset/index.html");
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
            }
        }

        @JavascriptInterface
        public void refresh() { ScheduleWidget.updateAll(ctx); }

        /** Цвет строки состояния и панели навигации под тему страницы. */
        @JavascriptInterface
        public void bar(final int r, final int g, final int bl, final boolean dark) {
            runOnUiThread(new Runnable() {
                public void run() {
                    int c = Color.rgb(r, g, bl);
                    getWindow().setStatusBarColor(c);
                    getWindow().setNavigationBarColor(c);
                    View d = getWindow().getDecorView();
                    int f = d.getSystemUiVisibility();
                    int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    d.setSystemUiVisibility(dark ? (f & ~light) : (f | light));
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

    @Override
    protected void onResume() { super.onResume(); if (wv != null) wv.onResume(); }

    @Override
    protected void onPause() { if (wv != null) wv.onPause(); super.onPause(); }
}
