package com.sarathifoods.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * sfprint:choose            pick and remember a paired printer
 * sfprint:COPIES,BASE64     print ESC/POS data on the remembered printer
 */
@SuppressLint("MissingPermission")
public class PrintActivity extends Activity {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final int REQ_PERM = 1, REQ_ON = 2;
    private byte[] data;
    private int copies = 1;
    private BluetoothAdapter adapter;
    private SharedPreferences prefs;
    private AlertDialog dialog;
    private boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("printer", MODE_PRIVATE);
        BluetoothManager m = getSystemService(BluetoothManager.class);
        adapter = m == null ? null : m.getAdapter();
        String s = getIntent().getData() == null ? "" : getIntent().getData().getEncodedSchemeSpecificPart();
        if (!"choose".equals(s)) {
            int c = s.indexOf(',');
            try {
                copies = Math.max(1, Math.min(5, Integer.parseInt(s.substring(0, c))));
                data = Base64.decode(s.substring(c + 1), Base64.DEFAULT);
            } catch (RuntimeException e) { end(getString(R.string.bad)); return; }
        }
        if (adapter == null) { end(getString(R.string.no_bt)); return; }
        ready();
    }

    private void ready() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQ_PERM);
            return;
        }
        if (!adapter.isEnabled()) { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ON); return; }
        String saved = prefs.getString("address", null);
        if (data != null && saved != null)
            for (BluetoothDevice d : adapter.getBondedDevices()) if (d.getAddress().equals(saved)) { print(d); return; }
        choose();
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) ready(); else end(getString(R.string.denied));
    }

    @Override protected void onActivityResult(int r, int code, Intent i) {
        if (r == REQ_ON) { if (code == RESULT_OK) ready(); else end(getString(R.string.no_bt)); }
    }

    private static String name(BluetoothDevice d) { return d.getName() == null ? d.getAddress() : d.getName(); }

    private void choose() {
        List<BluetoothDevice> list = new ArrayList<>(adapter.getBondedDevices());
        AlertDialog.Builder b = new AlertDialog.Builder(this).setOnCancelListener(x -> finish())
            .setNegativeButton(R.string.cancel, (x, w) -> finish())
            .setNeutralButton(R.string.open_bt, (x, w) -> { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); finish(); });
        if (list.isEmpty()) b.setMessage(R.string.none);
        else {
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) names[i] = name(list.get(i));
            b.setTitle(R.string.choose).setItems(names, (x, w) -> {
                BluetoothDevice d = list.get(w);
                prefs.edit().putString("address", d.getAddress()).apply();
                if (data == null) end(getString(R.string.saved) + ": " + name(d)); else print(d);
            });
        }
        show(b);
    }

    private void print(BluetoothDevice d) {
        if (busy) return;
        busy = true;
        show(new AlertDialog.Builder(this).setMessage(R.string.printing).setCancelable(false));
        new Thread(() -> {
            boolean ok = false;
            BluetoothSocket s = null;
            try {
                s = connect(d);
                OutputStream o = s.getOutputStream();
                for (int c = 0; c < copies; c++)
                    for (int i = 0; i < data.length; i += 512) {
                        o.write(data, i, Math.min(512, data.length - i));
                        o.flush();
                        Thread.sleep(12); // small printers have small buffers
                    }
                Thread.sleep(1200); // let the last lines leave before closing
                ok = true;
            } catch (IOException | InterruptedException | RuntimeException ignored) {
            } finally { close(s); }
            boolean done = ok;
            runOnUiThread(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                if (done) end(getString(R.string.sent)); else failed(d);
            });
        }).start();
    }

    private BluetoothSocket connect(BluetoothDevice d) throws IOException {
        BluetoothSocket s = d.createRfcommSocketToServiceRecord(SPP);
        try { s.connect(); return s; } catch (IOException e) { close(s); }
        s = d.createInsecureRfcommSocketToServiceRecord(SPP); // printers without a secure link
        try { s.connect(); return s; } catch (IOException e) { close(s); throw e; }
    }

    private static void close(BluetoothSocket s) { if (s != null) try { s.close(); } catch (IOException ignored) { } }

    private void failed(BluetoothDevice d) {
        show(new AlertDialog.Builder(this).setMessage(getString(R.string.failed, name(d))).setOnCancelListener(x -> finish())
            .setPositiveButton(R.string.retry, (x, w) -> print(d))
            .setNeutralButton(R.string.other, (x, w) -> choose())
            .setNegativeButton(R.string.cancel, (x, w) -> finish()));
    }

    private void show(AlertDialog.Builder b) { if (dialog != null) dialog.dismiss(); dialog = b.create(); dialog.show(); }
    private void end(String msg) { Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_LONG).show(); finish(); }
    @Override protected void onDestroy() { if (dialog != null) dialog.dismiss(); super.onDestroy(); }
}
