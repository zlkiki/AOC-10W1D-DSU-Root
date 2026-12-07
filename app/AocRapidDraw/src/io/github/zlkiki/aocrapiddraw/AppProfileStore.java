package io.github.zlkiki.aocrapiddraw;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Persistent per-package writing region and stroke-clear preferences.
 */
public class AppProfileStore {
    private static final String PREFS = "aoc_rapid_draw_profiles";
    private static final String KEY_WATCHED_SET = "watched_packages";
    private static final String KEY_LAST_TARGET_PKG = "last_target_pkg";
    private static final String KEY_MANUAL_MODE = "manual_mode";

    public static final String DEFAULT_TARGET_PKG = "com.microsoft.office.onenote";

    public static class AppProfile {
        public String packageName;
        public boolean enabled;
        public int left;
        public int top;
        public int right;
        public int bottom;
        public int clearDelayMs;
        public int maxHoldMs;       // 0 = disabled (idle clear only), >0 = periodic ceiling
        public boolean clearOnScroll;
        public float penWidth;
        public int penType;         // 0 = ballpoint, 1 = pressure strokes
        public int rotateMode;      // -1 = auto, 0 = landscape, 1 = portrait

        public Rect toRect(int screenW, int screenH) {
            int l = Math.max(0, Math.min(left, screenW - 60));
            int t = Math.max(0, Math.min(top, screenH - 60));
            int r = right <= 0 ? screenW : Math.max(l + 60, Math.min(right, screenW));
            int b = bottom <= 0 ? (screenH - 40) : Math.max(t + 60, Math.min(bottom, screenH));
            return new Rect(l, t, r, b);
        }

        public String summary(int screenW, int screenH) {
            Rect rc = toRect(screenW, screenH);
            String modeStr = maxHoldMs > 0 ? ("유휴+상한(" + maxHoldMs + "ms)") : "연속유휴";
            return rc.toShortString() + " | " + modeStr + " " + clearDelayMs + "ms"
                    + " | 스크롤소거=" + (clearOnScroll ? "ON" : "OFF");
        }
    }

    private final SharedPreferences mSp;

    public AppProfileStore(Context ctx) {
        mSp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ensureDefaults();
    }

    private void ensureDefaults() {
        if (!mSp.contains(KEY_WATCHED_SET)) {
            Set<String> init = new LinkedHashSet<>();
            init.add(DEFAULT_TARGET_PKG);
            mSp.edit()
                    .putStringSet(KEY_WATCHED_SET, init)
                    .putString(KEY_LAST_TARGET_PKG, DEFAULT_TARGET_PKG)
                    .commit();
        }
    }

    public Set<String> getWatchedPackages() {
        return new LinkedHashSet<>(mSp.getStringSet(KEY_WATCHED_SET, new LinkedHashSet<>()));
    }

    public void setPackageWatched(String pkg, boolean watched) {
        Set<String> set = getWatchedPackages();
        if (watched) {
            set.add(pkg);
            mSp.edit()
                    .putStringSet(KEY_WATCHED_SET, set)
                    .putBoolean(k(pkg, "enabled"), true)
                    .commit();
        } else {
            set.remove(pkg);
            mSp.edit()
                    .putStringSet(KEY_WATCHED_SET, set)
                    .putBoolean(k(pkg, "enabled"), false)
                    .commit();
        }
    }

    public boolean isWatchedAndEnabled(String pkg) {
        if (pkg == null) return false;
        Set<String> set = getWatchedPackages();
        return set.contains(pkg) && getProfile(pkg, 1404, 1872).enabled;
    }

    public String getLastTargetPackage() {
        return mSp.getString(KEY_LAST_TARGET_PKG, DEFAULT_TARGET_PKG);
    }

    public void setLastTargetPackage(String pkg) {
        if (pkg != null && !pkg.isEmpty()) {
            mSp.edit().putString(KEY_LAST_TARGET_PKG, pkg).apply();
        }
    }

    public boolean isManualMode() {
        return mSp.getBoolean(KEY_MANUAL_MODE, false);
    }

    public void setManualMode(boolean manual) {
        mSp.edit().putBoolean(KEY_MANUAL_MODE, manual).apply();
    }

    public AppProfile getProfile(String pkg, int screenW, int screenH) {
        if (pkg == null || pkg.isEmpty()) pkg = DEFAULT_TARGET_PKG;
        AppProfile p = new AppProfile();
        p.packageName = pkg;
        p.enabled = mSp.getBoolean(k(pkg, "enabled"), getWatchedPackages().contains(pkg));
        p.left = mSp.getInt(k(pkg, "left"), 0);
        p.top = mSp.getInt(k(pkg, "top"), 220);
        p.right = mSp.getInt(k(pkg, "right"), screenW);
        p.bottom = mSp.getInt(k(pkg, "bottom"), Math.max(300, screenH - 40));
        p.clearDelayMs = mSp.getInt(k(pkg, "clear_delay_ms"), 900);
        p.maxHoldMs = mSp.getInt(k(pkg, "max_hold_ms"), 0);
        p.clearOnScroll = mSp.getBoolean(k(pkg, "clear_on_scroll"), true);
        p.penWidth = mSp.getFloat(k(pkg, "pen_width"), 1.2f);
        p.penType = mSp.getInt(k(pkg, "pen_type"), 0);
        p.rotateMode = mSp.getInt(k(pkg, "rotate_mode"), -1);
        return p;
    }

    public void saveProfile(AppProfile p) {
        Set<String> set = getWatchedPackages();
        if (p.enabled) {
            set.add(p.packageName);
        }
        mSp.edit()
                .putStringSet(KEY_WATCHED_SET, set)
                .putBoolean(k(p.packageName, "enabled"), p.enabled)
                .putInt(k(p.packageName, "left"), p.left)
                .putInt(k(p.packageName, "top"), p.top)
                .putInt(k(p.packageName, "right"), p.right)
                .putInt(k(p.packageName, "bottom"), p.bottom)
                .putInt(k(p.packageName, "clear_delay_ms"), p.clearDelayMs)
                .putInt(k(p.packageName, "max_hold_ms"), p.maxHoldMs)
                .putBoolean(k(p.packageName, "clear_on_scroll"), p.clearOnScroll)
                .putFloat(k(p.packageName, "pen_width"), p.penWidth)
                .putInt(k(p.packageName, "pen_type"), p.penType)
                .putInt(k(p.packageName, "rotate_mode"), p.rotateMode)
                .commit();
    }

    private static String k(String pkg, String field) {
        return "pkg." + pkg + "." + field;
    }
}
