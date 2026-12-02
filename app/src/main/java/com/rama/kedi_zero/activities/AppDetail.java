package com.rama.kedi_zero.activities;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.data.AppStore;
import com.rama.kedi_zero.data.Installer;
import com.rama.kedi_zero.data.SourceUrl;
import com.rama.kedi_zero.data.Sources;
import com.rama.kedi_zero.helpers.DialogHelper;
import com.rama.kedi_zero.helpers.FileSizes;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.helpers.SystemBars;
import com.rama.kedi_zero.helpers.Tasks;
import com.rama.kedi_zero.helpers.Versions;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.ThemeManager;
import com.rama.kedi_zero.managers.ZoomManager;
import com.rama.kedi_zero.objects.AppEntry;
import com.rama.kedi_zero.objects.Release;
import com.rama.kedi_zero.widgets.WdTextbox;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * One tracked app: its source route, and every file of every version the source offers.
 * Each file is its own row so variants (f-droid, signer, regular builds) can be told apart.
 */
public class AppDetail extends BaseActivity {
    public static final String EXTRA_ID = "id";

    private AppEntry entry;
    private View root;
    private TextView title, pkgText, installedText, latestText, status, emptyText;
    private WdTextbox sourceBox;
    private LinearLayout versions;
    private Button refreshButton;
    private List<Release> releases = new ArrayList<>();
    private boolean loading;
    private boolean downloading;
    private static final float ICON_IDLE_ALPHA = 0.4f;
    private String activeTag, activeFile;
    private int activePercent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_detail);
        root = findViewById(R.id.root);
        SystemBars.applyInsets(root);
        FontManager.apply(root, FontManager.getJersey25(this));

        entry = AppStore.get(this).find(getIntent().getStringExtra(EXTRA_ID));
        if (entry == null) {
            finish();
            return;
        }
        title = findViewById(R.id.detail_title);
        pkgText = findViewById(R.id.detail_pkg);
        installedText = findViewById(R.id.detail_installed);
        latestText = findViewById(R.id.detail_latest);
        status = findViewById(R.id.detail_status);
        emptyText = findViewById(R.id.detail_empty);
        sourceBox = findViewById(R.id.detail_source);
        versions = findViewById(R.id.detail_versions);
        refreshButton = findViewById(R.id.detail_refresh);

        sourceBox.setText(entry.url);
        sourceBox.setOnSaveListener(this::saveSource);
        refreshButton.setOnClickListener(Haptics.onClick(v -> loadReleases()));
        findViewById(R.id.detail_remove).setOnClickListener(Haptics.onClick(v -> confirmRemove()));
        findViewById(R.id.go_back).setOnClickListener(Haptics.onClick(v -> finish()));

        updateHeader();
        loadReleases();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (entry == null) return;
        // Coming back from the installer: the installed version may have changed.
        AppEntry fresh = AppStore.get(this).find(entry.id);
        if (fresh == null) {
            finish();
            return;
        }
        entry = fresh;
        updateHeader();
        renderVersions();
    }

    private boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    private void toast(String text) {
        Toast.makeText(this, FontManager.sanitizeForFont(text), Toast.LENGTH_LONG).show();
    }

    private void setStatus(String text) {
        if (text == null || text.isEmpty()) {
            status.setVisibility(View.GONE);
        } else {
            status.setText(FontManager.sanitizeForFont(text));
            status.setVisibility(View.VISIBLE);
        }
    }

    // ---- header -----------------------------------------------------------------------------

    private void updateHeader() {
        title.setText(FontManager.sanitizeForFont(entry.name));
        pkgText.setText(FontManager.sanitizeForFont(entry.pkg.isEmpty() ? SourceUrl.shortName(entry.url) : entry.pkg));
        String installed = Installer.installedName(this, entry);
        if (installed == null) {
            installed = getString(entry.pkg.isEmpty() ? R.string.label_version_unknown : R.string.label_version_not_installed);
        }
        installedText.setText(FontManager.sanitizeForFont(getString(R.string.label_detail_installed, installed)));
        String latest = entry.latestTag.isEmpty() ? "-" : entry.latestTag;
        latestText.setText(FontManager.sanitizeForFont(getString(R.string.label_detail_latest, latest)));
    }

    // ---- source route -----------------------------------------------------------------------

    /** Called only when the disk next to the source field is clicked. */
    private void saveSource(String value) {
        SourceUrl.Parsed p = SourceUrl.parse(value);
        if (p == null) {
            Toast.makeText(this, R.string.err_invalid_repo, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!p.url.equalsIgnoreCase(entry.url) && AppStore.get(this).hasUrl(p.url)) {
            Toast.makeText(this, R.string.err_duplicate, Toast.LENGTH_SHORT).show();
            return;
        }
        entry.url = p.url;
        entry.sourceType = p.type;
        entry.latestTag = "";
        // F-Droid links carry the package name; for other sources keep what we already know.
        if (!p.pkg.isEmpty()) entry.pkg = p.pkg;
        AppStore.get(this).update(entry);
        sourceBox.setText(p.url);
        Toast.makeText(this, R.string.toast_source_saved, Toast.LENGTH_SHORT).show();
        updateHeader();
        loadReleases();
    }

    // ---- versions ---------------------------------------------------------------------------

    private void loadReleases() {
        if (loading) return;
        loading = true;
        refreshButton.setEnabled(false);
        setStatus(getString(R.string.label_loading));
        final String url = entry.url;
        Tasks.io(() -> {
            List<Release> found = null;
            String error = null;
            try {
                found = Sources.fetchReleases(url, 50);
            } catch (Sources.SourceException e) {
                error = e.getMessage();
            }
            final List<Release> result = found;
            final String failure = error;
            Tasks.main(() -> {
                loading = false;
                if (!alive()) return;
                refreshButton.setEnabled(true);
                // The route may have been changed while this request was running.
                if (!url.equals(entry.url)) return;
                if (failure != null) {
                    releases = new ArrayList<>();
                    setStatus(failure);
                } else {
                    releases = result;
                    setStatus(null);
                    if (!result.isEmpty()) {
                        entry.latestTag = result.get(0).tag;
                        entry.checkedAt = System.currentTimeMillis();
                        AppStore.get(this).update(entry);
                    }
                }
                updateHeader();
                renderVersions();
            });
        });
    }

    private void renderVersions() {
        versions.removeAllViews();
        emptyText.setVisibility(releases.isEmpty() && !loading ? View.VISIBLE : View.GONE);
        emptyText.setText(R.string.label_no_versions);
        String installedName = Installer.installedName(this, entry);
        boolean fileKnown = !entry.installedFile.isEmpty() && !entry.installedTag.isEmpty();
        for (final Release rel : releases) {
            for (final Release.Asset asset : rel.assets) {
                View row = LayoutInflater.from(this).inflate(R.layout.list_item_release, versions, false);
                FontManager.apply(row, FontManager.getJersey25(this));
                ((TextView) row.findViewById(R.id.release_tag)).setText(FontManager.sanitizeForFont(rel.tag));
                ((TextView) row.findViewById(R.id.release_file)).setText(FontManager.sanitizeForFont(asset.name));
                TextView dateView = row.findViewById(R.id.release_date);
                String date = releaseDate(rel);
                if (date.isEmpty()) {
                    dateView.setVisibility(View.GONE);
                } else {
                    dateView.setText(FontManager.sanitizeForFont(date));
                }
                TextView sizeView = row.findViewById(R.id.file_size);
                if (asset.size > 0) {
                    sizeView.setText(FontManager.sanitizeForFont(FileSizes.format(asset.size)));
                } else {
                    sizeView.setVisibility(View.GONE);
                }
                // When we know which file we installed, only that file is marked; otherwise every file of the tag.
                boolean marked = installedName != null && (fileKnown
                        ? Versions.same(entry.installedTag, rel.tag) && entry.installedFile.equals(asset.name)
                        : Versions.same(installedName, rel.tag));
                row.findViewById(R.id.release_icon).setAlpha(marked ? 1f : ICON_IDLE_ALPHA);
                if (rel.tag.equals(activeTag) && asset.name.equals(activeFile)) {
                    final View track = row.findViewById(R.id.progress_track);
                    final View fill = row.findViewById(R.id.progress_fill);
                    track.setVisibility(View.VISIBLE);
                    track.post(() -> setFill(track, fill, activePercent));
                }
                row.setOnClickListener(Haptics.onClick(v -> confirmSwitch(rel, asset)));
                ZoomManager.apply(this, row);
                versions.addView(row);
            }
        }
        ThemeManager.applyTheme(this, root);
    }

    /** Release date only; pre-releases keep a short marker since there is no other place for it. */
    private String releaseDate(Release rel) {
        String date = rel.date == null ? "" : rel.date;
        if (rel.prerelease) {
            String mark = getString(R.string.label_prerelease);
            date = date.isEmpty() ? mark : date + " - " + mark;
        }
        return date;
    }

    // ---- per-row progress -------------------------------------------------------------------

    private void setFill(View track, View fill, int percent) {
        ViewGroup.LayoutParams lp = fill.getLayoutParams();
        lp.width = track.getWidth() * Math.max(0, Math.min(100, percent)) / 100;
        fill.setLayoutParams(lp);
    }

    /** Finds the row of the file being downloaded in the current list, if it is on screen. */
    private void showProgress(String tag, String file, int percent) {
        activeTag = tag;
        activeFile = file;
        activePercent = percent;
        for (int i = 0; i < versions.getChildCount(); i++) {
            View row = versions.getChildAt(i);
            TextView t = row.findViewById(R.id.release_tag);
            TextView f = row.findViewById(R.id.release_file);
            View track = row.findViewById(R.id.progress_track);
            boolean mine = tag != null && t.getText().toString().equals(FontManager.sanitizeForFont(tag))
                    && f.getText().toString().equals(FontManager.sanitizeForFont(file));
            if (mine) {
                track.setVisibility(View.VISIBLE);
                setFill(track, row.findViewById(R.id.progress_fill), percent);
            } else {
                track.setVisibility(View.GONE);
            }
        }
    }

    // ---- switching version ------------------------------------------------------------------

    private void confirmSwitch(final Release rel, final Release.Asset asset) {
        if (downloading) return;
        DialogHelper.confirm(this,
                getString(R.string.dialog_switch_title, rel.tag),
                getString(R.string.dialog_switch_message, asset.name),
                getString(R.string.btn_switch),
                () -> beginInstall(rel, asset));
    }

    private void beginInstall(final Release rel, final Release.Asset asset) {
        if (downloading) return;
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, R.string.toast_allow_installs, Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
            try {
                startActivity(intent);
            } catch (Exception ignored) {
                // Nothing else to offer, the toast already told the user what to allow.
            }
            return;
        }
        download(rel, asset);
    }

    private void download(final Release rel, final Release.Asset asset) {
        downloading = true;
        showProgress(rel.tag, asset.name, 0);
        Tasks.io(() -> {
            File file = null;
            String error = null;
            try {
                file = Installer.download(this, asset, percent -> Tasks.main(() -> {
                    if (alive() && downloading) showProgress(rel.tag, asset.name, percent);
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
                downloading = false;
                activeTag = null;
                activeFile = null;
                if (!alive()) return;
                showProgress(null, null, 0);
                if (failure != null || apk == null) {
                    toast(failure != null ? failure : getString(R.string.err_download));
                    return;
                }
                setStatus(null);
                afterDownload(rel, asset, apk);
            });
        });
    }

    private void afterDownload(final Release rel, final Release.Asset asset, final File apk) {
        PackageInfo info = Installer.archiveInfo(this, apk);
        if (info == null || info.packageName == null) {
            toast(getString(R.string.err_invalid_apk));
            return;
        }
        final String apkPkg = info.packageName;
        if (!entry.pkg.isEmpty() && !entry.pkg.equals(apkPkg)) {
            // The apk is a different app than the one we track. Let the user decide, never switch silently.
            DialogHelper.confirm(this,
                    getString(R.string.dialog_package_title),
                    getString(R.string.dialog_package_message, entry.pkg, apkPkg),
                    getString(R.string.btn_use_package),
                    () -> {
                        entry.pkg = apkPkg;
                        AppStore.get(this).update(entry);
                        updateHeader();
                        afterDownload(rel, asset, apk);
                    });
            return;
        }
        if (entry.pkg.isEmpty()) {
            entry.pkg = apkPkg;
            AppStore.get(this).update(entry);
            updateHeader();
        }
        PackageInfo current = Installer.installed(this, apkPkg);
        if (current != null && Installer.versionCode(current) > Installer.versionCode(info)) {
            DialogHelper.confirm(this,
                    getString(R.string.dialog_downgrade_title),
                    getString(R.string.dialog_downgrade_message, entry.name),
                    getString(R.string.btn_uninstall),
                    () -> startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + apkPkg))));
            return;
        }
        try {
            Installer.install(this, apk, entry.id, rel.tag, asset.name);
            Toast.makeText(this, R.string.toast_install_waiting, Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            toast(getString(R.string.err_install_start));
        }
    }

    // ---- removing ---------------------------------------------------------------------------

    private void confirmRemove() {
        DialogHelper.confirm(this,
                getString(R.string.dialog_remove_title, entry.name),
                getString(R.string.dialog_remove_message),
                getString(R.string.btn_remove),
                () -> {
                    AppStore.get(this).remove(entry.id);
                    finish();
                });
    }
}
