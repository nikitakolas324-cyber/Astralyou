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
        public String art = "";      // арт-ключ для превью в сетке
        public boolean pinned;
        public boolean hidden;
        public boolean worn;
        public long sale;            // nanoTON, 0 = не продаётся
        public long ts;
        public String note = "";
        public long uniqueId;        // serial (starGiftUnique.id)
        /** Нативный сериализованный TL_starGiftUnique (base64) — даёт
         *  настоящую 3D-анимацию и атрибуты в родном блоке профиля. */
        public String nativeB64 = "";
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
                g.uniqueId = o.optLong("u", 0);
                g.nativeB64 = o.optString("native", "");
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

    /** Клонировать настоящий подарок из открытого StarGiftSheet: сериализуем
     *  TL_starGiftUnique в base64, сохраняем как локальный NFT со своим id/серийником. */
    public static String addNative(int account, long uid, org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique gift, long serial) {
        try {
            org.telegram.tgnet.SerializedData out = new org.telegram.tgnet.SerializedData(gift.getObjectSize());
            gift.serializeToStream(out);
            byte[] raw = out.toByteArray();
            String b64 = java.util.Base64.getEncoder().encodeToString(raw);
            if (b64.length() > 120000) return "Слишком большой подарок для сохранения";
            ArrayList<Gift> gs = list(uid, account);
            Gift g = new Gift();
            g.id = "n" + System.currentTimeMillis() + Integer.toHexString((int) (Math.random() * 65535));
            g.nativeB64 = b64;
            g.title = titleOf(gift);
            g.art = "🎁";
            g.ts = System.currentTimeMillis();
            g.uniqueId = serial != 0 ? serial : nextSerial(gs);
            gs.add(0, g);
            save(uid, gs);
        } catch (Throwable t) {
            return "Не удалось сохранить подарок";
        }
        return null;
    }

    private static String titleOf(org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique g) {
        try {
            if (g.slug != null && g.slug.length() > 0) return g.slug;
        } catch (Throwable ignored) {
        }
        return "Подарок";
    }

    /** Десериализовать для вставки в родной ProfileGiftsView. */
    public static org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique nativeGift(long uid, int account, Gift g) {
        if (g == null || g.nativeB64 == null || g.nativeB64.length() == 0) return null;
        try {
            byte[] raw = java.util.Base64.getDecoder().decode(g.nativeB64);
            org.telegram.tgnet.SerializedData sd = new org.telegram.tgnet.SerializedData(raw);
            org.telegram.tgnet.tl.TL_stars.StarGift obj = org.telegram.tgnet.tl.TL_stars.StarGift.TLdeserialize(sd, sd.readInt32(false), false);
            if (obj instanceof org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique) {
                return (org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique) obj;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Свойства наблюдателя: десериализованные native-подарки (первые N). */
    public static ArrayList<org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique> natives(long uid, int account) {
        ArrayList<org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique> out = new ArrayList<>();
        for (Gift g : list(uid, account)) {
            if (g.hidden) continue;
            org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique u = nativeGift(uid, account, g);
            if (u != null) {
                if (u.id == 0) u.id = g.uniqueId;
                out.add(u);
            }
            if (out.size() >= 12) break;
        }
        return out;
    }

    /** Сохранение реального unique id в seriale (если сериальника нет). */
    public static long nextSerial(ArrayList<Gift> gs) {
        long max = 0;
        for (Gift g : gs) {
            if (g.uniqueId > max) max = g.uniqueId;
        }
        return System.currentTimeMillis() % 1000000 + max + (int) (Math.random() * 7);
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

    /** Найти клон в СВОЕЙ коллекции по id показанного unique-подарка. */
    public static Gift findByOwn(long uid, int account, long shownId) {
        if (shownId == 0) return null;
        for (Gift g : list(uid, account)) {
            if (g.uniqueId == shownId) return g;
            org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique u = nativeGift(uid, account, g);
            if (u != null && u.id == shownId) return g;
        }
        return null;
    }

    /** Пункт меню родного sheet дара: клон в свою коллекцию или управление им. */
    public static void manage(android.content.Context c, int account,
                              org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique shown, Runnable done) {
        if (shown == null || c == null) {
            return;
        }
        final long self = UserConfig.getInstance(account).getClientUserId();
        final Gift own = findByOwn(self, account, shown.id);
        if (own == null) {
            new android.app.AlertDialog.Builder(c, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Astralyou")
                .setMessage("Добавить этот подарок в твою коллекцию? Клон сохранит настоящую 3D-анимацию, серийник и фон.")
                .setPositiveButton("Добавить", (d, w) -> {
                    try { addNative(account, self, shown, shown.id); } catch (Throwable ignored) { }
                    if (done != null) done.run();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
            return;
        }
        final String id = own.id;
        final boolean sale = own.sale > 0;
        String[] items = new String[]{
            own.worn ? "👤 Снять с ника" : "👤 Надеть у ника",
            own.pinned ? "★ Открепить" : "★ Закрепить наверху",
            own.hidden ? "Показать в коллекции" : "Скрыть из коллекции",
            sale ? "🏷 Снять с продажи" : "🏷 Продать за TON…",
            "Удалить из коллекции",
        };
        new android.app.AlertDialog.Builder(c, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Astralyou · моя коллекция")
            .setItems(items, (d, which) -> {
                if (which == 4) {
                    removeGift(account, self, id);
                } else if (which == 3) {
                    if (sale) {
                        setSale(account, self, id, 0);
                        if (done != null) done.run();
                        return;
                    }
                    salePrompt(c, account, self, id);
                    return;
                } else {
                    toggle(account, self, id, which == 0 ? "worn" : which == 1 ? "pin" : "hide");
                }
                if (done != null) done.run();
            })
            .show();
    }

    private static void salePrompt(android.content.Context c, int account, long self, String id) {
        final android.widget.EditText e = new android.widget.EditText(c);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setHint("цена TON");
        new android.app.AlertDialog.Builder(c, android.app.AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Продажа подарка")
            .setView(e)
            .setPositiveButton(android.R.string.ok, (d, w) -> {
                double ton = 0;
                try { ton = Double.parseDouble(e.getText().toString().replace(",", ".")); } catch (Throwable ignored) { }
                setSale(account, self, id, ton <= 0 ? 0 : (long) (ton * 1000000000L));
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }


    /** Родные обёртки SavedStarGift для вставки в GiftsList (сетка таба). */
    public static ArrayList<org.telegram.tgnet.tl.TL_stars.SavedStarGift> savedNatives(long uid, int account) {
        ArrayList<org.telegram.tgnet.tl.TL_stars.SavedStarGift> out = new ArrayList<>();
        for (Gift g : list(uid, account)) {
            if (g.hidden) continue;
            org.telegram.tgnet.tl.TL_stars.TL_starGiftUnique u = nativeGift(uid, account, g);
            if (u == null) continue;
            if (u.id == 0) u.id = g.uniqueId;
            org.telegram.tgnet.tl.TL_stars.TL_savedStarGift sg = new org.telegram.tgnet.tl.TL_stars.TL_savedStarGift();
            sg.gift = u;
            sg.date = g.ts > 0 ? (int) (g.ts / 1000L) : (int) (System.currentTimeMillis() / 1000L);
            sg.pinned_to_top = g.pinned;
            sg.unsaved = false;
            sg.name_hidden = false;
            out.add(sg);
        }
        return out;
    }

    /** Показывать ли таб «Подарки» для профиля dialogId (учитывая локальную коллекцию). */
    public static boolean tabVisible(long dialogId, int account) {
        if (dialogId < 0) return false;
        if (!AstralyouLicense.has(ApplicationLoader.applicationContext)) return false;
        long owner = dialogId > 0 ? dialogId : UserConfig.getInstance(account).getClientUserId();
        for (Gift g : list(owner, account)) {
            if (!g.hidden && g.nativeB64 != null && g.nativeB64.length() > 0) return true;
        }
        return false;
    }
}
