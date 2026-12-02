package com.rama.kedi_zero.helpers;

import android.app.Activity;
import android.app.Dialog;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.TextView;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.managers.FontManager;
import com.rama.kedi_zero.managers.ThemeManager;
import com.rama.kedi_zero.managers.ZoomManager;

public final class DialogHelper {
    private DialogHelper() {
        // Utility class
    }

    public static Dialog show(Activity activity, int layoutResId, DialogContent content) {
        View view = LayoutInflater.from(activity).inflate(layoutResId, null);
        final Dialog dialog = new Dialog(activity, R.style.AppDialog);
        dialog.setContentView(view);
        Window window = dialog.getWindow();
        if (window != null) {
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            window.setLayout((int) (dm.widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        View cancel = view.findViewById(R.id.cancel_button);
        if (cancel != null) {
            cancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (content != null) {
            content.setup(view, dialog);
        }
        FontManager.apply(view, FontManager.getJersey25(activity));
        ThemeManager.applyTheme(activity, view);
        ZoomManager.apply(activity, view);
        dialog.show();
        return dialog;
    }

    /** A title, a message, a confirm button and a cancel button. Runs onYes after dismissing. */
    public static Dialog confirm(Activity activity, String title, String message, String yesLabel, final Runnable onYes) {
        return show(activity, R.layout.dialog_confirm, (view, dialog) -> {
            ((TextView) view.findViewById(R.id.dialog_title)).setText(FontManager.sanitizeForFont(title));
            ((TextView) view.findViewById(R.id.dialog_message)).setText(FontManager.sanitizeForFont(message));
            Button yes = view.findViewById(R.id.yes_button);
            yes.setText(yesLabel);
            yes.setOnClickListener(Haptics.onClick(v -> {
                dialog.dismiss();
                onYes.run();
            }));
        });
    }

    public interface DialogContent {
        void setup(View view, Dialog dialog);
    }
}
