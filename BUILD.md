# Сборка Astralyou без GitHub (для нейросети или вручную)

1. Нужны: JDK 17, Android SDK (ANDROID_HOME), Python 3 + Pillow, git, zip, интернет.
2. Из корня проекта: `bash build-apk.sh`
   - ключи Telegram уже стоят тестовые (APP_ID=4); свои: `APP_ID=... APP_HASH=... bash build-apk.sh`
   - скрипт сам скачает 27 внешних библиотек (`submodules.lock`), применит мод, переименует приложение и соберёт APK.
3. Результат: `out/Astralyou.apk`. Сборка тяжёлая: ~10 ГБ места, 8+ ГБ памяти, 30–60 минут.

Важно: порядок строго такой (библиотеки, потом `telegyou-mod.sh` и `telegyou-ui.sh`, потом Gradle).
Не запускать Gradle на «голых» исходниках: без мода не будет ни бренда, ни бейджей.
Перед сборкой впишите `SUPABASE_URL` и `SUPABASE_ANON_KEY` в `mod/java/TelegyouBadgeAdmin.java`.

# Building Astralyou without GitHub
Run `bash build-apk.sh` from the repo root (JDK 17, Android SDK, Python 3 + Pillow, git, internet needed).
It fetches the 27 native libraries pinned in `submodules.lock`, applies the mod scripts, renames the app and runs
`assembleAfatDebug`. Output: `out/Astralyou.apk`. Test Telegram keys (APP_ID=4) are preset.
