#!/bin/bash
# Astralyou: проверка и получение обновлений приложения отключены.
python3 - <<'PY'
J = "TMessagesProj/src/main/java/org/telegram/"

def patch(p, old, new, name):
    s = open(p, encoding="utf-8").read()
    if new in s:
        print("updates:", name, "- уже отключено")
        return
    if s.count(old) != 1:
        print("WARNING updates:", name, "- место не найдено или не единственное:", s.count(old))
        return
    open(p, "w", encoding="utf-8").write(s.replace(old, new, 1))
    print("updates:", name, "- ок")

stop = "        if (true) {\n            return;\n        }\n"
a = "    public void checkAppUpdate(boolean force, Browser.Progress progress) {\n"
patch(J + "ui/LaunchActivity.java", a, a + stop, "LaunchActivity.checkAppUpdate")
b = "    public static void checkForUpdates() {\n"
patch(J + "messenger/ApplicationLoader.java", b, b + stop, "ApplicationLoader.checkForUpdates")
patch(J + "messenger/BuildVars.java", "public static boolean CHECK_UPDATES = true;",
      "public static boolean CHECK_UPDATES = false;", "BuildVars.CHECK_UPDATES")
PY
