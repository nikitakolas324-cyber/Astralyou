#!/bin/bash
# Astralyou: подарокная витрина «как у UpGiw» — убираем текстовую строку «Подарки»
# из профиля (у них её нет; подарки живут ТОЛЬКО орбитами в родном ProfileGiftsView),
# и укрепляем инжект в орбиты (каждый подарок в своём try, битый не убивает остальные).
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii
B = "TMessagesProj/src/main/java/org/telegram/"
P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
before = len(s)

# 1) демонтаж строки astrGiftsRow (внёс её скрипт 101 — вырезаем всё)
pairs = [
("""    private int tgIdRow;
    private int astrGiftsRow = -1;""", "    private int tgIdRow;"),
("""        tgIdRow = -1;
        astrGiftsRow = -1;""", "        tgIdRow = -1;"),
("""                if (user != null) {
                    tgIdRow = rowCount++;
                }
                if (user != null && org.telegram.messenger.AstralyouGifts.total(userId, currentAccount) > 0
                        && org.telegram.messenger.AstralyouLicense.has(ApplicationLoader.applicationContext)) {
                    astrGiftsRow = rowCount++;
                }""",
"""                if (user != null) {
                    tgIdRow = rowCount++;
                }"""),
("""                    } else if (position == astrGiftsRow) {
                        detailCell.setTextAndValue(org.telegram.messenger.AstralyouGifts.summaryLine(userId, currentAccount), org.telegram.messenger.TelegyouLang.t("Подарки"), birthdayRow != -1 || noteRow != -1);
                    } else if (position == tgIdRow) {""",
"""                    } else if (position == tgIdRow) {"""),
("position == tgIdRow || position == astrGiftsRow)", "position == tgIdRow)"),
("""            put(++pointer, tgIdRow, sparseIntArray);
            put(++pointer, astrGiftsRow, sparseIntArray);""",
"            put(++pointer, tgIdRow, sparseIntArray);"),
("""            } else if (position == astrGiftsRow) {
                presentFragment(new AstralyouGiftsFragment(userId, userId == UserConfig.getInstance(currentAccount).getClientUserId()));
            } else if (position == tgIdRow) {""",
"""            } else if (position == tgIdRow) {"""),
("""                } else if (position == astrGiftsRow) {
                    presentFragment(new AstralyouGiftsFragment(userId, userId == UserConfig.getInstance(currentAccount).getClientUserId()));
                    return true;
                } else if (position == tgIdRow) {""",
"""                } else if (position == tgIdRow) {"""),
]
for old, new in pairs:
    if old in s:
        s = s.replace(old, new, 1)
if "astrGiftsRow" in s:
    print("WARNING rowoff: остались упоминания astrGiftsRow:", s.count("astrGiftsRow"))
else:
    print("rowoff: строка «Подарки» из профиля убрана (был %d->%d байт)" % (before, len(s)))
open(P, "w", encoding="utf-8").write(s)

# 2) орбиты: по одному try на подарок + чиним уже вставленный блок 102
V = B + "ui/Stars/ProfileGiftsView.java"
v = open(V, encoding="utf-8").read()
oldblock = """        try {
            if (org.telegram.messenger.AstralyouLicense.has(getContext())) {
                long astrViewer = dialogId > 0 ? dialogId : org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId();
                for (TL_stars.TL_starGiftUnique au : org.telegram.messenger.AstralyouGifts.natives(astrViewer, currentAccount)) {
                    final Gift agift = new Gift(au);
                    if (!giftIds.contains(agift.id)) {
                        gifts.add(agift);
                        giftIds.add(agift.id);
                    }
                }
            }
        } catch (Throwable ignored) {
        }"""
newblock = """        try {
            if (org.telegram.messenger.AstralyouLicense.has(getContext())) {
                long astrViewer = dialogId > 0 ? dialogId : org.telegram.messenger.UserConfig.getInstance(currentAccount).getClientUserId();
                for (TL_stars.TL_starGiftUnique au : org.telegram.messenger.AstralyouGifts.natives(astrViewer, currentAccount)) {
                    try {
                        final Gift agift = new Gift(au);
                        if (!giftIds.contains(agift.id)) {
                            gifts.add(agift);
                            giftIds.add(agift.id);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }"""
if newblock in v:
    print("orbit: уже укреплено")
elif oldblock in v:
    v = v.replace(oldblock, newblock, 1)
    open(V, "w", encoding="utf-8").write(v)
    print("orbit: поштучный try")
else:
    print("WARNING orbit: блок 102 не найден в ProfileGiftsView")
PYDONE
