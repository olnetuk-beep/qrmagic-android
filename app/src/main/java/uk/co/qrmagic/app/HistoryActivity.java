package uk.co.qrmagic.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;

/** Lists recently scanned and made QR codes. */
public class HistoryActivity extends Activity {
    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        LinearLayout c = Ui.screen(this, "History");
        c.addView(Ui.text(this, "Kept only on this phone", 14, Ui.MUTED));
        for (History.Item item : History.list(this)) {
            String preview = item.text.replace('\n', ' ');
            if (preview.length() > 70) preview = preview.substring(0, 70) + "…";
            Button b = Ui.button(this, (item.made ? "Made: " : "Scanned: ") + preview, false,
                    v -> startActivity(new Intent(this, ScanResultActivity.class)
                            .putExtra(ScanResultActivity.TEXT, item.text)));
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            c.addView(b);
        }
        if (History.list(this).isEmpty()) {
            c.addView(Ui.text(this, "Nothing yet.", 16, 0xFFFFFFFF));
        } else {
            c.addView(Ui.button(this, "Clear history", true, v -> {
                History.clear(this);
                render();
            }));
        }
    }
}
