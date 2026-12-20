package app.base44.fantone;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.browser.customtabs.CustomTabsIntent;

import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONObject;

// FantOne: app nativa che mostra il sito pubblicato in una WebView e gestisce le notifiche push native (FCM).
public class MainActivity extends Activity {
    static final String HOST = "fantone.base44.app";
    static final String HOME = "https://" + HOST + "/";
    static final String PREFS = "fantone";
    private static final int REQ_FILE = 1, REQ_NOTIF = 2;

    private WebView web;
    private ValueCallback<Uri[]> fileCb;
    private String pendingEnableId;
    private volatile String pageHost = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web, new ViewGroup.LayoutParams(-1, -1));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString(s.getUserAgentString() + " FantOneApp/1.0");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Bridge(), "FantOneNative");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap f) { setHost(url); }
            @Override public void onPageFinished(WebView v, String url) { setHost(url); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return route(r.getUrl());
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) {
                    v.loadData("<body style='background:#000;color:#fff;font-family:sans-serif;text-align:center;padding-top:30vh'>"
                        + "<h2>Connessione assente</h2><p>Controlla internet e riprova.</p>"
                        + "<button style='font-size:18px;padding:12px 24px' onclick=\"location.href='" + HOME + "'\">Riprova</button></body>",
                        "text/html", "utf-8");
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), REQ_FILE); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }
        });
        web.setDownloadListener((url, ua, cd, mime, len) -> route(Uri.parse(url), true));
        if (b != null) web.restoreState(b); else load(getIntent());
    }

    @Override protected void onResume() { super.onResume(); new UpdateChecker(this).check(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); load(i); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); web.saveState(b); }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    // Apre l'indirizzo ricevuto (link o notifica); altrimenti la home.
    private void load(Intent i) {
        String target = HOME;
        String extra = i == null ? null : i.getStringExtra("url");
        if (extra != null && extra.startsWith("/")) target = HOME + extra.substring(1);
        else if (i != null && i.getData() != null && HOST.equals(i.getData().getHost())) target = i.getData().toString();
        web.loadUrl(target);
    }

    private void setHost(String url) { try { pageHost = Uri.parse(url).getHost(); } catch (Exception e) { pageHost = ""; } }

    private boolean route(Uri u) { return route(u, false); }
    private boolean route(Uri u, boolean forceExternal) {
        String scheme = u.getScheme() == null ? "" : u.getScheme();
        if (!forceExternal && HOST.equals(u.getHost())) return false;
        try {
            if (scheme.equals("http") || scheme.equals("https")) new CustomTabsIntent.Builder().build().launchUrl(this, u);
            else startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception ignored) { }
        return true;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE && fileCb != null) {
            Uri[] r = null;
            if (res == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    r = new Uri[n];
                    for (int k = 0; k < n; k++) r[k] = data.getClipData().getItemAt(k).getUri();
                } else if (data.getData() != null) r = new Uri[]{data.getData()};
            }
            fileCb.onReceiveValue(r);
            fileCb = null;
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        if (req != REQ_NOTIF || pendingEnableId == null) return;
        String id = pendingEnableId; pendingEnableId = null;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) proceedEnable(id);
        else reply(id, "{\"state\":\"denied\"}");
    }

    private boolean permissionGranted() {
        if (Build.VERSION.SDK_INT < 33) return ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }
    private SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    private void reply(String id, String json) {
        runOnUiThread(() -> web.evaluateJavascript("window.__fnResult&&window.__fnResult(" + JSONObject.quote(id) + "," + json + ")", null));
    }

    private void withToken(String id, String okState) {
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(t -> {
                if (t.isSuccessful() && t.getResult() != null) reply(id, "{\"state\":\"" + okState + "\",\"token\":" + JSONObject.quote(t.getResult()) + "}");
                else reply(id, "{\"state\":\"unavailable\"}");
            });
        } catch (Exception e) { reply(id, "{\"state\":\"unavailable\"}"); }
    }

    private void proceedEnable(String id) {
        prefs().edit().putBoolean("push_on", true).apply();
        withToken(id, "on");
    }

    // Ponte verso il sito: solo dalle pagine di FantOne.
    private class Bridge {
        // WebView.getUrl() non si può chiamare da questo thread: si usa l'indirizzo memorizzato.
        private boolean trusted() { return HOST.equals(pageHost); }
        @JavascriptInterface public void status(String id) {
            if (!trusted()) return;
            runOnUiThread(() -> statusOnUi(id));
        }
        private void statusOnUi(String id) {
            if (!permissionGranted()) { reply(id, Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) && prefs().getBoolean("asked", false) ? "{\"state\":\"denied\"}" : "{\"state\":\"off\"}"); return; }
            if (!prefs().getBoolean("push_on", false)) { reply(id, "{\"state\":\"off\"}"); return; }
            withToken(id, "on");
        }
        @JavascriptInterface public void enable(String id) {
            if (!trusted()) return;
            runOnUiThread(() -> {
                if (permissionGranted()) { proceedEnable(id); return; }
                if (Build.VERSION.SDK_INT >= 33) {
                    pendingEnableId = id;
                    prefs().edit().putBoolean("asked", true).apply();
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                } else reply(id, "{\"state\":\"denied\"}");
            });
        }
        @JavascriptInterface public void disable(String id) {
            if (!trusted()) return;
            prefs().edit().putBoolean("push_on", false).apply();
            try { FirebaseMessaging.getInstance().deleteToken(); } catch (Exception ignored) { }
            reply(id, "{\"state\":\"off\"}");
        }
    }
}
