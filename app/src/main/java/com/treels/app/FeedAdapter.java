package com.treels.app;

import android.graphics.Color;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

/** Dikey kaydirmali akis. Yalnizca ekrandaki sayfa oynatilir. */
class FeedAdapter extends RecyclerView.Adapter<FeedAdapter.Page> {
    static class Page extends RecyclerView.ViewHolder {
        final FrameLayout root, media;
        Post post;
        TextView like;
        Page(FrameLayout root, FrameLayout media) { super(root); this.root = root; this.media = media; }
    }

    private final MainActivity app;
    private final List<Post> posts;
    private final MediaBox box = new MediaBox();
    private Page playing;

    FeedAdapter(MainActivity app, List<Post> posts) { this.app = app; this.posts = posts; }

    @Override public int getItemCount() { return posts.size(); }

    @Override public Page onCreateViewHolder(ViewGroup parent, int type) {
        FrameLayout root = new FrameLayout(app);
        root.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
        FrameLayout media = new FrameLayout(app);
        root.addView(media, new FrameLayout.LayoutParams(-1, -1));
        Page page = new Page(root, media);
        // Tek dokunus: durdur/oynat. Cift dokunus: begen.
        GestureDetector gestures = new GestureDetector(app, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { if (playing == page) box.toggle(); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                page.post.liked = true;
                paintLike(page.like, page.post);
                app.persist();
                heart(page);
                return true;
            }
        });
        root.setOnTouchListener((v, e) -> gestures.onTouchEvent(e));
        return page;
    }

    private void heart(Page h) {
        TextView t = Ui.text(app, "♥", 90, Ui.PINK);
        h.root.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        t.animate().scaleX(1.6f).scaleY(1.6f).alpha(0).setDuration(600).withEndAction(() -> h.root.removeView(t));
    }

    @Override public void onBindViewHolder(Page h, int position) {
        if (playing == h) stop();
        h.post = posts.get(position);
        if (h.root.getChildCount() > 1) h.root.removeViews(1, h.root.getChildCount() - 1);

        LinearLayout side = new LinearLayout(app);
        side.setOrientation(LinearLayout.VERTICAL);
        h.like = action("");
        paintLike(h.like, h.post);
        h.like.setOnClickListener(v -> { h.post.liked = !h.post.liked; paintLike(h.like, h.post); app.persist(); });
        TextView comment = action("💬\n" + h.post.comments.size());
        comment.setOnClickListener(v -> app.showComments(h.post, () -> comment.setText("💬\n" + h.post.comments.size())));
        TextView save = action(h.post.saved ? "★\nKayıtlı" : "☆\nKaydet");
        save.setOnClickListener(v -> {
            h.post.saved = !h.post.saved;
            save.setText(h.post.saved ? "★\nKayıtlı" : "☆\nKaydet");
            app.persist();
        });
        side.addView(h.like);
        side.addView(comment);
        side.addView(save);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        sp.setMargins(0, 0, Ui.dp(app, 10), Ui.dp(app, 40));
        h.root.addView(side, sp);

        String text = "@" + app.userName() + "\n" + h.post.caption;
        if (!h.post.musicName.isEmpty()) text += "\n♫ " + h.post.musicName;
        TextView caption = Ui.text(app, text, 15, Color.WHITE);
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

    void play(Page h) {
        if (h == playing) return;
        stop();
        playing = h;
        box.show(app, h.media, h.post);
    }

    void stop() {
        box.stop();
        playing = null;
    }
}
