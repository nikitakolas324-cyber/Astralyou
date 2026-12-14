#!/bin/bash
# Astralyou: лицензия (ключ на 24 часа выдаёт Telegram-бот license-bot).
# Порт схемы UpGiw (r.c/r.o): активация по ключу, привязка к устройству,
# серверное время против переключения часов, возможность удалённой блокировки.
# Сервер — тот же Supabase, что и бейджи: RPC lg_activate / lg_status / lg_issue.
python3 - <<'PYEOF'
import re, sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

# 1) классы мода
install("AstralyouLicense.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

# 2) плитка «Ключ доступа» на странице мода (перед «Меню разработчика»)
f = B + "ui/TelegyouSettingsFragment.java"
s = open(f, encoding="utf-8").read()
if "TelegyouKeyFragment" in s:
    print("license: плитка уже есть")
else:
    m = re.search(r'[ \t]*View developer = tile\(c, TelegyouUi\.DASH,.*\n', s)
    if not m:
        print("WARNING license: плитка разработчика не найдена")
    else:
        add = to_ascii('''        View lic = tile(c, TelegyouUi.KEY, "Ключ доступа", "Активация и остаток", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouKeyFragment());
            }
        });
        list.addView(lic, TelegyouUi.matchWrap());

''')
        s = s.replace(m.group(0), add + m.group(0), 1)
        open(f, "w", encoding="utf-8").write(s)
        print("license: плитка добавлена")

# 3) фоновая сверка статуса при старте приложения
f2 = B + "messenger/ApplicationLoader.java"
s2 = open(f2, encoding="utf-8").read()
if "AstralyouLicense" in s2:
    print("license: сверка уже подключена")
else:
    a2 = "NativeLoader.initNativeLibs(ApplicationLoader.applicationContext);"
    core = s2.index("public static void postInitApplication()") if "public static void postInitApplication()" in s2 else -1
    i2 = s2.find(a2, core) if core >= 0 else -1
    if i2 < 0:
        print("WARNING license: старт приложения не найден")
    else:
        s2 = s2[:i2 + len(a2)] + "\n        org.telegram.messenger.AstralyouLicense.refresh();\n        org.telegram.messenger.AstralyouLicense.startTimer();" + s2[i2 + len(a2):]
        open(f2, "w", encoding="utf-8").write(s2)
        print("license: сверка подключена")
PYEOF
