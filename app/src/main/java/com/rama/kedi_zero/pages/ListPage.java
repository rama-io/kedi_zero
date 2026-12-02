package com.rama.kedi_zero.pages;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.activities.AppDetail;
import com.rama.kedi_zero.activities.Main;
import com.rama.kedi_zero.data.AppStore;
import com.rama.kedi_zero.data.Installer;
import com.rama.kedi_zero.data.SourceUrl;
import com.rama.kedi_zero.data.UpdateChecker;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.helpers.Versions;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.ZoomManager;
import com.rama.kedi_zero.objects.AppEntry;

import java.util.List;

/** The main page: every tracked app with its installed and latest version. */
public final class ListPage {
    /** Icon circle opacity while there is nothing new. It is full when an update is available. */
    private static final float ICON_IDLE_ALPHA = 0.4f;

    private final Main main;
    private final View root;
    private final LinearLayout container;
    private final TextView empty;
    private final Button checkButton;
    private boolean checking;

    public ListPage(Main main, ViewGroup parent) {
        this.main = main;
        root = LayoutInflater.from(main).inflate(R.layout.page_list, parent, false);
        parent.addView(root);
        container = root.findViewById(R.id.list_container);
        empty = root.findViewById(R.id.list_empty);
        checkButton = root.findViewById(R.id.check_updates_button);
        checkButton.setOnClickListener(Haptics.onClick(v -> checkAll(true)));
    }

    public View view() {
        return root;
    }

    /** Rebuilds the rows from the store. The caller re-applies the theme afterwards. */
    public void refresh() {
        container.removeAllViews();
        List<AppEntry> entries = AppStore.get(main).all();
        empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        checkButton.setEnabled(!entries.isEmpty() && !checking);
        for (AppEntry e : entries) {
            container.addView(buildRow(e));
        }
    }

    private View buildRow(final AppEntry e) {
        View row = LayoutInflater.from(main).inflate(R.layout.list_item_app, container, false);
        FontManager.apply(row, FontManager.getJersey25(main));
        ((TextView) row.findViewById(R.id.app_title)).setText(FontManager.sanitizeForFont(e.name));
        ((TextView) row.findViewById(R.id.app_id)).setText(FontManager.sanitizeForFont(e.pkg.isEmpty() ? SourceUrl.shortName(e.url) : e.pkg));
        ((TextView) row.findViewById(R.id.app_icon_text)).setText(SourceUrl.initials(e.sourceType));

        boolean update = UpdateChecker.hasUpdate(main, e);
        row.findViewById(R.id.app_icon_bg).setAlpha(update ? 1f : ICON_IDLE_ALPHA);

        String installed = Installer.installedName(main, e);
        String shown;
        if (installed != null) {
            shown = installed;
        } else if (e.pkg.isEmpty()) {
            shown = main.getString(R.string.label_version_unknown);
        } else {
            shown = main.getString(R.string.label_version_not_installed);
        }
        ((TextView) row.findViewById(R.id.app_version)).setText(FontManager.sanitizeForFont(shown));

        final String id = e.id;
        row.setOnClickListener(Haptics.onClick(v -> {
            Intent intent = new Intent(main, AppDetail.class);
            intent.putExtra(AppDetail.EXTRA_ID, id);
            main.startActivity(intent);
        }));
        ZoomManager.apply(main, row);
        return row;
    }

    /**
     * Checks every source in the background.
     *
     * @param manual true when the user pressed the button, which also shows the result as a toast
     */
    public void checkAll(final boolean manual) {
        if (checking) return;
        if (AppStore.get(main).all().isEmpty()) return;
        checking = true;
        checkButton.setEnabled(false);
        checkButton.setText(R.string.btn_checking);
        Tasks.io(() -> {
            final int[] result = UpdateChecker.checkAll(main.getApplicationContext());
            Tasks.main(() -> {
                checking = false;
                if (!main.alive()) return;
                checkButton.setText(R.string.btn_check_updates);
                refresh();
                main.retheme();
                if (manual) {
                    Toast.makeText(main, main.getString(R.string.toast_checked, result[0], result[1]), Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}
