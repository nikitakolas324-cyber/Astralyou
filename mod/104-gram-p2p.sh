#!/bin/bash
# Astralyou: P2P визуального Gram через сервер (списание у отправителя, зачисление получателю).
# Серверные функции: lg_gram_send / lg_visual_set(p_delta) / lg_gram_log (SQL см. server/gram.sql).
# Клиент: обновлённые mod/java/AstralyouVisual.java и mod/java/AstralyouGramVisualSend.java.
python3 <<'PYDONE'
from pathlib import Path
import shutil

P = "TMessagesProj/src/main/java/org/telegram/"

shutil.copy("mod/java/AstralyouVisual.java", P + "messenger/AstralyouVisual.java")

src = Path("mod/java/AstralyouGramVisualSend.java")
dst = Path(P + "ui/Wallet/AstralyouGramVisualSend.java")
dst.parent.mkdir(parents=True, exist_ok=True)
shutil.copy(src, dst)

s = Path(P + "ui/ProfileActivity.java").read_text(encoding="utf-8")
if "org.telegram.messenger.AstralyouVisual.walletCard(" not in s:
    print("WARNING gram-p2p: walletCard не найден в ProfileActivity (мод 101 не наложен?)")
else:
    print("gram-p2p: sync серверного баланса работает через walletCard (мод 095/101)")

print("104-gram-p2p: готово")
PYDONE
