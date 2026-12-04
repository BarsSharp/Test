package app.template.extension.okey101;

import android.app.Activity;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * v3: Diagnostics only. No instrumentation of rewarded advertising.
 * One startup toast and one Toast when non-rewarded interstitial availability
 * is actually checked.
 */
public final class OkeyToast {
    private static volatile WeakReference<Activity> current =
            new WeakReference<>(null);
    private static final AtomicBoolean startupShown = new AtomicBoolean(false);
    private static final AtomicBoolean interstitialShown = new AtomicBoolean(false);

    private OkeyToast() {}

    public static void onResume(Activity activity) {
        if (activity == null) return;
        current = new WeakReference<>(activity);
        if (startupShown.compareAndSet(false, true)) {
            show(activity, "101 Okey v3 patch aktif");
        }
    }

    public static void onInterstitialCheck() {
        Activity activity = current.get();
        if (activity != null && interstitialShown.compareAndSet(false, true)) {
            show(activity, "101 Okey v3: reklam kontrolu calisti");
        }
    }

    private static void show(Activity activity, String message) {
        try {
            activity.runOnUiThread(() ->
                Toast.makeText(activity.getApplicationContext(), message, Toast.LENGTH_SHORT).show()
            );
        } catch (RuntimeException ignored) {
            // Diagnostics must not interrupt game startup.
        }
    }
}
