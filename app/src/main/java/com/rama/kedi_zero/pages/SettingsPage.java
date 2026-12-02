package com.rama.kedi_zero.pages;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.activities.About;
import com.rama.kedi_zero.activities.Main;
import com.rama.kedi_zero.data.Backup;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.PrefsManager;
import com.rama.kedi_zero.managers.ThemeManager;
import com.rama.kedi_zero.managers.ZoomManager;
import com.rama.kedi_zero.objects.PrefTheme;
import com.rama.kedi_zero.objects.Themes;
import com.rama.kedi_zero.widgets.WdRadio;
import com.rama.kedi_zero.widgets.WdRadioGroup;
import com.rama.kedi_zero.widgets.WdTextbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Data import/export, zoom and theme. */
public final class SettingsPage {
    private static final int MAX_IMPORT_BYTES = 2 * 1024 * 1024;

    private final Main main;
    private final View root;
    private final PrefsManager prefs;
    private final WdTextbox zoom;

    public SettingsPage(Main main, ViewGroup parent) {
        this.main = main;
        this.prefs = PrefsManager.getInstance(main);
        root = LayoutInflater.from(main).inflate(R.layout.page_settings, parent, false);
        parent.addView(root);
        zoom = root.findViewById(R.id.zoom);
        setupData();
        setupZoom();
        setupAppearance();
        root.findViewById(R.id.go_about).setOnClickListener(Haptics.onClick(v -> main.startActivity(new Intent(main, About.class))));
    }

    public View view() {
        return root;
    }

    // ---- data -------------------------------------------------------------------------------

    private void setupData() {
        root.findViewById(R.id.export_button).setOnClickListener(Haptics.onClick(v -> startExport()));
        root.findViewById(R.id.import_button).setOnClickListener(Haptics.onClick(v -> startImport()));
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        String stamp = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        intent.putExtra(Intent.EXTRA_TITLE, "kedi_zero_backup_" + stamp + ".json");
        launchPicker(intent, Main.REQ_EXPORT);
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        launchPicker(intent, Main.REQ_IMPORT);
    }

    @SuppressWarnings("deprecation")
    private void launchPicker(Intent intent, int request) {
        try {
            main.startActivityForResult(intent, request);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(main, R.string.err_no_file_picker, Toast.LENGTH_SHORT).show();
        }
    }

    /** Forwarded from Main.onActivityResult. */
    public void onResult(int request, int result, Intent data) {
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (request == Main.REQ_EXPORT) {
            runExport(uri);
        } else if (request == Main.REQ_IMPORT) {
            runImport(uri);
        }
    }

    private void runExport(final Uri uri) {
        Tasks.io(() -> {
            boolean ok = true;
            try {
                byte[] bytes = Backup.export(main).getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = main.getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException("no stream");
                    out.write(bytes);
                }
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            Tasks.main(() -> {
                if (!main.alive()) return;
                Toast.makeText(main, success ? R.string.toast_export_done : R.string.err_file_access, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void runImport(final Uri uri) {
        Tasks.io(() -> {
            Backup.Result result = null;
            int errorRes = 0;
            try {
                String text = readLimited(uri);
                result = Backup.importJson(main, text);
            } catch (IOException | SecurityException e) {
                errorRes = R.string.err_file_access;
            } catch (IllegalArgumentException e) {
                errorRes = R.string.err_bad_backup;
            }
            final Backup.Result done = result;
            final int error = errorRes;
            Tasks.main(() -> {
                if (!main.alive()) return;
                if (done == null) {
                    Toast.makeText(main, error, Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(main, main.getString(R.string.toast_import_done, done.added, done.replaced, done.skipped), Toast.LENGTH_LONG).show();
                // Theme, zoom and the radio buttons all read the stored settings, so rebuild the screen.
                main.recreate();
            });
        });
    }

    private String readLimited(Uri uri) throws IOException {
        try (InputStream in = main.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_IMPORT_BYTES) throw new IOException("too large");
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    // ---- zoom -------------------------------------------------------------------------------

    private void setupZoom() {
        zoom.setText(String.valueOf(ZoomManager.getPercent(main)));
        // Saved only when the disk is clicked, never while typing or on focus loss.
        zoom.setOnSaveListener(value -> {
            int percent;
            try {
                percent = ZoomManager.clamp(Integer.parseInt(value.trim()));
            } catch (NumberFormatException e) {
                percent = ZoomManager.getPercent(main);
            }
            prefs.setZoomPercent(percent);
            zoom.setText(String.valueOf(percent));
            ZoomManager.apply(main, main.findViewById(R.id.root));
        });
    }

    // ---- appearance -------------------------------------------------------------------------

    private void setupAppearance() {
        WdRadioGroup themeGroup = root.findViewById(R.id.theme_group);
        String currentFlavor = prefs.getFlavor();
        for (final Themes.Flavor flavor : Themes.flavors()) {
            WdRadio radio = themeGroup.addOption(flavor.label);
            radio.setChecked(flavor.id.equals(currentFlavor));
            radio.setOnClickListener(v -> {
                prefs.setFlavor(flavor.id);
                updateAccentVisibility();
                main.retheme();
            });
        }
        FontManager.apply(themeGroup, FontManager.getJersey25(main));

        WdRadioGroup accentGroup = root.findViewById(R.id.accent_group);
        String currentAccent = prefs.getAccent();
        boolean random = PrefTheme.ACCENT_RANDOM.equals(currentAccent);
        WdRadio randomRadio = accentGroup.addOption(main.getString(R.string.label_accent_random));
        randomRadio.setChecked(random);
        randomRadio.setOnClickListener(v -> {
            prefs.setAccent(PrefTheme.ACCENT_RANDOM);
            ThemeManager.roll(main);
            main.retheme();
        });
        for (final Themes.Accent accent : Themes.accents()) {
            WdRadio radio = accentGroup.addOption(accent.label);
            radio.setChecked(!random && accent.id.equals(currentAccent));
            radio.setOnClickListener(v -> {
                prefs.setAccent(accent.id);
                main.retheme();
            });
        }
        FontManager.apply(accentGroup, FontManager.getJersey25(main));
        updateAccentVisibility();
    }

    /** Fixed palettes (the mono ones) have no accents, so the picker is hidden for them. */
    private void updateAccentVisibility() {
        int visibility = Themes.hasAccents(prefs.getFlavor()) ? View.VISIBLE : View.GONE;
        root.findViewById(R.id.accent_section).setVisibility(visibility);
        root.findViewById(R.id.accent_separator).setVisibility(visibility);
    }
}
