package br.com.pontopessoal;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Diálogos de calendário de trabalho, localidade, feriados fixos e lançamentos de folga. */
final class CalendarDialogs {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    interface Host {
        Store store();
        DateTimeFormatter dateFormat();
        void toast(String message);
        void refreshAll();
    }

    private final UiKit ui;
    private final Host host;

    CalendarDialogs(UiKit ui, Host host) {
        this.ui = ui;
        this.host = host;
    }

    void chooseLocality() {
        Store store = host.store();
        String[] options = {"Brasil — apenas calendário nacional", "Maringá — PR", "Outra localidade (manual)"};
        AlertDialog d = ui.alert().setTitle("Localidade da empresa")
                .setItems(options, (dialog, index) -> {
                    if (index < 2) {
                        store.setLocality(index == 0 ? "Brasil" : HolidayCalendar.MARINGA);
                        ReminderReceiver.scheduleAll(ui.activity);
                        host.refreshAll();
                    } else {
                        EditText input = styledInput("Cidade — UF");
                        if (!store.locality().equals("Brasil") && !store.locality().equals(HolidayCalendar.MARINGA)) {
                            input.setText(store.locality());
                        }
                        AlertDialog edit = ui.alert().setTitle("Localidade personalizada").setView(wrapInput(input))
                                .setMessage("Cadastre os feriados da empresa manualmente. As datas fixas personalizadas são mantidas ao mudar a localidade.")
                                .setNegativeButton("Cancelar", null).setPositiveButton("Salvar", null).create();
                        edit.show();
                        ui.styleDialogButtons(edit, false);
                        edit.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
                            String value = input.getText().toString().trim();
                            if (value.isEmpty() || value.matches("(?s).*\\p{Cntrl}.*")) {
                                input.setError("Informe a cidade e UF.");
                                return;
                            }
                            store.setLocality(value);
                            ReminderReceiver.scheduleAll(ui.activity);
                            edit.dismiss();
                            host.refreshAll();
                        });
                    }
                }).setNegativeButton("Cancelar", null).show();
        ui.styleDialogButtons(d, false);
    }

    void annualHolidaySettings() {
        Store store = host.store();
        Map<MonthDay, String> annual = store.annualHolidays();
        List<MonthDay> keys = new ArrayList<>(annual.keySet());
        List<String> labels = new ArrayList<>();
        labels.add("Adicionar feriado fixo anual");
        DateTimeFormatter dayMonth = DateTimeFormatter.ofPattern("dd/MM", PT_BR);
        for (MonthDay day : keys) labels.add(day.format(dayMonth) + " · " + annual.get(day));
        AlertDialog dialog = ui.alert().setTitle("Feriados fixos da empresa")
                .setItems(labels.toArray(new String[0]), (d, index) -> {
                    if (index == 0) {
                        ui.showDatePicker(LocalDate.now(), false, (v, y, m, day) -> editAnnualHoliday(MonthDay.of(m + 1, day)));
                    } else {
                        editAnnualHoliday(keys.get(index - 1));
                    }
                }).setNegativeButton("Fechar", null).show();
        ui.styleDialogButtons(dialog, false);
    }

    private void editAnnualHoliday(MonthDay day) {
        Store store = host.store();
        EditText input = styledInput("Nome do feriado");
        String previous = store.annualHolidays().get(day);
        if (previous != null) input.setText(previous);
        AlertDialog.Builder builder = ui.alert()
                .setTitle(day.format(DateTimeFormatter.ofPattern("dd/MM", PT_BR)))
                .setView(wrapInput(input))
                .setMessage("Repete todo ano, em qualquer localidade configurada. Metas já registradas não mudam.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", null);
        if (previous != null) {
            builder.setNeutralButton("Excluir", (d, w) -> {
                store.removeAnnualHoliday(day);
                ReminderReceiver.scheduleAll(ui.activity);
                host.refreshAll();
            });
        }
        AlertDialog dialog = builder.create();
        dialog.show();
        ui.styleDialogButtons(dialog, previous != null);
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString().trim();
            if (value.isEmpty() || value.matches("(?s).*\\p{Cntrl}.*")) {
                input.setError("Informe um nome.");
                return;
            }
            store.setAnnualHoliday(day, value);
            ReminderReceiver.scheduleAll(ui.activity);
            dialog.dismiss();
            host.refreshAll();
        });
    }

    void showHolidayCalendar(int year) {
        Store store = host.store();
        Map<LocalDate, String> automatic = store.holidays(year);
        Map<LocalDate, String> dates = new TreeMap<>(HolidayCalendar.optional(year, store.maringaHolidays()));
        if (!store.locality().endsWith("PR")) dates.remove(LocalDate.of(year, 12, 19));
        dates.putAll(automatic);
        for (String key : store.prefs.getAll().keySet()) {
            if (!key.startsWith("holiday_override_")) continue;
            try {
                LocalDate date = LocalDate.parse(key.substring("holiday_override_".length()));
                if (date.getYear() == year && !dates.containsKey(date)) dates.put(date, "Data personalizada");
            } catch (DateTimeParseException ignored) {}
        }
        List<LocalDate> dayList = new ArrayList<>(dates.keySet());
        String[] labels = new String[dayList.size()];
        DateTimeFormatter dayMonth = DateTimeFormatter.ofPattern("dd/MM", PT_BR);
        for (int i = 0; i < dayList.size(); i++) {
            LocalDate d = dayList.get(i);
            labels[i] = d.format(dayMonth) + " • " + dates.get(d)
                    + "\n" + (store.workday(d) ? "Expediente" : "Sem expediente")
                    + (automatic.containsKey(d) ? "" : " · data opcional");
        }
        AlertDialog dialog = ui.alert()
                .setTitle("Calendário de trabalho — " + year)
                .setItems(labels, (d, w) -> chooseHolidayOverride(dayList.get(w)))
                .setNegativeButton("Fechar", null).show();
        ui.styleDialogButtons(dialog, false);
    }

    void pickHolidayOverride() {
        ui.showDatePicker(LocalDate.now(), false, (v, y, m, d) -> chooseHolidayOverride(LocalDate.of(y, m + 1, d)));
    }

    void chooseHolidayOverride(LocalDate date) {
        Store store = host.store();
        if (Hours.hasAny(store.read(date))) {
            AlertDialog dialog = ui.alert()
                    .setTitle("Meta preservada")
                    .setMessage("Esta data já possui registros. Para proteger o histórico, sua classificação e meta não serão recalculadas.")
                    .setPositiveButton("OK", null).show();
            ui.styleDialogButtons(dialog, false);
            return;
        }
        String[] modes = {"Calendário automático", "Folga com lançamento no dia seguinte", "Expediente (meta diária)", "Folga sem lançamento"};
        int current = store.holidayOverride(date);
        final int[] selected = {current == HolidayCalendar.OFF && !store.leaveRequiresLaunch(date) ? 3 : current};
        AlertDialog dialog = ui.alert()
                .setTitle(date.format(host.dateFormat()))
                .setSingleChoiceItems(modes, selected[0], (d, w) -> selected[0] = w)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (d, w) -> {
                    int mode = selected[0] == 3 ? HolidayCalendar.OFF : selected[0];
                    if (store.setHolidayOverride(date, mode, selected[0] == 1)) {
                        LeaveReminder.cancelNotice(ui.activity);
                        ReminderReceiver.scheduleAll(ui.activity);
                        host.toast("Calendário atualizado.");
                        host.refreshAll();
                    } else {
                        host.toast("Não foi possível alterar a data.");
                    }
                }).show();
        ui.styleDialogButtons(dialog, false);
    }

    void showLeaveLaunches() {
        Store store = host.store();
        List<LocalDate> dates = new ArrayList<>(store.leaveLaunchDates());
        if (dates.isEmpty()) {
            AlertDialog dialog = ui.alert()
                    .setTitle("Lançamentos de folga")
                    .setMessage("Nenhuma folga com lançamento cadastrada. Configure uma data no calendário de trabalho.")
                    .setPositiveButton("OK", null).show();
            ui.styleDialogButtons(dialog, false);
            return;
        }
        LocalDate today = LocalDate.now();
        String[] rows = new String[dates.size()];
        DateTimeFormatter brDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
        for (int i = 0; i < dates.size(); i++) {
            LocalDate d = dates.get(i);
            String state = LeavePolicy.stateLabel(LeavePolicy.state(d, store.leaveLaunched(d), today));
            rows[i] = d.format(brDate) + " • " + state
                    + "\nLançamento previsto: " + LeavePolicy.dueDate(d).format(brDate);
        }
        AlertDialog dialog = ui.alert()
                .setTitle("Lançamentos de folga")
                .setItems(rows, (d, w) -> {
                    LocalDate selected = dates.get(w);
                    if (selected.isAfter(LocalDate.now())) {
                        host.toast("A folga ainda não ocorreu.");
                        return;
                    }
                    confirmLeaveLaunch(selected, !store.leaveLaunched(selected));
                }).setNegativeButton("Fechar", null).show();
        ui.styleDialogButtons(dialog, false);
    }

    void confirmLeaveLaunch(LocalDate d, boolean done) {
        Store store = host.store();
        String dateText = d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR));
        AlertDialog dialog = ui.alert()
                .setTitle(done ? "Confirmar lançamento" : "Reabrir pendência")
                .setMessage(done ? "Você já lançou a folga de " + dateText + " no sistema da empresa?"
                        : "Voltar a lembrar sobre a folga de " + dateText + "?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(done ? "Confirmar" : "Reabrir", (a, w) -> {
                    if (store.setLeaveLaunched(d, done)) {
                        LeaveReminder.cancelNotice(ui.activity);
                        ReminderReceiver.scheduleAll(ui.activity);
                        host.toast(done ? "Folga marcada como lançada." : "Pendência reaberta.");
                        host.refreshAll();
                    } else {
                        host.toast("Não foi possível alterar o lançamento.");
                    }
                }).show();
        ui.styleDialogButtons(dialog, false);
    }

    private EditText styledInput(String hint) {
        EditText input = new EditText(ui.activity);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setTextColor(ui.p.fg);
        input.setHintTextColor(ui.p.muted);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});
        return input;
    }

    private LinearLayout wrapInput(EditText input) {
        LinearLayout wrap = ui.vertical();
        wrap.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(4));
        ui.add(wrap, input);
        return wrap;
    }
}
