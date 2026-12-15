package com.abangr.apphider;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class AppLockService extends AccessibilityService {
    private static final Map<String, Long> unl = new HashMap<>();
    static synchronized void unlock(String pkg) { unl.put(pkg, System.currentTimeMillis()); }
    static synchronized void clear() { unl.clear(); }
    static synchronized boolean ok(String pkg, int mode) {
        Long t = unl.get(pkg);
        return t != null && (mode != 2 || System.currentTimeMillis() - t < 60000);
    }

    private Prefs prefs;
    private String last = "";
    private final Set<String> ime = new HashSet<>();

    static boolean enabled(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    @Override protected void onServiceConnected() {
        prefs = new Prefs(this);
        InputMethodManager m = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        for (InputMethodInfo i : m.getInputMethodList()) ime.add(i.getPackageName());
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { clear(); last = ""; }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || ime.contains(pkg)) return;
        if (prefs == null) prefs = new Prefs(this);
        int mode = prefs.geti("relock", 0);   // 0 leaving app, 1 screen off, 2 after 1 minute
        if (mode == 0 && !pkg.equals(last)) clear();
        last = pkg;
        if (prefs.hasSecret() && prefs.in("locked", pkg) && !ok(pkg, mode)) {
            Intent i = new Intent(this, LockActivity.class).putExtra("pkg", pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
        }
    }
    @Override public void onInterrupt() { }
}
