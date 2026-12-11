#!/bin/bash
# Строка «ID» в профиле любого пользователя (и в своём профиле): тап или долгое нажатие копирует ID.
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii

p = "TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java"
s = open(p, encoding="utf-8").read()
MARK = "tgIdRow"
if MARK in s:
    print("profile-id: уже подключено")
    raise SystemExit(0)

copied = to_ascii("ID скопирован")
copy_code = (
    "try {\n"
    "{I}    AndroidUtilities.addToClipboard(String.valueOf(userId));\n"
    "{I}    BulletinFactory.of(ProfileActivity.this).createCopyBulletin(org.telegram.messenger.TelegyouLang.t(\"" + copied + "\")).show();\n"
    "{I}} catch (Exception e) {\n"
    "{I}    FileLog.e(e);\n"
    "{I}}\n"
)

def rep(old, new, name):
    global s
    if s.count(old) != 1:
        print("WARNING profile-id:", name, "- место не найдено или не единственное:", s.count(old))
        return
    s = s.replace(old, new, 1)
    print("profile-id:", name, "- ок")

rep("    private int usernameRow;\n",
    "    private int usernameRow;\n    private int tgIdRow;\n", "поле")
rep("        usernameRow = -1;\n",
    "        usernameRow = -1;\n        tgIdRow = -1;\n", "сброс")
rep("                if (user != null && username != null) {\n                    usernameRow = rowCount++;\n                }\n",
    "                if (user != null && username != null) {\n                    usernameRow = rowCount++;\n                }\n"
    "                if (user != null) {\n                    tgIdRow = rowCount++;\n                }\n", "создание строки")
rep("} else if (position == phoneRow || position == locationRow || position == numberRow || position == birthdayRow) {\n                return VIEW_TYPE_TEXT_DETAIL;",
    "} else if (position == phoneRow || position == locationRow || position == numberRow || position == birthdayRow || position == tgIdRow) {\n                return VIEW_TYPE_TEXT_DETAIL;", "тип строки")
rep("                    } else if (position == phoneRow) {\n                        String text;\n                        TLRPC.User user = getMessagesController().getUser(userId);",
    "                    } else if (position == tgIdRow) {\n"
    "                        detailCell.setTextAndValue(String.valueOf(userId), \"ID\", birthdayRow != -1 || bizHoursRow != -1 || bizLocationRow != -1 || noteRow != -1);\n"
    "                    } else if (position == phoneRow) {\n                        String text;\n                        TLRPC.User user = getMessagesController().getUser(userId);", "отображение")
rep("alsoUsernamesString(username, usernames, value), infoEndRowEmpty == -1 &&",
    "alsoUsernamesString(username, usernames, value), tgIdRow != -1 || infoEndRowEmpty == -1 &&", "разделитель")
rep("            } else if (position == usernameRow) {\n                processOnClickOrPress(position, view, x, y);",
    "            } else if (position == tgIdRow) {\n                " + copy_code.replace("{I}", "                ") +
    "            } else if (position == usernameRow) {\n                processOnClickOrPress(position, view, x, y);", "тап")
rep("                } else if (position == birthdayRow) {\n                    if (editRow(view, position)) return true;\n                    if (userInfo == null) return false;",
    "                } else if (position == tgIdRow) {\n                    " + copy_code.replace("{I}", "                    ") +
    "                    return true;\n"
    "                } else if (position == birthdayRow) {\n                    if (editRow(view, position)) return true;\n                    if (userInfo == null) return false;", "долгое нажатие")
rep("            put(++pointer, usernameRow, sparseIntArray);\n",
    "            put(++pointer, usernameRow, sparseIntArray);\n            put(++pointer, tgIdRow, sparseIntArray);\n", "анимация списка")
open(p, "w", encoding="utf-8").write(s)
PY
