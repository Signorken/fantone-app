package app.base44.fantone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// Controlla l'ultima release pubblicata su GitHub; se è più nuova propone di scaricarla e installarla.
// Il tag è "apk-v1.0.N" dove N coincide con il versionCode dell'APK.
class UpdateChecker {
    private static final String API = "https://api.github.com/repos/Signorken/fantone-app/releases/latest";
    private static final long EVERY_MS = 60L * 60 * 1000;
    private static long lastCheck = 0;
    private static int dismissedFor = 0;

    private final Activity a;
    UpdateChecker(Activity a) { this.a = a; }

    void check() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < EVERY_MS) return;
        lastCheck = now;
        new Thread(() -> {
            try {
                int mine = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                JSONObject rel = new JSONObject(readText(API));
                int latest = Integer.parseInt(rel.getString("tag_name").replaceAll(".*\\.", ""));
                if (latest <= mine || latest == dismissedFor) return;
                JSONArray assets = rel.getJSONArray("assets");
                String url = null;
                for (int i = 0; i < assets.length(); i++)
                    if (assets.getJSONObject(i).getString("name").endsWith(".apk")) url = assets.getJSONObject(i).getString("browser_download_url");
                if (url == null) return;
                final String apk = url; final int ver = latest; final String name = rel.optString("name", "");
                a.runOnUiThread(() -> ask(apk, ver, name));
            } catch (Exception ignored) { lastCheck = 0; }
        }).start();
    }

    private void ask(String url, int ver, String name) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
            .setTitle("Aggiornamento disponibile")
            .setMessage("È disponibile una nuova versione di FantOne" + (name.isEmpty() ? "." : " (" + name + ")."))
            .setPositiveButton("Aggiorna", (d, w) -> download(url))
            .setNegativeButton("Più tardi", (d, w) -> dismissedFor = ver)
            .show();
    }

    private void download(String url) {
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a).setTitle("Consenti l'installazione")
                .setMessage("Per aggiornare, consenti a FantOne di installare app dalla schermata che si apre, poi torna qui e riprova.")
                .setPositiveButton("Apri impostazioni", (d, w) -> {
                    lastCheck = 0;
                    a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                }).setNegativeButton("Annulla", null).show();
            return;
        }
        AlertDialog prog = new AlertDialog.Builder(a).setTitle("Aggiornamento").setMessage("Download in corso…").setCancelable(false).show();
        new Thread(() -> {
            try {
                File dir = new File(a.getCacheDir(), "apk"); dir.mkdirs();
                File out = new File(dir, "fantone.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true); c.setConnectTimeout(15000); c.setReadTimeout(30000);
                int total = c.getContentLength(), got = 0, last = -1;
                try (InputStream in = c.getInputStream(); FileOutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n); got += n;
                        int pct = total > 0 ? got * 100 / total : -1;
                        if (pct != last) { last = pct; final int p = pct; a.runOnUiThread(() -> prog.setMessage("Download in corso… " + (p >= 0 ? p + "%" : ""))); }
                    }
                }
                a.runOnUiThread(() -> {
                    prog.dismiss();
                    Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".files", out);
                    Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(i);
                });
            } catch (Exception e) {
                a.runOnUiThread(() -> { prog.dismiss(); lastCheck = 0;
                    new AlertDialog.Builder(a).setTitle("Aggiornamento").setMessage("Download non riuscito. Riprova più tardi.").setPositiveButton("OK", null).show(); });
            }
        }).start();
    }

    private static String readText(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestProperty("Accept", "application/vnd.github+json"); c.setConnectTimeout(10000); c.setReadTimeout(10000);
        try (InputStream in = c.getInputStream()) { return new String(in.readAllBytes(), "UTF-8"); }
    }
}
