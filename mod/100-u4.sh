#!/bin/bash
# Astralyou u4: свой номер (numberRow) тоже синий и с карточкой; у наблюдателя
# полный список ников; цена TON у ника в карточке; клик номер/ник с ценой.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

install("AstralyouVisual.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("u4: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING u4: якорь не найден (" + name + ")=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("u4: " + name)

# 1) наблюдатель: список «Юзернейм также» из вирт. ников
patch(
'''                            value = LocaleController.getString(R.string.Username);
                            String astraUn = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                            if (astraUn != null) {
                                username = astraUn;
                            }''',
'''                            value = LocaleController.getString(R.string.Username);
                            String astraUn = org.telegram.messenger.AstralyouVisual.usernameFor(userId, currentAccount);
                            if (astraUn != null) {
                                username = astraUn;
                                ArrayList<TLRPC.TL_username> astrUl = org.telegram.messenger.AstralyouVisual.usernameObjs(userId, currentAccount);
                                if (!astrUl.isEmpty()) {
                                    usernames = astrUl;
                                }
                            }''',
"список ников у наблюдателя")

# 2) СВОЙ номер (numberRow): подмена + синий целиком блоком
patch(
'''                    } else if (position == numberRow) {
                        TLRPC.User user = UserConfig.getInstance(currentAccount).getCurrentUser();
                        String value;
                        if (user != null && user.phone != null && user.phone.length() != 0) {
                            value = PhoneFormat.getInstance().format("+" + user.phone);
                        } else {
                            value = LocaleController.getString(R.string.NumberUnknown);
                        }
                        detailCell.setTextAndValue(value, LocaleController.getString(R.string.TapToChangePhone), true);''',
'''                    } else if (position == numberRow) {
                        TLRPC.User user = UserConfig.getInstance(currentAccount).getCurrentUser();
                        CharSequence aValue;
                        String astraPhoneN = org.telegram.messenger.AstralyouVisual.phoneFor(UserConfig.getInstance(currentAccount).getClientUserId(), currentAccount);
                        if (astraPhoneN != null) {
                            aValue = org.telegram.messenger.AstralyouVisual.mark(PhoneFormat.getInstance().format("+" + astraPhoneN), org.telegram.messenger.AstralyouVisual.LINK_BLUE);
                        } else if (user != null && user.phone != null && user.phone.length() != 0) {
                            aValue = PhoneFormat.getInstance().format("+" + user.phone);
                        } else {
                            aValue = LocaleController.getString(R.string.NumberUnknown);
                        }
                        detailCell.setTextAndValue(aValue, LocaleController.getString(R.string.TapToChangePhone), true);''',
"свой номер синий")

# 3) клик номер: и phoneRow, и numberRow
patch(
"            if (position == phoneRow && astrPh != null && astrPh.startsWith(\"888\")) {",
"            if ((position == phoneRow || position == numberRow) && astrPh != null && astrPh.startsWith(\"888\")) {",
"клик номера и для numberRow")

# 4) цена в карточке ника
patch(
'''org.telegram.messenger.AstralyouVisual.collectible("https://fragment.com/username#" + astrUnC, 0)''',
'''org.telegram.messenger.AstralyouVisual.collectible("https://fragment.com/username#" + astrUnC, org.telegram.messenger.AstralyouVisual.usernamePrice(userId, currentAccount, astrUnC))''',
"цена ника в карточке")

if changed:
    open(P, "w", encoding="utf-8").write(s)
PYDONE
