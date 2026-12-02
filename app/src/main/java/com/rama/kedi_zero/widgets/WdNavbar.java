package com.rama.kedi_zero.widgets;

import android.content.Context;
import android.graphics.PorterDuff;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.helpers.Haptics;
import com.rama.kedi_zero.objects.Themes;

/** Bottom bar with the three pages: list, add and settings. */
public class WdNavbar extends LinearLayout {
    public static final int LIST = 0;
    public static final int ADD = 1;
    public static final int SETTINGS = 2;

    public interface OnNavigateListener {
        void onNavigate(int page);
    }

    private final View[] buttons = new View[3];
    private final ImageView[] icons = new ImageView[3];
    private OnNavigateListener listener;

    public WdNavbar(Context context) {
        this(context, null);
    }

    public WdNavbar(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        LayoutInflater.from(context).inflate(R.layout.wd_navbar, this, true);
        buttons[LIST] = findViewById(R.id.nav_list);
        buttons[ADD] = findViewById(R.id.nav_add);
        buttons[SETTINGS] = findViewById(R.id.nav_settings);
        icons[LIST] = findViewById(R.id.nav_list_icon);
        icons[ADD] = findViewById(R.id.nav_add_icon);
        icons[SETTINGS] = findViewById(R.id.nav_settings_icon);
        for (int i = 0; i < buttons.length; i++) {
            final int page = i;
            buttons[i].setOnClickListener(Haptics.onClick(v -> {
                if (listener != null) listener.onNavigate(page);
            }));
        }
    }

    public void setOnNavigateListener(OnNavigateListener listener) {
        this.listener = listener;
    }

    /** The active page gets the accent background and an inverted icon. Call after the theme was applied. */
    public void setActive(int page, Themes.Palette palette) {
        for (int i = 0; i < buttons.length; i++) {
            boolean active = i == page;
            buttons[i].setBackgroundColor(active ? palette.accent : palette.surface_0);
            buttons[i].setEnabled(!active);
            icons[i].setTag(active ? "base" : "text");
            icons[i].setColorFilter(active ? palette.base : palette.text, PorterDuff.Mode.SRC_IN);
        }
    }
}
