package com.rama.kedi_zero.pages;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.activities.Main;
import com.rama.kedi_zero.data.AppStore;
import com.rama.kedi_zero.data.SourceUrl;
import com.rama.kedi_zero.data.Sources;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;
import com.rama.kedi_zero.widgets.WdNavbar;

import java.util.List;

/** Add an app from one repository link. The source is picked from the link and checked before saving. */
public final class AddPage {
    private final Main main;
    private final View root;
    private final EditText urlField;
    private final TextView status;
    private final Button addButton;
    private boolean busy;

    public AddPage(Main main, ViewGroup parent) {
        this.main = main;
        root = LayoutInflater.from(main).inflate(R.layout.page_add, parent, false);
        parent.addView(root);
        urlField = root.findViewById(R.id.add_url);
        status = root.findViewById(R.id.add_status);
        addButton = root.findViewById(R.id.add_button);
        addButton.setOnClickListener(Haptics.onClick(v -> submit()));
    }

    public View view() {
        return root;
    }

    private void showError(String message) {
        status.setText(FontManager.sanitizeForFont(message));
        status.setVisibility(View.VISIBLE);
        main.retheme();
    }

    private void submit() {
        if (busy) return;
        final AppEntry entry = AppEntry.create(urlField.getText().toString());
        if (entry == null) {
            showError(main.getString(R.string.err_invalid_repo));
            return;
        }
        if (AppStore.get(main).hasUrl(entry.url)) {
            showError(main.getString(R.string.err_duplicate));
            return;
        }
        status.setVisibility(View.GONE);

        busy = true;
        addButton.setEnabled(false);
        addButton.setText(R.string.btn_adding);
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
                addButton.setEnabled(true);
                addButton.setText(R.string.btn_add_app);
                if (failure != null) {
                    showError(failure);
                    return;
                }
                entry.latestTag = found.get(0).tag;
                entry.checkedAt = System.currentTimeMillis();
                AppStore.get(main).add(entry);
                urlField.setText("");
                Toast.makeText(main, R.string.toast_app_added, Toast.LENGTH_SHORT).show();
                main.show(WdNavbar.LIST);
            });
        });
    }
}
