package com.rama.kedi_zero.data;

import android.content.Context;

import com.rama.kedi_zero.managers.PrefsManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Export and import of the app list and settings as one JSON document. */
public final class Backup {
    private static final String APP_ID = "kedi_zero";
    private static final int FORMAT = 1;

    private Backup() {
    }

    public static final class Result {
        public final int added, replaced, skipped;

        Result(int[] counts) {
            added = counts[0];
            replaced = counts[1];
            skipped = counts[2];
        }
    }

    public static String export(Context context) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("app", APP_ID);
        root.put("format", FORMAT);
        root.put("settings", PrefsManager.getInstance(context).exportSettings());
        root.put("apps", AppStore.get(context).toJson());
        return root.toString(2);
    }

    /** @throws IllegalArgumentException when the text is not a usable backup */
    public static Result importJson(Context context, String text) {
        JSONObject root;
        try {
            root = new JSONObject(text);
        } catch (JSONException e) {
            throw new IllegalArgumentException("not json");
        }
        if (!APP_ID.equals(root.optString("app"))) throw new IllegalArgumentException("wrong app");
        if (root.optInt("format", 0) > FORMAT) throw new IllegalArgumentException("newer format");
        JSONArray apps = root.optJSONArray("apps");
        if (apps == null) throw new IllegalArgumentException("no apps");
        PrefsManager.getInstance(context).importSettings(root.optJSONObject("settings"));
        return new Result(AppStore.get(context).importEntries(apps));
    }
}
