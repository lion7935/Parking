package com.example.parking;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** 파스텔 색과 둥근 카드 */
final class Ui {
    static final int BG = 0xFFDDF1FF, CARD = 0xFFFFFFFF, INK = 0xFF33304F, SOFT = 0xFF6B688A;
    static final int CORAL = 0xFFE8604C, YELLOW = 0xFFFFE08A, MINT = 0xFFBFEBDD, PINK = 0xFFFFD3D9, LILAC = 0xFFE4DDFF;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, r));
        return g;
    }

    static LinearLayout box(Context c, int orientation) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(orientation);
        l.setBaselineAligned(false);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = box(c, LinearLayout.VERTICAL);
        l.setBackground(round(c, CARD, 28));
        int p = dp(c, 18);
        l.setPadding(p, p, p, p);
        return l;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView button(Context c, String s, int color, int ink, Runnable r) {
        TextView t = text(c, s, 16, ink, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 56));
        t.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000), round(c, color, 22), null));
        t.setOnClickListener(v -> r.run());
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName(Button.class.getName());
            }
        });
        return t;
    }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, float weight, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.topMargin = dp(c, top);
        return p;
    }
}
