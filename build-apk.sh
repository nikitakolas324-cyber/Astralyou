#!/bin/bash
# Astralyou: полная сборка APK без GitHub Actions. Запускать из корня проекта.
# Нужно: JDK 17, Android SDK (переменная ANDROID_HOME), Python 3 с Pillow, git, zip, интернет.
# Свои ключи Telegram: APP_ID=... APP_HASH=... bash build-apk.sh (по умолчанию тестовые из исходника).
set -e
cd "$(dirname "$0")"
APP_ID="${APP_ID:-4}"
APP_HASH="${APP_HASH:-014b35b6184100b085b0d0572f9b5103}"

echo "== 1/5 ключи"
printf '%s = %s\n' "APP_ID" "$APP_ID" "APP_HASH" "$APP_HASH" > API_KEYS
F=TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java
sed -i "s/APP_ID = [0-9]*;/APP_ID = $APP_ID;/" "$F"
sed -i "s/APP_HASH = \"[0-9a-f]*\";/APP_HASH = \"$APP_HASH\";/" "$F"

echo "== 2/5 внешние библиотеки"
[ -n "$SKIP_FETCH" ] || bash fetch-submodules.sh

echo "== 3/5 мод Astralyou"
python3 -c "import PIL" 2>/dev/null || python3 -m pip install --break-system-packages Pillow 2>/dev/null || python3 -m pip install Pillow
bash telegyou-mod.sh && bash telegyou-ui.sh

echo "== 4/5 название приложения"
for f in $(grep -rl --include=strings.xml 'name="AppName' TMessagesProj TMessagesProj_App 2>/dev/null); do
  sed -i 's|\(<string name="AppName[A-Za-z]*"[^>]*>\)[^<]*\(</string>\)|\1Astralyou\2|' "$f"
done
[ -n "$SKIP_GRADLE" ] && { echo "Подготовка готова, Gradle пропущен (SKIP_GRADLE)."; exit 0; }

echo "== 5/5 сборка APK"
SDKM="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
if [ -x "$SDKM" ]; then
  NDK=$(grep -E "^\s*ndkVersion" TMessagesProj/build.gradle | head -1 | grep -oE "[0-9]+\.[0-9]+\.[0-9]+" || true)
  yes | "$SDKM" --licenses > /dev/null || true
  [ -n "$NDK" ] && "$SDKM" "ndk;$NDK"
fi
chmod +x gradlew
./gradlew --no-daemon --max-workers=2 -Dorg.gradle.jvmargs="-Xmx6g -XX:MaxMetaspaceSize=1g" assembleAfatDebug
mkdir -p out
APK=$(ls TMessagesProj_App/build/outputs/apk/afat/debug/*.apk | head -1)
cp "$APK" out/Astralyou.apk
echo "ГОТОВО: out/Astralyou.apk"
