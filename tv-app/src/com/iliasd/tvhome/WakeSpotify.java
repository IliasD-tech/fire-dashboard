package com.iliasd.tvhome;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;

// Opened by the dashboard (intent link) when Spotify's TV app isn't running yet. Starts Spotify so it
// shows up as a Spotify Connect device, then hands control back to the dashboard a few seconds later.
public class WakeSpotify extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName("com.spotify.tv.android", "com.spotify.tv.android.SpotifyTVActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) { }
        if (HomeRedirect.instance != null) HomeRedirect.instance.returnToFullyIn(6000);
        finish();
    }
}
