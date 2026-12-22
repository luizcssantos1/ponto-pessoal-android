package br.com.pontopessoal;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final long PRIMARY_DEBOUNCE_MS = 1500L;
    private static final long SNACKBAR_DURATION_MS = 5000L;
    private static final int REQ_EXPORT_CSV = 12;
    private static final int REQ_EXPORT_JSON = 13;
    private static final int REQ_NOTIF_PERM = 14;
    private static final int REQ_IMPORT_JSON = 15;

    private Store store;
    private LocalDate date = LocalDate.now();
    private YearMonth month = YearMonth.now();
    private String page = "Hoje";
    private LinearLayout body;
    private TextView clock, worked, lunchTimer;
    private TextView notifStatusBadge, alarmStatusBadge;
    private Button primaryPunchButton;
    private LinearLayout snackbarView;
    private TextView snackbarMessage, snackbarAction;

    private long primaryLockUntil = 0L;
    private long snackbarUntil = 0L;
    private String snackbarText;
    private Runnable snackbarUndo;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int bg = 0xff101820, panel = 0xff1d2a34, surfaceAlt = 0xff273845;
    private final int fg = 0xfff3f6fa, muted = 0xffb1c2cf, accent = 0xff86e3bc, danger = 0xffff8a80;
    private final int badgeActiveBg = 0xff1e3d32, badgePendingBg = 0xff3f341c, badgePendingFg = 0xfff6c86e;

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("EEE, dd 'de' MMMM", PT_BR);
    private final DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", PT_BR);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshClock();
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable unlockPrimary = () -> {
        if (primaryPunchButton != null) setButtonEnabled(primaryPunchButton, true);
    };

    private final Runnable hideSnackbar = this::clearSnackbar;

    private int dp(float n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        ReminderReceiver.channel(this);
        show();
        if (!store.prefs.getBoolean("asked_notifications", false)) {
            store.prefs.edit().putBoolean("asked_notifications", true).apply();
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF_PERM);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ReminderReceiver.scheduleAll(this);
        refreshPermissionStatuses();
        syncTransientUi();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(unlockPrimary);
        handler.removeCallbacks(hideSnackbar);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF_PERM) {
            ReminderReceiver.scheduleAll(this);
            refreshPermissionStatuses();
        }
    }

    private int now() {
        LocalTime t = LocalTime.now();
        return t.getHour() * 60 + t.getMinute();
    }

    private void refreshClock() {
        if (lunchTimer != null) {
            int[] p = store.read(date);
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                int left = due * 60 - LocalTime.now().toSecondOfDay();
                long n = Math.abs((long) left);
                lunchTimer.setText((left >= 0 ? "Retorno em " : "Intervalo excedido em ")
                        + String.format(Locale.ROOT, "%02d:%02d:%02d", n / 3600, (n / 60) % 60, n % 60));
            }
        }
        if (clock != null) clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        if (worked != null) {
            int[] p = store.read(date);
            worked.setText(Hours.dayStatus(p, date.equals(LocalDate.now()), store.workday(date), store.atypical(date), now()));
        }
    }

    private GradientDrawable shape(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private void add(LinearLayout p, View v) {
        p.addView(v, new LinearLayout.LayoutParams(-1, -2));
    }

    private void gap(LinearLayout p, int n) {
        View v = new View(this);
        p.addView(v, new LinearLayout.LayoutParams(1, dp(n)));
    }

    private LinearLayout card() {
        LinearLayout l = vertical();
        l.setBackground(shape(panel, 18));
        l.setPadding(dp(16), dp(15), dp(16), dp(15));
        add(body, l);
        gap(body, 12);
        return l;
    }

    private Button button(String s, boolean primary, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(primary ? bg : fg);
        b.setTextSize(14);
        b.setBackground(shape(primary ? accent : 0xff344753, 12));
        b.setMinHeight(dp(48));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private void setButtonEnabled(Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setClickable(enabled);
        b.setAlpha(enabled ? 1f : 0.35f);
    }

    private Button wide(LinearLayout l, String s, boolean primary, Runnable r) {
        Button b = button(s, primary, r);
        add(l, b);
        gap(l, 8);
        return b;
    }

    private void weighted(LinearLayout l, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        l.addView(v, lp);
    }

    private void clearSnackbar() {
        handler.removeCallbacks(hideSnackbar);
        snackbarText = null;
        snackbarUndo = null;
        snackbarUntil = 0L;
        if (snackbarView != null) snackbarView.setVisibility(View.GONE);
    }

    private void syncTransientUi() {
        handler.removeCallbacks(unlockPrimary);
        handler.removeCallbacks(hideSnackbar);
        long nowMs = SystemClock.elapsedRealtime();

        if (primaryPunchButton != null) {
            long lockRem = primaryLockUntil - nowMs;
            if (lockRem > 0) {
                setButtonEnabled(primaryPunchButton, false);
                handler.postDelayed(unlockPrimary, lockRem);
            } else {
                setButtonEnabled(primaryPunchButton, true);
            }
        }

        if (snackbarView != null) {
            long snackRem = snackbarUntil - nowMs;
            if (snackbarText != null && snackRem > 0) {
                snackbarMessage.setText(snackbarText);
                snackbarAction.setVisibility(snackbarUndo != null ? View.VISIBLE : View.GONE);
                snackbarAction.setOnClickListener(v -> {
                    Runnable action = snackbarUndo;
                    if (action != null) action.run();
                });
                snackbarView.setVisibility(View.VISIBLE);
                handler.postDelayed(hideSnackbar, snackRem);
            } else {
                clearSnackbar();
            }
        }
    }

    private void show() {
        clock = null;
        worked = null;
        lunchTimer = null;
        primaryPunchButton = null;
        notifStatusBadge = null;
        alarmStatusBadge = null;

        LinearLayout root = vertical();
        root.setBackgroundColor(bg);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        add(root, label("Ponto Pessoal", 25, fg, true));
        gap(root, 3);
        add(root, label("Seu controle de jornada", 13, muted, false));
        gap(root, 12);

        FrameLayout contentFrame = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = vertical();
        scroll.addView(body);
        contentFrame.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        snackbarView = horizontal();
        snackbarView.setBackground(shape(surfaceAlt, 12));
        snackbarView.setPadding(dp(14), dp(10), dp(10), dp(10));
        snackbarView.setElevation(dp(6));
        snackbarView.setVisibility(View.GONE);
        snackbarMessage = label("", 14, fg, false);
        snackbarView.addView(snackbarMessage, new LinearLayout.LayoutParams(0, -2, 1));
        snackbarAction = label("Desfazer", 14, accent, true);
        snackbarAction.setPadding(dp(12), dp(8), dp(8), dp(8));
        snackbarAction.setClickable(true);
        snackbarAction.setFocusable(true);
        snackbarView.addView(snackbarAction, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams snackLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        snackLp.setMargins(0, 0, 0, dp(8));
        contentFrame.addView(snackbarView, snackLp);

        root.addView(contentFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = horizontal();
        for (String p : new String[]{"Hoje", "Histórico", "Ajustes"}) {
            weighted(nav, button(p, p.equals(page), () -> {
                clearSnackbar();
                page = p;
                if (p.equals("Hoje")) date = LocalDate.now();
                show();
            }));
        }
        add(root, nav);
        setContentView(root);

        if (page.equals("Hoje")) day();
        else if (page.equals("Histórico")) history();
        else settings();

        refreshClock();
        syncTransientUi();
    }

    private void day() {
        boolean isToday = date.equals(LocalDate.now());
        boolean isWorkday = store.workday(date);
        String atypical = store.atypical(date);
        boolean expected = store.expectedWorkday(date);

        LinearLayout header = card();
        LinearLayout bar = horizontal();
        Button prevDay = button("‹", false, () -> {
            clearSnackbar();
            date = date.minusDays(1);
            show();
        });
        prevDay.setContentDescription("Dia anterior");
        bar.addView(prevDay);

        TextView d = label(date.format(dateFormat), 15, fg, true);
        d.setGravity(Gravity.CENTER);
        weighted(bar, d);

        Button nextDay = button("›", false, () -> {
            if (date.isBefore(LocalDate.now())) {
                clearSnackbar();
                date = date.plusDays(1);
                show();
            }
        });
        nextDay.setContentDescription("Próximo dia");
        setButtonEnabled(nextDay, date.isBefore(LocalDate.now()));
        bar.addView(nextDay);

        add(header, bar);
        gap(header, 10);

        if (isToday) {
            clock = label("", 40, fg, true);
            clock.setGravity(Gravity.CENTER);
            add(header, clock);
        } else {
            wide(header, "Voltar para hoje", false, () -> {
                clearSnackbar();
                date = LocalDate.now();
                show();
            });
        }

        int[] p = store.read(date);
        boolean hasAny = Hours.hasAny(p);
        int next = -1;
        for (int i = 0; i < 4; i++) {
            if (p[i] < 0) {
                next = i;
                break;
            }
        }

        if (isToday && next >= 0) {
            final int slot = next;
            primaryPunchButton = wide(header, "Registrar " + Hours.LABELS[slot].toLowerCase(PT_BR), true,
                    () -> registerPrimaryPunch(slot));
            if (!expected) {
                String reason = atypical != null ? atypical : "Dia não útil";
                add(header, label(reason + ": meta zerada; batidas contam como extra.", 13, muted, false));
            }
        } else if (next < 0) {
            add(header, label("Jornada registrada", 14, accent, true));
        } else if (atypical != null && !hasAny) {
            add(header, label(atypical + " • Meta zerada", 14, muted, true));
        } else if (!isWorkday && !hasAny) {
            add(header, label("Dia não útil", 14, muted, true));
        } else {
            add(header, label("Registro anterior", 14, accent, true));
        }

        if (OfficialShortcut.configured(store)) {
            gap(header, 6);
            wide(header, "Abrir ponto oficial (" + OfficialShortcut.label(store) + ")", false, this::openOfficialShortcut);
        }

        if (isToday && Hours.lunchActive(p)) {
            LinearLayout lunch = card();
            add(lunch, label("Intervalo de almoço", 18, fg, true));
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                add(lunch, label("Retorno previsto: " + Hours.clock(due), 20, accent, true));
                lunchTimer = label("", 26, fg, true);
                add(lunch, lunchTimer);
            } else {
                add(lunch, label("Retorno fora do dia: ajuste o registro.", 14, muted, false));
            }
        }

        LinearLayout stats = card();
        add(stats, label("Horas trabalhadas", 13, muted, false));
        worked = label("", 30, (!expected && !hasAny) ? muted : accent, true);
        add(stats, worked);

        int target = store.dayTarget(date);
        String metaText;
        if (atypical != null && target == 0) {
            metaText = "Meta: " + Hours.duration(0) + " (" + atypical.toLowerCase(PT_BR) + ")";
        } else if (!isWorkday && target == 0) {
            metaText = "Meta: " + Hours.duration(0) + " (dia não útil)";
        } else {
            metaText = "Meta: " + Hours.duration(target);
        }
        add(stats, label(metaText, 14, muted, false));

        int total = Hours.worked(p);
        if (total >= 0) {
            int bal = store.dayBalance(date);
            String balText = "Saldo do dia: " + Hours.balance(bal);
            if (store.cltTolerance() && bal == 0 && total - target != 0) balText += " (tolerância CLT)";
            add(stats, label(balText, 16, fg, true));
        } else if (target > 0) {
            int out = Hours.expectedExit(p, target);
            if (out >= 0) add(stats, label("Saída prevista: " + Hours.clock(out), 16, fg, true));
        }
        gap(stats, 8);
        add(stats, label("Banco de horas registrado: " + Hours.balance(balance(null)), 15, fg, true));
        gap(stats, 8);
        String dayKindLabel = atypical != null ? "Dia atípico: " + atypical : "Marcar dia atípico (feriado, folga, atestado)";
        wide(stats, dayKindLabel, false, this::pickAtypicalDay);

        LinearLayout punches = card();
        add(punches, label("Registros do dia", 18, fg, true));
        gap(punches, 8);
        boolean trackOfficial = OfficialShortcut.tracking(store);
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            LinearLayout row = horizontal();
            LinearLayout left = vertical();
            add(left, label(Hours.LABELS[i], 14, muted, false));
            add(left, label(Hours.clock(p[i]), 22, fg, true));
            if (trackOfficial && p[i] >= 0) {
                TextView pill = officialPill(date, slot);
                LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(-2, -2);
                pillLp.topMargin = dp(4);
                left.addView(pill, pillLp);
            }
            row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(button(p[i] < 0 ? "Adicionar" : "Editar", false, () -> pickSlot(slot)));
            add(punches, row);
            gap(punches, 10);
        }
        add(punches, label("Registre também no sistema oficial da empresa.", 12, muted, false));
    }

    private TextView officialPill(LocalDate d, int slot) {
        TextView pill = label("", 12, fg, true);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        pill.setClickable(true);
        pill.setFocusable(true);
        updateOfficialPill(pill, store.official(d, slot));
        pill.setOnClickListener(v -> {
            boolean next = !store.official(d, slot);
            store.setOfficial(d, slot, next);
            updateOfficialPill(pill, next);
        });
        return pill;
    }

    private void updateOfficialPill(TextView pill, boolean done) {
        pill.setText(done ? "✓ Registrado no oficial" : "Marcar registrado no oficial");
        pill.setTextColor(done ? accent : badgePendingFg);
        pill.setBackground(shape(done ? badgeActiveBg : badgePendingBg, 999));
    }

    private void openOfficialShortcut() {
        if (!OfficialShortcut.open(this, store)) {
            toast("Não foi possível abrir o atalho oficial. Verifique em Ajustes.");
        }
    }

    private void pickAtypicalDay() {
        String[] options = new String[Hours.ATYPICAL.length + 1];
        options[0] = "Dia normal";
        System.arraycopy(Hours.ATYPICAL, 0, options, 1, Hours.ATYPICAL.length);
        String current = store.atypical(date);
        int checked = 0;
        for (int i = 0; i < Hours.ATYPICAL.length; i++) {
            if (Hours.ATYPICAL[i].equals(current)) {
                checked = i + 1;
                break;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Tipo do dia")
                .setSingleChoiceItems(options, checked, (d, which) -> {
                    store.setAtypical(date, which == 0 ? null : Hours.ATYPICAL[which - 1]);
                    ReminderReceiver.scheduleAll(this);
                    d.dismiss();
                    show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
        styleDialogButtons(dialog, false);
    }

    private void registerPrimaryPunch(int slot) {
        long nowMs = SystemClock.elapsedRealtime();
        if (nowMs < primaryLockUntil) return;

        final LocalDate targetDate = date;
        final int[] previous = store.read(targetDate);
        int[] updated = Arrays.copyOf(previous, 4);
        int minutes = now();
        updated[slot] = minutes;

        if (!store.save(targetDate, updated)) {
            toast("Confira a ordem dos horários.");
            return;
        }

        primaryLockUntil = nowMs + PRIMARY_DEBOUNCE_MS;
        snackbarText = Hours.LABELS[slot] + " registrada às " + Hours.clock(minutes);
        snackbarUntil = nowMs + SNACKBAR_DURATION_MS;
        snackbarUndo = () -> {
            store.save(targetDate, previous);
            ReminderReceiver.scheduleAll(this);
            primaryLockUntil = 0L;
            clearSnackbar();
            date = targetDate;
            show();
        };

        ReminderReceiver.scheduleAll(this);
        show();

        if (OfficialShortcut.autoOpen(store)) {
            openOfficialShortcut();
        }
    }

    private int balance(YearMonth monthFilter) {
        int n = 0;
        for (LocalDate d : store.dates()) {
            if (monthFilter != null && !YearMonth.from(d).equals(monthFilter)) continue;
            int w = Hours.worked(store.read(d));
            if (w >= 0) n += store.dayBalance(d);
        }
        return n;
    }

    private void saveSlot(int slot, int minutes) {
        int[] p = store.read(date);
        p[slot] = minutes;
        if (!store.save(date, p)) {
            toast("Confira a ordem dos horários.");
            return;
        }
        clearSnackbar();
        ReminderReceiver.scheduleAll(this);
        show();
    }

    private void styleDialogButtons(AlertDialog dialog, boolean neutralDanger) {
        Button pos = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (pos != null) {
            pos.setAllCaps(false);
            pos.setTextColor(accent);
        }
        Button neg = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (neg != null) {
            neg.setAllCaps(false);
            neg.setTextColor(muted);
        }
        Button neu = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
        if (neu != null) {
            neu.setAllCaps(false);
            neu.setTextColor(neutralDanger ? danger : muted);
        }
    }

    private void showTimePicker(String title, int initialMinutes, boolean allowDelete,
                                TimePickerDialog.OnTimeSetListener listener, Runnable onDelete) {
        TimePickerDialog dialog = new TimePickerDialog(
                this, R.style.AppDialogTheme, listener,
                initialMinutes / 60, initialMinutes % 60, true);
        dialog.setTitle(title);
        dialog.setButton(DialogInterface.BUTTON_POSITIVE, "Salvar", dialog);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE, "Cancelar", dialog);
        if (allowDelete && onDelete != null) {
            dialog.setButton(DialogInterface.BUTTON_NEUTRAL, "Excluir", (d, w) -> onDelete.run());
        }
        dialog.show();
        styleDialogButtons(dialog, allowDelete);
    }

    private void pickSlot(int slot) {
        int old = store.read(date)[slot];
        int initial = old >= 0 ? old : (date.equals(LocalDate.now()) ? now() : store.schedule(slot));
        showTimePicker(Hours.LABELS[slot], initial, old >= 0,
                (v, h, m) -> saveSlot(slot, h * 60 + m),
                () -> {
                    AlertDialog confirm = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                            .setTitle("Excluir registro")
                            .setMessage("Excluir este registro?")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Excluir", (a, b) -> saveSlot(slot, -1))
                            .show();
                    Button del = confirm.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (del != null) {
                        del.setAllCaps(false);
                        del.setTextColor(danger);
                    }
                    Button cancel = confirm.getButton(DialogInterface.BUTTON_NEGATIVE);
                    if (cancel != null) {
                        cancel.setAllCaps(false);
                        cancel.setTextColor(muted);
                    }
                });
    }

    private void history() {
        LinearLayout c = card();
        LinearLayout bar = horizontal();
        Button prevMonth = button("‹", false, () -> {
            month = month.minusMonths(1);
            show();
        });
        prevMonth.setContentDescription("Mês anterior");
        bar.addView(prevMonth);

        TextView m = label(month.format(monthFormat), 17, fg, true);
        m.setGravity(Gravity.CENTER);
        weighted(bar, m);

        Button nextMonth = button("›", false, () -> {
            if (month.isBefore(YearMonth.now())) {
                month = month.plusMonths(1);
                show();
            }
        });
        nextMonth.setContentDescription("Próximo mês");
        setButtonEnabled(nextMonth, month.isBefore(YearMonth.now()));
        bar.addView(nextMonth);

        add(c, bar);
        gap(c, 8);
        add(c, label("Saldo do mês", 14, muted, false));
        add(c, label(Hours.balance(balance(month)), 30, accent, true));

        int total = 0, complete = 0, pending = 0, atypicalCount = 0;
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                int[] p = store.read(d);
                int w = Hours.worked(p);
                String at = store.atypical(d);
                if (w >= 0) {
                    total += w;
                    complete++;
                } else if (at != null && !Hours.hasAny(p)) {
                    atypicalCount++;
                } else {
                    pending++;
                }
            }
        }
        add(c, label(Hours.monthSummary(total, complete, pending, atypicalCount), 13, muted, false));
        gap(c, 8);
        wide(c, "Exportar todos os registros (CSV)", false, this::exportCsv);
        wide(c, "Exportar backup completo (JSON)", false, this::exportBackup);
        wide(c, "Importar backup (JSON)", false, this::importBackup);
        wide(c, "Escolher uma data", false, () -> {
            LocalDate n = LocalDate.now();
            DatePickerDialog dialog = new DatePickerDialog(
                    this, R.style.AppDialogTheme,
                    (v, y, mo, day) -> {
                        date = LocalDate.of(y, mo + 1, day);
                        page = "Hoje";
                        show();
                    },
                    n.getYear(), n.getMonthValue() - 1, n.getDayOfMonth());
            dialog.setButton(DialogInterface.BUTTON_POSITIVE, "OK", dialog);
            dialog.setButton(DialogInterface.BUTTON_NEGATIVE, "Cancelar", dialog);
            dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
            dialog.show();
            styleDialogButtons(dialog, false);
        });

        if (complete + pending + atypicalCount == 0) {
            add(body, label("Nenhum registro neste mês.", 15, muted, false));
            return;
        }
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                LinearLayout entry = card();
                int[] p = store.read(d);
                int w = Hours.worked(p);
                String at = store.atypical(d);
                boolean hasAny = Hours.hasAny(p);
                String title = d.format(dateFormat) + (at != null ? " • " + at : "");
                add(entry, label(title, 16, fg, true));
                if (hasAny) {
                    add(entry, label(String.join("  ·  ", Hours.clock(p[0]), Hours.clock(p[1]), Hours.clock(p[2]), Hours.clock(p[3])), 15, muted, false));
                }
                if (w >= 0) {
                    add(entry, label(Hours.duration(w) + "   |   " + Hours.balance(store.dayBalance(d)), 16, accent, true));
                } else if (at != null && !hasAny) {
                    add(entry, label(at + " • Meta zerada", 15, muted, true));
                } else {
                    add(entry, label("Registro incompleto", 16, accent, true));
                }
                gap(entry, 6);
                wide(entry, "Ver / editar", false, () -> {
                    date = d;
                    page = "Hoje";
                    show();
                });
            }
        }
    }

    private TextView permissionRow(LinearLayout parent, String title, Runnable onClick) {
        LinearLayout row = horizontal();
        row.setBackground(shape(0xff344753, 12));
        row.setMinimumHeight(dp(48));
        row.setPadding(dp(14), dp(10), dp(12), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        TextView titleView = label(title, 14, fg, false);
        row.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));

        TextView badge = label("", 12, fg, true);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        row.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        add(parent, row);
        gap(parent, 8);
        return badge;
    }

    private boolean notificationsGranted() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean enabled = nm == null || nm.areNotificationsEnabled();
        if (Build.VERSION.SDK_INT >= 33) {
            return enabled && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        return enabled;
    }

    private boolean exactAlarmsGranted() {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    private void updateBadge(TextView badge, boolean active) {
        if (badge == null) return;
        badge.setText(active ? "Ativo" : "Pendente");
        badge.setTextColor(active ? accent : badgePendingFg);
        badge.setBackground(shape(active ? badgeActiveBg : badgePendingBg, 999));
    }

    private void refreshPermissionStatuses() {
        updateBadge(notifStatusBadge, notificationsGranted());
        updateBadge(alarmStatusBadge, exactAlarmsGranted());
    }

    private String leadLabel(int minutes) {
        return minutes <= 0 ? "Desativado" : minutes + " minutos antes";
    }

    private void pickLeadMinutes() {
        final int[] values = {0, 5, 10, 15};
        String[] labels = {"Desativado", "5 minutos antes", "10 minutos antes", "15 minutos antes"};
        int current = store.leadMinutes();
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                checked = i;
                break;
            }
        }
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Pré-aviso nas notificações")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    store.prefs.edit().putInt("lead_minutes", values[which]).apply();
                    ReminderReceiver.scheduleAll(this);
                    d.dismiss();
                    show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
        styleDialogButtons(dialog, false);
    }

    private void pickOfficialShortcut() {
        boolean configured = OfficialShortcut.configured(store);
        String[] options = configured
                ? new String[]{"Escolher app instalado", "Informar site (URL)", "Remover atalho"}
                : new String[]{"Escolher app instalado", "Informar site (URL)"};
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Atalho do sistema oficial")
                .setItems(options, (d, which) -> {
                    if (which == 0) pickOfficialApp();
                    else if (which == 1) pickOfficialUrl();
                    else {
                        OfficialShortcut.clear(store);
                        ReminderReceiver.scheduleAll(this);
                        show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
        styleDialogButtons(dialog, false);
    }

    private void pickOfficialApp() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos = pm.queryIntentActivities(query, 0);
        Map<String, String> byPkg = new HashMap<>();
        String self = getPackageName();
        for (ResolveInfo info : infos) {
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (self.equals(pkg) || byPkg.containsKey(pkg)) continue;
            CharSequence lbl = info.loadLabel(pm);
            byPkg.put(pkg, lbl != null && lbl.length() > 0 ? lbl.toString() : pkg);
        }
        if (byPkg.isEmpty()) {
            toast("Nenhum app encontrado. Você pode configurar um site (URL).");
            return;
        }
        List<Map.Entry<String, String>> entries = new ArrayList<>(byPkg.entrySet());
        entries.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getValue(), b.getValue()));
        String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) names[i] = entries.get(i).getValue();

        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Escolher app oficial")
                .setItems(names, (d, which) -> {
                    Map.Entry<String, String> chosen = entries.get(which);
                    OfficialShortcut.setApp(store, chosen.getKey(), chosen.getValue());
                    ReminderReceiver.scheduleAll(this);
                    show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
        styleDialogButtons(dialog, false);
    }

    private void pickOfficialUrl() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("https://ponto.empresa.com.br");
        input.setTextColor(fg);
        input.setHintTextColor(muted);
        if (OfficialShortcut.TYPE_URL.equals(store.prefs.getString("official_type", null))) {
            input.setText(store.prefs.getString("official_target", ""));
        }
        LinearLayout wrap = vertical();
        wrap.setPadding(dp(20), dp(10), dp(20), dp(4));
        add(wrap, input);

        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Site do sistema oficial")
                .setView(wrap)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (d, w) -> {
                    String normalized = Hours.normalizeUrl(input.getText().toString());
                    if (normalized == null) {
                        toast("Informe um endereço válido (ex.: ponto.empresa.com.br).");
                        return;
                    }
                    OfficialShortcut.setUrl(store, normalized);
                    ReminderReceiver.scheduleAll(this);
                    show();
                })
                .show();
        styleDialogButtons(dialog, false);
    }

    private void settings() {
        LinearLayout c = card();
        add(c, label("Jornada padrão", 18, fg, true));
        add(c, label("A meta é fixada para cada dia útil ao registrar o primeiro ponto.", 13, muted, false));
        gap(c, 8);

        wide(c, "Meta diária: " + Hours.duration(store.target()), false, () -> {
            int t = store.target();
            showTimePicker("Meta diária", t, false, (v, h, m) -> {
                if (h == 0 && m == 0) {
                    toast("Informe uma meta maior que zero.");
                    return;
                }
                store.prefs.edit().putInt("target", h * 60 + m).apply();
                ReminderReceiver.scheduleAll(this);
                show();
            }, null);
        });

        add(c, label("Almoço com início livre. O lembrete de retorno é calculado após registrar a saída.", 14, muted, false));
        wide(c, "Duração do almoço: " + Hours.duration(store.lunchDuration()), false, () -> {
            int t = store.lunchDuration();
            showTimePicker("Duração do almoço", t, false, (v, h, m) -> {
                if (h == 0 && m == 0) {
                    toast("Informe um intervalo maior que zero.");
                    return;
                }
                store.prefs.edit().putInt("lunch_duration", h * 60 + m).apply();
                ReminderReceiver.scheduleAll(this);
                show();
            }, null);
        });

        for (int i : new int[]{0, 3}) {
            final int slot = i;
            int m = store.schedule(i);
            wide(c, Hours.LABELS[i] + ": " + Hours.clock(m), false, () ->
                    showTimePicker(Hours.LABELS[slot], m, false, (v, h, min) -> {
                        store.prefs.edit().putInt("schedule_" + slot, h * 60 + min).apply();
                        ReminderReceiver.scheduleAll(this);
                        show();
                    }, null));
        }

        LinearLayout days = horizontal();
        String[] names = {"S", "T", "Q", "Q", "S", "S", "D"};
        for (int i = 0; i < 7; i++) {
            final int mask = 1 << i;
            boolean on = (store.prefs.getInt("days", 31) & mask) != 0;
            weighted(days, button(names[i], on, () -> {
                store.prefs.edit().putInt("days", store.prefs.getInt("days", 31) ^ mask).apply();
                ReminderReceiver.scheduleAll(this);
                show();
            }));
        }
        add(c, label("Dias úteis e lembretes (seg a dom)", 13, muted, false));
        add(c, days);
        gap(c, 12);

        Switch cltSw = new Switch(this);
        cltSw.setText("Tolerância CLT (até 10 min/dia)");
        cltSw.setTextColor(fg);
        cltSw.setChecked(store.cltTolerance());
        cltSw.setOnCheckedChangeListener((v, on) -> {
            store.prefs.edit().putBoolean("clt_tolerance", on).apply();
            PontoWidget.updateAll(this);
        });
        add(c, cltSw);
        add(c, label("Variações de até 10 minutos no saldo diário não entram no banco de horas.", 13, muted, false));

        LinearLayout official = card();
        add(official, label("Sistema oficial da empresa", 18, fg, true));
        add(official, label("Configure um atalho para abrir o app ou site oficial logo após registrar o ponto.", 13, muted, false));
        gap(official, 8);
        wide(official, "Atalho oficial: " + OfficialShortcut.label(store), false, this::pickOfficialShortcut);
        if (OfficialShortcut.configured(store)) {
            Switch autoSw = new Switch(this);
            autoSw.setText("Abrir automaticamente após bater o ponto");
            autoSw.setTextColor(fg);
            autoSw.setChecked(OfficialShortcut.autoOpen(store));
            autoSw.setOnCheckedChangeListener((v, on) -> store.prefs.edit().putBoolean("official_auto_open", on).apply());
            add(official, autoSw);
            gap(official, 8);
            wide(official, "Testar atalho oficial", false, this::openOfficialShortcut);
        }
        Switch trackSw = new Switch(this);
        trackSw.setText("Indicador \"Registrado no oficial\" por batida");
        trackSw.setTextColor(fg);
        trackSw.setChecked(OfficialShortcut.tracking(store));
        trackSw.setOnCheckedChangeListener((v, on) -> store.prefs.edit().putBoolean("official_tracking", on).apply());
        add(official, trackSw);

        LinearLayout reminders = card();
        add(reminders, label("Notificações", 18, fg, true));
        Switch sw = new Switch(this);
        sw.setText("Lembretes de ponto");
        sw.setTextColor(fg);
        sw.setChecked(store.reminders());
        sw.setOnCheckedChangeListener((v, on) -> {
            store.prefs.edit().putBoolean("reminders", on).apply();
            if (on) notificationPermission();
            ReminderReceiver.scheduleAll(this);
        });
        add(reminders, sw);
        gap(reminders, 8);

        wide(reminders, "Pré-aviso: " + leadLabel(store.leadMinutes()), false, this::pickLeadMinutes);
        add(reminders, label("Envia um aviso antecipado antes do retorno do almoço e da saída prevista.", 13, muted, false));
        gap(reminders, 8);

        notifStatusBadge = permissionRow(reminders, "Permitir notificações", this::notificationPermission);
        if (Build.VERSION.SDK_INT >= 31) {
            alarmStatusBadge = permissionRow(reminders, "Configurar alarmes exatos", () -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    toast("Abra as permissões de alarme nas configurações do Android.");
                }
            });
        }
        refreshPermissionStatuses();

        add(reminders, label("Sem permissão de alarmes exatos, os lembretes podem atrasar. O Android também pode restringir avisos em segundo plano.", 13, muted, false));

        LinearLayout data = card();
        add(data, label("Backup e privacidade", 18, fg, true));
        add(data, label("Os registros são guardados somente neste dispositivo. Exporte o backup em JSON antes de trocar de aparelho ou desinstalar. Não substitui o ponto oficial.", 14, muted, false));
        gap(data, 8);
        wide(data, "Exportar backup completo (JSON)", false, this::exportBackup);
        wide(data, "Importar backup (JSON)", false, this::importBackup);
    }

    private void notificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF_PERM);
            return;
        }
        if (!notificationsGranted()) {
            try {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            } catch (Exception e) {
                toast("Ative as notificações nas configurações do Android.");
            }
            return;
        }
        ReminderReceiver.scheduleAll(this);
        refreshPermissionStatuses();
        toast("Notificações permitidas. Confira os alarmes exatos.");
    }

    private void exportCsv() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("text/csv");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE, "ponto-pessoal-" + LocalDate.now() + ".csv");
        startActivityForResult(i, REQ_EXPORT_CSV);
    }

    private void exportBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/json");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE, "ponto-pessoal-backup-" + LocalDate.now() + ".json");
        startActivityForResult(i, REQ_EXPORT_JSON);
    }

    private void importBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_IMPORT_JSON);
    }

    private String readUriLimited(Uri uri) throws IOException {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IOException();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0, n;
            while ((n = is.read(buf)) >= 0) {
                total += n;
                if (total > Backup.MAX_BYTES) throw new IllegalArgumentException("Arquivo de backup muito grande.");
                out.write(buf, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void handleImportBackup(Uri uri) {
        final Map<String, Object> parsed;
        try {
            parsed = Backup.fromJson(readUriLimited(uri));
        } catch (IllegalArgumentException e) {
            toast(e.getMessage());
            return;
        } catch (IOException e) {
            toast("Não foi possível ler o arquivo.");
            return;
        }

        int days = Backup.dayCount(parsed);
        String msg = "Restaurar backup com " + Hours.count(days, "dia registrado", "dias registrados")
                + "? Os dados atuais neste aparelho serão substituídos.";
        AlertDialog confirm = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle("Importar backup")
                .setMessage(msg)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Importar", (d, w) -> {
                    if (store.restore(parsed)) {
                        ReminderReceiver.scheduleAll(this);
                        date = LocalDate.now();
                        month = YearMonth.now();
                        clearSnackbar();
                        show();
                        toast("Backup importado com sucesso.");
                    } else {
                        toast("Não foi possível restaurar o backup.");
                    }
                })
                .show();
        styleDialogButtons(confirm, false);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == REQ_EXPORT_CSV) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IOException();
                os.write(store.csv().getBytes(StandardCharsets.UTF_8));
                toast("CSV exportado.");
            } catch (IOException e) {
                toast("Não foi possível exportar.");
            }
        } else if (request == REQ_EXPORT_JSON) {
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IOException();
                String json = Backup.toJson(store.prefs.getAll(), OffsetDateTime.now().toString());
                os.write(json.getBytes(StandardCharsets.UTF_8));
                toast("Backup JSON exportado.");
            } catch (IOException e) {
                toast("Não foi possível exportar o backup.");
            }
        } else if (request == REQ_IMPORT_JSON) {
            handleImportBackup(uri);
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
