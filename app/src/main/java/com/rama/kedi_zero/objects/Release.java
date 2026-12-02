package com.rama.kedi_zero.objects;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One published version of an app, with the apk files attached to it. */
public final class Release {
    public static final class Asset {
        public final String name;
        /** Bytes, or 0 when the source does not say. */
        public final long size;
        public final String url;

        public Asset(String name, long size, String url) {
            this.name = name;
            this.size = size;
            this.url = url;
        }

        /** File extension in capitals without the dot, e.g. APK. */
        public String ext() {
            int dot = name.lastIndexOf('.');
            if (dot < 0 || dot == name.length() - 1) return "?";
            return name.substring(dot + 1).toUpperCase(Locale.ROOT);
        }
    }

    public final String tag;
    public final String title;
    /** yyyy-MM-dd, or empty when the source does not say. */
    public final String date;
    public final boolean prerelease;
    public final List<Asset> assets = new ArrayList<>();

    public Release(String tag, String title, String date, boolean prerelease) {
        this.tag = tag;
        this.title = title;
        this.date = date;
        this.prerelease = prerelease;
    }
}
