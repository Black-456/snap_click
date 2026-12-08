package com.snapfix.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Saves the last fix guide, its checklist progress and the user's API key. */
public class FixStore {
    private static final String PREFS = "snapfix";
    private static final String KEY_JSON = "last_json";
    private static final String KEY_CHECKED = "last_checked";
    private static final String KEY_API = "api_key";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void saveNewFix(Context c, String json) {
        p(c).edit().putString(KEY_JSON, json).remove(KEY_CHECKED).apply();
    }

    public static String lastFix(Context c) { return p(c).getString(KEY_JSON, null); }

    public static boolean[] checked(Context c, int count) {
        boolean[] out = new boolean[count];
        String s = p(c).getString(KEY_CHECKED, "");
        for (int i = 0; i < count && i < s.length(); i++) out[i] = s.charAt(i) == '1';
        return out;
    }

    public static void saveChecked(Context c, boolean[] checked) {
        StringBuilder sb = new StringBuilder();
        for (boolean b : checked) sb.append(b ? '1' : '0');
        p(c).edit().putString(KEY_CHECKED, sb.toString()).apply();
    }

    /** Key typed in the app wins; otherwise the one from local.properties. */
    public static String apiKey(Context c) {
        String k = p(c).getString(KEY_API, "");
        return (k == null || k.trim().isEmpty()) ? BuildConfig.GEMINI_API_KEY : k.trim();
    }

    public static String savedApiKey(Context c) { return p(c).getString(KEY_API, ""); }

    public static void saveApiKey(Context c, String key) {
        p(c).edit().putString(KEY_API, key == null ? "" : key.trim()).apply();
    }
}
