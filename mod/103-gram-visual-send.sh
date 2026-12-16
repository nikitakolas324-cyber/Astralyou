#!/bin/bash
# Подключает локальную визуальную отправку Gram к виртуальной карточке профиля.
set -e
python3 <<'PY'
from pathlib import Path
base = Path('TMessagesProj/src/main/java/org/telegram/')
source = Path('mod/java/AstralyouGramVisualSend.java')
target = base / 'ui/Wallet/AstralyouGramVisualSend.java'
target.parent.mkdir(parents=True, exist_ok=True)
if not source.exists():
    raise SystemExit('ERROR: mod/java/AstralyouGramVisualSend.java не найден')
target.write_text(source.read_text(encoding='utf-8'), encoding='utf-8')

p = base / 'ui/Wallet/ProfileWalletCardDialog.java'
s = p.read_text(encoding='utf-8')
# Виртуальная карточка — только своя карточка без адреса, активная в визуальном слое.
old = '    private final boolean isSelf;'
new = old + '\n    private final long visualUserId;\n    private final boolean isVirtualGramCard;'
if new not in s:
    if s.count(old) != 1: raise SystemExit('ERROR: не найден якорь isSelf')
    s = s.replace(old, new, 1)

init = '        this.profileCard = profileCard;'
init_new = init + '\n        this.visualUserId = user == null ? 0L : user.id;'
if init_new not in s:
    if s.count(init) != 1: raise SystemExit('ERROR: не найден якорь profileCard')
    s = s.replace(init, init_new, 1)

old = '        isSelf = user != null && user.id == UserConfig.getInstance(fragment.getCurrentAccount()).getClientUserId();'
new = old + '\n        isVirtualGramCard = isSelf && TextUtils.isEmpty(profileCard.address)\n                && org.telegram.messenger.AstralyouVisual.cardBalance(visualUserId, fragment.getCurrentAccount()) >= 0;'
if new not in s:
    if s.count(old) != 1: raise SystemExit('ERROR: не найден якорь инициализации isSelf')
    s = s.replace(old, new, 1)

old = '        final String buttonText = getString(isSelf ? R.string.WalletOpenMyMoney : showSendMoney ? R.string.WalletSendMoney : R.string.HowDoesItWork);'
new = '        final String buttonText = isVirtualGramCard ? "Отправить Gram" : getString(isSelf ? R.string.WalletOpenMyMoney : showSendMoney ? R.string.WalletSendMoney : R.string.HowDoesItWork);'
if new not in s:
    if s.count(old) != 1: raise SystemExit('ERROR: не найден якорь текста кнопки')
    s = s.replace(old, new, 1)

old = '            if (isSelf) {\n                afterDismiss = () -> fragment.presentFragment(new WalletActivity());'
new = '            if (isVirtualGramCard) {\n                afterDismiss = () -> AstralyouGramVisualSend.show(fragment.getContext(), fragment.getCurrentAccount(), visualUserId);\n            } else if (isSelf) {\n                afterDismiss = () -> fragment.presentFragment(new WalletActivity());'
if new not in s:
    if s.count(old) != 1: raise SystemExit('ERROR: не найден якорь действия кнопки')
    s = s.replace(old, new, 1)
p.write_text(s, encoding='utf-8')
print('103-gram-visual-send: готово')
PY
