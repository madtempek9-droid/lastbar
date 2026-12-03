package com.lastbar.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    static final String[] TITLES = {"Izinkan tampil di atas aplikasi lain", "Izinkan notifikasi",
        "Jangan dibatasi baterai", "Cara memakai Lastbar"};
    static final String[] DESCS = {
        "Tanpa izin ini Lastbar tidak bisa muncul di layar. Cari Lastbar di daftar, lalu nyalakan.",
        "Notifikasi kecil dibutuhkan Android supaya Lastbar tetap berjalan di latar belakang.",
        "Pilih Tidak dibatasi untuk Lastbar. Kalau tidak, sebagian HP mematikan Lastbar sendiri.",
        "Tekan garis di tepi layar untuk membuka panel. Ketuk ikon untuk membuka aplikasi, tahan ikon untuk memilih posisi jendela. Layar miring memindahkan garis ke kanan."};
    static final String[] LABELS = {"Lastbar", "Notifikasi Lastbar", "Tanpa batasan baterai"};
    static final String[] ACTS = {"Buka pengaturan izin", "Buka pengaturan notifikasi", "Buka pengaturan baterai"};

    FrameLayout root;
    String phase = "";
    int step = 0;
    TextView runBtn, pickBtn;

    int dp(float v) { return Kit.dp(this, v); }

    LinearLayout.LayoutParams p(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        return lp;
    }

    TextView tv(String t, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView btn(String t, boolean primary) {
        TextView b = tv(t, 15, primary ? Kit.BG : Kit.TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), dp(13), dp(20), dp(13));
        GradientDrawable g = Kit.fill(this, primary ? 0xFFFFFFFF : 0x14FFFFFF, 24);
        if (!primary) g.setStroke(dp(1), 0x33FFFFFF);
        b.setBackground(g);
        b.setClickable(true);
        return b;
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().setStatusBarColor(Kit.BG);
        getWindow().setNavigationBarColor(Kit.BG);
        root = new FrameLayout(this);
        root.setBackgroundColor(Kit.BG);
        setContentView(root);
        if (Kit.done(this)) showHome(); else showSplash();
    }

    @Override protected void onResume() {
        super.onResume();
        if ("onb".equals(phase)) showOnb();
        else if ("home".equals(phase)) showHome();
    }

    @Override public void onBackPressed() {
        if ("onb".equals(phase) && step > 0) { step--; showOnb(); }
        else super.onBackPressed();
    }

    // ---------- Splash ----------
    void showSplash() {
        phase = "splash";
        root.removeAllViews();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        LinearLayout cap = new LinearLayout(this);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(dp(16), dp(16), dp(16), dp(16));
        cap.setBackground(Kit.glass(this, 31));
        for (int i = 0; i < 4; i++) {
            View t = new View(this);
            t.setBackground(Kit.fill(this, Kit.TILE[i], 9));
            t.setScaleX(0);
            t.setScaleY(0);
            t.animate().scaleX(1).scaleY(1).setStartDelay(250 + i * 130L).setDuration(420)
                .setInterpolator(new OvershootInterpolator(2f)).start();
            cap.addView(t, p(dp(30), dp(30), i > 0 ? 10 : 0, 0, 0, 0));
        }
        c.addView(cap, p(-2, -2, 0, 0, 0, 0));
        TextView w = tv("Lastbar", 34, Kit.TEXT, true);
        w.setLetterSpacing(.02f);
        w.setAlpha(0);
        w.setTranslationY(dp(14));
        w.animate().alpha(1).translationY(0).setStartDelay(1000).setDuration(500).start();
        c.addView(w, p(-2, -2, 0, 26, 0, 0));
        TextView sub = tv("Menyiapkan…", 14, Kit.MUTED, false);
        sub.setAlpha(0);
        sub.animate().alpha(1).setStartDelay(1500).setDuration(500).start();
        c.addView(sub, p(-2, -2, 0, 8, 0, 0));
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        root.postDelayed(() -> {
            if ("splash".equals(phase)) { step = 0; showOnb(); }
        }, 2900);
    }

    // ---------- Onboarding ----------
    boolean granted(int i) {
        if (i == 0) return Settings.canDrawOverlays(this);
        if (i == 1) return Build.VERSION.SDK_INT < 33
            || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        return ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
    }

    void act(int i) {
        if (i == 0) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else if (i == 1) {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        } else {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    @Override public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rc, perms, res);
        if (res.length > 0 && res[0] != PackageManager.PERMISSION_GRANTED) {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    View toggle(boolean on) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Kit.fill(this, on ? 0xFF3FA66B : 0x33FFFFFF, 13));
        View k = new View(this);
        k.setBackground(Kit.fill(this, 0xFFFFFFFF, 10));
        FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(dp(20), dp(20),
            (on ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL);
        kp.setMargins(dp(3), 0, dp(3), 0);
        f.addView(k, kp);
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(26)));
        return f;
    }

    View vis() {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER);
        card.setBackground(Kit.card(this, 18));
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        if (step < 3) {
            card.addView(tv(LABELS[step], 15, Kit.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(toggle(granted(step)));
        } else {
            View line = new View(this);
            line.setBackground(Kit.fill(this, 0xFFFFFFFF, 2));
            card.addView(line, p(dp(4), dp(76), 0, 0, 14, 0));
            LinearLayout cap = new LinearLayout(this);
            cap.setOrientation(LinearLayout.VERTICAL);
            cap.setPadding(dp(10), dp(10), dp(10), dp(2));
            cap.setBackground(Kit.glass(this, 20));
            for (int i = 0; i < 3; i++) {
                View t = new View(this);
                t.setBackground(Kit.fill(this, Kit.TILE[i], 12));
                cap.addView(t, p(dp(38), dp(38), 0, 0, 0, 8));
            }
            card.addView(cap);
        }
        return card;
    }

    void showOnb() {
        phase = "onb";
        root.removeAllViews();
        final boolean last = step == 3;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(32), dp(24), dp(20));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.addView(tv(TITLES[step], 26, Kit.TEXT, true));
        TextView d = tv(DESCS[step], 15, Kit.MUTED, false);
        d.setLineSpacing(0, 1.2f);
        c.addView(d, p(-1, -2, 0, 12, 0, 0));
        c.addView(vis(), p(-1, -2, 0, 28, 0, 0));
        if (!last) {
            boolean g = granted(step);
            TextView b = btn(g ? "Izin diberikan ✓" : ACTS[step], false);
            b.setEnabled(!g);
            b.setAlpha(g ? .6f : 1f);
            final int s = step;
            b.setOnClickListener(v -> act(s));
            c.addView(b, p(-1, -2, 0, 20, 0, 0));
        }
        sv.addView(c);
        page.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.addView(new View(this), new LinearLayout.LayoutParams(dp(90), 1));
        LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            View x = new View(this);
            x.setBackground(Kit.fill(this, i == step ? 0xFFFFFFFF : 0x40FFFFFF, 4));
            dots.addView(x, p(dp(i == step ? 18 : 8), dp(8), 3, 0, 3, 0));
        }
        f.addView(dots, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView next = btn(last ? "Mulai pakai" : "Lanjut", true);
        boolean ok = last || granted(step);
        next.setEnabled(ok);
        next.setAlpha(ok ? 1f : .4f);
        next.setOnClickListener(v -> {
            if (last) finishOnb(); else { step++; showOnb(); }
        });
        f.addView(next, new LinearLayout.LayoutParams(dp(110), -2));
        page.addView(f, p(-1, -2, 0, 12, 0, 0));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
    }

    void finishOnb() {
        Kit.sp(this).edit().putBoolean("done", true).apply();
        if (Settings.canDrawOverlays(this)) startForegroundService(new Intent(this, OverlayService.class));
        Toast.makeText(this, "Lastbar aktif", Toast.LENGTH_SHORT).show();
        showHome();
    }

    // ---------- Pengaturan ----------
    void refreshRun() {
        if (runBtn == null) return;
        boolean r = OverlayService.running;
        runBtn.setText(r ? "Hentikan Lastbar" : "Mulai Lastbar");
        runBtn.setTextColor(r ? Kit.TEXT : Kit.BG);
        GradientDrawable g = Kit.fill(this, r ? 0x14FFFFFF : 0xFFFFFFFF, 24);
        if (r) g.setStroke(dp(1), 0x33FFFFFF);
        runBtn.setBackground(g);
    }

    View seg(String label, String key, String[] names, String[] vals, String def) {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(tv(label, 13, Kit.MUTED, false));
        LinearLayout s = new LinearLayout(this);
        s.setBackground(Kit.fill(this, 0x14FFFFFF, 12));
        s.setPadding(dp(3), dp(3), dp(3), dp(3));
        final TextView[] tvs = new TextView[names.length];
        final Runnable paint = () -> {
            String cur = Kit.sp(this).getString(key, def);
            for (int i = 0; i < tvs.length; i++) {
                boolean on = vals[i].equals(cur);
                tvs[i].setTextColor(on ? Kit.BG : Kit.TEXT);
                tvs[i].setBackground(Kit.fill(this, on ? 0xFFFFFFFF : 0x00000000, 10));
            }
        };
        for (int i = 0; i < names.length; i++) {
            TextView t = tv(names[i], 14, Kit.TEXT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(8), dp(9), dp(8), dp(9));
            final String v = vals[i];
            t.setOnClickListener(x -> { Kit.sp(this).edit().putString(key, v).apply(); paint.run(); });
            tvs[i] = t;
            s.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        paint.run();
        w.addView(s, p(-1, -2, 0, 8, 0, 0));
        return w;
    }

    View seek(String label, String key, int min, int max, int def) {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        final TextView lab = tv(label + " · " + Kit.sp(this).getInt(key, def), 13, Kit.MUTED, false);
        w.addView(lab);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Kit.sp(this).getInt(key, def) - min);
        sb.setProgressTintList(ColorStateList.valueOf(0xFFFFFFFF));
        sb.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int pr, boolean user) {
                lab.setText(label + " · " + (pr + min));
                if (user) Kit.sp(MainActivity.this).edit().putInt(key, pr + min).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        w.addView(sb, p(-1, -2, 0, 6, 0, 0));
        return w;
    }

    View swatches() {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(tv("Warna garis", 13, Kit.MUTED, false));
        LinearLayout r = new LinearLayout(this);
        final View[] vs = new View[Kit.SWATCH.length];
        final Runnable paint = () -> {
            int cur = Kit.lc(this);
            for (int i = 0; i < vs.length; i++) {
                boolean on = Kit.SWATCH[i] == cur;
                GradientDrawable g = Kit.fill(this, Kit.SWATCH[i], 16);
                g.setStroke(dp(on ? 3 : 1), on ? 0xFF3D7BE0 : 0x33FFFFFF);
                vs[i].setBackground(g);
            }
        };
        for (int i = 0; i < vs.length; i++) {
            View v = new View(this);
            final int col = Kit.SWATCH[i];
            v.setOnClickListener(x -> { Kit.sp(this).edit().putInt("lc", col).apply(); paint.run(); });
            vs[i] = v;
            r.addView(v, p(dp(32), dp(32), 0, 0, 12, 0));
        }
        paint.run();
        w.addView(r, p(-2, -2, 0, 8, 0, 0));
        return w;
    }

    String label(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return pkg; }
    }

    LinearLayout cardBox() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Kit.card(this, 20));
        c.setPadding(dp(18), dp(18), dp(18), dp(18));
        return c;
    }

    void pickApps() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = Kit.launchables(this);
        final List<String> cur = Kit.apps(this);
        final String[] names = new String[l.size()];
        final String[] pk = new String[l.size()];
        final boolean[] chk = new boolean[l.size()];
        for (int i = 0; i < l.size(); i++) {
            pk[i] = l.get(i).activityInfo.packageName;
            names[i] = l.get(i).loadLabel(pm).toString();
            chk[i] = cur.contains(pk[i]);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Aplikasi di panel")
            .setMultiChoiceItems(names, chk, (d, w, c) -> chk[w] = c)
            .setPositiveButton("Simpan", (d, w) -> {
                List<String> keep = new ArrayList<>();
                for (String x : cur) {
                    int idx = Arrays.asList(pk).indexOf(x);
                    if (idx >= 0 && chk[idx]) keep.add(x);
                }
                for (int i = 0; i < pk.length; i++) if (chk[i] && !keep.contains(pk[i])) keep.add(pk[i]);
                Kit.setApps(this, keep);
                if (pickBtn != null) pickBtn.setText("Pilih aplikasi (" + keep.size() + ")");
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    void reorder() {
        final List<String> l = new ArrayList<>(Kit.apps(this));
        final PackageManager pm = getPackageManager();
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            box.removeAllViews();
            for (int i = 0; i < l.size(); i++) {
                final int k = i;
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                ImageView ic = new ImageView(this);
                try { ic.setImageDrawable(pm.getApplicationIcon(l.get(i))); } catch (Exception ignored) {}
                row.addView(ic, p(dp(36), dp(36), 0, 0, 12, 0));
                row.addView(tv(label(l.get(i)), 15, Kit.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
                TextView up = tv("▲", 18, Kit.TEXT, true);
                up.setPadding(dp(14), dp(10), dp(14), dp(10));
                up.setOnClickListener(v -> { if (k > 0) { Collections.swap(l, k, k - 1); draw[0].run(); } });
                TextView dn = tv("▼", 18, Kit.TEXT, true);
                dn.setPadding(dp(14), dp(10), dp(6), dp(10));
                dn.setOnClickListener(v -> { if (k < l.size() - 1) { Collections.swap(l, k, k + 1); draw[0].run(); } });
                row.addView(up);
                row.addView(dn);
                box.addView(row);
            }
        };
        draw[0].run();
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Urutan ikon")
            .setView(sv)
            .setPositiveButton("Simpan", (d, w) -> Kit.setApps(this, l))
            .setNegativeButton("Batal", null)
            .show();
    }

    void pickOne(String title, Consumer<String> cb) {
        final List<ResolveInfo> l = Kit.launchables(this);
        PackageManager pm = getPackageManager();
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = l.get(i).loadLabel(pm).toString();
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setItems(names, (d, w) -> cb.accept(l.get(w).activityInfo.packageName))
            .setNegativeButton("Batal", null)
            .show();
    }

    void addPair() {
        pickOne("Aplikasi di kiri", a -> pickOne("Aplikasi di kanan", b -> {
            if (a.equals(b)) {
                Toast.makeText(this, "Pilih dua aplikasi yang berbeda", Toast.LENGTH_SHORT).show();
                return;
            }
            List<String[]> l = Kit.pairs(this);
            l.add(new String[]{a, b});
            Kit.setPairs(this, l);
            showHome();
        }));
    }

    void showHome() {
        phase = "home";
        root.removeAllViews();
        ScrollView sv = new ScrollView(this);
        LinearLayout pg = new LinearLayout(this);
        pg.setOrientation(LinearLayout.VERTICAL);
        pg.setPadding(dp(20), dp(24), dp(20), dp(32));
        pg.addView(tv("Lastbar", 28, Kit.TEXT, true));
        pg.addView(tv("Pengaturan", 14, Kit.MUTED, false));
        runBtn = btn("", true);
        refreshRun();
        runBtn.setOnClickListener(v -> {
            if (OverlayService.running) {
                Kit.sp(this).edit().putBoolean("on", false).apply();
                stopService(new Intent(this, OverlayService.class));
            } else if (Settings.canDrawOverlays(this)) {
                startForegroundService(new Intent(this, OverlayService.class));
            } else { step = 0; showOnb(); return; }
            runBtn.postDelayed(this::refreshRun, 500);
        });
        pg.addView(runBtn, p(-1, -2, 0, 18, 0, 0));

        // Tampilan
        LinearLayout card = cardBox();
        card.addView(seg("Posisi", "pos", new String[]{"Tengah", "Atas"}, new String[]{"mid", "up"}, "mid"));
        card.addView(seek("Tebal garis", "lh", 2, 12, 4), p(-1, -2, 0, 18, 0, 0));
        card.addView(seek("Panjang garis", "ll", 40, 240, 90), p(-1, -2, 0, 18, 0, 0));
        card.addView(swatches(), p(-1, -2, 0, 18, 0, 0));
        card.addView(seek("Ukuran ikon", "icon", 36, 64, 46), p(-1, -2, 0, 18, 0, 0));
        pg.addView(card, p(-1, -2, 0, 18, 0, 0));

        // Aplikasi
        LinearLayout ac = cardBox();
        ac.addView(tv("Aplikasi di panel", 16, Kit.TEXT, true));
        pickBtn = btn("Pilih aplikasi (" + Kit.apps(this).size() + ")", false);
        pickBtn.setOnClickListener(v -> pickApps());
        ac.addView(pickBtn, p(-1, -2, 0, 12, 0, 0));
        TextView ord = btn("Atur urutan ikon", false);
        ord.setOnClickListener(v -> reorder());
        ac.addView(ord, p(-1, -2, 0, 10, 0, 0));
        pg.addView(ac, p(-1, -2, 0, 14, 0, 0));

        // Pasangan aplikasi
        LinearLayout pc = cardBox();
        pc.addView(tv("Pasangan aplikasi", 16, Kit.TEXT, true));
        pc.addView(tv("Satu ketuk di panel membuka dua aplikasi berdampingan: kiri dan kanan.", 13, Kit.MUTED, false),
            p(-1, -2, 0, 6, 0, 0));
        final List<String[]> prs = Kit.pairs(this);
        for (int i = 0; i < prs.size(); i++) {
            final int k = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(tv(label(prs.get(i)[0]) + "  +  " + label(prs.get(i)[1]), 14, Kit.TEXT, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
            TextView x = tv("✕", 18, Kit.MUTED, true);
            x.setPadding(dp(12), dp(6), dp(4), dp(6));
            x.setOnClickListener(v -> { prs.remove(k); Kit.setPairs(this, prs); showHome(); });
            row.addView(x);
            pc.addView(row, p(-1, -2, 0, 10, 0, 0));
        }
        TextView add = btn("Tambah pasangan", false);
        add.setOnClickListener(v -> addPair());
        pc.addView(add, p(-1, -2, 0, 14, 0, 0));
        pc.addView(seg("Buka sebagai jendela baru", "pairnew", new String[]{"Ya", "Tidak"},
            new String[]{"yes", "no"}, "yes"), p(-1, -2, 0, 18, 0, 0));
        pg.addView(pc, p(-1, -2, 0, 14, 0, 0));

        // Perilaku
        LinearLayout bc = cardBox();
        bc.addView(seg("Tutup panel setelah membuka aplikasi", "autoclose", new String[]{"Tidak", "Ya"},
            new String[]{"no", "yes"}, "no"));
        bc.addView(seg("Jalan otomatis saat HP menyala", "auto", new String[]{"Ya", "Tidak"},
            new String[]{"yes", "no"}, "yes"), p(-1, -2, 0, 18, 0, 0));
        boolean uo = Kit.usageOk(this);
        bc.addView(tv(uo ? "Titik aplikasi aktif: nyala ✓" : "Titik aplikasi aktif: belum nyala", 14,
            uo ? 0xFF5BE0B0 : 0xFFD98A2B, true), p(-1, -2, 0, 18, 0, 0));
        bc.addView(tv("Titik kecil di bawah ikon menandakan aplikasi yang sedang tampil di layar. Butuh izin Akses Penggunaan.",
            13, Kit.MUTED, false), p(-1, -2, 0, 6, 0, 0));
        if (!uo) {
            TextView ub = btn("Beri Akses Penggunaan", false);
            ub.setOnClickListener(v -> {
                try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            });
            bc.addView(ub, p(-1, -2, 0, 12, 0, 0));
        }
        pg.addView(bc, p(-1, -2, 0, 14, 0, 0));

        // Jendela mengambang
        boolean ff = getPackageManager().hasSystemFeature("android.software.freeform_window_management");
        LinearLayout fc = cardBox();
        fc.addView(tv(ff ? "Jendela mengambang: didukung ✓" : "Jendela mengambang: belum aktif", 15,
            ff ? 0xFF5BE0B0 : 0xFFD98A2B, true));
        TextView ex = tv("Android hanya menampilkan aplikasi lain sebagai jendela kecil jika mode jendela bebas menyala. "
            + "Di Opsi Pengembang, nyalakan \"Paksa aktivitas dapat diubah ukurannya\" dan \"Aktifkan jendela mode bebas\", "
            + "lalu mulai ulang HP. Tanpa itu, aplikasi terbuka layar penuh.", 13, Kit.MUTED, false);
        ex.setLineSpacing(0, 1.15f);
        fc.addView(ex, p(-1, -2, 0, 8, 0, 0));
        TextView dev = btn("Buka Opsi Pengembang", false);
        dev.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        fc.addView(dev, p(-1, -2, 0, 14, 0, 0));
        pg.addView(fc, p(-1, -2, 0, 14, 0, 0));

        TextView again = btn("Ulangi intro dan panduan", false);
        again.setOnClickListener(v -> {
            Kit.sp(this).edit().putBoolean("done", false).apply();
            step = 0;
            showSplash();
        });
        pg.addView(again, p(-1, -2, 0, 14, 0, 0));
        sv.addView(pg);
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    }
}
