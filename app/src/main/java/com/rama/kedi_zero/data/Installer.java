package com.rama.kedi_zero.data;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;

import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;

/** Downloads an apk and hands it to the system installer. */
public final class Installer {
    public interface Progress {
        /** Called with whole percent steps only, from the download thread. */
        void onPercent(int percent);
    }

    private Installer() {
    }

    /** Must run off the main thread. Always writes the same cache file, so old downloads never pile up. */
    public static File download(Context context, Release.Asset asset, Progress progress) throws IOException {
        if (!SourceUrl.isTrustedDownload(asset.url)) throw new IOException("Unexpected download address");
        File dir = new File(context.getCacheDir(), "apks");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create cache folder");
        File[] old = dir.listFiles();
        if (old != null) {
            for (File f : old) {
                f.delete();
            }
        }
        File out = new File(dir, "download.apk");

        HttpURLConnection c = null;
        try {
            c = Http.open(asset.url);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "kedi_zero");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("Download failed, HTTP " + code);
            long total = asset.size > 0 ? asset.size : c.getContentLength();
            try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[64 * 1024];
                long done = 0;
                int lastPercent = -1;
                int n;
                while ((n = in.read(buf)) > 0) {
                    os.write(buf, 0, n);
                    done += n;
                    if (progress != null && total > 0) {
                        int p = (int) Math.min(100, done * 100 / total);
                        if (p != lastPercent) {
                            lastPercent = p;
                            progress.onPercent(p);
                        }
                    }
                }
            }
            return out;
        } catch (IOException e) {
            out.delete();
            throw e;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** The file the last download was written to. May not exist. */
    public static File cachedApk(Context context) {
        return new File(new File(context.getCacheDir(), "apks"), "download.apk");
    }

    public static PackageInfo archiveInfo(Context context, File apk) {
        return context.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0);
    }

    /** The installed package, or null when it is not installed (or the name is empty). */
    public static PackageInfo installed(Context context, String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            return context.getPackageManager().getPackageInfo(pkg, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    public static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    /** Installed versionName of the entry's package, or null when it is not installed. */
    public static String installedName(Context context, AppEntry entry) {
        PackageInfo info = installed(context, entry.pkg);
        if (info == null) return null;
        return info.versionName != null ? info.versionName : String.valueOf(versionCode(info));
    }

    /** Size in bytes of the installed base apk, or 0 when the app is not installed or the file cannot be read. */
    public static long installedSize(Context context, AppEntry entry) {
        PackageInfo info = installed(context, entry.pkg);
        if (info == null || info.applicationInfo == null || info.applicationInfo.sourceDir == null) return 0;
        return new File(info.applicationInfo.sourceDir).length();
    }

    /** Streams the apk into a package installer session. The system then asks the user to confirm. */
    public static void install(Context context, File apk, String entryId, String tag, String fileName) throws IOException {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int sessionId = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(sessionId);
        try {
            try (InputStream in = new FileInputStream(apk); OutputStream os = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                session.fsync(os);
            }
            Intent intent = new Intent(context, InstallReceiver.class);
            intent.setAction(InstallReceiver.ACTION);
            intent.putExtra(InstallReceiver.EXTRA_ENTRY_ID, entryId);
            intent.putExtra(InstallReceiver.EXTRA_TAG, tag);
            intent.putExtra(InstallReceiver.EXTRA_FILE, fileName);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(context, sessionId, intent, flags);
            session.commit(pending.getIntentSender());
        } catch (IOException | RuntimeException e) {
            session.abandon();
            throw e;
        } finally {
            session.close();
        }
    }
}
