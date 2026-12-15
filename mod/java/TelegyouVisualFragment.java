package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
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
 * Astralyou: «Визуал профиля» — порт слоя visual из UpGiw.
 * Виртуальные ник и номер видят собеседники (через синк на Supabase),
 * всё работает только при активном ключе.
 */
public class TelegyouVisualFragment extends TelegyouPage {

    private EditText unField, phField;
    private TextView premBtn, state;
    private boolean premium;

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Визуал профиля");
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        final long uid = UserConfig.getInstance(currentAccount).getClientUserId();

        if (!AstralyouLicense.has(c)) {
            LinearLayout card = TelegyouUi.card(c);
            TextView t = TelegyouUi.text(c, TelegyouLang.t("Нужен активный ключ"), 17, Color.WHITE, true);
            card.addView(t, mgn(2, 16, 2, 8));
            TextView n = TelegyouUi.text(c, TelegyouLang.t("Виртуальные ник, номер и Premium включаются только с активным ключом. Открой «Ключ доступа» и активируй ключ от бота."), 14, 0xB3FFFFFF, false);
            n.setLineSpacing(AndroidUtilities.dp(2), 1f);
            card.addView(n, mgn(0, 0, 0, 16));
            list.addView(card, TelegyouUi.matchWrap());
            return;
        }

        LinearLayout card = TelegyouUi.card(c);

        TextView h = TelegyouUi.text(c, TelegyouLang.t("Как тебя видят другие"), 19, Color.WHITE, true);
        card.addView(h, mgn(2, 16, 2, 4));
        TextView sub = TelegyouUi.text(c, TelegyouLang.t("Пользователи Astralyou увидят вместо твоего ника и номера эти значения (своим друзьям — ничего не меняется)."), 13, 0x99FFFFFF, false);
        sub.setLineSpacing(AndroidUtilities.dp(1), 1f);
        card.addView(sub, mgn(0, 0, 0, 14));

        TextView l1 = TelegyouUi.text(c, TelegyouLang.t("Виртуальный ник"), 13, 0xB3FFFFFF, false);
        card.addView(l1, mgn(0, 0, 0, 6));
        unField = input(c, TelegyouLang.t("@astralyou_star"), false, AstralyouVisual.getSelfUsername(currentAccount, uid));
        card.addView(unField, mgn(0, 0, 0, 12));

        TextView l2 = TelegyouUi.text(c, TelegyouLang.t("Виртуальный номер"), 13, 0xB3FFFFFF, false);
        card.addView(l2, mgn(0, 0, 0, 6));
        phField = input(c, TelegyouLang.t("+7 999 000-00-00"), true, AstralyouVisual.getSelfPhone(currentAccount, uid));
        card.addView(phField, mgn(0, 0, 0, 12));

        premium = AstralyouVisual.getSelfPremium(currentAccount, uid);
        premBtn = btn(c, (premium ? "✓ " : "") + TelegyouLang.t("Визуальный Premium"), premium, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                premium = !premium;
                premBtn.setText((premium ? "✓ " : "") + TelegyouLang.t("Визуальный Premium"));
                premBtn.setBackground(premium ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
            }
        });
        card.addView(premBtn, mgn(0, 0, 0, 12));

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView save = btn(c, TelegyouLang.t("Сохранить"), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save(c, uid);
            }
        });
        TextView rst = btn(c, TelegyouLang.t("Сбросить"), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AstralyouVisual.clearSelf(currentAccount, uid);
                unField.setText("");
                phField.setText("");
                premium = false;
                premBtn.setText(TelegyouLang.t("Визуальный Premium"));
                premBtn.setBackground(TelegyouUi.glass(23));
                state.setText(TelegyouLang.t("Сброшено"));
            }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = TelegyouUi.dp(8);
        row.addView(save, half);
        row.addView(rst, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row, mgn(0, 0, 0, 10));

        state = TelegyouUi.text(c, "", 13, 0x99FFFFFF, false);
        card.addView(state, mgn(0, 0, 0, 4));
        list.addView(card, TelegyouUi.matchWrap());

        TextView note = TelegyouUi.text(c, TelegyouLang.t("Ник — без пробелов, 3–32 символа (латиница, цифры, _). Номер — цифры. Собеседники получают значения с сервера при следующем открытии твоего профиля."),
                13, 0x80FFFFFF, false);
        note.setLineSpacing(AndroidUtilities.dp(2), 1f);
        list.addView(note, mgn(6, 14, 6, 30));
    }

    private void save(Context c, long uid) {
        String un = unField.getText().toString().trim().replaceFirst("^@", "").toLowerCase();
        String ph = phField.getText().toString().replaceAll("[^0-9]", "");
        if (un.length() > 0 && !un.matches("[a-z0-9_]{3,32}")) {
            state.setText(TelegyouLang.t("Ник: 3–32 символа, латиница, цифры, _"));
            return;
        }
        if (ph.length() > 0 && ph.length() < 6) {
            state.setText(TelegyouLang.t("Номер выглядит неполным"));
            return;
        }
        AstralyouVisual.setSelf(currentAccount, uid, un, ph, premium);
        state.setText(TelegyouLang.t("Сохранено и отправлено на сервер"));
    }

    private EditText input(Context c, String hint, boolean numeric, String val) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x80FFFFFF);
        e.setSingleLine(true);
        e.setInputType(numeric ? InputType.TYPE_CLASS_PHONE : InputType.TYPE_CLASS_TEXT);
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
}
