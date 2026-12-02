package com.rama.kedi_zero.activities;

import android.app.Activity;
import android.view.View;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.managers.ZoomManager;

public abstract class BaseActivity extends Activity {
    @Override
    protected void onResume() {
        super.onResume();
        View root = findViewById(R.id.root);
        if (root != null) {
            ZoomManager.apply(this, root);
        }
    }
}
