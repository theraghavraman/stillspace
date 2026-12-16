package io.github.theraghavraman.stillspace;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;
import java.util.Locale;

public class Main extends Activity {
    WebView web;
    TextToSpeech voice;
    ValueCallback<Uri[]> picker;
    String export;
    static final String PAGE = "file:///android_asset/index.html";

    public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.addView(web);
        setContentView(container);
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            getWindow().getInsetsController().setSystemBarsAppearance(
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        }
        container.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 35)
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient() {
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !PAGE.equals(request.getUrl().toString());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> result, FileChooserParams params) {
                if (picker != null) picker.onReceiveValue(null);
                picker = result;
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
                return true;
            }
        });
        voice = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) voice.setLanguage(Locale.US);
        });
        web.addJavascriptInterface(new Bridge(), "Stillspace");
        web.loadUrl(PAGE);
    }

    public class Bridge {
        @JavascriptInterface public void speak(String text, float rate) {
            voice.setSpeechRate(rate);
            voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide");
        }
        @JavascriptInterface public void stop() { voice.stop(); }
        @JavascriptInterface public void save(String name, String text, String type) {
            runOnUiThread(() -> {
                export = text;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType(type.split(";")[0])
                    .putExtra(Intent.EXTRA_TITLE, name), 2);
            });
        }
    }

    protected void onActivityResult(int code, int status, Intent data) {
        super.onActivityResult(code, status, data);
        Uri uri = status == RESULT_OK && data != null ? data.getData() : null;
        if (code == 1 && picker != null) {
            picker.onReceiveValue(uri == null ? null : new Uri[]{uri});
            picker = null;
        }
        if (code == 2 && uri != null && export != null) {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(export.getBytes("UTF-8"));
            } catch (Exception e) {
                Toast.makeText(this, "Could not save backup", Toast.LENGTH_LONG).show();
            }
        }
        export = null;
    }

    protected void onDestroy() {
        voice.shutdown();
        web.destroy();
        super.onDestroy();
    }
}
