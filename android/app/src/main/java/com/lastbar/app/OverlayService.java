package com.lastbar.app;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class OverlayService extends Service {
    static final String CH = "lastbar", STOP = "com.lastbar.app.STOP";
    WindowManager wm;
    FrameLayout bar;
    ScrollView drawer;
    WindowManager.LayoutParams barLp, drawerLp;
    boolean open = false;

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }

    int edge() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
            ? Gravity.END : Gravity.START;
    }

    WindowManager.LayoutParams lp(int w, int h) {
        return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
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
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (bar == null && Settings.canDrawOverlays(this)) buildBar();
        return START_STICKY;
    }

    void buildBar() {
        bar = new FrameLayout(this);
        View line = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE);
        g.setCornerRadius(dp(2));
        line.setBackground(g);
        bar.addView(line, new FrameLayout.LayoutParams(dp(4), dp(90), Gravity.CENTER));
        bar.setOnClickListener(v -> toggle());
        barLp = lp(dp(28), dp(110));
        barLp.gravity = edge() | Gravity.CENTER_VERTICAL;
        wm.addView(bar, barLp);
    }

    void toggle() {
        if (open) { wm.removeView(drawer); open = false; return; }
        if (drawer == null) buildDrawer();
        wm.addView(drawer, drawerLp);
        open = true;
    }

    void buildDrawer() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> all = pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(all, new ResolveInfo.DisplayNameComparator(pm));
        List<ResolveInfo> apps = new ArrayList<>();
        for (ResolveInfo r : all)
            if (!r.activityInfo.packageName.equals(getPackageName())) apps.add(r);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(2));
        for (ResolveInfo r : apps) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(r.loadIcon(pm));
            iv.setContentDescription(r.loadLabel(pm));
            final String pkg = r.activityInfo.packageName;
            iv.setOnClickListener(v -> launch(pkg));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(48), dp(48));
            p.bottomMargin = dp(10);
            col.addView(iv, p);
        }
        drawer = new ScrollView(this);
        drawer.setVerticalScrollBarEnabled(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xDD1D1E21);
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), 0x40FFFFFF);
        drawer.setBackground(bg);
        drawer.addView(col);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.7f);
        drawerLp = lp(dp(72), Math.min(dp(apps.size() * 58 + 14), maxH));
        drawerLp.gravity = edge() | Gravity.CENTER_VERTICAL;
        drawerLp.x = dp(34);
    }

    void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        DisplayMetrics m = getResources().getDisplayMetrics();
        boolean land = m.widthPixels > m.heightPixels;
        int w = (int) (m.widthPixels * (land ? .4f : .66f));
        int h = (int) (m.heightPixels * (land ? .64f : .4f));
        int l = Math.min((int) (m.widthPixels * .2f), m.widthPixels - w);
        int t = (int) (m.heightPixels * .09f);
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setLaunchBounds(new Rect(l, t, l + w, t + h));
        startActivity(i, o.toBundle());
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (bar == null) return;
        boolean was = open;
        if (open) { wm.removeView(drawer); open = false; }
        drawer = null;
        barLp.gravity = edge() | Gravity.CENTER_VERTICAL;
        wm.updateViewLayout(bar, barLp);
        if (was) toggle();
    }

    @Override public void onDestroy() {
        try { if (open) wm.removeView(drawer); } catch (Exception ignored) {}
        try { if (bar != null) wm.removeView(bar); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
