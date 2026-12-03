package com.expensecalculator.app;

import android.app.Activity;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import androidx.webkit.WebViewAssetLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);

        // Serves app/src/main/assets/* at https://appassets.androidplatform.net/assets/*
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);

        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void save(String base64, String name, String mime) {
                saveToDownloads(base64, name, mime);
            }
        }, "AndroidBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        web.setWebChromeClient(new WebChromeClient());

        // Handles export buttons (blob: downloads) by saving into the Downloads folder
        web.setDownloadListener((url, ua, cd, mime, len) -> {
            final String name = URLUtil.guessFileName(url, cd, mime);
            if (url.startsWith("blob:")) {
                web.evaluateJavascript("(async()=>{const r=await fetch('" + url + "');const b=await r.blob();"
                        + "const f=new FileReader();f.onload=()=>AndroidBridge.save(f.result.split(',')[1],'"
                        + name.replace("'", "") + "','" + (mime == null ? "application/octet-stream" : mime)
                        + "');f.readAsDataURL(b);})()", null);
            }
        });

        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    private void saveToDownloads(String base64, String name, String mime) {
        try {
            byte[] data = Base64.decode(base64, Base64.DEFAULT);
            OutputStream out;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                out = getContentResolver().openOutputStream(u);
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                out = new FileOutputStream(new File(dir, name));
            }
            out.write(data);
            out.close();
            runOnUiThread(() -> Toast.makeText(this, "Saved to Downloads: " + name, Toast.LENGTH_LONG).show());
        } catch (Exception e) {
            runOnUiThread(() -> Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
