#!/bin/bash
# Astralyou: эмодзи-статус при визуальном Premium. Сервер его не принимает (нужен настоящий
# Premium), поэтому после смены вкладки клиент подтягивал серверного пользователя и статус
# возвращался к базовому. Теперь выбор запоминается локально и накладывается в putUsers.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/"
install("AstralyouVisual.java", B + "messenger/")

P = B + "messenger/MessagesController.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("emoji-status: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING emoji-status: якорь не найден (" + name + "), совпадений=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("emoji-status: " + name + " — готово")

# 1) не слать серверу то, что он всё равно отклонит, а сохранить локально
patch(
"""        getConnectionsManager().sendRequest(r, null);
    }

    public void removeFilter(DialogFilter filter) {""",
"""        if (myself && org.telegram.messenger.AstralyouVisual.saveEmojiStatus(currentAccount, newStatus)) {
            return;
        }
        getConnectionsManager().sendRequest(r, null);
    }

    public void removeFilter(DialogFilter filter) {""",
"сохранение статуса")

# 2) накладывать сохранённый статус при каждой раскладке пользователей
patch(
"""                } else {
                    au.premium = vsp.getBoolean("real_" + au.id, au.premium);
                }
""",
"""                } else {
                    au.premium = vsp.getBoolean("real_" + au.id, au.premium);
                }
                au.emoji_status = org.telegram.messenger.AstralyouVisual.restoreEmojiStatus(currentAccount, au.id, au.emoji_status);
""",
"наложение статуса в putUsers")

if changed:
    open(P, "w", encoding="utf-8").write(s)
PYDONE
