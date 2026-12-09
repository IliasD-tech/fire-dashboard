package com.iliasd.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

// Fire OS won't let another app be the home screen. This service watches for Amazon's home screen
// (Home button, waking the TV, boot) and brings Fully Kiosk back to the front, without reloading it.
// Method learned from FireFrame (MIT, github.com/dyascj/FireFrame): Amazon's launcher sends an
// unguarded HOME_PRESSED broadcast, and window events catch the cases it misses.
public class HomeRedirect extends AccessibilityService {
    static final String AMAZON_HOME = "com.amazon.tv.launcher";
    static final String FULLY = "de.ozerov.fully";
    // Windows that pop up over the current app without replacing it.
    static final java.util.Set<String> IGNORED = new java.util.HashSet<>(java.util.Arrays.asList(
            "android", "com.android.systemui", "com.amazon.tv.ime"));

    static HomeRedirect instance;
    ScreenState screenState;
    final Handler h = new Handler(Looper.getMainLooper());
    volatile String front = "";
    boolean userOpenedSpotify;
    // The dashboard's glass player can't see the remote's Back button inside Fully, so while it's up
    // (the page checks in several times a second) the helper takes Back and counts it for the page.
    volatile long glassUntil;
    volatile int backPresses; // opened from the dashboard's Open Spotify button: leave it on screen
    String homeClass = ""; // the launcher's home screen activity; its other screens (Settings, Your Apps) are left alone
    long lastStart;
    long wakeUntil; // while WakeSpotify is giving Spotify time to start, don't bounce it
    static final String SPOTIFY = "com.spotify.tv.android";

    final BroadcastReceiver homePressed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            android.util.Log.i("TVHome", "HOME_PRESSED broadcast, front=" + front);
            // Amazon's launcher also sends this when it opens its own Settings. Wait a moment and only
            // go home if one of Amazon's other screens didn't come up.
            checkSoon();
        }
    };

    // Used by WakeSpotify: bring the dashboard back after Spotify has had a few seconds to start.
    void returnToFullyIn(long ms) {
        wakeUntil = SystemClock.elapsedRealtime() + ms + 500;
        h.postDelayed(new Runnable() { @Override public void run() { if (screenOn()) startFully(); } }, ms);
    }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && FULLY.equals(front) && SystemClock.elapsedRealtime() < glassUntil) {
            if (e.getAction() == KeyEvent.ACTION_UP) { backPresses++; glassUntil = 0; }
            return true;
        }
        return false;
    }

    boolean screenOn() {
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    @Override protected void onServiceConnected() {
        instance = this;
        if (screenState == null) { screenState = new ScreenState(this); screenState.start(); }
        registerReceiver(homePressed, new IntentFilter("com.amazon.tv.launcher.HOME_PRESSED"));
        try {
            android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            if (ri != null && ri.activityInfo != null) homeClass = ri.activityInfo.name;
        } catch (RuntimeException ignored) { }
        checkSoon(); // service starts at boot
        h.postDelayed(new Runnable() { @Override public void run() { if (front.isEmpty() || AMAZON_HOME.equals(front)) goHome(); } }, 3000);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (IGNORED.contains(p)) return;
        String c = e.getClassName() == null ? "" : e.getClassName().toString();
        android.util.Log.i("TVHome", "window " + p + " / " + c);
        // Only activity windows change what's in front; views and dialogs inside an app don't.
        if (!c.contains(".") || c.startsWith("android.widget.") || c.startsWith("android.view.")) return;
        // The dashboard starts lofi on Spotify in the background, and Spotify jumps to the front when
        // playback starts. If Spotify came up straight over the dashboard, put the dashboard back.
        if (!SPOTIFY.equals(p) && !getPackageName().equals(p)) userOpenedSpotify = false;
        if (SPOTIFY.equals(p) && FULLY.equals(front) && !userOpenedSpotify && SystemClock.elapsedRealtime() > wakeUntil) {
            android.util.Log.i("TVHome", "Spotify over dashboard, returning");
            returnToFullyIn(1500);
        }
        front = AMAZON_HOME.equals(p) && !isHomeScreen(c) ? "amazon-other" : p;
        if (AMAZON_HOME.equals(p) && isHomeScreen(c)) checkSoon();
    }

    boolean isHomeScreen(String c) {
        if (c.contains("Settings")) return false;
        return homeClass.isEmpty() ? c.contains("Home") : c.equals(homeClass) || c.contains("Home");
    }

    // Opening Amazon's Settings passes through its home screen for a moment. So wait, and only take over
    // if the home screen is still what's showing.
    final Runnable check = new Runnable() {
        @Override public void run() { if (AMAZON_HOME.equals(front)) goHome(); }
    };
    void checkSoon() {
        h.removeCallbacks(check);
        h.postDelayed(check, 800);
    }

    void goHome() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastStart < 800) return;
        lastStart = now;
        startFully();
        // Fire OS can hold app starts for a few seconds after Home. Try again while Amazon's screen is up.
        for (long d : new long[]{700, 1800, 3500, 5600}) {
            h.postDelayed(new Runnable() {
                @Override public void run() { if (AMAZON_HOME.equals(front)) startFully(); }
            }, d);
        }
    }

    void startFully() {
        android.util.Log.i("TVHome", "startFully, front=" + front);
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(FULLY, FULLY + ".MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try { startActivity(i); } catch (RuntimeException ignored) { }
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        if (screenState != null) screenState.shutdown();
        try { unregisterReceiver(homePressed); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }
}
