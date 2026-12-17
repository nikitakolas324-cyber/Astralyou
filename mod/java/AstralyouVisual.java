package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import org.json.JSONObject;

import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_fragment;
import org.telegram.tgnet.tl.TL_stars;
import org.telegram.tgnet.tl.TL_wallet;
import org.telegram.messenger.utils.tlutils.AmountUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Astralyou: visual-слой (порт UpGiw). Ключи данных: primary_username (список через \n),
 * collectibleNumber (888...), numberPrice (nanoTON), preview_premium.
 * Всё локально + синк через lg_visual_*; работает только с активным ключом.
 */
public class AstralyouVisual {

    private static final String SB = "https://bcbrumbsivdosqbcbuex.supabase.co";
    private static final String ANON = AstralyouLicense.ANON_KEY;
    private static final long TTL = 10 * 60 * 1000L;
    private static final long NANOTON = 1000000000L;

    private static final HashMap<Long, Object[]> cache = new HashMap<>();

    public static final int LINK_BLUE = 0xFF3390EC;

    /** Синим, как ссылки Fragment. */
    public static CharSequence mark(String s, int color) {
        if (s == null || s.length() == 0) return "";
        SpannableString sp = new SpannableString(s);
        sp.setSpan(new ForegroundColorSpan(color), 0, sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }

    /** Лепесток коллекционки для sheet (иначе open() падает на null-info). */
    public static TL_fragment.TL_collectibleInfo collectible(String url, long nanoTon) {
        TL_fragment.TL_collectibleInfo i = new TL_fragment.TL_collectibleInfo();
        i.purchase_date = (int) (System.currentTimeMillis() / 1000L);
        i.crypto_currency = nanoTon > 0 ? "TON" : "";
        i.crypto_amount = nanoTon;
        i.currency = "";
        i.amount = 0;
        i.url = url;
        return i;
    }

    // ---------- чтение ----------

    public static String usernameFor(long userId, int account) {
        String[] l = usernames(userId, account);
        return l.length > 0 ? l[0] : null;
    }

    /** Все виртуальные ники: главный + «также». Сначала JSON-список, потом старый формат. */
    public static String[] usernames(long userId, int account) {
        ArrayList<String> out = new ArrayList<>();
        String j = str(userId, account, "nicklist");
        if (j != null && j.length() > 0 && j.charAt(0) == '[') {
            try {
                org.json.JSONArray a = new org.json.JSONArray(j);
                for (int i = 0; i < a.length(); i++) {
                    String n = a.optJSONObject(i) == null ? "" : a.optJSONObject(i).optString("n", "");
                    if (n.matches("[a-z0-9_]{3,32}")) out.add(n);
                }
            } catch (Throwable ignored) {
            }
        }
        if (out.isEmpty()) {
            String s0 = str(userId, account, "primary_username");
            if (s0 != null) {
                for (String p0 : s0.split("\n")) {
                    String pp = p0 == null ? "" : p0.trim().replaceFirst("^@", "").toLowerCase();
                    if (pp.matches("[a-z0-9_]{3,32}")) out.add(pp);
                }
            }
        }
        return out.toArray(new String[0]);
    }

    /** Цена ника в nanoTON (0 = не задана). */
    public static long usernamePrice(long userId, int account, String nick) {
        if (nick == null) return 0;
        String j = str(userId, account, "nicklist");
        if (j == null || j.length() == 0) return 0;
        try {
            org.json.JSONArray a = new org.json.JSONArray(j);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && nick.equalsIgnoreCase(o.optString("n", ""))) return o.optLong("p", 0);
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /** Полный список ников как TL-объекты (главный тоже — строка «Юзернейм также» сама его отфильтрует). */
    public static ArrayList<TLRPC.TL_username> usernameObjs(long userId, int account) {
        ArrayList<TLRPC.TL_username> list = new ArrayList<>();
        for (String n : usernames(userId, account)) {
            TLRPC.TL_username u = new TLRPC.TL_username();
            u.username = n;
            u.active = true;
            u.editable = false;
            list.add(u);
        }
        return list;
    }

    public static String phoneFor(long userId, int account) {
        String raw = str(userId, account, "collectibleNumber");
        if (raw == null) return null;
        String d = raw.replaceAll("[^0-9]", "");
        if (d.startsWith("7888")) d = d.substring(1);
        return d.matches("888\\d{5,10}") ? d : null;
    }

    /** Цена коллекционного номера, nanoTON (0 = не задана). */
    public static long numberPrice(long userId, int account) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) return 0;
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        return local(account).getLong((self ? "v_" : "r_") + userId + "_price", 0L);
    }

    public static boolean previewPremium(long userId, int account) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) return false;
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        return local(account).getBoolean((self ? "v_" : "r_") + userId + "_premium", false);
    }

    /** Баланс виртуальной карточки Gram в nanoTON; -1 = карточка выключена. */
    public static long cardBalance(long userId, int account) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || userId == 0 || !AstralyouLicense.has(c)) return -1L;
        boolean self = userId == UserConfig.getInstance(account).getClientUserId();
        SharedPreferences sp = local(account);
        String p = (self ? "v_" : "r_") + userId;
        if (sp.getBoolean(p + "_card_on", false)) {
            return Math.max(0L, sp.getLong(p + "_card_balance", 0L));
        }
        if (!self) {
            JSONObject o = remote(userId);
            if (o != null && o.optBoolean("cardOn", false)) {
                return Math.max(0L, o.optLong("cardBalance", 0L));
            }
        }
        return -1L;
    }

    /** Карточка Gram для профиля: подменяет только баланс, адрес пустой (ни QR, ни отправки). */
    public static TL_wallet.card walletCard(long userId, int account, TL_wallet.card real) {
        if (userId != 0 && userId == UserConfig.getInstance(account).getClientUserId()) {
            syncSelfFromServer(account);
        }
        long b = cardBalance(userId, account);
        if (b < 0) return null;
        TL_wallet.card card = new TL_wallet.card();
        card.balance = b;
        card.address = "";
        if (real != null) {
            if (real.stickers != null) card.stickers = real.stickers;
            card.bg_nft_item = real.bg_nft_item;
        }
        return card;
    }

    /** Показываемый баланс звёзд (только свой, только на экранах); -1 = выключено. Реальный баланс и платежи не трогаются. */
    public static long starsDisplay(int account) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) return -1L;
        long uid = UserConfig.getInstance(account).getClientUserId();
        if (uid == 0) return -1L;
        SharedPreferences sp = local(account);
        if (!sp.getBoolean("v_" + uid + "_stars_on", false)) return -1L;
        return Math.max(0L, sp.getLong("v_" + uid + "_stars_balance", 0L));
    }

    /** Для BalanceCloud: подменяет только звёзды и только не из кошелька. */
    public static AmountUtils.Amount starsAmount(int account, AmountUtils.Currency currency, boolean wallet, AmountUtils.Amount real) {
        if (wallet || currency != AmountUtils.Currency.STARS) return real;
        long v = starsDisplay(account);
        return v < 0 ? real : AmountUtils.Amount.fromDecimal(v, AmountUtils.Currency.STARS);
    }

    /** Для экрана «Звёзды». */
    public static TL_stars.StarsAmount starsShown(int account, TL_stars.StarsAmount real) {
        long v = starsDisplay(account);
        return v < 0 ? real : TL_stars.StarsAmount.ofStars(v);
    }

    public static boolean getSelfStarsOn(int account, long userId) {
        return local(account).getBoolean("v_" + userId + "_stars_on", false);
    }

    public static long getSelfStarsBalance(int account, long userId) {
        return local(account).getLong("v_" + userId + "_stars_balance", 0L);
    }

    public static void setStarsLocal(final int account, long userId, boolean on, long stars) {
        local(account).edit()
                .putBoolean("v_" + userId + "_stars_on", on)
                .putLong("v_" + userId + "_stars_balance", Math.max(0L, stars))
                .apply();
        AndroidUtilities.runOnUIThread(() -> {
            try {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.starBalanceUpdated);
            } catch (Throwable ignored) {
            }
        });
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
            local(account).edit().putString("r_" + userId + "_" + key, s).apply();
        }
        return s.length() == 0 ? null : s;
    }

    private static SharedPreferences local(int account) {
        return ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
    }

    // ---------- своё ----------

    /** names — массив имён, prices — параллельный массив цен (nanoTON), или null. */
    public static void setSelf(int account, long userId, String[] names, long[] prices, String phone, long priceNano, boolean premium) {
        String json = "[]";
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (int i = 0; i < names.length; i++) {
                JSONObject o = new JSONObject();
                o.put("n", names[i]);
                o.put("p", prices != null && i < prices.length ? prices[i] : 0L);
                a.put(o);
            }
            json = a.toString();
        } catch (Throwable ignored) {
        }
        SharedPreferences.Editor e = local(account).edit();
        e.putString("v_" + userId + "_nicklist", json);
        StringBuilder legacy = new StringBuilder();
        for (String n0 : names) {
            if (legacy.length() > 0) legacy.append('\n');
            legacy.append(n0);
        }
        e.putString("v_" + userId + "_primary_username", legacy.toString());
        e.putString("v_" + userId + "_collectibleNumber", phone == null ? "" : phone);
        e.putLong("v_" + userId + "_price", priceNano);
        e.putBoolean("v_" + userId + "_premium", premium);
        e.apply();
        try {
            TLRPC.User me = UserConfig.getInstance(account).getCurrentUser();
            if (me != null && me.id == userId) {
                me.premium = premium || local(account).getBoolean("real_" + userId, false);
                if (priceNano > 0) {
                    // обновим и отображаемый номер «на лету» для своих экранов
                    String ph = phone == null ? "" : phone.replaceAll("[^0-9]", "");
                    if (ph.startsWith("888")) me.phone = ph;
                }
            }
        } catch (Throwable ignored) {
        }
        push(account, userId);
    }

    /** строка "a, b, c" для поля инпута */
    public static String joinNames(int account, long userId) {
        StringBuilder sb = new StringBuilder();
        for (String n : usernames(userId, account)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(n);
        }
        return sb.toString();
    }

    private static String localRawNames(int account, long userId) {
        String j = local(account).getString("v_" + userId + "_nicklist", "[]");
        try {
            org.json.JSONArray a = new org.json.JSONArray(j);
            org.json.JSONArray out = new org.json.JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && o.optString("n", "").matches("[a-z0-9_]{3,32}")) out.put(o);
            }
            return out.toString();
        } catch (Throwable t) {
            return "[]";
        }
    }

    public static String getSelfPhone(int account, long userId) {
        return local(account).getString("v_" + userId + "_collectibleNumber", "");
    }

    public static long getSelfPrice(int account, long userId) {
        return local(account).getLong("v_" + userId + "_price", 0L);
    }

    public static boolean getSelfPremium(int account, long userId) {
        return local(account).getBoolean("v_" + userId + "_premium", false);
    }

    public static boolean getSelfCardOn(int account, long userId) {
        return local(account).getBoolean("v_" + userId + "_card_on", false);
    }

    public static long getSelfCardBalance(int account, long userId) {
        return local(account).getLong("v_" + userId + "_card_balance", 0L);
    }

    /** Только локально, без отправки: отправляет следующий setSelf(...) целиком. */
    public static void setCardLocal(int account, long userId, boolean on, long balanceNano) {
        local(account).edit()
                .putBoolean("v_" + userId + "_card_on", on)
                .putLong("v_" + userId + "_card_balance", Math.max(0L, balanceNano))
                .apply();
    }

    /** Визуальный Premium без настоящего: сервер эмодзи-статус не примет, поэтому выбор держим локально. */
    private static boolean visualOnlyPremium(int account, long uid) {
        Context c = ApplicationLoader.applicationContext;
        if (c == null || uid == 0 || !AstralyouLicense.has(c)) return false;
        SharedPreferences sp = local(account);
        return sp.getBoolean("v_" + uid + "_premium", false) && !sp.getBoolean("real_" + uid, false);
    }

    /** true = статус сохранён локально, запрос на сервер слать не нужно. */
    public static boolean saveEmojiStatus(int account, org.telegram.tgnet.TLRPC.EmojiStatus status) {
        long uid = UserConfig.getInstance(account).getClientUserId();
        if (!visualOnlyPremium(account, uid)) return false;
        SharedPreferences.Editor e = local(account).edit();
        if (status instanceof org.telegram.tgnet.TLRPC.TL_emojiStatus) {
            org.telegram.tgnet.TLRPC.TL_emojiStatus st = (org.telegram.tgnet.TLRPC.TL_emojiStatus) status;
            e.putLong("v_" + uid + "_estatus", st.document_id).putInt("v_" + uid + "_estatus_until", st.until);
        } else if (status == null || status instanceof org.telegram.tgnet.TLRPC.TL_emojiStatusEmpty) {
            e.remove("v_" + uid + "_estatus").remove("v_" + uid + "_estatus_until");
        } else {
            return false; // коллекционный и прочие остаются как были
        }
        e.apply();
        return true;
    }

    /** Возвращает локально выбранный статус поверх серверного (только для себя при визуальном Premium). */
    public static org.telegram.tgnet.TLRPC.EmojiStatus restoreEmojiStatus(int account, long uid, org.telegram.tgnet.TLRPC.EmojiStatus current) {
        if (uid == 0 || uid != UserConfig.getInstance(account).getClientUserId() || !visualOnlyPremium(account, uid)) return current;
        SharedPreferences sp = local(account);
        long doc = sp.getLong("v_" + uid + "_estatus", 0L);
        if (doc == 0L) return current;
        int until = sp.getInt("v_" + uid + "_estatus_until", 0);
        if (until != 0 && until <= (int) (System.currentTimeMillis() / 1000L)) {
            sp.edit().remove("v_" + uid + "_estatus").remove("v_" + uid + "_estatus_until").apply();
            return current;
        }
        org.telegram.tgnet.TLRPC.TL_emojiStatus st = new org.telegram.tgnet.TLRPC.TL_emojiStatus();
        st.document_id = doc;
        if (until != 0) {
            st.until = until;
            st.flags |= 1;
        }
        return st;
    }

    private static volatile long lastSelfSync;

    /** Сервер — источник истины для баланса Gram: подтягиваем свой ряд lg_visual (не чаще раза в 10 с). */
    public static void syncSelfFromServer(final int account) {
        final Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) return;
        final long uid = UserConfig.getInstance(account).getClientUserId();
        if (uid == 0) return;
        long now = System.currentTimeMillis();
        if (now - lastSelfSync < 10000L) return;
        lastSelfSync = now;
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("p_user", uid);
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                JSONObject r = rpc("lg_visual_get", body);
                if (r == null || !r.has("cardBalance")) return;
                boolean on = r.optBoolean("cardOn", false);
                long bal = Math.max(0L, r.optLong("cardBalance", 0L));
                SharedPreferences sp = local(account);
                if (bal != sp.getLong("v_" + uid + "_card_seen", -1L)
                        || on != sp.getBoolean("v_" + uid + "_card_on", false)) {
                    sp.edit()
                            .putBoolean("v_" + uid + "_card_on", on)
                            .putLong("v_" + uid + "_card_balance", bal)
                            .putLong("v_" + uid + "_card_seen", bal)
                            .apply();
                    AndroidUtilities.runOnUIThread(() -> {
                        try {
                            MessagesController.getInstance(account).putUsers(selfUsersSnapshot(account, uid), true);
                        } catch (Throwable ignored) {
                        }
                    });
                }
            } catch (Throwable ignored) {
            }
        }, "astralyou-card-sync").start();
    }

    /**
     * P2P-перевод визуального Gram: сервер списывает у нас и начисляет получателю.
     * recipient — @username или числовой tg id. Колбэк (result, error) приходит в UI-тред.
     */
    public static void gramSend(final int account, final String recipient, final long nano,
                                final String note, final java.util.function.BiConsumer<JSONObject, String> cb) {
        final Context c = ApplicationLoader.applicationContext;
        if (c == null || !AstralyouLicense.has(c)) { runCb(cb, null, "license"); return; }
        final long self = UserConfig.getInstance(account).getClientUserId();
        if (self == 0 || nano <= 0) { runCb(cb, null, "amount"); return; }
        new Thread(() -> {
            try {
                String r = recipient == null ? "" : recipient.trim().toLowerCase(java.util.Locale.US).replace("@", "");
                long to;
                if (r.matches("[0-9]{1,19}")) {
                    to = Long.parseLong(r);
                } else if (r.matches("[a-z0-9_]{4,32}")) {
                    to = resolveUsername(account, r);
                } else {
                    runCb(cb, null, "recipient");
                    return;
                }
                if (to <= 0) { runCb(cb, null, "recipient"); return; }
                if (to == self) { runCb(cb, null, "self"); return; }
                JSONObject body = new JSONObject();
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                body.put("p_from", self);
                body.put("p_to", to);
                body.put("p_nano", nano);
                body.put("p_note", note == null ? "" : note);
                lastSelfSync = 0L; // следующий показ профиля — серверная правда
                JSONObject res = rpc("lg_gram_send", body);
                if (res != null && res.has("balance")) {
                    long bal = Math.max(0L, res.optLong("balance", 0L));
                    setCardLocal(account, self, true, bal);
                    local(account).edit().putLong("v_" + self + "_card_seen", bal).apply();
                    synchronized (cache) {
                        cache.remove(to);
                    }
                    push(account, self);
                    runCb(cb, res, null);
                } else if (res != null && res.has("error")) {
                    runCb(cb, null, res.optString("error", "net"));
                } else {
                    runCb(cb, null, "net");
                }
            } catch (Throwable t) {
                runCb(cb, null, "net");
            }
        }, "astralyou-gram-send").start();
    }

    private static void runCb(java.util.function.BiConsumer<JSONObject, String> cb, JSONObject o, String err) {
        AndroidUtilities.runOnUIThread(() -> {
            try {
                if (cb != null) cb.accept(o, err);
            } catch (Throwable ignored) {
            }
        });
    }

    /** Превью получателя: tg id по @username/числу; null — не найдено. Колбэк в UI. */
    public static void resolvePeer(final int account, final String to, final java.util.function.Consumer<Long> cb) {
        new Thread(() -> {
            long id = 0L;
            try {
                String r = to == null ? "" : to.trim().toLowerCase(java.util.Locale.US).replace("@", "");
                if (r.matches("[0-9]{1,19}")) id = Long.parseLong(r);
                else if (r.matches("[a-z0-9_]{4,32}")) id = resolveUsername(account, r);
            } catch (Throwable ignored) {
            }
            final Long out = id > 0 ? id : null;
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    if (cb != null) cb.accept(out);
                } catch (Throwable ignored) {
                }
            });
        }, "astralyou-resolve").start();
    }

    private static long resolveUsername(int account, String uname) {
        final java.util.concurrent.CountDownLatch lk = new java.util.concurrent.CountDownLatch(1);
        final long[] out = {0L};
        try {
            TLRPC.TL_contacts_resolveUsername req = new TLRPC.TL_contacts_resolveUsername();
            req.username = uname;
            org.telegram.tgnet.ConnectionsManager.getInstance(account).sendRequest(req, (resp, err) -> {
                if (resp instanceof TLRPC.TL_contacts_resolvedPeer) {
                    TLRPC.TL_contacts_resolvedPeer p = (TLRPC.TL_contacts_resolvedPeer) resp;
                    if (p.users != null && !p.users.isEmpty()) out[0] = p.users.get(0).id;
                    else if (p.chats != null && !p.chats.isEmpty()) out[0] = -p.chats.get(0).id;
                }
                lk.countDown();
            });
            lk.await(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable ignored) {
        }
        return out[0];
    }

    public static long tonToNano(double ton) {
        return (long) (ton * (double) NANOTON);
    }

    public static double nanoToTon(long nano) {
        return (double) nano / (double) NANOTON;
    }

    public static void clearSelf(int account, long userId) {
        setCardLocal(account, userId, false, 0L);
        setStarsLocal(account, userId, false, 0L);
        setSelf(account, userId, new String[0], new long[0], "", 0L, false);
    }

    public static JSONObject selfJson(int account, long userId) {
        try {
            JSONObject o = new JSONObject();
            o.put("primary_username", joinNames(account, userId));
            o.put("nicklist", localRawNames(account, userId));
            o.put("collectibleNumber", local(account).getString("v_" + userId + "_collectibleNumber", ""));
            o.put("numberPrice", local(account).getLong("v_" + userId + "_price", 0L));
            o.put("preview_premium", getSelfPremium(account, userId));
            o.put("cardOn", getSelfCardOn(account, userId));
            o.put("cardBalance", getSelfCardBalance(account, userId));
            o.put("gifts", new org.json.JSONArray(AstralyouGifts.json(userId, account)));
            return o;
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    private static void push(final int account, final long userId) {
        new Thread(() -> {
            try {
                Context c = ApplicationLoader.applicationContext;
                JSONObject body = new JSONObject();
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                body.put("p_user", userId);
                body.put("p_data", selfJson(account, userId));
                rpc("lg_visual_set", body);
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-push").start();
    }

    public static void pushSelfVisual(final int account, final long userId) {
        push(account, userId);
    }

    public static void pullGifts(final long userId) {
        pull(userId);
    }

    private static void push(final int account, final long userId) {
        new Thread(() -> {
            try {
                Context c = ApplicationLoader.applicationContext;
                JSONObject body = new JSONObject();
                body.put("p_device", AstralyouLicense.deviceId(c));
                body.put("p_fp", c.getSharedPreferences("astralyou_access", Context.MODE_PRIVATE).getString("fingerprint", ""));
                body.put("p_user", userId);
                body.put("p_data", selfJson(account, userId));
                rpc("lg_visual_set", body);
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-push").start();
    }


    // ---------- чужое ----------

    private static JSONObject remote(long userId) {
        Object[] row;
        synchronized (cache) {
            row = cache.get(userId);
        }
        long now = System.currentTimeMillis();
        if (row != null && now - (Long) row[1] < TTL) return (JSONObject) row[0];
        if (row == null) pull(userId);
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
                    SharedPreferences sp = c.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
                    SharedPreferences.Editor e = sp.edit();
                    e.remove("r_" + userId + "_primary_username");
                    e.remove("r_" + userId + "_nicklist");
                    e.remove("r_" + userId + "_collectibleNumber");
                    String nl = r.optString("nicklist", "");
                    if (nl.length() > 0 && nl.charAt(0) == '[') e.putString("r_" + userId + "_nicklist", nl);
                    String pu = r.optString("primary_username", "");
                    if (pu.length() > 0) e.putString("r_" + userId + "_primary_username", pu);
                    String ph = r.optString("collectibleNumber", "");
                    if (ph.length() > 0) e.putString("r_" + userId + "_collectibleNumber", ph);
                    e.putLong("r_" + userId + "_price", r.optLong("numberPrice", 0L));
                    e.putBoolean("r_" + userId + "_premium", r.optBoolean("preview_premium", false));
                    e.putBoolean("r_" + userId + "_card_on", r.optBoolean("cardOn", false));
                    e.putLong("r_" + userId + "_card_balance", r.optLong("cardBalance", 0L));
                    org.json.JSONArray ga = r.optJSONArray("gifts");
                    if (ga != null) {
                        AstralyouGifts.applyRemote(userId, ga.toString());
                    }
                    e.apply();
                    final int account = UserConfig.selectedAccount;
                    AndroidUtilities.runOnUIThread(() -> {
                        try {
                            MessagesController.getInstance(account).putUsers(
                                selfUsersSnapshot(account, userId), true);
                        } catch (Throwable ignored) {
                        }
                    });
                }
            } catch (Throwable ignored) {
            }
        }, "astralyou-visual-pull").start();
    }

    /** Чтобы флаг premium применялся сразу после прилёта данных, без перезахода. */
    private static ArrayList<TLRPC.User> selfUsersSnapshot(int account, long userId) {
        ArrayList<TLRPC.User> out = new ArrayList<>();
        TLRPC.User u = MessagesController.getInstance(account).getUser(userId);
        if (u != null) out.add(u);
        return out;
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
