package br.com.pontopessoal;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import java.time.LocalDate;

/** Tela Ajustes: menu de categorias, aparência (LCS Cloud), jornada, calendário, notificações, privacidade e QA. */
final class SettingsScreen {
    interface Host {
        Store store();
        String settingsSection();
        boolean devVisible();
        String versionName();
        LeavePolicy.Summary leaveSummary();
        void onOpenSection(String section);
        void onSelectThemeMode(String mode);
        void onRequestNotificationPermission();
        void onRefreshPermissions();
        void onRefreshDevStatus();
        void onToggleDev(boolean enabled);
        void onVersionTap();
        void onExportCsv();
        void onBackupDocument(boolean export);
        void onShowPrivacyPolicy();
        void toast(String message);
        void refreshAll();
    }

    static final class Handles {
        TextView notifStatusBadge, alarmStatusBadge, devStatus;
    }

    private SettingsScreen() {}

    static Handles render(UiKit ui, LinearLayout body, Host host, CalendarDialogs calendar) {
        Handles h = new Handles();
        Store store = host.store();
        String section = host.settingsSection();
        AppPalette pal = ui.p;

        if (section.isEmpty()) {
            LinearLayout menu = ui.card(body);
            ui.add(menu, ui.kicker("Preferências"));
            ui.gap(menu, 4);
            ui.add(menu, ui.label("Ajustes", 20, pal.fg, true));
            ui.gap(menu, 8);
            ui.category(menu, "Aparência", ThemeMode.shortLabel(store.themeMode()), R.drawable.ui_settings, () -> host.onOpenSection("Aparência"));
            ui.category(menu, "Jornada de trabalho", "Meta diária, horários e almoço", R.drawable.ui_clock, () -> host.onOpenSection("Jornada de trabalho"));
            ui.category(menu, "Calendário de trabalho", store.locality() + " · feriados e folgas", R.drawable.ui_calendar, () -> host.onOpenSection("Calendário de trabalho"));
            ui.category(menu, "Lançamentos de folga", host.leaveSummary().label(), R.drawable.ui_clipboard, () -> host.onOpenSection("Lançamentos de folga"));
            ui.category(menu, "Notificações", "Lembretes e permissões", R.drawable.ui_bell, () -> host.onOpenSection("Notificações"));
            ui.category(menu, "Dados e privacidade", "Exportação e armazenamento local", R.drawable.ui_shield, () -> host.onOpenSection("Dados e privacidade"));
            ui.category(menu, "Sobre o aplicativo", "Versão " + host.versionName() + " · LCS Cloud", R.drawable.ui_info, () -> host.onOpenSection("Sobre o aplicativo"));
            if (host.devVisible()) {
                ui.category(menu, "Modo desenvolvedor", "Ferramentas internas de QA", R.drawable.ui_settings, () -> host.onOpenSection("Modo desenvolvedor"));
            }
            versionFooter(ui, body, host);
            return h;
        }

        LinearLayout back = ui.horizontal();
        back.addView(ui.iconButton(R.drawable.ui_left, "Voltar para Ajustes", () -> host.onOpenSection("")));
        back.addView(ui.label(section, 16, pal.fg, true), new LinearLayout.LayoutParams(0, -2, 1));
        ui.add(body, back);
        ui.gap(body, 8);

        switch (section) {
            case "Aparência":
                appearanceSettings(ui, body, host);
                break;
            case "Jornada de trabalho":
                journeySettings(ui, body, host);
                break;
            case "Calendário de trabalho":
                holidaySettings(ui, body, host, calendar);
                break;
            case "Lançamentos de folga":
                leaveSettings(ui, body, host, calendar);
                break;
            case "Notificações":
                notificationSettings(ui, body, host, h);
                break;
            case "Dados e privacidade":
                privacySettings(ui, body, host);
                break;
            case "Sobre o aplicativo":
                aboutSettings(ui, body, host);
                break;
            case "Modo desenvolvedor":
                if (host.devVisible()) developerSettings(ui, body, host, h);
                else host.onOpenSection("");
                break;
            default:
                host.onOpenSection("");
        }
        return h;
    }

    private static void appearanceSettings(UiKit ui, LinearLayout body, Host host) {
        Store store = host.store();
        AppPalette pal = ui.p;
        LinearLayout card = ui.card(body);
        ui.add(card, ui.kicker("Identidade LCS Cloud"));
        ui.gap(card, 4);
        ui.add(card, ui.label("Tema do aplicativo", 18, pal.fg, true));
        ui.gap(card, 4);
        ui.add(card, ui.label("Alterne entre o modo claro estilo papel (#F7F6EF), o modo escuro petróleo (#132D3B) ou acompanhe o tema do Android.", 13, pal.muted, false));
        ui.gap(card, 12);
        String current = store.themeMode();
        for (String mode : ThemeMode.ALL) {
            Button b = ui.selectionButton(ThemeMode.label(mode), mode.equals(current), () -> host.onSelectThemeMode(mode));
            b.setContentDescription(ThemeMode.label(mode) + (mode.equals(current) ? ", selecionado" : ""));
            ui.add(card, b);
            ui.gap(card, 8);
        }
    }

    private static void journeySettings(UiKit ui, LinearLayout body, Host host) {
        Store store = host.store();
        AppPalette pal = ui.p;
        LinearLayout c = ui.card(body);
        ui.add(c, ui.kicker("Configuração diária"));
        ui.gap(c, 4);
        ui.add(c, ui.label("Jornada padrão", 18, pal.fg, true));
        ui.add(c, ui.label("A meta é fixada para cada dia útil ao registrar o primeiro ponto.", 13, pal.muted, false));
        ui.gap(c, 8);

        ui.wide(c, "Meta diária: " + Hours.duration(store.target()), false, () -> {
            int t = store.target();
            ui.showTimePicker("Meta diária", t, false, (v, h, m) -> {
                if (h == 0 && m == 0) {
                    host.toast("Informe uma meta maior que zero.");
                    return;
                }
                store.prefs.edit().putInt("target", h * 60 + m).apply();
                ReminderReceiver.scheduleAll(ui.activity);
                host.refreshAll();
            }, null);
        });

        ui.add(c, ui.label("Almoço com início livre. O lembrete de retorno é calculado após registrar a saída.", 14, pal.muted, false));
        ui.wide(c, "Duração do almoço: " + Hours.duration(store.lunchDuration()), false, () -> {
            int t = store.lunchDuration();
            ui.showTimePicker("Duração do almoço", t, false, (v, h, m) -> {
                if (h == 0 && m == 0) {
                    host.toast("Informe um intervalo maior que zero.");
                    return;
                }
                store.prefs.edit().putInt("lunch_duration", h * 60 + m).apply();
                ReminderReceiver.scheduleAll(ui.activity);
                host.refreshAll();
            }, null);
        });

        for (int i : new int[]{0, 3}) {
            final int slot = i;
            int m = store.schedule(i);
            ui.wide(c, Hours.LABELS[i] + ": " + Hours.clock(m), false, () ->
                    ui.showTimePicker(Hours.LABELS[slot], m, false, (v, h, min) -> {
                        store.prefs.edit().putInt("schedule_" + slot, h * 60 + min).apply();
                        ReminderReceiver.scheduleAll(ui.activity);
                        host.refreshAll();
                    }, null));
        }
        ui.add(c, ui.label("Após registrar o retorno do almoço, o lembrete de saída passa a usar a saída prevista do dia.", 13, pal.muted, false));
        ui.gap(c, 8);

        ui.add(c, ui.label("Dias úteis e lembretes", 14, pal.muted, false));
        ui.gap(c, 8);
        String[] names = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
        String[] fullNames = {"Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado", "Domingo"};
        for (int start = 0; start < 7; start += 4) {
            LinearLayout days = ui.horizontal();
            for (int i = start; i < Math.min(start + 4, 7); i++) {
                final int mask = 1 << i;
                boolean on = (store.prefs.getInt("days", 31) & mask) != 0;
                Button day = ui.selectionButton(names[i], on, () -> {
                    store.prefs.edit().putInt("days", store.prefs.getInt("days", 31) ^ mask).apply();
                    ReminderReceiver.scheduleAll(ui.activity);
                    host.refreshAll();
                });
                day.setContentDescription(fullNames[i] + (on ? ", selecionado" : ", não selecionado"));
                ui.weighted(days, day);
            }
            ui.add(c, days);
            ui.gap(c, 8);
        }
    }

    private static void holidaySettings(UiKit ui, LinearLayout body, Host host, CalendarDialogs calendar) {
        Store store = host.store();
        AppPalette pal = ui.p;
        LinearLayout section = ui.card(body);
        ui.add(section, ui.iconLabel("Calendário de trabalho", R.drawable.ui_calendar, pal.fg, 18));
        ui.gap(section, 8);
        ui.add(section, ui.label("Localidade: " + store.locality(), 14, pal.accent, true));
        ui.gap(section, 8);
        ui.wide(section, "Alterar localidade da empresa", false, calendar::chooseLocality);
        ui.wide(section, "Feriados fixos personalizados", false, calendar::annualHolidaySettings);
        ui.add(section, ui.label("Outras cidades: cadastre os feriados locais fixos e as exceções móveis por data. Não há consulta automática de legislação.", 13, pal.muted, false));
        ui.add(section, ui.label("Calendário offline. Feriados sem expediente têm meta zero e não geram lembretes de entrada/saída. Metas já registradas são preservadas.", 13, pal.muted, false));
        ui.gap(section, 8);

        Switch national = new Switch(ui.activity);
        national.setText(R.string.national_holidays);
        national.setTextColor(pal.fg);
        national.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        national.setChecked(store.nationalHolidays());
        national.setOnCheckedChangeListener((v, checked) -> {
            store.prefs.edit().putBoolean("holidays_national", checked).apply();
            ReminderReceiver.scheduleAll(ui.activity);
        });
        ui.add(section, national);

        Switch local = new Switch(ui.activity);
        local.setText(R.string.maringa_holidays);
        local.setTextColor(pal.fg);
        local.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        local.setChecked(store.maringaHolidays());
        local.setOnCheckedChangeListener((v, checked) -> {
            store.prefs.edit().putBoolean("holidays_maringa", checked).apply();
            ReminderReceiver.scheduleAll(ui.activity);
        });
        if (HolidayCalendar.MARINGA.equals(store.locality())) ui.add(section, local);

        ui.gap(section, 8);
        int year = LocalDate.now().getYear();
        ui.wide(section, "Consultar calendário " + year, false, () -> calendar.showHolidayCalendar(year));
        ui.wide(section, "Consultar calendário " + (year + 1), false, () -> calendar.showHolidayCalendar(year + 1));
        ui.wide(section, "Configurar folga ou expediente por data", false, calendar::pickHolidayOverride);
        ui.wide(section, "Lançamentos de folga", false, () -> host.onOpenSection("Lançamentos de folga"));
        ui.add(section, ui.label("Escolha Folga com lançamento para receber aviso no dia seguinte, no horário de entrada. Confirme no aplicativo após lançar no sistema da empresa.", 13, pal.muted, false));
        ui.add(section, ui.label("Carnaval, emendas, vésperas e 19/12 não são folgas automáticas. Confirme o calendário com sua empresa. O retorno de almoço continua disponível se houver intervalo realmente iniciado.", 13, pal.muted, false));
    }

    private static void leaveSettings(UiKit ui, LinearLayout body, Host host, CalendarDialogs calendar) {
        AppPalette pal = ui.p;
        LinearLayout leaves = ui.card(body);
        ui.add(leaves, ui.label("Configure a folga e confirme após registrar no sistema da empresa.", 14, pal.muted, false));
        ui.gap(leaves, 12);
        LeavePolicy.Summary summary = host.leaveSummary();
        ui.add(leaves, ui.label("Agendadas", 13, pal.muted, false));
        ui.add(leaves, ui.metric(String.valueOf(summary.scheduled), 24, pal.fg));
        ui.gap(leaves, 8);
        ui.divider(leaves);
        ui.gap(leaves, 8);
        ui.add(leaves, ui.label("A lançar (hoje ou em atraso)", 13, pal.muted, false));
        ui.add(leaves, ui.metric(String.valueOf(summary.due), 24, summary.due > 0 ? pal.badgePendingFg : pal.fg));
        ui.gap(leaves, 8);
        ui.divider(leaves);
        ui.gap(leaves, 8);
        ui.add(leaves, ui.label("Lançadas", 13, pal.muted, false));
        ui.add(leaves, ui.metric(String.valueOf(summary.done), 24, pal.success));
        ui.gap(leaves, 8);
        ui.wide(leaves, "Cadastrar folga", true, calendar::pickHolidayOverride);
        ui.wide(leaves, "Consultar lançamentos", false, calendar::showLeaveLaunches);
    }

    private static void notificationSettings(UiKit ui, LinearLayout body, Host host, Handles h) {
        Store store = host.store();
        AppPalette pal = ui.p;
        LinearLayout reminders = ui.card(body);
        ui.add(reminders, ui.label("Notificações", 18, pal.fg, true));
        Switch sw = new Switch(ui.activity);
        sw.setText(R.string.reminders_toggle);
        sw.setTextColor(pal.fg);
        sw.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        sw.setChecked(store.reminders());
        sw.setOnCheckedChangeListener((v, on) -> {
            store.prefs.edit().putBoolean("reminders", on).apply();
            if (on) host.onRequestNotificationPermission();
            ReminderReceiver.scheduleAll(ui.activity);
        });
        ui.add(reminders, sw);
        ui.gap(reminders, 8);

        Switch alarmSw = new Switch(ui.activity);
        alarmSw.setText(R.string.alarm_sound_toggle);
        alarmSw.setTextColor(pal.fg);
        alarmSw.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        alarmSw.setChecked(store.alarmSound());
        alarmSw.setOnCheckedChangeListener((v, on) -> {
            store.setAlarmSound(on);
            if (!on) AlarmRingService.stop(ui.activity);
            ReminderReceiver.scheduleAll(ui.activity);
            host.refreshAll();
        });
        ui.add(reminders, alarmSw);
        ui.add(reminders, ui.label("Toca o som de alarme do aparelho com vibração na Entrada, Retorno do almoço e Saída prevista até você tocar em Parar (limite de 60 s). Lançamentos de folga continuam como notificação.", 13, pal.muted, false));
        ui.gap(reminders, 8);

        if (store.alarmSound()) {
            if (AlarmRingService.isRinging()) {
                ui.wide(reminders, "Parar alarme", true, () -> {
                    AlarmRingService.stop(ui.activity);
                    host.refreshAll();
                });
            } else {
                ui.wide(reminders, "Testar alarme sonoro", false, () -> {
                    String status = ReminderReceiver.postNotification(ui.activity, 3, true);
                    host.toast(status);
                    host.refreshAll();
                });
            }
        }

        h.notifStatusBadge = ui.permissionRow(reminders, "Permitir notificações", host::onRequestNotificationPermission);
        if (Build.VERSION.SDK_INT >= 31) {
            h.alarmStatusBadge = ui.permissionRow(reminders, "Configurar alarmes exatos", () -> {
                try {
                    ui.activity.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + ui.activity.getPackageName())));
                } catch (Exception e) {
                    host.toast("Abra as permissões de alarme nas configurações do Android.");
                }
            });
        }
        host.onRefreshPermissions();
        ui.add(reminders, ui.label("Permite ao Android disparar lembretes e alarmes no minuto exato, mesmo com a tela bloqueada. Sem essa permissão, os avisos podem atrasar.", 13, pal.muted, false));
    }

    private static void privacySettings(UiKit ui, LinearLayout body, Host host) {
        AppPalette pal = ui.p;
        LinearLayout data = ui.card(body);
        ui.add(data, ui.label("Privacidade", 18, pal.fg, true));
        ui.add(data, ui.label("Os registros ficam no dispositivo. O backup JSON contém seus horários e configurações, sem criptografia. Guarde em local seguro antes de desinstalar.", 14, pal.muted, false));
        ui.gap(data, 8);
        ui.wide(data, "Exportar todos os registros (CSV)", false, host::onExportCsv);
        ui.wide(data, "Criar backup JSON", true, () -> host.onBackupDocument(true));
        ui.wide(data, "Restaurar backup JSON", false, () -> host.onBackupDocument(false));
        ui.wide(data, "Política de privacidade", false, host::onShowPrivacyPolicy);
    }

    private static void aboutSettings(UiKit ui, LinearLayout body, Host host) {
        AppPalette pal = ui.p;
        LinearLayout about = ui.card(body);
        ui.add(about, ui.kicker("LCS Cloud · QA & Automação"));
        ui.gap(about, 6);
        ui.add(about, ui.iconLabel("Ponto Pessoal", R.drawable.ui_clock, pal.fg, 18));
        ui.gap(about, 8);
        ui.add(about, ui.label("Controle pessoal de jornada offline, desenvolvido pela LCS Cloud. Soluções pequenas, testadas e documentadas. Não substitui o sistema oficial da empresa.", 14, pal.muted, false));
        ui.gap(about, 12);
        ui.wide(about, "Visitar lcsclouds.com.br", false, () -> {
            try {
                ui.activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://lcsclouds.com.br/#sobre")));
            } catch (ActivityNotFoundException e) {
                host.toast("Navegador indisponível.");
            }
        });
        versionFooter(ui, body, host);
    }

    private static void developerSettings(UiKit ui, LinearLayout body, Host host, Handles h) {
        boolean enabled = DevNotifications.enabled(ui.activity);
        if (!host.devVisible()) return;
        AppPalette pal = ui.p;
        LinearLayout dev = ui.card(body);
        ui.add(dev, ui.label("Modo desenvolvedor", 18, pal.fg, true));
        Switch toggle = new Switch(ui.activity);
        toggle.setText(R.string.dev_toggle);
        toggle.setTextColor(pal.fg);
        toggle.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        toggle.setChecked(enabled);
        toggle.setOnCheckedChangeListener((view, checked) -> host.onToggleDev(checked));
        ui.add(dev, toggle);
        ui.add(dev, ui.label("Simulações locais. Nenhum ponto ou lembrete real será alterado.", 13, pal.muted, false));
        if (!enabled) return;

        ui.gap(dev, 12);
        ui.add(dev, ui.label("Teste de notificações", 18, pal.fg, true));
        h.devStatus = ui.label("", 14, pal.muted, false);
        ui.add(dev, h.devStatus);
        ui.gap(dev, 8);

        Spinner type = new Spinner(ui.activity);
        String[] choices = {"Entrada", "Retorno do almoço", "Saída", "Lançamento de folga"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(ui.activity, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(adapter);
        type.setContentDescription("Tipo de notificação de teste");
        type.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        ui.add(dev, type);
        ui.gap(dev, 8);

        ui.wide(dev, "Disparar agora", true, () -> {
            DevNotifications.sendNow(ui.activity, DevTestPolicy.slotForIndex(type.getSelectedItemPosition()));
            host.onRefreshDevStatus();
        });
        ui.wide(dev, "Agendar para 30 segundos", false, () -> {
            DevNotifications.schedule(ui.activity, DevTestPolicy.slotForIndex(type.getSelectedItemPosition()));
            host.onRefreshDevStatus();
        });
        ui.wide(dev, "Cancelar testes pendentes e avisos", false, () -> {
            DevNotifications.cancel(ui.activity, "Testes cancelados.");
            host.onRefreshDevStatus();
        });
        ui.wide(dev, "Configurar canal de lembretes", false, () -> {
            try {
                ui.activity.startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ui.activity.getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, ReminderReceiver.CHANNEL));
            } catch (Exception e) {
                host.onRequestNotificationPermission();
            }
        });
        ui.wide(dev, "Configurar canal de lançamentos de folga", false, () -> {
            LeaveReminder.channel(ui.activity);
            try {
                ui.activity.startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ui.activity.getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, LeaveReminder.CHANNEL));
            } catch (Exception e) {
                host.onRequestNotificationPermission();
            }
        });
        ui.add(dev, ui.label("Para testar em segundo plano, agende e bloqueie a tela. Alarmes aproximados e restrições de bateria podem atrasar a entrega. Não force a parada do app.", 13, pal.muted, false));
        host.onRefreshDevStatus();
    }

    private static void versionFooter(UiKit ui, LinearLayout body, Host host) {
        TextView version = ui.label("Ponto Pessoal • versão " + host.versionName() + " • LCS Cloud", 12, ui.p.muted, false);
        version.setGravity(Gravity.CENTER);
        version.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
        version.setOnClickListener(v -> host.onVersionTap());
        ui.add(body, version);
    }
}
