package com.treels.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Bir paylasim. Simdilik sadece bu telefonda saklanir. */
class Post {
    String video = "";   // uygulama klasorundeki dosya yolu
    String youtube = ""; // YouTube video kimligi
    String caption = "";
    boolean liked;
    final List<String> comments = new ArrayList<>();

    static List<Post> load(Context c) {
        List<Post> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("treels", 0).getString("posts", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Post p = new Post();
                p.video = o.optString("video");
                p.youtube = o.optString("youtube");
                p.caption = o.optString("caption");
                p.liked = o.optBoolean("liked");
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
                a.put(new JSONObject().put("video", p.video).put("youtube", p.youtube)
                        .put("caption", p.caption).put("liked", p.liked)
                        .put("comments", new JSONArray(p.comments)));
            }
        } catch (JSONException ignored) { }
        c.getSharedPreferences("treels", 0).edit().putString("posts", a.toString()).apply();
    }
}
