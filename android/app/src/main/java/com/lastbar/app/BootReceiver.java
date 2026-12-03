package com.lastbar.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        if (Kit.sp(c).getBoolean("on", false) && "yes".equals(Kit.sp(c).getString("auto", "yes"))
            && Settings.canDrawOverlays(c)) {
            c.startForegroundService(new Intent(c, OverlayService.class));
        }
    }
}
