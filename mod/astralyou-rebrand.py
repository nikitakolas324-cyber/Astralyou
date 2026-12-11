# Astralyou: заменяет видимое название Telegyou на Astralyou в исходниках перед сборкой.
# Имена классов и пакетов (TelegyouPage, org.telegram.ui.Telegyou...) не трогает:
# заменяется только отдельное слово Telegyou, а ссылки вида .../Telegyou остаются как есть.
import os, re

NEW = "Astralyou"
PAT = re.compile(r'(?:(?<![A-Za-z0-9_./])|(?<=\\u[0-9a-fA-F]{4}))Telegyou(?![A-Za-z0-9_])')
EXT = (".java", ".xml", ".html", ".js", ".json", ".txt", ".kt", ".properties")
SKIP = {"build", ".git", ".gradle", "jni", "node_modules", "libs"}

files = changed = hits = 0
for top in sorted(d for d in os.listdir(".") if d.startswith("TMessagesProj") and os.path.isdir(d)):
    for root, dirs, names in os.walk(top):
        dirs[:] = [d for d in dirs if d not in SKIP]
        for n in names:
            if not n.endswith(EXT):
                continue
            p = os.path.join(root, n)
            try:
                s = open(p, encoding="utf-8").read()
            except Exception:
                continue
            files += 1
            if "Telegyou" not in s:
                continue
            t, k = PAT.subn(NEW, s)
            if k:
                open(p, "w", encoding="utf-8").write(t)
                changed += 1
                hits += k
print("astralyou-rebrand: файлов проверено %d, изменено %d, замен %d" % (files, changed, hits))
