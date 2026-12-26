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
    static final String[] THEMES = {"Koyu", "Açık", "Aurora ✨", "Gün Batımı ✨"};
    static int BG = 0xFF0B0B10, CARD = 0xFF1A1A24, FG = 0xFFFFFFFF, GREY = 0xFF9A9AAA;
    static int PINK = 0xFFFF2D55, PURPLE = 0xFF8A2BE2;
    /** Hareketli temalarda arka planin gezindigi renkler. */
    static int[] moving;

    static void theme(int i) {
        boolean light = i == 1;
        BG = light ? 0xFFF6F5FA : 0xFF0B0B10;
        CARD = light ? 0xFFFFFFFF : i >= 2 ? 0x33FFFFFF : 0xFF1A1A24;
        FG = light ? 0xFF14141C : 0xFFFFFFFF;
        GREY = light ? 0xFF6C6C7A : i >= 2 ? 0xFFC9C9D8 : 0xFF9A9AAA;
        moving = i == 2 ? new int[]{0xFF06141F, 0xFF0B3B3C, 0xFF24134A}
                : i == 3 ? new int[]{0xFF2A0E2E, 0xFF5A1E2C, 0xFF1B1440} : null;
    }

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
