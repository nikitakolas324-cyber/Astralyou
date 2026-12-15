#!/bin/bash
# Astralyou: UX v3 — чипсы ников, синий коллекционный номер с карточкой и ценой TON,
# premium-флаг ставится и при одиночном putUser (перестал «слетать» между вкладками).
python3 <<'PYDONE'
import re, sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

# 0) обновлённые классы
install("AstralyouVisual.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("ux3: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING ux3: якорь не найден (" + name + ")=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("ux3: " + name)

# 1) тап по нику: нормальная карточка вместо null-info
patch(
'''                String astrUnC = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                if (astrUnC != null) {
                    FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_USERNAME, astrUnC, getMessagesController().getUser(userId), null, getResourceProvider());
                    return true;
                }''',
'''                String astrUnC = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                if (astrUnC != null) {
                    FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_USERNAME, astrUnC, getMessagesController().getUser(userId), org.telegram.messenger.AstralyouVisual.collectible("https://fragment.com/username#" + astrUnC, 0), getResourceProvider());
                    return true;
                }''',
"клик-ник: карточка")

# 2) тап по номеру: карточка коллекционки с ценой TON
patch(
'''            String astrPh = org.telegram.messenger.AstralyouVisual.phoneFor(userId, currentAccount);
            if (position == phoneRow && astrPh != null && astrPh.startsWith("888")) {
                FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_PHONE, astrPh, user, null, getResourceProvider());
                return true;
            }''',
'''            String astrPh = org.telegram.messenger.AstralyouVisual.phoneFor(userId, currentAccount);
            if (position == phoneRow && astrPh != null && astrPh.startsWith("888")) {
                FragmentUsernameBottomSheet.open(getContext(), FragmentUsernameBottomSheet.TYPE_PHONE, astrPh, user, org.telegram.messenger.AstralyouVisual.collectible("https://fragment.com/phone?tg=" + astrPh, org.telegram.messenger.AstralyouVisual.numberPrice(userId, currentAccount)), getResourceProvider());
                return true;
            }''',
"клик-номер: карточка+TON")

# 3) коллекционный номер — синий, как ссылка
patch(
"                        detailCell.setTextAndValue(text, LocaleController.getString(isFragmentPhoneNumber ? R.string.AnonymousNumber : R.string.PhoneMobile), false);",
"                        detailCell.setTextAndValue(astraPhone != null ? org.telegram.messenger.AstralyouVisual.mark(text, org.telegram.messenger.AstralyouVisual.LINK_BLUE) : text, LocaleController.getString(isFragmentPhoneNumber ? R.string.AnonymousNumber : R.string.PhoneMobile), false);",
"номер синим")

if changed:
    open(P, "w", encoding="utf-8").write(s)

# 4) одиночный putUser тоже навешивает флаг (иначе звезда слетает после更新的 юзера)
MC = B + "messenger/MessagesController.java"
m = open(MC, encoding="utf-8").read()
anchor = '''    public boolean putUser(TLRPC.User user, boolean fromCache, boolean force) {
        if (user == null) {
            return false;
        }
        fromCache = fromCache && user.id / 1000 != 333 && user.id != 777000;'''
if "astralyou_single_flag" in m:
    print("ux3: putUser уже hook-нут")
elif m.count(anchor) != 1:
    print("WARNING ux3: putUser якорь=" + str(m.count(anchor)))
else:
    m = m.replace(anchor, anchor + '''
        // astralyou_single_flag
        try {
            if (org.telegram.messenger.AstralyouLicense.has(ApplicationLoader.applicationContext)) {
                android.content.SharedPreferences vsp = ApplicationLoader.applicationContext.getSharedPreferences("astralyou_visual", android.content.Context.MODE_PRIVATE);
                if (!fromCache) {
                    vsp.edit().putBoolean("real_" + user.id, user.premium).apply();
                }
                if (org.telegram.messenger.AstralyouVisual.previewPremium(user.id, currentAccount)) {
                    user.premium = true;
                } else {
                    user.premium = vsp.getBoolean("real_" + user.id, user.premium);
                }
            }
        } catch (Throwable ignored) {
        }''', 1)
    open(MC, "w", encoding="utf-8").write(m)
    print("ux3: putUser hook")
PYDONE
