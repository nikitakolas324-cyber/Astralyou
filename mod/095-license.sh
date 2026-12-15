#!/bin/bash
# Astralyou: лицензия (ключ на 24 часа выдаёт Telegram-бот license-bot).
# Порт схемы UpGiw (r.c/r.o): активация по ключу, привязка к устройству,
# серверное время против переключения часов, возможность удалённой блокировки.
# Сервер — тот же Supabase, что и бейджи: RPC lg_activate / lg_status / lg_issue.
python3 <<'PYEOF'
import re, sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"

# 1) классы мода
install("AstralyouLicense.java", B + "messenger/")
install("TelegyouKeyFragment.java", B + "ui/")

# 2) плитка «Ключ доступа» на нативной странице мода (запасной вход)
f = B + "ui/TelegyouSettingsFragment.java"
s = open(f, encoding="utf-8").read()
if "TelegyouKeyFragment" in s:
    print("license: плитка нативная уже есть")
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
        print("license: плитка нативная добавлена")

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

# 4) заметная плитка «Ключ доступа» в веб-меню настроек (видна всем)
f3 = "TMessagesProj/src/main/assets/telegyou/index.html"
s3 = open(f3, encoding="utf-8").read()
a3 = "      <div class=\"card row-card\" onclick=\"nativeOpen('plugins')\">"
if "nativeOpen('key')" in s3:
    print("license: плитка в веб-меню уже есть")
elif s3.count(a3) != 1:
    print("WARNING license: веб-меню не найдено")
else:
    add3 = ("      <div class=\"card row-card\" onclick=\"nativeOpen('key')\" style=\"border:1px solid rgba(122,162,247,.35)\">\n"
            "        <div class=\"icon-badge\" style=\"margin:0;background:linear-gradient(135deg,#2f7df0,#7aa2f7)\">\n"
            "          <svg width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><circle cx=\"8\" cy=\"14\" r=\"4.2\"/><path d=\"M11.2,12.2 L20,12 L20,15 L17.5,15 L17.5,17.5 L14.8,17.5 L14.8,15 L13,15\"/></svg>\n"
            "        </div>\n"
            "        <div><div class=\"tile-title\">Ключ доступа</div><p class=\"subtext\">Активация и остаток</p></div>\n"
            "      </div>\n\n") + a3
    s3 = s3.replace(a3, add3, 1)
    open(f3, "w", encoding="utf-8").write(s3)
    print("license: плитка в веб-меню добавлена")

# 5) маршрут nativeOpen('key') -> экран лицензии
f4 = B + "ui/TelegyouWebFragment.java"
s4 = open(f4, encoding="utf-8").read()
a4 = "                } else if (\"badges\".equals(page)) {"
if "TelegyouKeyFragment" in s4:
    print("license: маршрут уже есть")
elif s4.count(a4) != 1:
    print("WARNING license: маршрут не добавлен")
else:
    s4 = s4.replace(a4, "                } else if (\"key\".equals(page)) {\n                    presentFragment(new TelegyouKeyFragment());\n" + a4, 1)
    open(f4, "w", encoding="utf-8").write(s4)
    print("license: маршрут добавлен")
PYEOF
