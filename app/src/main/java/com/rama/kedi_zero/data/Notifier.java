package com.rama.kedi_zero.data;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.activities.AppDetail;

/** Notifications for downloads and for the install request. */
final class Notifier {
    static final int ID_PROGRESS = 1;
    private static final String CH_PROGRESS = "downloads";
    private static final String CH_ACTION = "installs";

    private Notifier() {
    }

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_PROGRESS,
                c.getString(R.string.notif_channel_downloads), NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_ACTION,
                c.getString(R.string.notif_channel_installs), NotificationManager.IMPORTANCE_HIGH));
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder builder(Context c, String channel) {
        if (Build.VERSION.SDK_INT >= 26) return new Notification.Builder(c, channel);
        Notification.Builder b = new Notification.Builder(c);
        b.setPriority(CH_ACTION.equals(channel) ? Notification.PRIORITY_HIGH : Notification.PRIORITY_LOW);
        return b;
    }

    /** Ongoing progress notification. Tapping it opens the app page. */
    static Notification progress(Context c, String appName, String fileName, int percent, PendingIntent open) {
        return builder(c, CH_PROGRESS)
                .setSmallIcon(R.drawable.px_android)
                .setContentTitle(c.getString(R.string.notif_downloading, appName))
                .setContentText(fileName)
                .setProgress(100, percent, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .build();
    }

    /** A notification that asks for the user's attention and opens something when tapped. */
    static void post(Context c, int id, String title, String text, PendingIntent tap) {
        ensureChannels(c);
        Notification n = builder(c, CH_ACTION)
                .setSmallIcon(R.drawable.px_android)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build();
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, n);
    }

    static void update(Context c, Notification n) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(ID_PROGRESS, n);
    }

    static void cancel(Context c, int id) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(id);
    }

    /** One notification slot per app, so a newer message replaces an older one. */
    static int idFor(String entryId) {
        return 1000 + (entryId == null ? 0 : entryId.hashCode() & 0xFFFFF);
    }

    private static int immutable() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    static PendingIntent openApp(Context c, String entryId) {
        Intent i = new Intent(c, AppDetail.class).putExtra(AppDetail.EXTRA_ID, entryId);
        return PendingIntent.getActivity(c, idFor(entryId), i, PendingIntent.FLAG_UPDATE_CURRENT | immutable());
    }

    /** Opens the app page and asks it to run the checks on the downloaded file. */
    static PendingIntent review(Context c, String entryId, String tag, String file) {
        Intent i = new Intent(c, AppDetail.class)
                .putExtra(AppDetail.EXTRA_ID, entryId)
                .putExtra(AppDetail.EXTRA_REVIEW_TAG, tag)
                .putExtra(AppDetail.EXTRA_REVIEW_FILE, file);
        return PendingIntent.getActivity(c, idFor(entryId) + 1, i, PendingIntent.FLAG_UPDATE_CURRENT | immutable());
    }

    static PendingIntent activity(Context c, int code, Intent intent) {
        return PendingIntent.getActivity(c, code, intent, PendingIntent.FLAG_UPDATE_CURRENT | immutable());
    }
}
