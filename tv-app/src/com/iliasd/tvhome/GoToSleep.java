package com.iliasd.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.os.Bundle;

// Opened by the dashboard after 2 hours without a button press. Puts the TV to sleep, the same as the
// remote's power button. The next power-on goes straight back to the dashboard.
public class GoToSleep extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        android.util.Log.i("TVHome", "sleep requested");
        if (HomeRedirect.instance != null)
            HomeRedirect.instance.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        finish();
    }
}
