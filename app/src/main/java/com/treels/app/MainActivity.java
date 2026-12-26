package com.treels.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import java.util.Locale;
import android.graphics.drawable.GradientDrawable;
import android.view.animation.OvershootInterpolator;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

public class MainActivity extends Activity {
    private static final int VIDEO = 1, PHOTO = 2, RECORD = 3, SNAP = 4, SONG = 5, NOTE_SONG = 6;
    private static final int[] TABS = {R.drawable.ic_home, R.drawable.ic_add, R.drawable.ic_person};
    private static final long DAY = 24 * 60 * 60 * 1000L;

    private List<Post> posts;
    private FrameLayout content;
    private final ImageView[] tabViews = new ImageView[TABS.length];
    private boolean splashing;
    private FeedAdapter feed;
    private ViewPager2 pager;
    private int tab;
    private Post draft;              // duzenlenen, henuz paylasilmamis gonderi
    private final MediaBox preview = new MediaBox();
    private FrameLayout previewBox;
    private TextView songButton;
    private EditText captionInput;
    private MediaPlayer noteMusic;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        posts = Post.load(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        TextView logo = Ui.text(this, "TReels", 26, Color.WHITE);
        logo.setTypeface(null, Typeface.BOLD);
        logo.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        logo.getPaint().setShader(new LinearGradient(0, 0, Ui.dp(this, 110), 0, Ui.PINK, Ui.PURPLE, Shader.TileMode.CLAMP));
        root.addView(logo);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            ImageView icon = new ImageView(this);
            icon.setImageResource(TABS[i]);
            icon.setScaleType(ImageView.ScaleType.CENTER);
            FrameLayout cell = new FrameLayout(this);
            if (i == 1) { // ortadaki renkli ekle dugmesi
                icon.setBackground(Ui.gradient(this));
                cell.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 38), Gravity.CENTER));
            } else {
                cell.addView(icon, new FrameLayout.LayoutParams(-1, -1));
            }
            View.OnClickListener tap = v -> { if (index == 1) showAdd(); else open(index); };
            cell.setOnClickListener(tap);
            icon.setOnClickListener(tap);
            nav.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1));
            tabViews[i] = icon;
        }
        root.addView(nav);

        FrameLayout screen = new FrameLayout(this);
        screen.addView(root);
        setContentView(screen);
        splashing = state == null;
        open(0);
        if (splashing) splash(screen);
    }

    /** Acilis animasyonu ve sesi. */
    private void splash(FrameLayout screen) {
        LinearLayout cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setBackgroundColor(Ui.BG);
        cover.setClickable(true);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        cover.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 140), Ui.dp(this, 140)));
        TextView name = Ui.text(this, "TReels", 40, Color.WHITE);
        name.setTypeface(null, Typeface.BOLD);
        name.setGravity(Gravity.CENTER);
        cover.addView(name);
        screen.addView(cover);

        logo.setScaleX(0);
        logo.setScaleY(0);
        logo.setRotation(-90);
        logo.animate().scaleX(1).scaleY(1).rotation(0).setDuration(800).setInterpolator(new OvershootInterpolator());
        name.setAlpha(0);
        name.setTranslationY(Ui.dp(this, 40));
        name.animate().alpha(1).translationY(0).setStartDelay(500).setDuration(600);

        MediaPlayer jingle = MediaPlayer.create(this, R.raw.acilis);
        if (jingle != null) {
            jingle.setOnCompletionListener(MediaPlayer::release);
            jingle.start();
        }
        cover.postDelayed(() -> cover.animate().alpha(0).setDuration(350).withEndAction(() -> {
            screen.removeView(cover);
            splashing = false;
            if (tab == 0 && draft == null) playCurrent();
        }), 1700);
    }

    private void stopAll() {
        if (feed != null) feed.stop();
        preview.stop();
        stopNote();
    }

    private void open(int index) {
        stopAll();
        feed = null;
        if (draft != null) discardDraft();
        tab = index;
        content.removeAllViews();
        for (int i = 0; i < tabViews.length; i++) if (i != 1) tabViews[i].setColorFilter(i == index ? Color.WHITE : 0xFF666677);
        if (index == 0) showFeed(); else showProfile();
    }

    private void showFeed() {
        if (posts.isEmpty()) {
            LinearLayout empty = Ui.column(this);
            empty.setGravity(Gravity.CENTER);
            TextView t = Ui.text(this, "Akış boş.\nİlk paylaşımını yap!", 20, Color.WHITE);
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
        if (p == null || f == null || splashing) return;
        p.post(() -> {
            if (f != feed) return;
            RecyclerView list = (RecyclerView) p.getChildAt(0);
            RecyclerView.ViewHolder h = list.findViewHolderForAdapterPosition(p.getCurrentItem());
            if (h != null) f.play((FeedAdapter.Page) h);
        });
    }

    // ---- Ekleme ve duzenleme ----

    private void showAdd() {
        String[] choices = {"🎥 Video çek", "📷 Fotoğraf çek", "🎬 Galeriden video", "🖼 Galeriden fotoğraf"};
        new AlertDialog.Builder(this).setTitle("Ne paylaşacaksın?").setItems(choices, (d, which) -> {
            if (which == 0) launch(new Intent(MediaStore.ACTION_VIDEO_CAPTURE), RECORD);
            else if (which == 1) {
                Uri target = FileProvider.getUriForFile(this, "com.treels.app.files", cameraFile());
                Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, target)
                        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri("foto", target));
                launch(i, SNAP);
            } else pick(which == 2 ? "video/*" : "image/*", which == 2 ? VIDEO : PHOTO);
        }).show();
    }

    private File cameraFile() { return new File(getCacheDir(), "camera.jpg"); }

    private void pick(String type, int request) {
        launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type), request);
    }

    private void launch(Intent i, int request) {
        try { startActivityForResult(i, request); }
        catch (ActivityNotFoundException e) { toast("Bunu açacak uygulama bulunamadı"); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK) return;
        Uri uri = request == SNAP ? Uri.fromFile(cameraFile()) : data == null ? null : data.getData();
        if (uri == null) return;
        String name = request == SONG || request == NOTE_SONG ? fileName(uri) : "";
        toast("Hazırlanıyor...");
        new Thread(() -> {
            File file = new File(getFilesDir(), "m_" + System.currentTimeMillis());
            try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            } catch (IOException | SecurityException e) {
                file.delete();
                runOnUiThread(() -> toast("Dosya alınamadı"));
                return;
            }
            runOnUiThread(() -> imported(request, file.getAbsolutePath(), name));
        }).start();
    }

    private String fileName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0).replaceAll("\\.[A-Za-z0-9]{2,4}$", "");
        } catch (RuntimeException ignored) { }
        return "Şarkı";
    }

    private void imported(int request, String path, String name) {
        if (request == NOTE_SONG) {
            deleteNoteSong();
            prefs().edit().putString("noteMusic", path).putString("noteMusicName", name).apply();
            open(2);
        } else if (request == SONG) {
            if (draft == null) { new File(path).delete(); return; }
            if (!draft.music.isEmpty()) new File(draft.music).delete();
            draft.music = path;
            draft.musicName = name;
            songButton.setText("♫ " + name);
            preview.show(this, previewBox, draft);
        } else {
            if (draft != null) discardDraft();
            Post p = new Post();
            p.media = path;
            p.photo = request == PHOTO || request == SNAP;
            showEditor(p);
        }
    }

    private void discardDraft() {
        new File(draft.media).delete();
        if (!draft.music.isEmpty()) new File(draft.music).delete();
        draft = null;
    }

    private void showEditor(Post p) {
        stopAll();
        feed = null;
        draft = p;
        content.removeAllViews();
        LinearLayout box = Ui.column(this);
        previewBox = new FrameLayout(this);
        box.addView(previewBox, new LinearLayout.LayoutParams(-1, 0, 1));

        String[] names = Effects.NAMES;
        box.addView(chips(names, p.filter, i -> { draft.filter = i; preview.effect(i); }));
        if (!p.photo) {
            float[] speeds = {0.5f, 1f, 1.5f, 2f};
            box.addView(chips(new String[]{"0.5x", "1x", "1.5x", "2x"}, 1, i -> { draft.speed = speeds[i]; preview.speed(speeds[i]); }));
        }
        songButton = Ui.button(this, "♫ Şarkı ekle", v -> pick("audio/*", SONG));
        box.addView(songButton);
        captionInput = new EditText(this);
        captionInput.setHint("Açıklama yaz...");
        box.addView(captionInput);
        box.addView(Ui.button(this, "Paylaş", v -> {
            draft.caption = captionInput.getText().toString().trim();
            posts.add(0, draft);
            draft = null;
            persist();
            open(0);
        }));
        box.addView(Ui.button(this, "Vazgeç", v -> open(0)));
        content.addView(box);
        preview.show(this, previewBox, p);
    }

    private interface Choice { void chose(int index); }

    private HorizontalScrollView chips(String[] names, int selected, Choice choice) {
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, names[i], 14, Color.WHITE);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            t.setBackgroundColor(i == selected ? Ui.PINK : Ui.CARD);
            t.setOnClickListener(v -> {
                for (int j = 0; j < row.getChildCount(); j++) row.getChildAt(j).setBackgroundColor(j == index ? Ui.PINK : Ui.CARD);
                choice.chose(index);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
            row.addView(t, lp);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.addView(row);
        return scroll;
    }

    // ---- Profil ve notlar ----

    private SharedPreferences prefs() { return getSharedPreferences("treels", 0); }

    private void deleteNoteSong() {
        String old = prefs().getString("noteMusic", "");
        if (!old.isEmpty()) new File(old).delete();
        prefs().edit().remove("noteMusic").remove("noteMusicName").apply();
    }

    private void stopNote() {
        if (noteMusic != null) { noteMusic.release(); noteMusic = null; }
    }

    private void showProfile() {
        // Notlar 24 saat sonra silinir.
        long made = prefs().getLong("noteTime", 0);
        if (made > 0 && System.currentTimeMillis() - made > DAY) {
            deleteNoteSong();
            prefs().edit().remove("note").remove("noteTime").apply();
        }
        LinearLayout box = Ui.column(this);
        String note = prefs().getString("note", "");
        String song = prefs().getString("noteMusicName", "");
        if (!note.isEmpty() || !song.isEmpty()) {
            String text = "💭 " + note + (song.isEmpty() ? "" : "\n♫ " + song + "  (dinlemek için dokun)");
            TextView bubble = Ui.button(this, text, v -> {
                if (noteMusic != null) { stopNote(); return; }
                String path = prefs().getString("noteMusic", "");
                if (!path.isEmpty()) noteMusic = MediaBox.audio(path);
            });
            box.addView(bubble);
        }
        int likes = 0, comments = 0;
        for (Post p : posts) {
            if (p.liked) likes++;
            comments += p.comments.size();
        }
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar = Ui.text(this, userName().substring(0, 1).toUpperCase(new Locale("tr")), 34, Color.WHITE);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable circle = Ui.gradient(this);
        circle.setShape(GradientDrawable.OVAL);
        avatar.setBackground(circle);
        header.addView(avatar, new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84)));
        String[] stats = {posts.size() + "\ngönderi", likes + "\nbeğeni", comments + "\nyorum"};
        for (String stat : stats) {
            TextView t = Ui.text(this, stat, 15, Color.WHITE);
            t.setGravity(Gravity.CENTER);
            header.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(header);
        TextView handle = Ui.text(this, "@" + userName(), 18, Color.WHITE);
        handle.setTypeface(null, Typeface.BOLD);
        handle.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        box.addView(handle);

        LinearLayout actions = new LinearLayout(this);
        actions.addView(small("💭 Not", v -> ask("Notun", prefs().getString("note", ""), text -> {
            prefs().edit().putString("note", text).putLong("noteTime", System.currentTimeMillis()).apply();
            open(2);
        })));
        actions.addView(small("♫ Şarkı", v -> {
            prefs().edit().putLong("noteTime", System.currentTimeMillis()).apply();
            pick("audio/*", NOTE_SONG);
        }));
        actions.addView(small("✎ Adın", v -> ask("Kullanıcı adı", userName(), name -> {
            if (!name.isEmpty()) prefs().edit().putString("name", name).apply();
            open(2);
        })));
        box.addView(actions);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        int size = (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40)) / 3;
        for (Post post : posts) {
            ImageView cell = new ImageView(this);
            cell.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cell.setBackgroundColor(Ui.CARD);
            cell.setImageBitmap(thumbnail(post));
            cell.setColorFilter(Effects.filter(post.filter));
            cell.setOnClickListener(v -> {
                int index = posts.indexOf(post);
                open(0);
                pager.setCurrentItem(index, false);
                playCurrent();
            });
            cell.setOnLongClickListener(v -> { confirmDelete(post); return true; });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size - Ui.dp(this, 2);
            lp.height = size;
            lp.setMargins(0, 0, Ui.dp(this, 2), Ui.dp(this, 2));
            grid.addView(cell, lp);
        }
        box.addView(grid);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    private TextView small(String label, View.OnClickListener tap) {
        TextView t = Ui.text(this, label, 14, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Ui.CARD);
        shape.setCornerRadius(Ui.dp(this, 10));
        t.setBackground(shape);
        t.setOnClickListener(tap);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 4), Ui.dp(this, 3), Ui.dp(this, 12));
        t.setLayoutParams(lp);
        return t;
    }

    private Bitmap thumbnail(Post p) {
        if (p.photo) return MediaBox.decode(p.media, 400);
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(p.media);
            return r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 400, 400);
        } catch (RuntimeException e) {
            return null;
        } finally {
            try { r.release(); } catch (Exception ignored) { }
        }
    }

    private void confirmDelete(Post post) {
        new AlertDialog.Builder(this).setMessage("Bu gönderi silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> {
                    new File(post.media).delete();
                    if (!post.music.isEmpty()) new File(post.music).delete();
                    posts.remove(post);
                    persist();
                    open(2);
                })
                .setNegativeButton("Vazgeç", null).show();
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

    private interface Answer { void got(String text); }

    private void ask(String title, String current, Answer answer) {
        EditText input = new EditText(this);
        input.setText(current);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("Tamam", (d, w) -> answer.got(input.getText().toString().trim()))
                .setNegativeButton("Vazgeç", null).show();
    }

    String userName() { return prefs().getString("name", "treelsci"); }

    void persist() { Post.save(this, posts); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onPause() {
        super.onPause();
        if (feed != null) feed.stop();
        preview.stop();
        stopNote();
    }

    @Override protected void onResume() {
        super.onResume();
        if (draft != null) preview.show(this, previewBox, draft);
        else if (tab == 0) playCurrent();
    }
}
