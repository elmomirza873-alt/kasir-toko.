package com.kasirtoko.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.net.Uri;
import android.content.ContentValues;
import android.provider.MediaStore;
import android.os.Environment;
import android.util.Base64;
import java.io.OutputStream;
import android.webkit.WebChromeClient;
import android.webkit.WebChromeClient.FileChooserParams;
import android.webkit.ValueCallback;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQ_BT = 101;
    private static final int REQ_FILE = 102;
    private ValueCallback<Uri[]> fileCallback;
    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private WebView web;
    private BluetoothAdapter adapter;
    private BluetoothDevice selectedDevice;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        adapter = BluetoothAdapter.getDefaultAdapter();

        web = new WebView(this);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                try { startActivityForResult(Intent.createChooser(intent, "Pilih gambar"), REQ_FILE); }
                catch (Exception e) { fileCallback.onReceiveValue(null); fileCallback = null; }
                return true;
            }
        });
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        web.addJavascriptInterface(new PrinterBridge(), "AndroidPrinter");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent result) {
        super.onActivityResult(requestCode, resultCode, result);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri uri = (resultCode == RESULT_OK && result != null) ? result.getData() : null;
            fileCallback.onReceiveValue(uri != null ? new Uri[]{uri} : null);
            fileCallback = null;
        }
    }

    private boolean hasConnectPermission() {
        return android.os.Build.VERSION.SDK_INT < 31 ||
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBtPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQ_BT);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_BT && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Izin Bluetooth diberikan.", Toast.LENGTH_SHORT).show();
        }
    }

    private void selectPrinter() {
        if (adapter == null) {
            toast("HP ini tidak memiliki Bluetooth.");
            return;
        }
        if (!hasConnectPermission()) {
            requestBtPermission();
            toast("Izinkan Bluetooth lalu tekan Pilih Printer lagi.");
            return;
        }
        if (!adapter.isEnabled()) {
            toast("Aktifkan Bluetooth terlebih dahulu.");
            return;
        }

        Set<BluetoothDevice> paired = adapter.getBondedDevices();
        if (paired == null || paired.isEmpty()) {
            toast("Belum ada printer yang dipasangkan. Pasangkan printer di Pengaturan Bluetooth Android.");
            return;
        }

        final List<BluetoothDevice> devices = new ArrayList<>(paired);
        String[] names = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            BluetoothDevice d = devices.get(i);
            String name = d.getName();
            names[i] = (name == null ? "Perangkat Bluetooth" : name) + "\n" + d.getAddress();
        }

        new AlertDialog.Builder(this)
                .setTitle("Pilih Printer")
                .setItems(names, (dialog, which) -> {
                    selectedDevice = devices.get(which);
                    String name = selectedDevice.getName();
                    String js = "javascript:document.getElementById('printerStatus').textContent=" +
                            quoteJs("Printer dipilih: " + (name == null ? selectedDevice.getAddress() : name));
                    web.evaluateJavascript(js, null);
                    toast("Printer dipilih.");
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void print(String text) {
        if (selectedDevice == null) {
            toast("Pilih printer Bluetooth terlebih dahulu.");
            selectPrinter();
            return;
        }
        if (!hasConnectPermission()) {
            requestBtPermission();
            return;
        }

        new Thread(() -> {
            BluetoothSocket socket = null;
            try {
                socket = selectedDevice.createRfcommSocketToServiceRecord(SPP_UUID);
                socket.connect();
                OutputStream out = socket.getOutputStream();

                out.write(new byte[]{0x1B, 0x40}); // initialize
                out.write(new byte[]{0x1B, 0x61, 0x00}); // left align
                out.write(formatFor58mm(text));
                out.write(new byte[]{0x0A,0x0A,0x0A,0x0A});
                out.write(new byte[]{0x1D,0x56,0x00}); // cut if supported
                out.flush();

                runOnUiThread(() -> toast("Struk berhasil dikirim ke printer."));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Gagal mencetak: " + e.getMessage()));
            } finally {
                if (socket != null) {
                    try { socket.close(); } catch (Exception ignored) {}
                }
            }
        }).start();
    }

    private byte[] formatFor58mm(String input) {
        String normalized = input
                .replace("×", "x")
                .replace("—", "-")
                .replace("–", "-")
                .replace("Rp", "Rp");
        String[] raw = normalized.split("\\n", -1);
        StringBuilder out = new StringBuilder();
        final int width = 32;
        for (String line : raw) {
            if (line.length() <= width) {
                out.append(line).append('\n');
            } else {
                int start = 0;
                while (start < line.length()) {
                    int end = Math.min(start + width, line.length());
                    out.append(line, start, end).append('\n');
                    start = end;
                }
            }
        }
        // Most ESC/POS thermal printers accept CP437 for basic Latin.
        return out.toString().getBytes(Charset.forName("CP437"));
    }

    private static String quoteJs(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n") + "'";
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    public class PrinterBridge {
        @JavascriptInterface public void selectPrinter() {
            runOnUiThread(MainActivity.this::selectPrinter);
        }

        @JavascriptInterface public void printReceipt(String text) {
            runOnUiThread(() -> print(text));
        }

        @JavascriptInterface public void testPrint() {
            runOnUiThread(() -> print(
                    "KASIR TOKO\n" +
                    "--------------------------------\n" +
                    "TES PRINTER\n" +
                    "Tes cetak berhasil.\n" +
                    "--------------------------------\n" +
                    "Terima kasih!"
            ));
        }

        @JavascriptInterface public void saveReceiptImage(String base64, String fileName) {
            runOnUiThread(() -> {
                try {
                    byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KASIR TOKO");
                        values.put(MediaStore.Images.Media.IS_PENDING, 1);
                    }
                    Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) throw new IOException("Tidak dapat membuat file Galeri");
                    try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                        if (stream == null) throw new IOException("Tidak dapat membuka file Galeri");
                        stream.write(bytes);
                    }
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        ContentValues done = new ContentValues();
                        done.put(MediaStore.Images.Media.IS_PENDING, 0);
                        getContentResolver().update(uri, done, null, null);
                    }
                    toast("Struk tersimpan di Galeri > Pictures/KASIR TOKO.");
                } catch (Exception e) {
                    toast("Gagal menyimpan ke Galeri: " + e.getMessage());
                }
            });
        }

        @JavascriptInterface public void shareWhatsApp(String phone, String message) {
            runOnUiThread(() -> {
                try {
                    String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
                    String url = "https://wa.me/" + digits + "?text=" + Uri.encode(message == null ? "" : message);
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                } catch (Exception e) {
                    try {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, message == null ? "" : message);
                        startActivity(Intent.createChooser(send, "Bagikan struk"));
                    } catch (Exception ex) {
                        toast("WhatsApp atau aplikasi berbagi tidak tersedia.");
                    }
                }
            });
        }
    }
}
