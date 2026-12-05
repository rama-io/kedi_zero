package com.rama.kedi_zero.pages;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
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
import com.rama.kedi_zero.helpers.FileSizes;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.helpers.Versions;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.ZoomManager;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.widgets.WdCollapsibleSection;

import java.util.ArrayList;
import java.util.List;

/** The main page: every tracked app with its installed and latest version. */
public final class ListPage {
    /** Icon opacity when an update is waiting or the app is not installed. It is full when everything is fine. */
    private static final float ICON_DIM_ALPHA = 0.4f;

    private static final String[] GROUP_ORDER = {
            SourceUrl.GITHUB, SourceUrl.GITLAB, SourceUrl.CODEBERG, SourceUrl.FDROID};

    private final Main main;
    private final View root;
    private final LinearLayout container;
    private final TextView empty;
    private final TextView hint;
    private final Button addButton;
    private boolean checking;

    /** Pulling the list down past the top by this much (dp) and letting go checks for updates. */
    private static final float PULL_DP = 80f;
    private float pullStartY = -1f;
    private boolean pullArmed;

    public ListPage(Main main, ViewGroup parent) {
        this.main = main;
        root = LayoutInflater.from(main).inflate(R.layout.page_list, parent, false);
        parent.addView(root);
        container = root.findViewById(R.id.list_container);
        empty = root.findViewById(R.id.list_empty);
        hint = root.findViewById(R.id.list_hint);
        addButton = root.findViewById(R.id.add_app_button);
        addButton.setOnClickListener(Haptics.onClick(v -> AddAppDialog.show(main, () -> {
            refresh();
            main.retheme();
        })));
        final float threshold = PULL_DP * main.getResources().getDisplayMetrics().density;
        root.findViewById(R.id.list_scroll).setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pullStartY = v.getScrollY() == 0 ? event.getRawY() : -1f;
                    pullArmed = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (pullStartY < 0 && v.getScrollY() == 0) pullStartY = event.getRawY();
                    if (pullStartY >= 0 && !checking) {
                        boolean armed = event.getRawY() - pullStartY > threshold;
                        if (armed != pullArmed) {
                            pullArmed = armed;
                            showHint(armed ? main.getString(R.string.hint_pull_release) : null);
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    boolean fire = pullArmed && event.getActionMasked() == MotionEvent.ACTION_UP;
                    pullArmed = false;
                    pullStartY = -1f;
                    if (fire) {
                        checkAll(true);
                    } else if (!checking) {
                        showHint(null);
                    }
                    break;
                default:
                    break;
            }
            return false; // never consume: the list scrolls as usual
        });
    }

    private void showHint(String text) {
        if (text == null) {
            hint.setVisibility(View.GONE);
        } else {
            hint.setText(FontManager.sanitizeForFont(text));
            hint.setVisibility(View.VISIBLE);
        }
    }

    public View view() {
        return root;
    }

    /** Rebuilds the rows from the store. The caller re-applies the theme afterwards. */
    public void refresh() {
        container.removeAllViews();
        List<AppEntry> entries = AppStore.get(main).all();
        empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        boolean first = true;
        for (String type : GROUP_ORDER) {
            List<AppEntry> group = new ArrayList<>();
            for (AppEntry e : entries) {
                if (type.equals(e.sourceType)) group.add(e);
            }
            if (group.isEmpty()) continue;
            if (!first) container.addView(gap());
            first = false;
            container.addView(buildGroup(type, group));
        }
    }

    /** One collapsible group per source, titled with the source name. */
    private View buildGroup(String type, List<AppEntry> apps) {
        WdCollapsibleSection section = new WdCollapsibleSection(main);
        section.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        section.setHeader(SourceUrl.label(type));
        section.setKey("list:section:" + type);
        for (AppEntry e : apps) {
            section.getContent().addView(buildRow(e, section.getContent()));
        }
        FontManager.apply(section, FontManager.getJersey25(main));
        ZoomManager.apply(main, section);
        return section;
    }

    private View gap() {
        View v = new View(main);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                main.getResources().getDimensionPixelSize(R.dimen.space_between_elements)));
        return v;
    }

    private View buildRow(final AppEntry e, ViewGroup parent) {
        View row = LayoutInflater.from(main).inflate(R.layout.list_item_app, parent, false);
        FontManager.apply(row, FontManager.getJersey25(main));
        ((TextView) row.findViewById(R.id.app_title)).setText(FontManager.sanitizeForFont(e.name));
        ((TextView) row.findViewById(R.id.app_id)).setText(FontManager.sanitizeForFont(e.pkg.isEmpty() ? SourceUrl.shortName(e.url) : e.pkg));

        boolean update = UpdateChecker.hasUpdate(main, e);
        boolean installedOk = Installer.installedName(main, e) != null;
        row.findViewById(R.id.app_icon_bg).setAlpha(installedOk && !update ? 1f : ICON_DIM_ALPHA);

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

        // Size of the installed apk, same format as the sizes in the versions list.
        TextView sizeView = row.findViewById(R.id.app_size);
        long size = Installer.installedSize(main, e);
        if (size > 0) {
            sizeView.setText(FontManager.sanitizeForFont(FileSizes.format(size)));
        } else {
            sizeView.setVisibility(View.GONE);
        }

        final String id = e.id;
        row.setOnClickListener(Haptics.onClick(v -> {
            Intent intent = new Intent(main, AppDetail.class);
            intent.putExtra(AppDetail.EXTRA_ID, id);
            main.startActivity(intent);
        }));
        return row;
    }

    /**
     * Checks every source in the background.
     *
     * @param manual true when the user pulled the list down, which also shows the result as a toast
     */
    public void checkAll(final boolean manual) {
        if (checking) return;
        if (AppStore.get(main).all().isEmpty()) return;
        checking = true;
        showHint(main.getString(R.string.label_checking_updates));
        Tasks.io(() -> {
            final int[] result = UpdateChecker.checkAll(main.getApplicationContext());
            Tasks.main(() -> {
                checking = false;
                if (!main.alive()) return;
                showHint(null);
                refresh();
                main.retheme();
                if (manual) {
                    Toast.makeText(main, main.getString(R.string.toast_checked, result[0], result[1]), Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}
