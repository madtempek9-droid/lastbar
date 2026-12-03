package com.lastbar.app;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable;
import android.os.Process;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Kit {
    static final int BG = 0xFF0D0E10, TEXT = 0xFFF2F3F5, MUTED = 0xFF9A9EA6;
    static final int[] TILE = {0xFF3FA66B, 0xFF3D7BE0, 0xFFC4455D, 0xFFD98A2B};
    static final int[] SWATCH = {0xFFFFFFFF, 0xFFD0D3D9, 0xFF5BE0B0, 0xFF6AA8FF, 0xFFFF6B8A};

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("lastbar", Context.MODE_PRIVATE); }
    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + .5f); }
    static String pos(Context c) { return sp(c).getString("pos", "mid"); }
    static int lh(Context c) { return sp(c).getInt("lh", 4); }
    static int ll(Context c) { return sp(c).getInt("ll", 90); }
    static int lc(Context c) { return sp(c).getInt("lc", 0xFFFFFFFF); }
    static int icon(Context c) { return sp(c).getInt("icon", 46); }
    static boolean done(Context c) { return sp(c).getBoolean("done", false); }

    static GradientDrawable fill(Context c, int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, r));
        return g;
    }

    static GradientDrawable card(Context c, float r) {
        GradientDrawable g = fill(c, 0x14FFFFFF, r);
        g.setStroke(dp(c, 1), 0x26FFFFFF);
        return g;
    }

    static GradientDrawable glass(Context c, float r) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xE62E2F34, 0xE61A1B1E, 0xE6242529});
        g.setCornerRadius(dp(c, r));
        g.setStroke(dp(c, 1), 0x40FFFFFF);
        return g;
    }

    static List<ResolveInfo> launchables(Context c) {
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> all = pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        List<ResolveInfo> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : all) {
            String p = r.activityInfo.packageName;
            if (!p.equals(c.getPackageName()) && seen.add(p)) out.add(r);
        }
        Collections.sort(out, new ResolveInfo.DisplayNameComparator(pm));
        return out;
    }

    static List<String> apps(Context c) {
        String s = sp(c).getString("apps", null);
        List<String> out = new ArrayList<>();
        if (s != null) {
            for (String p : s.split(",")) if (!p.isEmpty()) out.add(p);
            return out;
        }
        PackageManager pm = c.getPackageManager();
        Intent[] its = {
            new Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
        };
        for (Intent i : its) {
            ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null && r.activityInfo != null) {
                String p = r.activityInfo.packageName;
                if (!p.equals("android") && !p.equals(c.getPackageName()) && !out.contains(p)
                    && pm.getLaunchIntentForPackage(p) != null) out.add(p);
            }
        }
        if (out.isEmpty()) {
            for (ResolveInfo r : launchables(c)) {
                out.add(r.activityInfo.packageName);
                if (out.size() >= 6) break;
            }
        }
        return out;
    }

    static void setApps(Context c, List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String p : l) { if (sb.length() > 0) sb.append(','); sb.append(p); }
        sp(c).edit().putString("apps", sb.toString()).apply();
    }

    static List<String[]> pairs(Context c) {
        List<String[]> out = new ArrayList<>();
        for (String e : sp(c).getString("pairs", "").split(",")) {
            String[] x = e.split("\\|");
            if (x.length == 2 && !x[0].isEmpty() && !x[1].isEmpty()) out.add(x);
        }
        return out;
    }

    static void setPairs(Context c, List<String[]> l) {
        StringBuilder sb = new StringBuilder();
        for (String[] x : l) { if (sb.length() > 0) sb.append(','); sb.append(x[0]).append('|').append(x[1]); }
        sp(c).edit().putString("pairs", sb.toString()).apply();
    }

    @SuppressWarnings("deprecation")
    static boolean usageOk(Context c) {
        try {
            AppOpsManager a = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            return a.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    static Set<String> active(Context c) {
        Set<String> out = new HashSet<>();
        try {
            UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents e = u.queryEvents(now - 6 * 3600 * 1000L, now);
            UsageEvents.Event ev = new UsageEvents.Event();
            Map<String, Integer> last = new HashMap<>();
            while (e.hasNextEvent()) {
                e.getNextEvent(ev);
                int t = ev.getEventType();
                if (t == UsageEvents.Event.MOVE_TO_FOREGROUND || t == UsageEvents.Event.MOVE_TO_BACKGROUND)
                    last.put(ev.getPackageName(), t);
            }
            for (Map.Entry<String, Integer> en : last.entrySet())
                if (en.getValue() == UsageEvents.Event.MOVE_TO_FOREGROUND) out.add(en.getKey());
        } catch (Exception ignored) {}
        return out;
    }
}
