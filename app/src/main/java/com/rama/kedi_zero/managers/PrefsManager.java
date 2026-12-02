package com.rama.kedi_zero.managers;

import android.content.Context;
import android.content.SharedPreferences;

import com.rama.kedi_zero.objects.PrefTheme;
import com.rama.kedi_zero.objects.Themes;

import org.json.JSONException;
import org.json.JSONObject;

public class PrefsManager {
    private static final String PREFS_NAME = "kedi_zero";
    private static final String KEY_FLAVOR = "settings:flavor";
    private static final String KEY_ACCENT = "settings:accent";
    private static final String KEY_ACCENT_ROLLED = "settings:accent_rolled";
    private static final String KEY_ZOOM_PERCENT = "settings:zoom_percent";
    private static final String KEY_LAST_CHECK = "state:last_update_check";
    private static PrefsManager instance;
    private final SharedPreferences prefs;

    private PrefsManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized PrefsManager getInstance(Context context) {
        if (instance == null) {
            instance = new PrefsManager(context);
        }
        return instance;
    }

    public String getFlavor() {
        String id = prefs.getString(KEY_FLAVOR, PrefTheme.DEFAULT_FLAVOR);
        return Themes.isFlavor(id) ? id : PrefTheme.DEFAULT_FLAVOR;
    }

    public void setFlavor(String flavorId) {
        prefs.edit().putString(KEY_FLAVOR, flavorId).commit();
    }

    public String getAccent() {
        String id = prefs.getString(KEY_ACCENT, PrefTheme.DEFAULT_ACCENT);
        return Themes.isAccent(id) || PrefTheme.ACCENT_RANDOM.equals(id) ? id : PrefTheme.DEFAULT_ACCENT;
    }

    public void setAccent(String accentId) {
        prefs.edit().putString(KEY_ACCENT, accentId).commit();
    }

    public String getRolledAccent() {
        String id = prefs.getString(KEY_ACCENT_ROLLED, "mauve");
        return Themes.isAccent(id) ? id : "mauve";
    }

    public void setRolledAccent(String accentId) {
        prefs.edit().putString(KEY_ACCENT_ROLLED, accentId).commit();
    }

    public int getZoomPercent() {
        return prefs.getInt(KEY_ZOOM_PERCENT, 100);
    }

    public void setZoomPercent(int percent) {
        prefs.edit().putInt(KEY_ZOOM_PERCENT, percent).commit();
    }

    /** Millis of the last update check that reached at least one source, 0 if never. */
    public long getLastCheck() {
        return prefs.getLong(KEY_LAST_CHECK, 0L);
    }

    public void setLastCheck(long millis) {
        prefs.edit().putLong(KEY_LAST_CHECK, millis).commit();
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return prefs.getBoolean(key, defaultValue);
    }

    public void setBoolean(String key, boolean value) {
        prefs.edit().putBoolean(key, value).commit();
    }

    public String getString(String key, String defaultValue) {
        return prefs.getString(key, defaultValue);
    }

    public void setString(String key, String value) {
        prefs.edit().putString(key, value).commit();
    }

    /** The user facing settings that go into a backup. */
    public JSONObject exportSettings() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("flavor", getFlavor());
        o.put("accent", getAccent());
        o.put("zoom", ZoomManager.clamp(getZoomPercent()));
        return o;
    }

    /** Applies settings from a backup, ignoring anything missing or invalid. */
    public void importSettings(JSONObject o) {
        if (o == null) return;
        String flavor = o.optString("flavor", "");
        if (Themes.isFlavor(flavor)) setFlavor(flavor);
        String accent = o.optString("accent", "");
        if (Themes.isAccent(accent) || PrefTheme.ACCENT_RANDOM.equals(accent)) setAccent(accent);
        if (o.has("zoom")) setZoomPercent(ZoomManager.clamp(o.optInt("zoom", 100)));
    }
}
