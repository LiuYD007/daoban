package com.daobanorz;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int REQ_FILE_CHOOSER = 1001;

    public class Bridge {
        @JavascriptInterface
        public void setStatusColor(String hex) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            getWindow().setStatusBarColor(Color.parseColor(hex));
                        }
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        @JavascriptInterface
        public void shareConfig(final String text, final String fileName) {
            exportFile(text, fileName);
        }

        @JavascriptInterface
        public void exportFile(final String text, final String fileName) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        String name = fileName == null ? "排班配置.json" : fileName;
                        name = name.replaceAll("[\\\\/:*?\"<>|]", "_");
                        if (!name.endsWith(".json") && !name.endsWith(".csv")) name += ".json";
                        String mime = name.toLowerCase().endsWith(".csv") ? "text/csv" : "application/json";
                        File dir = new File(getCacheDir(), "share");
                        if (!dir.exists()) dir.mkdirs();
                        File file = new File(dir, name);
                        OutputStream os = new FileOutputStream(file);
                        try {
                            os.write(text.getBytes("UTF-8"));
                        } finally {
                            os.close();
                        }
                        Uri uri = Uri.parse("content://com.daobanorz.fileprovider/" + Uri.encode(name));
                        Intent intent = new Intent(Intent.ACTION_SEND);
                        intent.setType(mime);
                        intent.putExtra(Intent.EXTRA_STREAM, uri);
                        intent.putExtra(Intent.EXTRA_SUBJECT, name);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(intent, "导出文件"));
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "无法调起分享：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void httpGet(final String id, final String url) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    String body = null;
                    String err = null;
                    try {
                        body = fetchUrl(url);
                    } catch (Exception e) {
                        err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    }
                    final String fBody = body;
                    final String fErr = err;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                String js = "window.__daobanHttp && window.__daobanHttp("
                                        + JSONObject.quote(id) + ","
                                        + (fErr == null ? "true" : "false") + ","
                                        + JSONObject.quote(fErr == null ? fBody : fErr) + ")";
                                web.evaluateJavascript(js, null);
                            } catch (Exception ignored) {
                            }
                        }
                    });
                }
            }).start();
        }
    }

    private String fetchUrl(String urlStr) throws IOException {
        String cur = urlStr;
        for (int i = 0; i < 5; i++) {
            HttpURLConnection conn = null;
            try {
                URL u = new URL(cur);
                String proto = u.getProtocol();
                if (!"http".equalsIgnoreCase(proto) && !"https".equalsIgnoreCase(proto)) {
                    throw new IOException("仅支持 http(s) 链接");
                }
                conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", "daoban/1.0");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc != null && loc.length() > 0) {
                        cur = new URL(u, loc).toString();
                        continue;
                    }
                }
                if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
                InputStream is = conn.getInputStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                try {
                    while ((n = is.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                        if (bos.size() > 2 * 1024 * 1024) throw new IOException("文件过大");
                    }
                } finally {
                    is.close();
                }
                return new String(bos.toByteArray(), "UTF-8");
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new IOException("重定向过多");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                    filePathCallback = null;
                }
                filePathCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    startActivityForResult(Intent.createChooser(intent, "选择配置文件"), REQ_FILE_CHOOSER);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    if (callback != null) callback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });
        web.addJavascriptInterface(new Bridge(), "DaobanBridge");
        // 清理上次分享残留的缓存文件
        File shareDir = new File(getCacheDir(), "share");
        if (shareDir.isDirectory()) {
            File[] olds = shareDir.listFiles();
            if (olds != null) for (File f : olds) f.delete();
        }

        web.loadUrl("file:///android_asset/shift-assistant.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE_CHOOSER) {
            if (filePathCallback != null) {
                Uri[] result = null;
                if (resultCode == RESULT_OK && data != null) {
                    Uri uri = data.getData();
                    if (uri == null && data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                        uri = data.getClipData().getItemAt(0).getUri();
                    }
                    if (uri != null) result = new Uri[]{uri};
                }
                filePathCallback.onReceiveValue(result);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.daobanBack && window.daobanBack()) === true", new android.webkit.ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                if ("false".equals(value)) {
                    MainActivity.super.onBackPressed();
                }
            }
        });
    }
}
