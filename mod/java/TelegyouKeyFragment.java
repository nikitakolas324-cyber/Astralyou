package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AstralyouLicense;
import org.telegram.messenger.AstralyouVisual;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;

/**
 * Astralyou: единая вкладка «Ключ доступа» + визуал профиля.
 * Ники добавляются по одному чипами (✕ удаляет), номер-коллекция 888…
 * с ценой в TON, визуальный Premium. Всё живёт на lg_visual, гейт — ключ.
 */
public class TelegyouKeyFragment extends TelegyouPage {

    private TextView info, vstate;
    private EditText keyInput;
    private volatile boolean busy;
    private EditText unDraft, phField, priceField;
    private LinearLayout chips;
    private TextView premBtn;
    private final ArrayList<String> nickList = new ArrayList<>();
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
        if (AstralyouLicense.blocked(c)) return TelegyouLang.t("Доступ заблокирован");
        if (left > 0) return TelegyouLang.t("Активен") + " · " + human(left) + "  ·  " + AstralyouLicense.codeMask(c);
        if (AstralyouLicense.activated(c)) return TelegyouLang.t("Срок ключа истёк");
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

        LinearLayout kc = TelegyouUi.card(c);
        kc.addView(TelegyouUi.text(c, TelegyouLang.t("Лицензия Astralyou"), 19, Color.WHITE, true), mgn(2, 16, 2, 4));
        info = TelegyouUi.text(c, statusText(c), 14, 0xCCFFFFFF, false);
        kc.addView(info, mgn(0, 0, 0, 10));
        if (!has) {
            keyInput = input(c, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, TelegyouLang.t("XXXXX-XXXXX-XXXXX"), null, false);
            kc.addView(keyInput, mgn(0, 0, 0, 10));
            LinearLayout row = hrow(c);
            row.addView(btn(c, TelegyouLang.t("Активировать"), true, v -> doActivate(c)), weight(8));
            row.addView(btn(c, TelegyouLang.t("Получить ключ"), false, v -> openBot()), weight(0));
            kc.addView(row, mgn(0, 0, 0, 2));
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

        // ================= визуал =================
        list.addView(TelegyouUi.section(c, TelegyouLang.t("Как тебя видят другие")), mgn(16, 18, 16, 6));
        LinearLayout vc = TelegyouUi.card(c);

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Виртуальные ники"), 13, 0xB3FFFFFF, false), mgn(0, 14, 0, 4));
        LinearLayout addRow = hrow(c);
        unDraft = input(c, InputType.TYPE_CLASS_TEXT, TelegyouLang.t("ник, потом «+»"), null, false);
        LinearLayout.LayoutParams gw = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        gw.rightMargin = TelegyouUi.dp(8);
        addRow.addView(unDraft, gw);
        addRow.addView(btn(c, "+", true, v -> addNick()), new LinearLayout.LayoutParams(TelegyouUi.dp(56), LinearLayout.LayoutParams.WRAP_CONTENT));
        vc.addView(addRow, mgn(0, 0, 0, 8));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(chips, new HorizontalScrollView.LayoutParams(-2, -2));
        vc.addView(hs, mgn(0, 0, 0, 10));

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Коллекционный номер (888…)"), 13, 0xB3FFFFFF, false), mgn(0, 2, 0, 4));
        phField = input(c, InputType.TYPE_CLASS_PHONE, "888 123 45 67", AstralyouVisual.getSelfPhone(currentAccount, uid), false);
        vc.addView(phField, mgn(0, 0, 0, 8));
        priceField = input(c, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, TelegyouLang.t("цена в TON (в карточке)"),
                AstralyouVisual.getSelfPrice(currentAccount, uid) > 0 ? trim0(AstralyouVisual.nanoToTon(AstralyouVisual.getSelfPrice(currentAccount, uid))) : null, false);
        vc.addView(priceField, mgn(0, 0, 0, 10));

        premium = AstralyouVisual.getSelfPremium(currentAccount, uid);
        premBtn = btn(c, (premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"), premium, v -> {
            premium = !premium;
            premBtn.setText((premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(premium ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        });
        vc.addView(premBtn, mgn(0, 0, 0, 10));

        LinearLayout row2 = hrow(c);
        row2.addView(btn(c, TelegyouLang.t("Сохранить"), true, v -> saveVisual(c, uid)), weight(8));
        row2.addView(btn(c, TelegyouLang.t("Сбросить всё"), false, v -> {
            nickList.clear();
            AstralyouVisual.clearSelf(currentAccount, uid);
            phField.setText("");
            priceField.setText("");
            premium = false;
            premBtn.setText("☆ " + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(TelegyouUi.glass(23));
            renderChips(c);
            vstate.setText(TelegyouLang.t("Сброшено"));
        }), weight(0));
        vc.addView(row2, mgn(0, 0, 0, 6));
        vstate = TelegyouUi.text(c, "", 13, 0x99FFFFFF, false);
        vc.addView(vstate, mgn(0, 0, 0, 6));
        list.addView(vc, TelegyouUi.matchWrap());

        TextView hint = TelegyouUi.text(c, TelegyouLang.t("Ник добавляется по одному: вписал — «+». Тап по чипу «✕» убирает. Собеседники с Astralyou и активным ключом видят: главный ник, список «Юзернейм также», синий номер 888 с карточкой и ценой TON, звезду премиума."),
                13, 0x80FFFFFF, false);
        hint.setLineSpacing(AndroidUtilities.dp(2), 1f);
        list.addView(hint, mgn(6, 12, 6, 26));

        // заполняем чипы сохранённым
        ArrayList<String> saved = new ArrayList<>();
        for (String p0 : AstralyouVisual.usernames(uid, currentAccount)) {
            saved.add(p0);
        }
        nickList.clear();
        nickList.addAll(saved);
        renderChips(c);
    }

    private String trim0(double d) {
        long l = (long) Math.round(d);
        return Math.abs(d - l) < 0.0001 ? String.valueOf(l) : String.valueOf(Math.round(d * 100) / 100.0);
    }

    private void renderChips(Context c) {
        chips.removeAllViews();
        if (nickList.isEmpty()) {
            TextView empty = TelegyouUi.text(c, TelegyouLang.t("пока пусто"), 13, 0x66FFFFFF, false);
            chips.addView(empty, mgn(2, 6, 2, 6));
            return;
        }
        for (int i = 0; i < nickList.size(); i++) {
            final int idx = i;
            TextView chip = TelegyouUi.text(c, (i == 0 ? "@" : "") + nickList.get(i) + "   ✕", 14, Color.WHITE, true);
            chip.setBackground(TelegyouUi.glass(16));
            chip.setPadding(TelegyouUi.dp(14), TelegyouUi.dp(9), TelegyouUi.dp(12), TelegyouUi.dp(9));
            chip.setOnClickListener(v -> {
                nickList.remove(idx);
                renderChips(chip.getContext());
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = TelegyouUi.dp(6);
            chips.addView(chip, p);
        }
    }

    private boolean validNick(String s) {
        return s != null && s.matches("[a-z0-9_]{3,32}");
    }

    private void addNick() {
        String s = unDraft.getText().toString().trim().replaceFirst("^@", "").toLowerCase();
        if (!validNick(s)) {
            vstate.setText(TelegyouLang.t("Ник: 3–32, латиница, цифры, _"));
            return;
        }
        if (nickList.contains(s)) {
            vstate.setText(TelegyouLang.t("Уже в списке"));
            return;
        }
        nickList.add(s);
        unDraft.setText("");
        renderChips(unDraft.getContext());
        vstate.setText("");
    }

    private void saveVisual(Context c, long uid) {
        String ph = phField.getText().toString().replaceAll("[^0-9]", "");
        if (ph.startsWith("7888")) ph = ph.substring(1);
        if (ph.length() > 0 && !ph.matches("888\\d{5,10}")) {
            vstate.setText(TelegyouLang.t("Коллекционный номер должен начинаться с 888"));
            return;
        }
        double pr = 0;
        try {
            pr = Double.parseDouble(priceField.getText().toString().replace(",", ".").trim());
        } catch (Throwable ignored) {
        }
        if (pr < 0 || pr > 1000000) {
            vstate.setText(TelegyouLang.t("Цена 0…1000000 TON"));
            return;
        }
        StringBuilder joined = new StringBuilder();
        for (String n : nickList) {
            if (joined.length() > 0) joined.append('\n');
            joined.append(n);
        }
        AstralyouVisual.setSelf(currentAccount, uid, joined.toString(), ph, AstralyouVisual.tonToNano(pr), premium);
        vstate.setText(TelegyouLang.t("Сохранено и отправлено на сервер"));
    }

    private void doActivate(final Context c) {
        if (busy) {
            return;
        }
        busy = true;
        info.setText(TelegyouLang.t("Активируем…"));
        AstralyouLicense.activate(c, keyInput.getText().toString(), (ok, err) -> {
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
        });
    }

    private void openBot() {
        try {
            if (getParentActivity() != null) {
                getParentActivity().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + AstralyouLicense.BOT_USERNAME)));
            }
        } catch (Throwable ignored) {
        }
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

    private EditText input(Context c, int type, String hint, String val, boolean pass) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x80FFFFFF);
        e.setSingleLine(true);
        e.setInputType(pass ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD) : type);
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
        t.setMinHeight(TelegyouUi.dp(44));
        t.setPadding(TelegyouUi.dp(12), 0, TelegyouUi.dp(12), 0);
        t.setBackground(filled ? TelegyouUi.accentGrad(22) : TelegyouUi.glass(22));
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
