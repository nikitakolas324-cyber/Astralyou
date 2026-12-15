#!/bin/bash
# Astralyou: локальный Premium «по-настоящему» — флаг user.premium ставится при
# раскладке пользователей, поэтому вся ШТАТНАЯ отрисовка Telegram (звезда у имени
# в чатах, профиле, статусах) работает сама, без саморисованных иконок.
# Настоящее серверное значение запоминается в "real_<id>", чтобы после истечения
# ключа флаг честно возвращался к реальному.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii
MC = "TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java"
s = open(MC, encoding="utf-8").read()
mark = "astralyou_visual\", android.content.Context.MODE_PRIVATE)"
if mark in s:
    print("premium: уже готово")
else:
    old = """        boolean updateStatus = false;
        int count = users.size();"""
    if s.count(old) != 1:
        print("WARNING premium: putUsers не найден, совпадений=" + str(s.count(old)))
    else:
        new = """        try {
            android.content.SharedPreferences vsp = ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", android.content.Context.MODE_PRIVATE);
            for (int ap = 0; ap < users.size(); ap++) {
                TLRPC.User au = users.get(ap);
                if (au == null) {
                    continue;
                }
                if (!fromCache) {
                    vsp.edit().putBoolean("real_" + au.id, au.premium).apply();
                }
                if (org.telegram.messenger.AstralyouVisual.previewPremium(au.id, currentAccount)) {
                    au.premium = true;
                } else {
                    au.premium = vsp.getBoolean("real_" + au.id, au.premium);
                }
            }
        } catch (Throwable ignored) {
        }
""" + old
        s = s.replace(old, new, 1)
        open(MC, "w", encoding="utf-8").write(s)
        print("premium: флаг локального Premium подключён")
PYDONE
