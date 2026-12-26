package com.treels.app;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.io.IOException;
import java.util.List;

/** Dikey kaydirmali akis. Yalnizca ekrandaki sayfa oynatilir. */
class FeedAdapter extends RecyclerView.Adapter<FeedAdapter.Page> {
    static class Page extends RecyclerView.ViewHolder {
        final FrameLayout root, media;
        Post post;
        Page(FrameLayout root, FrameLayout media) { super(root); this.root = root; this.media = media; }
    }

    private final MainActivity app;
    private final List<Post> posts;
    private MediaPlayer player;
    private WebView web;
    private Page playing;

    FeedAdapter(MainActivity app, List<Post> posts) { this.app = app; this.posts = posts; }

    @Override public int getItemCount() { return posts.size(); }

    @Override public Page onCreateViewHolder(ViewGroup parent, int type) {
        FrameLayout root = new FrameLayout(app);
        root.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
        FrameLayout media = new FrameLayout(app);
        root.addView(media, new FrameLayout.LayoutParams(-1, -1));
        return new Page(root, media);
    }

    @Override public void onBindViewHolder(Page h, int position) {
        if (playing == h) stop();
        h.post = posts.get(position);
        h.media.removeAllViews();
        if (h.root.getChildCount() > 1) h.root.removeViews(1, h.root.getChildCount() - 1);

        LinearLayout side = new LinearLayout(app);
        side.setOrientation(LinearLayout.VERTICAL);
        TextView like = action("");
        paintLike(like, h.post);
        like.setOnClickListener(v -> { h.post.liked = !h.post.liked; paintLike(like, h.post); app.persist(); });
        TextView comment = action("💬\n" + h.post.comments.size());
        comment.setOnClickListener(v -> app.showComments(h.post, () -> comment.setText("💬\n" + h.post.comments.size())));
        TextView share = action("↗\nPaylaş");
        share.setOnClickListener(v -> app.share(h.post));
        side.addView(like);
        side.addView(comment);
        side.addView(share);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        sp.setMargins(0, 0, Ui.dp(app, 10), Ui.dp(app, 40));
        h.root.addView(side, sp);

        TextView caption = Ui.text(app, "@" + app.userName() + "\n" + h.post.caption, 15, Color.WHITE);
        caption.setShadowLayer(6, 0, 1, Color.BLACK);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        cp.setMargins(Ui.dp(app, 16), 0, Ui.dp(app, 90), Ui.dp(app, 24));
        h.root.addView(caption, cp);
    }

    private TextView action(String s) {
        TextView t = Ui.text(app, s, 22, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(6, 0, 1, Color.BLACK);
        t.setPadding(Ui.dp(app, 8), Ui.dp(app, 10), Ui.dp(app, 8), Ui.dp(app, 10));
        return t;
    }

    private void paintLike(TextView t, Post p) {
        t.setText(p.liked ? "♥\n1" : "♡\n0");
        t.setTextColor(p.liked ? Ui.PINK : Color.WHITE);
    }

    @SuppressLint("SetJavaScriptEnabled")
    void play(Page h) {
        if (h == playing) return;
        stop();
        playing = h;
        if (!h.post.youtube.isEmpty()) {
            // Resmi YouTube oynaticisi. Kutunun disindan kaydirilabilir.
            web = new WebView(app);
            web.setBackgroundColor(Color.BLACK);
            web.getSettings().setJavaScriptEnabled(true);
            web.getSettings().setDomStorageEnabled(true);
            String html = "<body style='margin:0;background:#000'><iframe width='100%' height='100%' frameborder='0' "
                    + "referrerpolicy='strict-origin-when-cross-origin' allow='autoplay; encrypted-media' "
                    + "src='https://www.youtube.com/embed/" + h.post.youtube + "?playsinline=1'></iframe></body>";
            web.loadDataWithBaseURL("https://com.treels.app", html, "text/html", "utf-8", null);
            int width = app.getResources().getDisplayMetrics().widthPixels;
            h.media.addView(web, new FrameLayout.LayoutParams(-1, width * 9 / 16, Gravity.CENTER));
            return;
        }
        TextureView view = new TextureView(app);
        view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int ht) { start(h, view, new Surface(s)); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int ht) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
        });
        view.setOnClickListener(v -> {
            if (player == null) return;
            if (player.isPlaying()) player.pause(); else player.start();
        });
        h.media.addView(view, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    }

    private void start(Page h, TextureView view, Surface surface) {
        if (h != playing) return;
        if (player != null) player.release();
        player = new MediaPlayer();
        try {
            player.setDataSource(h.post.video);
            player.setSurface(surface);
            player.setLooping(true);
            player.setOnVideoSizeChangedListener((mp, w, ht) -> {
                int boxW = h.media.getWidth(), boxH = h.media.getHeight();
                if (w == 0 || ht == 0 || boxW == 0) return;
                float scale = Math.min((float) boxW / w, (float) boxH / ht);
                view.setLayoutParams(new FrameLayout.LayoutParams((int) (w * scale), (int) (ht * scale), Gravity.CENTER));
            });
            player.setOnPreparedListener(MediaPlayer::start);
            player.prepareAsync();
        } catch (IOException e) {
            app.toast("Video açılamadı");
        }
    }

    void stop() {
        if (player != null) { player.release(); player = null; }
        if (web != null) { ((ViewGroup) web.getParent()).removeView(web); web.destroy(); web = null; }
        if (playing != null) { playing.media.removeAllViews(); playing = null; }
    }
}
