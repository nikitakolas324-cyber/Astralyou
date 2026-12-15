package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Astralyou: виртуальные поля профиля (порт слоя visual из UpGiw: primary_username,
 * phone, preview_premium ...). Хранение — локально по аккаунту + серверный синк
 * через lg_visual_* на Supabase (тот же проект, что бейджи и ключи).
 *
 * Правила как в оригинале:
 *  - виртуальные значения действует только при активном ключе (AstralyouLicense.has);
 *  - своё оформление владелец пишет локально и пушит на сервер;
 *  - чужой профиль: кэш с сервера (TTL 10 мин); нет кэша — показываем настоящее,
 *    прилетит — перерисуется при следующем входе на экран.
 */
public class AstralyouVisual {

    private static final String SB = "https://bcbrumbsivdosqbcbuex.supabase.co";
    private static final String ANON = AstralyouLicense.ANON_KEY;
    private static final HashMap<Long, Object[]> cache = new HashMap<>();
    private static final long TTL = 10 * 60 * 1000L;

    public static String usernameFor(long userId, int account) {
        return str(userId, account, "primary_username");
    }

    public static String phoneFor(long userId, int account) {
        return str(userId, account, "phone");
    }

    public static boolean previewPremium(long userId, int account) {
        SharedPreferences sp = local(account);
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        if (self) {
            return sp.getBoolean("v_" + userId + "_premium", false) && AstralyouLicense.has(ApplicationLoader.applicationContext);
        }
        JSONObject o = remote(userId);
        return o != null && o.optBoolean("preview_premium", false) && AstralyouLicense.has(ApplicationLoader.applicationContext);
    }

    private static String str(long userId, int account, String key) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || userId == 0 || !AstralyouLicense.has(c)) {
            return null;
        }
        SharedPreferences sp = local(account);
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        String v = sp.getString("v_" + userId + "_" + key, null);
        if (self) {
            return empty(v) ? null : v;
        }
        if (!empty(v)) {
            return v;             // свежий кэш
        }
        JSONObject o = remote(userId);   // асинхронно подтянет
        String s = o == null ? null : o.optString(key, "");
        return empty(s) ? null : s;
    }

    private static SharedPreferences local(int account) {
        return ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
    }

    private static boolean empty(String s) {
        return s == null || s.length() == 0;
    }

    // ---------- своё ----------

    public static void setSelf(int account, long userId, String username, String phone, boolean premium) {
        SharedPreferences.Editor e = local(account).edit();
        e.putString("v_" + userId + "_primary_username", username == null ? "" : username);
        e.putString("v_" + userId + "_phone", phone == null ? "" : phone);
        e.putBoolean("v_" + userId + "_premium", premium);
        e.apply();
        push(account, userId);
    }

    public static String getSelfUsername(int account, long userId) {
        return local(account).getString("v_" + userId + "_primary_username", "");
    }

    public static String getSelfPhone(int account, long userId) {
        return local(account).getString("v_" + userId + "_phone", "");
    }

    public static boolean getSelfPremium(int account, long userId) {
        return local(account).getBoolean("v_" + userId + "_premium", false);
    }

    public static void clearSelf(int account, long userId) {
        setSelf(account, userId, "", "", false);
    }

    private static void push(final int account, final long userId) {
        final SharedPreferences sp = local(account);
        new Thread(() -> {
            try {
                JSONObject data = new JSONObject();
                data.put("primary_username", sp.getString("v_" + userId + "_primary_username", ""));
                data.put("phone", sp.getString("v_" + userId + "_phone", ""));
                data.put("preview_premium", sp.getBoolean("v_" + userId + "_premium", false));
                JSONObject body = new JSONObject();
                body.put("p_device", AstralyouLicense.deviceId(ApplicationLoader.applicationContext));
                body.put("p_fp", sp.getString("fingerprint", ""));
                body.put("p_user", userId);
                body.put("p_data", data);
                rpc("lg_visual_set", body);
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-push").start();
    }

    // // --------- чужое (pull) ---------
    // private static final HashMap<Long, Object[]> cache = new HashMap<>(); // [data, ts]

    private static JSONObject remote(long userId) {
        Long key = userId;
        Object[] row;
        synchronized (cache) { row = cache.get(key); }
        long now = System.currentTimeMillis();
        if (row != null && now - ((Long) row[1]).longValue() < TTL) {
            return (JSONObject) row[0];
        }
        if (row == null) {
            pull(userId);
        }
        return row == null ? null : (JSONObject) row[0];
    }

    public static void pull(final long userId) {
        final Context c = ApplicationLoader.applicationContext;
        if (c == null) {
            return;
        }
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("p_user", userId);
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                JSONObject r = rpc("lg_visual_get", body);
                if (r != null && r.length() > 0) {
                    synchronized (cache) { cache.put(userId, new Object[]{r, System.currentTimeMillis()}); }
                }
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-pull").start();
    }

    private static JSONObject rpc(String method, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(SB + "/rest/v1/rpc/" + method).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(10000);
        c.setReadTimeout(12000);
        c.setRequestProperty("apikey", ANON);
        c.setRequestProperty("Authorization", "Bearer " + ANON);
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.toString().getBytes("UTF-8"));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            in.close();
        }
        String txt = bo.toString("UTF-8");
        if (txt.length() == 0 || txt.charAt(0) != '{') {
            return null;
        }
        return new JSONObject(txt);
    }
}
