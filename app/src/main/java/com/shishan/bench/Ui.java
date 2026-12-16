package com.shishan.bench;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 界面小工具：颜色、圆角、文字。 */
public final class Ui {

    public static final int BG = 0xFF05070D;
    public static final int PANEL = 0xFF101827;
    public static final int PANEL_SOFT = 0xFF0B1220;
    public static final int STROKE = 0xFF22304C;
    public static final int TEXT = 0xFFE8EEF9;
    public static final int SUB = 0xFF8A9BB8;
    public static final int CYAN = 0xFF6EE7F9;
    public static final int VIOLET = 0xFF8B7CFF;
    public static final int GREEN = 0xFF3DDC97;
    public static final int RED = 0xFFFF6B7A;
    public static final int AMBER = 0xFFFFC466;

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable round(int fill, float radiusDp, float strokeDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(radiusDp);
        if (strokeDp > 0) {
            d.setStroke(Math.max(1, Math.round(strokeDp)), stroke);
        }
        return d;
    }

    public static GradientDrawable gradient(int[] colors, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors);
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(radiusDp);
        return d;
    }

    public static TextView tv(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        }
        return t;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout card(Context c, float radiusDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundDrawable(round(PANEL, radiusDp, 1f, STROKE));
        return l;
    }

    public static View spacer(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        return v;
    }

    public static View dot(Context c, int sizeDp, int color) {
        View v = new View(c);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        v.setBackgroundDrawable(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        v.setLayoutParams(lp);
        return v;
    }

    public static TextView chip(Context c, String s, int color) {
        TextView t = tv(c, s, 11, color, false);
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        t.setBackgroundDrawable(round((color & 0x00FFFFFF) | 0x1A000000, dp(c, 8), 1f, (color & 0x00FFFFFF) | 0x33000000));
        return t;
    }

    public static TextView button(Context c, String s, boolean primary) {
        TextView t = tv(c, s, 14, primary ? 0xFF06121C : TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        if (primary) {
            t.setBackgroundDrawable(gradient(new int[]{CYAN, VIOLET}, dp(c, 14)));
        } else {
            t.setBackgroundDrawable(round(0xFF121C2E, dp(c, 14), 1f, STROKE));
        }
        t.setClickable(true);
        return t;
    }

    public static void press(View v) {
        v.setOnTouchListener(new android.view.View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                }
                return false;
            }
        });
    }
}
