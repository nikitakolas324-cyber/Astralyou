#!/bin/bash
# Astralyou: подарки (витрина UpGiw) — хранилище по их ключам, сетка в экране,
# строка «Подарки» в профиле (сразу после ID), кнопка входа на вкладке ключа.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

install("AstralyouGifts.java", B + "messenger/")
install("AstralyouGiftsFragment.java", B + "ui/")
install("AstralyouVisual.java", B + "messenger/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("gifts: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING gifts: якорь не найден (" + name + ")=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("gifts: " + name)

# 1) поле
patch("    private int tgIdRow;",
"""    private int tgIdRow;
    private int astrGiftsRow = -1;""", "поле astrGiftsRow")

# 2) сброс
patch("        tgIdRow = -1;",
"""        tgIdRow = -1;
        astrGiftsRow = -1;""", "сброс")

# 3) подсчёт строки
patch("""                if (user != null) {
                    tgIdRow = rowCount++;
                }""",
"""                if (user != null) {
                    tgIdRow = rowCount++;
                }
                if (user != null && org.telegram.messenger.AstralyouGifts.total(userId, currentAccount) > 0
                        && org.telegram.messenger.AstralyouLicense.has(ApplicationLoader.applicationContext)) {
                    astrGiftsRow = rowCount++;
                }""", "строка в списке")

# 4) отрисовка
patch("""                    } else if (position == tgIdRow) {
                        detailCell.setTextAndValue(String.valueOf(userId), "ID", birthdayRow != -1 || bizHoursRow != -1 || bizLocationRow != -1 || noteRow != -1);""",
"""                    } else if (position == astrGiftsRow) {
                        detailCell.setTextAndValue(org.telegram.messenger.AstralyouGifts.summaryLine(userId, currentAccount), org.telegram.messenger.TelegyouLang.t("Подарки"), birthdayRow != -1 || noteRow != -1);
                    } else if (position == tgIdRow) {
                        detailCell.setTextAndValue(String.valueOf(userId), "ID", birthdayRow != -1 || bizHoursRow != -1 || bizLocationRow != -1 || noteRow != -1);""", "отрисовка строки")

# 5) тип вьюхи
patch("            } else if (position == phoneRow || position == locationRow || position == numberRow || position == birthdayRow || position == tgIdRow) {",
"            } else if (position == phoneRow || position == locationRow || position == numberRow || position == birthdayRow || position == tgIdRow || position == astrGiftsRow) {", "getItemViewType")

# 6) карта id
patch("            put(++pointer, tgIdRow, sparseIntArray);",
"""            put(++pointer, tgIdRow, sparseIntArray);
            put(++pointer, astrGiftsRow, sparseIntArray);""", "int array")

# 7) клики (место 1, void)
patch("""            } else if (position == tgIdRow) {
                try {
                    AndroidUtilities.addToClipboard(String.valueOf(userId));""",
"""            } else if (position == astrGiftsRow) {
                presentFragment(new AstralyouGiftsFragment(userId, userId == UserConfig.getInstance(currentAccount).getClientUserId()));
            } else if (position == tgIdRow) {
                try {
                    AndroidUtilities.addToClipboard(String.valueOf(userId));""", "клик 1")

# 8) клики (место 2, boolean)
patch("""                } else if (position == tgIdRow) {
                    try {
                        AndroidUtilities.addToClipboard(String.valueOf(userId));""",
"""                } else if (position == astrGiftsRow) {
                    presentFragment(new AstralyouGiftsFragment(userId, userId == UserConfig.getInstance(currentAccount).getClientUserId()));
                    return true;
                } else if (position == tgIdRow) {
                    try {
                        AndroidUtilities.addToClipboard(String.valueOf(userId));""", "клик 2")

if changed:
    open(P, "w", encoding="utf-8").write(s)

# 9) кнопка «Мои подарки» на вкладке ключа
KF = B + "ui/TelegyouKeyFragment.java"
k = open(KF, encoding="utf-8").read()
if "import org.telegram.messenger.AstralyouGifts;" not in k:
    k = k.replace("import org.telegram.messenger.AstralyouVisual;", "import org.telegram.messenger.AstralyouGifts;\nimport org.telegram.messenger.AstralyouVisual;", 1)
    open(KF, "w", encoding="utf-8").write(k)
    k = open(KF, encoding="utf-8").read()
a9 = '        list.addView(vc, TelegyouUi.matchWrap());'
if 'AstralyouGiftsFragment' in k:
    print("gifts: кнопка уже есть")
elif k.count(a9) != 1:
    print("WARNING gifts: кнопка не добавлена=" + str(k.count(a9)))
else:
    k = k.replace(a9, """        int gc = AstralyouGifts.list(uid, currentAccount).size();
        vc.addView(btn(c, "🎁 " + TelegyouLang.t("Мои подарки") + (gc > 0 ? "  ×" + gc : ""), false, v -> presentFragment(new AstralyouGiftsFragment(uid, true))), mgn(0, 0, 0, 8));
""" + a9, 1)
    open(KF, "w", encoding="utf-8").write(k)
    print("gifts: кнопка добавлена")
PYDONE
