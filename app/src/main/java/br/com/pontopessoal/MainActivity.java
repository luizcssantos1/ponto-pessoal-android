package br.com.pontopessoal;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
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
    private String settingsSection = "";
    private LinearLayout body;
    private TextView clock, worked, lunchTimer, lunchCaption, workProgressCaption;
    private ProgressBar workProgress, lunchProgress;
    private TextView notifStatusBadge, alarmStatusBadge, devStatus;
    private LinearLayout leaveDueCard;
    private LocalDate lastLeaveUiDay;
    private boolean devUnlocked;
    private int versionTaps;
    private long lastVersionTap;
    private Button primaryPunchButton;
    private LinearLayout snackbarView;
    private TextView snackbarMessage, snackbarAction;

    private boolean punchConfirmationOpen;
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
            if (leaveDueCard != null && !LocalDate.now().equals(lastLeaveUiDay)) refreshLeaveDue();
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
    protected void attachBaseContext(Context base) {
        // The app is explicitly Portuguese; localize native date/time pickers too.
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(PT_BR);
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        loadDesignTokens();
        store = new Store(this);
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(bg);
            getWindow().setNavigationBarColor(bg);
        }
        ReminderReceiver.channel(this);
        LeaveReminder.channel(this);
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
        refreshLeaveDue();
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
        LocalTime current = LocalTime.now();
        int minute = current.getHour() * 60 + current.getMinute();
        if (clock != null) clock.setText(current.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        if (worked == null && lunchTimer == null) return;
        int[] p = store.read(date);
        if (lunchTimer != null) {
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                int left = due * 60 - current.toSecondOfDay();
                long n = Math.abs((long) left);
                lunchTimer.setTextColor(left < 0 ? badgePendingFg : fg);
                lunchTimer.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", n / 3600, (n / 60) % 60, n % 60));
                lunchCaption.setText(left < 0 ? "Intervalo excedido" : "Tempo restante");
                lunchProgress.setProgress(JourneyUi.lunchProgress(p, store.lunchDuration(), current.toSecondOfDay()));
                lunchProgress.setProgressTintList(ColorStateList.valueOf(left < 0 ? badgePendingFg : accentFill));
            }
        }
        if (worked != null) {
            boolean today = date.equals(LocalDate.now());
            worked.setText(Hours.dayStatus(p, today, store.workday(date), minute));
            if (workProgress != null) {
                int progress = JourneyUi.workProgress(p, store.dayTarget(date), today, minute);
                workProgress.setProgress(Math.max(0, progress));
                workProgressCaption.setText(progress < 0 ? "Sem progresso disponível" : progress + "% da meta");
            }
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

    private LinearLayout cardSurface() {
        LinearLayout l = vertical();
        l.setBackground(bordered(panel, dimension(R.dimen.precision_radius_lg), subtle, dp(1)));
        int padding = dimension(R.dimen.precision_mobile_card_padding);
        l.setPadding(padding, padding, padding, padding);
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = cardSurface();
        add(body, l);
        gap(body, 12);
        return l;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(subtle);
        parent.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private Drawable icon(int id, int color, int size) {
        Drawable d = getDrawable(id).mutate();
        d.setTint(color);
        d.setBounds(0, 0, dp(size), dp(size));
        return d;
    }

    private TextView iconLabel(String text, int resource, int color, int size) {
        TextView view = label(text, size, color, true);
        view.setCompoundDrawablesRelative(icon(resource, color, 18), null, null, null);
        view.setCompoundDrawablePadding(dp(8));
        return view;
    }

    private Drawable quietBackground(boolean selected) {
        int radius = dimension(R.dimen.precision_radius_md);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, bordered(selected ? accentSubtle : surfaceAlt, radius, focusBorder, dp(2)));
        states.addState(new int[]{android.R.attr.state_pressed}, bordered(hover, radius, subtle, 0));
        states.addState(new int[]{}, bordered(selected ? accentSubtle : android.graphics.Color.TRANSPARENT, radius, subtle, 0));
        return new RippleDrawable(ColorStateList.valueOf(accentSubtle), states, shape(fg, 10));
    }

    private Button quietButton(String text, int resource, String description, boolean selected, Runnable action) {
        Button b = button(text, false, action);
        b.setBackground(quietBackground(selected));
        b.setTextColor(selected ? accent : fg);
        if (resource != 0) b.setCompoundDrawablesRelative(icon(resource, selected ? accent : muted, 20), null, null, null);
        b.setCompoundDrawablePadding(dp(4));
        b.setContentDescription(description);
        b.setSelected(selected);
        return b;
    }

    private Button iconButton(int resource, String description, Runnable action) {
        Button b = quietButton("", 0, description, false, action);
        b.setCompoundDrawablesRelative(null, icon(resource, muted, 20), null, null);
        b.setPadding(dp(8), dp(12), dp(8), dp(8));
        return b;
    }

    private Button navButton(String title, int resource, Runnable action) {
        boolean selected = page.equals(title);
        Button b = quietButton(title, 0, title, selected, action);
        b.setCompoundDrawablesRelative(null, icon(resource, selected ? accent : muted, 22), null, null);
        b.setTextSize(12);
        b.setPadding(dp(4), dp(8), dp(4), dp(8));
        b.setMinimumHeight(dp(64));
        return b;
    }

    private ProgressBar progressBar(LinearLayout parent, String description) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setProgressTintList(ColorStateList.valueOf(accentFill));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(controlBorder));
        bar.setContentDescription(description);
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dimension(R.dimen.precision_space_2)));
        return bar;
    }

    private void bento(LinearLayout first, LinearLayout second) {
        Configuration config = getResources().getConfiguration();
        if (config.screenWidthDp >= 360 && config.fontScale <= 1.15f) {
            LinearLayout row = horizontal();
            row.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -1, 1);
            a.setMarginEnd(dimension(R.dimen.precision_mobile_grid_gap));
            row.addView(first, a);
            row.addView(second, new LinearLayout.LayoutParams(0, -1, 1));
            add(body, row);
        } else {
            add(body, first);
            gap(body, 8);
            add(body, second);
        }
        gap(body, 12);
    }

    private TextView badge(String text, int color, int background) {
        TextView v = label(text, 12, color, true);
        v.setPadding(dp(8), dp(4), dp(8), dp(4));
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(background, 999));
        return v;
    }

    private LinearLayout.LayoutParams badgeLpForCalendar() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    private void timeline(LinearLayout parent, int[] punches) {
        String[] shortNames = {"Entrada", "Almoço", "Retorno", "Saída"};
        LinearLayout row = horizontal();
        row.setGravity(Gravity.TOP);
        int next = JourneyUi.nextSlot(punches);
        FrameLayout frame = new FrameLayout(this);
        View connectors = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                for (int i=0;i<3;i++) {
                    paint.setColor(punches[i]>=0 && punches[i+1]>=0 ? success : controlBorder);
                    canvas.drawLine(getWidth()*(i+0.5f)/4f,dp(14),getWidth()*(i+1.5f)/4f,dp(14),paint);
                }
            }
        };
        connectors.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(connectors, new FrameLayout.LayoutParams(-1, dp(28)));
        for (int i = 0; i < 4; i++) {
            LinearLayout step = vertical();
            step.setGravity(Gravity.CENTER);
            boolean done = punches[i] >= 0;
            int color = done ? success : i == next ? accent : muted;
            TextView marker = badge(done ? "✓" : String.valueOf(i + 1), color, done ? badgeActiveBg : surfaceAlt);
            marker.setPadding(dp(4), 0, dp(4), 0);
            marker.setMinWidth(dp(28));
            marker.setMinHeight(dp(28));
            step.addView(marker, new LinearLayout.LayoutParams(-2, -2));
            gap(step, 4);
            TextView name = label(shortNames[i], 12, muted, false);
            name.setGravity(Gravity.CENTER);
            add(step, name);
            TextView value = metric(Hours.clock(punches[i]), 12, done ? fg : muted);
            value.setGravity(Gravity.CENTER);
            add(step, value);
            step.setContentDescription(Hours.LABELS[i] + ": " + (done ? Hours.clock(punches[i]) : i == next ? "próximo registro" : "pendente"));
            step.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(step, new LinearLayout.LayoutParams(0, -2, 1));
        }
        frame.addView(row, new FrameLayout.LayoutParams(-1, -2));
        add(parent, frame);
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

    @Override public void onBackPressed() {
        if (page.equals("Ajustes") && !settingsSection.isEmpty()) openSettings("");
        else super.onBackPressed();
    }

    private void show() {
        clock = null;
        worked = null;
        lunchTimer = null;
        lunchCaption = null;
        lunchProgress = null;
        workProgress = null;
        workProgressCaption = null;
        primaryPunchButton = null;
        notifStatusBadge = null;
        alarmStatusBadge = null;
        devStatus = null;
        leaveDueCard = null;

        LinearLayout root = vertical();
        root.setBackgroundColor(bg);
        root.setPadding(dimension(R.dimen.precision_space_4),dimension(R.dimen.precision_space_2),dimension(R.dimen.precision_space_4),dimension(R.dimen.precision_space_2));
        LinearLayout top = horizontal();
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(icon(R.drawable.ui_clock, accent, 24));
        logo.setScaleType(ImageView.ScaleType.CENTER);
        logo.setBackground(shape(badgeActiveBg, 10));
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(logo, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout titles = vertical();
        titles.setPadding(dp(12), 0, dp(4), 0);
        add(titles, label("Ponto Pessoal", 20, fg, true));
        add(titles, label(page.equals("Hoje") ? "Controle de jornada" : page, 12, muted, false));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(iconButton(R.drawable.ui_bell, "Configurações de notificações", () -> {
            clearSnackbar(); openSettings("Notificações");
        }));
        add(root, top);
        gap(root, 8);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        body = vertical();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Snackbar occupies its own layout space, never overlaps scroll content.
        snackbarView = horizontal();
        snackbarView.setBackground(bordered(surfaceAlt, dimension(R.dimen.precision_radius_md), controlBorder, dp(1)));
        snackbarView.setPadding(dp(12), dp(4), dp(4), dp(4));
        snackbarView.setVisibility(View.GONE);
        snackbarMessage = label("", 14, fg, false);
        snackbarMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        snackbarView.addView(snackbarMessage, new LinearLayout.LayoutParams(0, -2, 1));
        snackbarAction = quietButton("Desfazer", 0, "Desfazer último registro", false, () -> {});
        snackbarAction.setTextColor(accent);
        snackbarView.addView(snackbarAction, new LinearLayout.LayoutParams(-2, -2));
        add(root, snackbarView);

        gap(root, 4);
        divider(root);
        LinearLayout nav = horizontal();
        String[] pages = {"Hoje", "Histórico", "Ajustes"};
        int[] icons = {R.drawable.ui_calendar, R.drawable.ui_chart, R.drawable.ui_settings};
        for (int i = 0; i < pages.length; i++) {
            String p = pages[i];
            weighted(nav, navButton(p, icons[i], () -> {
                clearSnackbar();
                page = p;
                settingsSection = "";
                if (p.equals("Hoje")) date = LocalDate.now();
                show();
            }));
        }
        add(root, nav);
        if (Build.VERSION.SDK_INT >= 35) applySystemInsets(root);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 35) root.requestApplyInsets();

        if (page.equals("Hoje")) day();
        else if (page.equals("Histórico")) history();
        else settings();

        refreshClock();
        syncTransientUi();
    }

    @android.annotation.TargetApi(35)
    private void applySystemInsets(View root) {
        int left=root.getPaddingLeft(), top=root.getPaddingTop(), right=root.getPaddingRight(), bottom=root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((view,insets)->{
            android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
            view.setPadding(left+safe.left,top+safe.top,right+safe.right,bottom+Math.max(safe.bottom,ime.bottom));
            return insets;
        });
    }

    private void day() {
        boolean isToday = date.equals(LocalDate.now());
        boolean isWorkday = store.workday(date);
        int[] p = store.read(date);
        boolean hasAny = Hours.hasAny(p);
        int next = JourneyUi.nextSlot(p);
        leaveDueCard = cardSurface();
        LinearLayout.LayoutParams pendingLp = new LinearLayout.LayoutParams(-1, -2);
        pendingLp.bottomMargin = dp(12);
        body.addView(leaveDueCard, pendingLp);
        refreshLeaveDue();
        LinearLayout header = card();
        LinearLayout bar = horizontal();
        bar.addView(iconButton(R.drawable.ui_left, "Dia anterior", () -> {
            clearSnackbar(); date = date.minusDays(1); show();
        }));
        TextView d = label(date.format(dateFormat), 14, fg, true);
        d.setGravity(Gravity.CENTER);
        weighted(bar, d);
        Button nextDay = iconButton(R.drawable.ui_right, "Próximo dia", () -> {
            if (date.isBefore(LocalDate.now())) { clearSnackbar(); date = date.plusDays(1); show(); }
        });
        setButtonEnabled(nextDay, date.isBefore(LocalDate.now()));
        bar.addView(nextDay);
        add(header, bar);
        gap(header, 8);
        TextView state = badge(next < 0 ? "Jornada registrada" : !isToday ? "Registro anterior"
                : Hours.lunchActive(p) ? "Em intervalo" : !isWorkday && !hasAny ? "Dia não útil"
                : next == 0 ? "Aguardando entrada" : "Jornada em andamento",
                Hours.lunchActive(p) ? badgePendingFg : next < 0 ? success : fg,
                Hours.lunchActive(p) ? badgePendingBg : next < 0 ? badgeActiveBg : surfaceAlt);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, -2);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;
        header.addView(state, badgeLp);
        gap(header, 8);
        String calendarDay = store.calendarLabel(date);
        if (calendarDay != null) {
            TextView holiday = badge(calendarDay, badgePendingFg, badgePendingBg);
            header.addView(holiday, badgeLpForCalendar());
            gap(header, 8);
        }
        if (isToday) {
            clock = metric("", 40, fg);
            clock.setGravity(Gravity.CENTER);
            add(header, clock);
        }
        gap(header, 12);
        timeline(header, p);
        gap(header, 12);
        if (isToday && next >= 0) {
            final int slot = next;
            String[] actions = {"Registrar entrada", "Registrar saída para almoço", "Registrar retorno", "Registrar saída"};
            primaryPunchButton = wide(header, actions[slot], true, () -> registerPrimaryPunch(slot));
            if (!isWorkday) add(header, label("Dia não útil: horas registradas contam como extra.", 12, muted, false));
        } else if (!isToday) {
            wide(header, "Voltar para hoje", false, () -> { clearSnackbar(); date = LocalDate.now(); show(); });
        }

        if (isToday && Hours.lunchActive(p)) {
            LinearLayout lunch = card();
            add(lunch, iconLabel("Intervalo de almoço", R.drawable.ui_coffee, fg, 16));
            gap(lunch, 8);
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                lunchTimer = metric("", 24, fg);
                add(lunch, lunchTimer);
                lunchCaption = label("Tempo restante", 12, muted, false);
                add(lunch, lunchCaption);
                gap(lunch, 8);
                add(lunch, label("Retorno previsto: " + Hours.clock(due), 14, accent, true));
                gap(lunch, 8);
                lunchProgress = progressBar(lunch, "Progresso do intervalo");
            } else {
                add(lunch, label("Retorno fora do dia: ajuste o registro.", 14, muted, false));
            }
        }

        int target = store.dayTarget(date);
        int total = Hours.worked(p);
        LinearLayout stats = cardSurface();
        add(stats, iconLabel("Horas trabalhadas", R.drawable.ui_clock, muted, 12));
        gap(stats, 8);
        worked = metric("", 20, (!isWorkday && !hasAny) ? muted : fg);
        add(stats, worked);
        add(stats, label(target > 0 ? "Meta: " + Hours.duration(target) : "Sem meta (dia não útil)", 12, muted, false));
        if (target > 0 && (isToday || total >= 0)) {
            gap(stats, 8);
            workProgress = progressBar(stats, "Progresso da meta diária");
            workProgressCaption = label("", 12, muted, false);
            add(stats, workProgressCaption);
        }
        LinearLayout bankCard = cardSurface();
        add(bankCard, iconLabel("Banco de horas", R.drawable.ui_wallet, muted, 12));
        gap(bankCard, 8);
        int bank = balance(null);
        add(bankCard, metric(Hours.balance(bank), 20, balanceColor(bank)));
        add(bankCard, label("Saldo acumulado total", 12, muted, false));
        add(bankCard, label("Apenas jornadas completas", 12, muted, false));
        if (total >= 0) {
            gap(bankCard, 8);
            add(bankCard, label("Saldo do dia", 12, muted, false));
            add(bankCard, metric(Hours.balance(total - target), 16, balanceColor(total - target)));
        } else if (target > 0) {
            int out = Hours.expectedExit(p, target);
            if (out >= 0) {
                gap(bankCard, 8);
                add(bankCard, label("Saída prevista", 12, muted, false));
                add(bankCard, metric(Hours.clock(out % 1440), 20, accent));
                if (out >= 1440) {
                    add(bankCard, label("+" + Hours.count(out / 1440, "dia", "dias"), 12, badgePendingFg, true));
                    add(bankCard, label("Previsão apenas. Batidas após meia-noite não são suportadas.", 12, muted, false));
                }
            }
        }
        bento(stats, bankCard);

        LinearLayout punches = card();
        add(punches, label("Registros do dia", 18, fg, true));
        gap(punches, 8);
        int[] icons = {R.drawable.ui_enter, R.drawable.ui_coffee, R.drawable.ui_enter, R.drawable.ui_exit};
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            if (i > 0) divider(punches);
            LinearLayout row = horizontal();
            row.setMinimumHeight(dimension(R.dimen.precision_touch_target));
            TextView name = iconLabel(Hours.LABELS[i], icons[i], p[i] < 0 ? muted : fg, 13);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            TextView value = metric(Hours.clock(p[i]), 16, p[i] < 0 ? muted : fg);
            value.setPadding(dp(4), 0, dp(4), 0);
            row.addView(value, new LinearLayout.LayoutParams(-2, -2));
            row.addView(iconButton(p[i] < 0 ? R.drawable.ui_plus : R.drawable.ui_edit,
                    (p[i] < 0 ? "Adicionar " : "Editar ") + Hours.LABELS[i], () -> pickSlot(slot)));
            add(punches, row);
        }
        gap(punches, 8);
        add(punches, label("Registre também no sistema oficial da empresa.", 12, muted, false));
    }

    private void registerPrimaryPunch(int slot) {
        if (SystemClock.elapsedRealtime() < primaryLockUntil || punchConfirmationOpen) return;
        final LocalDate targetDate = date;
        final int[] previous = store.read(targetDate);
        if (!targetDate.equals(LocalDate.now()) || JourneyUi.nextSlot(previous) != slot) return;
        int minutes = now();
        int[] updated = Arrays.copyOf(previous, 4);
        updated[slot] = minutes;
        if (!Hours.valid(updated)) { toast("Confira a ordem dos horários."); return; }
        confirmAtypical(previous, updated, slot, targetDate, () -> {
            if (!targetDate.equals(LocalDate.now()) || !Arrays.equals(previous, store.read(targetDate))) {
                toast("Os registros mudaram. Tente novamente.");
                show();
                return;
            }
            if (!store.save(targetDate, updated)) { toast("Não foi possível salvar."); return; }
            if (primaryPunchButton != null) primaryPunchButton.performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.VIRTUAL_KEY);
            primaryLockUntil = SystemClock.elapsedRealtime() + PRIMARY_DEBOUNCE_MS;
            snackbarText = JourneyUi.punchMessage(slot, minutes);
            snackbarUntil = SystemClock.elapsedRealtime() + SNACKBAR_DURATION_MS;
            snackbarUndo = () -> {
                if (!Arrays.equals(updated, store.read(targetDate))) {
                    toast("Os registros mudaram; não foi possível desfazer.");
                    clearSnackbar(); show(); return;
                }
                store.save(targetDate, previous);
                ReminderReceiver.scheduleAll(this);
                primaryLockUntil = 0L;
                clearSnackbar();
                date = targetDate;
                show();
            };
            ReminderReceiver.scheduleAll(this);
            show();
        });
    }

    private void confirmAtypical(int[] before, int[] after, int slot, LocalDate targetDate, Runnable accept) {
        int interval = store.lunchDuration();
        int target = store.dayTarget(targetDate);
        int warning = JourneyUi.warning(before, after, slot, interval, target);
        if (warning == JourneyUi.NONE) { accept.run(); return; }
        if (punchConfirmationOpen) return;
        String message = JourneyUi.warningMessage(warning, after, interval, target);
        punchConfirmationOpen = true;
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.AppDialogTheme)
                .setTitle(warning == JourneyUi.EARLY_RETURN ? "Retorno antecipado" : "Jornada curta")
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_register, (d, w) -> accept.run())
                .create();
        dialog.setOnDismissListener(d -> punchConfirmationOpen = false);
        dialog.show();
        styleDialogButtons(dialog, false);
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
        final LocalDate targetDate = date;
        int[] previous = store.read(targetDate);
        int[] updated = Arrays.copyOf(previous, 4);
        updated[slot] = minutes;
        if (!Hours.valid(updated)) { toast("Confira a ordem dos horários."); return; }
        if (Arrays.equals(previous, updated)) return;
        confirmAtypical(previous, updated, slot, targetDate, () -> {
            if (!Arrays.equals(previous, store.read(targetDate))) {
                toast("Os registros mudaram. Tente novamente."); show(); return;
            }
            if (!store.save(targetDate, updated)) { toast("Não foi possível salvar."); return; }
            clearSnackbar();
            ReminderReceiver.scheduleAll(this);
            show();
        });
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
        dialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.action_save), dialog);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.action_cancel), dialog);
        if (allowDelete && onDelete != null) {
            dialog.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.action_delete), (d, w) -> onDelete.run());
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
        bar.addView(iconButton(R.drawable.ui_left, "Mês anterior", () -> { month = month.minusMonths(1); show(); }));
        TextView m = label(month.format(monthFormat), 18, fg, true);
        m.setGravity(Gravity.CENTER);
        weighted(bar, m);
        Button nextMonth = iconButton(R.drawable.ui_right, "Próximo mês", () -> {
            if (month.isBefore(YearMonth.now())) { month = month.plusMonths(1); show(); }
        });
        setButtonEnabled(nextMonth, month.isBefore(YearMonth.now()));
        bar.addView(nextMonth);
        add(c, bar);
        gap(c, 12);

        int monthBalance = balance(month);
        int total = 0, complete = 0, pending = 0;
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                int w = Hours.worked(store.read(d));
                if (w >= 0) { total += w; complete++; }
                else pending++;
            }
        }
        add(c, label("Saldo do mês", 13, muted, false));
        add(c, metric(Hours.balance(monthBalance), 32, balanceColor(monthBalance)));
        gap(c, 12);
        wide(c, "Exportar todos os registros (CSV)", false, this::export);
        wide(c, "Escolher uma data", false, () -> {
            LocalDate n = LocalDate.now();
            DatePickerDialog dialog = new DatePickerDialog(
                    this, R.style.AppDialogTheme,
                    (v, y, mo, day) -> { date = LocalDate.of(y, mo + 1, day); page = "Hoje"; show(); },
                    n.getYear(), n.getMonthValue() - 1, n.getDayOfMonth());
            dialog.setButton(DialogInterface.BUTTON_POSITIVE, "Selecionar", dialog);
            dialog.setButton(DialogInterface.BUTTON_NEGATIVE, "Cancelar", dialog);
            dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
            dialog.show();
            styleDialogButtons(dialog, false);
        });

        LinearLayout a = cardSurface();
        add(a, label("Horas no mês", 12, muted, false));
        gap(a, 4);
        add(a, metric(Hours.duration(total), 20, fg));
        LinearLayout b = cardSurface();
        add(b, label("Dias registrados", 12, muted, false));
        gap(b, 4);
        add(b, metric(String.valueOf(complete + pending), 20, fg));
        add(b, label(JourneyUi.historyDayCounts(complete, pending), 12, muted, false));
        bento(a, b);

        if (complete + pending == 0) {
            LinearLayout empty = card();
            add(empty, iconLabel("Nenhum registro neste mês", R.drawable.ui_calendar, fg, 16));
            gap(empty, 8);
            add(empty, label("Escolha outra data ou registre sua jornada na tela Hoje.", 14, muted, false));
            gap(empty, 12);
            wide(empty, "Voltar para hoje", false, () -> { date = LocalDate.now(); page = "Hoje"; show(); });
            return;
        }
        LinearLayout entries = card();
        add(entries, label("Registros do mês", 18, fg, true));
        gap(entries, 8);
        boolean first = true;
        for (LocalDate d : store.dates()) {
            if (!YearMonth.from(d).equals(month)) continue;
            if (!first) divider(entries);
            first = false;
            int[] p = store.read(d);
            int w = Hours.worked(p);
            LinearLayout entry = vertical();
            entry.setPadding(0, dp(8), 0, dp(8));
            LinearLayout row = horizontal();
            LinearLayout details = vertical();
            add(details, label(d.format(dateFormat), 14, fg, true));
            add(details, label(w < 0 ? "Registro incompleto" : Hours.duration(w), 12, w < 0 ? badgePendingFg : muted, false));
            if (w >= 0) add(details, metric(Hours.balance(w - store.dayTarget(d)), 14, balanceColor(w - store.dayTarget(d))));
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(iconButton(R.drawable.ui_right, "Ver ou editar " + d.format(dateFormat), () -> {
                date = d; page = "Hoje"; show();
            }));
            add(entry, row);
            timeline(entry, p);
            add(entries, entry);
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
        if (settingsSection.isEmpty()) {
            LinearLayout menu = card();
            add(menu, label("Ajustes", 20, fg, true));
            gap(menu, 8);
            category(menu, "Jornada de trabalho", "Meta diária, horários e almoço", R.drawable.ui_clock);
            category(menu, "Calendário de trabalho", store.locality() + " · feriados e folgas", R.drawable.ui_calendar);
            category(menu, "Lançamentos de folga", leaveSummary().label(), R.drawable.ui_clipboard);
            category(menu, "Notificações", "Lembretes e permissões", R.drawable.ui_bell);
            category(menu, "Dados e privacidade", "Exportação e armazenamento local", R.drawable.ui_shield);
            category(menu, "Sobre o aplicativo", "Versão " + versionName(), R.drawable.ui_info);
            if (devUnlocked || DevNotifications.enabled(this)) category(menu, "Modo desenvolvedor", "Ferramentas internas de QA", R.drawable.ui_settings);
            versionFooter();
            return;
        }
        LinearLayout back = horizontal();
        back.addView(iconButton(R.drawable.ui_left, "Voltar para Ajustes", () -> openSettings("")));
        back.addView(label(settingsSection, 16, fg, true), new LinearLayout.LayoutParams(0,-2,1));
        add(body, back);
        gap(body, 8);
        switch (settingsSection) {
            case "Jornada de trabalho": journeySettings(); break;
            case "Calendário de trabalho": holidaySettings(); break;
            case "Lançamentos de folga":
                LinearLayout leaves = card();
                add(leaves, label("Configure a folga e confirme após registrar no sistema da empresa.",14,muted,false));
                gap(leaves, 12);
                LeavePolicy.Summary summary = leaveSummary();
                add(leaves, label("Agendadas", 13, muted, false));
                add(leaves, metric(String.valueOf(summary.scheduled), 24, fg));
                gap(leaves, 8);
                divider(leaves);
                gap(leaves, 8);
                add(leaves, label("A lançar (hoje ou em atraso)", 13, muted, false));
                add(leaves, metric(String.valueOf(summary.due), 24, summary.due > 0 ? badgePendingFg : fg));
                gap(leaves, 8);
                divider(leaves);
                gap(leaves, 8);
                add(leaves, label("Lançadas", 13, muted, false));
                add(leaves, metric(String.valueOf(summary.done), 24, success));
                gap(leaves,8);
                wide(leaves,"Cadastrar folga",true,this::pickHolidayOverride);
                wide(leaves,"Consultar lançamentos",false,this::showLeaveLaunches);
                break;
            case "Notificações": notificationSettings(); break;
            case "Dados e privacidade": privacySettings(); break;
            case "Sobre o aplicativo":
                LinearLayout about=card();
                add(about,iconLabel("Ponto Pessoal",R.drawable.ui_clock,fg,18));
                gap(about,8);
                add(about,label("Controle pessoal de jornada offline. Não substitui o sistema oficial da empresa.",14,muted,false));
                versionFooter();
                break;
            case "Modo desenvolvedor":
                if (devUnlocked || DevNotifications.enabled(this)) developerSettings();
                else openSettings("");
                break;
            default: openSettings("");
        }
    }

    private void openSettings(String section) {
        settingsSection=section;
        page="Ajustes";
        show();
    }

    private void category(LinearLayout parent,String title,String description,int resource) {
        LinearLayout row=horizontal();
        row.setBackground(quietBackground(false));
        row.setPadding(dp(8),dp(12),dp(8),dp(12));
        row.setMinimumHeight(dp(64));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(title+". "+description);
        row.setOnClickListener(v -> openSettings(title));
        ImageView glyph=new ImageView(this);
        glyph.setImageDrawable(icon(resource,accent,22));
        glyph.setScaleType(ImageView.ScaleType.CENTER);
        glyph.setBackground(shape(surfaceAlt,10));
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(glyph,new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout text=vertical();
        text.setPadding(dp(12),0,dp(8),0);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        add(text,label(title,16,fg,true));
        add(text,label(description,12,muted,false));
        row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        ImageView chevron=new ImageView(this);
        chevron.setImageDrawable(icon(R.drawable.ui_right,muted,20));
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(chevron,new LinearLayout.LayoutParams(dp(20),dp(20)));
        add(parent,row);
        divider(parent);
    }

    private void journeySettings() {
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

    }

    private void notificationSettings() {
        LinearLayout reminders = card();
        add(reminders, label("Notificações", 18, fg, true));
        Switch sw = new Switch(this);
        sw.setText(R.string.reminders_toggle);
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

    }

    private void privacySettings() {
        LinearLayout data = card();
        add(data, label("Privacidade", 18, fg, true));
        add(data, label("Os registros ficam no dispositivo. O backup JSON contém seus horários e configurações, sem criptografia. Guarde em local seguro antes de desinstalar.", 14, muted, false));
        gap(data,8);
        wide(data,"Exportar todos os registros (CSV)",false,this::export);
        wide(data,"Criar backup JSON",true,()->backupDocument(true));
        wide(data,"Restaurar backup JSON",false,()->backupDocument(false));
        wide(data,"Política de privacidade",false,this::showPrivacyPolicy);
    }

    private void versionFooter() {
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
                openSettings("Modo desenvolvedor");
            }
        });
        add(body, version);
    }

    private void holidaySettings() {
        LinearLayout section = card();
        add(section, iconLabel("Calendário de trabalho", R.drawable.ui_calendar, fg, 18));
        gap(section, 8);
        add(section, label("Localidade: " + store.locality(), 14, accent, true));
        gap(section,8);
        wide(section,"Alterar localidade da empresa",false,this::chooseLocality);
        wide(section,"Feriados fixos personalizados",false,this::annualHolidaySettings);
        add(section,label("Outras cidades: cadastre os feriados locais fixos e as exceções móveis por data. Não há consulta automática de legislação.",13,muted,false));
        add(section, label("Calendário offline. Feriados sem expediente têm meta zero e não geram lembretes de entrada/saída. Metas já registradas são preservadas.", 13, muted, false));
        gap(section, 8);
        Switch national = new Switch(this);
        national.setText(R.string.national_holidays);
        national.setTextColor(fg);
        national.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        national.setChecked(store.nationalHolidays());
        national.setOnCheckedChangeListener((v, checked) -> {
            store.prefs.edit().putBoolean("holidays_national", checked).apply();
            ReminderReceiver.scheduleAll(this);
        });
        add(section, national);
        Switch local = new Switch(this);
        local.setText(R.string.maringa_holidays);
        local.setTextColor(fg);
        local.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        local.setChecked(store.maringaHolidays());
        local.setOnCheckedChangeListener((v, checked) -> {
            store.prefs.edit().putBoolean("holidays_maringa", checked).apply();
            ReminderReceiver.scheduleAll(this);
        });
        if (HolidayCalendar.MARINGA.equals(store.locality())) add(section, local);
        gap(section, 8);
        int year = LocalDate.now().getYear();
        wide(section, "Consultar calendário " + year, false, () -> showHolidayCalendar(year));
        wide(section, "Consultar calendário " + (year+1), false, () -> showHolidayCalendar(year+1));
        wide(section, "Configurar folga ou expediente por data", false, this::pickHolidayOverride);
        wide(section, "Lançamentos de folga", false, () -> openSettings("Lançamentos de folga"));
        add(section, label("Escolha Folga com lançamento para receber aviso no dia seguinte, no horário de entrada. Confirme no aplicativo após lançar no sistema da empresa.", 13, muted, false));
        add(section, label("Carnaval, emendas, vésperas e 19/12 não são folgas automáticas. Confirme o calendário com sua empresa. O retorno de almoço continua disponível se houver intervalo realmente iniciado.", 13, muted, false));
    }

    private void chooseLocality() {
        String[] options={"Brasil — apenas calendário nacional","Maringá — PR","Outra localidade (manual)"};
        AlertDialog d=new AlertDialog.Builder(this,R.style.AppDialogTheme).setTitle("Localidade da empresa")
            .setItems(options,(dialog,index)->{
                if(index<2) {
                    store.setLocality(index==0?"Brasil":HolidayCalendar.MARINGA);
                    ReminderReceiver.scheduleAll(this);show();
                } else {
                    EditText input=new EditText(this);
                    input.setSingleLine(true);
                    input.setHint("Cidade — UF");
                    input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
                    if(!store.locality().equals("Brasil") && !store.locality().equals(HolidayCalendar.MARINGA)) input.setText(store.locality());
                    AlertDialog edit=new AlertDialog.Builder(this,R.style.AppDialogTheme).setTitle("Localidade personalizada").setView(input)
                        .setMessage("Cadastre os feriados da empresa manualmente. As datas fixas personalizadas são mantidas ao mudar a localidade.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",null).create();
                    edit.show();styleDialogButtons(edit,false);
                    edit.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
                        String value=input.getText().toString().trim();
                        if(value.isEmpty() || value.matches("(?s).*\\p{Cntrl}.*")) {input.setError("Informe a cidade e UF.");return;}
                        store.setLocality(value);ReminderReceiver.scheduleAll(this);edit.dismiss();show();
                    });
                }
            }).setNegativeButton("Cancelar",null).show();
        styleDialogButtons(d,false);
    }

    private void annualHolidaySettings() {
        Map<MonthDay,String> annual=store.annualHolidays();
        List<MonthDay> keys=new ArrayList<>(annual.keySet());
        List<String> labels=new ArrayList<>();
        labels.add("Adicionar feriado fixo anual");
        for(MonthDay day:keys) labels.add(day.format(DateTimeFormatter.ofPattern("dd/MM",PT_BR))+" · "+annual.get(day));
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme).setTitle("Feriados fixos da empresa")
            .setItems(labels.toArray(new String[0]),(d,index)->{
                if(index==0) {
                    LocalDate now=LocalDate.now();
                    DatePickerDialog picker=new DatePickerDialog(this,R.style.AppDialogTheme,(v,y,m,day)->editAnnualHoliday(MonthDay.of(m+1,day)),now.getYear(),now.getMonthValue()-1,now.getDayOfMonth());
                    picker.setButton(DialogInterface.BUTTON_POSITIVE,"Selecionar",picker);
                    picker.setButton(DialogInterface.BUTTON_NEGATIVE,"Cancelar",picker);
                    picker.show();styleDialogButtons(picker,false);
                } else editAnnualHoliday(keys.get(index-1));
            }).setNegativeButton("Fechar",null).show();
        styleDialogButtons(dialog,false);
    }

    private void editAnnualHoliday(MonthDay day) {
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Nome do feriado");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        String previous=store.annualHolidays().get(day);
        if(previous!=null)input.setText(previous);
        AlertDialog.Builder builder=new AlertDialog.Builder(this,R.style.AppDialogTheme)
            .setTitle(day.format(DateTimeFormatter.ofPattern("dd/MM",PT_BR))).setView(input)
            .setMessage("Repete todo ano, em qualquer localidade configurada. Metas já registradas não mudam.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",null);
        if(previous!=null)builder.setNeutralButton("Excluir",(d,w)->{store.removeAnnualHoliday(day);ReminderReceiver.scheduleAll(this);show();});
        AlertDialog dialog=builder.create();dialog.show();styleDialogButtons(dialog,previous!=null);
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=input.getText().toString().trim();
            if(value.isEmpty() || value.matches("(?s).*\\p{Cntrl}.*")) {input.setError("Informe um nome.");return;}
            store.setAnnualHoliday(day,value);ReminderReceiver.scheduleAll(this);dialog.dismiss();show();
        });
    }

    private void showHolidayCalendar(int year) {
        Map<LocalDate,String> automatic=store.holidays(year);
        Map<LocalDate,String> dates=new TreeMap<>(HolidayCalendar.optional(year, store.maringaHolidays()));
        if (!store.locality().endsWith("PR")) dates.remove(LocalDate.of(year,12,19));
        dates.putAll(automatic);
        for (String key : store.prefs.getAll().keySet()) {
            if (!key.startsWith("holiday_override_")) continue;
            try {
                LocalDate date=LocalDate.parse(key.substring("holiday_override_".length()));
                if (date.getYear()==year && !dates.containsKey(date)) dates.put(date,"Data personalizada");
            } catch (java.time.format.DateTimeParseException ignored) {}
        }
        List<LocalDate> dayList=new ArrayList<>(dates.keySet());
        String[] labels=new String[dayList.size()];
        for (int i=0;i<dayList.size();i++) {
            LocalDate d=dayList.get(i);
            labels[i]=d.format(DateTimeFormatter.ofPattern("dd/MM", PT_BR))+" • "+dates.get(d)
                    +"\n"+(store.workday(d)?"Expediente":"Sem expediente")
                    +(automatic.containsKey(d)?"":" · data opcional");
        }
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme)
                .setTitle("Calendário de trabalho — "+year)
                .setItems(labels,(d,w)->chooseHolidayOverride(dayList.get(w)))
                .setNegativeButton("Fechar",null).show();
        styleDialogButtons(dialog,false);
    }

    private void pickHolidayOverride() {
        LocalDate today=LocalDate.now();
        DatePickerDialog dialog=new DatePickerDialog(this,R.style.AppDialogTheme,
                (v,y,m,d)->chooseHolidayOverride(LocalDate.of(y,m+1,d)),
                today.getYear(),today.getMonthValue()-1,today.getDayOfMonth());
        dialog.setButton(DialogInterface.BUTTON_POSITIVE,"Selecionar",dialog);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE,"Cancelar",dialog);
        dialog.show();
        styleDialogButtons(dialog,false);
    }

    private void chooseHolidayOverride(LocalDate date) {
        if (Hours.hasAny(store.read(date))) {
            AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme)
                    .setTitle("Meta preservada")
                    .setMessage("Esta data já possui registros. Para proteger o histórico, sua classificação e meta não serão recalculadas.")
                    .setPositiveButton("OK",null).show();
            styleDialogButtons(dialog,false);
            return;
        }
        String[] modes={"Calendário automático","Folga com lançamento no dia seguinte","Expediente (meta diária)","Folga sem lançamento"};
        int current=store.holidayOverride(date);
        final int[] selected={current==HolidayCalendar.OFF && !store.leaveRequiresLaunch(date) ? 3 : current};
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme)
                .setTitle(date.format(dateFormat))
                .setSingleChoiceItems(modes,selected[0],(d,w)->selected[0]=w)
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Salvar",(d,w)->{
                    int mode = selected[0] == 3 ? HolidayCalendar.OFF : selected[0];
                    if (store.setHolidayOverride(date,mode,selected[0] == 1)) {
                        LeaveReminder.cancelNotice(this);
                        ReminderReceiver.scheduleAll(this);
                        toast("Calendário atualizado.");
                        show();
                    } else toast("Não foi possível alterar a data.");
                }).show();
        styleDialogButtons(dialog,false);
    }

    private void refreshLeaveDue() {
        if (leaveDueCard == null) return;
        LocalDate today = LocalDate.now();
        lastLeaveUiDay = today;
        List<LocalDate> due = LeavePolicy.due(store.pendingLeaveLaunches(), today);
        leaveDueCard.removeAllViews();
        leaveDueCard.setVisibility(due.isEmpty() ? View.GONE : View.VISIBLE);
        if (due.isEmpty()) return;
        add(leaveDueCard, iconLabel("Lançar folga na empresa", R.drawable.ui_bell, badgePendingFg, 16));
        gap(leaveDueCard, 8);
        add(leaveDueCard, label(due.size() + (due.size() == 1 ? " folga pendente" : " folgas pendentes") + ". Registre no sistema oficial e confirme aqui.", 13, muted, false));
        for (int i=0; i<Math.min(3,due.size()); i++) {
            LocalDate d=due.get(i);
            gap(leaveDueCard, 8);
            add(leaveDueCard, label(d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR))
                    + (LeavePolicy.dueDate(d).isBefore(today) ? " · em atraso" : " · lançar hoje"), 14, fg, true));
            wide(leaveDueCard, "Marcar como lançada", false, () -> confirmLeaveLaunch(d, true));
        }
        if (due.size()>3) wide(leaveDueCard, "Ver todas as pendências", false, this::showLeaveLaunches);
    }

    private LeavePolicy.Summary leaveSummary() {
        return LeavePolicy.summary(store.leaveLaunchDates(), store.pendingLeaveLaunches(), LocalDate.now());
    }

    private void showLeaveLaunches() {
        List<LocalDate> dates = new ArrayList<>(store.leaveLaunchDates());
        if (dates.isEmpty()) {
            AlertDialog dialog = new AlertDialog.Builder(this,R.style.AppDialogTheme)
                    .setTitle("Lançamentos de folga")
                    .setMessage("Nenhuma folga com lançamento cadastrada. Configure uma data no calendário de trabalho.")
                    .setPositiveButton("OK",null).show();
            styleDialogButtons(dialog,false);
            return;
        }
        LocalDate today=LocalDate.now();
        String[] rows=new String[dates.size()];
        for (int i=0;i<dates.size();i++) {
            LocalDate d=dates.get(i);
            String state=LeavePolicy.stateLabel(LeavePolicy.state(d, store.leaveLaunched(d), today));
            rows[i]=d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT_BR))+" • "+state
                    +"\nLançamento previsto: "+LeavePolicy.dueDate(d).format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT_BR));
        }
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme)
                .setTitle("Lançamentos de folga")
                .setItems(rows,(d,w)->{
                    LocalDate selected=dates.get(w);
                    if (selected.isAfter(LocalDate.now())) { toast("A folga ainda não ocorreu."); return; }
                    confirmLeaveLaunch(selected,!store.leaveLaunched(selected));
                }).setNegativeButton("Fechar",null).show();
        styleDialogButtons(dialog,false);
    }

    private void confirmLeaveLaunch(LocalDate d, boolean done) {
        String dateText=d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy",PT_BR));
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme)
                .setTitle(done?"Confirmar lançamento":"Reabrir pendência")
                .setMessage(done?"Você já lançou a folga de "+dateText+" no sistema da empresa?":
                        "Voltar a lembrar sobre a folga de "+dateText+"?")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton(done?"Confirmar":"Reabrir",(a,w)->{
                    if (store.setLeaveLaunched(d,done)) {
                        LeaveReminder.cancelNotice(this);
                        ReminderReceiver.scheduleAll(this);
                        toast(done?"Folga marcada como lançada.":"Pendência reaberta.");
                        show();
                    } else toast("Não foi possível alterar o lançamento.");
                }).show();
        styleDialogButtons(dialog,false);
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
        toggle.setText(R.string.dev_toggle);
        toggle.setTextColor(fg);
        toggle.setMinimumHeight(dimension(R.dimen.precision_touch_target));
        toggle.setChecked(enabled);
        toggle.setOnCheckedChangeListener((view, checked) -> {
            DevNotifications.setEnabled(this, checked);
            devUnlocked = false;
            if (!checked) settingsSection="";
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
        String[] choices = {"Entrada", "Retorno do almoço", "Saída", "Lançamento de folga"};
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
        wide(dev,"Configurar canal de lançamentos de folga",false,() -> {
            LeaveReminder.channel(this);
            try {
                startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID,LeaveReminder.CHANNEL));
            } catch (Exception e) { notificationPermission(); }
        });
        add(dev, label("Para testar em segundo plano, agende e bloqueie a tela. Alarmes aproximados e restrições de bateria podem atrasar a entrega. Não force a parada do app.", 13, muted, false));
        refreshDevStatus();
    }

    private void refreshDevStatus() {
        if (devStatus == null) return;
        String text = "Notificações: " + (notificationsGranted() ? "permitidas" : "bloqueadas")
                + "\nCanal de lembretes: " + (ReminderReceiver.channelEnabled(this) ? "ativo" : "bloqueado")
                + "\nCanal de folgas: " + (LeaveReminder.channelEnabled(this) ? "ativo" : "bloqueado")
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

    private void showPrivacyPolicy() {
        AlertDialog dialog=new AlertDialog.Builder(this,R.style.AppDialogTheme).setTitle("Política de privacidade")
            .setMessage("Ponto Pessoal funciona offline, sem conta, anúncios, rastreamento ou coleta pelo desenvolvedor. Horários, folgas e preferências são armazenados localmente. Você pode exportar CSV ou backup JSON pelo seletor do Android; o destino escolhido pode ser um provedor externo. Arquivos exportados não são criptografados. Exclua registros pelo app ou limpe seus dados nas configurações do Android. O app usa notificações, reinício e alarmes exatos opcionais para lembretes. Não acessa localização, contatos nem armazenamento amplo. Contato: github.com/luizcssantos1/ponto-pessoal-android/issues.")
            .setNegativeButton("Fechar",null).setPositiveButton("Política online",(d,w)->{
                try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://luizcssantos1.github.io/ponto-pessoal-android/privacy.html")));} catch(ActivityNotFoundException e){toast("Navegador indisponível.");}
            }).show();
        styleDialogButtons(dialog,false);
    }

    private void backupDocument(boolean export) {
        Intent intent=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        if(export)intent.putExtra(Intent.EXTRA_TITLE,"ponto-pessoal-backup-"+LocalDate.now()+".json");
        startActivityForResult(intent,export?21:22);
    }

    private void restoreBackup(Uri uri) {
        new Thread(() -> {
            try(InputStream in=getContentResolver().openInputStream(uri)) {
                if(in==null)throw new IOException();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1) {
                    if(bytes.size()+n>BackupCodec.MAX_BYTES)throw new IOException("Backup acima de 4 MB.");
                    bytes.write(buffer,0,n);
                }
                Map<String,Object> values=BackupCodec.decode(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
                runOnUiThread(()->{
                    if(isFinishing() || isDestroyed())return;
                    AlertDialog confirm=new AlertDialog.Builder(this,R.style.AppDialogTheme).setTitle("Restaurar backup?")
                        .setMessage("O arquivo contém "+BackupCodec.recordedDays(values)+" dias registrados. A restauração substitui os registros, folgas e configurações atuais. Crie um backup atual antes de continuar. Não altera o modo desenvolvedor.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,w)->{
                            if(!store.restoreSnapshot(values)){toast("Falha ao gravar backup. Confira o armazenamento.");return;}
                            clearSnackbar();primaryLockUntil=0;
                            LeaveReminder.cancelNotice(this);ReminderReceiver.scheduleAll(this);show();toast("Backup restaurado.");
                        }).show();styleDialogButtons(confirm,false);
                });
            } catch(Exception e) {runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())toast("Backup inválido ou ilegível. Nenhum registro foi substituído.");});}
        },"ponto-backup-read").start();
    }

    private void writeBackup(Uri uri) {
        Map<String,?> snapshot=store.prefs.getAll();
        new Thread(()->{
            String result;
            try {
                byte[] payload=BackupCodec.encode(snapshot).getBytes(StandardCharsets.UTF_8);
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException();
                    out.write(payload);
                }
                result="Backup JSON exportado.";
            } catch(Exception e){result="Não foi possível criar o backup.";}
            String message=result;
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())toast(message);});
        },"ponto-backup-write").start();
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
        if(result==RESULT_OK && data!=null && data.getData()!=null) {
            if(request==21){writeBackup(data.getData());return;}
            if(request==22){restoreBackup(data.getData());return;}
        }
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
