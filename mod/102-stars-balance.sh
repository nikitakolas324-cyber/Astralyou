#!/bin/bash
# Astralyou: визуальный баланс звёзд (только у себя, только на экранах).
# Подменяется ОТОБРАЖАЕМОЕ число в BalanceCloud и на экране «Звёзды»; StarsController,
# реальный баланс, покупки и платежи не трогаются. Гейт — активный ключ.
python3 <<'PYDONE'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/"

install("AstralyouVisual.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

def patch_file(path, pairs):
    s = open(path, encoding="utf-8").read()
    changed = False
    for old, new, name in pairs:
        if new in s:
            print("stars: " + name + " — уже стоит")
            continue
        if s.count(old) != 1:
            print("WARNING stars: якорь не найден (" + name + "), совпадений=" + str(s.count(old)))
            continue
        s = s.replace(old, new, 1)
        changed = True
        print("stars: " + name + " — готово")
    if changed:
        open(path, "w", encoding="utf-8").write(s)

patch_file(B + "ui/Stars/StarsIntroActivity.java", [(
"""        sb.append(formatStarsAmount(s.getBalance(), 0.66f, ' '));""",
"""        sb.append(formatStarsAmount(org.telegram.messenger.AstralyouVisual.starsShown(currentAccount, s.getBalance()), 0.66f, ' '));""",
"экран Звёзды")])

patch_file(B + "ui/Stars/BalanceCloud.java", [
("""        final AmountUtils.Amount balance = walletBalance || walletTon && currency == AmountUtils.Currency.TON ?""",
"""        final AmountUtils.Amount balance = org.telegram.messenger.AstralyouVisual.starsAmount(currentAccount, currency, walletBalance || walletTon && currency == AmountUtils.Currency.TON, walletBalance || walletTon && currency == AmountUtils.Currency.TON ?""",
 "BalanceCloud (начало)"),
("""            StarsController.getInstance(currentAccount, currency).getBalanceAmount();""",
"""            StarsController.getInstance(currentAccount, currency).getBalanceAmount());""",
 "BalanceCloud (конец)"),
])
PYDONE
