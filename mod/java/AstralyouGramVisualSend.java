package org.telegram.ui.Wallet;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AstralyouLicense;
import org.telegram.messenger.AstralyouVisual;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Локальная визуальная отправка Gram. Не создаёт TON-транзакций и не обращается к сети. */
public final class AstralyouGramVisualSend {
    private AstralyouGramVisualSend() {}

    public static void show(Context context, int account, long userId) {
        if (context == null || !AstralyouLicense.has(context)) return;
        long balance = AstralyouVisual.cardBalance(userId, account);
        if (balance < 0) return;

        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 20);
        form.setPadding(pad, dp(context, 8), pad, 0);
        EditText recipient = field(context, "Получатель (@username или адрес)", InputType.TYPE_CLASS_TEXT);
        EditText amount = field(context, "Сумма Gram", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(recipient);
        form.addView(amount);
        TextView available = new TextView(context);
        available.setTextColor(Color.LTGRAY);
        available.setText("Доступно: " + ton(balance) + " Gram");
        available.setPadding(0, dp(context, 10), 0, 0);
        form.addView(available);

        new AlertDialog.Builder(context, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Визуальная отправка Gram")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Продолжить", (d, w) -> confirm(context, account, userId,
                        recipient.getText().toString().trim(), amount.getText().toString().trim()))
                .show();
    }

    private static void confirm(Context c, int account, long uid, String to, String amountText) {
        if (to.length() == 0) {
            error(c, "Укажи получателя.");
            return;
        }
        final long nano;
        try {
            BigDecimal value = new BigDecimal(amountText.replace(',', '.'));
            if (value.signum() <= 0 || value.scale() > 9) throw new Exception();
            nano = value.multiply(new BigDecimal("1000000000")).setScale(0, RoundingMode.DOWN).longValueExact();
        } catch (Throwable t) {
            error(c, "Введи корректную сумму (до 9 знаков после запятой).");
            return;
        }
        long current = AstralyouVisual.cardBalance(uid, account);
        if (current < nano) {
            error(c, "Недостаточно Gram на визуальном балансе.");
            return;
        }
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Подтвердить перевод?")
                .setMessage("Получатель: " + to + "\nСумма: " + ton(nano) + " Gram\n\nБалансы изменятся на сервере: у тебя списание, у получателя зачисление (если он на Astralyou с активным ключом). Реальные TON не отправляются.")
                .setNegativeButton("Назад", null)
                .setPositiveButton("Подтвердить", (dialog, which) ->
                        org.telegram.messenger.AstralyouVisual.gramSend(account, to, nano, "", (res, err) -> {
                            if (err != null) {
                                error(c, mapErr(err));
                                return;
                            }
                            long newBal = res != null ? Math.max(0L, res.optLong("balance", 0L)) : Math.max(0L, current - nano);
                            saveHistory(c, account, uid, to, nano);
                            new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                                    .setTitle("Gram отправлены")
                                    .setMessage("Перевод выполнен.\nПолучатель: " + to + "\nСумма: " + ton(nano) + " Gram\nНовый баланс: " + ton(newBal) + " Gram\n\nРеальная TON-транзакция не создавалась.")
                                    .setPositiveButton("Готово", null)
                                    .show();
                        }))
                .show();
    }

    private static String mapErr(String e) {
        if ("license".equals(e)) return "Нужен активный ключ Astralyou.";
        if ("insufficient".equals(e)) return "Недостаточно Gram на серверном балансе.";
        if ("recipient".equals(e)) return "Получатель не найден. Введи @username или числовой tg id.";
        if ("self".equals(e)) return "Себе отправлять нельзя.";
        if ("no_card".equals(e)) return "Карточка ещё не сохранена на сервер: Настройки → Ключ доступа → Сохранить.";
        if ("amount".equals(e)) return "Проверь сумму.";
        return "Сервер недоступен. Попробуй ещё раз.";
    }

    private static void saveHistory(Context c, int account, long uid, String to, long nano) {
        SharedPreferences p = c.getSharedPreferences("astralyou_visual_gram_transfers", Context.MODE_PRIVATE);
        String key = "u_" + uid + "_history";
        String old = p.getString(key, "");
        String row = System.currentTimeMillis() + "|" + to.replace("|", " ") + "|" + nano;
        p.edit().putString(key, row + (old.length() == 0 ? "" : "\n" + old)).apply();
    }

    private static EditText field(Context c, String hint, int type) {
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x99FFFFFF);
        e.setHint(hint);
        e.setInputType(type);
        return e;
    }

    private static void error(Context c, String message) {
        new AlertDialog.Builder(c, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setMessage(message).setPositiveButton("ОК", null).show();
    }

    private static String ton(long nano) {
        return BigDecimal.valueOf(nano, 9).stripTrailingZeros().toPlainString();
    }

    private static int dp(Context c, int value) {
        return (int) (value * c.getResources().getDisplayMetrics().density + 0.5f);
    }
}
