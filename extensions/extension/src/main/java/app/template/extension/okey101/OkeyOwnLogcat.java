package app.template.extension.okey101;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 101 Okey Plus 17.8.0 / Morphe v6 — read-only, own-process Android logcat.
 *
 * The Android OS allows ordinary apps to read their OWN log messages, not
 * another app's logs. Launch logcat --pid=<this process> asynchronously.
 * Never save, display or share raw log lines: they may contain identifiers,
 * credentials, signatures or advertising payloads. Instead classify a small
 * allowlist of advertising status/error categories.
 *
 * The mechanism is best-effort: some production SDKs do not log failures,
 * and a separate-UID ad process is not visible. A zero-event log does not
 * establish that no error occurred.
 */
public final class OkeyOwnLogcat {
    private static final String STORE = "okey101_v6_logcat";
    private static final String EVENTS = "classified_events";
    private static final int MAX_CHARS = 14000;
    private static final AtomicBoolean running = new AtomicBoolean(false);
    private static final AtomicInteger linesSeen = new AtomicInteger(0);
    private static final AtomicInteger adSignals = new AtomicInteger(0);
    private static volatile String status = "NOT_STARTED";
    private OkeyOwnLogcat() {}

    public static void start(Context context) {
        if (context == null || !running.compareAndSet(false,true)) return;
        Context app = context.getApplicationContext();
        Thread thread = new Thread(() -> runCapture(app), "Okey101-v6-own-logcat");
        thread.setDaemon(true);
        thread.start();
    }

    private static void runCapture(Context c) {
        java.lang.Process readerProcess = null;
        try {
            int pid = Process.myPid();
            String[] args = {"/system/bin/logcat", "-b", "main", "-v", "brief",
                    "--pid=" + pid, "-T", "1"};
            readerProcess = new ProcessBuilder(args).redirectErrorStream(true).start();
            status = "RUNNING";
            record(c, "LOGCAT_STARTED app_pid_own_only=true");
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(readerProcess.getInputStream(),
                            StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    int count = linesSeen.incrementAndGet();
                    String event = classify(line);
                    if (event != null) {
                        adSignals.incrementAndGet();
                        record(c, event);
                    }
                    // Every ~1000 lines, show that logcat is delivering data
                    // without ever persisting a raw line.
                    if (count % 1000 == 0) record(c, "LOGCAT_READ_1000_MORE_LINES");
                }
            }
            int exit = readerProcess.waitFor();
            status = "EXIT_" + exit;
            record(c, "LOGCAT_EXIT code=" + Math.max(0, Math.min(255, exit)));
        } catch (IOException e) {
            status = "UNAVAILABLE_" + e.getClass().getSimpleName();
            record(c, "LOGCAT_UNAVAILABLE type=" + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            status = "INTERRUPTED";
            record(c, "LOGCAT_INTERRUPTED");
        } catch (SecurityException e) {
            status = "DENIED";
            record(c, "LOGCAT_DENIED");
        } catch (RuntimeException e) {
            status = "ERROR_" + e.getClass().getSimpleName();
            record(c, "LOGCAT_ERROR type=" + safeName(e.getClass().getSimpleName()));
        } finally {
            if (readerProcess != null) readerProcess.destroy();
            running.set(false);
        }
    }

    private static String safeName(String s) {
        if (s == null) return "UNKNOWN";
        String v=s.replaceAll("[^A-Za-z0-9_]", "");
        return v.substring(0,Math.min(v.length(),35));
    }

    // Intentionally does not copy the log line, even in exceptions.
    private static String classify(String line) {
        if (line == null) return null;
        String s=line.toLowerCase(Locale.ROOT);
        String provider = null;
        if(s.contains("applovin") || s.contains("maxsdk") || s.contains("maxmediation")) provider="APPLOVIN_MAX";
        else if(s.contains("ironsource") || s.contains("levelplay")) provider="IRONSOURCE";
        else if(s.contains("admob") || s.contains("googlemobileads") || s.contains("gma sdk")) provider="GOOGLE_ADS";
        else if(s.contains("unityads") || s.contains("unity ads")) provider="UNITY_ADS";
        else if(s.contains("tapjoy")) provider="TAPJOY";
        else if(s.contains("zyngaads") || s.contains("zynga ads") || s.contains("mobileads")) provider="ZYNGA_ADS";
        else if(s.contains("rewardedad") || s.contains("rewarded ad") || s.contains("interstitial")) provider="AD_EVENT";
        if(provider == null) return null;

        String signal = null;
        if(s.contains("no fill") || s.contains("no_fill") || s.contains("no ads to show")
                || s.contains("no ad available") || s.contains("no ad to show"))
            signal="NO_FILL";
        else if(s.contains("not initialized") || s.contains("initialization failed")
                || s.contains("init failed"))
            signal="INIT_FAILURE";
        else if(s.contains("timeout") || s.contains("timed out"))
            signal="TIMEOUT";
        else if(s.contains("invalid ad unit") || s.contains("invalid adunit")
                || s.contains("invalid placement") || s.contains("ad unit not found"))
            signal="INVALID_AD_UNIT";
        else if(s.contains("signature") || s.contains("integrity") || s.contains("unauthorized")
                || s.contains("authentication"))
            signal="AUTH_OR_INTEGRITY";
        else if(s.contains("failed to load") || s.contains("load failed") || s.contains("failedtoload")
                || s.contains("onadfailedtoload"))
            signal="LOAD_FAILED";
        else if(s.contains("failed to show") || s.contains("display failed")
                || s.contains("failed to display"))
            signal="DISPLAY_FAILED";
        else if(s.contains("no network") || s.contains("network error")
                || s.contains("connection failed"))
            signal="NETWORK_ERROR";
        else if(s.contains("not ready") || s.contains("not available"))
            signal="NOT_READY";
        else if(s.contains("reward earned") || s.contains("reward granted") || s.contains("reward success"))
            signal="REWARD_EVENT";
        else if(s.contains("loaded ad") || s.contains("ad loaded") || s.contains("load succeeded"))
            signal="LOAD_SUCCESS";
        else if(s.contains("error") || s.contains("exception") || s.contains("fail"))
            signal="OTHER_ERROR";
        if (signal == null) return null;
        return "OWN_LOGCAT provider=" + provider + " signal=" + signal;
    }

    private static synchronized void record(Context c, String event) {
        try {
            SharedPreferences p=c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String current=p.getString(EVENTS,"");
            String stamp=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
                    .format(new Date());
            String next=current+stamp+" | "+event+"\n";
            if(next.length()>MAX_CHARS) {
                int i=next.length()-MAX_CHARS;
                int j=next.indexOf('\n',i);
                next=(j>=0)?next.substring(j+1):next.substring(i);
            }
            p.edit().putString(EVENTS,next).apply();
        } catch (RuntimeException ignored) {
            // Diagnostics must never interfere with game events.
        }
    }

    public static String snapshot(Context c) {
        String stored = "";
        try {
            stored=c.getApplicationContext().getSharedPreferences(STORE,Context.MODE_PRIVATE)
                    .getString(EVENTS,"");
        } catch(RuntimeException ignored) { }
        return "101 Okey v6 LOCAL LOGCAT (raw lines deliberately omitted)\n"
            + "capture_status=" + status
            + " logcat_lines_seen=" + linesSeen.get()
            + " classified_ad_signals=" + adSignals.get() + "\n"
            + stored;
    }
}
