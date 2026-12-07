package io.github.zlkiki.aocrapiddraw;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * High-contrast paper-like UI components tailored for monochrome E-Ink panels.
 */
public final class UiStyle {
    public static final int INK_BLACK = Color.parseColor("#111111");
    public static final int INK_DARK = Color.parseColor("#333333");
    public static final int INK_MUTED = Color.parseColor("#555555");
    public static final int LINE_LIGHT = Color.parseColor("#BBBBBB");
    public static final int FILL_SOFT = Color.parseColor("#F4F4F4");
    public static final int FILL_ACTIVE_CARD = Color.parseColor("#EBEBEB");

    private UiStyle() {}

    public static int dp(Context c, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable box(Context c, int fillColor, int strokeColor,
                                       int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(c, strokeDp), strokeColor);
        }
        return d;
    }

    public static LinearLayout makeCard(Context c, boolean highlighted) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(c,
                highlighted ? FILL_ACTIVE_CARD : Color.WHITE,
                highlighted ? INK_BLACK : LINE_LIGHT,
                highlighted ? 2 : 1,
                12));
        int p = dp(c, 14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 6), 0, dp(c, 6));
        card.setLayoutParams(lp);
        return card;
    }

    public static TextView makeSectionHeader(Context c, String title) {
        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextColor(INK_BLACK);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setPadding(dp(c, 2), dp(c, 14), 0, dp(c, 4));
        return tv;
    }

    public static TextView makeLabel(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(INK_DARK);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(0, dp(c, 8), 0, dp(c, 4));
        return tv;
    }

    public static TextView makeBadge(Context c, String text, boolean filled) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(filled ? Color.WHITE : INK_BLACK);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(box(c, filled ? INK_BLACK : FILL_SOFT, INK_BLACK, 1, 20));
        tv.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        return tv;
    }

    public static Button makeChip(Context c, String label, boolean selected, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        b.setTextColor(selected ? Color.WHITE : INK_BLACK);
        b.setBackground(box(c,
                selected ? INK_BLACK : Color.WHITE,
                selected ? INK_BLACK : INK_DARK,
                1, 8));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(c, 6), dp(c, 9), dp(c, 6), dp(c, 9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    public static Button makePrimaryBtn(Context c, String label, boolean solid, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(solid ? Color.WHITE : INK_BLACK);
        b.setBackground(box(c,
                solid ? INK_BLACK : Color.WHITE,
                INK_BLACK, 2, 10));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 5), 0, dp(c, 5));
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    public static LinearLayout makeRow(View... views) {
        LinearLayout row = new LinearLayout(views[0].getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (View v : views) row.addView(v);
        return row;
    }

    public static View makeDivider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE_LIGHT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1));
        lp.setMargins(0, dp(c, 8), 0, dp(c, 8));
        v.setLayoutParams(lp);
        return v;
    }
}
