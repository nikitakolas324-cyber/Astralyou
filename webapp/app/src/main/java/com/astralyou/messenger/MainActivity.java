package com.astralyou.messenger;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Astralyou: оболочка мессенджера.
 * Страница не зашита в APK, а каждый запуск подтягивается из бакета Supabase
 * (telegyou/app.html) и загружается с origin проекта — тогда все запросы к
 * Supabase идут как одностраничные, без CORS, а обновление интерфейса не
 * требует пересборки APK: достаточно перезаписать app.html в бакете.
 */
public class MainActivity extends Activity {

    private static final String HOST = "https://bcbrumbsivdosqbcbuex.supabase.co";
    private static final String PAGE = HOST + "/storage/v1/object/public/telegyou/app.html?v=";

    private WebView web;
    private ProgressDialog pd;
    private long lastBack = 0;
    private ValueCallback<Uri[]> fileReceipt;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);
        s.setUserAgentString(s.getUserAgentString() + " AstralyouApp/1.0");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                if (pd != null && pd.isShowing()) pd.dismiss();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String host = u.getHost();
                if (host != null && (host.endsWith("supabase.co") || host.endsWith("astralyou.app"))) return false;
                if (u.getScheme() != null && (u.getScheme().equals("http") || u.getScheme().equals("https"))) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                    return true;
                }
                if ("tg".equals(u.getScheme()) || "tgperf".equals(u.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Telegram не установлен", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) showFail();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileReceipt != null) fileReceipt.onReceiveValue(null);
                fileReceipt = cb;
                Intent in = new Intent(Intent.ACTION_GET_CONTENT);
                in.setType("image/*");
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
                try { startActivityForResult(Intent.createChooser(in, "Выбери изображение"), 42); }
                catch (Exception e) { fileReceipt = null; return false; }
                return true;
            }
        });

        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void retry() { runOnUiThread(() -> load()); }
            @JavascriptInterface public void share(String text) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
                try { startActivity(Intent.createChooser(i, "Поделиться")); } catch (Exception ignored) {}
            }
        }, "AstralyouApp");

        pd = new ProgressDialog(this);
        pd.setMessage("Загружаем Astralyou…");
        pd.setCancelable(true);
        load();
    }

    private void load() {
        pd.show();
        new Thread(() -> {
            String html = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(PAGE + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(12000);
                c.setReadTimeout(20000);
                c.setRequestProperty("Accept", "text/html");
                if (c.getResponseCode() == 200) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    try (InputStream in = c.getInputStream()) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    }
                    html = bo.toString("UTF-8");
                }
            } catch (Exception ignored) { }
            final String body = html;
            runOnUiThread(() -> {
                pd.dismiss();
                if (body != null && body.contains("Astralyou")) {
                    web.loadDataWithBaseURL(HOST + "/", body, "text/html; charset=utf-8", "utf-8", null);
                } else {
                    showFail();
                }
            });
        }).start();
    }

    private void showFail() {
        String page = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>" +
                "<body style='background:#0b0d12;color:#e7eaf0;font:17px/1.5 -apple-system,Roboto,sans-serif;" +
                "display:flex;flex-direction:column;align-items:center;justify-content:center;height:100vh;margin:0;text-align:center;padding:28px'>" +
                "<div style='font-size:46px'>🛰</div><h2 style='margin:14px 0 6px'>Нет связи с сервером</h2>" +
                "<p style='color:#8b93a5;margin:0 0 26px'>Проверь интернет — Astralyou работает через Supabase.</p>" +
                "<button onclick='AstralyouApp.retry()' style='background:#2f7df0;color:#fff;border:0;border-radius:24px;" +
                "padding:14px 34px;font-size:17px;font-weight:600'>Повторить</button></body>";
        web.loadDataWithBaseURL(HOST + "/", page, "text/html; charset=utf-8", "utf-8", null);
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (code != 42 || fileReceipt == null) return;
        Uri[] picked = null;
        if (res == RESULT_OK && data != null) {
            if (data.getDataString() != null) picked = new Uri[]{Uri.parse(data.getDataString())};
            else if (data.getClipData() != null && data.getClipData().getItemCount() > 0)
                picked = new Uri[]{data.getClipData().getItemAt(0).getUri()};
        }
        fileReceipt.onReceiveValue(picked);
        fileReceipt = null;
    }

    @Override
    public boolean onKeyDown(int k, KeyEvent e) {
        if (k == KeyEvent.KEYCODE_BACK) {
            if (web.canGoBack()) { web.goBack(); return true; }
            if (System.currentTimeMillis() - lastBack < 2200) { finish(); return true; }
            lastBack = System.currentTimeMillis();
            Toast.makeText(this, "Ещё раз назад — выйти", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onKeyDown(k, e);
    }

    @Override
    protected void onDestroy() {
        if (web != null) { web.destroy(); }
        super.onDestroy();
    }
}
