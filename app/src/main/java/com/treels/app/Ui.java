package com.treels.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tema ve kucuk yardimcilar. */
class Ui {
    static final int BG = 0xFF0B0B10, CARD = 0xFF1A1A24, PINK = 0xFFFF2D55, PURPLE = 0xFF8A2BE2, GREY = 0xFF9A9AAA;

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable gradient(Context c) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, PURPLE});
        g.setCornerRadius(dp(c, 24));
        return g;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView button(Context c, String s, View.OnClickListener l) {
        TextView t = text(c, s, 16, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14));
        t.setBackground(gradient(c));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(c, 8), 0, dp(c, 8));
        t.setLayoutParams(lp);
        return t;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
        return l;
    }
}
