package io.github.zlkiki.aocrapiddraw;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import com.wetao.note.WetaoNoteNative;

/**
 * Stage 2 MVP Foreground Service:
 * - Persistent notification for watched note apps
 * - Auto ON/OFF per target package (with per-package saved Rect)
 * - Inactivity debounce clear + optional max-hold periodic clear + immediate scroll clear
 * - On-screen RegionOverlayEditor trigger directly over target app
 */
public class RapidDrawService extends Service {
    private static final String TAG = "AocRapidDraw";
    private static final String CHANNEL_ID = "aoc_rapid_draw_ch";
    private static final int NOTIF_ID = 1001;
    private static final int RECT_ID = 1;

    public static final String ACTION_START = "io.github.zlkiki.aocrapiddraw.START";
    public static final String ACTION_STOP = "io.github.zlkiki.aocrapiddraw.STOP";
    public static final String ACTION_CLEAR = "io.github.zlkiki.aocrapiddraw.CLEAR";
    public static final String ACTION_RELOAD = "io.github.zlkiki.aocrapiddraw.RELOAD";
    public static final String ACTION_APP_ACTIVE = "io.github.zlkiki.aocrapiddraw.APP_ACTIVE";
    public static final String ACTION_APP_INACTIVE = "io.github.zlkiki.aocrapiddraw.APP_INACTIVE";
    public static final String ACTION_OPEN_GUIDE = "io.github.zlkiki.aocrapiddraw.OPEN_GUIDE";
    public static final String EXTRA_PACKAGE = "extra_package";

    public static volatile RapidDrawService sInstance;
    public static volatile boolean sServiceAlive = false;
    public static volatile boolean sRunning = false;
    public static volatile String sActivePackage = AppProfileStore.DEFAULT_TARGET_PKG;
    public static volatile long sEventCount = 0;
    public static volatile String sLastStatus = "Idle";

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private WindowManager mWm;
    private View mOverlayView;
    private WetaoNoteNative mNative;
    private AppProfileStore mStore;
    private RegionOverlayEditor mEditor;

    private AppProfileStore.AppProfile mProfile;
    private boolean mBurstActive = false;
    private long mLastLogMs = 0L;

    private final Runnable mIdleClearRunnable = new Runnable() {
        @Override
        public void run() {
            clearOverlayInk("idle");
        }
    };

    private final Runnable mMaxHoldClearRunnable = new Runnable() {
        @Override
        public void run() {
            clearOverlayInk("maxHold");
        }
    };

    public static void requestImmediateClear() {
        RapidDrawService svc = sInstance;
        if (svc != null) {
            svc.mHandler.post(new Runnable() {
                @Override
                public void run() {
                    svc.clearOverlayInk("scroll");
                }
            });
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        sServiceAlive = true;
        ensureChannel();
        mWm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        mStore = new AppProfileStore(this);
        sActivePackage = mStore.getLastTargetPackage();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        String pkgExtra = intent != null ? intent.getStringExtra(EXTRA_PACKAGE) : null;

        if (ACTION_STOP.equals(action)) {
            mStore.setManualMode(false);
            stopEverything();
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(NOTIF_ID, buildNotification());

        if (ACTION_CLEAR.equals(action)) {
            clearOverlayInk("manualNotif");
            return START_STICKY;
        }

        if (ACTION_OPEN_GUIDE.equals(action)) {
            sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
            final String targetPkg = (pkgExtra != null && !pkgExtra.isEmpty())
                    ? pkgExtra : mStore.getLastTargetPackage();
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    openRegionGuide(targetPkg);
                }
            }, 250);
            return START_STICKY;
        }

        if (ACTION_APP_INACTIVE.equals(action)) {
            pauseWetao();
            updateNotification();
            return START_STICKY;
        }

        if (ACTION_APP_ACTIVE.equals(action)) {
            if (pkgExtra != null && !pkgExtra.isEmpty()) {
                sActivePackage = pkgExtra;
                mStore.setLastTargetPackage(pkgExtra);
            }
            activateWetaoForPackage(sActivePackage);
            updateNotification();
            return START_STICKY;
        }

        if (ACTION_RELOAD.equals(action)) {
            if (pkgExtra != null && !pkgExtra.isEmpty()) {
                sActivePackage = pkgExtra;
            }
            if (sRunning || mStore.isManualMode()) {
                activateWetaoForPackage(sActivePackage);
                updateNotification();
            }
            return START_STICKY;
        }

        // ACTION_START
        if (pkgExtra != null && !pkgExtra.isEmpty()) {
            sActivePackage = pkgExtra;
            mStore.setLastTargetPackage(pkgExtra);
        } else {
            sActivePackage = mStore.getLastTargetPackage();
        }
        if (Settings.canDrawOverlays(this)) {
            activateWetaoForPackage(sActivePackage);
        } else {
            sLastStatus = "오버레이 권한 필요";
        }
        updateNotification();
        return START_STICKY;
    }

    private void openRegionGuide(final String targetPkg) {
        if (!Settings.canDrawOverlays(this)) return;
        if (mEditor != null) {
            mEditor.dismiss(false);
            mEditor = null;
        }
        final boolean wasRunning = sRunning;
        pauseWetao();
        mEditor = new RegionOverlayEditor(this, targetPkg, new RegionOverlayEditor.Callback() {
            @Override
            public void onFinished(boolean saved) {
                mEditor = null;
                if (saved || wasRunning) {
                    sActivePackage = targetPkg;
                    activateWetaoForPackage(targetPkg);
                    updateNotification();
                }
            }
        });
        mEditor.show();
    }

    private void activateWetaoForPackage(String pkg) {
        if (!Settings.canDrawOverlays(this)) {
            sLastStatus = "오버레이 권한 없음";
            return;
        }
        attachPassThroughOverlay();
        stopWetaoOnly();
        startWetao(pkg);
    }

    private void pauseWetao() {
        stopWetaoOnly();
        sLastStatus = "대기 중 (지정 앱 진입 시 자동 활성)";
    }

    private void attachPassThroughOverlay() {
        if (mOverlayView != null) return;
        mOverlayView = new View(this);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        try {
            mWm.addView(mOverlayView, lp);
        } catch (Throwable t) {
            Log.e(TAG, "addView failed: " + t.getMessage(), t);
        }
    }

    private void startWetao(String pkg) {
        try {
            Display d = mWm.getDefaultDisplay();
            Point size = new Point();
            d.getRealSize(size);
            int w = size.x;
            int h = size.y;

            mProfile = mStore.getProfile(pkg, w, h);
            if (mNative == null) {
                mNative = new WetaoNoteNative();
            }
            if (!mNative.init()) {
                sLastStatus = "native_init() 실패";
                Log.e(TAG, sLastStatus);
                return;
            }

            int rot = (mProfile.rotateMode >= 0) ? mProfile.rotateMode : (w < h ? 1 : 0);
            mNative.native_debug(false);
            mNative.native_set_render_mode(false);
            mNative.native_set_rotate(rot);
            mNative.native_set_pen_type(mProfile.penType);
            mNative.native_set_pen_color(0);
            mNative.native_set_pen_width(mProfile.penWidth);
            mNative.native_set_eraser_width(24);

            Rect rect = mProfile.toRect(w, h);
            mNative.native_remove_all_rect();
            boolean rectOk = mNative.native_add_rect(RECT_ID, rect);
            boolean enRectOk = mNative.native_enable_rect(RECT_ID);

            WetaoNoteNative.setOnWetaoEventListener(new WetaoNoteNative.OnWetaoEventListener() {
                @Override
                public void onWetaoEvent(int viewId, final int action, final int toolType,
                                         final float x, final float y, final float pressure,
                                         final int buttonState, float strokeWidth) {
                    sEventCount++;
                    long now = System.currentTimeMillis();
                    if (action != MotionEvent.ACTION_MOVE || (now - mLastLogMs > 500)) {
                        mLastLogMs = now;
                        Log.i(TAG, "emr #" + sEventCount + " act=" + action
                                + " tool=" + toolType + " btn=" + buttonState);
                    }
                    mHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!sRunning || mProfile == null) return;
                            mHandler.removeCallbacks(mIdleClearRunnable);
                            int delay = (buttonState == 32 || toolType == 4)
                                    ? Math.min(300, mProfile.clearDelayMs)
                                    : mProfile.clearDelayMs;
                            mHandler.postDelayed(mIdleClearRunnable, delay);

                            if (mProfile.maxHoldMs > 0 && !mBurstActive) {
                                mBurstActive = true;
                                mHandler.postDelayed(mMaxHoldClearRunnable, mProfile.maxHoldMs);
                            }
                        }
                    });
                }
            });

            boolean enabled = mNative.enable();
            // Re-apply pen config after enable() in case PaintWorker init resets defaults
            mNative.native_set_pen_type(mProfile.penType);
            mNative.native_set_pen_color(0);
            mNative.native_set_pen_width(mProfile.penWidth);
            sRunning = enabled;
            sLastStatus = "ON [" + shortPkg(pkg) + "] " + rect.toShortString()
                    + " w=" + mProfile.penWidth + " (add=" + rectOk + ", enRect=" + enRectOk + ")";
            Log.i(TAG, sLastStatus);
        } catch (Throwable t) {
            sRunning = false;
            sLastStatus = "오류: " + t.getClass().getSimpleName() + ": " + t.getMessage();
            Log.e(TAG, sLastStatus, t);
        }
    }

    private void clearOverlayInk(String reason) {
        mHandler.removeCallbacks(mIdleClearRunnable);
        mHandler.removeCallbacks(mMaxHoldClearRunnable);
        mBurstActive = false;
        if (mNative != null && mNative.isInitialized()) {
            try {
                mNative.native_clear();
                mNative.native_clear_rect(RECT_ID);
                Log.i(TAG, "clearOverlayInk reason=" + reason);
            } catch (Throwable t) {
                Log.w(TAG, "clear failed: " + t.getMessage());
            }
        }
    }

    private void stopWetaoOnly() {
        mHandler.removeCallbacks(mIdleClearRunnable);
        mHandler.removeCallbacks(mMaxHoldClearRunnable);
        mBurstActive = false;
        WetaoNoteNative.setOnWetaoEventListener(null);
        if (mNative != null) {
            try {
                mNative.native_clear();
                mNative.disable();
                mNative.native_remove_all_rect();
                mNative.exit();
            } catch (Throwable t) {
                Log.w(TAG, "stopWetao error: " + t.getMessage());
            }
            mNative = null;
        }
        sRunning = false;
    }

    private void stopEverything() {
        if (mEditor != null) {
            mEditor.dismiss(false);
            mEditor = null;
        }
        stopWetaoOnly();
        if (mOverlayView != null) {
            try {
                mWm.removeView(mOverlayView);
            } catch (Throwable ignored) {
            }
            mOverlayView = null;
        }
        sLastStatus = "Stopped";
    }

    @Override
    public void onDestroy() {
        stopEverything();
        sServiceAlive = false;
        sInstance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "AOC RapidDraw MVP", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
    }

    private void updateNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && sServiceAlive) {
            nm.notify(NOTIF_ID, buildNotification());
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent piOpen = PendingIntent.getActivity(
                this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        Intent guideIntent = new Intent(this, RapidDrawService.class)
                .setAction(ACTION_OPEN_GUIDE)
                .putExtra(EXTRA_PACKAGE, sActivePackage);
        PendingIntent piGuide = PendingIntent.getService(
                this, 1, guideIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        Intent clearIntent = new Intent(this, RapidDrawService.class).setAction(ACTION_CLEAR);
        PendingIntent piClear = PendingIntent.getService(
                this, 2, clearIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        Intent stopIntent = new Intent(this, RapidDrawService.class).setAction(ACTION_STOP);
        PendingIntent piStop = PendingIntent.getService(
                this, 3, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT);

        String title = sRunning
                ? ("RapidDraw 활성 (" + shortPkg(sActivePackage) + ")")
                : "RapidDraw 대기 중 (앱 감지)";
        String text = (mProfile != null)
                ? ("지연 " + mProfile.clearDelayMs + "ms · 스크롤소거 "
                    + (mProfile.clearOnScroll ? "ON" : "OFF"))
                : "지정 앱 실행 시 자동 활성화";

        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_edit)
                .setContentIntent(piOpen)
                .addAction(new Notification.Action.Builder(null, "구역설정", piGuide).build())
                .addAction(new Notification.Action.Builder(null, "즉시비우기", piClear).build())
                .addAction(new Notification.Action.Builder(null, "종료", piStop).build())
                .setOngoing(true)
                .build();
    }

    private static String shortPkg(String pkg) {
        if (pkg == null) return "";
        int i = pkg.lastIndexOf('.');
        return (i >= 0 && i + 1 < pkg.length()) ? pkg.substring(i + 1) : pkg;
    }
}
