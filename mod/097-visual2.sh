#!/bin/bash
# Astralyou: визуал v2 — всё в одной вкладке; коллекционный номер по тапу;
# список виртуальных ников как «Юзернейм также»; звезда Premium на аватаре.
python3 <<'PYDONE'
import re, sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

install("AstralyouVisual.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")
install("TelegyouVisualFragment.java", B + "ui/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if to_ascii(new.strip()) in s or new.strip() in s:
        print("visual2: " + name + " — уже стоит")
        return
    o = old if old in s else to_ascii(old)
    if s.count(o) != 1:
        print("WARNING visual2: якорь не найден (" + name + "), совпадений=" + str(s.count(o)))
        return
    s = s.replace(o, (to_ascii(new) if False else new), 1)
    changed = True
    print("visual2: " + name + " — готово")

# 1) звезда Premium на аватаре при preview_premium
patch(
"vectorAvatarThumbDrawable = new VectorAvatarThumbDrawable(vectorAvatar, user.premium, VectorAvatarThumbDrawable.TYPE_PROFILE);",
"vectorAvatarThumbDrawable = new VectorAvatarThumbDrawable(vectorAvatar, user.premium || org.telegram.messenger.AstralyouVisual.previewPremium(userId, currentAccount), VectorAvatarThumbDrawable.TYPE_PROFILE);",
"premium на аватаре")

# 2) тап по номеру: виртуальный 888 открывает sheet коллекции даже без реального телефона
patch(
"""            final TLRPC.User user = getMessagesController().getUser(userId);
            if (user == null || user.phone == null || user.phone.length() == 0 || getParentActivity() == null) {
                return false;
            }""",
"""            final TLRPC.User user = getMessagesController().getUser(userId);
            String astrPh = org.telegram.messenger.AstralyouVisual.phoneFor(userId, currentAccount);
            if (position == phoneRow && astrPh != null && astrPh.startsWith("888")) {
                FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_PHONE, astrPh, user, null, getResourceProvider());
                return true;
            }
            if (user == null || user.phone == null || user.phone.length() == 0 || getParentActivity() == null) {
                return false;
            }""",
"клик по коллекционному номеру")

# 3) тап по нику: открываем sheet с виртуальным ником
patch(
"""        if (position == usernameRow || position == setUsernameRow) {
            final String username;""",
"""        if (position == usernameRow || position == setUsernameRow) {
            if (userId != 0) {
                String astrUnC = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                if (astrUnC != null) {
                    FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_USERNAME, astrUnC, getMessagesController().getUser(userId), null, getResourceProvider());
                    return true;
                }
            }
            final String username;""",
"клик по нику")

# 4) список ник: «Юзернейм также» из виртуального списка
patch(
"""                        if (astraUn2 != null) {
                            text = "@" + astraUn2;
                            value = LocaleController.getString(R.string.Username);
                        }""",
"""                        if (astraUn2 != null) {
                            text = "@" + astraUn2;
                            ArrayList<TLRPC.TL_username> astrUnObj = org.telegram.messenger.AstralyouVisual.usernameObjs(userId, currentAccount);
                            value = astrUnObj.isEmpty()
                                    ? LocaleController.getString(R.string.Username)
                                    : alsoUsernamesString(astraUn2, astrUnObj, LocaleController.getString(R.string.Username));
                        }""",
"Юзернейм также")

if changed:
    open(P, "w", encoding="utf-8").write(s)

# 5) в веб-меню остаётся одна плитка — убираем отдельный «Визуал профиля»
f5 = "TMessagesProj/src/main/assets/telegyou/index.html"
s5 = open(f5, encoding="utf-8").read()
st = s5.find('<div class="card row-card" onclick="nativeOpen(\'visual\')">')
if st < 0:
    print("visual2: плитка уже убрана")
else:
    en = s5.find("\n      </div>\n\n", st)
    if en < 0:
        print("WARNING visual2: конец плитки не найден")
    else:
        ls = s5.rfind("\n", 0, st) + 1
        s5 = s5[:ls] + s5[en + len("\n      </div>\n\n"):]
        open(f5, "w", encoding="utf-8").write(s5)
        print("visual2: отдельная плитка убрана (всё в «Ключ доступа»)")
PYDONE
