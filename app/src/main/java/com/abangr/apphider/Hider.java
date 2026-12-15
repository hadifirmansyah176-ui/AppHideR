package com.abangr.apphider;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

/** Hide engine: device owner (no root) first, root (su) as fallback. */
final class Hider {
    static DevicePolicyManager dpm(Context c) { return (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE); }
    static ComponentName admin(Context c) { return new ComponentName(c, AdminReceiver.class); }
    static boolean isDO(Context c) {
        try { return dpm(c).isDeviceOwnerApp(c.getPackageName()); } catch (Exception e) { return false; }
    }
    static void kill(Context c, String pkg) {
        try { ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).killBackgroundProcesses(pkg); } catch (Exception ignored) { }
    }
    /** Stops background processes (no root); a full force stop is only done when root is available. */
    static boolean stop(Context c, String pkg) {
        kill(c, pkg);
        return Shell.su("am force-stop " + pkg);
    }
    static boolean hide(Context c, String pkg, boolean on, boolean forceStop) {
        if (isDO(c)) {
            if (on && forceStop) kill(c, pkg);
            try { return dpm(c).setApplicationHidden(admin(c), pkg, on); } catch (Exception e) { return false; }
        }
        return on ? Shell.hide(pkg, forceStop) : Shell.unhide(pkg);
    }
}
