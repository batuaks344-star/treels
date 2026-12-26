package com.treels.app;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.view.TextureView;
import android.view.View;
import android.widget.ImageView;

/** Renk efektleri. Dosya degismez, gosterirken uygulanir. */
class Effects {
    static final String[] NAMES = {"Normal", "Siyah Beyaz", "Sepya", "Canlı", "Sıcak", "Soğuk", "Negatif", "Neon"};

    static ColorMatrixColorFilter filter(int i) {
        ColorMatrix m = new ColorMatrix();
        switch (i) {
            case 1: m.setSaturation(0); break;
            case 2: {
                m.setSaturation(0);
                ColorMatrix tone = new ColorMatrix();
                tone.setScale(1.1f, 0.95f, 0.75f, 1);
                m.postConcat(tone);
                break;
            }
            case 3: m.setSaturation(1.8f); break;
            case 4: m.setScale(1.15f, 1.02f, 0.85f, 1); break;
            case 5: m.setScale(0.85f, 1f, 1.2f, 1); break;
            case 6: m.set(new float[]{-1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0}); break;
            case 7: m.set(new float[]{1.6f,0,0.3f,0,-30, 0,1.1f,0,0,-20, 0.3f,0,1.7f,0,-20, 0,0,0,1,0}); break;
            default: return null;
        }
        return new ColorMatrixColorFilter(m);
    }

    static void apply(View v, int i) {
        if (v instanceof ImageView) { ((ImageView) v).setColorFilter(filter(i)); return; }
        Paint paint = new Paint();
        paint.setColorFilter(filter(i));
        ((TextureView) v).setLayerPaint(paint);
    }
}
