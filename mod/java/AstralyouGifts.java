package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Astralyou: подарки (слой vitrine из UpGiw — их ключи: gifts, gift_native,
 * pinned/hidden/card_gifts, profile_worn_slug, gift_sale; хранится профилем
 * владельца и синхронизируется через lg_visual payload "gifts").
 */
public class AstralyouGifts {

    public static final class Gift {
        public String id = "";
        public String title = "";
        public String art = "";      // эмодзи/арт
        public boolean pinned;
        public boolean hidden;
        public boolean worn;
        public long sale;            // nanoTON, 0 = не продаётся
        public long ts;
        public String note = "";
    }

    private static String key(long uid, boolean self) {
        return (self ? "gifts_" : "r_gifts_") + uid;
    }

    private static SharedPreferences p() {
        return ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", Context.MODE_PRIVATE);
    }

    public static ArrayList<Gift> list(long uid, int account) {
        ArrayList<Gift> out = new ArrayList<>();
        if (uid == 0) return out;
        boolean self = uid == UserConfig.getInstance(account).getClientUserId();
        boolean licensed = AstralyouLicense.has(ApplicationLoader.applicationContext);
        String raw = p().getString(key(uid, self), "");
        if (!self && raw.length() == 0 && licensed) {
            long last = p().getLong("gpull_" + uid, 0);
            if (System.currentTimeMillis() - last > 5 * 60 * 1000L) {
                p().edit().putLong("gpull_" + uid, System.currentTimeMillis()).apply();
                AstralyouVisual.pullGifts(uid);
            }
            raw = p().getString(key(uid, false), "");
        }
        if (raw.length() == 0 || raw.charAt(0) != '[') return out;
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Gift g = new Gift();
                g.id = o.optString("id", "g" + i);
                g.title = o.optString("t", "");
                g.art = o.optString("a", "🎁");
                g.pinned = o.optBoolean("pin", false);
                g.hidden = o.optBoolean("hid", false);
                g.worn = o.optBoolean("worn", false);
                g.sale = o.optLong("sale", 0);
                g.ts = o.optLong("ts", 0);
                g.note = o.optString("note", "");
                out.add(g);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static String json(long uid, int account) {
        try {
            JSONArray a = new JSONArray();
            for (Gift g : list(uid, account)) {
                JSONObject o = new JSONObject();
                o.put("id", g.id);
                o.put("t", g.title);
                o.put("a", g.art);
                o.put("pin", g.pinned);
                o.put("hid", g.hidden);
                o.put("worn", g.worn);
                o.put("sale", g.sale);
                o.put("ts", g.ts);
                o.put("note", g.note);
                a.put(o);
            }
            return a.toString();
        } catch (Throwable t) {
            return "[]";
        }
    }

    private static void save(long uid, ArrayList<Gift> gs) {
        try {
            JSONArray a = new JSONArray();
            for (Gift g : gs) {
                JSONObject o = new JSONObject();
                o.put("id", g.id);
                o.put("t", g.title);
                o.put("a", g.art);
                o.put("pin", g.pinned);
                o.put("hid", g.hidden);
                o.put("worn", g.worn);
                o.put("sale", g.sale);
                o.put("ts", g.ts);
                o.put("note", g.note);
                a.put(o);
            }
            p().edit().putString(key(uid, true), a.toString()).apply();
        } catch (Throwable ignored) {
        }
        AstralyouVisual.pushSelfVisual(UserConfig.selectedAccount, uid);
    }

    /** Сколько показывать в строке профиля (не скрытых). */
    public static int total(long uid, int account) {
        int n = 0;
        for (Gift g : list(uid, account)) {
            if (!g.hidden) n++;
        }
        return n;
    }

    /** Строка для профиля: "🎁 Роза · 3" + метка надетого. */
    public static String summaryLine(long uid, int account) {
        ArrayList<Gift> gs = list(uid, account);
        String worn = "";
        int shown = 0;
        StringBuilder names = new StringBuilder();
        for (Gift g : gs) {
            if (g.worn) worn = g.art;
            if (g.hidden) continue;
            if (shown < 2 && names.length() < 40) {
                if (names.length() > 0) names.append(", ");
                names.append(g.art + " " + g.title);
            }
            shown++;
        }
        if (names.length() == 0) return "";
        if (gs.size() > shown) names.append("  ·  ").append(gs.size()).append(" всего");
        if (worn.length() > 0) return worn + "   " + names;
        return names.toString();
    }

    public static void addGift(int account, long uid, String title, String art) {
        ArrayList<Gift> gs = list(uid, account);
        Gift g = new Gift();
        g.id = "g" + System.currentTimeMillis() + Integer.toHexString((int) (Math.random() * 65535));
        g.title = title;
        g.art = art == null || art.length() == 0 ? "🎁" : art;
        g.ts = System.currentTimeMillis();
        gs.add(0, g);
        save(uid, gs);
    }

    public static void toggle(int account, long uid, String id, String what) {
        ArrayList<Gift> gs = list(uid, account);
        for (Gift g : gs) {
            if (!id.equals(g.id)) {
                if ("worn".equals(what)) g.worn = false; // wore is unique
                continue;
            }
            if ("pin".equals(what)) g.pinned = !g.pinned;
            else if ("hide".equals(what)) g.hidden = !g.hidden;
            else if ("worn".equals(what)) g.worn = !g.worn;
        }
        save(uid, gs);
    }

    public static void setSale(int account, long uid, String id, long nanoTon) {
        ArrayList<Gift> gs = list(uid, account);
        for (Gift g : gs) {
            if (id.equals(g.id)) g.sale = nanoTon;
        }
        save(uid, gs);
    }

    public static void removeGift(int account, long uid, String id) {
        ArrayList<Gift> gs = list(uid, account);
        for (int i = gs.size() - 1; i >= 0; i--) {
            if (id.equals(gs.get(i).id)) gs.remove(i);
        }
        save(uid, gs);
    }

    public static void setNote(int account, long uid, String id, String note) {
        ArrayList<Gift> gs = list(uid, account);
        for (Gift g : gs) {
            if (id.equals(g.id)) g.note = note == null ? "" : note;
        }
        save(uid, gs);
    }

    /** Применить пришедший с сервера массив подарков наблюдателя. */
    public static void applyRemote(long uid, String arr) {
        if (arr == null || arr.length() == 0 || arr.charAt(0) != '[') return;
        p().edit().putString(key(uid, false), arr).apply();
        AndroidUtilities.runOnUIThread(() -> {
            try {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.updateInterfaces,
                        MessagesController.UPDATE_MASK_NAME);
            } catch (Throwable ignored) {
            }
        });
    }
}
