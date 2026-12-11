# Бейджи Telegyou на своём Supabase

## 1. Проект
1. https://supabase.com -> New project (запомните пароль БД, он не понадобится приложению).
2. Authentication -> Sign In / Providers -> Email: выключите **Allow new users to sign up**
   (никто посторонний не сможет создать аккаунт).
3. Authentication -> Users -> **Add user -> Create new user**: ваш email + пароль,
   отметьте Auto Confirm User. Скопируйте **User UID** созданного пользователя.

## 2. База и права
SQL Editor -> вставьте `setup.sql`, замените все `OWNER_UUID_HERE` на ваш User UID -> Run.

## 3. Файлы
Storage -> бакет **telegyou** (создан скриптом) -> загрузите:
- `badges.json` из корня репозитория (в корень бакета);
- папку `badges/` целиком (png/svg) -> путь в бакете `badges/owner.png` и т.д.

Проверьте в браузере: `https://<ref>.supabase.co/storage/v1/object/public/telegyou/badges.json`
должен открыться.

## 4. Ключи в приложение
Project Settings -> API:
- **Project URL** -> `SUPABASE_URL` в `mod/java/TelegyouBadgeAdmin.java`
- **anon public key** -> `SUPABASE_ANON_KEY` там же

anon-ключ публичный по замыслу Supabase, его можно хранить в коде.
**service_role ключ в приложение и в репозиторий не кладите никогда.**

Также замените `OWNER_ID` в том же файле на **свой Telegram ID**: панель открывается только ему.
В `badges.json` в разделе `users` вместо чужих ID впишите свои.

## 5. Замените файлы в репозитории
- `mod/java/TelegyouBadgeAdmin.java`
- `mod/014-owner-badges.sh`

## 6. Как пользоваться
В приложении: панель владельца -> email и пароль -> Войти -> выдача бейджей.
Изменения увидят остальные в течение 30 минут (или после перезапуска).

## Что осталось на GitHub
`quests.json` и плагины по-прежнему берутся из репозитория faermeng-design/Telegyou
(`TelegyouQuests`, `TelegyouPlugins`). Если нужно, их можно перенести так же.

## 7. Веб-панель (admin/index.html)
Страница для выдачи бейджей из браузера: вход по логину и паролю, поиск по ID, выбор бейджа.
Впишите `url`, `key` и `email` в начале скрипта (`const CFG`), создайте в Supabase пользователя с этим email
и паролем владельца и откройте файл со своего хостинга. Без ключей страница работает в демо-режиме.
