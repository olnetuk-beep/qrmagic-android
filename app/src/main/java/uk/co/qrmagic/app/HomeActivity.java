package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import com.journeyapps.barcodescanner.ScanOptions;

/** The app's start screen. */
public class HomeActivity extends Activity {
    private static final int SCAN = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout c = Ui.screen(this, "QR MAGIC");
        c.addView(Ui.text(this, "Scan, make and keep QR codes on your phone", 15, Ui.MUTED));
        c.addView(Ui.button(this, "Open full QR MAGIC", true, v -> Ui.website(this, "/")));

        c.addView(Ui.text(this, "On your phone (works offline)", 14, Ui.ORANGE));
        c.addView(Ui.button(this, "Scan a QR code", true, v -> scan()));
        c.addView(Ui.button(this, "Scan from a picture", false,
                v -> open(ScanResultActivity.class)));
        c.addView(Ui.button(this, "Make a QR code", true, v -> open(CreateActivity.class)));
        c.addView(Ui.button(this, "My card", false, v -> open(MyCardActivity.class)));
        c.addView(Ui.button(this, "History", false, v -> open(HistoryActivity.class)));

        c.addView(Ui.text(this, "Go straight to", 14, Ui.ORANGE));
        c.addView(Ui.button(this, "Logo QR codes and dynamic codes", false,
                v -> Ui.website(this, "/")));
        c.addView(Ui.button(this, "Business card maker", false,
                v -> Ui.website(this, "/business-card")));
        c.addView(Ui.button(this, "ID cards", false, v -> Ui.website(this, "/id-cards")));
        c.addView(Ui.button(this, "Privacy policy", false, v -> Ui.website(this, "/privacy")));
        if (Updater.available(this)) {
            c.addView(Ui.button(this, "Check for updates", false, v -> Updater.checkNow(this)));
            Updater.checkOnStart(this);
        }

        if (savedInstanceState == null && "scan".equals(getIntent().getStringExtra("action"))) {
            scan();
        }
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    private void scan() {
        ScanOptions options = new ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Point the camera at a QR code")
                .setBeepEnabled(false)
                .setOrientationLocked(true);
        startActivityForResult(options.createScanIntent(this), SCAN);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != SCAN || data == null) return;
        String text = data.getStringExtra("SCAN_RESULT");
        if (text != null) {
            History.add(this, text, false);
            startActivity(new Intent(this, ScanResultActivity.class)
                    .putExtra(ScanResultActivity.TEXT, text));
        } else if (data.hasExtra("MISSING_CAMERA_PERMISSION")) {
            Ui.toast(this, "Allow camera access to scan, or scan from a picture");
        }
    }
}
