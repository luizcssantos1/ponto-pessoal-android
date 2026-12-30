package br.com.pontopessoal;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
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

public class MainActivity extends Activity implements DayScreen.Host, HistoryScreen.Host, SettingsScreen.Host, CalendarDialogs.Host {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final long PRIMARY_DEBOUNCE_MS = 1500L;
    private static final long SNACKBAR_DURATION_MS = 5000L;

    private Store store;
    private AppPalette palette;
    private UiKit ui;
    private CalendarDialogs calendarDialogs;

    private LocalDate date = LocalDate.now();
    private YearMonth month = YearMonth.now();
    private String page = "Hoje";
    private String settingsSection = "";

    private DayScreen.Handles dayHandles;
    private SettingsScreen.Handles settingsHandles;
    private LinearLayout alarmBanner;
    private LinearLayout snackbarView;
    private TextView snackbarMessage, snackbarAction;

    private boolean devUnlocked;
    private int versionTaps;
    private long lastVersionTap;
    private boolean punchConfirmationOpen;
    private long primaryLockUntil = 0L;
    private long snackbarUntil = 0L;
    private String snackbarText;
    private Runnable snackbarUndo;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("EEE, dd 'de' MMMM", PT_BR);
    private final DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", PT_BR);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            DayScreen.refreshClock(ui, dayHandles, store, date);
            refreshDevStatus();
            syncAlarmBanner();
            if (dayHandles != null && dayHandles.leaveDueCard != null && !LocalDate.now().equals(dayHandles.lastLeaveUiDay)) {
                DayScreen.refreshLeaveDue(ui, dayHandles, MainActivity.this);
            }
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable unlockPrimary = () -> {
        if (dayHandles != null && dayHandles.primaryPunchButton != null) {
            ui.setButtonEnabled(dayHandles.primaryPunchButton, true);
        }
    };

    private final Runnable hideSnackbar = this::clearSnackbar;

    @Override
    protected void attachBaseContext(Context base) {
        // The app is explicitly Portuguese; localize native date/time pickers too.
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(PT_BR);
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    public void onCreate(Bundle b) {
        store = new Store(this);
        palette = AppPalette.of(this, store.themeMode());
        setTheme(palette.activityTheme);
        super.onCreate(b);

        if (getIntent() != null && getIntent().getBooleanExtra(AlarmRingService.EXTRA_STOP_ALARM, false)) {
            AlarmRingService.stop(this);
        }

        ui = new UiKit(this, palette);
        calendarDialogs = new CalendarDialogs(ui, this);
        restoreState(b);

        ReminderReceiver.channel(this);
        LeaveReminder.channel(this);
        show();
        configureSystemBars();

        if (!store.prefs.getBoolean("asked_notifications", false)) {
            store.prefs.edit().putBoolean("asked_notifications", true).apply();
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 14);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(AlarmRingService.EXTRA_STOP_ALARM, false)) {
            AlarmRingService.stop(this);
            syncAlarmBanner();
        }
    }

    private void syncAlarmBanner() {
        if (alarmBanner != null) {
            alarmBanner.setVisibility(AlarmRingService.isRinging() ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        configureSystemBars();
    }

    private void restoreState(Bundle b) {
        if (b == null) return;
        page = b.getString("page", "Hoje");
        settingsSection = b.getString("settingsSection", "");
        devUnlocked = b.getBoolean("devUnlocked", false);
        String savedDate = b.getString("date");
        if (savedDate != null) {
            try { date = LocalDate.parse(savedDate); } catch (Exception ignored) {}
        }
        String savedMonth = b.getString("month");
        if (savedMonth != null) {
            try { month = YearMonth.parse(savedMonth); } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("page", page);
        out.putString("settingsSection", settingsSection);
        out.putBoolean("devUnlocked", devUnlocked);
        out.putString("date", date.toString());
        out.putString("month", month.toString());
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window window = getWindow();
        if (window == null) return;
        View decor = window.getDecorView();
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(palette.bg);
            window.setNavigationBarColor(palette.bg);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(palette.dark ? 0 : mask, mask);
            }
        } else {
            int flags = decor.getSystemUiVisibility();
            int lightFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 27) lightFlags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(palette.dark ? (flags & ~lightFlags) : (flags | lightFlags));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ReminderReceiver.scheduleAll(this);
        refreshPermissionStatuses();
        syncAlarmBanner();
        DayScreen.refreshLeaveDue(ui, dayHandles, this);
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

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (page.equals("Ajustes") && !settingsSection.isEmpty()) onOpenSection("");
        else super.onBackPressed();
    }

    private int now() {
        LocalTime t = LocalTime.now();
        return t.getHour() * 60 + t.getMinute();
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

        if (dayHandles != null && dayHandles.primaryPunchButton != null) {
            long lockRem = primaryLockUntil - nowMs;
            if (lockRem > 0) {
                ui.setButtonEnabled(dayHandles.primaryPunchButton, false);
                handler.postDelayed(unlockPrimary, lockRem);
            } else {
                ui.setButtonEnabled(dayHandles.primaryPunchButton, true);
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
        dayHandles = null;
        settingsHandles = null;

        LinearLayout root = ui.vertical();
        root.setBackgroundColor(palette.bg);
        root.setPadding(ui.dim(R.dimen.lcs_space_4), ui.dim(R.dimen.lcs_space_2),
                ui.dim(R.dimen.lcs_space_4), ui.dim(R.dimen.lcs_space_2));

        LinearLayout top = ui.horizontal();
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(ui.icon(R.drawable.ui_clock, palette.onCta, 22));
        logo.setScaleType(ImageView.ScaleType.CENTER);
        logo.setBackground(ui.bordered(palette.ctaFill, ui.dp(10), palette.ctaBorder, ui.dp(1)));
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(logo, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));

        LinearLayout titles = ui.vertical();
        titles.setPadding(ui.dp(12), 0, ui.dp(4), 0);
        ui.add(titles, ui.label("Ponto Pessoal", 20, palette.fg, true));
        ui.add(titles, ui.label(page.equals("Hoje") ? "Controle de jornada" : page, 12, palette.muted, false));
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(ui.iconButton(R.drawable.ui_bell, "Configurações de notificações", () -> {
            clearSnackbar();
            onOpenSection("Notificações");
        }));
        ui.add(root, top);
        ui.gap(root, 8);

        alarmBanner = ui.horizontal();
        alarmBanner.setBackground(ui.bordered(palette.badgePendingBg, ui.dim(R.dimen.lcs_radius_control), palette.badgePendingFg, ui.dp(1)));
        alarmBanner.setPadding(ui.dp(12), ui.dp(8), ui.dp(8), ui.dp(8));
        alarmBanner.addView(ui.iconLabel("Alarme tocando", R.drawable.ui_bell, palette.badgePendingFg, 14),
                new LinearLayout.LayoutParams(0, -2, 1));
        alarmBanner.addView(ui.button("Parar alarme", true, () -> {
            AlarmRingService.stop(this);
            show();
        }));
        alarmBanner.setVisibility(AlarmRingService.isRinging() ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(-1, -2);
        bannerLp.bottomMargin = ui.dp(8);
        root.addView(alarmBanner, bannerLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = ui.vertical();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Snackbar occupies its own layout space, never overlaps scroll content.
        snackbarView = ui.horizontal();
        snackbarView.setBackground(ui.bordered(palette.surfaceAlt, ui.dim(R.dimen.lcs_radius_control), palette.controlBorder, ui.dp(1)));
        snackbarView.setPadding(ui.dp(12), ui.dp(4), ui.dp(4), ui.dp(4));
        snackbarView.setVisibility(View.GONE);
        snackbarMessage = ui.label("", 14, palette.fg, false);
        snackbarMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        snackbarView.addView(snackbarMessage, new LinearLayout.LayoutParams(0, -2, 1));
        snackbarAction = ui.quietButton("Desfazer", 0, "Desfazer último registro", false, () -> {});
        snackbarAction.setTextColor(palette.accent);
        snackbarView.addView(snackbarAction, new LinearLayout.LayoutParams(-2, -2));
        ui.add(root, snackbarView);

        ui.gap(root, 4);
        ui.divider(root);
        LinearLayout nav = ui.horizontal();
        String[] pages = {"Hoje", "Histórico", "Ajustes"};
        int[] icons = {R.drawable.ui_calendar, R.drawable.ui_chart, R.drawable.ui_settings};
        for (int i = 0; i < pages.length; i++) {
            String p = pages[i];
            ui.weighted(nav, ui.navButton(p, icons[i], page.equals(p), () -> {
                clearSnackbar();
                page = p;
                settingsSection = "";
                if (p.equals("Hoje")) date = LocalDate.now();
                show();
            }));
        }
        ui.add(root, nav);

        if (Build.VERSION.SDK_INT >= 35) applySystemInsets(root);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 35) root.requestApplyInsets();

        if (page.equals("Hoje")) {
            dayHandles = DayScreen.render(ui, body, this);
        } else if (page.equals("Histórico")) {
            HistoryScreen.render(ui, body, this);
        } else {
            settingsHandles = SettingsScreen.render(ui, body, this, calendarDialogs);
            refreshPermissionStatuses();
            refreshDevStatus();
        }

        DayScreen.refreshClock(ui, dayHandles, store, date);
        syncTransientUi();
    }

    @TargetApi(35)
    private void applySystemInsets(View root) {
        int left = root.getPaddingLeft(), top = root.getPaddingTop(), right = root.getPaddingRight(), bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
            view.setPadding(left + safe.left, top + safe.top, right + safe.right, bottom + Math.max(safe.bottom, ime.bottom));
            return insets;
        });
    }

    // --- Shared Host methods ---

    @Override public Store store() { return store; }
    @Override public LocalDate date() { return date; }
    @Override public YearMonth month() { return month; }
    @Override public String settingsSection() { return settingsSection; }
    @Override public boolean devVisible() { return devUnlocked || DevNotifications.enabled(this); }
    @Override public DateTimeFormatter dateFormat() { return dateFormat; }
    @Override public DateTimeFormatter monthFormat() { return monthFormat; }
    @Override public void refreshAll() { show(); }

    @Override
    public int balance(YearMonth monthFilter) {
        int n = 0;
        for (LocalDate d : store.dates()) {
            if (monthFilter != null && !YearMonth.from(d).equals(monthFilter)) continue;
            int w = Hours.worked(store.read(d));
            if (w >= 0) n += w - store.dayTarget(d);
        }
        return n;
    }

    @Override
    public LeavePolicy.Summary leaveSummary() {
        return LeavePolicy.summary(store.leaveLaunchDates(), store.pendingLeaveLaunches(), LocalDate.now());
    }

    @Override
    public String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "—";
        }
    }

    @Override
    public void onChangeDate(LocalDate next) {
        clearSnackbar();
        date = next;
        show();
    }

    @Override
    public void onChangeMonth(YearMonth next) {
        month = next;
        show();
    }

    @Override
    public void onOpenDate(LocalDate d) {
        date = d;
        page = "Hoje";
        show();
    }

    @Override
    public void onOpenSection(String section) {
        settingsSection = section;
        page = "Ajustes";
        show();
    }

    @Override
    public void onSelectThemeMode(String mode) {
        if (store.themeMode().equals(ThemeMode.normalize(mode))) return;
        store.setThemeMode(mode);
        recreate();
    }

    @Override
    public void onConfirmLeaveLaunch(LocalDate leaveDate, boolean done) {
        calendarDialogs.confirmLeaveLaunch(leaveDate, done);
    }

    @Override
    public void onShowLeaveLaunches() {
        calendarDialogs.showLeaveLaunches();
    }

    @Override
    public void onToggleDev(boolean enabled) {
        DevNotifications.setEnabled(this, enabled);
        devUnlocked = false;
        if (!enabled) settingsSection = "";
        show();
    }

    @Override
    public void onVersionTap() {
        long nowMs = SystemClock.elapsedRealtime();
        versionTaps = nowMs - lastVersionTap > 3000L ? 1 : versionTaps + 1;
        lastVersionTap = nowMs;
        if (versionTaps >= 7) {
            versionTaps = 0;
            devUnlocked = true;
            toast("Opções de desenvolvedor disponíveis em Ajustes.");
            onOpenSection("Modo desenvolvedor");
        }
    }

    // --- Punches & confirmations ---

    @Override
    public void onPrimaryPunch(int slot) {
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
            if (dayHandles != null && dayHandles.primaryPunchButton != null) {
                dayHandles.primaryPunchButton.performHapticFeedback(
                        Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.VIRTUAL_KEY);
            }
            primaryLockUntil = SystemClock.elapsedRealtime() + PRIMARY_DEBOUNCE_MS;
            snackbarText = JourneyUi.punchMessage(slot, minutes);
            snackbarUntil = SystemClock.elapsedRealtime() + SNACKBAR_DURATION_MS;
            snackbarUndo = () -> {
                if (!Arrays.equals(updated, store.read(targetDate))) {
                    toast("Os registros mudaram; não foi possível desfazer.");
                    clearSnackbar();
                    show();
                    return;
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

    @Override
    public void onPickSlot(int slot) {
        int old = store.read(date)[slot];
        int initial = old >= 0 ? old : (date.equals(LocalDate.now()) ? now() : store.schedule(slot));
        ui.showTimePicker(Hours.LABELS[slot], initial, old >= 0,
                (v, h, m) -> saveSlot(slot, h * 60 + m),
                () -> {
                    AlertDialog confirm = ui.alert()
                            .setTitle("Excluir registro")
                            .setMessage("Excluir este registro?")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Excluir", (a, b) -> saveSlot(slot, -1))
                            .show();
                    Button del = confirm.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (del != null) { del.setAllCaps(false); del.setTextColor(palette.danger); }
                    Button cancel = confirm.getButton(DialogInterface.BUTTON_NEGATIVE);
                    if (cancel != null) { cancel.setAllCaps(false); cancel.setTextColor(palette.muted); }
                });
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
                toast("Os registros mudaram. Tente novamente.");
                show();
                return;
            }
            if (!store.save(targetDate, updated)) { toast("Não foi possível salvar."); return; }
            clearSnackbar();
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
        AlertDialog dialog = ui.alert()
                .setTitle(warning == JourneyUi.EARLY_RETURN ? "Retorno antecipado" : "Jornada curta")
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_register, (d, w) -> accept.run())
                .create();
        dialog.setOnDismissListener(d -> punchConfirmationOpen = false);
        dialog.show();
        ui.styleDialogButtons(dialog, false);
    }

    // --- Permissions & Dev status ---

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

    @Override
    public void onRefreshPermissions() {
        refreshPermissionStatuses();
    }

    private void refreshPermissionStatuses() {
        if (settingsHandles == null) return;
        ui.updateStatusBadge(settingsHandles.notifStatusBadge, notificationsGranted());
        ui.updateStatusBadge(settingsHandles.alarmStatusBadge, exactAlarmsGranted());
    }

    @Override
    public void onRefreshDevStatus() {
        refreshDevStatus();
    }

    private void refreshDevStatus() {
        if (settingsHandles == null || settingsHandles.devStatus == null) return;
        String text = "Notificações: " + (notificationsGranted() ? "permitidas" : "bloqueadas")
                + "\nCanal de lembretes: " + (ReminderReceiver.channelEnabled(this) ? "ativo" : "bloqueado")
                + "\nCanal de folgas: " + (LeaveReminder.channelEnabled(this) ? "ativo" : "bloqueado")
                + "\nAlarmes exatos: " + (exactAlarmsGranted() ? "permitidos" : "não permitidos")
                + "\n\n" + DevNotifications.status(this);
        if (!text.contentEquals(settingsHandles.devStatus.getText())) settingsHandles.devStatus.setText(text);
    }

    @Override
    public void onRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 14);
            return;
        }
        if (!notificationsGranted()) {
            try {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } catch (Exception e) {
                toast("Ative as notificações nas configurações do Android.");
            }
            return;
        }
        ReminderReceiver.scheduleAll(this);
        refreshPermissionStatuses();
        toast("Notificações permitidas. Confira os alarmes exatos.");
    }

    // --- Privacy, CSV & JSON backup ---

    @Override
    public void onShowPrivacyPolicy() {
        AlertDialog dialog = ui.alert().setTitle("Política de privacidade")
                .setMessage("Ponto Pessoal funciona offline, sem conta, anúncios, rastreamento ou coleta pelo desenvolvedor. Horários, folgas e preferências são armazenados localmente. Você pode exportar CSV ou backup JSON pelo seletor do Android; o destino escolhido pode ser um provedor externo. Arquivos exportados não são criptografados. Exclua registros pelo app ou limpe seus dados nas configurações do Android. O app usa notificações, reinício e alarmes exatos opcionais para lembretes. Não acessa localização, contatos nem armazenamento amplo. Contato: github.com/luizcssantos1/ponto-pessoal-android/issues.")
                .setNegativeButton("Fechar", null).setPositiveButton("Política online", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://luizcssantos1.github.io/ponto-pessoal-android/privacy.html")));
                    } catch (ActivityNotFoundException e) {
                        toast("Navegador indisponível.");
                    }
                }).show();
        ui.styleDialogButtons(dialog, false);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackupDocument(boolean export) {
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "ponto-pessoal-backup-" + LocalDate.now() + ".json");
        startActivityForResult(intent, export ? 21 : 22);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onExportCsv() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("text/csv");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE, "ponto-pessoal-" + LocalDate.now() + ".csv");
        startActivityForResult(i, 12);
    }

    private void restoreBackup(Uri uri) {
        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > BackupCodec.MAX_BYTES) throw new IOException("Backup acima de 4 MB.");
                    bytes.write(buffer, 0, n);
                }
                Map<String, Object> values = BackupCodec.decode(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    AlertDialog confirm = ui.alert().setTitle("Restaurar backup?")
                            .setMessage("O arquivo contém " + BackupCodec.recordedDays(values) + " dias registrados. A restauração substitui os registros, folgas e configurações atuais. Crie um backup atual antes de continuar. Não altera o modo desenvolvedor.")
                            .setNegativeButton("Cancelar", null).setPositiveButton("Restaurar", (d, w) -> {
                                if (!store.restoreSnapshot(values)) {
                                    toast("Falha ao gravar backup. Confira o armazenamento.");
                                    return;
                                }
                                clearSnackbar();
                                primaryLockUntil = 0;
                                LeaveReminder.cancelNotice(this);
                                ReminderReceiver.scheduleAll(this);
                                show();
                                toast("Backup restaurado.");
                            }).show();
                    ui.styleDialogButtons(confirm, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) toast("Backup inválido ou ilegível. Nenhum registro foi substituído.");
                });
            }
        }, "ponto-backup-read").start();
    }

    private void writeBackup(Uri uri) {
        Map<String, ?> snapshot = store.prefs.getAll();
        new Thread(() -> {
            String result;
            try {
                byte[] payload = BackupCodec.encode(snapshot).getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException();
                    out.write(payload);
                }
                result = "Backup JSON exportado.";
            } catch (Exception e) {
                result = "Não foi possível criar o backup.";
            }
            String message = result;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) toast(message);
            });
        }, "ponto-backup-write").start();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == 21) { writeBackup(data.getData()); return; }
        if (request == 22) { restoreBackup(data.getData()); return; }
        if (request == 12) {
            try (OutputStream os = getContentResolver().openOutputStream(data.getData())) {
                if (os == null) throw new IOException();
                os.write(store.csv().getBytes(StandardCharsets.UTF_8));
                toast("CSV exportado.");
            } catch (IOException e) {
                toast("Não foi possível exportar.");
            }
        }
    }

    @Override
    public void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
