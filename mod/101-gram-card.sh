#!/bin/bash
# Astralyou: виртуальная карточка Gram в профиле (порт displayedWalletCard из UpGiw, для 13.4.0).
# Подменяется ТОЛЬКО отображаемый баланс (nanoTON); адрес пустой, поэтому ни QR, ни экран
# отправки не открываются. Данные локально + синк через lg_visual_*, гейт — активный ключ.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/"

install("AstralyouVisual.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

P = B + "ui/ProfileActivity.java"
s = open(P, encoding="utf-8").read()
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("gramcard: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING gramcard: якорь не найден (" + name + "), совпадений=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("gramcard: " + name + " — готово")

# 1) метод displayedWalletCard (после поля hasBalance)
patch(
"""    private boolean hasBalance;
""",
"""    private boolean hasBalance;

    private org.telegram.tgnet.tl.TL_wallet.card displayedWalletCard() {
        org.telegram.tgnet.tl.TL_wallet.card real = userInfo == null ? null : userInfo.wallet_card;
        org.telegram.tgnet.tl.TL_wallet.card virtual = org.telegram.messenger.AstralyouVisual.walletCard(userId, currentAccount, real);
        return virtual != null ? virtual : real;
    }
""",
"метод displayedWalletCard")

# 2) тап по плашке баланса
patch(
"""                if (userInfo != null && userInfo.wallet_card != null && getParentActivity() != null) {
                    showDialog(new ProfileWalletCardDialog(this, balanceView,
                            getMessagesController().getUser(userId), userInfo.wallet_card));
                }""",
"""                org.telegram.tgnet.tl.TL_wallet.card shownCard = displayedWalletCard();
                if (shownCard != null && getParentActivity() != null) {
                    showDialog(new ProfileWalletCardDialog(this, balanceView,
                            getMessagesController().getUser(userId), shownCard));
                }""",
"клик по балансу")

# 3) показывать ли плашку
patch(
"""        hasBalance = userId != 0 && userInfo != null && userInfo.wallet_card != null
                && (imageUpdater == null || myProfile);""",
"""        hasBalance = userId != 0 && userInfo != null && displayedWalletCard() != null
                && (imageUpdater == null || myProfile);""",
"hasBalance")

# 4) сумма на плашке
patch(
"""                balanceView.setBalance(userInfo.wallet_card.balance);""",
"""                org.telegram.tgnet.tl.TL_wallet.card shownBalanceCard = displayedWalletCard();
                if (shownBalanceCard != null) {
                    balanceView.setBalance(shownBalanceCard.balance);
                }""",
"сумма")

if changed:
    open(P, "w", encoding="utf-8").write(s)
PYDONE
