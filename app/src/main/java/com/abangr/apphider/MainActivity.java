package com.abangr.apphider;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static class AppItem { String pkg, orig, label; Drawable icon; boolean system; }

    Prefs prefs;
    boolean showSys, searchMode, privOpen, privUnlocked, loaded, keepUnlock;
    int tab;
    String query = "";
    final List<AppItem> all = new ArrayList<>();
    FrameLayout content, btnSearch, btnBell;
    LinearLayout nav, appsBox, searchBar;
    ScrollView appsScroll;
    TextView titleTv;
    EditText searchEt;
    File pendingExport;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        prefs = new Prefs(this);
        getWindow().setStatusBarColor(U.BG);
        getWindow().setNavigationBarColor(U.CARD);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(U.BG);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        top.setPadding(U.dp(this, 12), U.dp(this, 28), U.dp(this, 12), 0);
        btnSearch = topBtn(R.drawable.ic_search);
        btnBell = topBtn(R.drawable.ic_bell);
        FrameLayout btnSet = topBtn(R.drawable.ic_settings);
        btnSearch.setOnClickListener(v -> {
            searchMode = !searchMode;
            if (!searchMode) { query = ""; searchEt.setText(""); }
            show(0);
            if (searchMode) {
                searchEt.requestFocus();
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(searchEt, 0);
            }
        });
        btnBell.setOnClickListener(v -> show(1));
        btnSet.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(btnSearch); top.addView(btnBell); top.addView(btnSet);
        root.addView(top);

        FrameLayout head = new FrameLayout(this);
        head.setPadding(U.dp(this, 16), U.dp(this, 12), U.dp(this, 16), U.dp(this, 20));
        titleTv = U.tv(this, "App Hide R", 34, Color.WHITE);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setPadding(U.dp(this, 4), 0, 0, 0);
        head.addView(titleTv);
        searchBar = new LinearLayout(this);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setBackground(U.rr(this, U.CARD, 28));
        searchBar.setPadding(U.dp(this, 18), 0, U.dp(this, 12), 0);
        searchBar.addView(U.icon(this, R.drawable.ic_search, U.SUB, 22));
        searchEt = new EditText(this);
        searchEt.setSingleLine();
        searchEt.setHint("Search apps...");
        searchEt.setHintTextColor(0xFF8A8F98);
        searchEt.setTextColor(Color.WHITE);
        searchEt.setBackground(null);
        searchEt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { query = a.toString().trim().toLowerCase(); renderApps(); }
            public void afterTextChanged(Editable e) { }
        });
        searchBar.addView(searchEt, U.lp(this, -1, U.dp(this, 52), 12, 0, 0, 0));
        head.addView(searchBar);
        root.addView(head);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = new LinearLayout(this);
        nav.setBackgroundColor(U.CARD);
        nav.setPadding(0, U.dp(this, 10), 0, U.dp(this, 10));
        root.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);

        appsScroll = new ScrollView(this);
        appsBox = new LinearLayout(this);
        appsBox.setOrientation(LinearLayout.VERTICAL);
        appsBox.setPadding(0, 0, 0, U.dp(this, 16));
        appsScroll.addView(appsBox);
        show(0);
        load();
    }

    @Override protected void onResume() { super.onResume(); if (loaded) show(tab); }

    @Override protected void onStop() {
        super.onStop();
        // "Private section behavior": 0 = lock again when leaving the app
        if (prefs.geti("psec", 0) == 0 && !keepUnlock && !isChangingConfigurations()) { privUnlocked = false; privOpen = false; }
    }

    FrameLayout topBtn(int ic) {
        FrameLayout f = new FrameLayout(this);
        f.addView(U.icon(this, ic, U.TXT, 22), new FrameLayout.LayoutParams(U.dp(this, 22), U.dp(this, 22), Gravity.CENTER));
        f.setLayoutParams(U.lp(this, U.dp(this, 44), U.dp(this, 40), 4, 0, 0, 0));
        return f;
    }

    // ---------- navigation ----------
    void show(int i) {
        tab = i;
        content.removeAllViews();
        content.addView(i == 0 ? appsScroll : i == 1 ? buildNotif() : buildVault());
        if (i == 0) renderApps();
        titleTv.setVisibility(searchMode && i == 0 ? View.GONE : View.VISIBLE);
        searchBar.setVisibility(searchMode && i == 0 ? View.VISIBLE : View.GONE);
        btnSearch.setBackground(searchMode ? U.rr(this, U.PILL, 20) : null);
        btnBell.setBackground(i == 1 ? U.rr(this, U.PILL, 20) : null);
        nav.removeAllViews();
        int[] ic = {R.drawable.ic_apps, R.drawable.ic_bell, R.drawable.ic_folder};
        String[] lb = {"Apps", "Notifications", "Vault"};
        for (int k = 0; k < 3; k++) {
            final int idx = k;
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout pill = new LinearLayout(this);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(U.dp(this, 20), U.dp(this, 4), U.dp(this, 20), U.dp(this, 4));
            if (tab == k) pill.setBackground(U.rr(this, U.PILL, 16));
            pill.addView(U.icon(this, ic[k], tab == k ? Color.WHITE : U.SUB, 24));
            c.addView(pill);
            c.addView(U.tv(this, lb[k], 14, tab == k ? Color.WHITE : U.SUB), U.lp(this, -2, -2, 0, 4, 0, 0));
            c.setOnClickListener(v -> show(idx));
            nav.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    void unlockPrivate(Runnable ok) {
        Runnable done = () -> { privUnlocked = true; ok.run(); };
        if (prefs.hasSecret()) AuthView.verify(this, prefs, done, null);
        else AuthView.setNew(this, prefs, "pin", done, null);
    }

    // ---------- app list ----------
    void load() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<AppItem> r = new ArrayList<>();
            List<ApplicationInfo> l;
            try { l = pm.getInstalledApplications(PackageManager.GET_UNINSTALLED_PACKAGES); }
            catch (Exception e) { l = pm.getInstalledApplications(0); }
            for (ApplicationInfo ai : l) {
                if (ai.packageName.equals(getPackageName())) continue;
                boolean hid = prefs.in("hidden", ai.packageName);
                if (!hid && pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
                AppItem a = new AppItem();
                a.pkg = ai.packageName;
                try { a.orig = ai.loadLabel(pm).toString(); a.icon = ai.loadIcon(pm); }
                catch (Exception e) { a.orig = a.pkg; }
                a.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
                String al = prefs.alias(a.pkg);
                a.label = al.isEmpty() ? a.orig : al;
                r.add(a);
            }
            Collections.sort(r, (x, y) -> x.label.compareToIgnoreCase(y.label));
            runOnUiThread(() -> { all.clear(); all.addAll(r); loaded = true; if (tab == 0) renderApps(); });
        }).start();
    }

    void filter() { renderApps(); }

    View spinner() {
        View v = new View(this);
        GradientDrawable g = U.rr(this, U.ACC, 12);
        v.setBackground(g);
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(1100);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.addUpdateListener(x -> {
            float f = (float) x.getAnimatedValue();
            g.setCornerRadius(U.dp(this, 8 + 20 * f));
            v.setRotation(360 * f);
        });
        a.start();
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View w) { }
            public void onViewDetachedFromWindow(View w) { a.cancel(); }
        });
        return v;
    }

    void renderApps() {
        appsBox.removeAllViews();
        if (!loaded) {
            LinearLayout.LayoutParams lp = U.lp(this, U.dp(this, 56), U.dp(this, 56), 0, 140, 0, 0);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            appsBox.addView(spinner(), lp);
            return;
        }
        List<AppItem> priv = new ArrayList<>(), main = new ArrayList<>();
        for (AppItem a : all) {
            if (prefs.in("locked", a.pkg) || prefs.in("hidden", a.pkg)) priv.add(a);
            else if (showSys || !a.system) main.add(a);
        }
        if (!priv.isEmpty()) {
            LinearLayout h = new LinearLayout(this);
            h.setGravity(Gravity.CENTER_VERTICAL);
            h.setPadding(U.dp(this, 16), U.dp(this, 4), U.dp(this, 16), U.dp(this, 16));
            FrameLayout lk = new FrameLayout(this);
            lk.setBackground(U.rr(this, U.CARD, 18));
            lk.addView(U.icon(this, R.drawable.ic_lock, U.SUB, 18), new FrameLayout.LayoutParams(U.dp(this, 18), U.dp(this, 18), Gravity.CENTER));
            h.addView(lk, new LinearLayout.LayoutParams(U.dp(this, 36), U.dp(this, 36)));
            h.addView(U.tv(this, "Private Apps", 16, U.SUB), new LinearLayout.LayoutParams(0, -2, 1));
            ((LinearLayout.LayoutParams) h.getChildAt(1).getLayoutParams()).setMargins(U.dp(this, 12), 0, 0, 0);
            LinearLayout pill = new LinearLayout(this);
            pill.setGravity(Gravity.CENTER_VERTICAL);
            pill.setBackground(U.rr(this, U.CARD, 16));
            pill.setPadding(U.dp(this, 12), U.dp(this, 4), U.dp(this, 8), U.dp(this, 4));
            pill.addView(U.tv(this, String.valueOf(priv.size()), 13, U.SUB));
            ImageView ch = U.icon(this, R.drawable.ic_chevron, U.SUB, 16);
            ch.setRotation(privOpen && privUnlocked ? 180 : 0);
            pill.addView(ch);
            h.addView(pill);
            h.setOnClickListener(v -> {
                if (privOpen && privUnlocked) { privOpen = false; renderApps(); }
                else if (privUnlocked) { privOpen = true; renderApps(); }
                else unlockPrivate(() -> { privOpen = true; renderApps(); });
            });
            appsBox.addView(h);
            if (privOpen && privUnlocked) addGrid(match(priv));
        }
        List<AppItem> m = match(main);
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(U.dp(this, 16), U.dp(this, 4), U.dp(this, 16), U.dp(this, 16));
        h.addView(U.icon(this, R.drawable.ic_apps, U.SUB, 22));
        h.addView(U.tv(this, "All Apps", 18, U.SUB), U.lp(this, -2, -2, 12, 0, 0, 0));
        h.addView(U.tv(this, "(" + m.size() + ")", 14, U.SUB), U.lp(this, -2, -2, 8, 0, 0, 0));
        h.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView sb = U.tv(this, showSys ? "Hide System Apps" : "Show System Apps", 14, U.TXT);
        sb.setBackground(U.outline(this, U.SUB, 20));
        sb.setPadding(U.dp(this, 20), U.dp(this, 9), U.dp(this, 20), U.dp(this, 9));
        sb.setOnClickListener(x -> { showSys = !showSys; renderApps(); });
        h.addView(sb);
        appsBox.addView(h);
        addGrid(m);
    }

    List<AppItem> match(List<AppItem> l) {
        if (query.isEmpty()) return l;
        List<AppItem> r = new ArrayList<>();
        for (AppItem a : l) if (a.label.toLowerCase().contains(query) || a.pkg.contains(query)) r.add(a);
        return r;
    }

    void addGrid(List<AppItem> l) {
        LinearLayout row = null;
        for (int i = 0; i < l.size(); i++) {
            if (i % 4 == 0) { row = new LinearLayout(this); appsBox.addView(row, U.lp(this, -1, -2, 8, 0, 8, 16)); }
            row.addView(cell(l.get(i)), new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (row != null) for (int k = l.size() % 4; k != 0 && k < 4; k++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
    }

    View cell(AppItem a) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(U.dp(this, 4), 0, U.dp(this, 4), 0);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(a.icon);
        c.addView(iv, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        TextView t = U.tv(this, a.label, 13, Color.WHITE);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        c.addView(t, U.lp(this, -1, -2, 0, 8, 0, 0));
        if (prefs.in("hidden", a.pkg)) c.setAlpha(0.45f);
        c.setOnClickListener(v -> showSheet(a));
        return c;
    }

    // ---------- locked placeholder / notifications / vault ----------
    View lockedView(String title, String sub) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        FrameLayout box = new FrameLayout(this);
        box.setBackground(U.rr(this, U.CARD, 28));
        box.addView(U.icon(this, R.drawable.ic_lock, U.ACC, 40), new FrameLayout.LayoutParams(U.dp(this, 40), U.dp(this, 40), Gravity.CENTER));
        l.addView(box, U.lp(this, U.dp(this, 88), U.dp(this, 88), 0, 0, 0, 20));
        TextView t = U.tv(this, title, 18, U.TXT);
        t.setTypeface(null, Typeface.BOLD);
        l.addView(t);
        TextView s = U.tv(this, sub, 14, U.SUB);
        s.setGravity(Gravity.CENTER);
        l.addView(s, U.lp(this, -2, -2, 32, 6, 32, 20));
        TextView b = U.tv(this, "Unlock", 15, U.TXT);
        b.setGravity(Gravity.CENTER);
        b.setBackground(U.rr(this, U.CARD, 20));
        b.setPadding(U.dp(this, 28), U.dp(this, 10), U.dp(this, 28), U.dp(this, 10));
        b.setOnClickListener(v -> unlockPrivate(() -> show(tab)));
        l.addView(b);
        return l;
    }

    TextView pillBtn(String s) {
        TextView b = U.tv(this, s, 14, U.TXT);
        b.setBackground(U.outline(this, U.SUB, 20));
        b.setPadding(U.dp(this, 18), U.dp(this, 8), U.dp(this, 18), U.dp(this, 8));
        return b;
    }

    View buildNotif() {
        if (!privUnlocked) return lockedView("Notifications Locked", "Unlock the private area to view notifications");
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(U.dp(this, 16), 0, U.dp(this, 16), U.dp(this, 16));
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(U.tv(this, "Notifications of private apps", 16, U.SUB), new LinearLayout.LayoutParams(0, -2, 1));
        TextView clr = pillBtn("Clear");
        clr.setOnClickListener(v -> { prefs.clearLog(); show(1); });
        h.addView(clr);
        l.addView(h, U.lp(this, -1, -2, 0, 0, 0, 12));
        JSONArray arr = prefs.notifLog();
        if (arr.length() == 0) l.addView(U.tv(this, "Nothing yet. Notifications of hidden apps (and apps with \"Block notifications\" on) appear here. Needs Notification access in Settings.", 14, U.SUB));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String pk = o.optString("p"), label = pk;
            for (AppItem a : all) if (a.pkg.equals(pk)) { label = a.label; break; }
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setBackground(U.rr(this, U.CARD, 20));
            r.setPadding(U.dp(this, 18), U.dp(this, 14), U.dp(this, 18), U.dp(this, 14));
            r.addView(U.tv(this, label + "  ·  " + DateUtils.getRelativeTimeSpanString(o.optLong("t")), 12, U.ACC));
            if (!o.optString("ti").isEmpty()) { TextView t = U.tv(this, o.optString("ti"), 16, Color.WHITE); t.setTypeface(null, Typeface.BOLD); r.addView(t); }
            if (!o.optString("tx").isEmpty()) r.addView(U.tv(this, o.optString("tx"), 14, U.SUB));
            l.addView(r, U.lp(this, -1, -2, 0, 0, 0, 8));
        }
        sv.addView(l);
        return sv;
    }

    static void copy(InputStream in, OutputStream out) throws java.io.IOException {
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
    }

    View buildVault() {
        if (!privUnlocked) return lockedView("Vault Locked", "Unlock the private area to open the vault");
        File dir = new File(getFilesDir(), "vault");
        dir.mkdirs();
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(U.dp(this, 16), 0, U.dp(this, 16), U.dp(this, 16));
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(U.tv(this, "Vault", 18, U.SUB), new LinearLayout.LayoutParams(0, -2, 1));
        TextView add = pillBtn("+ Add files");
        add.setOnClickListener(v -> {
            keepUnlock = true;
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1);
        });
        h.addView(add);
        l.addView(h, U.lp(this, -1, -2, 0, 0, 0, 12));
        File[] fs = dir.listFiles();
        if (fs == null || fs.length == 0) l.addView(U.tv(this, "The vault is empty. Added files are copied into AppHideR's private storage (the original stays where it is).", 14, U.SUB));
        else for (File f : fs) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setBackground(U.rr(this, U.CARD, 20));
            r.setPadding(U.dp(this, 18), U.dp(this, 14), U.dp(this, 18), U.dp(this, 14));
            TextView n = U.tv(this, f.getName(), 16, Color.WHITE);
            n.setSingleLine();
            n.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            r.addView(n);
            r.addView(U.tv(this, Formatter.formatShortFileSize(this, f.length()), 13, U.SUB));
            r.setOnClickListener(v -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(f.getName()).setItems(new String[]{"Export to storage", "Delete"}, (d, w) -> {
                    if (w == 0) {
                        pendingExport = f;
                        keepUnlock = true;
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("*/*").putExtra(Intent.EXTRA_TITLE, f.getName()), 2);
                    } else { f.delete(); show(2); }
                }).show());
            l.addView(r, U.lp(this, -1, -2, 0, 0, 0, 8));
        }
        sv.addView(l);
        return sv;
    }

    @Override protected void onActivityResult(int rc, int res, Intent d) {
        super.onActivityResult(rc, res, d);
        keepUnlock = false;
        if (res != RESULT_OK || d == null) return;
        if (rc == 1) {
            List<Uri> us = new ArrayList<>();
            if (d.getClipData() != null) for (int i = 0; i < d.getClipData().getItemCount(); i++) us.add(d.getClipData().getItemAt(i).getUri());
            else if (d.getData() != null) us.add(d.getData());
            new Thread(() -> {
                File dir = new File(getFilesDir(), "vault");
                dir.mkdirs();
                int n = 0;
                for (Uri u : us) {
                    String name = "file";
                    try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
                        if (c != null && c.moveToFirst()) {
                            int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                            if (ix >= 0) name = c.getString(ix);
                        }
                    } catch (Exception ignored) { }
                    name = name.replace('/', '_');
                    File out = new File(dir, name);
                    if (out.exists()) out = new File(dir, System.currentTimeMillis() + "_" + name);
                    try (InputStream in = getContentResolver().openInputStream(u); OutputStream os = new FileOutputStream(out)) {
                        copy(in, os);
                        n++;
                    } catch (Exception ignored) { }
                }
                final int cnt = n;
                runOnUiThread(() -> { U.toast(this, cnt + " file(s) added"); show(2); });
            }).start();
        } else if (rc == 2 && pendingExport != null && d.getData() != null) {
            try (InputStream in = new java.io.FileInputStream(pendingExport); OutputStream os = getContentResolver().openOutputStream(d.getData())) {
                copy(in, os);
                U.toast(this, "Exported");
            } catch (Exception e) { U.toast(this, "Export failed"); }
        }
    }

    // ---------- bottom sheet ----------
    LinearLayout swRow(String title, int ic, boolean on, CompoundButton.OnCheckedChangeListener l, GradientDrawable bg) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(bg);
        int p = U.dp(this, 20);
        r.setPadding(p, U.dp(this, 16), p, U.dp(this, 16));
        if (ic != 0) r.addView(U.icon(this, ic, U.SUB, 24));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        if (ic != 0) tp.setMargins(U.dp(this, 20), 0, 0, 0);
        r.addView(U.tv(this, title, 18, U.TXT), tp);
        Switch s = new Switch(this);
        s.setChecked(on);
        s.setOnCheckedChangeListener((bv, v) -> { if (bv.getTag() == null) l.onCheckedChanged(bv, v); });
        r.setOnClickListener(v -> { if (s.isEnabled()) s.toggle(); });
        r.addView(s);
        return r;
    }

    static void silent(CompoundButton b, boolean v) {
        b.setTag(1);
        b.setChecked(v);
        b.setTag(null);
    }

    View expand(String title, View body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(U.rr(this, U.CARD, 24));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int p = U.dp(this, 20);
        head.setPadding(p, U.dp(this, 16), p, U.dp(this, 16));
        TextView t = U.tv(this, title, 18, U.ACC);
        t.setTypeface(null, Typeface.BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        FrameLayout ch = new FrameLayout(this);
        ch.setBackground(U.rr(this, 0xFF2F4358, 20));
        ImageView ci = U.icon(this, R.drawable.ic_chevron, U.TXT, 20);
        ch.addView(ci, new FrameLayout.LayoutParams(U.dp(this, 20), U.dp(this, 20), Gravity.CENTER));
        head.addView(ch, new LinearLayout.LayoutParams(U.dp(this, 40), U.dp(this, 32)));
        body.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            ci.setRotation(open ? 0 : 180);
        });
        card.addView(head);
        card.addView(body);
        return card;
    }

    void showSheet(AppItem a) {
        Dialog d = new Dialog(this, R.style.Sheet);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackground(U.rr(this, U.SHEET, 28, 28, 0, 0));
        int p = U.dp(this, 16);
        r.setPadding(p, U.dp(this, 12), p, p);
        View hd = new View(this);
        hd.setBackground(U.rr(this, U.SUB, 2));
        LinearLayout.LayoutParams hp = U.lp(this, U.dp(this, 40), U.dp(this, 4), 0, 0, 0, 16);
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        r.addView(hd, hp);

        // header card
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackground(U.rr(this, U.CARD, 28));
        h.setPadding(p, p, p, p);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(a.icon);
        h.addView(iv, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(U.tv(this, a.label, 20, Color.WHITE));
        TextView pk = U.tv(this, a.pkg, 13, U.SUB);
        pk.setSingleLine();
        pk.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(pk);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
        cp.setMargins(U.dp(this, 16), 0, U.dp(this, 8), 0);
        h.addView(col, cp);
        FrameLayout ob = new FrameLayout(this);
        ob.setBackground(U.rr(this, 0xFF34495F, 24));
        ob.addView(U.icon(this, R.drawable.ic_open, Color.WHITE, 22), new FrameLayout.LayoutParams(U.dp(this, 22), U.dp(this, 22), Gravity.CENTER));
        ob.setOnClickListener(v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(a.pkg);
            if (i == null) U.toast(this, "App is hidden or has no launcher");
            else { d.dismiss(); startActivity(i); }
        });
        h.addView(ob, new LinearLayout.LayoutParams(U.dp(this, 48), U.dp(this, 48)));
        r.addView(h, U.lp(this, -1, -2, 0, 0, 0, 12));

        // Lock + Hide
        LinearLayout lh = new LinearLayout(this);
        lh.setOrientation(LinearLayout.VERTICAL);
        lh.addView(swRow("Lock", R.drawable.ic_lock, prefs.in("locked", a.pkg), (bv, on) -> {
            if (!on) { prefs.put("locked", a.pkg, false); renderApps(); return; }
            Runnable ok = () -> {
                prefs.put("locked", a.pkg, true);
                U.toast(this, "Locked");
                renderApps();
                if (!AppLockService.enabled(this)) askAccessibility();
            };
            if (prefs.hasSecret()) ok.run();
            else AuthView.setNew(this, prefs, "pin", ok, () -> silent(bv, false));
        }, U.rr(this, U.CARD, 24, 24, 4, 4)), U.lp(this, -1, -2, 0, 0, 0, 2));
        lh.addView(swRow("Hide", R.drawable.ic_eye_off, prefs.in("hidden", a.pkg), (bv, on) -> {
            bv.setEnabled(false);
            if (!Hider.isDO(this)) U.toast(this, "Trying root (if available)...");
            new Thread(() -> {
                boolean ok = Hider.hide(this, a.pkg, on, prefs.in("fstop", a.pkg));
                runOnUiThread(() -> {
                    bv.setEnabled(true);
                    if (ok) { prefs.put("hidden", a.pkg, on); U.toast(this, on ? "Hidden" : "Unhidden"); }
                    else { silent(bv, !on); Guide.show(this); }
                    renderApps();
                });
            }).start();
        }, U.rr(this, U.CARD, 4, 4, 24, 24)), U.lp(this, -1, -2, 0, 0, 0, 0));
        r.addView(lh, U.lp(this, -1, -2, 0, 0, 0, 12));

        // Sandbox options
        LinearLayout sb = new LinearLayout(this);
        sb.setOrientation(LinearLayout.VERTICAL);
        sb.setPadding(U.dp(this, 8), 0, U.dp(this, 8), U.dp(this, 12));
        sb.addView(swRow("Block notifications", 0, prefs.in("notif", a.pkg),
            (bv, on) -> prefs.put("notif", a.pkg, on), U.rr(this, U.SHEET, 16)), U.lp(this, -1, -2, 0, 0, 0, 6));
        sb.addView(swRow("Force stop when hidden", 0, prefs.in("fstop", a.pkg),
            (bv, on) -> prefs.put("fstop", a.pkg, on), U.rr(this, U.SHEET, 16)), U.lp(this, -1, -2, 0, 0, 0, 6));
        TextView fs = U.tv(this, "Force stop now", 17, U.ACC);
        fs.setGravity(Gravity.CENTER);
        fs.setBackground(U.outline(this, U.ACC, 20));
        fs.setPadding(0, U.dp(this, 12), 0, U.dp(this, 12));
        fs.setOnClickListener(v -> new Thread(() -> {
            boolean ok = Hider.stop(this, a.pkg);
            runOnUiThread(() -> U.toast(this, ok ? "Force stopped" : "Background processes stopped (full force stop needs root)"));
        }).start());
        sb.addView(fs, U.lp(this, -1, -2, 0, 4, 0, 0));
        r.addView(expand("Sandbox Options", sb), U.lp(this, -1, -2, 0, 0, 0, 12));

        // Spoof settings
        LinearLayout sp = new LinearLayout(this);
        sp.setOrientation(LinearLayout.VERTICAL);
        sp.setPadding(U.dp(this, 20), 0, U.dp(this, 20), U.dp(this, 16));
        sp.addView(U.tv(this, "Display name shown in AppHideR and on the lock screen", 14, U.SUB));
        EditText et = new EditText(this);
        et.setSingleLine();
        et.setText(prefs.alias(a.pkg));
        et.setHint(a.orig);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(0xFF8A8F98);
        sp.addView(et, U.lp(this, -1, -2, 0, 4, 0, 8));
        LinearLayout br = new LinearLayout(this);
        TextView save = U.tv(this, "Save", 16, 0xFF0B1B2E);
        save.setGravity(Gravity.CENTER);
        save.setBackground(U.rr(this, U.ACC, 20));
        save.setPadding(U.dp(this, 28), U.dp(this, 10), U.dp(this, 28), U.dp(this, 10));
        save.setOnClickListener(v -> {
            String n = et.getText().toString().trim();
            prefs.setAlias(a.pkg, n);
            a.label = n.isEmpty() ? a.orig : n;
            Collections.sort(all, (x, y) -> x.label.compareToIgnoreCase(y.label));
            filter();
            U.toast(this, "Saved");
        });
        TextView rs = U.tv(this, "Reset", 16, U.ACC);
        rs.setGravity(Gravity.CENTER);
        rs.setPadding(U.dp(this, 24), U.dp(this, 10), U.dp(this, 24), U.dp(this, 10));
        rs.setOnClickListener(v -> et.setText(""));
        br.addView(save);
        br.addView(rs);
        sp.addView(br);
        r.addView(expand("Spoof Settings", sp));

        ScrollView sv = new ScrollView(this);
        sv.addView(r);
        d.setContentView(sv);
        d.show();
        d.getWindow().setLayout(-1, -2);
        d.getWindow().setGravity(Gravity.BOTTOM);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    void askAccessibility() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Enable accessibility")
            .setMessage("To lock apps, enable the AppHideR accessibility service. It is only used to detect which app is opened.")
            .setPositiveButton("Open settings", (x, y) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNegativeButton("Later", null).show();
    }
}
