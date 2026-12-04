package app.template.extension.okey101;

import android.app.Activity;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Diagnostic toasts for 101 Okey Plus 17.8.0.
 * No accounts, ad receipts, rewards, or network messages are changed.
 */
public final class OkeyToast {
    private static volatile WeakReference<Activity> current =
            new WeakReference<>(null);
    private static final AtomicBoolean startupShown = new AtomicBoolean(false);
    private static final AtomicBoolean interstitialShown = new AtomicBoolean(false);
    private static final AtomicBoolean rewardedShown = new AtomicBoolean(false);

    private OkeyToast() {}

    public static void onResume(Activity activity) {
        if (activity == null) return;
        current = new WeakReference<>(activity);
        if (startupShown.compareAndSet(false, true)) {
            show(activity, "101 Okey v2 patch aktif");
        }
    }

    /** Called only when the non-rewarded DAP isAvailable() is evaluated. */
    public static void onInterstitialCheck() {
        Activity activity = current.get();
        if (activity != null && interstitialShown.compareAndSet(false, true)) {
            show(activity, "101 Okey v2: zorunlu reklam kontrolu engellendi");
        }
    }

    /** Observes rewarded-ad show attempts but never claims or fakes credits. */
    public static void onRewardedShow(Activity activity) {
        if (activity != null && rewardedShown.compareAndSet(false, true)) {
            show(activity, "101 Okey v2: odullu reklam akisi tetiklendi");
        }
    }

    private static void show(Activity activity, String message) {
        try {
            activity.runOnUiThread(() ->
                Toast.makeText(activity.getApplicationContext(), message, Toast.LENGTH_SHORT).show()
            );
        } catch (RuntimeException ignored) {
            // Diagnostics must not interrupt game startup or ad flow.
        }
    }
}
