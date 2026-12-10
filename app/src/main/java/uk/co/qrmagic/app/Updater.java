package uk.co.qrmagic.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Looks for a newer QR MAGIC on olnet.co.uk and offers to install it.
 * Switched off when the app came from Google Play, which updates it instead
 * (Play doesn't allow apps to update themselves).
 */
final class Updater {
    private static final String FEED = "https://olnet.co.uk/apps/qrmagic/version.json";

    private static boolean checkedThisRun;

    private Updater() {}

    private static final class Release {
        long code;
        String version;
        String apk;
        String sha256;
        String notes;
    }

    /** False when Google Play installed the app: then Play handles updates. */
    static boolean available(Context c) {
        try {
            String from;
            if (Build.VERSION.SDK_INT >= 30) {
                from = c.getPackageManager().getInstallSourceInfo(c.getPackageName()).getInstallingPackageName();
            } else {
                from = c.getPackageManager().getInstallerPackageName(c.getPackageName());
            }
            return !"com.android.vending".equals(from);
        } catch (Exception e) {
            return true;
        }
    }

    /** Quiet check, once each time the app starts. Says nothing if offline or up to date. */
    static void checkOnStart(Activity a) {
        if (checkedThisRun || !available(a)) return;
        checkedThisRun = true;
        check(a, false);
    }

    /** The "Check for updates" button: always answers. */
    static void checkNow(Activity a) {
        Ui.toast(a, "Checking for updates…");
        check(a, true);
    }

    private static void check(Activity a, boolean manual) {
        new Thread(() -> {
            Release r;
            try {
                r = fetch();
            } catch (IOException | JSONException e) {
                r = null;
            }
            final Release release = r;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (release == null) {
                    if (manual) Ui.toast(a, "Couldn't check for updates. Are you online?");
                } else if (release.code > installedCode(a)) {
                    offer(a, release);
                } else if (manual) {
                    Ui.toast(a, "You have the latest version");
                }
            });
        }).start();
    }

    private static HttpURLConnection open(String address) throws IOException {
        if (!address.startsWith("https://")) throw new IOException("Not a secure address");
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        if (c.getResponseCode() != HttpURLConnection.HTTP_OK) {
            throw new IOException("Server said " + c.getResponseCode());
        }
        return c;
    }

    private static Release fetch() throws IOException, JSONException {
        HttpURLConnection c = open(FEED + "?t=" + System.currentTimeMillis());
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try (InputStream in = c.getInputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) body.write(buf, 0, n);
        }
        JSONObject json = new JSONObject(body.toString("UTF-8"));
        Release r = new Release();
        r.code = json.getLong("version_code");
        r.version = json.getString("version");
        r.apk = json.getString("apk");
        r.sha256 = json.getString("sha256");
        r.notes = json.optString("notes");
        return r;
    }

    private static long installedCode(Activity a) {
        try {
            PackageInfo p = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return Long.MAX_VALUE;
        }
    }

    private static void offer(Activity a, Release r) {
        String message = "Version " + r.version + " is available. Update now?"
                + (r.notes == null || r.notes.isEmpty() ? "" : "\n\n" + r.notes);
        new AlertDialog.Builder(a)
                .setTitle("Update available")
                .setMessage(message)
                .setPositiveButton("Update", (d, w) -> download(a, r))
                .setNegativeButton("Later", null)
                .show();
    }

    private static void download(Activity a, Release r) {
        File dir = new File(a.getCacheDir(), "updates");
        dir.mkdirs();
        File file = new File(dir, "update.apk");
        ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        FrameLayout holder = new FrameLayout(a);
        int side = Ui.dp(a, 24);
        holder.setPadding(side, side / 2, side, 0);
        holder.addView(bar);
        final boolean[] cancelled = {false};
        AlertDialog progress = new AlertDialog.Builder(a)
                .setTitle("Downloading " + r.version)
                .setView(holder)
                .setCancelable(false)
                .setNegativeButton("Cancel", (d, w) -> cancelled[0] = true)
                .show();

        new Thread(() -> {
            boolean ok;
            try {
                HttpURLConnection c = open(r.apk);
                int total = c.getContentLength();
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(file)) {
                    byte[] buf = new byte[65536];
                    long done = 0;
                    int n;
                    while (!cancelled[0] && (n = in.read(buf)) >= 0) {
                        out.write(buf, 0, n);
                        digest.update(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            int percent = (int) (done * 100 / total);
                            a.runOnUiThread(() -> bar.setProgress(percent));
                        }
                    }
                }
                StringBuilder sum = new StringBuilder();
                for (byte b : digest.digest()) sum.append(String.format("%02x", b));
                ok = sum.toString().equalsIgnoreCase(r.sha256);
            } catch (IOException | NoSuchAlgorithmException e) {
                ok = false;
            }
            final boolean good = ok;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                progress.dismiss();
                if (cancelled[0]) {
                    file.delete();
                } else if (good) {
                    install(a, file);
                } else {
                    file.delete();
                    Ui.toast(a, "The download failed. Please try again.");
                }
            });
        }).start();
    }

    /** Installs through Android's own installer sessions, falling back to the installer screen. */
    private static boolean installBySession(Activity a, File file) {
        if (Build.VERSION.SDK_INT < 26) return false;
        try {
            PackageInstaller installer = a.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            if (Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            int id = installer.createSession(params);
            try (PackageInstaller.Session session = installer.openSession(id)) {
                try (InputStream in = new FileInputStream(file);
                     OutputStream out = session.openWrite("update.apk", 0, file.length())) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    session.fsync(out);
                }
                String action = a.getPackageName() + ".INSTALL_RESULT";
                Context app = a.getApplicationContext();
                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent result) {
                        int status = result.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
                        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                            Intent confirm = result.getParcelableExtra(Intent.EXTRA_INTENT);
                            if (confirm != null) {
                                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                context.startActivity(confirm);
                            }
                        } else {
                            context.unregisterReceiver(this);
                            if (status != PackageInstaller.STATUS_SUCCESS) {
                                Toast.makeText(context, "The update could not be installed", Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                };
                if (Build.VERSION.SDK_INT >= 33) {
                    app.registerReceiver(receiver, new IntentFilter(action), Context.RECEIVER_NOT_EXPORTED);
                } else {
                    app.registerReceiver(receiver, new IntentFilter(action));
                }
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                PendingIntent sent = PendingIntent.getBroadcast(app, id,
                        new Intent(action).setPackage(app.getPackageName()), flags);
                session.commit(sent.getIntentSender());
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void install(Activity a, File file) {
        if (installBySession(a, file)) return;
        Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            a.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Ui.toast(a, "This device can't open the installer");
        }
    }
}
