#!/bin/bash
# Astralyou: отправка Gram также из ЧУЖОЙ виртуальной карточки (профиль наблюдателя).
# Диалог ProfileWalletCardDialog: виртуальной считается карточка с пустым адресом и unserer
# серверной карточкой у владельца; кнопка ведёт в showFlow (предзаполнен получатель).
python3 <<'PYDONE'
from pathlib import Path

P = "TMessagesProj/src/main/java/org/telegram/"
p = Path(P + "ui/Wallet/ProfileWalletCardDialog.java")
s = p.read_text(encoding="utf-8")
changed = False

def patch(old, new, name):
    global s, changed
    if new in s:
        print("gram-peer: " + name + " — уже стоит")
        return
    if s.count(old) != 1:
        print("WARNING gram-peer: якорь не найден (" + name + "), совпадений=" + str(s.count(old)))
        return
    s = s.replace(old, new, 1)
    changed = True
    print("gram-peer: " + name + " — готово")

# 1) карточка виртуальная и у себя, и у наблюдателя (адрес пустой + серверный баланс)
patch(
"""        isVirtualGramCard = isSelf && TextUtils.isEmpty(profileCard.address)
                && org.telegram.messenger.AstralyouVisual.cardBalance(visualUserId, fragment.getCurrentAccount()) >= 0;""",
"""        isVirtualGramCard = TextUtils.isEmpty(profileCard.address)
                && org.telegram.messenger.AstralyouVisual.cardBalance(visualUserId, fragment.getCurrentAccount()) >= 0;""",
"виртуальность для чужого профиля")

# 2) единая точка входа
patch(
"""                afterDismiss = () -> AstralyouGramVisualSend.show(fragment.getContext(), fragment.getCurrentAccount(), visualUserId);""",
"""                afterDismiss = () -> AstralyouGramVisualSend.showFlow(fragment.getContext(), fragment.getCurrentAccount(), visualUserId, isSelf);""",
"showFlow")

if changed:
    p.write_text(s, encoding="utf-8")
print("105-gram-peer-send: готово")
PYDONE
chmod +x /workspace/0238c8a7-ebc3-4fcb-98c1-dafb75257c95/work/PUSH/repo/mod/105-gram-peer-send.sh
