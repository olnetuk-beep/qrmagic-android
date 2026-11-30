package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Shows one saved picture (a digital card or QR code) at full brightness, with no signal needed. */
public class MyCardActivity extends Activity {
    private static final int PICK = 1;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "my-card.png");
    }

    static boolean store(Context c, Bitmap bmp) {
        try (OutputStream out = new FileOutputStream(file(c))) {
            return bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            Ui.toast(c, "Could not save your card");
            return false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        LinearLayout c = Ui.screen(this, "My card");
        Bitmap card = file(this).exists() ? BitmapFactory.decodeFile(file(this).getPath()) : null;
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = card != null ? 1f
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(window);
        if (card != null) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            ImageView image = new ImageView(this);
            image.setImageBitmap(card);
            image.setAdjustViewBounds(true);
            image.setContentDescription("Your card");
            c.addView(image);
            c.addView(Ui.button(this, "Share", true, v -> Ui.shareImage(this, card)));
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            c.addView(Ui.text(this, "Keep your card or QR code one tap away. Choose a picture, "
                    + "or make a contact QR code and tap \"Use as My card\".", 16, 0xFFFFFFFF));
            c.addView(Ui.button(this, "Make a QR code", true,
                    v -> startActivity(new Intent(this, CreateActivity.class))));
        }
        c.addView(Ui.button(this, "Choose a picture", false, v -> {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(pick, "Choose your card"), PICK);
        }));
        c.addView(Ui.button(this, "Design a card online", false,
                v -> Ui.website(this, "/business-card")));
        if (card != null) {
            c.addView(Ui.button(this, "Remove card", false, v -> {
                if (file(this).delete()) render();
            }));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2400) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                Bitmap bmp = BitmapFactory.decodeStream(in, null, o);
                if (bmp == null) Ui.toast(this, "That is not a picture");
                else store(this, bmp);
            }
        } catch (IOException | RuntimeException e) {
            Ui.toast(this, "Could not open that picture");
        }
    }
}
