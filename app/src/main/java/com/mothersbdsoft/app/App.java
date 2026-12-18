package com.mothersbdsoft.app;

import android.app.Application;
import android.webkit.WebSettings;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Load the WebView engine before any screen opens. Loading it later makes
        // Android restart the screen once (blank white page after the splash).
        try {
            WebSettings.getDefaultUserAgent(this);
        } catch (Exception ignored) { }
    }
}
