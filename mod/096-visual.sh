#!/bin/bash
# Astralyou: «Визуал профиля» (порт visual-слоя UpGiw): виртуальные ник/номер/Premium
# для чужих глаз. Хранение локально + синк через lg_visual_* (наш Supabase),
# гейт — активный ключ (AstralyouLicense).
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

# 1) классы
install("AstralyouVisual.java", B + "messenger/")
install("TelegyouVisualFragment.java", B + "ui/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new.strip() in s:
        print("visual: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING visual: якорь не найден (" + name + "), совпадений=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("visual: " + name + " — готово")

# 2) номер в списке профиля
patch(
"""                    } else if (position == phoneRow) {
                        String text;
                        TLRPC.User user = getMessagesController().getUser(userId);
                        String phoneNumber;
                        if (user != null && !TextUtils.isEmpty(vcardPhone)) {""",
"""                    } else if (position == phoneRow) {
                        String text;
                        TLRPC.User user = getMessagesController().getUser(userId);
                        String phoneNumber;
                        String astraPhone = org.telegram.messenger.AstralyouVisual.phoneFor(userId, currentAccount);
                        if (astraPhone != null) {
                            detailCell.setTextAndValue(PhoneFormat.getInstance().format("+" + astraPhone), LocaleController.getString(R.string.PhoneMobile), false);
                        } else
                        if (user != null && !TextUtils.isEmpty(vcardPhone)) {""",
"подмена номера")

# 3) ник (ветка с usernameObj)
patch(
"""                            value = LocaleController.getString(R.string.Username);
                            if (username != null) {""",
"""                            value = LocaleController.getString(R.string.Username);
                            String astraUn = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                            if (astraUn != null) {
                                username = astraUn;
                            }
                            if (username != null) {""",
"подмена ника (осн.)")

# 4) ник (детальная строка «Юзернейм также»)
patch(
"""                        detailCell.setTextAndValue(text, value, true);
                        detailCell.setContentDescriptionValueFirst(true);""",
"""                        String astraUn2 = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                        if (astraUn2 != null) {
                            text = "@" + astraUn2;
                            value = LocaleController.getString(R.string.Username);
                        }
                        detailCell.setTextAndValue(text, value, true);
                        detailCell.setContentDescriptionValueFirst(true);""",
"подмена ника (строка)")

if changed:
    open(P, "w", encoding="utf-8").write(s)

# 5) маршрут nativeOpen('visual')
f4 = B + "ui/TelegyouWebFragment.java"
s4 = open(f4, encoding="utf-8").read()
a4 = '                } else if ("key".equals(page)) {'
if "TelegyouVisualFragment" in s4:
    print("visual: маршрут уже есть")
elif s4.count(a4) != 1:
    print("WARNING visual: маршрут не добавлен")
else:
    s4 = s4.replace(a4, '                } else if ("visual".equals(page)) {\n                    presentFragment(new TelegyouVisualFragment());\n' + a4, 1)
    open(f4, "w", encoding="utf-8").write(s4)
    print("visual: маршрут добавлен")

# 6) плитка в веб-меню (перед «Ключ доступа», а если её нет — перед «Плагины»)
f5 = "TMessagesProj/src/main/assets/telegyou/index.html"
s5 = open(f5, encoding="utf-8").read()
if "nativeOpen('visual')" in s5:
    print("visual: плитка уже есть")
else:
    mk1 = '<div class="card row-card" onclick="nativeOpen(\'key\')"'
    mk2 = '<div class="card row-card" onclick="nativeOpen(\'plugins\')"'
    i5 = s5.find(mk1)
    if i5 < 0:
        i5 = s5.find(mk2)
    if i5 < 0:
        print("WARNING visual: плитка не добавлена (якоря нет)")
    else:
        ls = s5.rfind("\n", 0, i5) + 1
        ind = s5[ls:i5]
        add5 = (ind + '<div class="card row-card" onclick="nativeOpen(\'visual\')">\n'
                + ind + '  <div class="icon-badge" style="margin:0;background:linear-gradient(135deg,#8e54e9,#4facfe)">\n'
                + ind + '    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="3.6"/><path d="M5,20c0,-3.6 3.1,-5.6 7,-5.6s7,2 7,5.6"/><path d="M18.5,3.5l1,2 2,1 -2,1 -1,2 -1,-2 -2,-1 2,-1z"/></svg>\n'
                + ind + '  </div>\n'
                + ind + '  <div><div class="tile-title">Визуал профиля</div><p class="subtext">Ник, номер, Premium</p></div>\n'
                + ind + '</div>\n\n')
        s5 = s5[:ls] + add5 + s5[ls:]
        open(f5, "w", encoding="utf-8").write(s5)
        print("visual: плитка добавлена")
PYDONE
