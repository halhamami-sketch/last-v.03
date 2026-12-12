package com.example.rongtalabel;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQ_BT = 41, REQ_FILE = 42;
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private WebView web;
    private BluetoothAdapter adapter;
    private BluetoothDevice selected;
    private BluetoothSocket socket;
    private OutputStream output;
    private volatile String lastError = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFFF4F6F9);
        getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        BluetoothManager manager = (BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter = manager == null ? null : manager.getAdapter();
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setDefaultTextEncodingName("UTF-8");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new AndroidBT(), "AndroidBT");
        web.loadUrl("file:///android_asset/index.html");
        requestBluetoothPermission();
    }

    private void requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQ_BT);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_BT && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) status("تم السماح بالبلوتوث. اختر الطابعة المقترنة.");
        else if (requestCode == REQ_BT) status("يجب السماح بصلاحية الأجهزة القريبة لاستخدام الطابعة.");
    }

    private void status(String message) {
        if (web == null) return;
        final String js = "window.btNativeStatus && window.btNativeStatus(" + org.json.JSONObject.quote(message) + ");";
        runOnUiThread(() -> web.evaluateJavascript(js, null));
    }

    private boolean hasPermission() {
        return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void closeSocket() {
        try { if (output != null) output.close(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        output = null; socket = null;
    }

    private synchronized String connect() {
        if (!hasPermission()) return "لم تُمنح صلاحية البلوتوث. أعد فتح التطبيق واسمح بها.";
        if (adapter == null) return "الجهاز لا يدعم البلوتوث.";
        if (!adapter.isEnabled()) return "فعّل البلوتوث من إعدادات الهاتف.";
        if (selected == null) return "NO_DEVICE";
        if (socket != null && socket.isConnected() && output != null) return "ok";
        closeSocket();
        try {
            BluetoothSocket candidate = selected.createRfcommSocketToServiceRecord(SPP_UUID);
            candidate.connect();
            socket = candidate;
            output = socket.getOutputStream();
            return "ok";
        } catch (Exception e) {
            closeSocket();
            lastError = e.getMessage() == null ? e.toString() : e.getMessage();
            return "تعذر الاتصال بالطابعة عبر Bluetooth SPP: " + lastError;
        }
    }

    private void showPairedPrinters() {
        if (!hasPermission()) { requestBluetoothPermission(); status("اسمح بصلاحية الأجهزة القريبة أولاً."); return; }
        if (adapter == null || !adapter.isEnabled()) { status("فعّل البلوتوث في الهاتف أولاً."); return; }
        try {
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            ArrayList<BluetoothDevice> devices = new ArrayList<>();
            ArrayList<String> labels = new ArrayList<>();
            for (BluetoothDevice d : bonded) {
                devices.add(d);
                String name = d.getName();
                labels.add((name == null || name.trim().isEmpty() ? "جهاز بلوتوث" : name) + "\n" + d.getAddress());
            }
            if (devices.isEmpty()) { status("لا توجد طابعات مقترنة. اقترن مع Rongta RP310 من إعدادات البلوتوث ثم أعد الاختيار."); return; }
            new AlertDialog.Builder(this).setTitle("اختر طابعة Rongta المقترنة")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    selected = devices.get(which); closeSocket();
                    status("تم اختيار " + (selected.getName() == null ? selected.getAddress() : selected.getName()) + " — جاري الاتصال...");
                    new Thread(() -> {
                        String result = connect();
                        status("ok".equals(result) ? "متصل: " + safeName() : result);
                    }).start();
                }).setNegativeButton("إلغاء", null).show();
        } catch (SecurityException e) { status("لا توجد صلاحية للوصول إلى أجهزة البلوتوث."); }
    }

    private String safeName() {
        try { return selected == null ? "الطابعة" : (selected.getName() == null ? selected.getAddress() : selected.getName()); }
        catch (Exception e) { return "الطابعة"; }
    }

    private void pickCsv() {
        runOnUiThread(() -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/csv", "text/plain", "application/vnd.ms-excel", "application/octet-stream"});
            startActivityForResult(intent, REQ_FILE);
        });
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (InputStream in = getContentResolver().openInputStream(uri); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                String name = "prices.csv";
                try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) { int ix = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME); if (ix >= 0) name = c.getString(ix); }
                }
                String b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
                web.evaluateJavascript("window.nativeFile(" + org.json.JSONObject.quote(name) + "," + org.json.JSONObject.quote(b64) + ");", null);
            } catch (Exception e) { status("تعذر قراءة ملف الأسعار: " + e.getMessage()); }
        }
    }

    public class AndroidBT {
        @JavascriptInterface public String ensureConnected() { return connect(); }
        @JavascriptInterface public void choose() { runOnUiThread(() -> showPairedPrinters()); }
        @JavascriptInterface public String deviceName() { return safeName(); }
        @JavascriptInterface public String send(String base64) {
            try {
                String c = connect(); if (!"ok".equals(c)) return c;
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                synchronized (MainActivity.this) { output.write(bytes); output.flush(); }
                return "ok";
            } catch (Exception e) { closeSocket(); return "فشل إرسال بيانات الطباعة: " + e.getMessage(); }
        }
        @JavascriptInterface public void pickFile() { pickCsv(); }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
    @Override protected void onDestroy() { closeSocket(); if (web != null) web.destroy(); super.onDestroy(); }
}
