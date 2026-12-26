package com.treels.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Supabase uyelik islemleri. Metotlar arka plan is parcaciginda cagrilir. */
class Auth {
    private static final String URL_BASE = "https://ufabvqfkcamegazfuydo.supabase.co";
    // Herkese acik anahtar; uygulamanin icinde bulunmasi normaldir.
    private static final String KEY = "sb_publishable_F1x9x0dFZn7KR-HnZRsglA_EUcnRhEb";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("treels", 0); }

    static boolean loggedIn(Context c) { return !prefs(c).getString("refresh", "").isEmpty(); }

    private static Object call(String method, String path, JSONObject body, String token) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(URL_BASE + path).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        // Android'de PATCH desteklenir.
        h.setRequestMethod(method);
        h.setRequestProperty("apikey", KEY);
        if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
        h.setRequestProperty("Content-Type", "application/json");
        try {
            if (body != null) {
                h.setDoOutput(true);
                try (OutputStream out = h.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            }
            int code = h.getResponseCode();
            String text = "";
            try (InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream()) {
                if (in != null) {
                    ByteArrayOutputStream all = new ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    for (int n; (n = in.read(buffer)) > 0; ) all.write(buffer, 0, n);
                    text = all.toString("UTF-8");
                }
            }
            if (code >= 400) throw new Exception(explain(code, text));
            return text.isEmpty() ? null : new JSONTokener(text).nextValue();
        } catch (IOException e) {
            throw new Exception("İnternet bağlantısını kontrol et");
        } finally {
            h.disconnect();
        }
    }

    private static String explain(int code, String text) {
        if (text.contains("invalid_credentials") || text.contains("Invalid login")) return "Mail ya da şifre yanlış";
        if (text.contains("already_exists") || text.contains("already registered")) return "Bu mail zaten kayıtlı";
        if (text.contains("weak_password")) return "Şifre çok zayıf";
        if (text.contains("email_not_confirmed")) return "Mail onayı bekliyor";
        if (text.contains("23505")) return "Bu kullanıcı adı alınmış";
        if (text.contains("PGRST202") || text.contains("PGRST205")) return "Sunucu kurulumu eksik (SQL çalıştırılmadı)";
        if (code == 429) return "Çok fazla deneme, biraz bekle";
        return "Sunucu hatası (" + code + ")";
    }

    static void register(Context c, String email, String username, String password) throws Exception {
        Object free = call("POST", "/rest/v1/rpc/username_free", new JSONObject().put("name", username), null);
        if (!Boolean.TRUE.equals(free)) throw new Exception("Bu kullanıcı adı alınmış");
        JSONObject r = (JSONObject) call("POST", "/auth/v1/signup", new JSONObject().put("email", email)
                .put("password", password).put("data", new JSONObject().put("username", username)), null);
        if (r == null || !r.has("access_token")) throw new Exception("Mail onayı açık: Supabase'de Confirm email kapatılmalı");
        remember(c, r);
    }

    static void login(Context c, String who, String password) throws Exception {
        String email = who;
        if (!who.contains("@")) {
            Object found = call("POST", "/rest/v1/rpc/login_email",
                    new JSONObject().put("name", who).put("pass", password), null);
            if ("wait".equals(found)) throw new Exception("Çok fazla yanlış deneme, 15 dakika bekle");
            if (!(found instanceof String)) throw new Exception("Kullanıcı adı ya da şifre yanlış");
            email = (String) found;
        }
        remember(c, (JSONObject) call("POST", "/auth/v1/token?grant_type=password",
                new JSONObject().put("email", email).put("password", password), null));
    }

    /** Oturumu saklar ve profil bilgilerini sunucudan alir. */
    private static void remember(Context c, JSONObject session) throws Exception {
        String id = session.getJSONObject("user").getString("id");
        JSONArray rows = (JSONArray) call("GET", "/rest/v1/profiles?select=*&id=eq." + URLEncoder.encode(id, "UTF-8"),
                null, session.getString("access_token"));
        if (rows == null || rows.length() == 0) throw new Exception("Profil bulunamadı (SQL çalıştırılmadı)");
        JSONObject p = rows.getJSONObject(0);
        prefs(c).edit().putString("refresh", session.getString("refresh_token")).putString("uid", id)
                .putString("name", p.getString("username"))
                .putString("fullName", p.optString("full_name").isEmpty() ? p.getString("username") : p.optString("full_name"))
                .putString("bio", p.optString("bio")).putString("link", p.optString("link"))
                .putBoolean("private", p.optBoolean("is_private")).apply();
    }

    static void saveProfile(Context c, String username, String fullName, String bio, String link, boolean hidden)
            throws Exception {
        JSONObject s = (JSONObject) call("POST", "/auth/v1/token?grant_type=refresh_token",
                new JSONObject().put("refresh_token", prefs(c).getString("refresh", "")), null);
        prefs(c).edit().putString("refresh", s.getString("refresh_token")).apply();
        call("PATCH", "/rest/v1/profiles?id=eq." + prefs(c).getString("uid", ""), new JSONObject()
                .put("username", username).put("full_name", fullName).put("bio", bio).put("link", link)
                .put("is_private", hidden), s.getString("access_token"));
    }

    static void logout(Context c) {
        prefs(c).edit().remove("refresh").remove("uid").remove("name").remove("fullName")
                .remove("bio").remove("link").remove("private").apply();
    }
}
