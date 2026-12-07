package app.template.extension.okey101;

import android.app.Activity;
import android.util.Log;

/** Enables localhost-only Frida Gadget once; no ad/reward business logic. */
public final class OkeyV9Loader {
    private static volatile boolean attempted = false;
    private static final String TAG = "OkeyV9";

    public static synchronized void onResume(Activity activity) {
        if (attempted) return;
        attempted = true;
        try {
            System.loadLibrary("frida-gadget");
            Log.i(TAG, "FRIDA_GADGET_LOADED localhost_port=27042");
        } catch (Throwable t) {
            Log.e(TAG, "FRIDA_GADGET_LOAD_FAILED " + t.getClass().getName() + ": " + t.getMessage());
        }
    }
}
