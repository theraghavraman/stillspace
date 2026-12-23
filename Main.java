package io.github.theraghavraman.stillspace;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.io.File;
import java.io.OutputStream;
import java.util.Calendar;
import java.util.Locale;

public class Main extends Activity {
    static final String PAGE = "file:///android_asset/index.html";
    // Match the page's light and dark backgrounds so the system bars and first frame blend in.
    static final int LIGHT = 0xFFF7F6F1, DARK = 0xFF14221F;
    static final String NOTIFY = "android.permission.POST_NOTIFICATIONS";

    WebView web;
    FrameLayout container;
    TextToSpeech voice;
    Saves saves;
    ValueCallback<Uri[]> picker;
    String export;
    boolean appDark, ttsReady, systemNight;
    String pendingText;
    float pendingRate = 1f;

    boolean night() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public void onCreate(Bundle state) {
        super.onCreate(state);
        systemNight = appDark = night();
        saves = new Saves(new File(getFilesDir(), "save"));
        web = new WebView(this);
        container = new FrameLayout(this);
        container.addView(web);
        setContentView(container);
        paintBars(appDark);
        container.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 35)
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
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
                } catch (Exception e) {
                    picker.onReceiveValue(null);
                    picker = null;
                    Toast.makeText(Main.this, "No file picker is available", Toast.LENGTH_LONG).show();
                }
                return true;
            }
            // Show the page's confirmations as native dialogs, without the "page at file://" heading.
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                dialog().setMessage(message)
                    .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                    .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
                return true;
            }
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                dialog().setMessage(message)
                    .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                    .setOnCancelListener(d -> result.confirm())
                    .show();
                return true;
            }
        });
        voice = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) return;
            // Prefer the phone's own English voice (for example en-IN), otherwise US English.
            Locale locale = Locale.getDefault();
            if (!"en".equals(locale.getLanguage()) || voice.isLanguageAvailable(locale) < TextToSpeech.LANG_AVAILABLE)
                locale = Locale.US;
            voice.setLanguage(locale);
            preferPhoneVoice(locale);
            String text;
            float rate;
            synchronized (Main.this) {
                ttsReady = true;
                text = pendingText;
                rate = pendingRate;
                pendingText = null;
            }
            if (text != null) speakNow(text, rate);
        });
        web.addJavascriptInterface(new Bridge(), "Stillspace");
        web.loadUrl(PAGE);
    }

    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, appDark
            ? android.R.style.Theme_DeviceDefault_Dialog_Alert
            : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert).setTitle("Stillspace");
    }

    // Some voices are made on a server. If the phone also has one of its own for this language, use that.
    void preferPhoneVoice(Locale locale) {
        try {
            Voice now = voice.getVoice();
            if (now == null || !now.isNetworkConnectionRequired()) return;
            for (Voice v : voice.getVoices()) {
                if (!v.isNetworkConnectionRequired() && v.getLocale().getLanguage().equals(locale.getLanguage())
                    && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) {
                    voice.setVoice(v);
                    return;
                }
            }
        } catch (RuntimeException ignored) { } // some speech engines cannot list their voices
    }

    void speakNow(String text, float rate) {
        voice.setSpeechRate(rate);
        voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide");
    }

    // Colour the status and navigation bars to match the app, with readable icons in light and dark themes.
    @SuppressWarnings("deprecation")
    void paintBars(boolean dark) {
        int color = dark ? DARK : LIGHT;
        Window window = getWindow();
        container.setBackgroundColor(color);
        web.setBackgroundColor(color);
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController bars = window.getInsetsController();
            if (bars != null) {
                int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                bars.setSystemBarsAppearance(dark ? 0 : light, light);
            }
        } else {
            View decor = window.getDecorView();
            int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            int flags = decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(dark ? flags & ~light : flags | light);
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setStatusBarColor(color);
            window.setNavigationBarColor(color);
        }
    }

    public class Bridge {
        @JavascriptInterface public void speak(String text, float rate) {
            synchronized (Main.this) {
                if (!ttsReady) {
                    pendingText = text;
                    pendingRate = rate;
                    return;
                }
            }
            speakNow(text, rate);
        }
        @JavascriptInterface public void stop() {
            synchronized (Main.this) { pendingText = null; }
            if (ttsReady) voice.stop();
        }
        // Journal, history and settings, kept in the app's private folder.
        @JavascriptInterface public String loadText(String name) { return saves.read(name); }
        @JavascriptInterface public boolean saveText(String name, String text) { return saves.write(name, text); }
        @JavascriptInterface public boolean removeText(String name) { return saves.remove(name); }
        @JavascriptInterface public boolean night() { return Main.this.night(); }
        // WebView has no screen wake lock, so keep the screen on while a timer, breathing or guided session runs.
        @JavascriptInterface public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
        // Daily reminder at a minute of the day, or -1 to turn it off.
        @JavascriptInterface public void remind(int minute) {
            runOnUiThread(() -> {
                prefs(Main.this).edit().putInt("remind", minute).apply();
                Reminder.schedule(Main.this);
                if (minute < 0) return;
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(NOTIFY) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{NOTIFY}, 3);
                else if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) remindBlocked();
            });
        }
        // The reminder skips days with practice already logged.
        @JavascriptInterface public void practiced() { prefs(Main.this).edit().putString("day", today()).apply(); }
        @JavascriptInterface public void theme(boolean dark) {
            runOnUiThread(() -> {
                appDark = dark;
                paintBars(dark);
            });
        }
        @JavascriptInterface public void save(String name, String text, String type) {
            runOnUiThread(() -> {
                export = text;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType(type.split(";")[0])
                        .putExtra(Intent.EXTRA_TITLE, name), 2);
                } catch (Exception e) {
                    export = null;
                    Toast.makeText(Main.this, "No app is available to save files", Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    void remindBlocked() {
        web.evaluateJavascript("window.ssRemindBlocked&&window.ssRemindBlocked()", null);
    }

    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == 3 && (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED)) remindBlocked();
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("stillspace", Context.MODE_PRIVATE);
    }

    static String today() {
        Calendar d = Calendar.getInstance();
        return d.get(Calendar.YEAR) + "-" + d.get(Calendar.DAY_OF_YEAR);
    }

    // Fires once a day near the chosen time, posts a gentle notification and books the next day.
    public static class Reminder extends BroadcastReceiver {
        public void onReceive(Context c, Intent intent) {
            schedule(c);
            if (prefs(c).getInt("remind", -1) < 0 || today().equals(prefs(c).getString("day", ""))) return;
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (!nm.areNotificationsEnabled()) return;
            nm.createNotificationChannel(new NotificationChannel("remind", "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT));
            Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            Notification.Builder note = new Notification.Builder(c, "remind")
                .setSmallIcon(c.getResources().getIdentifier("notify", "drawable", c.getPackageName()))
                .setColor(0xFF184D45)
                .setContentTitle("A moment for you")
                .setContentText("A few slow breaths can reset your day.")
                .setAutoCancel(true);
            if (open != null) note.setContentIntent(PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE));
            nm.notify(1, note.build());
        }

        // An inexact daily window needs no exact-alarm permission and saves battery.
        static void schedule(Context c) {
            AlarmManager alarms = c.getSystemService(AlarmManager.class);
            PendingIntent pending = PendingIntent.getBroadcast(c, 0, new Intent(c, Reminder.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            alarms.cancel(pending);
            int minute = prefs(c).getInt("remind", -1);
            if (minute < 0) return;
            Calendar at = Calendar.getInstance();
            at.set(Calendar.HOUR_OF_DAY, minute / 60);
            at.set(Calendar.MINUTE, minute % 60);
            at.set(Calendar.SECOND, 0);
            at.set(Calendar.MILLISECOND, 0);
            if (at.getTimeInMillis() <= System.currentTimeMillis() + 60000) at.add(Calendar.DATE, 1);
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), 10 * 60000, pending);
        }
    }

    // Books the reminder again after a restart, an app update or a time zone change.
    public static class Restore extends BroadcastReceiver {
        public void onReceive(Context c, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action))
                Reminder.schedule(c);
        }
    }

    // Back closes the menu or player, then returns to Today, then leaves the app as usual.
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        web.evaluateJavascript("window.ssBack?window.ssBack()===true:false", handled -> {
            if (!"true".equals(handled)) Main.super.onBackPressed();
        });
    }

    // The activity keeps running when dark mode changes, so tell the page directly.
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        boolean now = night();
        if (now != systemNight) {
            systemNight = now;
            web.evaluateJavascript("window.ssSystemTheme&&window.ssSystemTheme(" + now + ")", null);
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
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Could not save the file", Toast.LENGTH_LONG).show();
            }
        }
        if (code == 2) export = null;
    }

    protected void onDestroy() {
        voice.shutdown();
        web.destroy();
        super.onDestroy();
    }
}
