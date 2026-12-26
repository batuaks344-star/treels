package com.treels.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int PICK_VIDEO = 1;
    private static final String[] TABS = {"▶\nAkış", "♫\nMüzik", "＋\nEkle", "☺\nProfil"};

    private List<Post> posts;
    private FrameLayout content;
    private final TextView[] tabViews = new TextView[TABS.length];
    private FeedAdapter feed;
    private ViewPager2 pager;
    private int tab;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        posts = Post.load(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        TextView logo = Ui.text(this, "TReels", 26, Color.WHITE);
        logo.setTypeface(null, android.graphics.Typeface.BOLD);
        logo.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        logo.getPaint().setShader(new LinearGradient(0, 0, Ui.dp(this, 110), 0, Ui.PINK, Ui.PURPLE, Shader.TileMode.CLAMP));
        root.addView(logo);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, TABS[i], 13, Ui.GREY);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            t.setOnClickListener(v -> open(index));
            nav.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            tabViews[i] = t;
        }
        root.addView(nav);
        setContentView(root);
        open(0);
    }

    private void open(int index) {
        if (index == 2) { showAdd(); return; }
        if (feed != null) feed.stop();
        feed = null;
        tab = index;
        content.removeAllViews();
        for (int i = 0; i < tabViews.length; i++) tabViews[i].setTextColor(i == index ? Color.WHITE : Ui.GREY);
        if (index == 0) showFeed();
        else if (index == 1) showMusic();
        else showProfile();
    }

    private void showFeed() {
        if (posts.isEmpty()) {
            LinearLayout empty = Ui.column(this);
            empty.setGravity(Gravity.CENTER);
            TextView t = Ui.text(this, "Akış boş.\nİlk videonu ekle!", 20, Color.WHITE);
            t.setGravity(Gravity.CENTER);
            empty.addView(t);
            empty.addView(Ui.button(this, "＋ Ekle", v -> showAdd()));
            content.addView(empty);
            return;
        }
        pager = new ViewPager2(this);
        pager.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        feed = new FeedAdapter(this, posts);
        pager.setAdapter(feed);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) { playCurrent(); }
        });
        content.addView(pager);
        playCurrent();
    }

    private void playCurrent() {
        final ViewPager2 p = pager;
        final FeedAdapter f = feed;
        if (p == null || f == null) return;
        p.post(() -> {
            if (f != feed) return;
            RecyclerView list = (RecyclerView) p.getChildAt(0);
            RecyclerView.ViewHolder h = list.findViewHolderForAdapterPosition(p.getCurrentItem());
            if (h != null) f.play((FeedAdapter.Page) h);
        });
    }

    private void showMusic() {
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "Müzik ve video ara", 22, Color.WHITE));
        EditText query = new EditText(this);
        query.setHint("Şarkı, sanatçı, video...");
        query.setSingleLine();
        box.addView(query);
        box.addView(Ui.button(this, "YouTube", v -> search("https://www.youtube.com/results?search_query=", query)));
        box.addView(Ui.button(this, "YouTube Music", v -> search("https://music.youtube.com/search?q=", query)));
        box.addView(Ui.button(this, "Spotify", v -> search("https://open.spotify.com/search/", query)));
        content.addView(box);
    }

    private void search(String base, EditText query) {
        String q = query.getText().toString().trim();
        if (q.isEmpty()) { toast("Önce bir şey yaz"); return; }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(base + Uri.encode(q))));
        } catch (android.content.ActivityNotFoundException e) {
            toast("Açacak uygulama bulunamadı");
        }
    }

    private void showProfile() {
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "@" + userName(), 26, Color.WHITE));
        int likes = 0;
        for (Post p : posts) if (p.liked) likes++;
        box.addView(Ui.text(this, posts.size() + " gönderi · " + likes + " beğeni", 15, Ui.GREY));
        box.addView(Ui.button(this, "Adını değiştir", v -> ask("Kullanıcı adı", userName(), name -> {
            if (!name.isEmpty()) getSharedPreferences("treels", 0).edit().putString("name", name).apply();
            open(3);
        })));
        for (Post post : posts) {
            String title = (post.youtube.isEmpty() ? "🎬 " : "▶ YouTube ") + post.caption;
            TextView row = Ui.text(this, title + "\nSilmek için basılı tut", 15, Color.WHITE);
            row.setBackgroundColor(Ui.CARD);
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            row.setOnLongClickListener(v -> { confirmDelete(post); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(this, 8);
            box.addView(row, lp);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    private void confirmDelete(Post post) {
        new AlertDialog.Builder(this).setMessage("Bu gönderi silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> {
                    if (!post.video.isEmpty()) new File(post.video).delete();
                    posts.remove(post);
                    persist();
                    open(3);
                })
                .setNegativeButton("Vazgeç", null).show();
    }

    private void showAdd() {
        String[] choices = {"Telefondan video", "YouTube linki"};
        new AlertDialog.Builder(this).setTitle("Ne ekleyeceksin?").setItems(choices, (d, which) -> {
            if (which == 0) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*");
                startActivityForResult(i, PICK_VIDEO);
            } else {
                ask("YouTube linkini yapıştır", "", link -> {
                    Matcher m = Pattern.compile("(?:youtu\\.be/|v=|shorts/|embed/|live/)([A-Za-z0-9_-]{11})").matcher(link);
                    if (!m.find()) { toast("Bu bir YouTube linki değil"); return; }
                    Post p = new Post();
                    p.youtube = m.group(1);
                    publish(p);
                });
            }
        }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_VIDEO || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        toast("Video hazırlanıyor...");
        new Thread(() -> {
            File file = new File(getFilesDir(), "video_" + System.currentTimeMillis() + ".mp4");
            try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                runOnUiThread(() -> {
                    Post p = new Post();
                    p.video = file.getAbsolutePath();
                    publish(p);
                });
            } catch (IOException | SecurityException e) {
                file.delete();
                runOnUiThread(() -> toast("Video alınamadı"));
            }
        }).start();
    }

    private void publish(Post p) {
        // Once kaydet; aciklama penceresi kapatilsa bile gonderi kaybolmasin.
        posts.add(0, p);
        persist();
        open(0);
        ask("Açıklama yaz", "", text -> { p.caption = text; persist(); open(0); });
    }

    void showComments(Post post, Runnable changed) {
        String all = post.comments.isEmpty() ? "Henüz yorum yok." : "• " + String.join("\n• ", post.comments);
        new AlertDialog.Builder(this).setTitle("Yorumlar").setMessage(all)
                .setPositiveButton("Yorum yaz", (d, w) -> ask("Yorumun", "", text -> {
                    if (text.isEmpty()) return;
                    post.comments.add(text);
                    persist();
                    changed.run();
                }))
                .setNegativeButton("Kapat", null).show();
    }

    void share(Post post) {
        if (post.youtube.isEmpty()) { toast("Telefondaki videoyu paylaşma, sunucu eklenince gelecek"); return; }
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "https://youtu.be/" + post.youtube);
        startActivity(Intent.createChooser(i, "Paylaş"));
    }

    private interface Answer { void got(String text); }

    private void ask(String title, String current, Answer answer) {
        EditText input = new EditText(this);
        input.setText(current);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("Tamam", (d, w) -> answer.got(input.getText().toString().trim()))
                .setNegativeButton("Vazgeç", null).show();
    }

    String userName() { return getSharedPreferences("treels", 0).getString("name", "treelsci"); }

    void persist() { Post.save(this, posts); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onPause() {
        super.onPause();
        if (feed != null) feed.stop();
    }

    @Override protected void onResume() {
        super.onResume();
        if (tab == 0) playCurrent();
    }
}
