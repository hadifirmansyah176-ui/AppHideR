package com.abangr.apphider;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Removes notifications of private apps and keeps a copy that is visible in the unlocked Notifications tab. */
public class NotifService extends NotificationListenerService {
    private Prefs prefs;
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (prefs == null) prefs = new Prefs(this);
        String p = sbn.getPackageName();
        if (prefs.in("notif", p) || prefs.in("hidden", p)) {
            try {
                Bundle x = sbn.getNotification().extras;
                CharSequence ti = x.getCharSequence(Notification.EXTRA_TITLE), tx = x.getCharSequence(Notification.EXTRA_TEXT);
                if (ti != null || tx != null) prefs.logNotif(p, ti == null ? "" : ti.toString(), tx == null ? "" : tx.toString());
                cancelNotification(sbn.getKey());
            } catch (Exception ignored) { }
        }
    }
}
