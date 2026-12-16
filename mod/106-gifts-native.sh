#!/bin/bash
# Astralyou: подарки — убираем САМОДЕЯТЕЛЬНУЮ сетку, управление только из
# РОДНОГО sheet подарка (⋮ → «Astralyou · коллекция»): клон/надеть/закрепить/
# скрыть/продать/удалить. Таб «Подарки» и орбиты.Fill родные (см. 105/102).
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"
install("AstralyouGifts.java", B + "messenger/")

SH = B + "ui/Stars/StarGiftSheet.java"
h = open(SH, encoding="utf-8").read()
old = r'''            .addIf(getUniqueGift() != null, R.drawable.menu_gift, org.telegram.messenger.TelegyouLang.t("\u0412 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044e Astralyou"), () -> {
                String err = org.telegram.messenger.AstralyouGifts.addNative(currentAccount, UserConfig.getInstance(currentAccount).getClientUserId(), getUniqueGift(), 0);
                if (getBulletinFactory() != null) {
                    getBulletinFactory().createSimpleBulletin(R.raw.contact_check, err == null ? org.telegram.messenger.TelegyouLang.t("\u041f\u043e\u0434\u0430\u0440\u043e\u043a \u0432 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438") : err).show();
                }
            })'''
new = r'''            .addIf(getUniqueGift() != null, R.drawable.menu_gift, org.telegram.messenger.TelegyouLang.t("Astralyou \u00b7 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f"), () -> {
                org.telegram.messenger.AstralyouGifts.manage(getContext(), currentAccount, getUniqueGift(), () -> {
                    try {
                        org.telegram.ui.Stars.StarsController.getInstance(currentAccount).invalidateProfileGifts(dialogId);
                    } catch (Throwable ignored) {
                    }
                    if (getBulletinFactory() != null) {
                        getBulletinFactory().createSimpleBulletin(R.raw.contact_check, org.telegram.messenger.TelegyouLang.t("\u0413\u043e\u0442\u043e\u0432\u043e")).show();
                    }
                });
            })'''
if new.splitlines()[0] in h:
    print("sheet: уже переведён на manage")
elif old in h:
    h = h.replace(old, new, 1)
    open(SH, "w", encoding="utf-8").write(h)
    print("sheet: пункт переведён на manage (_clone/update/invalidate/tab refresh)")
else:
    print("WARNING sheet: старый пункт не найден (102 не оставил блок?)")

KF = B + "ui/TelegyouKeyFragment.java"
k = open(KF, encoding="utf-8").read()
b1 = '''        int gc = AstralyouGifts.list(uid, currentAccount).size();
        vc.addView(btn(c, "🎁 " + TelegyouLang.t("Мои подарки") + (gc > 0 ? "  ×" + gc : ""), false, v -> presentFragment(new AstralyouGiftsFragment(uid, true))), mgn(0, 0, 0, 8));
'''
bl = "        int gc = AstralyouGifts.list(uid, currentAccount).size();\n"
b2 = '        vc.addView(btn(c, "\U0001f381 " + TelegyouLang.t("Мои подарки")'
if "AstralyouGiftsFragment" not in k:
    print("key: кнопки и так нет")
else:
    i = k.find(bl)
    if i < 0:
        print("WARNING key: блок кнопки не найден")
    else:
        j = k.find("\n", k.find("vc.addView(btn(c,", i)) + 1
        k = k[:i] + k[j + 1:] if j > 0 else k[:i]
        open(KF, "w", encoding="utf-8").write(k)
        print("key: кнопка «Мои подарки» убрана (управление — из карточки дара)")
PYDONE
