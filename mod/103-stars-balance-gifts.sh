#!/bin/bash
# Astralyou: визуальный баланс звёзд на значке в магазине подарков и на маркете
# (ResaleGiftsFragment.BalancePill — общий для GiftSheet и маркета).
# Меняется только отображаемое число; покупки и реальный баланс не трогаются.
python3 <<'PYDONE'
P = "TMessagesProj/src/main/java/org/telegram/ui/Gifts/ResaleGiftsFragment.java"
s = open(P, encoding="utf-8").read()
old = """            final long balance = c.getBalance().amount; // loads it when not yet"""
new = """            final long balance = org.telegram.messenger.AstralyouVisual.starsShown(currentAccount, c.getBalance()).amount; // loads it when not yet"""
if new in s:
    print("stars-gifts: значок баланса — уже стоит")
elif s.count(old) != 1:
    print("WARNING stars-gifts: якорь не найден, совпадений=" + str(s.count(old)))
else:
    open(P, "w", encoding="utf-8").write(s.replace(old, new, 1))
    print("stars-gifts: значок баланса — готово")
PYDONE
