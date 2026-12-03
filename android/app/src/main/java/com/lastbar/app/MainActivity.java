package com.lastbar.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    Button bOverlay, bNotif, bBatt, bStart, bStop;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    Button btn(LinearLayout p, String t) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        p.addView(b, lp);
        return b;
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        root.setBackgroundColor(0xFF0D0E10);
        TextView h = new TextView(this);
        h.setText("Lastbar");
        h.setTextSize(28);
        h.setTextColor(Color.WHITE);
        root.addView(h);
        TextView d = new TextView(this);
        d.setText("Beri 3 izin di bawah, lalu tekan Mulai. Garis akan muncul di tepi layar.");
        d.setTextColor(0xFF9A9EA6);
        root.addView(d);

        bOverlay = btn(root, "");
        bOverlay.setOnClickListener(v -> startActivity(new Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        bNotif = btn(root, "");
        bNotif.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        });
        bBatt = btn(root, "");
        bBatt.setOnClickListener(v -> startActivity(
            new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        bStart = btn(root, "Mulai Lastbar");
        bStart.setOnClickListener(v -> {
            startForegroundService(new Intent(this, OverlayService.class));
            Toast.makeText(this, "Lastbar aktif", Toast.LENGTH_SHORT).show();
        });
        bStop = btn(root, "Hentikan Lastbar");
        bStop.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean ov = Settings.canDrawOverlays(this);
        boolean nt = Build.VERSION.SDK_INT < 33
            || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean bt = ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        bOverlay.setText((ov ? "✓ " : "") + "Izinkan tampil di atas aplikasi lain");
        bNotif.setText((nt ? "✓ " : "") + "Izinkan notifikasi");
        bBatt.setText((bt ? "✓ " : "") + "Jangan dibatasi baterai");
        bStart.setEnabled(ov);
    }
}
