package com.rama.kedi_zero.activities;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.data.UpdateChecker;
import com.rama.kedi_zero.data.UpdateJob;
import com.rama.kedi_zero.helpers.SystemBars;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.ThemeManager;
import com.rama.kedi_zero.pages.AddPage;
import com.rama.kedi_zero.pages.ListPage;
import com.rama.kedi_zero.pages.SettingsPage;
import com.rama.kedi_zero.widgets.WdNavbar;

/** Hosts the three pages (list, add, settings) above the navbar. */
public class Main extends BaseActivity {
    public static final int REQ_EXPORT = 1;
    public static final int REQ_IMPORT = 2;
    private static final String STATE_PAGE = "page";

    private ListPage listPage;
    private AddPage addPage;
    private SettingsPage settingsPage;
    private WdNavbar navbar;
    private int page = WdNavbar.LIST;
    private OnBackInvokedCallback backCallback;
    private boolean backRegistered;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        View root = findViewById(R.id.root);
        SystemBars.applyInsets(root);

        ViewGroup content = findViewById(R.id.content);
        listPage = new ListPage(this, content);
        addPage = new AddPage(this, content);
        settingsPage = new SettingsPage(this, content);
        FontManager.apply(root, FontManager.getJersey25(this));

        navbar = findViewById(R.id.navbar);
        navbar.setOnNavigateListener(this::show);

        if (Build.VERSION.SDK_INT >= 33) {
            // Apps targeting Android 16+ no longer get onBackPressed, so register for the gesture explicitly.
            backCallback = () -> show(WdNavbar.LIST);
        }
        if (savedInstanceState != null) {
            page = savedInstanceState.getInt(STATE_PAGE, WdNavbar.LIST);
        }
        show(page);

        // Once a day, in the background, even when the app is closed.
        UpdateJob.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ThemeManager.rollIfRandom(this);
        // The list may have changed while a detail screen was open.
        listPage.refresh();
        retheme();
        // Covers a day on which the background job did not run (battery saver, no network).
        if (UpdateChecker.isDue(this)) listPage.checkAll(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PAGE, page);
    }

    public void show(int target) {
        page = target;
        listPage.view().setVisibility(target == WdNavbar.LIST ? View.VISIBLE : View.GONE);
        addPage.view().setVisibility(target == WdNavbar.ADD ? View.VISIBLE : View.GONE);
        settingsPage.view().setVisibility(target == WdNavbar.SETTINGS ? View.VISIBLE : View.GONE);
        if (target == WdNavbar.LIST) listPage.refresh();
        updateBackCallback();
        retheme();
    }

    /** Re-applies the theme to everything, including rows that were just added. */
    public void retheme() {
        ThemeManager.applyTheme(this, findViewById(R.id.root));
        navbar.setActive(page, ThemeManager.currentPalette(this));
    }

    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        OnBackInvokedDispatcher dispatcher = getOnBackInvokedDispatcher();
        boolean wanted = page != WdNavbar.LIST;
        if (wanted && !backRegistered) {
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
            backRegistered = true;
        } else if (!wanted && backRegistered) {
            dispatcher.unregisterOnBackInvokedCallback(backCallback);
            backRegistered = false;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (page != WdNavbar.LIST) {
            show(WdNavbar.LIST);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        settingsPage.onResult(requestCode, resultCode, data);
    }

    /** False once the activity is going away, so late background results can be dropped. */
    public boolean alive() {
        return !isFinishing() && !isDestroyed();
    }
}
