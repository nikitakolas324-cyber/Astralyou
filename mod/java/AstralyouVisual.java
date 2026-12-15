package org.telegram.messenger;

import android.content.Context;

import org.telegram.tgnet.TLRPC;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Astralyou: виртуальные поля профиля (порт visual-слоя UpGiw).
 *
 * Ключи данных (свои и серверные, как у UpGiw):
 *  - primary_username  — виртуальные юзернеймы, первый + «Юзернейм также» (у UpGiw
 *    список хранится одной строкой через переводную строку, храним так же);
 *  - collectibleNumber — виртуальный номер; если 888XXXXXXXX — показывается
 *    как коллекционный (Fragment-номер, тот же механизм что у Telegram);
 *  - preview_premium   — визуальный Premium (звезда на аватаре) без подписки.
 *
 * Работает только при активном ключе. Своё редактируется на экране «Ключ доступа»,
 * другие пользователи получают значения через lg_visual_get (кэш 10 минут).
 */
public class AstralyouVisual {

    private static final String SB = "https://bcbrumbsivdosqbcbuex.supabase.co";
    private static final String ANON = AstralyouLicense.ANON_KEY;
    private static final long TTL = 10 * 60 * 1000L;

    private static final HashMap<Long, Object[]> cache = new HashMap<>();

    // ---------- чтение ----------

    /** Основной виртуальный ник (первый из списка) или null. */
    public static String usernameFor(long userId, int account) {
        return firstLine(str(userId, account, "primary_username"));
    }

    /** Дополнительные виртуальные nik'и (кроме первого). */
    public static ArrayList<String> extraUsernames(long userId, int account) {
        ArrayList<String> out = new ArrayList<>();
        String s = str(userId, account, "primary_username");
        if (s != null) {
            String[] parts = s.split("\n");
            for (int i = 1; i < parts.length; i++) {
                String p = parts[i].trim().replaceFirst("^@", "").toLowerCase();
                if (p.matches("[a-z0-9_]{3,32}")) out.add(p);
            }
        }
        return out;
    }

    /** TL-объекты юзернеймов для штатной отрисовки «Юзернейм также». */
    public static ArrayList<TLRPC.TL_username> usernameObjs(long userId, int account) {
        ArrayList<TLRPC.TL_username> list = new ArrayList<>();
        for (String s : extraUsernames(userId, account)) {
            TLRPC.TL_username u = new TLRPC.TL_username();
            u.username = s;
            u.active = true;
            u.editable = false;
            try {
                u.flags = 0;
            } catch (Throwable ignored) {
            }
            list.add(u);
        }
        return list;
    }

    /** Виртуальный номер; пустые/мусорные значения дают null. 888… нормализуется. */
    public static String phoneFor(long userId, int account) {
        String raw = str(userId, account, "collectibleNumber");
        if (raw == null) return null;
        String d = raw.replaceAll("[^0-9]", "");
        if (d.startsWith("7888")) d = d.substring(1);
        if (d.equals("888")) return null;
        return d.length() >= 7 ? d : null;
    }

    public static boolean previewPremium(long userId, int account) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) return false;
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        return local(account).getBoolean((self ? "v_" : "r_") + userId + "_premium", false);
    }

    private static String str(long userId, int account, String key) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || userId == 0 || !AstralyouLicense.has(c)) return null;
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        if (self) {
            String v = local(account).getString("v_" + userId + "_" + key, "");
            return v.length() == 0 ? null : v;
        }
        String cv = local(account).getString("r_" + userId + "_" + key, "");
        if (cv.length() > 0) return cv;
        JSONObject o = remote(userId);
        String s = o == null ? "" : o.optString(key, "");
        if (s.length() > 0) {
            // закэшировали — при следующем открытии уже подставится
            local(account).edit().putString("r_" + userId + "_" + key, s).apply();
        }
        return s.length() == 0 ? null : s;
    }

    private static String firstLine(String s) {
        if (s == null) return null;
        String p = s.split("\n")[0].trim().replaceFirst("^@", "").toLowerCase();
        return p.matches("[a-z0-9_]{3,32}") ? p : null;
    }

    private static SharedPreferences local(int account) {
        return ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
    }

    // ---------- своё ----------

    public static void setSelf(int account, long userId, String usernames, String phone, boolean premium) {
        SharedPreferences.Editor e = local(account).edit();
        e.putString("v_" + userId + "_primary_username", usernames == null ? "" : usernames);
        e.putString("v_" + userId + "_collectibleNumber", phone == null ? "" : phone);
        e.putBoolean("v_" + userId + "_premium", premium);
        e.apply();
        try {
            TLRPC.User me = UserConfig.getInstance(account).getCurrentUser();
            if (me != null && me.id == userId) {
                me.premium = premium || local(account).getBoolean("real_" + userId, false);
            }
        } catch (Throwable ignored) {
        }
        push(account, userId);
    }

    public static String getSelfUsernames(int account, long userId) {
        String s = local(account).getString("v_" + userId + "_primary_username", "");
        return s == null ? "" : s.replace('\n', ',');
    }

    public static String getSelfPhone(int account, long userId) {
        return local(account).getString("v_" + userId + "_collectibleNumber", "");
    }

    public static boolean getSelfPremium(int account, long userId) {
        return local(account).getBoolean("v_" + userId + "_premium", false);
    }

    public static void clearSelf(int account, long userId) {
        setSelf(account, userId, "", "", false);
    }

    /** Собранное состояние для предпросмотра на экране. */
    public static JSONObject selfJson(int account, long userId) {
        try {
            JSONObject o = new JSONObject();
            o.put("primary_username", local(account).getString("v_" + userId + "_primary_username", ""));
            o.put("collectibleNumber", local(account).getString("v_" + userId + "_collectibleNumber", ""));
            o.put("preview_premium", getSelfPremium(account, userId));
            return o;
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    private static void push(final int account, final long userId) {
        final SharedPreferences sp = local(account);
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("p_device", AstralyouLicense.deviceId(ApplicationLoader.applicationContext));
                body.put("p_fp", ApplicationLoader.applicationContext
                        .getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                body.put("p_user", userId);
                body.put("p_data", selfJson(account, userId));
                rpc("lg_visual_set", body);
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-push").start();
    }

    // ---------- чужое (pull) ---------

    private static JSONObject remote(long userId) {
        Object[] row;
        synchronized (cache) {
            row = cache.get(userId);
        }
        long now = System.currentTimeMillis();
        if (row != null && now - (Long) row[1] < TTL) {
            return (JSONObject) row[0];
        }
        if (row == null) {
            pull(userId);
        }
        return row == null ? null : (JSONObject) row[0];
    }

    public static void pull(final long userId) {
        final Context c = ApplicationLoader.applicationContext;
        if (c == null) return;
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("p_user", userId);
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                JSONObject r = rpc("lg_visual_get", body);
                if (r != null && r.length() > 0) {
                    synchronized (cache) {
                        cache.put(userId, new Object[]{r, System.currentTimeMillis()});
                    }
                    // сбросим локальный кэш чужих значений, чтобы свежее применилось
                    SharedPreferences sp = c.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
                    SharedPreferences.Editor e = sp.edit();
                    for (String k : new String[]{"primary_username", "collectibleNumber", "preview_premium"}) {
                        e.remove("r_" + userId + "_" + k);
                    }
                    String pu = r.optString("primary_username", "");
                    if (pu.length() > 0) e.putString("r_" + userId + "_primary_username", pu);
                    String ph = r.optString("collectibleNumber", "");
                    if (ph.length() > 0) e.putString("r_" + userId + "_collectibleNumber", ph);
                    e.putBoolean("r_" + userId + "_premium", r.optBoolean("preview_premium", false));
                    e.putBoolean("r_fetch_ok", true);
                    e.apply();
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
        if (txt.length() == 0 || txt.charAt(0) != '{') return null;
        return new JSONObject(txt);
    }
}
