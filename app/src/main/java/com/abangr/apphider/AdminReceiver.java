package com.abangr.apphider;

import android.app.admin.DeviceAdminReceiver;

/** Needed so AppHideR can become device owner (set once over ADB) and hide apps without root. */
public class AdminReceiver extends DeviceAdminReceiver { }
