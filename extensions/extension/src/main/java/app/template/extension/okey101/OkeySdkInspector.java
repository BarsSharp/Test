package app.template.extension.okey101;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 101 Okey Plus 17.8.0: No-ADB read-only SDK inspector (v5).
 *
 * No methods in reward, ads or billing are patched. A one-shot Activity
 * hook adds a small "101 TEST" button. On demand only, the inspector calls
 * existing UnityHelper.isStarted(), UnityHelper.getAdsNetworkInfo(),
 * UnityHelper.showMediationDebugger(). Never copies the raw network-info
 * response; only safe, allowlisted summary fields.
 *
 * No INTERNET access, identifiers, authentication details, signatures,
 * placement names, campaign payloads, or server endpoints are collected.
 */
public final class OkeySdkInspector {
    private static final String STORE = "okey101_v6_inspector";
    private static final String KEY = "events";
    private static final int MAX_SIZE = 12000;
    private static final AtomicBoolean installed = new AtomicBoolean(false);
    private OkeySdkInspector() {}

    public static void onResume(Activity activity) {
        if (activity == null) return;
        log(activity, "ACTIVITY_RESUME");
        OkeyOwnLogcat.start(activity.getApplicationContext());
        if (!installed.compareAndSet(false, true)) return;
        try {
            ViewGroup root = activity.findViewById(android.R.id.content);
            if (!(root instanceof FrameLayout)) {
                log(activity, "UI_UNSUPPORTED_ROOT");
                Toast.makeText(activity, "101 v6: UI root unsupported", Toast.LENGTH_SHORT).show();
                return;
            }
            Button button = new Button(activity);
            button.setText("101\nLOG");
            button.setTextSize(10);
            button.setAllCaps(false);
            button.setTextColor(Color.WHITE);
            button.setBackgroundColor(0xCC233E55);
            button.setTypeface(Typeface.DEFAULT_BOLD);
            button.setPadding(0,0,0,0);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(activity, 70), dp(activity, 45),
                Gravity.RIGHT | Gravity.TOP);
            lp.setMargins(0,dp(activity, 42),dp(activity, 6),0);
            button.setOnClickListener(v -> showMenu(activity));
            root.addView(button, lp);
            log(activity, "V6_BUTTON_INSTALLED");
            Toast.makeText(activity, "101 v6 reklam logu aktif", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            installed.set(false);
            log(activity, "V6_UI_FAILURE type=" + cleanType(t));
        }
    }

    private static int dp(Activity a,int v) {
        return (int)(v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT).format(new Date());
    }

    private static String cleanType(Throwable t) {
        if (t instanceof InvocationTargetException && t.getCause() != null) t=t.getCause();
        String n=t.getClass().getSimpleName();
        return n.replaceAll("[^A-Za-z0-9_]", "").substring(0,Math.min(64,n.length()));
    }

    private static synchronized void log(Activity a,String event) {
        try {
            SharedPreferences p=a.getApplicationContext().getSharedPreferences(STORE,Context.MODE_PRIVATE);
            String current=p.getString(KEY,"");
            String next=current+now()+" | "+event+"\n";
            if(next.length()>MAX_SIZE){
                int start=next.length()-MAX_SIZE;
                int index=next.indexOf('\n',start);
                next=(index>=0)?next.substring(index+1):next.substring(start);
            }
            p.edit().putString(KEY,next).apply();
        }catch(RuntimeException ignored){}
    }

    private static Class<?> helper(Activity a) throws ClassNotFoundException {
        return Class.forName("com.zynga.sdk.mobileads.unity.UnityHelper",false,a.getClassLoader());
    }

    private static void collectStatus(Activity a) {
        log(a,"STATUS_CHECK_REQUESTED");
        try {
            Class<?> h=helper(a);
            log(a,"UNITY_HELPER_CLASS_PRESENT");
            Method started=h.getMethod("isStarted");
            Object value=started.invoke(null);
            log(a,"SDK_STARTED "+(Boolean.TRUE.equals(value)?"TRUE":"FALSE"));

            try {
                String raw=(String)h.getMethod("getAdsNetworkInfo").invoke(null);
                if (raw==null) {
                    log(a,"NETWORK_INFO_NULL");
                } else {
                    JSONObject j=new JSONObject(raw);
                    String mediator=j.optString("Mediator","UNKNOWN");
                    // Whitelist a short, plain provider label, never an id or URL.
                    mediator=mediator.replaceAll("[^A-Za-z_]","");
                    if(mediator.length()>35) mediator=mediator.substring(0,35);
                    log(a,"SDK_MEDIATOR "+(mediator.isEmpty()?"UNKNOWN":mediator));
                    log(a,"NETWORK_INFO_PRESENT "+(j.has("Networks")?"TRUE":"FALSE"));
                    String networkSummary=j.optString("Networks","");
                    log(a,"NETWORK_INFO_NONEMPTY "+(networkSummary.isEmpty()?"FALSE":"TRUE"));
                }
            }catch(Throwable t){log(a,"NETWORK_INFO_ERROR type="+cleanType(t));}
        }catch(Throwable t){
            log(a,"STATUS_CHECK_ERROR type="+cleanType(t));
        }
    }

    private static void runDebugger(Activity a) {
        log(a,"MEDIATION_DEBUGGER_REQUESTED");
        try {
            Class<?> h=helper(a);
            Object result=h.getMethod("showMediationDebugger").invoke(null);
            log(a,"MEDIATION_DEBUGGER_RESULT "+(Boolean.TRUE.equals(result)?"TRUE":"FALSE"));
            if(!Boolean.TRUE.equals(result))
                Toast.makeText(a,"SDK debugger acilmadi; logu kopyala",Toast.LENGTH_LONG).show();
        }catch(Throwable t){
            log(a,"MEDIATION_DEBUGGER_ERROR type="+cleanType(t));
            Toast.makeText(a,"SDK debugger hata verdi; logu kopyala",Toast.LENGTH_LONG).show();
        }
    }

    private static void clipboard(Activity a) {
        String data=a.getApplicationContext()
            .getSharedPreferences(STORE,Context.MODE_PRIVATE).getString(KEY,"");
        try{
            ClipboardManager cb=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
            if(cb!=null) {
                cb.setPrimaryClip(ClipData.newPlainText("101 Okey v6 tanilama",
                    "101 Okey v6 SDK + ON-PROCESS ADS LOGGER (KIMLIKSIZ)\n"+data+"\n"+OkeyOwnLogcat.snapshot(a)));
                Toast.makeText(a,"101 v6 tanilama kopyalandi",Toast.LENGTH_LONG).show();
            }
        }catch(RuntimeException t){log(a,"CLIPBOARD_ERROR type="+cleanType(t));}
    }

    private static void showMenu(Activity a) {
        if(a.isFinishing() || (Build.VERSION.SDK_INT>=17&&a.isDestroyed()))return;
        try {
            new AlertDialog.Builder(a)
              .setTitle("101 Okey v6 — Reklam Hata Kaydi")
              .setMessage("Reklam/odul kodu degistirilmez.\n\n"
                 +"SDK DURUMU: baslatildi mi, hangi mediation sistemi?\n"
                 +"SDK DEBUGGER: reklam saglayicisinin kendi hata ayiklama ekrani (desteklenirse).\n"
                 +"LOGU KOPYALA: kendi surecinin reklam hata sinyalleri.\n\n"
                 +"Durumu kontrol et, reklam izle secenegini dene, sonra tekrar buradan logu kopyala.")
              .setPositiveButton("SDK DURUMU",(d,w)->{
                  collectStatus(a); showLog(a);
              })
              .setNeutralButton("SDK DEBUGGER",(d,w)->runDebugger(a))
              .setNegativeButton("LOGU KOPYALA",(d,w)->clipboard(a))
              .show();
        }catch(Throwable t){log(a,"MENU_ERROR type="+cleanType(t));}
    }

    private static void showLog(Activity a) {
        try {
            String data=a.getApplicationContext().getSharedPreferences(STORE,Context.MODE_PRIVATE)
                  .getString(KEY,"");
            new AlertDialog.Builder(a)
                .setTitle("101 v6 — durum sonucu")
                .setMessage(data.length()>2800?data.substring(data.length()-2800):data)
                .setPositiveButton("LOGU KOPYALA",(d,w)->clipboard(a))
                .setNegativeButton("KAPAT",(d,w)->d.dismiss())
                .show();
        } catch(Throwable t){log(a,"SHOW_LOG_ERROR type="+cleanType(t));}
    }
}
