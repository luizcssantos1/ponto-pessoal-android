package br.com.pontopessoal;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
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

    private Store store;
    private LocalDate date = LocalDate.now();
    private YearMonth month = YearMonth.now();
    private String page = "Hoje";
    private LinearLayout body;
    private TextView clock, worked, lunchTimer;
    private TextView notifStatusBadge, alarmStatusBadge, devStatus;
    private boolean devUnlocked;
    private int versionTaps;
    private long lastVersionTap;
    private Button primaryPunchButton;
    private LinearLayout snackbarView;
    private TextView snackbarMessage, snackbarAction;

    private long primaryLockUntil = 0L;
    private long snackbarUntil = 0L;
    private String snackbarText;
    private Runnable snackbarUndo;

    private final Handler handler = new Handler(Looper.getMainLooper());
    // Precision Design System: Craft Dark / Emerald / Mobile, pinned resources.
    private int bg, panel, surfaceAlt, fg, muted, subtle, controlBorder, focusBorder;
    private int accent, accentFill, accentHover, onAccent, accentSubtle, danger;
    private int success, badgeActiveBg, badgePendingBg, badgePendingFg, hover;

    private void loadDesignTokens() {
        bg = getColor(R.color.precision_bg_canvas);
        panel = getColor(R.color.precision_bg_surface);
        surfaceAlt = getColor(R.color.precision_bg_elevated);
        hover = getColor(R.color.precision_bg_hover);
        fg = getColor(R.color.precision_text_primary);
        muted = getColor(R.color.precision_text_secondary);
        subtle = getColor(R.color.precision_border_subtle);
        controlBorder = getColor(R.color.precision_border_control);
        focusBorder = getColor(R.color.precision_emerald_border_focus);
        accent = getColor(R.color.precision_emerald_accent_text);
        accentFill = getColor(R.color.precision_emerald_accent_primary);
        accentHover = getColor(R.color.precision_emerald_accent_hover);
        accentSubtle = getColor(R.color.precision_emerald_accent_subtle);
        onAccent = getColor(R.color.precision_emerald_text_on_accent);
        danger = getColor(R.color.precision_status_danger);
        success = getColor(R.color.precision_status_success);
        badgeActiveBg = getColor(R.color.precision_status_success_bg);
        badgePendingBg = getColor(R.color.precision_status_warning_bg);
        badgePendingFg = getColor(R.color.precision_status_warning);
    }

    private int dimension(int id) { return getResources().getDimensionPixelSize(id); }

    private int balanceColor(int minutes) { return minutes < 0 ? danger : minutes > 0 ? success : fg; }

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("EEE, dd 'de' MMMM", PT_BR);
    private final DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", PT_BR);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshClock();
            refreshDevStatus();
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
        loadDesignTokens();
        store = new Store(this);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        ReminderReceiver.channel(this);
        show();
        if (!store.prefs.getBoolean("asked_notifications", false)) {
            store.prefs.edit().putBoolean("asked_notifications", true).apply();
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 14);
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
        if (requestCode == 14) {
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
                lunchTimer.setTextColor(left < 0 ? badgePendingFg : fg);
                long n = Math.abs((long) left);
                lunchTimer.setText((left >= 0 ? "Retorno em " : "Intervalo excedido em ")
                        + String.format(Locale.ROOT, "%02d:%02d:%02d", n / 3600, (n / 60) % 60, n % 60));
            }
        }
        if (clock != null) clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        if (worked != null) {
            int[] p = store.read(date);
            worked.setText(Hours.dayStatus(p, date.equals(LocalDate.now()), store.workday(date), now()));
        }
    }

    private GradientDrawable shape(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private GradientDrawable bordered(int color, int radiusPx, int borderColor, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        if (strokeWidth > 0) d.setStroke(strokeWidth, borderColor);
        return d;
    }

    private Drawable controlBackground(boolean primary, boolean selected) {
        int radius = dimension(R.dimen.precision_radius_md);
        int fill = primary ? accentFill : selected ? accentSubtle : surfaceAlt;
        int border = primary ? accentFill : selected ? accent : controlBorder;
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, bordered(surfaceAlt, radius, subtle, dp(1)));
        states.addState(new int[]{android.R.attr.state_focused}, bordered(fill, radius, focusBorder, dp(2)));
        states.addState(new int[]{android.R.attr.state_pressed}, bordered(primary ? accentHover : hover, radius, border, dp(1)));
        states.addState(new int[]{}, bordered(fill, radius, border, dp(1)));
        return new RippleDrawable(ColorStateList.valueOf(accentSubtle), states, null);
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
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView metric(String s, int size, int color) {
        TextView t = label(s, size, color, true);
        t.setTypeface(Typeface.MONOSPACE);
        t.setFontFeatureSettings("tnum");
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
        l.setBackground(bordered(panel, dimension(R.dimen.precision_radius_lg), subtle, dp(1)));
        int padding = dimension(R.dimen.precision_mobile_card_padding);
        l.setPadding(padding, padding, padding, padding);
        add(body, l);
        gap(body, 12);
        return l;
    }

    private Button button(String s, boolean primary, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}}, new int[]{muted, primary ? onAccent : fg}));
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setBackground(controlBackground(primary, false));
        b.setMinHeight(dimension(R.dimen.precision_touch_target));
        b.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        b.setMinWidth(dimension(R.dimen.precision_touch_target));
        b.setMinimumWidth(dimension(R.dimen.precision_touch_target));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private Button selectionButton(String title, boolean selected, Runnable action) {
        Button b = button(title, false, action);
        b.setBackground(controlBackground(false, selected));
        b.setTextColor(selected ? accent : fg);
        b.setSelected(selected);
        return b;
    }

    private void setButtonEnabled(Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setClickable(enabled);
        b.setAlpha(enabled ? 1f : 0.65f);
    }

    private Button wide(LinearLayout l, String s, boolean primary, Runnable r) {
        Button b = button(s, primary, r);
        add(l, b);
        gap(l, 8);
        return b;
    }

    private void weighted(LinearLayout l, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(4), 0, dp(4), 0);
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
        devStatus = null;

        LinearLayout root = vertical();
        root.setBackgroundColor(bg);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        add(root, label("Ponto Pessoal", 24, fg, true));
        gap(root, 4);
        add(root, label("Seu controle de jornada", 14, muted, false));
        gap(root, 12);

        FrameLayout contentFrame = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = vertical();
        scroll.addView(body);
        contentFrame.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        snackbarView = horizontal();
        snackbarView.setBackground(bordered(surfaceAlt, dimension(R.dimen.precision_radius_md), controlBorder, dp(1)));
        snackbarView.setPadding(dp(16), dp(8), dp(8), dp(8));
        snackbarView.setVisibility(View.GONE);
        snackbarMessage = label("", 14, fg, false);
        snackbarView.addView(snackbarMessage, new LinearLayout.LayoutParams(0, -2, 1));
        snackbarAction = label("Desfazer", 14, accent, true);
        snackbarAction.setPadding(dp(12), dp(8), dp(12), dp(8));
        snackbarAction.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        snackbarAction.setGravity(Gravity.CENTER);
        snackbarAction.setClickable(true);
        snackbarAction.setFocusable(true);
        snackbarView.addView(snackbarAction, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams snackLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        snackLp.setMargins(0, 0, 0, dp(8));
        contentFrame.addView(snackbarView, snackLp);

        root.addView(contentFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = horizontal();
        for (String p : new String[]{"Hoje", "Histórico", "Ajustes"}) {
            weighted(nav, selectionButton(p, p.equals(page), () -> {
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
        gap(header, 12);

        if (isToday) {
            clock = metric("", 40, fg);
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
            if (!isWorkday) {
                add(header, label("Dia não útil: horas registradas contam como extra.", 13, muted, false));
            }
        } else if (next < 0) {
            add(header, label("Jornada registrada", 14, accent, true));
        } else if (!isWorkday && !hasAny) {
            add(header, label("Dia não útil", 14, muted, true));
        } else {
            add(header, label("Registro anterior", 14, accent, true));
        }

        if (isToday && Hours.lunchActive(p)) {
            LinearLayout lunch = card();
            add(lunch, label("Intervalo de almoço", 18, fg, true));
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                add(lunch, label("Retorno previsto", 14, muted, false));
                add(lunch, metric(Hours.clock(due), 24, accent));
                lunchTimer = metric("", 24, fg);
                add(lunch, lunchTimer);
            } else {
                add(lunch, label("Retorno fora do dia: ajuste o registro.", 14, muted, false));
            }
        }

        LinearLayout stats = card();
        add(stats, label("Horas trabalhadas", 13, muted, false));
        worked = metric("", 32, (!isWorkday && !hasAny) ? muted : fg);
        add(stats, worked);

        int target = store.dayTarget(date);
        String metaText = (!isWorkday && target == 0)
                ? "Meta: " + Hours.duration(0) + " (dia não útil)"
                : "Meta: " + Hours.duration(target);
        add(stats, label(metaText, 14, muted, false));

        int total = Hours.worked(p);
        if (total >= 0) {
            add(stats, label("Saldo do dia", 14, muted, false));
            add(stats, metric(Hours.balance(total - target), 18, balanceColor(total - target)));
        } else if (target > 0) {
            int out = Hours.expectedExit(p, target);
            if (out >= 0) {
                add(stats, label("Saída prevista", 14, muted, false));
                add(stats, metric(Hours.clock(out), 20, accent));
            }
        }
        gap(stats, 8);
        add(stats, label("Banco de horas registrado", 14, muted, false));
        int bank = balance(null);
        add(stats, metric(Hours.balance(bank), 20, balanceColor(bank)));

        LinearLayout punches = card();
        add(punches, label("Registros do dia", 18, fg, true));
        gap(punches, 8);
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            LinearLayout row = horizontal();
            LinearLayout left = vertical();
            add(left, label(Hours.LABELS[i], 14, muted, false));
            add(left, metric(Hours.clock(p[i]), 20, p[i] < 0 ? muted : fg));
            row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            Button edit = button(p[i] < 0 ? "Adicionar" : "Editar", false, () -> pickSlot(slot));
            edit.setContentDescription((p[i] < 0 ? "Adicionar " : "Editar ") + Hours.LABELS[i]);
            row.addView(edit);
            add(punches, row);
            gap(punches, 8);
        }
        add(punches, label("Registre também no sistema oficial da empresa.", 12, muted, false));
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
    }

    private int balance(YearMonth monthFilter) {
        int n = 0;
        for (LocalDate d : store.dates()) {
            if (monthFilter != null && !YearMonth.from(d).equals(monthFilter)) continue;
            int w = Hours.worked(store.read(d));
            if (w >= 0) n += w - store.dayTarget(d);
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
        int monthBalance = balance(month);
        add(c, metric(Hours.balance(monthBalance), 32, balanceColor(monthBalance)));

        int total = 0, complete = 0, pending = 0;
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                int w = Hours.worked(store.read(d));
                if (w >= 0) {
                    total += w;
                    complete++;
                } else {
                    pending++;
                }
            }
        }
        add(c, label(Hours.monthSummary(total, complete, pending), 13, muted, false));
        gap(c, 8);
        wide(c, "Exportar todos os registros (CSV)", false, this::export);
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

        if (complete + pending == 0) {
            LinearLayout empty = card();
            add(empty, label("Nenhum registro neste mês", 18, fg, true));
            gap(empty, 8);
            add(empty, label("Escolha outra data ou registre sua jornada na tela Hoje.", 14, muted, false));
            gap(empty, 12);
            wide(empty, "Voltar para hoje", false, () -> { date = LocalDate.now(); page = "Hoje"; show(); });
            return;
        }
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                LinearLayout entry = card();
                int[] p = store.read(d);
                int w = Hours.worked(p);
                add(entry, label(d.format(dateFormat), 16, fg, true));
                add(entry, metric(String.join("  ·  ", Hours.clock(p[0]), Hours.clock(p[1]), Hours.clock(p[2]), Hours.clock(p[3])), 14, muted));
                add(entry, label(w < 0 ? "Registro incompleto" : Hours.duration(w) + "   |   " + Hours.balance(w - store.dayTarget(d)), 16, w < 0 ? badgePendingFg : balanceColor(w - store.dayTarget(d)), true));
                gap(entry, 8);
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
        row.setBackground(controlBackground(false, false));
        row.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        TextView titleView = label(title, 14, fg, false);
        row.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));

        TextView badge = label("", 12, fg, true);
        badge.setPadding(dp(8), dp(4), dp(8), dp(4));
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
        badge.setTextColor(active ? success : badgePendingFg);
        badge.setBackground(shape(active ? badgeActiveBg : badgePendingBg, 999));
    }

    private void refreshPermissionStatuses() {
        updateBadge(notifStatusBadge, notificationsGranted());
        updateBadge(alarmStatusBadge, exactAlarmsGranted());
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

        add(c, label("Dias úteis e lembretes", 14, muted, false));
        gap(c, 8);
        String[] names = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
        String[] fullNames = {"Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado", "Domingo"};
        // Two rows preserve 48dp targets even on small screens.
        for (int start = 0; start < 7; start += 4) {
            LinearLayout days = horizontal();
            for (int i = start; i < Math.min(start + 4, 7); i++) {
                final int mask = 1 << i;
                boolean on = (store.prefs.getInt("days", 31) & mask) != 0;
                Button day = selectionButton(names[i], on, () -> {
                    store.prefs.edit().putInt("days", store.prefs.getInt("days", 31) ^ mask).apply();
                    ReminderReceiver.scheduleAll(this);
                    show();
                });
                day.setContentDescription(fullNames[i] + (on ? ", selecionado" : ", não selecionado"));
                weighted(days, day);
            }
            add(c, days);
            gap(c, 8);
        }

        LinearLayout reminders = card();
        add(reminders, label("Notificações", 18, fg, true));
        Switch sw = new Switch(this);
        sw.setText("Lembretes de ponto");
        sw.setTextColor(fg);
        sw.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        sw.setChecked(store.reminders());
        sw.setOnCheckedChangeListener((v, on) -> {
            store.prefs.edit().putBoolean("reminders", on).apply();
            if (on) notificationPermission();
            ReminderReceiver.scheduleAll(this);
        });
        add(reminders, sw);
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
        add(data, label("Privacidade", 18, fg, true));
        add(data, label("Os registros são guardados somente neste dispositivo. Exporte o CSV antes de desinstalar. Não substitui o ponto oficial.", 14, muted, false));
        developerSettings();
        TextView version = label("Ponto Pessoal • versão " + versionName(), 12, muted, false);
        version.setGravity(Gravity.CENTER);
        version.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        version.setOnClickListener(v -> {
            long nowMs = SystemClock.elapsedRealtime();
            versionTaps = nowMs - lastVersionTap > 3000L ? 1 : versionTaps + 1;
            lastVersionTap = nowMs;
            if (versionTaps >= 7) {
                versionTaps = 0;
                devUnlocked = true;
                toast("Opções de desenvolvedor disponíveis em Ajustes.");
                show();
                if (devStatus != null) devStatus.post(() -> devStatus.requestRectangleOnScreen(new android.graphics.Rect(0, 0, devStatus.getWidth(), devStatus.getHeight())));
            }
        });
        add(body, version);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "—";
        }
    }

    private void developerSettings() {
        boolean enabled = DevNotifications.enabled(this);
        if (!devUnlocked && !enabled) return;
        LinearLayout dev = card();
        add(dev, label("Modo desenvolvedor", 18, fg, true));
        Switch toggle = new Switch(this);
        toggle.setText("Ativar ferramentas de teste");
        toggle.setTextColor(fg);
        toggle.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        toggle.setChecked(enabled);
        toggle.setOnCheckedChangeListener((view, checked) -> {
            DevNotifications.setEnabled(this, checked);
            devUnlocked = false;
            show();
        });
        add(dev, toggle);
        add(dev, label("Simulações locais. Nenhum ponto ou lembrete real será alterado.", 13, muted, false));
        if (!enabled) return;
        gap(dev, 12);
        add(dev, label("Teste de notificações", 18, fg, true));
        devStatus = label("", 14, muted, false);
        add(dev, devStatus);
        gap(dev, 8);
        Spinner type = new Spinner(this);
        String[] choices = {"Entrada", "Retorno do almoço", "Saída"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(adapter);
        type.setContentDescription("Tipo de notificação de teste");
        type.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        add(dev, type);
        gap(dev, 8);
        wide(dev, "Disparar agora", true, () -> {
            DevNotifications.sendNow(this, DevTestPolicy.slotForIndex(type.getSelectedItemPosition()));
            refreshDevStatus();
        });
        wide(dev, "Agendar para 30 segundos", false, () -> {
            DevNotifications.schedule(this, DevTestPolicy.slotForIndex(type.getSelectedItemPosition()));
            refreshDevStatus();
        });
        wide(dev, "Cancelar testes pendentes e avisos", false, () -> {
            DevNotifications.cancel(this, "Testes cancelados.");
            refreshDevStatus();
        });
        wide(dev, "Configurar canal de lembretes", false, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, ReminderReceiver.CHANNEL));
            } catch (Exception e) {
                notificationPermission();
            }
        });
        add(dev, label("Para testar em segundo plano, agende e bloqueie a tela. Alarmes aproximados e restrições de bateria podem atrasar a entrega. Não force a parada do app.", 13, muted, false));
        refreshDevStatus();
    }

    private void refreshDevStatus() {
        if (devStatus == null) return;
        String text = "Notificações: " + (notificationsGranted() ? "permitidas" : "bloqueadas")
                + "\nCanal de lembretes: " + (ReminderReceiver.channelEnabled(this) ? "ativo" : "bloqueado")
                + "\nAlarmes exatos: " + (exactAlarmsGranted() ? "permitidos" : "não permitidos")
                + "\n\n" + DevNotifications.status(this);
        if (!text.contentEquals(devStatus.getText())) devStatus.setText(text);
    }

    private void notificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 14);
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

    private void export() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("text/csv");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE, "ponto-pessoal-" + LocalDate.now() + ".csv");
        startActivityForResult(i, 12);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 12 && result == RESULT_OK && data != null && data.getData() != null) {
            try (OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                if (os == null) throw new IOException();
                os.write(store.csv().getBytes(StandardCharsets.UTF_8));
                toast("CSV exportado.");
            } catch (IOException e) {
                toast("Não foi possível exportar.");
            }
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
