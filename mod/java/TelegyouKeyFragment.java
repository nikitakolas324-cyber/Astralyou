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
import org.telegram.messenger.AstralyouVisual;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.UserConfig;

/**
 * Astralyou: единая вкладка «Ключ доступа».
 * Сверху — лицензия (статус, ввода ключа, продление), снизу — «Визуал профиля»
 * (виртуальные ники, коллекционный номер, визуальный Premium). Визуал открывается
 * только с активным ключом, ровно как в UpGiw.
 */
public class TelegyouKeyFragment extends TelegyouPage {

    private TextView info;
    private EditText keyInput;
    private volatile boolean busy;
    private EditText unField, phField;
    private TextView premBtn, vstate;
    private boolean premium;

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
            return TelegyouLang.t("Активен") + " · " + human(left) + "  ·  " + AstralyouLicense.codeMask(c);
        }
        if (AstralyouLicense.activated(c)) {
            return TelegyouLang.t("Срок ключа истёк");
        }
        return TelegyouLang.t("Ключ не активирован");
    }

    private String human(long ms) {
        long h = ms / 3600000, m = (ms % 3600000) / 60000;
        if (h > 24) return (h / 24) + " " + plural(h / 24, TelegyouLang.t("день"), TelegyouLang.t("дня"), TelegyouLang.t("дней"));
        if (h > 0) return h + " " + plural(h, "час", "часа", TelegyouLang.t("часов"));
        return Math.max(1, m) + " " + plural(m, TelegyouLang.t("минута"), TelegyouLang.t("минуты"), TelegyouLang.t("минут"));
    }

    private String plural(long n, String one, String few, String many) {
        long m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return one;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return few;
        return many;
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        final long uid = UserConfig.getInstance(currentAccount).getClientUserId();
        boolean has = AstralyouLicense.has(c);

        // ---------- секция ключа ----------
       LinearLayout kc = TelegyouUi.card(c);
        TextView head = TelegyouUi.text(c, TelegyouLang.t("Лицензия Astralyou"), 19, Color.WHITE, true);
        kc.addView(head, mgn(2, 16, 2, 4));
        info = TelegyouUi.text(c, statusText(c), 14, 0xCCFFFFFF, false);
        kc.addView(info, mgn(0, 0, 0, 10));

        if (!has) {
            keyInput = new EditText(c);
            keyInput.setHint(TelegyouLang.t("XXXXX-XXXXX-XXXXX"));
            keyInput.setTextColor(Color.WHITE);
            keyInput.setHintTextColor(0x80FFFFFF);
            keyInput.setSingleLine(true);
            keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            keyInput.setBackground(TelegyouUi.glass(18));
            keyInput.setPadding(TelegyouUi.dp(16), TelegyouUi.dp(12), TelegyouUi.dp(16), TelegyouUi.dp(12));
            kc.addView(keyInput, mgn(0, 0, 0, 10));

            LinearLayout row = hrow(c);
            row.addView(btn(c, TelegyouLang.t("Активировать"), true, v -> doActivate(c)), weight(8));
            row.addView(btn(c, TelegyouLang.t("Получить ключ"), false, v -> openBot()), weight(0));
            kc.addView(row, mgn(0, 0, 0, 8));
            TextView note = TelegyouUi.text(c, TelegyouLang.t("Открой бота, нажми /start — он выдаст ключ на сутки. Ключ привязывается к первому устройству."), 13, 0x99FFFFFF, false);
            note.setLineSpacing(AndroidUtilities.dp(2), 1f);
            kc.addView(note, mgn(0, 0, 0, 2));
        } else {
            LinearLayout row = hrow(c);
            row.addView(btn(c, TelegyouLang.t("Продлить/новый ключ"), false, v -> openBot()), weight(8));
            row.addView(btn(c, TelegyouLang.t("Сменить ключ"), false, v -> {
                AstralyouLicense.forget(c);
                rebuild();
            }), weight(0));
            kc.addView(row, mgn(0, 0, 0, 2));
        }
        list.addView(kc, TelegyouUi.matchWrap());

        if (!has) {
            return;
        }

        // ---------- секция визуала ----------
        TextView vh = TelegyouUi.section(c, TelegyouLang.t("Как тебя видят другие"));
        list.addView(vh, mgn(16, 18, 16, 6));

        LinearLayout vc = TelegyouUi.card(c);

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Виртуальные ники"), 13, 0xB3FFFFFF, false), mgn(0, 14, 0, 4));
        unField = input(c, InputType.TYPE_CLASS_TEXT,
                TelegyouLang.t("nick1, nick2 — список «Юзернейм также»"),
                AstralyouVisual.getSelfUsernames(currentAccount, uid));
        vc.addView(unField, mgn(0, 0, 0, 10));

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Коллекционный номер"), 13, 0xB3FFFFFF, false), mgn(0, 0, 0, 4));
        phField = input(c, InputType.TYPE_CLASS_PHONE,
                TelegyouLang.t("888 123 45 67 — покажется как номер-коллекция"),
                AstralyouVisual.getSelfPhone(currentAccount, uid));
        vc.addView(phField, mgn(0, 0, 0, 10));

        premium = AstralyouVisual.getSelfPremium(currentAccount, uid);
        premBtn = btn(c, (premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"), premium, v -> {
            premium = !premium;
            premBtn.setText((premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(premium ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        });
        vc.addView(premBtn, mgn(0, 0, 0, 10));

        LinearLayout row2 = hrow(c);
        row2.addView(btn(c, TelegyouLang.t("Сохранить"), true, v -> saveVisual(c, uid)), weight(8));
        row2.addView(btn(c, TelegyouLang.t("Сбросить"), false, v -> {
            AstralyouVisual.clearSelf(currentAccount, uid);
            unField.setText("");
            phField.setText("");
            premium = false;
            premBtn.setText("☆ " + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(TelegyouUi.glass(23));
            vstate.setText(TelegyouLang.t("Сброшено"));
        }), weight(0));
        vc.addView(row2, mgn(0, 0, 0, 6));

        vstate = TelegyouUi.text(c, "", 13, 0x99FFFFFF, false);
        vc.addView(vstate, mgn(0, 0, 0, 6));
        list.addView(vc, TelegyouUi.matchWrap());

        TextView hint = TelegyouUi.text(c, TelegyouLang.t("Ники — латиница, цифры, _ (первый основной, остальные идут списком «Юзернейм также»). Номер 888… отображается как коллекционный (Fragment). Собеседники с Astralyou увидят подмену при следующем открытии профиля."),
                13, 0x80FFFFFF, false);
        hint.setLineSpacing(AndroidUtilities.dp(2), 1f);
        list.addView(hint, mgn(6, 12, 6, 26));
    }

    private LinearLayout hrow(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout.LayoutParams weight(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.rightMargin = TelegyouUi.dp(margin);
        return p;
    }

    private void openBot() {
        try {
            if (getParentActivity() != null) {
                getParentActivity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + AstralyouLicense.BOT_USERNAME)));
            }
        } catch (Throwable ignored) {
        }
    }

    private void saveVisual(Context c, long uid) {
        String[] raws = unField.getText().toString().split("[,\\n]");
        StringBuilder joined = new StringBuilder();
        for (String r0 : raws) {
            String s = r0.trim().replaceFirst("^@", "").toLowerCase();
            if (s.isEmpty()) continue;
            if (!s.matches("[a-z0-9_]{3,32}")) {
                vstate.setText(TelegyouLang.t("Ник «") + s + "» " + TelegyouLang.t("некорректен"));
                return;
            }
            if (joined.length() > 0) joined.append('\n');
            joined.append(s);
        }
        String ph = phField.getText().toString().replaceAll("[^0-9]", "");
        if (ph.length() > 0 && !ph.matches("(7?)888\\d{5,10}")) {
            vstate.setText(TelegyouLang.t("Коллекционный номер должен начинаться с 888"));
            return;
        }
        if (ph.startsWith("7888")) ph = ph.substring(1);
        AstralyouVisual.setSelf(currentAccount, uid, joined.toString(), ph, premium);
        vstate.setText(TelegyouLang.t("Сохранено и отправлено на сервер"));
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
                AndroidUtilities.runOnUIThread(() -> {
                    if (getParentActivity() == null) {
                        return;
                    }
                    if (ok) {
                        rebuild();
                    } else {
                        info.setText(statusText(c) + "\n" + err);
                    }
                });
            }
        });
    }

    private EditText input(Context c, int type, String hint, String val) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x80FFFFFF);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setBackground(TelegyouUi.glass(18));
        e.setPadding(TelegyouUi.dp(16), TelegyouUi.dp(12), TelegyouUi.dp(16), TelegyouUi.dp(12));
        if (val != null && val.length() > 0) {
            e.setText(val);
        }
        return e;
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

    private LinearLayout.LayoutParams mgn(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.leftMargin = TelegyouUi.dp(l);
        p.topMargin = TelegyouUi.dp(t);
        p.rightMargin = TelegyouUi.dp(r);
        p.bottomMargin = TelegyouUi.dp(b);
        return p;
    }

    @Override
    public void onFragmentDestroy() {
        AstralyouLicense.removeListener(tick);
        super.onFragmentDestroy();
    }
}
