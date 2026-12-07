package io.github.zlkiki.aocrapiddraw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Interactive E-Ink overlay editor rendered directly over the target app
 * so users can drag edges or tap fine steppers around toolbars.
 */
public class RegionOverlayEditor {
    public interface Callback {
        void onFinished(boolean saved);
    }

    private final Context mCtx;
    private final WindowManager mWm;
    private final String mTargetPkg;
    private final Callback mCallback;
    private final int mScreenW;
    private final int mScreenH;

    private FrameLayout mRoot;
    private RegionCanvas mCanvas;
    private TextView mInfoText;
    private TextView mBtnStep;
    private Rect mRect;
    private int mStepPx = 20;

    public RegionOverlayEditor(Context ctx, String targetPkg, Callback cb) {
        mCtx = ctx.getApplicationContext();
        mWm = (WindowManager) mCtx.getSystemService(Context.WINDOW_SERVICE);
        mTargetPkg = (targetPkg == null || targetPkg.isEmpty())
                ? AppProfileStore.DEFAULT_TARGET_PKG : targetPkg;
        mCallback = cb;

        Point sz = new Point();
        mWm.getDefaultDisplay().getRealSize(sz);
        mScreenW = sz.x;
        mScreenH = sz.y;

        AppProfileStore store = new AppProfileStore(mCtx);
        AppProfileStore.AppProfile prof = store.getProfile(mTargetPkg, mScreenW, mScreenH);
        mRect = prof.toRect(mScreenW, mScreenH);
    }

    public void show() {
        if (mRoot != null) return;
        mRoot = new FrameLayout(mCtx);

        mCanvas = new RegionCanvas(mCtx);
        mRoot.addView(mCanvas, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout panel = new LinearLayout(mCtx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(UiStyle.box(mCtx, Color.parseColor("#FCFFFFFF"), UiStyle.INK_BLACK, 2, 14));
        int pad = UiStyle.dp(mCtx, 14);
        panel.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(mCtx);
        title.setText("필기 구역 설정 · " + shortPkg(mTargetPkg));
        title.setTextColor(UiStyle.INK_BLACK);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);

        mBtnStep = UiStyle.makeBadge(mCtx, "간격 " + mStepPx + "px", false);
        mBtnStep.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                mStepPx = (mStepPx == 10) ? 20 : (mStepPx == 20 ? 50 : 10);
                ((TextView) v).setText("간격 " + mStepPx + "px");
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tlp);
        panel.addView(UiStyle.makeRow(title, mBtnStep));

        TextView hint = new TextView(mCtx);
        hint.setText("테두리 손잡이를 직접 드래그하거나 버튼으로 툴바 아래를 맞추세요.\n투명한 안쪽 영역만 초저지연 필기가 작동합니다.");
        hint.setTextColor(UiStyle.INK_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setPadding(0, UiStyle.dp(mCtx, 4), 0, UiStyle.dp(mCtx, 6));
        panel.addView(hint);

        mInfoText = new TextView(mCtx);
        mInfoText.setTextColor(UiStyle.INK_BLACK);
        mInfoText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        mInfoText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        mInfoText.setBackground(UiStyle.box(mCtx, UiStyle.FILL_SOFT, UiStyle.LINE_LIGHT, 1, 8));
        mInfoText.setPadding(UiStyle.dp(mCtx, 10), UiStyle.dp(mCtx, 6), UiStyle.dp(mCtx, 10), UiStyle.dp(mCtx, 6));
        panel.addView(mInfoText);

        panel.addView(UiStyle.makeDivider(mCtx));

        panel.addView(UiStyle.makeRow(
                UiStyle.makeChip(mCtx, "상단 ▲", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, -mStepPx, 0, 0); }
                }),
                UiStyle.makeChip(mCtx, "상단 ▼", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, mStepPx, 0, 0); }
                }),
                UiStyle.makeChip(mCtx, "하단 ▲", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, 0, 0, -mStepPx); }
                }),
                UiStyle.makeChip(mCtx, "하단 ▼", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, 0, 0, mStepPx); }
                })
        ));

        panel.addView(UiStyle.makeRow(
                UiStyle.makeChip(mCtx, "좌 ◀", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(-mStepPx, 0, 0, 0); }
                }),
                UiStyle.makeChip(mCtx, "좌 ▶", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(mStepPx, 0, 0, 0); }
                }),
                UiStyle.makeChip(mCtx, "우 ◀", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, 0, -mStepPx, 0); }
                }),
                UiStyle.makeChip(mCtx, "우 ▶", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { adjust(0, 0, mStepPx, 0); }
                })
        ));

        LinearLayout actionRow = UiStyle.makeRow(
                UiStyle.makeChip(mCtx, "초기화", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        mRect.set(0, 220, mScreenW, Math.max(300, mScreenH - 40));
                        refreshRect();
                    }
                }),
                UiStyle.makeChip(mCtx, "취소", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { dismiss(false); }
                }),
                UiStyle.makeChip(mCtx, "저장 및 적용", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { saveAndClose(); }
                })
        );
        actionRow.setPadding(0, UiStyle.dp(mCtx, 4), 0, 0);
        panel.addView(actionRow);

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                Math.min(mScreenW - UiStyle.dp(mCtx, 48), UiStyle.dp(mCtx, 420)),
                FrameLayout.LayoutParams.WRAP_CONTENT);
        plp.gravity = Gravity.CENTER;
        mRoot.addView(panel, plp);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        mWm.addView(mRoot, lp);
        refreshRect();
    }

    private void adjust(int dl, int dt, int dr, int db) {
        mRect.left = clamp(mRect.left + dl, 0, mRect.right - 120);
        mRect.top = clamp(mRect.top + dt, 0, mRect.bottom - 120);
        mRect.right = clamp(mRect.right + dr, mRect.left + 120, mScreenW);
        mRect.bottom = clamp(mRect.bottom + db, mRect.top + 120, mScreenH);
        refreshRect();
    }

    private void refreshRect() {
        mInfoText.setText("영역: (" + mRect.left + ", " + mRect.top + ") ~ ("
                + mRect.right + ", " + mRect.bottom + ")  ["
                + mRect.width() + "×" + mRect.height() + "]");
        mCanvas.invalidate();
    }

    private void saveAndClose() {
        AppProfileStore store = new AppProfileStore(mCtx);
        AppProfileStore.AppProfile prof = store.getProfile(mTargetPkg, mScreenW, mScreenH);
        prof.enabled = true;
        prof.left = mRect.left;
        prof.top = mRect.top;
        prof.right = mRect.right;
        prof.bottom = mRect.bottom;
        store.saveProfile(prof);
        store.setLastTargetPackage(mTargetPkg);
        Toast.makeText(mCtx, "필기 구역 저장 완료", Toast.LENGTH_SHORT).show();
        dismiss(true);
    }

    public void dismiss(boolean saved) {
        if (mRoot != null) {
            try {
                mWm.removeView(mRoot);
            } catch (Throwable ignored) {
            }
            mRoot = null;
        }
        if (mCallback != null) {
            mCallback.onFinished(saved);
        }
    }

    private class RegionCanvas extends View {
        private final Paint mDimPaint = new Paint();
        private final Paint mBorderOuter = new Paint();
        private final Paint mBorderDash = new Paint();
        private final Paint mHandleFill = new Paint();
        private final Paint mHandleStroke = new Paint();
        private int mActiveEdge = 0;

        RegionCanvas(Context c) {
            super(c);
            mDimPaint.setColor(Color.parseColor("#58000000"));
            mBorderOuter.setStyle(Paint.Style.STROKE);
            mBorderOuter.setStrokeWidth(6f);
            mBorderOuter.setColor(Color.BLACK);
            mBorderDash.setStyle(Paint.Style.STROKE);
            mBorderDash.setStrokeWidth(2.5f);
            mBorderDash.setColor(Color.WHITE);
            mBorderDash.setPathEffect(new DashPathEffect(new float[]{14f, 10f}, 0f));
            mHandleFill.setColor(Color.WHITE);
            mHandleStroke.setStyle(Paint.Style.STROKE);
            mHandleStroke.setStrokeWidth(4f);
            mHandleStroke.setColor(Color.BLACK);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            c.drawRect(0, 0, w, mRect.top, mDimPaint);
            c.drawRect(0, mRect.bottom, w, h, mDimPaint);
            c.drawRect(0, mRect.top, mRect.left, mRect.bottom, mDimPaint);
            c.drawRect(mRect.right, mRect.top, w, mRect.bottom, mDimPaint);

            c.drawRect(mRect, mBorderOuter);
            c.drawRect(mRect, mBorderDash);

            int cx = (mRect.left + mRect.right) / 2;
            int cy = (mRect.top + mRect.bottom) / 2;
            drawPillHandle(c, cx - 56, mRect.top - 12, cx + 56, mRect.top + 12);
            drawPillHandle(c, cx - 56, mRect.bottom - 12, cx + 56, mRect.bottom + 12);
            drawPillHandle(c, mRect.left - 12, cy - 56, mRect.left + 12, cy + 56);
            drawPillHandle(c, mRect.right - 12, cy - 56, mRect.right + 12, cy + 56);
        }

        private void drawPillHandle(Canvas c, float l, float t, float r, float b) {
            c.drawRoundRect(l, t, r, b, 10f, 10f, mHandleFill);
            c.drawRoundRect(l, t, r, b, 10f, 10f, mHandleStroke);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int x = Math.round(ev.getRawX());
            int y = Math.round(ev.getRawY());
            int tol = 90;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mActiveEdge = 0;
                    int dT = Math.abs(y - mRect.top);
                    int dB = Math.abs(y - mRect.bottom);
                    int dL = Math.abs(x - mRect.left);
                    int dR = Math.abs(x - mRect.right);
                    int best = tol;
                    if (dT < best) { best = dT; mActiveEdge = 2; }
                    if (dB < best) { best = dB; mActiveEdge = 4; }
                    if (dL < best) { best = dL; mActiveEdge = 1; }
                    if (dR < best) { mActiveEdge = 3; }
                    return mActiveEdge != 0;
                case MotionEvent.ACTION_MOVE:
                    if (mActiveEdge == 1) mRect.left = clamp(x, 0, mRect.right - 120);
                    else if (mActiveEdge == 2) mRect.top = clamp(y, 0, mRect.bottom - 120);
                    else if (mActiveEdge == 3) mRect.right = clamp(x, mRect.left + 120, mScreenW);
                    else if (mActiveEdge == 4) mRect.bottom = clamp(y, mRect.top + 120, mScreenH);
                    if (mActiveEdge != 0) refreshRect();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mActiveEdge = 0;
                    return true;
            }
            return super.onTouchEvent(ev);
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(v, max));
    }

    private static String shortPkg(String pkg) {
        int i = pkg.lastIndexOf('.');
        return (i >= 0 && i + 1 < pkg.length()) ? pkg.substring(i + 1) : pkg;
    }
}
