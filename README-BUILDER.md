# Astralyou (Telegram 13.4.0): инструкция для сборщика

Проект собирается так: чистые исходники Telegram 13.4.0 + скрипты `mod/*.sh`, которые накладывают мод.
Править `ProfileActivity` и другие классы Telegram вручную не нужно: всё делают скрипты при сборке.

## Как собирать
1. Нужны: JDK 17, Android SDK (`ANDROID_HOME`), Python 3 + Pillow, git, zip, интернет.
2. Перед сборкой впишите `SUPABASE_URL` и `SUPABASE_ANON_KEY` в `mod/java/TelegyouBadgeAdmin.java` (см. `BUILD.md`).
3. Из корня проекта: `bash build-apk.sh` (ключи Telegram по умолчанию тестовые, свои: `APP_ID=... APP_HASH=... bash build-apk.sh`).
4. Результат: `out/Astralyou.apk`. Порядок строго такой, как в `BUILD.md`: библиотеки, затем `telegyou-mod.sh` и `telegyou-ui.sh` (они запускают `mod/*.sh` по номерам), затем Gradle.

## Что добавлено в этой версии (поверх существующего мода)
| Файл | Что делает |
|---|---|
| `mod/101-gram-card.sh` | Виртуальная карточка Gram в профиле. В `ProfileActivity` добавляется метод `displayedWalletCard()` и 3 правки вызовов `userInfo.wallet_card` (клик по плашке, `hasBalance`, сумма). Подменяется только баланс (nanoTON), адрес пустой, поэтому QR и отправка из этой карточки не открываются. |
| `mod/102-stars-balance.sh` | Визуальный баланс звёзд. Подменяется только отображаемое число в `StarsIntroActivity.updateBalance()` и `BalanceCloud.updateBalance()`. `StarsController`, реальный баланс, покупки и платежи не затрагиваются. Данные только локальные, на сервер не уходят. |
| `mod/java/AstralyouVisual.java` | Новые методы: `cardBalance`, `walletCard`, `setCardLocal`, `getSelfCard*`, `starsDisplay`, `starsAmount`, `starsShown`, `setStarsLocal`, `getSelfStars*`. В `selfJson` и `pull` добавлены поля `cardOn`, `cardBalance`. `clearSelf` сбрасывает карточку и звёзды. |
| `mod/java/TelegyouKeyFragment.java` | В блок «Как тебя видят другие» добавлены поля и кнопки: «Карточка Gram в профиле (баланс, TON)» и «Баланс звёзд (показ только у тебя)». Сохранение вместе с остальным визуалом, «Сбросить всё» сбрасывает и их. |

Всё гейтится активным ключом (`AstralyouLicense.has`).

## Что уже проверено (статически, без сборки)
- Скрипты `096`–`102` по очереди прогнаны на чистых `ProfileActivity`, `FragmentUsernameBottomSheet`, `MessagesController`, `BalanceCloud`, `StarsIntroActivity` из 13.4.0: все якоря найдены по одному разу, повторный запуск ничего не дублирует, баланс скобок не изменился.
- Сигнатуры, на которые опирается код, сверены с исходниками: `TL_wallet.card` (`balance`, `address`, `stickers`, `bg_nft_item`), `TL_stars.StarsAmount.ofStars(long)`, `AmountUtils.Amount.fromDecimal(long, Currency)`, `NotificationCenter.starBalanceUpdated`.

## Что НЕ проверено (сделайте при сборке)
1. Компиляция: в среде автора не было ни Android SDK, ни javac. Если Gradle выдаст ошибку, сначала смотрите логи скриптов: строки `WARNING ...: якорь не найден` означают, что патч не лёг.
2. Запуск на устройстве: карточка в своём профиле, баланс на экране «Звёзды», экран ввода в «Ключ доступа».
3. Сервер: `lg_visual_set` / `lg_visual_get` должны сохранять и отдавать новые поля `cardOn` (bool) и `cardBalance` (число, nanoTON) в JSON визуала. SQL этих функций в архиве нет, нужна проверка на вашей стороне: если таблица `lg_visual` хранит JSON целиком, ничего менять не надо; если колонки фиксированные, добавьте поля, иначе другие пользователи карточку не увидят (у владельца она всё равно работает локально). Карточка у других появляется со второго открытия профиля, как и остальной визуал.

## Что сознательно не реализовано
Симуляция отправки подарков и переводов (фальшивое списание звёзд и «успешная» отправка), история переводов и витрина подарков и NFT в профиле как своих. Эти части в проект не входят.
