package com.rama.kedi_zero.widgets;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.rama.kedi_zero.R;
import com.rama.kedi_zero.helpers.Haptics;

/**
 * A text field with a save disk next to it. Nothing is saved while typing or when the field loses
 * focus: the value only goes out when the disk is clicked. The disk is dimmed while the text is the
 * same as the last saved value.
 */
public class WdTextbox extends LinearLayout {
    public interface OnSaveListener {
        void onSave(String value);
    }

    private static final float CLEAN_ALPHA = 0.4f;

    private final EditText edit;
    private final ImageView saveIcon;
    private String saved = "";
    private OnSaveListener listener;

    public WdTextbox(Context context) {
        this(context, null);
    }

    public WdTextbox(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.wd_textbox, this, true);
        edit = findViewById(R.id.textbox_edit);
        saveIcon = findViewById(R.id.textbox_save_icon);
        // Ids repeat when several boxes share a screen, so do not let the system restore by id.
        edit.setSaveEnabled(false);

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.WdTextbox);
            try {
                String hint = a.getString(R.styleable.WdTextbox_hint);
                if (hint != null) edit.setHint(hint);
                switch (a.getInt(R.styleable.WdTextbox_inputKind, 0)) {
                    case 1:
                        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                        break;
                    case 2:
                        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
                        break;
                    default:
                        edit.setInputType(InputType.TYPE_CLASS_TEXT);
                }
                int max = a.getInt(R.styleable.WdTextbox_maxChars, 0);
                if (max > 0) edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
            } finally {
                a.recycle();
            }
        }
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // Done only closes the keyboard. Saving is the disk's job.
        edit.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) hideKeyboard();
            return false;
        });
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateDirty();
            }
        });
        findViewById(R.id.textbox_save).setOnClickListener(Haptics.onClick(v -> {
            hideKeyboard();
            edit.clearFocus();
            if (listener != null) listener.onSave(getText());
            // The listener may normalize the text through setText; either way what is shown now is saved.
            saved = getText();
            updateDirty();
        }));
        updateDirty();
    }

    public void setOnSaveListener(OnSaveListener listener) {
        this.listener = listener;
    }

    public String getText() {
        return edit.getText().toString();
    }

    /** Sets the text and treats it as the saved value. */
    public void setText(String text) {
        saved = text == null ? "" : text;
        edit.setText(saved);
        edit.setSelection(edit.getText().length());
        updateDirty();
    }

    private void updateDirty() {
        saveIcon.setAlpha(getText().equals(saved) ? CLEAN_ALPHA : 1f);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(edit.getWindowToken(), 0);
    }
}
