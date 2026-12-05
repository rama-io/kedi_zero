package com.rama.kedi_zero.data;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;

import java.io.File;
import java.io.IOException;

/**
 * Downloads one apk in the background with a progress notification, so it keeps going whatever
 * screen you are on, or even with the app closed. When it ends, the screen that is showing handles
 * the result; if none is, the install request goes out as a notification.
 */
public class DownloadService extends Service {
    private static final String X_ID = "entry_id";
    private static final String X_TAG = "tag";
    private static final String X_NAME = "name";
    private static final String X_URL = "url";
    private static final String X_SIZE = "size";

    /** Call on the main thread. Marks the download as started right away so screens can show it. */
    public static void start(Context context, AppEntry entry, Release rel, Release.Asset asset) {
        DownloadState.begin(entry.id, rel.tag, asset.name);
        Intent i = new Intent(context, DownloadService.class)
                .putExtra(X_ID, entry.id)
                .putExtra(X_TAG, rel.tag)
                .putExtra(X_NAME, asset.name)
                .putExtra(X_URL, asset.url)
                .putExtra(X_SIZE, asset.size);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(i);
        } else {
            context.startService(i);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getStringExtra(X_ID) == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        final String entryId = intent.getStringExtra(X_ID);
        final String tag = intent.getStringExtra(X_TAG);
        final String name = intent.getStringExtra(X_NAME);
        final Release.Asset asset = new Release.Asset(name, intent.getLongExtra(X_SIZE, 0), intent.getStringExtra(X_URL));
        AppEntry entry = AppStore.get(this).find(entryId);
        final String appName = entry == null ? name : entry.name;

        Notifier.ensureChannels(this);
        final android.app.PendingIntent open = Notifier.openApp(this, entryId);
        Notification first = Notifier.progress(this, appName, name, 0, open);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(Notifier.ID_PROGRESS, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(Notifier.ID_PROGRESS, first);
        }

        final Context app = getApplicationContext();
        Tasks.io(() -> {
            File file = null;
            String error = null;
            try {
                file = Installer.download(app, asset, percent -> Tasks.main(() -> {
                    DownloadState.progress(percent);
                    Notifier.update(app, Notifier.progress(app, appName, name, percent, open));
                }));
            } catch (IOException e) {
                String reason = e instanceof javax.net.ssl.SSLException
                        ? getString(R.string.err_download_tls)
                        : e.getMessage();
                error = reason == null || reason.isEmpty()
                        ? getString(R.string.err_download)
                        : getString(R.string.err_download_reason, reason);
            }
            final File apk = file;
            final String failure = error;
            Tasks.main(() -> {
                stopForegroundCompat();
                boolean handled = DownloadState.finish(entryId, tag, name, apk, failure);
                if (!handled) headless(entryId, tag, name, apk, failure);
                stopSelf();
            });
        });
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    private void stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
    }

    /** No screen took the result: do the checks here and ask for the install with a notification. */
    private void headless(String entryId, String tag, String file, File apk, String error) {
        AppEntry entry = AppStore.get(this).find(entryId);
        if (entry == null) return;
        int id = Notifier.idFor(entryId);
        android.app.PendingIntent open = Notifier.openApp(this, entryId);
        if (apk == null) {
            Notifier.post(this, id, entry.name, error == null ? getString(R.string.err_download) : error, open);
            return;
        }
        PackageInfo info = Installer.archiveInfo(this, apk);
        if (info == null || info.packageName == null) {
            Notifier.post(this, id, entry.name, getString(R.string.err_invalid_apk), open);
            return;
        }
        String apkPkg = info.packageName;
        PackageInfo current = Installer.installed(this, apkPkg);
        boolean mismatch = !entry.pkg.isEmpty() && !entry.pkg.equals(apkPkg);
        boolean downgrade = current != null && Installer.versionCode(current) > Installer.versionCode(info);
        if (mismatch || downgrade) {
            // These need a decision from the user, which needs the app page.
            Notifier.post(this, id, entry.name, getString(R.string.notif_tap_review), Notifier.review(this, entryId, tag, file));
            return;
        }
        if (entry.pkg.isEmpty()) {
            entry.pkg = apkPkg;
            AppStore.get(this).update(entry);
        }
        try {
            // InstallReceiver turns the system's confirmation into a notification when we are in the background.
            Installer.install(this, apk, entryId, tag, file);
        } catch (IOException | RuntimeException e) {
            Notifier.post(this, id, entry.name, getString(R.string.err_install_start), open);
        }
    }
}
