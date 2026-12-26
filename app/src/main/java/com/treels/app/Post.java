package com.treels.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Bir paylasim. Simdilik sadece bu telefonda saklanir. */
class Post {
    String media = "";     // uygulama klasorundeki dosya yolu
    boolean photo;
    String music = "", musicName = "", caption = "";
    int filter;
    float speed = 1f;
    boolean liked, saved, story;
    long time;
    final List<String> comments = new ArrayList<>();

    static List<Post> load(Context c) {
        List<Post> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("treels", 0).getString("posts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Post p = new Post();
                p.media = o.optString("media");
                if (p.media.isEmpty()) continue;
                p.photo = o.optBoolean("photo");
                p.music = o.optString("music");
                p.musicName = o.optString("musicName");
                p.caption = o.optString("caption");
                p.filter = o.optInt("filter");
                p.speed = (float) o.optDouble("speed", 1);
                p.liked = o.optBoolean("liked");
                p.saved = o.optBoolean("saved");
                p.story = o.optBoolean("story");
                p.time = o.optLong("time");
                JSONArray cm = o.optJSONArray("comments");
                for (int j = 0; cm != null && j < cm.length(); j++) p.comments.add(cm.getString(j));
                out.add(p);
            }
        } catch (JSONException ignored) { }
        return out;
    }

    static void save(Context c, List<Post> posts) {
        JSONArray a = new JSONArray();
        try {
            for (Post p : posts) {
                a.put(new JSONObject().put("media", p.media).put("photo", p.photo)
                        .put("music", p.music).put("musicName", p.musicName).put("caption", p.caption)
                        .put("filter", p.filter).put("speed", p.speed).put("liked", p.liked)
                        .put("saved", p.saved).put("story", p.story).put("time", p.time)
                        .put("comments", new JSONArray(p.comments)));
            }
        } catch (JSONException ignored) { }
        c.getSharedPreferences("treels", 0).edit().putString("posts", a.toString()).apply();
    }
}
