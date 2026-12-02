package com.rama.kedi_zero.data;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.managers.FontManager;

/** Receives the result of an install session and opens the system confirmation when needed. */
public class InstallReceiver extends BroadcastReceiver {
    public static final String ACTION = "com.rama.kedi_zero.INSTALL_RESULT";
    public static final String EXTRA_ENTRY_ID = "entry_id";
    public static final String EXTRA_TAG = "tag";
    public static final String EXTRA_FILE = "file";

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                Intent confirm = confirmIntent(intent);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(confirm);
                }
                break;
            case PackageInstaller.STATUS_SUCCESS:
                String id = intent.getStringExtra(EXTRA_ENTRY_ID);
                String tag = intent.getStringExtra(EXTRA_TAG);
                String file = intent.getStringExtra(EXTRA_FILE);
                if (id != null && tag != null) {
                    AppStore.get(context).markInstalled(id, tag, file == null ? "" : file);
                }
                Toast.makeText(context, R.string.toast_install_done, Toast.LENGTH_SHORT).show();
                break;
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                Toast.makeText(context, R.string.toast_install_cancelled, Toast.LENGTH_SHORT).show();
                break;
            default:
                String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                String text = context.getString(R.string.toast_install_failed, message == null ? "" : FontManager.sanitizeForFont(message));
                Toast.makeText(context, text, Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    private static Intent confirmIntent(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        }
        return intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }
}
