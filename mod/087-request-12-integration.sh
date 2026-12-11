#!/bin/bash
# Telegyou (запрос 12):
#  - «Стрик» в меню профиля собеседника (кнопка «Квесты» убрана);
#  - самолётик стрика у имени в списке чатов;
#  - метка «🧩 Плагин» у файлов плагинов в чатах;
#  - сообщение «тестовая функция» при входе в «Плагины» (TelegyouNotice).
set -e
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install

B = "TMessagesProj/src/main/java/org/telegram/"
install("TelegyouNotice.java", B + "ui/")


def patch(path, anchor, new, what, marker, count=1):
    p = B + path
    try:
        s = open(p, encoding="utf-8").read()
    except FileNotFoundError:
        print("WARNING req12: нет файла " + path)
        return
    if marker in s:
        print("req12: уже есть: " + what)
        return
    if s.count(anchor) != count:
        print("WARNING req12: место не найдено (%s), найдено %d" % (what, s.count(anchor)))
        return
    s = s.replace(anchor, to_ascii(new), 1)
    open(p, "w", encoding="utf-8").write(s)
    print("req12: " + what)


# 1. Вход в приложение -> проверка стриков
patch("ui/LaunchActivity.java",
      "        try { org.telegram.messenger.TelegyouTheme.touch(); } catch (Throwable ignored) {}\n",
      "        try { org.telegram.messenger.TelegyouTheme.touch(); } catch (Throwable ignored) {}\n"
      "        try { org.telegram.messenger.Utilities.globalQueue.postRunnable(org.telegram.messenger.TelegyouStreak::tickAll); } catch (Throwable ignored) {} // telegyou:streaktick\n",
      "проверка стриков при входе", "telegyou:streaktick")

# 2. Профиль: открытие «Стрика» из меню собеседника (кнопка «Квесты» убрана)
patch("ui/ProfileActivity.java",
      "                } else if (id == edit_profile) {\n",
      "                } else if (id == 0x7e31) { // telegyou:streakopen\n"
      "                    presentFragment(new TelegyouStreakFragment(userId));\n"
      "                } else if (id == edit_profile) {\n",
      "открытие стрика из профиля", "telegyou:streakopen")
patch("ui/ProfileActivity.java",
      "        otherItem.removeAllSubItems();\n        animatingItem = null;\n",
      "        otherItem.removeAllSubItems();\n        animatingItem = null;\n"
      "        try { // telegyou:streakmenu\n"
      "            if (userId != 0 && !myProfile && userId != getUserConfig().getClientUserId() && org.telegram.messenger.TelegyouStreak.get(userId) != null) {\n"
      "                otherItem.addSubItem(0x7e31, R.drawable.icon_plane, org.telegram.messenger.TelegyouLang.t(\"Стрик\") + \" · \" + org.telegram.messenger.TelegyouStreak.badgeDays(userId));\n"
      "            }\n"
      "        } catch (Throwable ignored) {}\n",
      "пункт «Стрик» в меню профиля", "telegyou:streakmenu")

# 3. Огонёк стрика у имени в списке чатов
patch("ui/Cells/DialogCell.java",
      "                        nameString = AndroidUtilities.escape(UserObject.getUserName(user));\n",
      "                        nameString = AndroidUtilities.escape(UserObject.getUserName(user));\n"
      "                        nameString = org.telegram.messenger.TelegyouStreak.decorateName(currentDialogId, nameString); // telegyou:streakname\n",
      "огонёк стрика у имени", "telegyou:streakname")

# 4. Метка «🧩 Плагин» у файлов плагинов в чате
patch("ui/Cells/ChatMessageCell.java",
      "            docTitleLayout = StaticLayoutEx.createStaticLayout(name, Theme.chat_docNamePaint, maxWidth, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false, TextUtils.TruncateAt.MIDDLE, maxWidth, 2, false);\n",
      "            final boolean tgPlugin = org.telegram.messenger.TelegyouPluginOpen.isPlugin(name); // telegyou:pluginlabel\n"
      "            docTitleLayout = StaticLayoutEx.createStaticLayout(name, Theme.chat_docNamePaint, maxWidth, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false, TextUtils.TruncateAt.MIDDLE, maxWidth, 2, false);\n",
      "метка плагина: определение", "telegyou:pluginlabel")
patch("ui/Cells/ChatMessageCell.java",
      "            infoWidth = Math.min(maxWidth - dp(30), (int) Math.ceil(Theme.chat_infoPaint.measureText(\"000.0 mm / \" + AndroidUtilities.formatFileSize(documentAttach.size))));\n"
      "            CharSequence str2 = TextUtils.ellipsize(str, Theme.chat_infoPaint, infoWidth, TextUtils.TruncateAt.END);\n",
      "            infoWidth = Math.min(maxWidth - dp(30), (int) Math.ceil(Theme.chat_infoPaint.measureText(\"000.0 mm / \" + AndroidUtilities.formatFileSize(documentAttach.size))));\n"
      "            CharSequence str2;\n"
      "            if (tgPlugin) { // telegyou:pluginlabel2\n"
      "                CharSequence lab = org.telegram.messenger.TelegyouPluginOpen.label(AndroidUtilities.formatFileSize(documentAttach.size), Theme.chat_infoPaint.getFontMetricsInt());\n"
      "                infoWidth = Math.max(infoWidth, Math.min(maxWidth - dp(30), (int) Math.ceil(Theme.chat_infoPaint.measureText(lab, 0, lab.length())) + dp(4)));\n"
      "                str2 = TextUtils.ellipsize(lab, Theme.chat_infoPaint, infoWidth, TextUtils.TruncateAt.END);\n"
      "            } else\n"
      "            str2 = TextUtils.ellipsize(str, Theme.chat_infoPaint, infoWidth, TextUtils.TruncateAt.END);\n",
      "метка «Плагин» у файла в чате", "telegyou:pluginlabel2")
PY
echo "req12: готово"
