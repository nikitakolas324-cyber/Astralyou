package org.telegram.ui;

import android.content.SharedPreferences;
import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.util.HashMap;

/** Telegyou: кто печатает тебе в личке. Текст набора Telegram не присылает — только сам факт. */
public class TelegyouTyping {

    private static final HashMap<String, Long> LAST = new HashMap<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou_typing", Context.MODE_PRIVATE);
    }

    public static boolean enabled() {
        return prefs().getBoolean("on", true);
    }

    public static void setEnabled(boolean v) {
        prefs().edit().putBoolean("on", v).apply();
    }

    private static String kind(TLRPC.SendMessageAction a) {
        if (a instanceof TLRPC.TL_sendMessageTypingAction) {
            return "печатает тебе";
        }
        if (a instanceof TLRPC.TL_sendMessageRecordAudioAction) {
            return "записывает тебе голосовое";
        }
        if (a instanceof TLRPC.TL_sendMessageRecordRoundAction) {
            return "записывает тебе кружок";
        }
        return null;
    }

    /** Вызывается из MessagesController для личных чатов. */
    public static void on(final int account, final long userId, TLRPC.SendMessageAction action) {
        final String kind = kind(action);
        if (kind == null || userId <= 0) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            try {
                if (!enabled()) {
                    return;
                }
                TLRPC.User user = MessagesController.getInstance(account).getUser(userId);
                if (user == null || user.bot || user.self) {
                    return;
                }
                String key = account + ":" + userId + ":" + kind;
                long now = System.currentTimeMillis();
                Long last = LAST.get(key);
                if (last != null && now - last < 60000) {
                    return;
                }
                LAST.put(key, now);
                String name = UserObject.getUserName(user);
                remember(account, userId, name, kind, now);
                if (ApplicationLoader.mainInterfacePaused) {
                    return;
                }
                BaseFragment f = LaunchActivity.getSafeLastFragment();
                if (f == null || f.getParentActivity() == null) {
                    return;
                }
                if (f instanceof ChatActivity && ((ChatActivity) f).getDialogId() == userId) {
                    return;
                }
                BulletinFactory.of(f).createUsersBulletin(user, name + " " + TelegyouLang.t(kind)).show();
            } catch (Throwable t) {
                FileLog.e(t);
            }
        });
    }

    private static void remember(int account, long userId, String name, String kind, long time) throws Exception {
        JSONArray old = history();
        JSONArray fresh = new JSONArray();
        JSONObject o = new JSONObject();
        o.put("acc", account);
        o.put("id", userId);
        o.put("n", name);
        o.put("k", kind);
        o.put("d", time);
        fresh.put(o);
        for (int i = 0; i < old.length() && fresh.length() < 60; i++) {
            fresh.put(old.getJSONObject(i));
        }
        prefs().edit().putString("log", fresh.toString()).apply();
    }

    public static JSONArray history() {
        try {
            return new JSONArray(prefs().getString("log", "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    public static void clear() {
        prefs().edit().remove("log").apply();
    }
}
