package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.google.zxing.WriterException;

/** Makes QR codes without a network connection. */
public class CreateActivity extends Activity {
    static final String RAW = "raw";
    private static final String[] TYPES = {"Website or text", "WiFi", "Contact", "Phone", "Email"};
    private static final String[][] FIELDS = {
            {"Web address or any text"},
            {"Network name", "Password (leave empty if open)"},
            {"Full name", "Phone", "Email", "Company", "Website"},
            {"Phone number"},
            {"Email address"},
    };
    private static final String[] COLOR_NAMES = {"Black", "Navy", "Purple", "Green", "Burnt orange"};
    private static final int[] COLORS = {0xFF000000, 0xFF14275C, 0xFF4B1D7A, 0xFF0B5D3B, 0xFF9A3E06};

    private final EditText[] inputs = new EditText[5];
    private Spinner type;
    private Spinner color;
    private LinearLayout fields;
    private LinearLayout result;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout c = Ui.screen(this, "Make a QR code");
        type = spinner(TYPES);
        c.addView(type);
        fields = column();
        c.addView(fields);
        c.addView(Ui.text(this, "Colour", 14, Ui.MUTED));
        color = spinner(COLOR_NAMES);
        c.addView(color);
        c.addView(Ui.button(this, "Create QR code", true, v -> create()));
        result = column();
        c.addView(result);

        String raw = getIntent().getStringExtra(RAW);
        if (raw == null && Intent.ACTION_SEND.equals(getIntent().getAction())) {
            raw = getIntent().getStringExtra(Intent.EXTRA_TEXT);
        }
        final String start = raw;
        showFields(0);
        if (start != null) inputs[0].setText(start);
        type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private int shown = 0;

            @Override
            public void onItemSelected(AdapterView<?> p, View v, int position, long id) {
                if (position == shown) return;
                shown = position;
                showFields(position);
                result.removeAllViews();
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {}
        });
        if (start != null) create();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private Spinner spinner(String[] values) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setMinimumHeight(Ui.dp(this, 48));
        return s;
    }

    private void showFields(int t) {
        fields.removeAllViews();
        for (int i = 0; i < inputs.length; i++) inputs[i] = null;
        for (int i = 0; i < FIELDS[t].length; i++) {
            EditText e = new EditText(this);
            e.setHint(FIELDS[t][i]);
            e.setSaveEnabled(false);
            int input = InputType.TYPE_CLASS_TEXT;
            if (t == 0) input |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            if (t == 3 || (t == 2 && i == 1)) input = InputType.TYPE_CLASS_PHONE;
            if (t == 4 || (t == 2 && i == 2)) input |= InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
            if (t == 2 && (i == 0 || i == 3)) input |= InputType.TYPE_TEXT_FLAG_CAP_WORDS;
            if (t == 2 && i == 4) input |= InputType.TYPE_TEXT_VARIATION_URI;
            e.setInputType(input);
            inputs[i] = e;
            fields.addView(e);
        }
    }

    private String value(int i) {
        return inputs[i] == null ? "" : inputs[i].getText().toString().trim();
    }

    private void create() {
        if (value(0).isEmpty()) {
            Ui.toast(this, "Fill in " + FIELDS[type.getSelectedItemPosition()][0].toLowerCase());
            return;
        }
        final String content;
        switch (type.getSelectedItemPosition()) {
            case 1:
                // Spaces can be part of a WiFi password.
                content = QrContent.wifi(value(0), inputs[1].getText().toString());
                break;
            case 2:
                content = QrContent.contact(value(0), value(1), value(2), value(3), value(4));
                break;
            case 3:
                content = "tel:" + value(0).replace(" ", "");
                break;
            case 4:
                content = "mailto:" + value(0);
                break;
            default:
                content = QrContent.website(value(0));
                break;
        }
        final Bitmap bmp;
        try {
            bmp = Ui.qr(content, COLORS[color.getSelectedItemPosition()]);
        } catch (WriterException | IllegalArgumentException e) {
            Ui.toast(this, "That is too long for a QR code");
            return;
        }
        History.add(this, content, true);
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(fields.getWindowToken(), 0);
        result.removeAllViews();
        ImageView image = new ImageView(this);
        image.setImageBitmap(bmp);
        image.setAdjustViewBounds(true);
        image.setContentDescription("Your QR code");
        image.setPadding(0, Ui.dp(this, 16), 0, 0);
        result.addView(image);
        result.addView(Ui.button(this, "Save to gallery", true, v -> Ui.saveImage(this, bmp)));
        result.addView(Ui.button(this, "Share", false, v -> Ui.shareImage(this, bmp)));
        result.addView(Ui.button(this, "Use as My card", false, v -> {
            if (MyCardActivity.store(this, bmp)) {
                startActivity(new Intent(this, MyCardActivity.class));
            }
        }));
        image.post(() -> image.requestRectangleOnScreen(
                new android.graphics.Rect(0, 0, image.getWidth(), image.getHeight())));
    }
}
