package com.rama.kedi_zero.data;

import android.content.Context;

import com.rama.kedi_zero.helpers.Versions;
import com.rama.kedi_zero.managers.PrefsManager;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;

import java.util.List;

/** Looks for new versions of every tracked app. Shared by the daily job, the button and app start. */
public final class UpdateChecker {
    public static final long INTERVAL_MS = 24L * 60 * 60 * 1000;

    private UpdateChecker() {
    }

    /** True when the last successful check is more than a day old. */
    public static boolean isDue(Context context) {
        return System.currentTimeMillis() - PrefsManager.getInstance(context).getLastCheck() >= INTERVAL_MS;
    }

    /** An installed app whose installed version differs from the latest one the source offers. */
    public static boolean hasUpdate(Context context, AppEntry entry) {
        if (entry.latestTag.isEmpty()) return false;
        String installed = Installer.installedName(context, entry);
        return installed != null && !Versions.same(installed, entry.latestTag);
    }

    /**
     * Must run off the main thread.
     *
     * @return {checked, failed}
     */
    public static int[] checkAll(Context context) {
        AppStore store = AppStore.get(context);
        int ok = 0, failed = 0;
        for (AppEntry e : store.all()) {
            try {
                List<Release> releases = Sources.fetchReleases(e.url, 15);
                if (!releases.isEmpty()) e.latestTag = releases.get(0).tag;
                e.checkedAt = System.currentTimeMillis();
                store.update(e);
                ok++;
            } catch (Sources.SourceException ex) {
                failed++;
                // Every remaining request would hit the same wall.
                if (ex.rateLimited) break;
            }
        }
        if (ok > 0) PrefsManager.getInstance(context).setLastCheck(System.currentTimeMillis());
        return new int[]{ok, failed};
    }
}
