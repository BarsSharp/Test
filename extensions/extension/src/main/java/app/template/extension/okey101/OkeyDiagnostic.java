package app.template.extension.okey101;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 101 Okey Plus 17.8.0, Morphe v4 diagnostic.
 * Zero network access. Only event name, local timestamp, and a sanitized
 * category/code are retained in app-private SharedPreferences.
 * No receipts, signatures, tokens, user IDs, URLs or ad payloads are read.
 * A dialog on a fresh game launch allows copying records without ADB.
 */
public final class OkeyDiagnostic {
    private static volatile Context application;
    private static final String STORE = "okey101_v4_diagnostics";
    private static final String EVENTS = "events";
    private static final int MAX_CHARS = 14000;
    private static final AtomicBoolean dialogShown = new AtomicBoolean(false);
    private static final List<String> early = new ArrayList<>();
    private OkeyDiagnostic() { }

    public static void onResume(Activity activity) {
        if (activity == null) return;
        Context c = activity.getApplicationContext();
        application = c;
        synchronized (OkeyDiagnostic.class) {
            for (String line : early) append(c, line);
            early.clear();
        }
        log("ACTIVITY_RESUME");
        if (dialogShown.compareAndSet(false, true)) {
            activity.runOnUiThread(() -> {
                try {
                    // Avoid opening the dialog before the Unity Activity has a window.
                    new Handler(Looper.getMainLooper()).postDelayed(() -> showDialog(activity), 1800);
                } catch (RuntimeException ignored) {
                    Toast.makeText(c, "101 Okey v4 logger aktif", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private static String timestamp(String event) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
                .format(new Date()) + " | " + event + "\n";
    }

    private static synchronized void log(String event) {
        final String line = timestamp(event);
        Context c = application;
        if (c == null) {
            if (early.size() < 60) early.add(line);
        } else {
            append(c, line);
        }
    }

    private static void append(Context c, String line) {
        try {
            SharedPreferences p = c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String current = p.getString(EVENTS, "");
            String updated = current + line;
            if (updated.length() > MAX_CHARS) {
                int from = updated.length() - MAX_CHARS;
                int nextLine = updated.indexOf('\n', from);
                updated = nextLine >= 0 ? updated.substring(nextLine + 1) : updated.substring(from);
            }
            p.edit().putString(EVENTS, updated).apply();
        } catch (RuntimeException ignored) {
            // Diagnostics must not interrupt gameplay.
        }
    }

    private static String safeCode(String raw) {
        if (raw == null || raw.isEmpty()) return "UNKNOWN";
        String safe = raw.replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.substring(0, Math.min(48, safe.length()));
    }

    private static String getSafeErrorCode(Object details) {
        if (details == null) return "NO_DETAILS";
        try {
            Method m = details.getClass().getMethod("getErrorCode");
            Object value = m.invoke(details);
            return value instanceof String ? safeCode((String) value) : "NO_CODE";
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return "CODE_UNAVAILABLE";
        }
    }

    // Distinct entry points avoid injecting temporary registers in the target methods.
    public static void requestedFromUnity() { log("REWARD_REQUEST_UNITY"); }
    public static void showCalled() { log("REWARD_SHOW_CALLED"); }
    public static void loaded() { log("REWARD_LOADED"); }
    public static void loadFailed(Object details) { log("REWARD_LOAD_FAILED code=" + getSafeErrorCode(details)); }
    public static void displayed() { log("REWARD_DISPLAYED"); }
    public static void displayFailed(Object details) { log("REWARD_DISPLAY_FAILED code=" + getSafeErrorCode(details)); }
    public static void dismissed() { log("REWARD_DISMISSED"); }
    public static void adCreditEvent() { log("REWARD_CREDIT_EVENT"); }
    public static void creditProcessed() { log("REWARD_CREDIT_SENT_TO_UNITY"); }
    public static void validateRequested() { log("CREDIT_VALIDATE_REQUEST"); }
    public static void remoteCompleteRequested() { log("CREDIT_COMPLETE_REMOTE_CALL"); }
    public static void validated() { log("CREDIT_VALIDATE_SUCCESS"); }
    public static void validationFailed(String code) { log("CREDIT_VALIDATE_FAILURE code=" + safeCode(code)); }
    public static void interstitialCheck() { log("DAP_INTERSTITIAL_AVAILABILITY_CHECK"); }

    private static void showDialog(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            Context c = activity.getApplicationContext();
            String records = c.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                    .getString(EVENTS, "");
            String preview = records.length() > 900
                    ? "..." + records.substring(records.length() - 900) : records;
            String message = "Kayıt sadece bu telefonda tutulur.\n"
                    + "Ödüllü reklamı iki kez dene, oyunu tamamen kapatıp aç, "
                    + "sonra LOGU KOPYALA'ya bas ve sohbete yapıştır.\n\n"
                    + (preview.isEmpty() ? "Henüz olay yok." : preview);
            new AlertDialog.Builder(activity)
                .setTitle("101 Okey v4 - Tanılama Kaydı")
                .setMessage(message)
                .setPositiveButton("LOGU KOPYALA", (dialog, id) -> {
                    String full = c.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                            .getString(EVENTS, "");
                    ClipboardManager clipboard = (ClipboardManager)
                            c.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("101 Okey v4 tanılama",
                                "101 Okey v4 diagnostic (yalnızca olaylar)\n" + full));
                        Toast.makeText(c, "Tanılama logu kopyalandı", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("TESTE DEVAM ET", (dialog, id) -> dialog.dismiss())
                .setNeutralButton("KAYDI TEMİZLE", (dialog, id) -> {
                    c.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                            .edit().remove(EVENTS).apply();
                    Toast.makeText(c, "Tanılama kaydı temizlendi", Toast.LENGTH_SHORT).show();
                })
                .show();
        } catch (RuntimeException ignored) {
            Toast.makeText(activity.getApplicationContext(),
                    "101 Okey v4 logger aktif (pencere acilamadi)",
                    Toast.LENGTH_SHORT).show();
        }
    }
}
