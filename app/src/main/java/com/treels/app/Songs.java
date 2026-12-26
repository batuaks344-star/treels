package com.treels.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Hazir parcalar ve kullanicinin kendi sarkilari. */
class Songs {
    static final String[] NAMES = {"Gece Sürüşü", "Boğaz Esintisi", "Neon", "Halay Vakti", "Güneşli Sabah", "Rüya"};
    static final int[] FILES = {R.raw.m_gece, R.raw.m_bogaz, R.raw.m_neon, R.raw.m_halay, R.raw.m_sabah, R.raw.m_ruya};

    static class Song {
        String path, name;
        boolean open;
        Song(String path, String name, boolean open) { this.path = path; this.name = name; this.open = open; }
    }

    static List<Song> mine(Context c) {
        List<Song> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("treels", 0).getString("songs", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Song(o.getString("path"), o.getString("name"), o.optBoolean("open")));
            }
        } catch (JSONException ignored) { }
        return out;
    }

    static void save(Context c, List<Song> songs) {
        JSONArray a = new JSONArray();
        try {
            for (Song s : songs) a.put(new JSONObject().put("path", s.path).put("name", s.name).put("open", s.open));
        } catch (JSONException ignored) { }
        c.getSharedPreferences("treels", 0).edit().putString("songs", a.toString()).apply();
    }

    /** Her gonderi/not kendi kopyasini tasir; silinince kutuphane bozulmaz. */
    static String copy(Context c, InputStream source) {
        File file = new File(c.getFilesDir(), "s_" + System.nanoTime());
        try (InputStream in = source; OutputStream out = new FileOutputStream(file)) {
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return file.getAbsolutePath();
        } catch (IOException e) {
            file.delete();
            return null;
        }
    }

    static String copy(Context c, String path) {
        try { return copy(c, new FileInputStream(path)); }
        catch (IOException e) { return null; }
    }
}
