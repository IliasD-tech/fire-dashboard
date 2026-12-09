package com.iliasd.tvhome;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;

// The dashboard's "Open Spotify" button. Opens the Spotify app and tells the helper not to send it back
// behind the dashboard, since you asked for it.
public class OpenSpotify extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (HomeRedirect.instance != null) HomeRedirect.instance.userOpenedSpotify = true;
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName("com.spotify.tv.android", "com.spotify.tv.android.SpotifyTVActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) { }
        finish();
    }
}
