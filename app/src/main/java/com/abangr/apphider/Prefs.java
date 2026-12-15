package com.abangr.apphider;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Keys: locked, hidden, notif (block notifications), fstop (force stop when hidden). */
final class Prefs {
    static final Set<String> SKIP = new HashSet<>(Arrays.asList("secret", "type", "secq", "seca", "nlog"));
    private final SharedPreferences p;
    Prefs(Context c) { p = c.getApplicationContext().getSharedPreferences("apphider", 0); }

    Set<String> set(String k) { return new HashSet<>(p.getStringSet(k, new HashSet<String>())); }
    boolean in(String k, String pkg) { return set(k).contains(pkg); }
    void put(String k, String pkg, boolean on) {
        Set<String> s = set(k);
        if (on) s.add(pkg); else s.remove(pkg);
        p.edit().putStringSet(k, s).apply();
    }
    int geti(String k, int d) { return p.getInt(k, d); }
    void seti(String k, int v) { p.edit().putInt(k, v).apply(); }

    String lockType() { return p.getString("type", "pin"); }
    boolean hasSecret() { return p.contains("secret"); }
    void setSecret(String type, String s) { p.edit().putString("type", type).putString("secret", hash(s)).apply(); }
    void clearSecret() { p.edit().remove("secret").apply(); }
    boolean check(String s) { return hash(s).equals(p.getString("secret", "")); }

    boolean hasQ() { return p.contains("secq"); }
    String question() { return p.getString("secq", ""); }
    void setQ(String q, String a) { p.edit().putString("secq", q).putString("seca", hash(a.trim().toLowerCase())).apply(); }
    boolean checkA(String a) { return hash(a.trim().toLowerCase()).equals(p.getString("seca", "")); }

    String alias(String pkg) { return p.getString("alias_" + pkg, ""); }
    void setAlias(String pkg, String a) { p.edit().putString("alias_" + pkg, a).apply(); }

    synchronized void logNotif(String pkg, String title, String text) {
        try {
            JSONArray old = new JSONArray(p.getString("nlog", "[]"));
            JSONArray n = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("p", pkg); o.put("ti", title); o.put("tx", text); o.put("t", System.currentTimeMillis());
            n.put(o);
            for (int i = 0; i < old.length() && i < 99; i++) n.put(old.get(i));
            p.edit().putString("nlog", n.toString()).apply();
        } catch (Exception ignored) { }
    }
    JSONArray notifLog() {
        try { return new JSONArray(p.getString("nlog", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    void clearLog() { p.edit().remove("nlog").apply(); }

    String exportJson() {
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
                if (SKIP.contains(e.getKey())) continue;
                Object v = e.getValue();
                if (v instanceof Set) {
                    JSONArray a = new JSONArray();
                    for (Object x : (Set<?>) v) a.put(x);
                    o.put(e.getKey(), a);
                } else o.put(e.getKey(), v);
            }
            return o.toString(2);
        } catch (Exception e) { return "{}"; }
    }
    boolean importJson(String s) {
        try {
            JSONObject o = new JSONObject(s);
            SharedPreferences.Editor ed = p.edit();
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (SKIP.contains(k)) continue;
                Object v = o.get(k);
                if (v instanceof JSONArray) {
                    Set<String> st = new HashSet<>();
                    JSONArray a = (JSONArray) v;
                    for (int i = 0; i < a.length(); i++) st.add(a.getString(i));
                    ed.putStringSet(k, st);
                } else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                else if (v instanceof String) ed.putString(k, (String) v);
            }
            ed.apply();
            return true;
        } catch (Exception e) { return false; }
    }

    private static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("apphider|" + s).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return s; }
    }
}
