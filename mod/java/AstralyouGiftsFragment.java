package org.telegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AstralyouGifts;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;

/**
 * Astralyou: витрина подарков (анлог ProfileGiftsView из UpGiw).
 * Своё — полный менеджмент (надеть/закрепить/скрыть/продать/заметка/удалить, добавление),
 * чужой профиль — только просмотр; данные приходят из lg_visual «gifts».
 */
public class AstralyouGiftsFragment extends TelegyouPage {

    private final long uid;
    private final boolean self;
    private LinearLayout grid;

    public AstralyouGiftsFragment(long userId, boolean isSelf) {
        uid = userId;
        self = isSelf;
    }

    private static final String[] EMO = {"🎁", "🌹", "🧸", "🍰", "🚀", "💎", "🦄", "🪐", "🎧", "🏵", "🖼", "⛲"};

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Подарки");
    }

    @Override
    protected void build(Context c, LinearLayout list) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(TelegyouUi.text(c, TelegyouLang.t("Коллекция"), 20, Color.WHITE, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (self) {
            TextView add = TelegyouUi.text(c, "＋", 26, TelegyouTheme.accent(), true);
            add.setPadding(TelegyouUi.dp(14), 0, TelegyouUi.dp(6), 0);
            add.setOnClickListener(v -> addDialog(c));
            head.addView(add);
        }
        list.addView(head, mgn(2, 12, 2, 6));

        TextView sub = TelegyouUi.text(c, self
                ? TelegyouLang.t("Тап по карточке — действия. Подарки, как и ники с номерами, видят пользователи Astralyou с активным ключом.")
                : TelegyouLang.t("Только просмотр профиля."), 13, 0x99FFFFFF, false);
        sub.setLineSpacing(AndroidUtilities.dp(2), 1f);
        list.addView(sub, mgn(0, 0, 0, 12));

        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        list.addView(grid, TelegyouUi.matchWrap());
        render(c);
    }

    private void render(Context c) {
        grid.removeAllViews();
        ArrayList<AstralyouGifts.Gift> gs = AstralyouGifts.list(uid, currentAccount);
        if (gs.isEmpty()) {
            TextView e = TelegyouUi.text(c, self ? TelegyouLang.t("Пока пусто — нажми ＋ вверху") : TelegyouLang.t("Подарков нет"),
                    15, 0x80FFFFFF, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, AndroidUtilities.dp(50), 0, AndroidUtilities.dp(50));
            grid.addView(e, TelegyouUi.matchWrap());
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < gs.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row, mgn(0, 0, 0, 8));
            }
            row.addView(card(c, gs.get(i)), cell());
        }
        if (gs.size() % 3 != 0) {
            int fill = 3 - gs.size() % 3;
            LinearLayout last = row;
            for (int i = 0; i < fill; i++) {
                last.addView(new View(c), cell());
            }
        }
    }

    private LinearLayout.LayoutParams mgn(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.leftMargin = TelegyouUi.dp(l);
        p.topMargin = TelegyouUi.dp(t);
        p.rightMargin = TelegyouUi.dp(r);
        p.bottomMargin = TelegyouUi.dp(b);
        return p;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = TelegyouUi.dp(6);
        return lp;
    }

    private View card(Context c, final AstralyouGifts.Gift g) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(TelegyouUi.glass(18));
        box.setPadding(TelegyouUi.dp(8), TelegyouUi.dp(14), TelegyouUi.dp(8), TelegyouUi.dp(12));
        TextView art = TelegyouUi.text(c, g.art.length() > 0 ? g.art : "🎁", 32, Color.WHITE, false);
        art.setGravity(Gravity.CENTER);
        box.addView(art, TelegyouUi.matchWrap());
        TextView tt = TelegyouUi.text(c, g.title + (g.hidden ? " (скрыт)" : ""), 12, Color.WHITE, true);
        tt.setGravity(Gravity.CENTER);
        tt.setMaxLines(2);
        box.addView(tt, mgn(0, 4, 0, 0));
        String tags = (g.worn ? "👤 " : "") + (g.pinned ? "★ " : "") + (g.sale > 0 ? "🏷 " + trim(g.sale) : "");
        if (tags.length() > 0) {
            TextView tg = TelegyouUi.text(c, tags, 11, 0xB3FFFFFF, false);
            tg.setGravity(Gravity.CENTER);
            box.addView(tg, mgn(0, 3, 0, 0));
        }
        if (self) {
            box.setOnClickListener(v -> menu(v.getContext(), g));
        }
        return box;
    }

    private String trim(long nano) {
        double d = nano / 1000000000.0;
        long l = Math.round(d);
        return Math.abs(d - l) < 0.01 ? String.valueOf(l) + " TON" : String.format(java.util.Locale.US, "%.2f", d) + " TON";
    }

    private void addDialog(Context c) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(12), AndroidUtilities.dp(20), 0);
        final EditText name = new EditText(c);
        name.setHint(TelegyouLang.t("Название, напр. Роза #123"));
        name.setSingleLine(true);
        col.addView(name);
        final String[] chosen = {"🎁"};
        LinearLayout emoRow = new LinearLayout(c);
        emoRow.setOrientation(LinearLayout.HORIZONTAL);
        for (final String e : EMO) {
            TextView t = new TextView(c);
            t.setText(e);
            t.setTextSize(22);
            t.setPadding(AndroidUtilities.dp(7), AndroidUtilities.dp(8), AndroidUtilities.dp(7), AndroidUtilities.dp(8));
            t.setOnClickListener(v -> chosen[0] = e);
            emoRow.addView(t);
        }
        col.addView(emoRow);
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(TelegyouLang.t("Новый подарок"))
                .setView(col)
                .setPositiveButton(TelegyouLang.t("Добавить"), (d2, w) -> {
                    String t0 = name.getText().toString().trim();
                    if (t0.length() == 0) {
                        return;
                    }
                    AstralyouGifts.addGift(currentAccount, UserConfig.getInstance(currentAccount).getClientUserId(), t0, chosen[0]);
                    rebuild();
                })
                .setNegativeButton(TelegyouLang.t("Отмена"), null)
                .show();
    }

    private void menu(Context c, final AstralyouGifts.Gift g) {
        final String[] acts = {"worn", "pin", "hide", g.sale > 0 ? "unsale" : "sale", "note", "del"};
        String[] opts = new String[]{
                g.worn ? TelegyouLang.t("Снять с ника") : "👤 " + TelegyouLang.t("Надеть у ника"),
                g.pinned ? TelegyouLang.t("Открепить") : "★ " + TelegyouLang.t("Закрепить"),
                g.hidden ? TelegyouLang.t("Показать") : TelegyouLang.t("Скрыть"),
                g.sale > 0 ? TelegyouLang.t("Снять с продажи") : "🏷 " + TelegyouLang.t("Продать (TON)"),
                TelegyouLang.t("Заметка"),
                TelegyouLang.t("Удалить"),
        };
        final long uid2 = UserConfig.getInstance(currentAccount).getClientUserId();
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(g.art + " " + g.title)
                .setItems(opts, (d, which) -> {
                    String a = acts[which];
                    if ("worn".equals(a)) {
                        AstralyouGifts.toggle(currentAccount, uid2, g.id, "worn");
                    } else if ("pin".equals(a)) {
                        AstralyouGifts.toggle(currentAccount, uid2, g.id, "pin");
                    } else if ("hide".equals(a)) {
                        AstralyouGifts.toggle(currentAccount, uid2, g.id, "hide");
                    } else if ("del".equals(a)) {
                        AstralyouGifts.removeGift(currentAccount, uid2, g.id);
                    } else if ("sale".equals(a)) {
                        saleDialog(c, g, uid2, false);
                        return;
                    } else if ("unsale".equals(a)) {
                        AstralyouGifts.setSale(currentAccount, uid2, g.id, 0);
                    } else if ("note".equals(a)) {
                        noteDialog(c, g, uid2);
                        return;
                    }
                    rebuild();
                })
                .show();
    }

    private void saleDialog(final Context c, final AstralyouGifts.Gift g, final long uid2, final boolean again) {
        final EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setHint(TelegyouLang.t("цена или 0"));
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("🏷 " + g.title)
                .setView(e)
                .setPositiveButton(TelegyouLang.t("OK"), (d, w) -> {
                    double ton = 0;
                    try {
                        ton = Double.parseDouble(e.getText().toString().replace(",", "."));
                    } catch (Throwable ignored) {
                    }
                    AstralyouGifts.setSale(currentAccount, uid2, g.id, ton <= 0 ? 0 : (long) (ton * 1000000000L));
                    rebuild();
                })
                .show();
    }

    private void noteDialog(final Context c, final AstralyouGifts.Gift g, final long uid2) {
        final EditText e = new EditText(c);
        e.setText(g.note);
        e.setHint(TelegyouLang.t("за что подарок"));
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(g.art + " " + g.title)
                .setView(e)
                .setPositiveButton(TelegyouLang.t("OK"), (d, w) -> {
                    AstralyouGifts.setNote(currentAccount, uid2, g.id, e.getText().toString());
                    rebuild();
                })
                .show();
    }
}
