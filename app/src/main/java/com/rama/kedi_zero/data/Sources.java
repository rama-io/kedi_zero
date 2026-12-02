package com.rama.kedi_zero.data;

import com.rama.kedi_zero.objects.Release;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads the versions of an app from its source. Everything here is anonymous: no tokens, no accounts.
 * Only versions that carry an apk are returned, newest first. Must run off the main thread.
 */
public final class Sources {
    private static final int MAX_BODY = 5 * 1024 * 1024;

    private Sources() {
    }

    public static final class SourceException extends Exception {
        public final boolean rateLimited;

        public SourceException(String message, boolean rateLimited) {
            super(message);
            this.rateLimited = rateLimited;
        }
    }

    /** @param perPage how many releases to ask for */
    public static List<Release> fetchReleases(String url, int perPage) throws SourceException {
        SourceUrl.Parsed p = SourceUrl.parse(url);
        if (p == null) throw new SourceException("Not a supported source", false);
        try {
            switch (p.type) {
                case SourceUrl.GITHUB:
                    return parseGitea(get("https://api.github.com/repos/" + p.path + "/releases?per_page=" + clamp(perPage, 100),
                            "application/vnd.github+json"));
                case SourceUrl.CODEBERG:
                    // Forgejo wants "limit"; "per_page" is not a synonym there.
                    return parseGitea(get("https://codeberg.org/api/v1/repos/" + p.path + "/releases?limit=" + clamp(perPage, 50),
                            "application/json"));
                case SourceUrl.GITLAB:
                    String id = URLEncoder.encode(p.path, "UTF-8");
                    return parseGitlab(get("https://gitlab.com/api/v4/projects/" + id + "/releases?per_page=" + clamp(perPage, 100),
                            "application/json"));
                case SourceUrl.FDROID:
                    return parseFdroid(get("https://f-droid.org/api/v1/packages/" + p.pkg, "application/json"), p.pkg);
                default:
                    throw new SourceException("Not a supported source", false);
            }
        } catch (JSONException | UnsupportedEncodingException e) {
            throw new SourceException("Unexpected answer from the source", false);
        }
    }

    private static int clamp(int value, int max) {
        return Math.max(1, Math.min(max, value));
    }

    // ---- parsers ----------------------------------------------------------------------------

    /** GitHub and Forgejo (Codeberg) share the same release shape. */
    static List<Release> parseGitea(String body) throws JSONException {
        JSONArray arr = new JSONArray(body);
        List<Release> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            if (r.optBoolean("draft", false)) continue;
            String tag = r.optString("tag_name", "");
            if (tag.isEmpty()) continue;
            String title = r.optString("name", "");
            Release rel = new Release(tag, title.isEmpty() ? tag : title,
                    day(r.optString("published_at", "")), r.optBoolean("prerelease", false));
            JSONArray assets = r.optJSONArray("assets");
            if (assets != null) {
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject a = assets.optJSONObject(j);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    String url = a.optString("browser_download_url", "");
                    if (isApk(name) && SourceUrl.isTrustedDownload(url)) {
                        rel.assets.add(new Release.Asset(name, a.optLong("size", 0L), url));
                    }
                }
            }
            if (!rel.assets.isEmpty()) out.add(rel);
        }
        return out;
    }

    /** GitLab attaches files to a release as links. */
    static List<Release> parseGitlab(String body) throws JSONException {
        JSONArray arr = new JSONArray(body);
        List<Release> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            String tag = r.optString("tag_name", "");
            if (tag.isEmpty()) continue;
            String title = r.optString("name", "");
            String when = r.optString("released_at", r.optString("created_at", ""));
            Release rel = new Release(tag, title.isEmpty() ? tag : title, day(when), r.optBoolean("upcoming_release", false));
            JSONObject assets = r.optJSONObject("assets");
            JSONArray links = assets == null ? null : assets.optJSONArray("links");
            if (links != null) {
                for (int j = 0; j < links.length(); j++) {
                    JSONObject link = links.optJSONObject(j);
                    if (link == null) continue;
                    String url = link.optString("direct_asset_url", "");
                    if (url.isEmpty()) url = link.optString("url", "");
                    String name = fileName(link.optString("name", ""), url);
                    if (name != null && SourceUrl.isTrustedDownload(url)) {
                        rel.assets.add(new Release.Asset(name, 0L, url));
                    }
                }
            }
            if (!rel.assets.isEmpty()) out.add(rel);
        }
        return out;
    }

    /** F-Droid lists versions only; the apk lives at a fixed path built from package and version code. */
    static List<Release> parseFdroid(String body, String pkg) throws JSONException {
        JSONObject o = new JSONObject(body);
        JSONArray packages = o.optJSONArray("packages");
        List<Release> out = new ArrayList<>();
        if (packages == null) return out;
        for (int i = 0; i < packages.length(); i++) {
            JSONObject v = packages.optJSONObject(i);
            if (v == null) continue;
            long code = v.optLong("versionCode", -1L);
            if (code < 0) continue;
            String name = v.optString("versionName", "");
            if (name.isEmpty()) name = String.valueOf(code);
            String file = pkg + "_" + code + ".apk";
            Release rel = new Release(name, name, "", false);
            rel.assets.add(new Release.Asset(file, 0L, "https://f-droid.org/repo/" + file));
            out.add(rel);
        }
        return out;
    }

    private static boolean isApk(String name) {
        return name.toLowerCase(Locale.ROOT).endsWith(".apk");
    }

    /** The link name when it is an apk name, else the last part of the url when that is one. */
    private static String fileName(String linkName, String url) {
        if (isApk(linkName)) return linkName;
        int cut = url.indexOf('?');
        String path = cut >= 0 ? url.substring(0, cut) : url;
        String last = path.substring(path.lastIndexOf('/') + 1);
        try {
            last = URLDecoder.decode(last, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {
            // Keep the raw segment.
        }
        return isApk(last) ? last : null;
    }

    private static String day(String iso) {
        return iso.length() >= 10 ? iso.substring(0, 10) : "";
    }

    // ---- http -------------------------------------------------------------------------------

    private static String get(String api, String accept) throws SourceException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(api).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("Accept", accept);
            c.setRequestProperty("User-Agent", "kedi_zero");
            int code = c.getResponseCode();
            if (code == 404) throw new SourceException("Not found at the source", false);
            if (code == 403 || code == 429) {
                boolean limited = code == 429 || "0".equals(c.getHeaderField("X-RateLimit-Remaining"));
                throw new SourceException(limited ? "Rate limit reached, try again later" : "The source refused the request", limited);
            }
            if (code != 200) throw new SourceException("The source answered HTTP " + code, false);
            return readAll(c.getInputStream());
        } catch (IOException e) {
            throw new SourceException("Network error", false);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BODY) throw new IOException("too large");
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
