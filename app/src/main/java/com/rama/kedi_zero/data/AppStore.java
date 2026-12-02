package com.rama.kedi_zero.data;

import android.content.Context;

import com.rama.kedi_zero.managers.PrefsManager;
import com.rama.kedi_zero.objects.AppEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The list of tracked apps, persisted as one JSON array. Callers always get copies,
 * so a background check can never half-edit an entry the UI is showing.
 */
public final class AppStore {
    private static final String KEY = "apps:entries";
    private static AppStore instance;

    private final PrefsManager prefs;
    private final List<AppEntry> entries = new ArrayList<>();

    private AppStore(Context context) {
        prefs = PrefsManager.getInstance(context);
        load();
    }

    public static synchronized AppStore get(Context context) {
        if (instance == null) {
            instance = new AppStore(context.getApplicationContext());
        }
        return instance;
    }

    private void load() {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                AppEntry e = AppEntry.fromJson(arr.optJSONObject(i));
                if (e != null) entries.add(e);
            }
        } catch (JSONException ignored) {
            // Corrupt data: start empty rather than crash on launch.
        }
    }

    private void persist() {
        try {
            prefs.setString(KEY, toJsonLocked().toString());
        } catch (JSONException ignored) {
            // Cannot happen for plain strings and numbers.
        }
    }

    private JSONArray toJsonLocked() throws JSONException {
        JSONArray arr = new JSONArray();
        for (AppEntry e : entries) arr.put(e.toJson());
        return arr;
    }

    public synchronized JSONArray toJson() throws JSONException {
        return toJsonLocked();
    }

    public synchronized List<AppEntry> all() {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry e : entries) out.add(e.copy());
        Collections.sort(out, (a, b) -> a.name.toLowerCase(Locale.ROOT).compareTo(b.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    public synchronized AppEntry find(String id) {
        int i = indexOfId(id);
        return i < 0 ? null : entries.get(i).copy();
    }

    public synchronized boolean hasUrl(String url) {
        return indexOfUrl(url) >= 0;
    }

    public synchronized void add(AppEntry entry) {
        entries.add(entry.copy());
        persist();
    }

    /** Replaces the stored entry with the same id. Does nothing if it was removed meanwhile. */
    public synchronized void update(AppEntry entry) {
        int i = indexOfId(entry.id);
        if (i < 0) return;
        entries.set(i, entry.copy());
        persist();
    }

    public synchronized void remove(String id) {
        int i = indexOfId(id);
        if (i < 0) return;
        entries.remove(i);
        persist();
    }

    public synchronized void markInstalled(String id, String tag, String file) {
        int i = indexOfId(id);
        if (i < 0) return;
        entries.get(i).installedTag = tag;
        entries.get(i).installedFile = file;
        persist();
    }

    /**
     * Merges entries from a backup. An entry matching an existing id or url overwrites it.
     *
     * @return {added, replaced, skipped}
     */
    public synchronized int[] importEntries(JSONArray arr) {
        int added = 0, replaced = 0, skipped = 0;
        for (int i = 0; i < arr.length(); i++) {
            AppEntry e = AppEntry.fromJson(arr.optJSONObject(i));
            if (e == null) {
                skipped++;
                continue;
            }
            int at = indexOfId(e.id);
            if (at < 0) at = indexOfUrl(e.url);
            if (at >= 0) {
                entries.set(at, e.copyWithId(entries.get(at).id));
                replaced++;
            } else {
                entries.add(e);
                added++;
            }
        }
        persist();
        return new int[]{added, replaced, skipped};
    }

    private int indexOfId(String id) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id.equals(id)) return i;
        }
        return -1;
    }

    private int indexOfUrl(String url) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).url.equalsIgnoreCase(url)) return i;
        }
        return -1;
    }
}
