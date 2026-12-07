package com.bggen.material;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;

public class MainActivity extends Activity {

    private static final int FILE_PICK = 1;
    private static final int STORAGE_PERM = 2;
    private static final String SHORTCUT_ID = "material-theme-icon";

    private FrameLayout root;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    private volatile String iconPrimary = "#BAC0DE";
    private volatile String iconTertiary = "#D7BBDD";
    private volatile String iconOnPrimary = "#212530";
    private int currentIconBucket = 0;
    private volatile int pendingIconBucket = -1;

    private int barColor = 0xFF1E1F29;
    private boolean barLightBackground = false;

    private OutputStream out;
    private File outFile;
    private String outName;
    private boolean buffering;
    private ByteArrayOutputStream buffer;
    private byte[] pendingBytes;
    private String pendingName;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences("icon", MODE_PRIVATE);
        iconPrimary = prefs.getString("p", iconPrimary);
        iconTertiary = prefs.getString("t", iconTertiary);
        iconOnPrimary = prefs.getString("o", iconOnPrimary);
        barColor = parseColor(prefs.getString("s", "1E1F29"), 0xFF1E1F29);
        barLightBackground = prefs.getBoolean("lb", false);
        currentIconBucket = prefs.getInt("bucket", 0);

        root = new FrameLayout(this);
        root.setBackgroundColor(barColor);

        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
                return WindowInsets.CONSUMED;
            } else {
                v.setPadding(
                        insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            }
        });

        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Bridge(), "NativeBridge");

        applySystemBars();

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                    fileCallback = null;
                }
                fileCallback = callback;

                String type = "image/*";
                if (params != null && params.getAcceptTypes() != null
                        && params.getAcceptTypes().length > 0
                        && params.getAcceptTypes()[0] != null
                        && !params.getAcceptTypes()[0].trim().isEmpty()) {
                    type = params.getAcceptTypes()[0].trim();
                }
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(type);
                try {
                    startActivityForResult(i, FILE_PICK);
                } catch (Exception e) {
                    fileCallback = null;
                    callback.onReceiveValue(null);
                }
                return true;
            }
        });

        web.loadUrl("file:///android_asset/background-generator-material.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_PICK && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{ data.getData() };
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onStop() {
        super.onStop();
        int target = pendingIconBucket;
        if (target >= 0) {
            pendingIconBucket = -1;
            applyLauncherIcon(target);
        }
    }

    private void applySystemBars() {
        runOnUiThread(() -> {
            try {
                if (root != null) {
                    root.setBackgroundColor(barColor);
                }
                Window w = getWindow();
                if (w == null) return;
                if (Build.VERSION.SDK_INT < 35) {
                    w.setStatusBarColor(barColor);
                    w.setNavigationBarColor(barColor);
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = w.getInsetsController();
                    if (c != null) {
                        int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        c.setSystemBarsAppearance(barLightBackground ? mask : 0, mask);
                        c.show(WindowInsets.Type.systemBars());
                    }
                } else {
                    int flags = 0;
                    if (barLightBackground) {
                        if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                    w.getDecorView().setSystemUiVisibility(flags);
                }
            } catch (Throwable ignored) { }
        });
    }

    private static int parseColor(String hex, int fallback) {
        try {
            if (hex == null) return fallback;
            String h = hex.trim().replace("#", "");
            if (h.length() == 3) {
                h = "" + h.charAt(0) + h.charAt(0)
                        + h.charAt(1) + h.charAt(1)
                        + h.charAt(2) + h.charAt(2);
            }
            if (h.length() >= 6) {
                return 0xFF000000 | (int) Long.parseLong(h.substring(0, 6), 16);
            }
        } catch (Throwable ignored) { }
        return fallback;
    }

    private Bitmap renderTileIcon() {
        int size = 192;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        float pad = size * 0.04f;
        float rad = size * 0.30f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, size, size,
                parseColor(iconPrimary, 0xFFBAC0DE),
                parseColor(iconTertiary, 0xFFD7BBDD),
                Shader.TileMode.CLAMP));
        c.drawRoundRect(pad, pad, size - pad, size - pad, rad, rad, p);

        p.setShader(null);
        p.setColor(parseColor(iconOnPrimary, 0xFF212530));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD));
        p.setTextSize(size * 0.36f);
        Paint.FontMetrics fm = p.getFontMetrics();
        float baseline = (size - (fm.ascent + fm.descent)) / 2f;
        c.drawText("BG", size / 2f, baseline, p);
        return bm;
    }

    private ShortcutInfo buildShortcut() {
        if (Build.VERSION.SDK_INT < 25) return null;
        Intent intent = new Intent(this, MainActivity.class);
        intent.setAction(Intent.ACTION_MAIN);
        return new ShortcutInfo.Builder(this, SHORTCUT_ID)
                .setShortLabel("Background")
                .setLongLabel("Background Generator")
                .setIcon(Icon.createWithBitmap(renderTileIcon()))
                .setIntent(intent)
                .build();
    }

    private boolean isPinned(ShortcutManager sm) {
        if (Build.VERSION.SDK_INT < 25) return false;
        for (ShortcutInfo si : sm.getPinnedShortcuts()) {
            if (SHORTCUT_ID.equals(si.getId())) return true;
        }
        return false;
    }

    private void refreshShortcut() {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            ShortcutManager sm = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
            if (sm == null || !isPinned(sm)) return;
            ShortcutInfo info = buildShortcut();
            if (info == null) return;
            sm.updateShortcuts(Collections.singletonList(info));
        } catch (Throwable ignored) { }
    }

    private void applyLauncherIcon(int bucket) {
        if (bucket < 0 || bucket > 24 || bucket == currentIconBucket) return;
        PackageManager pm = getPackageManager();

        String targetComp = getPackageName() + (bucket < 10 ? ".Icon0" : ".Icon") + bucket;
        ComponentName targetCn = new ComponentName(this, targetComp);
        try {
            int haveTarget = pm.getComponentEnabledSetting(targetCn);
            if (haveTarget != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                        targetCn,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP);
            }
        } catch (Throwable ignored) { }

        for (int i = 0; i <= 24; i++) {
            if (i == bucket) continue;
            String comp = getPackageName() + (i < 10 ? ".Icon0" : ".Icon") + i;
            ComponentName cn = new ComponentName(this, comp);
            try {
                int have = pm.getComponentEnabledSetting(cn);
                if (have == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) continue;
                if (have == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && i != 0) continue;
                pm.setComponentEnabledSetting(
                        cn,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
            } catch (Throwable ignored) { }
        }

        currentIconBucket = bucket;
        getSharedPreferences("icon", MODE_PRIVATE).edit().putInt("bucket", bucket).apply();
    }

    private boolean storageReady() {
        return Build.VERSION.SDK_INT >= 29 ||
                checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        == PackageManager.PERMISSION_GRANTED;
    }

    private void askStorage() {
        runOnUiThread(() -> requestPermissions(
                new String[]{ android.Manifest.permission.WRITE_EXTERNAL_STORAGE },
                STORAGE_PERM));
    }

    private OutputStream openOut(String name) throws IOException {
        if (Build.VERSION.SDK_INT >= 29) {
            outFile = null;
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/");
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("could not create download entry");
            OutputStream os = getContentResolver().openOutputStream(uri);
            if (os == null) throw new IOException("could not open download stream");
            return os;
        }
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("could not create Downloads");
        outFile = new File(dir, uniqueIn(dir, name));
        return new FileOutputStream(outFile);
    }

    private static String uniqueIn(File dir, String name) {
        String base = name, ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        String candidate = base + ext;
        for (int i = 1; new File(dir, candidate).exists(); i++) {
            candidate = base + " (" + i + ")" + ext;
        }
        return candidate;
    }

    private void flushPending(byte[] bytes, String name) {
        try {
            OutputStream os = openOut(name);
            File saved = outFile;
            os.write(bytes);
            os.close();
            outFile = null;
            if (Build.VERSION.SDK_INT < 29 && saved != null) {
                MediaScannerConnection.scanFile(this,
                        new String[]{ saved.getAbsolutePath() }, null, null);
            }
            toast("Saved to Downloads");
        } catch (Exception e) {
            toast("Couldn't save the file");
        }
    }

    private void toast(final String msg) {
        runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grant) {
        super.onRequestPermissionsResult(requestCode, permissions, grant);
        if (requestCode != STORAGE_PERM) return;
        if (grant.length > 0 && grant[0] == PackageManager.PERMISSION_GRANTED && pendingBytes != null) {
            byte[] bytes = pendingBytes;
            String name = pendingName;
            pendingBytes = null;
            pendingName = null;
            flushPending(bytes, name);
        } else if (pendingBytes != null) {
            pendingBytes = null;
            pendingName = null;
            toast("Storage permission needed to save the file");
        }
    }

    public class Bridge {

        @JavascriptInterface
        public void onThemeChanged(String primary, String tertiary, String onPrimary,
                                   String surface, boolean lightBackground, int bucket) {
            try {
                if (primary != null && primary.startsWith("#")) iconPrimary = primary;
                if (tertiary != null && tertiary.startsWith("#")) iconTertiary = tertiary;
                if (onPrimary != null && onPrimary.startsWith("#")) iconOnPrimary = onPrimary;
                if (bucket >= 0 && bucket <= 24) pendingIconBucket = bucket;

                int color = parseColor(surface, barColor);
                barColor = color;
                barLightBackground = lightBackground;

                SharedPreferences.Editor ed = getSharedPreferences("icon", MODE_PRIVATE).edit();
                ed.putString("p", iconPrimary);
                ed.putString("t", iconTertiary);
                ed.putString("o", iconOnPrimary);
                ed.putString("s", String.format("%06X", color & 0xFFFFFF));
                ed.putBoolean("lb", lightBackground);
                ed.apply();

                refreshShortcut();
                applySystemBars();
            } catch (Throwable ignored) { }
        }

        @JavascriptInterface
        public boolean pinSupported() {
            return false;
        }

        @JavascriptInterface
        public void pinIcon() {
        }

        @JavascriptInterface
        public int launcherIconBucket() {
            return currentIconBucket < 0 ? 0 : currentIconBucket;
        }

        @JavascriptInterface
        public boolean beginSave(String name) {
            try {
                outName = (name == null || name.isEmpty()) ? "background.png"
                        : name.replaceAll("[^A-Za-z0-9._-]", "_");
                if (!storageReady()) {
                    buffering = true;
                    buffer = new ByteArrayOutputStream(1 << 20);
                    out = null;
                    outFile = null;
                    askStorage();
                    return true;
                }
                out = openOut(outName);
                return out != null;
            } catch (Throwable t) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean appendChunk(String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                if (buffering) {
                    buffer.write(data);
                    return true;
                }
                if (out == null) return false;
                out.write(data);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean endSave() {
            try {
                if (buffering) {
                    pendingBytes = buffer.toByteArray();
                    pendingName = outName;
                    buffer = null;
                    buffering = false;
                    return true;
                }
                if (out == null) return false;
                File saved = outFile;
                out.close();
                out = null;
                outFile = null;
                if (Build.VERSION.SDK_INT < 29 && saved != null) {
                    MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{ saved.getAbsolutePath() }, null, null);
                }
                toast("Saved to Downloads");
                return true;
            } catch (Throwable t) {
                return false;
            }
        }
    }
}