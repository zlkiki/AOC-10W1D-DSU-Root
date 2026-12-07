package com.wetao.note;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * JNI bridge matching /system/lib64/libwetao3.so symbol expectations.
 */
public class WetaoNoteNative {
    private static final String TAG = "WetaoNoteNative";

    static {
        System.loadLibrary("wetao3");
    }

    public interface OnWetaoEventListener {
        void onWetaoEvent(int viewId, int action, int toolType, float x, float y,
                          float pressure, int buttonState, float strokeWidth);
    }

    private static volatile OnWetaoEventListener sListener;
    private boolean mInited = false;
    private boolean mStarted = false;

    public static void setOnWetaoEventListener(OnWetaoEventListener listener) {
        sListener = listener;
    }

    public static ClassLoader getClassLoader() {
        return WetaoNoteNative.class.getClassLoader();
    }

    public static void forceUpdateJava() {
    }

    /**
     * Called directly from native libwetao3.so thread on Wacom EMR events.
     */
    public static void receiveEmrEvent(int viewId, float x, float y, int action,
                                       int toolType, float pressure, int buttonState,
                                       float strokeWidth) {
        OnWetaoEventListener l = sListener;
        if (l != null) {
            l.onWetaoEvent(viewId, action, toolType, x, y, pressure, buttonState, strokeWidth);
        }
    }

    public static void setPropertySafe(String key, String val) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method set = sp.getMethod("set", String.class, String.class);
            set.invoke(sp, key, val);
        } catch (Throwable t) {
            Log.w(TAG, "setProperty skipped (" + key + "=" + val + "): " + t.getMessage());
        }
    }

    public boolean init() {
        mInited = native_init();
        return mInited;
    }

    public boolean isInitialized() {
        return mInited;
    }

    public boolean isStarted() {
        return mStarted;
    }

    public boolean enable() {
        if (!mInited) return false;
        if (native_is_enable()) {
            mStarted = true;
        } else {
            mStarted = native_enable(true);
        }
        setPropertySafe("sys.wetao.pointer.show", "false");
        return mStarted;
    }

    public boolean disable() {
        if (!mInited) return false;
        if (!native_is_enable()) {
            mStarted = false;
        } else {
            mStarted = !native_enable(false);
        }
        setPropertySafe("sys.wetao.pointer.show", "true");
        return !mStarted;
    }

    public void exit() {
        mStarted = false;
        mInited = false;
        try {
            native_exit();
        } catch (Throwable t) {
            Log.w(TAG, "native_exit error: " + t.getMessage());
        }
    }

    public native boolean native_init();
    public native boolean native_exit();
    public native boolean native_enable(boolean enable);
    public native void native_enable_tp(boolean enable);
    public native boolean native_is_enable();
    public native boolean native_add_rect(int viewId, Rect rect);
    public native boolean native_enable_rect(int viewId);
    public native boolean native_disable_rect(int viewId);
    public native void native_clear_rect(int viewId);
    public native void native_clear();
    public native boolean native_remove_all_rect();
    public native void native_set_pen_type(int penType);
    public native void native_set_pen_width(float width);
    public native void native_set_pen_color(int color);
    public native void native_set_eraser_width(int width);
    public native void native_set_rotate(int rotateDegree);
    public native void native_set_render_mode(boolean mode);
    public native void native_draw_point(float x, float y, float pressure, int action,
                                         float strokeWidth, int toolType);
    public native void native_wetao_render_rect(Bitmap bitmap, Rect rect, int mode);
    public native void native_debug(boolean debug);
}
