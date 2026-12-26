package com.treels.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.File;
import java.io.IOException;

/** Bir gonderiyi (video/foto + efekt + hiz + sarki) bir kutunun icinde oynatir. */
class MediaBox {
    private MediaPlayer video, music;
    private FrameLayout box;
    private View view;
    private Surface surface;
    private Post post;

    void show(Context c, FrameLayout target, Post p) {
        stop();
        box = target;
        post = p;
        if (p.photo) {
            ImageView image = new ImageView(c);
            image.setImageBitmap(decode(p.media, 1600));
            view = image;
        } else {
            TextureView texture = new TextureView(c);
            texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { if (view == texture) start(s); }
                @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { }
                @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { return true; }
                @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
            });
            view = texture;
        }
        Effects.apply(view, p.filter);
        box.addView(view, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        if (!p.music.isEmpty()) music = audio(p.music);
    }

    static Bitmap decode(String path, int max) {
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(new File(path)), (decoder, info, src) -> {
                int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                decoder.setTargetSampleSize(Math.max(1, big / max));
            });
        } catch (IOException e) {
            return null;
        }
    }

    /** Sarkiyi dongude calar. Acilamazsa null. */
    static MediaPlayer audio(String path) {
        MediaPlayer m = new MediaPlayer();
        try {
            m.setDataSource(path);
            m.setLooping(true);
            m.setOnPreparedListener(MediaPlayer::start);
            m.prepareAsync();
            return m;
        } catch (IOException e) {
            m.release();
            return null;
        }
    }

    private void start(SurfaceTexture s) {
        release();
        surface = new Surface(s);
        video = new MediaPlayer();
        final View target = view;
        final FrameLayout holder = box;
        try {
            video.setDataSource(post.media);
            video.setSurface(surface);
            video.setLooping(true);
            if (!post.music.isEmpty()) video.setVolume(0, 0);
            video.setOnVideoSizeChangedListener((mp, w, h) -> {
                int bw = holder.getWidth(), bh = holder.getHeight();
                if (w == 0 || h == 0 || bw == 0) return;
                float scale = Math.min((float) bw / w, (float) bh / h);
                target.setLayoutParams(new FrameLayout.LayoutParams((int) (w * scale), (int) (h * scale), Gravity.CENTER));
            });
            video.setOnPreparedListener(mp -> { mp.start(); speed(post.speed); });
            video.prepareAsync();
        } catch (IOException e) {
            release();
        }
    }

    void effect(int filter) { if (view != null) Effects.apply(view, filter); }

    void speed(float value) {
        if (video == null) return;
        try { video.setPlaybackParams(video.getPlaybackParams().setSpeed(value)); }
        catch (IllegalStateException | IllegalArgumentException ignored) { }
    }

    void toggle() {
        for (MediaPlayer m : new MediaPlayer[]{video, music}) {
            if (m == null) continue;
            if (m.isPlaying()) m.pause(); else m.start();
        }
    }

    private void release() {
        if (video != null) { video.release(); video = null; }
        if (surface != null) { surface.release(); surface = null; }
    }

    void stop() {
        release();
        if (music != null) { music.release(); music = null; }
        if (box != null) box.removeAllViews();
        box = null;
        view = null;
    }
}
