package com.rama.kedi_zero.activities;

import android.app.Activity;
import android.view.View;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.managers.ZoomManager;

public abstract class BaseActivity extends Activity {
    private static int started;

    /** True while any screen of the app is on display. */
    public static boolean isVisible() {
        return started > 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        started++;
    }

    @Override
    protected void onStop() {
        super.onStop();
        started--;
    }

    @Override
    protected void onResume() {
        super.onResume();
        View root = findViewById(R.id.root);
        if (root != null) {
            ZoomManager.apply(this, root);
        }
    }
}
