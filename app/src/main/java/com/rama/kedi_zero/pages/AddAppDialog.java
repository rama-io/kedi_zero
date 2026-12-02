package com.rama.kedi_zero.pages;

import android.app.Dialog;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.activities.Main;
import com.rama.kedi_zero.data.AppStore;
import com.rama.kedi_zero.data.Sources;
import com.rama.kedi_zero.helpers.DialogHelper;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;
import com.rama.kedi_zero.widgets.WdTextbox;

import java.util.List;

/** Add an app from one repository link. The source is picked from the link and checked before saving. */
public final class AddAppDialog {
    private final Main main;
    private final Runnable onAdded;
    private Dialog dialog;
    private WdTextbox urlField;
    private TextView status;
    private boolean busy;

    private AddAppDialog(Main main, Runnable onAdded) {
        this.main = main;
        this.onAdded = onAdded;
    }

    /** Opens the dialog. onAdded runs on the main thread after the app was saved. */
    public static void show(Main main, Runnable onAdded) {
        new AddAppDialog(main, onAdded).open();
    }

    private void open() {
        dialog = DialogHelper.show(main, R.layout.dialog_add_app, (view, d) -> {
            urlField = view.findViewById(R.id.add_url);
            status = view.findViewById(R.id.add_status);
            // The disk next to the field adds the app too, same as the button.
            urlField.setOnSaveListener(value -> submit());
            if (d.getWindow() != null) {
                d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        });
    }

    private void showError(String message) {
        if (dialog.isShowing()) {
            status.setText(FontManager.sanitizeForFont(message));
            status.setVisibility(android.view.View.VISIBLE);
        } else {
            Toast.makeText(main, FontManager.sanitizeForFont(message), Toast.LENGTH_LONG).show();
        }
    }

    private void submit() {
        if (busy) return;
        final AppEntry entry = AppEntry.create(urlField.getText());
        if (entry == null) {
            showError(main.getString(R.string.err_invalid_repo));
            return;
        }
        if (AppStore.get(main).hasUrl(entry.url)) {
            showError(main.getString(R.string.err_duplicate));
            return;
        }
        status.setVisibility(android.view.View.GONE);

        busy = true;
        Tasks.io(() -> {
            List<Release> releases = null;
            String error = null;
            try {
                releases = Sources.fetchReleases(entry.url, 15);
                if (releases.isEmpty()) error = main.getString(R.string.err_no_releases);
            } catch (Sources.SourceException e) {
                error = e.getMessage();
            }
            final List<Release> found = releases;
            final String failure = error;
            Tasks.main(() -> {
                busy = false;
                if (!main.alive()) return;
                if (failure != null) {
                    showError(failure);
                    return;
                }
                entry.latestTag = found.get(0).tag;
                entry.checkedAt = System.currentTimeMillis();
                AppStore.get(main).add(entry);
                if (dialog.isShowing()) dialog.dismiss();
                Toast.makeText(main, R.string.toast_app_added, Toast.LENGTH_SHORT).show();
                onAdded.run();
            });
        });
    }
}