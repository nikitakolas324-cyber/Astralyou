#!/bin/bash
# Astralyou: подарки «как у UpGiw» — родной блок ProfileGiftsView получает
# настоящие сериализованные TL_starGiftUnique (сохраняются с реального экрана
# дара: кнопка «В коллекцию Astralyou»), т.е. настоящая 3D-анимация, серийник
# и цвета, а не эмодзи-заглушки.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"
install("AstralyouGifts.java", B + "messenger/")

V = B + "ui/Stars/ProfileGiftsView.java"
v = open(V, encoding="utf-8").read()
anchor = '''        list = StarsController.getInstance(currentAccount).getProfileGiftsList(dialogId);'''
if "AstralyouGifts.natives" in v:
    print("native: в ProfileGiftsView уже")
elif v.count(anchor) != 1:
    print("WARNING native: якорь view =", v.count(anchor))
else:
    v = v.replace(anchor, anchor + '''
        try {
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
        }''', 1)
    open(V, "w", encoding="utf-8").write(v)
    print("native: блок профиля")

SH = B + "ui/Stars/StarGiftSheet.java"
h = open(SH, encoding="utf-8").read()
a2 = '''        final ItemOptions options = ItemOptions.makeOptions(container, resourcesProvider, btn)'''
if "AstralyouGifts" in h:
    print("native: кнопка уже")
elif h.count(a2) != 1:
    print("WARNING native: якорь листа =", h.count(a2))
else:
    ins = a2 + '''
            .addIf(getUniqueGift() != null, R.drawable.menu_gift, org.telegram.messenger.TelegyouLang.t("\\u0412 \\u043a\\u043e\\u043b\\u043b\\u0435\\u043a\\u0446\\u0438\\u044e Astralyou"), () -> {
                String err = org.telegram.messenger.AstralyouGifts.addNative(currentAccount, UserConfig.getInstance(currentAccount).getClientUserId(), getUniqueGift(), 0);
                if (getBulletinFactory() != null) {
                    getBulletinFactory().createSimpleBulletin(R.raw.contact_check, err == null ? org.telegram.messenger.TelegyouLang.t("\\u041f\\u043e\\u0434\\u0430\\u0440\\u043e\\u043a \\u0432 \\u043a\\u043e\\u043b\\u043b\\u0435\\u043a\\u0446\\u0438\\u0438") : err).show();
                }
            })'''
    h = h.replace(a2, ins, 1)
    open(SH, "w", encoding="utf-8").write(h)
    print("native: кнопка в реальном sheet дара")
PYDONE
