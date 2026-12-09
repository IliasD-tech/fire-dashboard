package com.iliasd.tvhome;

import android.content.Context;
import android.os.PowerManager;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

// Tells the dashboard whether the TV screen is on, at http://127.0.0.1:8765/state (only reachable from
// the TV itself). The dashboard keeps running while the TV is off, so it checks this before starting
// music, which would otherwise turn the TV back on.
class ScreenState extends Thread {
    static final String ORIGIN = "https://iliasd-tech.github.io";
    final Context ctx;
    ServerSocket server;

    ScreenState(Context c) { ctx = c; setDaemon(true); }

    boolean awake() {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    @Override public void run() {
        try {
            server = new ServerSocket(8765, 8, InetAddress.getByName("127.0.0.1"));
            while (!isInterrupted()) {
                Socket s = server.accept();
                try {
                    s.setSoTimeout(3000);
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                    String first = in.readLine();
                    String line;
                    while ((line = in.readLine()) != null && line.length() > 0) { }
                    android.util.Log.d("TVHome", "state asked: " + first + " awake=" + awake());
                    boolean preflight = first != null && first.startsWith("OPTIONS");
                    HomeRedirect hr = HomeRedirect.instance;
                    if (hr != null && first != null && first.contains("glass=1")) hr.glassUntil = android.os.SystemClock.elapsedRealtime() + 1500;
                    String fr = hr == null ? "" : hr.front.replaceAll("[^A-Za-z0-9._-]", "");
                    String body = preflight ? "" : "{\"awake\":" + awake() + ",\"front\":\"" + fr + "\",\"back\":" + (hr == null ? 0 : hr.backPresses) + "}";
                    String resp = (preflight ? "HTTP/1.1 204 No Content\r\n" : "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n")
                            + "Access-Control-Allow-Origin: " + ORIGIN + "\r\n"
                            + "Access-Control-Allow-Methods: GET\r\n"
                            + "Access-Control-Allow-Headers: *\r\n"
                            + "Access-Control-Allow-Private-Network: true\r\n"
                            + "Cache-Control: no-store\r\n"
                            + "Content-Length: " + body.length() + "\r\nConnection: close\r\n\r\n" + body;
                    OutputStream out = s.getOutputStream();
                    out.write(resp.getBytes("UTF-8"));
                    out.flush();
                } catch (Exception ignored) {
                } finally {
                    try { s.close(); } catch (Exception ignored) { }
                }
            }
        } catch (Exception e) {
            android.util.Log.i("TVHome", "screen state server stopped: " + e);
        }
    }

    void shutdown() {
        interrupt();
        try { if (server != null) server.close(); } catch (Exception ignored) { }
    }
}
