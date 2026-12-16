package org.telegram.ui;

import android.app.AlertDialog;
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
 * Astralyou: единая вкладка «Ключ доступа» + визуал (ники с ценами, коллекционный
 * номер с ценой, premium). Ники добавляются по одному чипсом; тап по чипу —
 * изменить цену, длинный тап — удалить.
 */
public class TelegyouKeyFragment extends TelegyouPage {

    private TextView info, vstate;
    private EditText keyInput, unDraft, priceDraft, phField, phPrice;
    private LinearLayout chips;
    private TextView premBtn, cardBtn, starsBtn;
    private EditText cardField, starsField;
    private boolean cardOn, starsOn;
    private volatile boolean busy;
    private final ArrayList<String> names = new ArrayList<>();
    private final ArrayList<Long> prices = new ArrayList<>();
    private boolean premium;

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Ключ доступа");
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (info != null) info.setText(statusText(info.getContext()));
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

        // ---------- key ----------
        LinearLayout kc = TelegyouUi.card(c);
        kc.addView(TelegyouUi.text(c, TelegyouLang.t("Лицензия Astralyou"), 19, Color.WHITE, true), mgn(2, 16, 2, 4));
        info = TelegyouUi.text(c, statusText(c), 14, 0xCCFFFFFF, false);
        kc.addView(info, mgn(0, 0, 0, 10));
        if (!has) {
            keyInput = input(c, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, TelegyouLang.t("XXXXX-XXXXX-XXXXX"), null);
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
        if (!has) return;

        // ---------- visual ----------
        list.addView(TelegyouUi.section(c, TelegyouLang.t("Как тебя видят другие")), mgn(16, 18, 16, 6));
        LinearLayout vc = TelegyouUi.card(c);

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Виртуальные ники"), 13, 0xB3FFFFFF, false), mgn(0, 14, 0, 4));
        unDraft = input(c, InputType.TYPE_CLASS_TEXT, TelegyouLang.t("ник"), null);
        priceDraft = input(c, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, "TON", null);
        LinearLayout addRow = hrow(c);
        LinearLayout.LayoutParams g1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f);
        g1.rightMargin = TelegyouUi.dp(6);
        addRow.addView(unDraft, g1);
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        g2.rightMargin = TelegyouUi.dp(6);
        addRow.addView(priceDraft, g2);
        addRow.addView(btn(c, "+", true, v -> addNick()), new LinearLayout.LayoutParams(TelegyouUi.dp(52), LinearLayout.LayoutParams.WRAP_CONTENT));
        vc.addView(addRow, mgn(0, 0, 0, 8));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(chips, new HorizontalScrollView.LayoutParams(-2, -2));
        vc.addView(hs, mgn(0, 0, 0, 10));

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Коллекционный номер (888…)"), 13, 0xB3FFFFFF, false), mgn(0, 2, 0, 4));
        phField = input(c, InputType.TYPE_CLASS_PHONE, "888 123 45 67", AstralyouVisual.getSelfPhone(currentAccount, uid));
        phPrice = input(c, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, TelegyouLang.t("цена TON"),
                AstralyouVisual.getSelfPrice(currentAccount, uid) > 0 ? trim0(AstralyouVisual.nanoToTon(AstralyouVisual.getSelfPrice(currentAccount, uid))) : null);
        LinearLayout phRow = hrow(c);
        LinearLayout.LayoutParams g3 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f);
        g3.rightMargin = TelegyouUi.dp(6);
        phRow.addView(phField, g3);
        phRow.addView(phPrice, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        vc.addView(phRow, mgn(0, 0, 0, 10));

        premium = AstralyouVisual.getSelfPremium(currentAccount, uid);
        premBtn = btn(c, (premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"), premium, v -> {
            premium = !premium;
            premBtn.setText((premium ? "★ " : "☆ ") + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(premium ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        });
        vc.addView(premBtn, mgn(0, 0, 0, 10));

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Карточка Gram в профиле (баланс, TON)"), 13, 0xB3FFFFFF, false), mgn(0, 2, 0, 4));
        cardOn = AstralyouVisual.getSelfCardOn(currentAccount, uid);
        long cardNano = AstralyouVisual.getSelfCardBalance(currentAccount, uid);
        cardField = input(c, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, "TON",
                cardNano > 0 ? trim0(AstralyouVisual.nanoToTon(cardNano)) : null);
        cardBtn = btn(c, (cardOn ? "\u25C6 " : "\u25C7 ") + TelegyouLang.t("Показывать карточку"), cardOn, v -> {
            cardOn = !cardOn;
            cardBtn.setText((cardOn ? "\u25C6 " : "\u25C7 ") + TelegyouLang.t("Показывать карточку"));
            cardBtn.setBackground(cardOn ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        });
        LinearLayout cardRow = hrow(c);
        LinearLayout.LayoutParams g4 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        g4.rightMargin = TelegyouUi.dp(6);
        cardRow.addView(cardField, g4);
        cardRow.addView(cardBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f));
        vc.addView(cardRow, mgn(0, 0, 0, 10));

        vc.addView(TelegyouUi.text(c, TelegyouLang.t("Баланс звёзд (показ только у тебя)"), 13, 0xB3FFFFFF, false), mgn(0, 2, 0, 4));
        starsOn = AstralyouVisual.getSelfStarsOn(currentAccount, uid);
        long starsNow = AstralyouVisual.getSelfStarsBalance(currentAccount, uid);
        starsField = input(c, InputType.TYPE_CLASS_NUMBER, "\u2B50", starsNow > 0 ? String.valueOf(starsNow) : null);
        starsBtn = btn(c, (starsOn ? "\u25C6 " : "\u25C7 ") + TelegyouLang.t("Показывать баланс"), starsOn, v -> {
            starsOn = !starsOn;
            starsBtn.setText((starsOn ? "\u25C6 " : "\u25C7 ") + TelegyouLang.t("Показывать баланс"));
            starsBtn.setBackground(starsOn ? TelegyouUi.accentGrad(23) : TelegyouUi.glass(23));
        });
        LinearLayout starsRow = hrow(c);
        LinearLayout.LayoutParams g5 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        g5.rightMargin = TelegyouUi.dp(6);
        starsRow.addView(starsField, g5);
        starsRow.addView(starsBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f));
        vc.addView(starsRow, mgn(0, 0, 0, 10));

        LinearLayout row2 = hrow(c);
        row2.addView(btn(c, TelegyouLang.t("Сохранить"), true, v -> saveVisual(c, uid)), weight(8));
        row2.addView(btn(c, TelegyouLang.t("Сбросить всё"), false, v -> {
            names.clear();
            prices.clear();
            AstralyouVisual.clearSelf(currentAccount, uid);
            phField.setText("");
            phPrice.setText("");
            premium = false;
            starsOn = false;
            starsField.setText("");
            starsBtn.setText("\u25C7 " + TelegyouLang.t("Показывать баланс"));
            starsBtn.setBackground(TelegyouUi.glass(23));
            cardOn = false;
            cardField.setText("");
            cardBtn.setText("\u25C7 " + TelegyouLang.t("Показывать карточку"));
            cardBtn.setBackground(TelegyouUi.glass(23));
            premBtn.setText("☆ " + TelegyouLang.t("Визуальный Premium"));
            premBtn.setBackground(TelegyouUi.glass(23));
            renderChips(unDraft.getContext());
            vstate.setText(TelegyouLang.t("Сброшено"));
        }), weight(0));
        vc.addView(row2, mgn(0, 0, 0, 6));
        vstate = TelegyouUi.text(c, "", 13, 0x99FFFFFF, false);
        vc.addView(vstate, mgn(0, 0, 0, 6));
        list.addView(vc, TelegyouUi.matchWrap());

        TextView hint = TelegyouUi.text(c, TelegyouLang.t("Ник + цена (можно 0) → «+» — добавился в список. Тап по нику — изменить цену, долгий тап — удалить. Первый ник главный, остальные в «Юзернейм также». Номер 888… светится синим и открывает карточку с ценой, как номер с Fragment. Друг видит изменения со второго открытия профиля."),
                13, 0x80FFFFFF, false);
        hint.setLineSpacing(AndroidUtilities.dp(2), 1f);
        list.addView(hint, mgn(6, 12, 6, 26));

        // подтянуть сохранённое в чипсы
        names.clear();
        prices.clear();
        String[] all = AstralyouVisual.usernames(uid, currentAccount);
        for (String n0 : all) {
            names.add(n0);
            prices.add(AstralyouVisual.usernamePrice(uid, currentAccount, n0));
        }
        renderChips(c);
    }

    private String trim0(double d) {
        long l = (long) Math.round(d);
        return Math.abs(d - l) < 0.0001 ? String.valueOf(l) : String.valueOf(Math.round(d * 100) / 100.0);
    }

    private long parseTon(EditText e) {
        try {
            double d = Double.parseDouble(e.getText().toString().replace(",", ".").trim());
            return AstralyouVisual.tonToNano(Math.max(0, d));
        } catch (Throwable t) {
            return 0;
        }
    }

    private void renderChips(Context c) {
        chips.removeAllViews();
        if (names.isEmpty()) {
            TextView empty = TelegyouUi.text(c, TelegyouLang.t("пока пусто"), 13, 0x66FFFFFF, false);
            chips.addView(empty, mgn(2, 6, 2, 6));
            return;
        }
        for (int i = 0; i < names.size(); i++) {
            final int idx = i;
            long p = prices.size() > idx ? prices.get(idx) : 0;
            String label = (i == 0 ? "@" : "") + names.get(idx) + (p > 0 ? "  " + trim0(AstralyouVisual.nanoToTon(p)) + " TON" : "") + "   ✕";
            TextView chip = TelegyouUi.text(c, label, 14, Color.WHITE, true);
            chip.setBackground(TelegyouUi.glass(16));
            chip.setPadding(TelegyouUi.dp(14), TelegyouUi.dp(9), TelegyouUi.dp(12), TelegyouUi.dp(9));
            final Context cc = c;
            chip.setOnClickListener(v -> {
                EditText ed = new EditText(cc);
                ed.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                ed.setText(trim0(AstralyouVisual.nanoToTon(prices.get(idx))));
                new AlertDialog.Builder(cc, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle("@" + names.get(idx) + " — " + TelegyouLang.t("цена TON"))
                    .setView(ed)
                    .setPositiveButton(android.R.string.ok, (d2, w) -> {
                        try {
                            double dd = Double.parseDouble(ed.getText().toString().replace(",", "."));
                            prices.set(idx, AstralyouVisual.tonToNano(Math.max(0, dd)));
                        } catch (Throwable ignored) {
                        }
                        renderChips(cc);
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            });
            chip.setOnLongClickListener(v -> {
                names.remove(idx);
                if (idx < prices.size()) prices.remove(idx);
                renderChips(cc);
                return true;
            });
            LinearLayout.LayoutParams pr2 = new LinearLayout.LayoutParams(-2, -2);
            pr2.rightMargin = TelegyouUi.dp(6);
            chips.addView(chip, pr2);
        }
    }

    private void addNick() {
        String s = unDraft.getText().toString().trim().replaceFirst("^@", "").toLowerCase();
        if (!s.matches("[a-z0-9_]{3,32}")) {
            vstate.setText(TelegyouLang.t("Ник: 3–32, латиница, цифры, _"));
            return;
        }
        if (names.contains(s)) {
            vstate.setText(TelegyouLang.t("Уже в списке"));
            return;
        }
        names.add(s);
        prices.add(parseTon(priceDraft));
        unDraft.setText("");
        priceDraft.setText("");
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
        String[] arr = names.toArray(new String[0]);
        long[] pr = new long[prices.size()];
        for (int i = 0; i < pr.length; i++) pr[i] = prices.get(i);
        AstralyouVisual.setCardLocal(currentAccount, uid, cardOn, parseTon(cardField));
        long starsVal = 0;
        try {
            starsVal = Long.parseLong(starsField.getText().toString().trim());
        } catch (Throwable ignored) {
        }
        AstralyouVisual.setStarsLocal(currentAccount, uid, starsOn, starsVal);
        AstralyouVisual.setSelf(currentAccount, uid, arr, pr, ph, parseTon(phPrice), premium);
        vstate.setText(TelegyouLang.t("Сохранено и отправлено на сервер"));
    }

    private void doActivate(final Context c) {
        if (busy) return;
        busy = true;
        info.setText(TelegyouLang.t("Активируем…"));
        AstralyouLicense.activate(c, keyInput.getText().toString(), (ok, err) -> {
            busy = false;
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) return;
                if (ok) rebuild();
                else info.setText(statusText(c) + "\n" + err);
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

    private LinearLayout.LayoutParams weight(int m) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.rightMargin = TelegyouUi.dp(m);
        return p;
    }

    private EditText input(Context c, int type, String hint, String val) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x80FFFFFF);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setBackground(TelegyouUi.glass(18));
        e.setPadding(TelegyouUi.dp(14), TelegyouUi.dp(12), TelegyouUi.dp(14), TelegyouUi.dp(12));
        if (val != null && val.length() > 0) e.setText(val);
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
