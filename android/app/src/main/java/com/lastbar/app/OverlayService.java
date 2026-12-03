package com.lastbar.app;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public class OverlayService extends Service {
    static final String CH = "lastbar", STOP = "com.lastbar.app.STOP";
    static volatile boolean running = false;

    WindowManager wm;
    FrameLayout bar;
    ScrollView drawer;
    LinearLayout chooser;
    boolean open = false;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable rebuild = new Runnable() {
        @Override public void run() {
            if (bar == null) return;
            closeDrawer(false);
            buildBar(false);
        }
    };
    final SharedPreferences.OnSharedPreferenceChangeListener pl =
        new SharedPreferences.OnSharedPreferenceChangeListener() {
            @Override public void onSharedPreferenceChanged(SharedPreferences p, String k) {
                if ("pos".equals(k) || "lh".equals(k) || "ll".equals(k) || "lc".equals(k)) {
                    h.removeCallbacks(rebuild);
                    h.postDelayed(rebuild, 120);
                }
            }
        };

    int dp(float v) { return Kit.dp(this, v); }

    int edge() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
            ? Gravity.END : Gravity.START;
    }

    WindowManager.LayoutParams lp(int w, int hh) {
        return new WindowManager.LayoutParams(w, hh, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
    }

    void place(WindowManager.LayoutParams p, int x) {
        boolean up = "up".equals(Kit.pos(this));
        p.gravity = edge() | (up ? Gravity.TOP : Gravity.CENTER_VERTICAL);
        p.x = x;
        p.y = up ? dp(60) : 0;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "Lastbar", NotificationManager.IMPORTANCE_MIN));
        PendingIntent stop = PendingIntent.getService(this, 0,
            new Intent(this, OverlayService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CH)
            .setContentTitle("Lastbar aktif")
            .setContentText("Ketuk garis di tepi layar untuk membuka aplikasi")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .addAction(new Notification.Action.Builder(null, "Hentikan", stop).build())
            .build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else
            startForeground(1, n);
        Kit.sp(this).registerOnSharedPreferenceChangeListener(pl);
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && STOP.equals(i.getAction())) {
            Kit.sp(this).edit().putBoolean("on", false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        Kit.sp(this).edit().putBoolean("on", true).apply();
        if (bar == null) buildBar(true);
        return START_STICKY;
    }

    void rm(View v) { try { wm.removeView(v); } catch (Exception ignored) {} }

    void buildBar(boolean anim) {
        if (bar != null) { rm(bar); bar = null; }
        int lh = Kit.lh(this), ll = Kit.ll(this);
        bar = new FrameLayout(this);
        View line = new View(this);
        line.setBackground(Kit.fill(this, Kit.lc(this), lh / 2f));
        bar.addView(line, new FrameLayout.LayoutParams(dp(lh), dp(ll), Gravity.CENTER));
        bar.setOnClickListener(v -> toggle());
        WindowManager.LayoutParams p = lp(dp(28), dp(ll + 24));
        place(p, 0);
        wm.addView(bar, p);
        if (anim) {
            bar.setAlpha(0);
            bar.setTranslationX((edge() == Gravity.START ? -1 : 1) * dp(16));
            bar.animate().alpha(1).translationX(0).setDuration(450)
                .setInterpolator(new OvershootInterpolator(1.2f)).start();
        }
    }

    void toggle() {
        if (open) closeDrawer(true); else openDrawer();
    }

    void openDrawer() {
        PackageManager pm = getPackageManager();
        int is = dp(Kit.icon(this));
        Set<String> act = Kit.usageOk(this) ? Kit.active(this) : new HashSet<String>();
        final boolean autoClose = "yes".equals(Kit.sp(this).getString("autoclose", "no"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(2));
        int n = 0;
        for (final String pkg : Kit.apps(this)) {
            if (pm.getLaunchIntentForPackage(pkg) == null) continue;
            ImageView iv = new ImageView(this);
            try { iv.setImageDrawable(pm.getApplicationIcon(pkg)); }
            catch (PackageManager.NameNotFoundException e) { continue; }
            iv.setOnClickListener(v -> {
                launch(pkg, "float", false);
                if (autoClose) closeDrawer(true);
            });
            iv.setOnLongClickListener(v -> { chooser(pkg); return true; });
            FrameLayout w = new FrameLayout(this);
            w.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            if (act.contains(pkg)) {
                View dot = new View(this);
                dot.setBackground(Kit.fill(this, 0xFFFFFFFF, 2.5f));
                w.addView(dot, new FrameLayout.LayoutParams(dp(5), dp(5), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            }
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(is, is + dp(8));
            wp.bottomMargin = dp(4);
            col.addView(w, wp);
            n++;
        }
        for (final String[] pr : Kit.pairs(this)) {
            if (pm.getLaunchIntentForPackage(pr[0]) == null || pm.getLaunchIntentForPackage(pr[1]) == null) continue;
            FrameLayout t = new FrameLayout(this);
            t.setBackground(Kit.fill(this, 0x24FFFFFF, 14));
            int s2 = (int) (is * .58f);
            try {
                ImageView a1 = new ImageView(this);
                a1.setImageDrawable(pm.getApplicationIcon(pr[0]));
                t.addView(a1, new FrameLayout.LayoutParams(s2, s2, Gravity.TOP | Gravity.START));
                ImageView b1 = new ImageView(this);
                b1.setImageDrawable(pm.getApplicationIcon(pr[1]));
                t.addView(b1, new FrameLayout.LayoutParams(s2, s2, Gravity.BOTTOM | Gravity.END));
            } catch (PackageManager.NameNotFoundException e) { continue; }
            t.setOnClickListener(v -> {
                launchPair(pr[0], pr[1]);
                if (autoClose) closeDrawer(true);
            });
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(is, is);
            tp.bottomMargin = dp(12);
            col.addView(t, tp);
            n++;
        }
        TextView gear = new TextView(this);
        gear.setText("⚙");
        gear.setTextSize(22);
        gear.setTextColor(Kit.TEXT);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(Kit.fill(this, 0x24FFFFFF, 14));
        gear.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(is, is);
        gp.bottomMargin = dp(12);
        col.addView(gear, gp);
        n++;

        DisplayMetrics m = getResources().getDisplayMetrics();
        boolean land = m.widthPixels > m.heightPixels;
        int maxH = land ? Math.min((int) (m.heightPixels * .72f), dp(260))
                        : Math.min((int) (m.heightPixels * .62f), dp(440));
        int hh = Math.min(dp(14) + n * (is + dp(12)), maxH);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setBackground(Kit.glass(this, 26));
        sv.addView(col);
        WindowManager.LayoutParams p = lp(is + dp(24), hh);
        place(p, dp(34));
        wm.addView(sv, p);
        drawer = sv;
        open = true;

        sv.setPivotX(edge() == Gravity.START ? 0 : p.width);
        sv.setPivotY(hh / 2f);
        sv.setScaleX(.8f);
        sv.setScaleY(.8f);
        sv.setAlpha(0);
        sv.animate().scaleX(1).scaleY(1).alpha(1).setDuration(260)
            .setInterpolator(new OvershootInterpolator(1.1f)).start();
        for (int i = 0; i < col.getChildCount(); i++) {
            View c = col.getChildAt(i);
            c.setAlpha(0);
            c.setScaleX(.6f);
            c.setScaleY(.6f);
            c.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(i * 16L).setDuration(260)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        }
    }

    void closeDrawer(boolean anim) {
        dismissChooser();
        open = false;
        if (drawer == null) return;
        final View d = drawer;
        drawer = null;
        if (anim) {
            d.animate().alpha(0).scaleX(.9f).scaleY(.9f).setDuration(140)
                .withEndAction(() -> rm(d)).start();
        } else {
            rm(d);
        }
    }

    void dismissChooser() {
        if (chooser != null) { rm(chooser); chooser = null; }
    }

    void chooser(final String pkg) {
        dismissChooser();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        c.setBackground(Kit.glass(this, 20));
        String[][] opts = {{"Setengah kiri", "left"}, {"Setengah kanan", "right"},
            {"Jendela mengambang", "float"}, {"Jendela baru (paksa)", "force"}, {"Layar penuh", "full"}};
        for (final String[] o : opts) {
            TextView t = new TextView(this);
            t.setText(o[0]);
            t.setTextSize(15);
            t.setTextColor(Kit.TEXT);
            t.setPadding(dp(16), dp(12), dp(16), dp(12));
            t.setOnClickListener(v -> { dismissChooser(); launch(pkg, o[1], false); });
            c.addView(t);
        }
        c.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_OUTSIDE) dismissChooser();
            return false;
        });
        WindowManager.LayoutParams p = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT);
        p.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        place(p, dp(34) + dp(Kit.icon(this)) + dp(24) + dp(8));
        wm.addView(c, p);
        chooser = c;
    }

    void launchPair(final String a, final String b) {
        final boolean multi = "yes".equals(Kit.sp(this).getString("pairnew", "yes"));
        launch(a, "left", multi);
        h.postDelayed(() -> launch(b, "right", multi), 450);
    }

    void launch(String pkg, String mode, boolean multi) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if ("force".equals(mode) || multi) i.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        DisplayMetrics m = getResources().getDisplayMetrics();
        int W = m.widthPixels, H = m.heightPixels;
        boolean land = W > H;
        Rect r = null;
        if ("left".equals(mode)) r = new Rect(0, 0, W / 2, H);
        else if ("right".equals(mode)) r = new Rect(W / 2, 0, W, H);
        else if ("float".equals(mode) || "force".equals(mode)) {
            int w = (int) (W * (land ? .4f : .66f)), hh = (int) (H * (land ? .64f : .4f));
            int l = Math.min((int) (W * .2f), W - w), t = (int) (H * .09f);
            r = new Rect(l, t, l + w, t + hh);
        }
        ActivityOptions o = ActivityOptions.makeBasic();
        if (r != null) {
            o.setLaunchBounds(r);
            try {
                ActivityOptions.class.getMethod("setLaunchWindowingMode", int.class).invoke(o, 5);
            } catch (Throwable ignored) {}
        }
        try { startActivity(i, o.toBundle()); }
        catch (Exception e) { Toast.makeText(this, "Gagal membuka aplikasi", Toast.LENGTH_SHORT).show(); }
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (bar == null) return;
        closeDrawer(false);
        buildBar(false);
    }

    @Override public void onDestroy() {
        running = false;
        Kit.sp(this).unregisterOnSharedPreferenceChangeListener(pl);
        h.removeCallbacks(rebuild);
        closeDrawer(false);
        if (bar != null) { rm(bar); bar = null; }
        super.onDestroy();
    }
}
