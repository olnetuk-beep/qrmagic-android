package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Map;

/** Small helpers shared by the app's screens. */
final class Ui {
    static final int ORANGE = 0xFFF26B1D;
    static final int PANEL = 0xFF1A2238;
    static final int MUTED = 0xFFB4BCD0;
    static final int BACKGROUND = 0xFF0B1020;

    private Ui() {}

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Sets a scrolling column as the screen content, padded clear of the system bars. */
    static LinearLayout screen(Activity a, String title) {
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.ime()
                                | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(a, 20);
        column.setPadding(pad, pad, pad, pad);
        scroll.addView(column);
        a.setContentView(scroll);
        column.addView(text(a, title, 26, 0xFFFFFFFF));
        return column;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return t;
    }

    static Button button(Context c, String label, boolean primary, View.OnClickListener onClick) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(0xFFFFFFFF);
        b.setBackground(buttonBackground(c, primary ? ORANGE : PANEL));
        b.setPadding(dp(c, 12), dp(c, 14), dp(c, 12), dp(c, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 12);
        b.setLayoutParams(lp);
        b.setOnClickListener(onClick);
        return b;
    }

    // A white edge shows which button is selected when using a TV remote or keyboard (Fire TV, Android TV).
    // On a touch screen nothing changes, because touching a button doesn't select it.
    static StateListDrawable buttonBackground(Context c, int fill) {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(fill);
        normal.setCornerRadius(dp(c, 12));
        GradientDrawable selected = new GradientDrawable();
        selected.setColor(fill);
        selected.setCornerRadius(dp(c, 12));
        selected.setStroke(dp(c, 4), 0xFFFFFFFF);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_focused}, selected);
        states.addState(new int[] {}, normal);
        return states;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    static Bitmap qr(String content, int color) throws WriterException {
        int size = 1024;
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 4);
        BitMatrix m = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                px[y * size + x] = m.get(x, y) ? color : 0xFFFFFFFF;
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
    }

    static void copy(Context c, String s) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("QR code", s));
        toast(c, "Copied");
    }

    static void shareText(Context c, String s) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s);
        c.startActivity(Intent.createChooser(i, "Share"));
    }

    static void shareImage(Context c, Bitmap bmp) {
        try {
            File dir = new File(c.getCacheDir(), "share");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No cache folder");
            File file = new File(dir, "qr-code.png");
            try (OutputStream out = new FileOutputStream(file)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            Uri uri = FileProvider.getUriForFile(c, c.getString(R.string.providerAuthority), file);
            Intent i = new Intent(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("QR code", uri));
            c.startActivity(Intent.createChooser(i, "Share QR code"));
        } catch (IOException e) {
            toast(c, "Could not share the image");
        }
    }

    /** Saves to the gallery. Android 9 and older would need a storage permission, so share instead. */
    static void saveImage(Context c, Bitmap bmp) {
        if (Build.VERSION.SDK_INT < 29) {
            shareImage(c, bmp);
            return;
        }
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "qr-" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/QR MAGIC");
        try {
            Uri uri = c.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("No gallery entry");
            try (OutputStream out = c.getContentResolver().openOutputStream(uri)) {
                if (out == null || !bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IOException("Write failed");
                }
            }
            toast(c, "Saved to Pictures/QR MAGIC");
        } catch (IOException | RuntimeException e) {
            toast(c, "Could not save the image");
        }
    }

    private static final String SILK = "com.amazon.cloud9"; // Amazon's own browser on Fire TV

    /**
     * Opens a link outside the app. On TVs, web links go to a real browser: other apps (video players,
     * for example) can make themselves the default for every web link, and would open it instead.
     */
    static void view(Context c, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        if (!(c instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String scheme = uri.getScheme();
        boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        try {
            if (web && isTv(c)) {
                if (installed(c, SILK)) {
                    intent.setPackage(SILK);
                    c.startActivity(intent);
                } else {
                    c.startActivity(Intent.createChooser(intent, "Open with"));
                }
            } else {
                c.startActivity(intent);
            }
        } catch (ActivityNotFoundException | SecurityException e) {
            toast(c, "No app can open this");
        }
    }

    private static boolean installed(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Opens a page of qrmagic.co.uk in the full-screen web view of the site. */
    static void website(Context c, String path) {
        // Tells the site where the app came from: Google Play installs hide tip and payment links (Play's rules)
        String from = Updater.available(c) ? "android" : "play";
        String url = "https://qrmagic.co.uk" + path + (path.contains("?") ? "&" : "?") + "app=" + from;
        if (isTv(c)) {
            // TVs have no Chrome, and their own browser uses a mouse pointer: use the app's viewer
            c.startActivity(new Intent(c, WebActivity.class).putExtra(WebActivity.URL, url));
            return;
        }
        c.startActivity(new Intent(c, LauncherActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(url)));
    }

    /** Fire TV, Android TV and Google TV: worked with a remote, not by touch. */
    static boolean isTv(Context c) {
        android.app.UiModeManager ui = (android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE);
        if (ui != null && ui.getCurrentModeType() == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) {
            return true;
        }
        android.content.pm.PackageManager pm = c.getPackageManager();
        return pm.hasSystemFeature("amazon.hardware.fire_tv")
                || pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK);
    }
}
