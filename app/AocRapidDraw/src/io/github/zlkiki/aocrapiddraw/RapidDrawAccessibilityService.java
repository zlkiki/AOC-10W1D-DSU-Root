package io.github.zlkiki.aocrapiddraw;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

/**
 * Watches foreground app switches (auto-enable for selected note apps)
 * and TYPE_VIEW_SCROLLED events (immediately clear temporary OSD ink).
 */
public class RapidDrawAccessibilityService extends AccessibilityService {
    private static final String TAG = "AocRapidDrawA11y";
    public static volatile RapidDrawAccessibilityService sInstance;
    public static volatile String sCurrentPackage = "";
    public static volatile long sScrollClearCount = 0;

    private AppProfileStore mStore;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        sInstance = this;
        mStore = new AppProfileStore(this);
        Log.i(TAG, "AccessibilityService connected");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        if (mStore == null) mStore = new AppProfileStore(this);

        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null) return;
        String pkg = pkgCs.toString();

        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            handleWindowChanged(pkg);
        } else if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            handleScrolled(pkg);
        }
    }

    private void handleWindowChanged(String pkg) {
        if (isIgnoredTransientPackage(pkg)) return;

        if (!pkg.equals(sCurrentPackage)) {
            sCurrentPackage = pkg;
            Log.i(TAG, "foreground -> " + pkg);
        }

        if (getPackageName().equals(pkg)) {
            // Only pause OSD when our configuration Activity itself is visibly resumed
            if (MainActivity.sVisible && !mStore.isManualMode() && RapidDrawService.sRunning) {
                sendSvcAction(RapidDrawService.ACTION_APP_INACTIVE, pkg);
            }
            return;
        }

        if (mStore.isWatchedAndEnabled(pkg)) {
            mStore.setLastTargetPackage(pkg);
            if (RapidDrawService.sRunning && pkg.equals(RapidDrawService.sActivePackage)) {
                return;
            }
            if (Settings.canDrawOverlays(this)) {
                sendSvcAction(RapidDrawService.ACTION_APP_ACTIVE, pkg);
            }
        } else if (!mStore.isManualMode() && RapidDrawService.sRunning) {
            sendSvcAction(RapidDrawService.ACTION_APP_INACTIVE, pkg);
        }
    }

    private void handleScrolled(String pkg) {
        if (RapidDrawService.sRunning && pkg.equals(RapidDrawService.sActivePackage)) {
            AppProfileStore.AppProfile prof = mStore.getProfile(pkg, 1404, 1872);
            if (prof.clearOnScroll) {
                sScrollClearCount++;
                Log.i(TAG, "scroll detected in " + pkg + " -> immediate clear (#" + sScrollClearCount + ")");
                RapidDrawService.requestImmediateClear();
            }
        }
    }

    private void sendSvcAction(String action, String pkg) {
        Intent i = new Intent(this, RapidDrawService.class)
                .setAction(action)
                .putExtra(RapidDrawService.EXTRA_PACKAGE, pkg);
        if (RapidDrawService.sServiceAlive) {
            startService(i);
        } else {
            startForegroundService(i);
        }
    }

    private static boolean isIgnoredTransientPackage(String pkg) {
        return pkg.equals("com.android.systemui")
                || pkg.equals("android")
                || pkg.contains("inputmethod")
                || pkg.contains("keyboard")
                || pkg.equals("com.innowaveglobal.keyboard");
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        sInstance = null;
        super.onDestroy();
    }
}
