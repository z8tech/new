package com.mothersbdsoft.app;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final String HOME_URL = "https://mothersbdsoft.com/";
    private static final String SITE_HOST = "mothersbdsoft.com";
    private static final String SUPPORT_URL = "https://mothersbdsoft.com/support-chat";
    private static final String HELPLINE = "01924206090";

    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_MIC = 1002;
    private static final int REQ_STARTUP = 1003;
    private static final int REQ_CONTACTS = 1004;
    private static final int REQ_LOCATION = 1005;
    private static final int REQ_NOTIFY = 1006;
    private static final String CHANNEL_ID = "mothersbd_main";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private WebView webView;
    private SwipeRefreshLayout swipe;
    private ProgressBar progress;
    private View offlineView, loader, splash, bar, content;
    private AnimatorSet loaderAnim;

    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraImageUri;
    private PermissionRequest pendingPermissionRequest;
    private String pendingGeoOrigin;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private boolean contactsWanted = false;

    private volatile String currentUrl = HOME_URL;
    private String injectJs = "";
    private boolean docStartScript = false;

    private boolean splashPending = false;
    private boolean mainFrameError = false;
    private volatile boolean canRefresh = true;
    private WindowInsetsControllerCompat barIcons;
    private boolean splashAnimDone = false, firstPageLoaded = false, splashGone = false;
    private int notifId = 100;

    // ====================================================================== setup

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        swipe = findViewById(R.id.swipe);
        progress = findViewById(R.id.progress);
        offlineView = findViewById(R.id.offline);
        loader = findViewById(R.id.loader);
        splash = findViewById(R.id.splash);
        bar = findViewById(R.id.bar);
        content = findViewById(R.id.content);

        setupWindow();
        createNotificationChannel();
        injectJs = readAsset("inject.js");

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(false);
        s.setTextZoom(100);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        // Identify exactly like Chrome on this phone (some pages reject in-app browsers)
        s.setUserAgentString(s.getUserAgentString()
                .replace("; wv)", ")")
                .replaceAll("Version/[0-9.]+ ", ""));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new AppBridge(), "AndroidApp");
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Set<String> origins = new HashSet<>(Arrays.asList(
                    "https://" + SITE_HOST, "https://*." + SITE_HOST));
            WebViewCompat.addDocumentStartJavaScript(webView, injectJs, origins);
            docStartScript = true;
        }

        webView.setWebViewClient(new AppWebViewClient());
        webView.setWebChromeClient(new AppChromeClient());
        webView.setDownloadListener(this::startDownload);

        swipe.setColorSchemeColors(ContextCompat.getColor(this, R.color.brand));
        // Pull down to refresh. The page tells us (via inject.js) whether the touched
        // section is scrolled to the top, so scrolling up inside a section never reloads.
        swipe.setOnRefreshListener(() -> webView.reload());
        swipe.setOnChildScrollUpCallback((parent, child) -> webView.getScrollY() > 0 || !canRefresh);

        setupBottomBar();
        setupLoaderAnimation();

        final View retry = findViewById(R.id.retry);
        addPressEffect(retry);
        retry.setOnClickListener(v -> {
            if (isOnline()) {
                hideOffline();
                String url = webView.getUrl();
                if (url == null || url.startsWith("about:") || url.startsWith("data:")) webView.loadUrl(HOME_URL);
                else webView.reload();
            } else {
                shake(retry);
            }
        });

        String restoreUrl = savedInstanceState == null ? null
                : savedInstanceState.getString("mb_url");
        boolean splashWasDone = savedInstanceState != null
                && savedInstanceState.getBoolean("mb_splash_done", false);
        if (restoreUrl != null && isSiteUrl(Uri.parse(restoreUrl)) && splashWasDone) {
            // Screen was recreated by Android: reload where the user was (restoreState can leave it blank)
            splash.setVisibility(View.GONE);
            splashGone = true;
            barIcons.setAppearanceLightStatusBars(false);
            barIcons.setAppearanceLightNavigationBars(false);
            webView.loadUrl(restoreUrl);
        } else {
            webView.loadUrl(restoreUrl != null && isSiteUrl(Uri.parse(restoreUrl))
                    ? restoreUrl : startUrlFrom(getIntent()));
            splashPending = true; // starts once the screen is really visible
        }
    }

    private void setupWindow() {
        View root = findViewById(R.id.root);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat c = new WindowInsetsControllerCompat(getWindow(), root);
        barIcons = c;
        c.setAppearanceLightStatusBars(true);   // splash is light
        c.setAppearanceLightNavigationBars(true);
        root.setBackgroundColor(0xFF0A0F1A);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
            content.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    // ====================================================================== splash

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && splashPending) {
            splashPending = false;
            splash.post(this::playSplash);
        }
    }

    private void playSplash() {
        View logoBox = findViewById(R.id.logoBox);
        View logo = findViewById(R.id.logo);
        View shine = findViewById(R.id.shine);
        View glow = findViewById(R.id.glow);
        View ring1 = findViewById(R.id.ring1);
        View ring2 = findViewById(R.id.ring2);
        View name = findViewById(R.id.appName);
        View tag = findViewById(R.id.tagline);
        View dots = findViewById(R.id.splashDots);
        View services = findViewById(R.id.services);

        // 1. logo pops in with a slight spin
        ObjectAnimator logoIn = ObjectAnimator.ofPropertyValuesHolder(logoBox,
                PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.3f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.3f, 1f),
                PropertyValuesHolder.ofFloat(View.ROTATION, -12f, 0f));
        logoIn.setDuration(850);
        logoIn.setInterpolator(new OvershootInterpolator(1.6f));

        // 2. red glow breathes in behind it
        ObjectAnimator glowIn = ObjectAnimator.ofPropertyValuesHolder(glow,
                PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.5f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.5f, 1f));
        glowIn.setDuration(1100);
        glowIn.setInterpolator(new DecelerateInterpolator());

        // 3. two rings ripple outward
        ObjectAnimator r1 = ripple(ring1, 300);
        ObjectAnimator r2 = ripple(ring2, 1050);

        // 4. shine sweeps across the logo
        ObjectAnimator sweep = ObjectAnimator.ofFloat(shine, View.TRANSLATION_X, -dp(120), dp(300));
        sweep.setStartDelay(800);
        sweep.setDuration(750);
        sweep.setInterpolator(new AccelerateDecelerateInterpolator());

        // 5. texts slide up
        ObjectAnimator nameIn = slideUp(name, 700);
        ObjectAnimator tagIn = slideUp(tag, 880);
        ObjectAnimator servicesIn = slideUp(services, 1050);
        ObjectAnimator dotsIn = ObjectAnimator.ofFloat(dots, View.ALPHA, 0f, 1f);
        dotsIn.setStartDelay(1050);
        dotsIn.setDuration(300);

        // 6. logo gently floats
        ObjectAnimator floatAnim = ObjectAnimator.ofFloat(logo, View.TRANSLATION_Y, 0f, -dp(6), 0f);
        floatAnim.setStartDelay(900);
        floatAnim.setDuration(1600);
        floatAnim.setRepeatCount(ValueAnimator.INFINITE);
        floatAnim.setInterpolator(new AccelerateDecelerateInterpolator());

        AnimatorSet set = new AnimatorSet();
        set.playTogether(logoIn, glowIn, r1, r2, sweep, nameIn, tagIn, servicesIn, dotsIn, floatAnim);
        set.start();

        bounceDots((ViewGroup) dots, 1100);

        ui.postDelayed(() -> { splashAnimDone = true; maybeHideSplash(); }, 2300);
        ui.postDelayed(() -> { firstPageLoaded = true; maybeHideSplash(); }, 5000); // never wait longer
    }

    private ObjectAnimator ripple(View v, long delay) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.9f, 0f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.6f, 1.6f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.6f, 1.6f));
        a.setStartDelay(delay);
        a.setDuration(1500);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new DecelerateInterpolator());
        return a;
    }

    private ObjectAnimator slideUp(View v, long delay) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, dp(18), 0f));
        a.setStartDelay(delay);
        a.setDuration(550);
        a.setInterpolator(new DecelerateInterpolator(2f));
        return a;
    }

    private AnimatorSet bounceDots(ViewGroup dots, long delay) {
        AnimatorSet all = new AnimatorSet();
        List<Animator> list = new ArrayList<>();
        for (int i = 0; i < dots.getChildCount(); i++) {
            ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(dots.getChildAt(i),
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -dp(7), 0f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.35f, 1f, 0.35f));
            a.setDuration(620);
            a.setStartDelay(i * 140L);
            a.setRepeatCount(ValueAnimator.INFINITE);
            list.add(a);
        }
        all.playTogether(list);
        all.setStartDelay(delay);
        all.start();
        return all;
    }

    private void maybeHideSplash() {
        if (splashGone || !splashAnimDone || !firstPageLoaded) return;
        splashGone = true;
        splash.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(450)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    splash.setVisibility(View.GONE);
                    splash.setAlpha(0f);
                    barIcons.setAppearanceLightStatusBars(false);
                    barIcons.setAppearanceLightNavigationBars(false);
                    askStartupPermissions();
                }).start();
        content.setAlpha(1f);
        content.setTranslationY(0f);
        webView.setAlpha(1f);
    }

    // ====================================================================== welcome popup

    private static boolean isLoginPage(String url) {
        return isHomePath(url) || (url != null && url.toLowerCase().contains("login")
                && !url.contains("add-agent"));
    }

    private void showWelcome() {
        View w = findViewById(R.id.welcome);
        View card = findViewById(R.id.welcomeCard);
        ViewGroup rows = findViewById(R.id.wRows);
        View close = findViewById(R.id.wClose);
        View phone = findViewById(R.id.wPhone);
        View logo = findViewById(R.id.wLogo);

        w.setVisibility(View.VISIBLE);
        w.setAlpha(0f);
        w.animate().alpha(1f).setDuration(250).start();

        card.setScaleX(0.8f);
        card.setScaleY(0.8f);
        card.setTranslationY(dp(40));
        card.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(480)
                .setInterpolator(new OvershootInterpolator(1.2f)).start();

        logo.setRotation(-15f);
        logo.setScaleX(0.5f);
        logo.setScaleY(0.5f);
        logo.animate().rotation(0f).scaleX(1f).scaleY(1f).setStartDelay(180).setDuration(600)
                .setInterpolator(new OvershootInterpolator(2f)).start();

        for (int i = 0; i < rows.getChildCount(); i++) {
            View r = rows.getChildAt(i);
            r.setAlpha(0f);
            r.setTranslationX(-dp(30));
            r.animate().alpha(1f).translationX(0f).setStartDelay(300 + i * 80L).setDuration(400)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
        }

        addPressEffect(close);
        addPressEffect(phone);
        close.setOnClickListener(v -> { haptic(v); hideWelcome(); });
        w.setOnClickListener(v -> hideWelcome()); // tap outside closes
        card.setOnClickListener(v -> { });        // taps on the card don't
        phone.setOnClickListener(v -> openExternal(
                new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + HELPLINE))));
    }

    private void hideWelcome() {
        View w = findViewById(R.id.welcome);
        if (w.getVisibility() != View.VISIBLE || w.getTag() != null) return;
        w.setTag("closing");
        findViewById(R.id.welcomeCard).animate().scaleX(0.85f).scaleY(0.85f)
                .translationY(dp(30)).setDuration(220).start();
        w.animate().alpha(0f).setDuration(240).withEndAction(() -> {
            w.setVisibility(View.GONE);
            w.setTag(null);
            askStartupPermissions();
        }).start();
    }

    private boolean welcomeOpen() {
        return findViewById(R.id.welcome).getVisibility() == View.VISIBLE;
    }

    // ====================================================================== bottom bar

    private void setupBottomBar() {
        View home = findViewById(R.id.navHome);
        View back = findViewById(R.id.navBack);
        View refresh = findViewById(R.id.navRefresh);
        View support = findViewById(R.id.navSupport);
        View call = findViewById(R.id.navCall);
        for (View v : new View[]{home, back, refresh, support, call}) addPressEffect(v);

        home.setOnClickListener(v -> { haptic(v); webView.loadUrl(HOME_URL); });
        back.setOnClickListener(v -> { haptic(v); if (webView.canGoBack()) webView.goBack(); });
        refresh.setOnClickListener(v -> {
            haptic(v);
            v.animate().rotationBy(360f).setDuration(600)
                    .setInterpolator(new AccelerateDecelerateInterpolator()).start();
            webView.reload();
        });
        support.setOnClickListener(v -> { haptic(v); webView.loadUrl(SUPPORT_URL); });
        call.setOnClickListener(v -> {
            haptic(v);
            openExternal(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + HELPLINE)));
        });
        highlightHome(true);
    }

    private void highlightHome(boolean on) {
        int c = on ? ContextCompat.getColor(this, R.color.brand) : 0xFF7A7A7A;
        ((ImageView) findViewById(R.id.navHomeIc)).setColorFilter(c);
        ((TextView) findViewById(R.id.navHomeTx)).setTextColor(c);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void addPressEffect(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.88f).scaleY(0.88f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(260)
                            .setInterpolator(new OvershootInterpolator(3f)).start();
                    break;
            }
            return false;
        });
    }

    private void haptic(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private void shake(View v) {
        ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0, dp(10), -dp(10), dp(6), -dp(6), 0)
                .setDuration(400).start();
    }

    // ====================================================================== page loader

    private void setupLoaderAnimation() {
        View logo = findViewById(R.id.loaderLogo);
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(logo,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f, 1f));
        pulse.setDuration(900);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        loaderAnim = new AnimatorSet();
        loaderAnim.play(pulse);
    }

    private final Runnable showLoader = new Runnable() {
        @Override
        public void run() {
            if (!splashGone || offlineView.getVisibility() == View.VISIBLE
                    || webView.getProgress() >= 70) return;
            loader.setVisibility(View.VISIBLE);
            loader.setAlpha(0f);
            loader.setScaleX(0.85f);
            loader.setScaleY(0.85f);
            loader.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start();
            if (!loaderAnim.isStarted()) loaderAnim.start();
            if (loader.getTag() == null) {
                loader.setTag(bounceDots((ViewGroup) findViewById(R.id.loaderDots), 0));
            }
        }
    };

    private void hideLoader() {
        ui.removeCallbacks(showLoader);
        if (loader.getVisibility() != View.VISIBLE) return;
        loader.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(180)
                .withEndAction(() -> loader.setVisibility(View.GONE)).start();
    }

    // ====================================================================== links

    private String startUrlFrom(Intent intent) {
        if (intent != null && intent.getData() != null && isSiteUrl(intent.getData())) {
            return intent.getData().toString();
        }
        return HOME_URL;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String url = intent.getStringExtra("open_url");
        if (url != null && isSiteUrl(Uri.parse(url))) { webView.loadUrl(url); return; }
        if (intent.getData() != null && isSiteUrl(intent.getData())) {
            webView.loadUrl(intent.getData().toString());
        }
    }

    private static boolean isSiteUrl(Uri uri) {
        if (uri == null) return false;
        String host = uri.getHost();
        return host != null && (host.equalsIgnoreCase(SITE_HOST) || host.endsWith("." + SITE_HOST));
    }

    private boolean handleUrl(String url) {
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();

        // Let the page handle its own script/anchor links (menus, toggles, tabs)
        if (scheme.isEmpty() || scheme.equals("javascript") || scheme.equals("about")
                || scheme.equals("data") || scheme.equals("blob")) {
            return false;
        }
        if (scheme.equals("http") || scheme.equals("https")) {
            // Social / store links open in their own apps; everything else
            // (payment gateways, bKash/Nagad pages, etc.) stays inside the app.
            if (opensInOwnApp(uri)) {
                openExternal(new Intent(Intent.ACTION_VIEW, uri));
                return true;
            }
            return false;
        }
        switch (scheme) {
            case "tel": {
                String number = url.substring(4).replaceAll("[^0-9+]", "");
                openExternal(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
                return true;
            }
            case "intent": {
                try {
                    Intent i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                    i.addCategory(Intent.CATEGORY_BROWSABLE);
                    i.setComponent(null);
                    i.setSelector(null);
                    try {
                        startActivity(i);
                    } catch (ActivityNotFoundException e) {
                        String fallback = i.getStringExtra("browser_fallback_url");
                        if (!TextUtils.isEmpty(fallback)) {
                            openExternal(new Intent(Intent.ACTION_VIEW, Uri.parse(fallback)));
                        } else if (i.getPackage() != null) {
                            openExternal(new Intent(Intent.ACTION_VIEW,
                                    Uri.parse("market://details?id=" + i.getPackage())));
                        }
                    }
                } catch (Exception ignored) { }
                return true;
            }
            default:
                openExternal(new Intent(Intent.ACTION_VIEW, uri));
                return true;
        }
    }

    private static final String[] OWN_APP_HOSTS = {
            "facebook.com", "fb.com", "fb.me", "m.me", "messenger.com", "fb.watch",
            "youtube.com", "youtu.be", "wa.me", "whatsapp.com", "t.me", "telegram.me",
            "play.google.com", "maps.google.com", "maps.app.goo.gl", "instagram.com",
            "tiktok.com", "twitter.com", "x.com", "linkedin.com", "imo.im"};

    private static boolean opensInOwnApp(Uri uri) {
        String h = uri.getHost();
        if (h == null) return false;
        h = h.toLowerCase();
        for (String d : OWN_APP_HOSTS) {
            if (h.equals(d) || h.endsWith("." + d)) return true;
        }
        return false;
    }

    private void openExternal(Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean isHomePath(String url) {
        if (url == null) return false;
        String p = Uri.parse(url).getPath();
        return p == null || p.isEmpty() || p.equals("/");
    }

    private class AppWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return handleUrl(request.getUrl().toString());
        }

        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleUrl(url);
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (url != null) currentUrl = url;
            mainFrameError = false;
            canRefresh = true;
            // red loading line removed
            ui.removeCallbacks(showLoader);
            ui.postDelayed(showLoader, 1200);
            highlightHome(isHomePath(url));
        }

        @Override
        public void onPageCommitVisible(WebView view, String url) {
            pageVisible();
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (url != null) currentUrl = url;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            progress.setVisibility(View.GONE);
            swipe.setRefreshing(false);
            hideLoader();
            if (!mainFrameError && offlineView.getVisibility() == View.VISIBLE) hideOffline();
            CookieManager.getInstance().flush();
            if (!docStartScript && url != null && isSiteUrl(Uri.parse(url))) {
                view.evaluateJavascript(injectJs, null);
            }
            pageVisible();
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) { mainFrameError = true; showOffline(); }
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) { mainFrameError = true; showOffline(); }
        }
    }

    private void pageVisible() {
        hideLoader();
        if (!firstPageLoaded) {
            firstPageLoaded = true;
            maybeHideSplash();
        }
    }

    private void showOffline() {
        swipe.setRefreshing(false);
        progress.setVisibility(View.GONE);
        hideLoader();
        webView.setAlpha(1f);
        if (!firstPageLoaded) { firstPageLoaded = true; maybeHideSplash(); }
        if (offlineView.getVisibility() == View.VISIBLE) return;
        offlineView.setVisibility(View.VISIBLE);
        offlineView.setAlpha(0f);
        offlineView.animate().alpha(1f).setDuration(300).start();
    }

    private void hideOffline() {
        offlineView.animate().alpha(0f).setDuration(200)
                .withEndAction(() -> offlineView.setVisibility(View.GONE)).start();
    }

    private boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        @SuppressWarnings("deprecation")
        NetworkInfo ni = cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }

    // ====================================================================== chrome client

    private class AppChromeClient extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            progress.setProgress(newProgress);
            if (newProgress >= 70) pageVisible();
            if (newProgress >= 100) {
                progress.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                hideLoader();
            }
        }

        /* --- website popups: alert / confirm / prompt as app dialogs --- */
        @Override
        public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
            if (isFinishing()) { result.cancel(); return true; }
            new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(R.string.ok, (d, w) -> result.confirm())
                    .setOnCancelListener(d -> result.confirm())
                    .show();
            return true;
        }

        @Override
        public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
            if (isFinishing()) { result.cancel(); return true; }
            new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(R.string.ok, (d, w) -> result.confirm())
                    .setNegativeButton(R.string.cancel, (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
            return true;
        }

        @Override
        public boolean onJsPrompt(WebView view, String url, String message, String defaultValue,
                                  JsPromptResult result) {
            if (isFinishing()) { result.cancel(); return true; }
            final EditText input = new EditText(MainActivity.this);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            input.setText(defaultValue);
            LinearLayout box = new LinearLayout(MainActivity.this);
            box.setPadding(dp(22), dp(8), dp(22), 0);
            box.addView(input, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setView(box)
                    .setPositiveButton(R.string.ok, (d, w) -> result.confirm(input.getText().toString()))
                    .setNegativeButton(R.string.cancel, (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
            return true;
        }

        /* --- location --- */
        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
            if (!isSiteUrl(Uri.parse(origin))) { callback.invoke(origin, false, false); return; }
            if (!splashGone) {               // wait until the opening animation is done
                pendingGeoOrigin = origin;
                pendingGeoCallback = callback;
                return;
            }
            if (hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)
                    || hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                callback.invoke(origin, true, false);
            } else {
                pendingGeoOrigin = origin;
                pendingGeoCallback = callback;
                ActivityCompat.requestPermissions(MainActivity.this, new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            }
        }

        /* --- NID image upload: camera + gallery --- */
        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                         FileChooserParams params) {
            if (filePathCallback != null) filePathCallback.onReceiveValue(null);
            filePathCallback = callback;

            String accept = "*/*";
            String[] types = params.getAcceptTypes();
            if (types != null && types.length > 0 && !TextUtils.isEmpty(types[0])) accept = types[0];
            boolean wantsImage = accept.equals("*/*") || accept.startsWith("image");

            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType(accept.contains("/") ? accept : "*/*");
            if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            }

            List<Intent> extra = new ArrayList<>();
            cameraImageUri = null;
            if (wantsImage) {
                try {
                    File dir = new File(getCacheDir(), "camera");
                    //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                    File photo = File.createTempFile("nid_", ".jpg", dir);
                    cameraImageUri = FileProvider.getUriForFile(MainActivity.this,
                            getPackageName() + ".fileprovider", photo);
                    Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                    cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    extra.add(cam);
                } catch (Exception ignored) {
                    cameraImageUri = null;
                }
            }

            Intent chooser = Intent.createChooser(pick, getString(R.string.choose_image));
            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, extra.toArray(new Intent[0]));
            try {
                startActivityForResult(chooser, REQ_FILE_CHOOSER);
            } catch (ActivityNotFoundException e) {
                filePathCallback = null;
                return false;
            }
            return true;
        }

        /* --- microphone for Support Chat voice --- */
        @Override
        public void onPermissionRequest(PermissionRequest request) {
            runOnUiThread(() -> {
                if (!isSiteUrl(request.getOrigin())) { request.deny(); return; }
                boolean wantsMic = false;
                for (String r : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) wantsMic = true;
                }
                if (!wantsMic) { request.deny(); return; }
                if (hasPerm(Manifest.permission.RECORD_AUDIO)) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                } else {
                    pendingPermissionRequest = request;
                    ActivityCompat.requestPermissions(MainActivity.this,
                            new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                }
            });
        }
    }

    // ====================================================================== JS bridge

    /** Available to mothersbdsoft.com pages as window.AndroidApp (also window.Android). */
    private class AppBridge {
        private boolean fromSite() {
            return isSiteUrl(Uri.parse(currentUrl));
        }

        @JavascriptInterface
        public boolean isApp() { return true; }

        @JavascriptInterface
        public void setCanRefresh(boolean can) { canRefresh = can; }

        /** Async: asks permission if needed, then calls window.__mbContactsLoaded(list). */
        @JavascriptInterface
        public void requestContacts() {
            if (!fromSite()) return;
            ui.post(() -> {
                if (hasPerm(Manifest.permission.READ_CONTACTS)) {
                    deliverContacts();
                } else {
                    contactsWanted = true;
                    ActivityCompat.requestPermissions(MainActivity.this,
                            new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
                }
            });
        }

        /** Sync: returns JSON [{name, phone}] or "[]" if not allowed. */
        @JavascriptInterface
        public String getContacts() {
            if (!fromSite() || !hasPerm(Manifest.permission.READ_CONTACTS)) return "[]";
            return loadContacts().toString();
        }

        @JavascriptInterface
        public void showNotification(String title, String body) {
            if (!fromSite()) return;
            ui.post(() -> postNotification(title, body));
        }

        @JavascriptInterface
        public boolean notificationsAllowed() {
            return NotificationManagerCompat.from(MainActivity.this).areNotificationsEnabled();
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            if (!fromSite() || Build.VERSION.SDK_INT < 33) return;
            ui.post(() -> ActivityCompat.requestPermissions(MainActivity.this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY));
        }

        @JavascriptInterface
        public void call(String number) {
            if (!fromSite()) return;
            final String n = number == null ? "" : number.replaceAll("[^0-9+]", "");
            ui.post(() -> openExternal(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + n))));
        }

        @JavascriptInterface
        public void copyText(String text) {
            if (!fromSite()) return;
            ui.post(() -> {
                android.content.ClipboardManager cb = (android.content.ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                if (cb != null) {
                    cb.setPrimaryClip(android.content.ClipData.newPlainText("Mothers BD", text));
                    if (Build.VERSION.SDK_INT < 33) {
                        Toast.makeText(MainActivity.this, "Copied", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void vibrate() {
            ui.post(() -> webView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS));
        }
    }

    private JSONArray loadContacts() {
        JSONArray arr = new JSONArray();
        Set<String> seen = new HashSet<>();
        String[] proj = {ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER};
        try (Cursor c = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI, proj, null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC")) {
            if (c == null) return arr;
            while (c.moveToNext()) {
                String name = c.getString(0);
                String phone = c.getString(1);
                if (phone == null) continue;
                String key = (name == null ? "" : name) + "|" + phone.replaceAll("[^0-9]", "");
                if (!seen.add(key)) continue;
                JSONObject o = new JSONObject();
                o.put("name", name == null ? "" : name);
                o.put("phone", phone);
                arr.put(o);
            }
        } catch (Exception ignored) { }
        return arr;
    }

    private void deliverContacts() {
        new Thread(() -> {
            final String json = loadContacts().toString();
            ui.post(() -> webView.evaluateJavascript(
                    "window.__mbContactsLoaded && window.__mbContactsLoaded(" + json + ")", null));
        }).start();
    }

    // ====================================================================== permissions

    private boolean hasPerm(String p) {
        return ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED;
    }

    /** Ask once at start for contacts, location and notifications. */
    private void askStartupPermissions() {
        List<String> need = new ArrayList<>();
        if (!hasPerm(Manifest.permission.READ_CONTACTS)) need.add(Manifest.permission.READ_CONTACTS);
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) {
            need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33 && !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!need.isEmpty()) {
            ActivityCompat.requestPermissions(this, need.toArray(new String[0]), REQ_STARTUP);
        } else if (pendingGeoCallback != null) {
            pendingGeoCallback.invoke(pendingGeoOrigin, true, false);
            pendingGeoCallback = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        switch (requestCode) {
            case REQ_MIC:
                if (pendingPermissionRequest != null) {
                    if (granted) pendingPermissionRequest.grant(
                            new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    else pendingPermissionRequest.deny();
                    pendingPermissionRequest = null;
                }
                break;
            case REQ_CONTACTS:
                if (contactsWanted) {
                    contactsWanted = false;
                    if (granted) deliverContacts();
                    else webView.evaluateJavascript(
                            "window.__mbContactsLoaded && window.__mbContactsLoaded(null,'denied')", null);
                }
                break;
            case REQ_STARTUP:
            case REQ_LOCATION:
                if (pendingGeoCallback != null) {
                    boolean any = hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)
                            || hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION);
                    pendingGeoCallback.invoke(pendingGeoOrigin, any, false);
                    pendingGeoCallback = null;
                }
                break;
            default:
                break;
        }
    }

    // ====================================================================== notifications

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.notif_channel), NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true);
            ch.setLightColor(ContextCompat.getColor(this, R.color.brand));
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @SuppressLint("MissingPermission")
    private void postNotification(String title, String body) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return;
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("open_url", currentUrl);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify)
                .setColor(ContextCompat.getColor(this, R.color.brand))
                .setContentTitle(TextUtils.isEmpty(title) ? getString(R.string.app_name) : title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        try {
            NotificationManagerCompat.from(this).notify(notifId++, b.build());
        } catch (SecurityException ignored) { }
    }

    // ====================================================================== results

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FILE_CHOOSER || filePathCallback == null) return;
        Uri[] results = null;
        if (resultCode == RESULT_OK) {
            if (data != null && data.getClipData() != null) {
                int n = data.getClipData().getItemCount();
                results = new Uri[n];
                for (int i = 0; i < n; i++) results[i] = data.getClipData().getItemAt(i).getUri();
            } else if (data != null && data.getData() != null) {
                results = new Uri[]{data.getData()};
            } else if (cameraImageUri != null) {
                results = new Uri[]{cameraImageUri};
            }
        }
        filePathCallback.onReceiveValue(results);
        filePathCallback = null;
    }

    // ====================================================================== downloads

    private void startDownload(String url, String userAgent, String contentDisposition,
                               String mimeType, long contentLength) {
        if (url.startsWith("blob:") || url.startsWith("data:")) return;
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setMimeType(mimeType);
            req.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
            req.addRequestHeader("User-Agent", userAgent);
            req.setTitle(fileName);
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            dm.enqueue(req);
            Toast.makeText(this, R.string.downloading, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            openExternal(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        }
    }

    // ====================================================================== lifecycle

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (!splashGone) return;
        if (welcomeOpen()) { hideWelcome(); return; }
        if (offlineView.getVisibility() == View.VISIBLE && webView.canGoBack()) {
            hideOffline();
            webView.goBack();
        } else if (webView.canGoBack()) {
            webView.goBack();
        } else {
            new AlertDialog.Builder(this)
                    .setIcon(R.mipmap.ic_launcher)
                    .setTitle(R.string.app_name)
                    .setMessage(R.string.exit_title)
                    .setPositiveButton(R.string.exit_yes, (d, w) -> finish())
                    .setNegativeButton(R.string.exit_no, null)
                    .show();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        String u = webView.getUrl();
        outState.putBoolean("mb_splash_done", splashGone);
        outState.putString("mb_url", u != null && isSiteUrl(Uri.parse(u)) ? u : null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }

    @Override
    protected void onPause() {
        webView.onPause();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
