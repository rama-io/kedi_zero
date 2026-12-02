package com.rama.kedi_zero.objects;

import com.rama.kedi_zero.data.SourceUrl;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** One tracked app: where it comes from (the route) and what we know about its versions. */
public final class AppEntry {
    public final String id;
    public String name = "";
    /** Android package name. Known up front for F-Droid, otherwise read from the first apk we install. */
    public String pkg = "";
    /** One of the SourceUrl type constants, always derived from the url. */
    public String sourceType = SourceUrl.GITHUB;
    /** The route to the source in canonical form, e.g. https://github.com/owner/repo */
    public String url = "";
    public String latestTag = "";
    /** Tag and file of the last version installed through this app. */
    public String installedTag = "";
    public String installedFile = "";
    public long checkedAt;

    public AppEntry(String id) {
        this.id = id;
    }

    /** A new entry for a pasted url, or null when the url is not a supported source. */
    public static AppEntry create(String input) {
        SourceUrl.Parsed p = SourceUrl.parse(input);
        if (p == null) return null;
        AppEntry e = new AppEntry(UUID.randomUUID().toString());
        e.name = p.name;
        e.url = p.url;
        e.sourceType = p.type;
        e.pkg = p.pkg;
        return e;
    }

    public AppEntry copy() {
        return copyWithId(id);
    }

    public AppEntry copyWithId(String newId) {
        AppEntry e = new AppEntry(newId);
        e.name = name;
        e.pkg = pkg;
        e.sourceType = sourceType;
        e.url = url;
        e.latestTag = latestTag;
        e.installedTag = installedTag;
        e.installedFile = installedFile;
        e.checkedAt = checkedAt;
        return e;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("pkg", pkg);
        o.put("url", url);
        o.put("latest", latestTag);
        o.put("installed", installedTag);
        o.put("installed_file", installedFile);
        o.put("checked", checkedAt);
        return o;
    }

    /** Builds an entry from stored or imported JSON. Returns null when it is not usable. */
    public static AppEntry fromJson(JSONObject o) {
        if (o == null) return null;
        SourceUrl.Parsed p = SourceUrl.parse(o.optString("url", ""));
        if (p == null) return null;
        String id = o.optString("id", "").trim();
        if (id.isEmpty()) id = UUID.randomUUID().toString();
        AppEntry e = new AppEntry(id);
        e.url = p.url;
        e.sourceType = p.type;
        String name = o.optString("name", "").trim();
        e.name = name.isEmpty() ? p.name : name;
        String pkg = o.optString("pkg", "").trim();
        e.pkg = SourceUrl.isValidPackage(pkg) ? pkg : p.pkg;
        e.latestTag = o.optString("latest", "");
        e.installedTag = o.optString("installed", "");
        e.installedFile = o.optString("installed_file", "");
        e.checkedAt = o.optLong("checked", 0L);
        return e;
    }
}
