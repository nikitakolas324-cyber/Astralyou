package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Astralyou: лицензионный ключ (порт схемы UpGiw на наш форк).
 *
 * Ключ вида XXXXX-XXXXX-XXXXX выдаёт Telegram-бот (edge-функция license-bot),
 * приложение активирует его RPC-вызовом lg_activate на нашем Supabase.
 * Привязка одна на устройство: device_id = UUID от ANDROID_ID.
 * Оставшееся время считается по монотонным часам (elapsedRealtime) и серверному
 * снимку времени, поэтому перевод стрелок на телефоне срок не удлиняет;
 * при рассинхроне больше суток статус переспрашивается у сервера.
 *
 * Хранится в SharedPreferences "astralyou_access".
 */
public class AstralyouLicense {

    // === наш Supabase (тот же проект, что и бейджи) ===
    private static final String SB = "https://bcbrumbsivdosqbcbuex.supabase.co";
    public static final String ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJjYnJ1bWJzaXZkb3NxYmNidWV4Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY5NjA1NjgsImV4cCI6MjExMjUzNjU2OH0.fJPQXN3tl3u7_2mrCdWvZ61p4GU_xW5AcbpVFq1hLd4";

    /** Юзернейм бота выдачи ключей; подставится после создания бота. */
    public static final String BOT_USERNAME = "astralyou_keys_bot";

    private static final String PREFS = "astralyou_access";
    private static final long DAY = 86_400_000L;

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final java.util.concurrent.CopyOnWriteArrayList<Runnable> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Перерисовка экранов при смене статуса. Не забудь снять подписку при закрытии. */
    public static void addListener(Runnable r) {
        if (r != null && !listeners.contains(r)) {
            listeners.add(r);
        }
    }

    public static void removeListener(Runnable r) {
        listeners.remove(r);
    }

    private static void fire() {
        for (final Runnable r : listeners) {
            UI.post(r);
        }
    }

    /** Стабильный id устройства. */
    public static String deviceId(Context c) {
        SharedPreferences sp = p(c);
        String v = sp.getString("device_id", null);
        if (v != null && v.length() > 8) {
            return v;
        }
        String aid;
        try {
            aid = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Throwable t) {
            aid = null;
        }
        if (aid == null || aid.length() == 0 || "9774d56d682e549c".equals(aid)) {
            aid = android.os.Build.MANUFACTURER + ":" + android.os.Build.MODEL + ":" + android.os.Build.ID;
        }
        v = UUID.nameUUIDFromBytes(("astralyou:" + aid).getBytes()).toString();
        sp.edit().putString("device_id", v).apply();
        return v;
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static JSONObject rpc(String method, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(SB + "/rest/v1/rpc/" + method).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("apikey", ANON_KEY);
        c.setRequestProperty("Authorization", "Bearer " + ANON_KEY);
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
        if (code == 401 || code == 403) {
            SharedPreferences.Editor e = p(ApplicationLoader.applicationContext).edit();
            e.putBoolean("blocked", true).apply();
            throw new SecurityException("auth");
        }
        if (txt.length() == 0 || txt.charAt(0) != '{') {
            throw new Exception("Сервер ответил непонятно (" + code + ")");
        }
        return new JSONObject(txt);
    }

    /** Сколько живёт ключ по этой лицензии (для показа). */
    public static long expiresAt(Context c) {
        return p(c).getLong("expires_at", 0);
    }

    /**
     * Остаток в миллисекундах по монотонным часам: сервер при последнем
     * подтверждении вернул server_ms + мы запомнили elapsedRealtime; с тех пор
     * считаем разницу на elapsedRealtime — перевод системных часов не влияет.
     */
    public static synchronized long remainingMs(Context c) {
        SharedPreferences sp = p(c);
        if (sp.getBoolean("blocked", false) || !sp.contains("fingerprint")) {
            return 0;
        }
        long exp = sp.getLong("expires_at", 0);
        long s_ms = sp.getLong("server_ms", 0);
        long el = sp.getLong("clock_elapsed", -1);
        if (exp <= 0 || s_ms <= 0 || el < 0) {
            return 0;
        }
        long nowEstimate = s_ms + Math.max(0, SystemClock.elapsedRealtime() - el);
        // если устройство перезагружали и часы убежали — просим обновить статус
        if (nowEstimate - s_ms > 7 * DAY) {
            refresh();
            return 0;
        }
        return Math.max(0, exp - nowEstimate);
    }

    public static boolean has(Context c) {
        return c != null && remainingMs(c) > 0;
    }

    public static boolean activated(Context c) {
        return p(c).contains("fingerprint");
    }

    public static boolean blocked(Context c) {
        return p(c).getBoolean("blocked", false);
    }

    public static String codeMask(Context c) {
        return p(c).getString("code_mask", "");
    }

    /** Активация. Колбэк получит (true, "") либо (false, текст ошибки). */
    public static void activate(Context c, String key, final Callback cb) {
        final String k = key == null ? "" : key.trim().toUpperCase().replaceAll("\\s+", "");
        if (k.length() < 5) {
            cb.done(false, "Введите ключ вида XXXXX-XXXXX-XXXXX");
            return;
        }
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject r = rpc("lg_activate", new JSONObject()
                        .put("p_device_id", deviceId(c))
                        .put("p_key_code", k));
                    if (r.has("error")) {
                        String e = r.optString("error");
                        String msg = "key_not_found".equals(e) ? "Ключ не найден. Проверь символы."
                                 : "revoked".equals(e) ? "Ключ отозван."
                                 : "bound".equals(e) ? "Этот ключ уже привязан к другому устройству. Запроси новый у бота."
                                 : "Не удалось активировать ключ.";
                        cb.done(false, msg);
                        return;
                    }
                    long exp = r.optLong("expires_at");
                    p(c).edit()
                        .putString("fingerprint", r.optString("fingerprint"))
                        .putString("code_mask", mask(k))
                        .putLong("expires_at", exp)
                        .putLong("activated_at", r.optLong("activated_at"))
                        .putLong("server_ms", r.optLong("server_ms"))
                        .putLong("clock_elapsed", SystemClock.elapsedRealtime())
                        .putBoolean("blocked", false)
                        .apply();
                    refresh();
                    cb.done(true, "");
                } catch (SecurityException se) {
                    cb.done(false, "Доступ заблокирован");
                } catch (Throwable t) {
                    cb.done(false, "Нет связи с сервером");
                }
            }
        });
    }

    /** Переспросить сервер (старт приложения, кнопка «Синхронизировать»). */
    public static void refresh() {
        final Context c = ApplicationLoader.applicationContext;
        if (c == null || !p(c).contains("fingerprint")) {
            return;
        }
        bg(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject r = rpc("lg_status", new JSONObject()
                        .put("p_device_id", deviceId(c))
                        .put("p_fingerprint", p(c).getString("fingerprint", "")));
                    boolean expired = r.optBoolean("expired", false);
                    boolean block = r.optBoolean("blocked", false);
                    SharedPreferences.Editor e = p(c).edit();
                    e.putBoolean("blocked", block);
                    e.putLong("server_ms", r.optLong("server_ms"));
                    e.putLong("clock_elapsed", SystemClock.elapsedRealtime());
                    if (r.has("expires_at") && !r.isNull("expires_at")) {
                        e.putLong("expires_at", r.optLong("expires_at"));
                    }
                    if (block || expired) {
                        e.remove("fingerprint").remove("code_mask");
                    }
                    e.apply();
                    fire();
                } catch (SecurityException se) {
                    p(c).edit().putBoolean("blocked", true).remove("fingerprint").apply();
                    fire();
                } catch (Throwable ignored) {
                    // сеть лежит — остаёмся на локальном остатке
                }
            }
        });
    }

    public static void startTimer() {
        UI.postDelayed(new Runnable() {
            @Override
            public void run() {
                refresh();
                UI.postDelayed(this, 30 * 60 * 1000);
            }
        }, 20 * 1000);
    }

    /** Очистить активацию (для перепривязки устройства). */
    public static void forget(Context c) {
        p(c).edit().remove("fingerprint").remove("code_mask").remove("expires_at")
            .remove("server_ms").remove("clock_elapsed").remove("blocked").apply();
        fire();
    }

    private static String mask(String k) {
        if (k == null || k.length() < 8) {
            return k == null ? "" : k;
        }
        return k.substring(0, 2) + "***" + k.substring(k.length() - 2);
    }

    public interface Callback {
        void done(boolean ok, String error);
    }

    private static void bg(Runnable r) {
        new Thread(r, "astralyou-license").start();
    }
}
