package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;

/**
 * Shows what a QR code contains. Started with the text, with a picture shared from another app,
 * or with nothing, in which case the user picks a picture.
 */
public class ScanResultActivity extends Activity {
    static final String TEXT = "text";
    private static final int PICK = 1;
    private String text;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        text = savedInstanceState != null ? savedInstanceState.getString(TEXT)
                : getIntent().getStringExtra(TEXT);
        if (text != null) {
            show();
        } else if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
            Uri shared = getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            // Only content shared through a provider; never open file paths named by another app.
            if (shared != null && "content".equals(shared.getScheme())) decode(shared);
            else fail();
        } else {
            Ui.screen(this, "Scan from a picture");
            if (savedInstanceState == null) {
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
                        .addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(pick, "Choose a picture"), PICK);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(TEXT, text);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) finish();
        else decode(data.getData());
    }

    private void decode(Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2000) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            Bitmap bmp;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                bmp = BitmapFactory.decodeStream(in, null, o);
            }
            if (bmp == null) {
                fail();
                return;
            }
            int w = bmp.getWidth(), h = bmp.getHeight();
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            text = new QRCodeReader().decode(
                    new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, px))),
                    Collections.singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText();
            History.add(this, text, false);
            show();
        } catch (IOException | ReaderException | RuntimeException e) {
            fail();
        }
    }

    private void fail() {
        LinearLayout c = Ui.screen(this, "No QR code found");
        c.addView(Ui.text(this, "Try a sharper picture that shows the whole code.", 16, Ui.MUTED));
        c.addView(Ui.button(this, "Back", true, v -> finish()));
    }

    private void show() {
        LinearLayout c = Ui.screen(this, "QR code");
        TextView body = Ui.text(this, text, 17, 0xFFFFFFFF);
        body.setTextIsSelectable(true);
        c.addView(body);
        Uri uri = Uri.parse(text.trim());
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String label = null;
        switch (scheme) {
            case "http":
            case "https":
                label = "Open link";
                break;
            case "mailto":
                label = "Write email";
                break;
            case "tel":
                label = "Call number";
                break;
            case "sms":
            case "smsto":
                label = "Send message";
                break;
            case "geo":
                label = "Open map";
                break;
            default:
                break;
        }
        if (label != null) {
            Uri target = uri.normalizeScheme();
            // The dialler only fills in the number; the user still presses call.
            c.addView(Ui.button(this, label, true, v -> Ui.view(this, target)));
        }
        c.addView(Ui.button(this, "Copy", false, v -> Ui.copy(this, text)));
        c.addView(Ui.button(this, "Share", false, v -> Ui.shareText(this, text)));
        c.addView(Ui.button(this, "Show as QR code", false, v -> startActivity(
                new Intent(this, CreateActivity.class).putExtra(CreateActivity.RAW, text))));
    }
}
