package com.rama.kedi_zero.data;

import java.io.File;

/**
 * What the download service is doing right now, so any screen can show it. One download at a time.
 * Everything here is touched on the main thread only.
 */
public final class DownloadState {
    public interface Listener {
        /** The percent changed. Read it with {@link #percent()}. */
        void onProgress();

        /**
         * The download ended. apk is null when it failed, with the reason in error.
         *
         * @return true when this screen took care of what comes next (checks, dialogs, install)
         */
        boolean onFinished(String entryId, String tag, String file, File apk, String error);
    }

    private static boolean active;
    private static String entryId = "";
    private static String tag = "";
    private static String file = "";
    private static int percent;
    private static Listener listener;

    private DownloadState() {
    }

    public static boolean isActive() {
        return active;
    }

    /** True when this exact file of this app is the one downloading. */
    public static boolean isFor(String id, String releaseTag, String fileName) {
        return active && entryId.equals(id) && tag.equals(releaseTag) && file.equals(fileName);
    }

    public static int percent() {
        return percent;
    }

    static void begin(String id, String releaseTag, String fileName) {
        active = true;
        entryId = id;
        tag = releaseTag;
        file = fileName;
        percent = 0;
    }

    static void progress(int p) {
        percent = p;
        if (listener != null) listener.onProgress();
    }

    /** Ends the download. Returns true when the visible screen handled the result. */
    static boolean finish(String id, String releaseTag, String fileName, File apk, String error) {
        active = false;
        percent = 0;
        return listener != null && listener.onFinished(id, releaseTag, fileName, apk, error);
    }

    public static void setListener(Listener l) {
        listener = l;
    }

    public static void clearListener(Listener l) {
        if (listener == l) listener = null;
    }
}
