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
import java.util.ArrayList;
import android.text.util.Linkify;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.text.Editable;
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
    private static final int VIDEO = 1, PHOTO = 2, RECORD = 3, SNAP = 4, SONG = 5, NOTE_SONG = 6, AVATAR = 7;
    private static final int HOME = 0, EXPLORE = 1, ADD = 2, REELS = 3, PROFILE = 4;
    private static final int[] TABS = {R.drawable.ic_home, R.drawable.ic_search, R.drawable.ic_add,
            R.drawable.ic_reels, R.drawable.ic_person};
    private static final long DAY = 24 * 60 * 60 * 1000L;

    private List<Post> posts;
    private FrameLayout content;
    private final ImageView[] tabViews = new ImageView[TABS.length];
    private boolean splashing, editing;
    private ImageView editAvatar;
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
        removeOldStories();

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
            if (i == ADD) { // ortadaki renkli ekle dugmesi
                icon.setBackground(Ui.gradient(this));
                cell.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 38), Gravity.CENTER));
            } else {
                cell.addView(icon, new FrameLayout.LayoutParams(-1, -1));
            }
            View.OnClickListener tap = v -> { if (index == ADD) showAdd(); else open(index); };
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
            if (tab == REELS && draft == null) playCurrent();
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
        for (int i = 0; i < tabViews.length; i++) if (i != ADD) tabViews[i].setColorFilter(i == index ? Color.WHITE : 0xFF666677);
        editing = false;
        if (index == HOME) showHome();
        else if (index == EXPLORE) showExplore();
        else if (index == REELS) showFeed();
        else showProfile();
    }

    private void showFeed() {
        List<Post> shown = published();
        if (shown.isEmpty()) {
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
        feed = new FeedAdapter(this, shown);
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

    private List<Post> published() {
        List<Post> out = new ArrayList<>();
        for (Post p : posts) if (!p.story) out.add(p);
        return out;
    }

    private void removeOldStories() {
        for (Post p : new ArrayList<>(posts)) {
            if (p.story && System.currentTimeMillis() - p.time > DAY) remove(p);
        }
    }

    private void remove(Post p) {
        new File(p.media).delete();
        if (!p.music.isEmpty()) new File(p.music).delete();
        posts.remove(p);
        persist();
    }

    // ---- Ana sayfa ve hikayeler ----

    private void showHome() {
        removeOldStories();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout stories = new LinearLayout(this);
        stories.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 10));
        stories.addView(storyBubble("Hikayen +", avatar(68), v -> showAdd()));
        for (Post p : posts) {
            if (!p.story) continue;
            ImageView thumb = image(p);
            thumb.setClipToOutline(true);
            thumb.setBackground(oval(Ui.CARD));
            stories.addView(storyBubble(userName(), ring(thumb, 68), v -> showStory(p)));
        }
        HorizontalScrollView row = new HorizontalScrollView(this);
        row.addView(stories);
        box.addView(row);

        List<Post> shown = published();
        if (shown.isEmpty()) {
            TextView t = Ui.text(this, "Henüz gönderi yok.\nAlttaki ＋ ile ilk paylaşımını yap.", 16, Ui.GREY);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 80), 0, 0);
            box.addView(t);
        }
        for (Post p : shown) box.addView(card(p));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    private LinearLayout storyBubble(String name, View picture, View.OnClickListener tap) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.addView(picture, new LinearLayout.LayoutParams(Ui.dp(this, 68), Ui.dp(this, 68)));
        TextView t = Ui.text(this, name, 12, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        l.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, 74), -2));
        l.setOnClickListener(tap);
        picture.setOnClickListener(tap);
        return l;
    }

    private FrameLayout ring(View inner, int size) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable g = Ui.gradient(this);
        g.setShape(GradientDrawable.OVAL);
        f.setBackground(g);
        int edge = Ui.dp(this, 3);
        f.setPadding(edge, edge, edge, edge);
        f.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        return f;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    /** Profil fotografi; yoksa adin bas harfi. */
    private View avatar(int size) {
        String path = prefs().getString("avatar", "");
        if (!path.isEmpty()) {
            ImageView v = new ImageView(this);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            v.setImageBitmap(MediaBox.decode(path, 400));
            v.setBackground(oval(Ui.CARD));
            v.setClipToOutline(true);
            return v;
        }
        TextView t = Ui.text(this, userName().substring(0, 1).toUpperCase(new Locale("tr")), size / 2, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = Ui.gradient(this);
        g.setShape(GradientDrawable.OVAL);
        t.setBackground(g);
        return t;
    }

    private ImageView image(Post p) {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setImageBitmap(thumbnail(p));
        v.setColorFilter(Effects.filter(p.filter));
        return v;
    }

    private View card(Post p) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 12);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(pad, pad, pad, pad);
        head.addView(avatar(36), new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        TextView who = Ui.text(this, userName() + (p.musicName.isEmpty() ? "" : "\n♫ " + p.musicName), 14, Color.WHITE);
        who.setPadding(pad, 0, 0, 0);
        head.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        TextView more = Ui.text(this, "⋮", 22, Color.WHITE);
        more.setPadding(pad, 0, 0, 0);
        more.setOnClickListener(v -> confirmDelete(p));
        head.addView(more);
        l.addView(head);

        ImageView picture = image(p);
        picture.setOnClickListener(v -> openReel(p));
        l.addView(picture, new LinearLayout.LayoutParams(-1, getResources().getDisplayMetrics().widthPixels));

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(pad, Ui.dp(this, 8), pad, 0);
        TextView like = Ui.text(this, "", 24, Color.WHITE);
        Runnable paint = () -> {
            like.setText(p.liked ? "♥ 1" : "♡ 0");
            like.setTextColor(p.liked ? Ui.PINK : Color.WHITE);
        };
        paint.run();
        like.setOnClickListener(v -> { p.liked = !p.liked; paint.run(); persist(); });
        TextView comment = Ui.text(this, "💬 " + p.comments.size(), 22, Color.WHITE);
        comment.setPadding(Ui.dp(this, 20), 0, 0, 0);
        comment.setOnClickListener(v -> showComments(p, () -> comment.setText("💬 " + p.comments.size())));
        TextView save = Ui.text(this, p.saved ? "★" : "☆", 26, Color.WHITE);
        save.setOnClickListener(v -> { p.saved = !p.saved; save.setText(p.saved ? "★" : "☆"); persist(); });
        actions.addView(like);
        actions.addView(comment);
        actions.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        actions.addView(save);
        l.addView(actions);
        if (!p.caption.isEmpty()) {
            TextView caption = Ui.text(this, userName() + "  " + p.caption, 14, Color.WHITE);
            caption.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 14));
            l.addView(caption);
        }
        return l;
    }

    private void openReel(Post p) {
        open(REELS);
        pager.setCurrentItem(published().indexOf(p), false);
        playCurrent();
    }

    private void showStory(Post p) {
        stopAll();
        content.removeAllViews();
        FrameLayout screen = new FrameLayout(this);
        FrameLayout media = new FrameLayout(this);
        screen.addView(media);
        TextView info = Ui.text(this, userName() + (p.caption.isEmpty() ? "" : "\n" + p.caption)
                + "\n(kapatmak için dokun, silmek için basılı tut)", 14, Color.WHITE);
        info.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        info.setShadowLayer(6, 0, 1, Color.BLACK);
        screen.addView(info);
        View touch = new View(this);
        touch.setOnClickListener(v -> open(HOME));
        touch.setOnLongClickListener(v -> { confirmDelete(p); return true; });
        screen.addView(touch);
        content.addView(screen);
        preview.show(this, media, p);
    }

    // ---- Kesfet ----

    private void showExplore() {
        LinearLayout box = Ui.column(this);
        EditText query = new EditText(this);
        query.setHint("🔍 Açıklama, #etiket veya şarkı ara");
        query.setSingleLine();
        box.addView(query);
        FrameLayout results = new FrameLayout(this);
        box.addView(results);
        Runnable fill = () -> {
            Locale tr = new Locale("tr");
            String q = query.getText().toString().trim().toLowerCase(tr);
            List<Post> found = new ArrayList<>();
            for (Post p : published()) {
                if ((p.caption + " " + p.musicName).toLowerCase(tr).contains(q)) found.add(p);
            }
            results.removeAllViews();
            results.addView(found.isEmpty() ? Ui.text(this, "Sonuç yok", 15, Ui.GREY) : grid(found));
        };
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { fill.run(); }
            @Override public void afterTextChanged(Editable e) { }
        });
        fill.run();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    private GridLayout grid(List<Post> items) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        int size = (getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40)) / 3;
        for (Post p : items) {
            ImageView cell = image(p);
            cell.setBackgroundColor(Ui.CARD);
            cell.setOnClickListener(v -> openReel(p));
            cell.setOnLongClickListener(v -> { confirmDelete(p); return true; });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size - Ui.dp(this, 2);
            lp.height = size;
            lp.setMargins(0, 0, Ui.dp(this, 2), Ui.dp(this, 2));
            grid.addView(cell, lp);
        }
        return grid;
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
        if (request == AVATAR) {
            String old = prefs().getString("avatar", "");
            if (!old.isEmpty()) new File(old).delete();
            prefs().edit().putString("avatar", path).apply();
            if (editing) editAvatar.setImageBitmap(MediaBox.decode(path, 400));
        } else if (request == NOTE_SONG) {
            deleteNoteSong();
            prefs().edit().putString("noteMusic", path).putString("noteMusicName", name).apply();
            open(PROFILE);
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
        editing = false;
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
        box.addView(chips(new String[]{"Gönderi", "Hikaye (24 saat)"}, 0, i -> draft.story = i == 1));
        songButton = Ui.button(this, "♫ Şarkı ekle", v -> pick("audio/*", SONG));
        box.addView(songButton);
        captionInput = new EditText(this);
        captionInput.setHint("Açıklama yaz...");
        box.addView(captionInput);
        box.addView(Ui.button(this, "Paylaş", v -> {
            draft.caption = captionInput.getText().toString().trim();
            draft.time = System.currentTimeMillis();
            boolean story = draft.story;
            posts.add(0, draft);
            draft = null;
            persist();
            open(story ? HOME : REELS);
        }));
        box.addView(Ui.button(this, "Vazgeç", v -> open(HOME)));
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
        header.addView(avatar(84), new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84)));
        String[] stats = {published().size() + "\ngönderi", likes + "\nbeğeni", comments + "\nyorum"};
        for (String stat : stats) {
            TextView t = Ui.text(this, stat, 15, Color.WHITE);
            t.setGravity(Gravity.CENTER);
            header.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(header);
        TextView name = Ui.text(this, prefs().getString("fullName", userName()), 16, Color.WHITE);
        name.setTypeface(null, Typeface.BOLD);
        name.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(name);
        box.addView(Ui.text(this, "@" + userName(), 14, Ui.GREY));
        String bio = prefs().getString("bio", "");
        if (!bio.isEmpty()) box.addView(Ui.text(this, bio, 14, Color.WHITE));
        String link = prefs().getString("link", "");
        if (!link.isEmpty()) {
            TextView t = Ui.text(this, "🔗 " + link, 14, 0xFF7AB8FF);
            t.setAutoLinkMask(Linkify.WEB_URLS);
            t.setText("🔗 " + link);
            box.addView(t);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.addView(small("Profili düzenle", v -> showEditProfile()));
        actions.addView(small("💭 Not", v -> ask("Notun", prefs().getString("note", ""), text -> {
            prefs().edit().putString("note", text).putLong("noteTime", System.currentTimeMillis()).apply();
            open(PROFILE);
        })));
        actions.addView(small("♫ Not şarkısı", v -> {
            prefs().edit().putLong("noteTime", System.currentTimeMillis()).apply();
            pick("audio/*", NOTE_SONG);
        }));
        box.addView(actions);

        FrameLayout list = new FrameLayout(this);
        Choice select = which -> {
            List<Post> items = new ArrayList<>();
            for (Post p : published()) {
                if (which == 0 || (which == 1 && p.liked) || (which == 2 && p.saved)) items.add(p);
            }
            list.removeAllViews();
            list.addView(items.isEmpty() ? Ui.text(this, "Burada henüz bir şey yok", 15, Ui.GREY) : grid(items));
        };
        box.addView(chips(new String[]{"▦ Gönderiler", "♥ Beğenilen", "★ Kaydedilen"}, 0, select));
        box.addView(list);
        select.chose(0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    private EditText field(LinearLayout box, String label, String value, int max) {
        box.addView(Ui.text(this, label, 13, Ui.GREY));
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextColor(Color.WHITE);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        box.addView(e);
        return e;
    }

    private void showEditProfile() {
        stopAll();
        editing = true;
        content.removeAllViews();
        LinearLayout box = Ui.column(this);
        TextView title = Ui.text(this, "Profili düzenle", 22, Color.WHITE);
        title.setTypeface(null, Typeface.BOLD);
        box.addView(title);

        editAvatar = new ImageView(this);
        editAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        editAvatar.setBackground(oval(Ui.CARD));
        editAvatar.setClipToOutline(true);
        String path = prefs().getString("avatar", "");
        if (path.isEmpty()) editAvatar.setImageResource(R.drawable.ic_person);
        else editAvatar.setImageBitmap(MediaBox.decode(path, 400));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 100), Ui.dp(this, 100));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = Ui.dp(this, 12);
        box.addView(editAvatar, lp);
        TextView change = Ui.text(this, "Fotoğrafı değiştir", 15, Ui.PINK);
        change.setGravity(Gravity.CENTER);
        change.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 16));
        change.setOnClickListener(v -> pick("image/*", AVATAR));
        box.addView(change);

        EditText fullName = field(box, "Ad", prefs().getString("fullName", ""), 30);
        EditText user = field(box, "Kullanıcı adı", userName(), 24);
        EditText bio = field(box, "Biyografi", prefs().getString("bio", ""), 150);
        EditText link = field(box, "Bağlantı", prefs().getString("link", ""), 100);
        box.addView(Ui.button(this, "Kaydet", v -> {
            String u = user.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (!u.matches("[a-z0-9._]{3,24}")) {
                toast("Kullanıcı adı: en az 3 karakter; küçük harf (ç, ş, ı yok), rakam, nokta, alt çizgi");
                return;
            }
            String full = fullName.getText().toString().trim();
            prefs().edit().putString("name", u).putString("fullName", full.isEmpty() ? u : full)
                    .putString("bio", bio.getText().toString().trim())
                    .putString("link", link.getText().toString().trim()).apply();
            open(PROFILE);
        }));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        content.addView(scroll);
    }

    @Override public void onBackPressed() {
        if (editing) open(PROFILE);
        else if (draft != null || tab != HOME) open(HOME);
        else super.onBackPressed();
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
        new AlertDialog.Builder(this).setMessage("Bu paylaşım silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> {
                    remove(post);
                    open(tab);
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
        else if (tab == REELS) playCurrent();
    }
}
