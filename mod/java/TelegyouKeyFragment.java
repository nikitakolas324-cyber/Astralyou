package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AstralyouLicense;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.AndroidUtilities;

/**
 * Astralyou: экран «Ключ доступа». Показывает статус лицензии, остаток времени,
 * поле ввода ключа и кнопку бота. Ключ выдаёт Telegram-бот license-bot (/start).
 */
public class TelegyouKeyFragment extends TelegyouPage {

    private TextView info;
    private EditText keyInput;
    private volatile boolean busy;

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Ключ доступа");
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (info != null) {
                info.setText(statusText(info.getContext()));
            }
        }
    };

    private String statusText(Context c) {
        long left = AstralyouLicense.remainingMs(c);
        if (AstralyouLicense.blocked(c)) {
            return TelegyouLang.t("Доступ заблокирован");
        }
        if (left > 0) {
            return TelegyouLang.t("Активен") + " · " + human(left) + "\n" +
                   TelegyouLang.t("ключ") + " " + AstralyouLicense.codeMask(c);
        }
        if (AstralyouLicense.activated(c)) {
            return TelegyouLang.t("Срок ключа истёк");
        }
        return TelegyouLang.t("Ключ не активирован");
    }

    private String human(long ms) {
        long h = ms / 3600000, m = (ms % 3600000) / 60000;
        if (h > 24) {
            return TelegyouLang.t("осталось") + " " + (h / 24) + " " + plural(h / 24, TelegyouLang.t("день"), TelegyouLang.t("дня"), TelegyouLang.t("дней"));
        }
        if (h > 0) {
            return TelegyouLang.t("осталось") + " " + h + " " + plural(h, "час", "часа", TelegyouLang.t("часов"));
        }
        return TelegyouLang.t("осталось") + " " + Math.max(1, m) + " " + plural(m, TelegyouLang.t("минута"), TelegyouLang.t("минуты"), TelegyouLang.t("минут"));
    }

    private String plural(long n, String one, String few, String many) {
        long m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return one;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return few;
        return many;
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        LinearLayout card = TelegyouUi.card(c);

        TextView head = TelegyouUi.text(c, TelegyouLang.t("Лицензия Astralyou"), 20, Color.WHITE, true);
        card.addView(head, pad(2, 18, 2, 4));
        info = TelegyouUi.text(c, statusText(c), 15, 0xCCFFFFFF, false);
        card.addView(info, pad(0, 0, 0, 16));

        keyInput = new EditText(c);
        keyInput.setHint(TelegyouLang.t("XXXXX-XXXXX-XXXXX"));
        keyInput.setTextColor(Color.WHITE);
        keyInput.setHintTextColor(0x80FFFFFF);
        keyInput.setSingleLine(true);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        keyInput.setBackground(TelegyouUi.glass(18));
        keyInput.setPadding(TelegyouUi.dp(16), TelegyouUi.dp(12), TelegyouUi.dp(16), TelegyouUi.dp(12));
        card.addView(keyInput, pad(0, 0, 0, 12));

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView act = btn(c, TelegyouLang.t("Активировать"), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doActivate(c);
            }
        });
        TextView bot = btn(c, TelegyouLang.t("Получить ключ"), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    if (getParentActivity() != null) {
                        getParentActivity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + AstralyouLicense.BOT_USERNAME)));
                    }
                } catch (Throwable ignored) {
                }
            }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = TelegyouUi.dp(8);
        row.addView(act, half);
        row.addView(bot, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row, pad(0, 0, 0, 12));

        TextView sync = btn(c, TelegyouLang.t("Проверить на сервере"), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AstralyouLicense.refresh();
                toastLater(c);
            }
        });
        card.addView(sync, pad(0, 0, 0, 14));
        list.addView(card, TelegyouUi.matchWrap());

        TextView note = TelegyouUi.text(c, TelegyouLang.t("Открой бота, нажми /start — он выдаст ключ на сутки. Ключ привязывается к первому устройству. Если срок вышел — команда /key даст новый. Без активного ключа визуальные настройки профиля не применяются."),
                14, 0x99FFFFFF, false);
        note.setLineSpacing(TelegyouUi.dp(2), 1f);
        list.addView(note, pad(6, 16, 6, 30));

        AstralyouLicense.addListener(tick);
        AstralyouLicense.refresh();
    }

    private void toastLater(final Context c) {
        AndroidUtilities.runOnUIThread(new Runnable() {
            @Override
            public void run() {
                if (info != null) {
                    info.setText(statusText(c));
                }
            }
        }, 900);
    }

    private void doActivate(final Context c) {
        if (busy) {
            return;
        }
        busy = true;
        info.setText(TelegyouLang.t("Активируем…"));
        AstralyouLicense.activate(c, keyInput.getText().toString(), new AstralyouLicense.Callback() {
            @Override
            public void done(final boolean ok, final String err) {
                busy = false;
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public void run() {
                        if (getParentActivity() == null) {
                            return;
                        }
                        info.setText(statusText(c) + (ok ? "" : "\n" + err));
                        if (ok) {
                            keyInput.setText("");
                            rebuild();
                        }
                    }
                });
            }
        });
    }

    private LinearLayout.LayoutParams pad(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.leftMargin = TelegyouUi.dp(l);
        p.topMargin = TelegyouUi.dp(t);
        p.rightMargin = TelegyouUi.dp(r);
        p.bottomMargin = TelegyouUi.dp(b);
        return p;
    }

    private TextView btn(Context c, String s, boolean filled, View.OnClickListener l) {
        TextView t = TelegyouUi.text(c, s, 15, filled ? TelegyouTheme.onAccent() : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(TelegyouUi.dp(46));
        t.setPadding(TelegyouUi.dp(14), 0, TelegyouUi.dp(14), 0);
        t.setBackground(filled ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        t.setOnClickListener(l);
        TelegyouUi.press(t);
        return t;
    }

    @Override
    public void onFragmentDestroy() {
        AstralyouLicense.removeListener(tick);
        super.onFragmentDestroy();
    }
}
