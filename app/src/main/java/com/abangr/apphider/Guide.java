package com.abangr.apphider;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

/** One-time, root-free setup guide for the Hide feature. */
final class Guide {
    static final String CMD = "adb shell dpm set-device-owner com.abangr.apphider/.AdminReceiver";

    static void show(Activity a) {
        new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Hide tanpa root")
            .setMessage("Android tidak mengizinkan aplikasi biasa menyembunyikan aplikasi lain. Cara tanpa root (cukup sekali):\n\n"
                + "1. Hapus sementara semua akun (Google/Mi) di Pengaturan > Akun.\n"
                + "2. Aktifkan Opsi pengembang > USB debugging (di Xiaomi aktifkan juga \"USB debugging (Pengaturan keamanan)\").\n"
                + "3. Sambungkan HP ke komputer lalu jalankan:\n\n" + CMD + "\n\n"
                + "4. Buka AppHideR lagi. Setelah berhasil, akun boleh ditambahkan kembali.\n\n"
                + "Catatan: HP akan tampil sebagai \"dikelola\". Sebelum menghapus AppHideR, lepaskan dulu lewat Settings > Hide engine > Release.\n"
                + "Fitur Lock, Private Apps, Notifications, dan Vault tidak butuh langkah ini.")
            .setNeutralButton("Copy command", (d, w) -> {
                ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("cmd", CMD));
                U.toast(a, "Copied");
            })
            .setPositiveButton("Close", null).show();
    }
}
