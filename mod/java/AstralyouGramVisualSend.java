package org.telegram.ui.Wallet;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.TranslateAnimation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AstralyouLicense;
import org.telegram.messenger.AstralyouVisual;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Astralyou: визуальная отправка Gram —_bottom sheet в стиле родного Wallet.
 * Логика P2P в AstralyouVisual.gramSend (сервер). Реальные TON не трогаются.
 */
public final class AstralyouGramVisualSend {
    private AstralyouGramVisualSend() {}

    private static final int BG = 0xFF212D38;
    private static final int PIL = 0xFF2B3945;
    private static final int TXT = Color.WHITE;
    private static final int SUB = 0x99FFFFFF;
    private static final int ERR = 0xFFFF6B6B;
    private static final int OKC = 0xFF4DCB88;
    private static final int[] PAL = {0xFFE17076, 0xFFEDAE49, 0xFFA280DC, 0xFF54AE9A, 0xFF009CDB, 0xFFFFD60A};

    private static Dialog cur;

    public static void show(Context c, int account, long uid) {
        if (c == null || !AstralyouLicense.has(c)) return;
        long b = AstralyouVisual.cardBalance(uid, account);
        if (b < 0) b = AstralyouVisual.getSelfCardBalance(account, uid);
        openSend(c, account, uid, Math.max(0L, b), "");
    }

    /** Точка входа из профиля: свой — просто форма; чужой — предзаполняем получателя. */
    public static void showFlow(Context c, int account, long profileUid, boolean isSelf) {
        if (c == null || !AstralyouLicense.has(c)) return;
        long me = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (isSelf) {
            show(c, account, me);
            return;
        }
        long b = AstralyouVisual.cardBalance(me, account);
        if (b < 0) return;
        String pre = AstralyouVisual.usernameFor(profileUid, account);
        if (pre == null || pre.length() == 0) pre = String.valueOf(profileUid);
        openSend(c, account, me, b, "@" + pre);
    }

    // ---------- лист 1: форма ----------

    private static void openSend(Context c, int account, long uid, long avail, String preset) {
        LinearLayout root = sheet(c);

        root.addView(header(c, "Отправить Gram"));

        // получатель: пилюля с аватаром
        ImageView av = new ImageView(c);
        av.setImageBitmap(avatar(c, "?", 0));
        LinearLayout pill = row(c);
        pill.addView(av, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)));
        EditText to = new EditText(c);
        to.setSingleLine(true);
        to.setHint("Кому: @username или id");
        to.setTextColor(TXT);
        to.setHintTextColor(SUB);
        to.setTextSize(15);
        to.setBackground(null);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(c, 10);
        pill.addView(to, tp);
        root.addView(pill, fieldMgn(c));

        TextView who = sub(c);
        root.addView(who, mgn(c, 50, 2, 0, 6));

        // живое превью получателя: аватар + имя после паузы ввода
        final android.os.Handler hnd = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] pend = new Runnable[1];
        final String[] lastQ = new String[1];
        final ImageView[] avf = {av};
        to.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c2, int d) {}
            public void onTextChanged(CharSequence a, int b, int c2, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                String q = e.toString().trim().toLowerCase(java.util.Locale.US);
                if (q.equals(lastQ[0])) return;
                lastQ[0] = q;
                if (pend[0] != null) hnd.removeCallbacks(pend[0]);
                if (q.length() < 4 && !q.matches("[0-9]{1,19}")) { who.setVisibility(View.GONE); return; }
                pend[0] = () -> lookUp(c, account, q, avf[0], who);
                hnd.postDelayed(pend[0], 550);
            }
        });

        if (preset.length() > 0) {
            to.setText(preset);
            lastQ[0] = preset.trim().toLowerCase(java.util.Locale.US);
            pend[0] = () -> lookUp(c, account, preset.trim(), av, who);
            hnd.postDelayed(pend[0], 100);
        }

        // сумма
        EditText amount = new EditText(c);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setHint("0");
        amount.setTextColor(TXT);
        amount.setHintTextColor(0x4DFFFFFF);
        amount.setTextSize(34);
        amount.setGravity(Gravity.CENTER);
        amount.setSingleLine(true);
        amount.setBackground(null);
        root.addView(amount, mgn(c, 0, 12, 0, 0));

        TextView acc = new TextView(c);
        acc.setTextSize(13);
        acc.setTextColor(SUB);
        acc.setGravity(Gravity.CENTER);
        acc.setText("Доступно: " + ton(avail) + " Gram");
        root.addView(acc, mgn(c, 0, 0, 0, 10));

        EditText note = new EditText(c);
        note.setSingleLine(true);
        note.setHint("Комментарий (необязательно)");
        note.setTextColor(TXT);
        note.setHintTextColor(SUB);
        note.setTextSize(14);
        note.setBackground(null);
        LinearLayout npill = row(c);
        npill.addView(note, lineP(c));
        root.addView(npill, fieldMgn(c));

        TextView err = new TextView(c);
        err.setTextSize(13);
        err.setTextColor(ERR);
        err.setVisibility(View.GONE);
        root.addView(err, mgn(c, 4, 2, 4, 2));

        TextView btn = bigBtn(c, "Продолжить");
        root.addView(btn, mgn(c, 0, 10, 0, 14));

        final Dialog d = present(c, root);
        btn.setOnClickListener(v -> {
            String r = to.getText().toString().trim();
            long nano = parse(amount.getText().toString());
            if (r.length() == 0) { fail(err, "Укажи получателя."); return; }
            if (nano <= 0) { fail(err, "Введи корректную сумму (до 9 знаков после запятой)."); return; }
            if (nano > avail) { fail(err, "Недостаточно Gram на визуальном балансе."); return; }
            openConfirm(c, account, uid, r, nano, note.getText().toString().trim(), avail, d);
        });
        slideIn(root);
    }

    // ---------- лист 2: подтверждение ----------

    private static void openConfirm(Context c, int account, long uid, String to, long nano,
                                    String note, long avail, Dialog prev) {
        LinearLayout root = sheet(c);
        root.addView(header(c, "Подтверждение"));

        ImageView av = new ImageView(c);
        av.setImageBitmap(avatar(c, to.replace("@", ""), idHint(c, account, to)));
        LinearLayout avwrap = new LinearLayout(c);
        avwrap.setGravity(Gravity.CENTER);
        avwrap.addView(av, new LinearLayout.LayoutParams(dp(c, 64), dp(c, 64)));
        root.addView(avwrap, mgn(c, 0, 6, 0, 8));

        root.addView(center(c, to, 16, TXT, true), mgn(c, 16, 0, 16, 2));
        root.addView(center(c, "Новый баланс: " + ton(avail - nano) + " Gram", 13, SUB, false), mgn(c, 16, 0, 16, 14));
        root.addView(center(c, ton(nano) + " Gram", 40, TXT, true), mgn(c, 0, 6, 0, 4));
        if (note.length() > 0) {
            root.addView(center(c, "«" + note + "»", 13, SUB, false), mgn(c, 24, 0, 24, 8));
        }

        root.addView(divider(c), mgn(c, 16, 10, 16, 10));
        root.addView(kv(c, "Комиссия сети", "0 Gram"), mgn(c, 0, 4, 0, 4));
        root.addView(kv(c, "Получатель получит", ton(nano) + " Gram"), mgn(c, 0, 4, 0, 4));
        TextView warn = center(c, "Это визуальная операция. Реальные TON не отправляются.", 12, SUB, false);
        root.addView(warn, mgn(c, 24, 12, 24, 4));

        TextView err = new TextView(c);
        err.setTextSize(13);
        err.setTextColor(ERR);
        err.setGravity(Gravity.CENTER);
        err.setVisibility(View.GONE);
        root.addView(err, mgn(c, 8, 2, 8, 2));

        TextView go = bigBtn(c, "Отправить");
        root.addView(go, mgn(c, 0, 10, 0, 12));

        final Dialog d = present(c, root);
        slideIn(root);
        go.setOnClickListener(v -> {
            go.setEnabled(false);
            go.setText("Отправка…");
            final FrameLayout stage = new FrameLayout(c);
            stage.setPadding(dp(c, 24), dp(c, 48), dp(c, 24), dp(c, 48));
            ProgressBar pb = new ProgressBar(c);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(c, 32), dp(c, 32));
            pl.gravity = Gravity.CENTER;
            stage.addView(pb, pl);
            d.setContentView(stage);
            AstralyouVisual.gramSend(account, to, nano, note, (res, e) -> {
                if (e == null) {
                    prev.dismiss();
                    long nb = res != null ? Math.max(0L, res.optLong("balance", 0L)) : Math.max(0L, avail - nano);
                    saveHistory(c, account, uid, to, nano);
                    openDone(c, d, to, nano, nb);
                } else {
                    d.setContentView(rebuildConfirm(c, root, err, mapErr(e), go));
                    slideIn(root);
                }
            });
        });
    }

    private static LinearLayout rebuildConfirm(Context c, LinearLayout root, TextView err, String msg, TextView go) {
        err.setText(msg);
        err.setVisibility(View.VISIBLE);
        go.setEnabled(true);
        go.setText("Отправить");
        return root;
    }

    // ---------- лист 3: успех ----------

    private static void openDone(Context c, Dialog d, String to, long nano, long newBal) {
        LinearLayout root = sheet(c);
        FrameLayout circle = new FrameLayout(c);
        GradientDrawable bgd = new GradientDrawable();
        bgd.setShape(GradientDrawable.OVAL);
        bgd.setColor(OKC);
        circle.setBackground(bgd);
        TextView tick = new TextView(c);
        tick.setText("\u2713");
        tick.setTextColor(Color.WHITE);
        tick.setTextSize(30);
        tick.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        circle.addView(tick, tl);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(c, 72), dp(c, 72));
        cl.gravity = Gravity.CENTER;
        cl.topMargin = dp(c, 26);
        root.addView(circle, cl);

        root.addView(center(c, "Gram отправлены", 20, TXT, true), mgn(c, 16, 16, 16, 4));
        root.addView(center(c, ton(nano) + " Gram → " + to, 14, SUB, false), mgn(c, 16, 0, 16, 2));
        root.addView(center(c, "Новый баланс: " + ton(newBal) + " Gram", 14, SUB, false), mgn(c, 16, 0, 16, 2));
        root.addView(center(c, "У получателя с Astralyou баланс обновится при открытии профиля.", 12, SUB, false), mgn(c, 32, 10, 32, 4));

        TextView ok = bigBtn(c, "Готово");
        root.addView(ok, mgn(c, 0, 16, 0, 18));
        ok.setOnClickListener(v -> d.dismiss());
        slideIn(root);
    }

    private static void lookUp(Context c, int account, String q, ImageView av, TextView who) {
        AstralyouVisual.resolvePeer(account, q, id -> {
            if (id == null || id <= 0) {
                who.setText("не найдено");
                who.setVisibility(View.VISIBLE);
                av.setImageBitmap(avatar(c, q, 0));
                return;
            }
            String name = "";
            try {
                TLRPC.User u = MessagesController.getInstance(account).getUser(id);
                if (u != null) name = u.first_name != null ? u.first_name : (u.username != null ? u.username : "");
            } catch (Throwable ignored) {
            }
            who.setText((name.length() > 0 ? name + " · " : "") + "@" + q.replace("@", "") + " · id " + id);
            who.setVisibility(View.VISIBLE);
            av.setImageBitmap(avatar(c, name.length() > 0 ? name : q, id));
        });
    }

    // ---------- helpers ----------

    private static LinearLayout sheet(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(BG);
        float r = dp(c, 20);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(g);
        root.setPadding(0, dp(c, 8), 0, dp(c, 10));
        return root;
    }

    private static Dialog present(Context c, View content) {
        ScrollView sv = new ScrollView(c);
        sv.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(sv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setCanceledOnTouchOutside(true);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.6f;
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setAttributes(lp);
        }
        cur = d;
        d.show();
        return d;
    }

    private static void slideIn(View root) {
        TranslateAnimation a = new TranslateAnimation(
                TranslateAnimation.RELATIVE_TO_SELF, 0, TranslateAnimation.RELATIVE_TO_SELF, 0,
                TranslateAnimation.RELATIVE_TO_SELF, 1f, TranslateAnimation.RELATIVE_TO_SELF, 0);
        a.setDuration(220);
        root.startAnimation(a);
    }

    private static LinearLayout header(Context c, String title) {
        LinearLayout h = new LinearLayout(c);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(TXT);
        t.setTextSize(17);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.leftMargin = dp(c, 16);
        h.addView(t, tl);
        TextView x = new TextView(c);
        x.setText("\u2715");
        x.setTextColor(SUB);
        x.setTextSize(18);
        x.setPadding(dp(c, 14), dp(c, 6), dp(c, 16), dp(c, 6));
        x.setOnClickListener(v -> { if (cur != null) cur.dismiss(); });
        h.addView(x);
        return h;
    }

    private static LinearLayout row(Context c) {
        LinearLayout ll = new LinearLayout(c);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        ll.setGravity(Gravity.CENTER_VERTICAL);
        ll.setBackground(pill());
        int p = dp(c, 8);
        ll.setPadding(p, p / 2, p * 2, p / 2);
        return ll;
    }

    private static LinearLayout.LayoutParams lineP(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = dp(c, 10);
        return p;
    }

    private static LinearLayout.LayoutParams fieldMgn(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(c, 16);
        p.rightMargin = dp(c, 16);
        p.topMargin = dp(c, 8);
        return p;
    }

    private static GradientDrawable pill() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(PIL);
        g.setCornerRadius(1000);
        return g;
    }

    private static TextView center(Context c, String s, int sp, int col, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private static TextView sub(Context c) {
        TextView t = center(c, "", 12, SUB, false);
        t.setVisibility(View.GONE);
        return t;
    }

    private static View kv(Context c, String k, String v) {
        LinearLayout ll = new LinearLayout(c);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        TextView tk = new TextView(c);
        tk.setText(k);
        tk.setTextSize(14);
        tk.setTextColor(SUB);
        LinearLayout.LayoutParams t1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        t1.leftMargin = dp(c, 20);
        ll.addView(tk, t1);
        TextView tv = new TextView(c);
        tv.setText(v);
        tv.setTextSize(14);
        tv.setTextColor(TXT);
        tv.setGravity(Gravity.END);
        t1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        t1.rightMargin = dp(c, 20);
        ll.addView(tv, t1);
        return ll;
    }

    private static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0x1FFFFFFF);
        return v;
    }

    private static TextView bigBtn(Context c, String s) {
        TextView b = new TextView(c);
        b.setText(s);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(c, 15), 0, dp(c, 15));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF7C5CFF, 0xFF42A5F5});
        g.setCornerRadius(dp(c, 15));
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(c, 16);
        p.rightMargin = dp(c, 16);
        b.setLayoutParams(p);
        return b;
    }

    private static void fail(TextView err, String msg) {
        err.setText(msg);
        err.setVisibility(View.VISIBLE);
    }

    private static long parse(String s) {
        try {
            BigDecimal v = new BigDecimal(s.trim().replace(',', '.'));
            if (v.signum() <= 0 || v.scale() > 9) return -1;
            return v.multiply(new BigDecimal("1000000000")).setScale(0, RoundingMode.DOWN).longValueExact();
        } catch (Throwable t) {
            return -1;
        }
    }

    private static long idHint(Context c, int account, String to) {
        try {
            String r = to.toLowerCase(java.util.Locale.US).replace("@", "");
            if (r.matches("[0-9]{1,19}")) return Long.parseLong(r);
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static Bitmap avatar(Context c, String key, long id) {
        int sz = dp(c, 40);
        Bitmap b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        int idx = (int) (id != 0 ? (Math.abs(id) % PAL.length) : Math.abs(key.hashCode()) % PAL.length);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, sz, sz, PAL[idx], PAL[(idx + 1) % PAL.length], Shader.TileMode.CLAMP));
        cv.drawCircle(sz / 2f, sz / 2f, sz / 2f, p);
        p.setShader(null);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(sz * 0.46f);
        String ch = key.length() > 0 ? String.valueOf(Character.toUpperCase(key.charAt(0))) : "?";
        Paint.FontMetrics fm = p.getFontMetrics();
        cv.drawText(ch, sz / 2f, sz / 2f - (fm.ascent + fm.descent) / 2f, p);
        return b;
    }

    private static void saveHistory(Context c, int account, long uid, String to, long nano) {
        SharedPreferences p = c.getSharedPreferences("astralyou_visual_gram_transfers", Context.MODE_PRIVATE);
        String key = "u_" + uid + "_history";
        String old = p.getString(key, "");
        String row = System.currentTimeMillis() + "|" + to.replace("|", " ") + "|" + nano;
        p.edit().putString(key, row + (old.length() == 0 ? "" : "\n" + old)).apply();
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

    private static String ton(long nano) {
        return BigDecimal.valueOf(nano, 9).stripTrailingZeros().toPlainString();
    }

    private static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static LinearLayout.LayoutParams mgn(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }
}
