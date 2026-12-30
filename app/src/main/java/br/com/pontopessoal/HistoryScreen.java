package br.com.pontopessoal;

import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/** Tela Histórico: resumo mensal, exportação CSV e lista de jornadas. */
final class HistoryScreen {
    interface Host {
        Store store();
        YearMonth month();
        int balance(YearMonth monthFilter);
        DateTimeFormatter dateFormat();
        DateTimeFormatter monthFormat();
        void onChangeMonth(YearMonth next);
        void onOpenDate(LocalDate d);
        void onExportCsv();
    }

    private HistoryScreen() {}

    static void render(UiKit ui, LinearLayout body, Host host) {
        Store store = host.store();
        YearMonth month = host.month();
        AppPalette pal = ui.p;

        LinearLayout c = ui.card(body);
        LinearLayout bar = ui.horizontal();
        bar.addView(ui.iconButton(R.drawable.ui_left, "Mês anterior", () -> host.onChangeMonth(month.minusMonths(1))));
        TextView m = ui.label(month.format(host.monthFormat()), 18, pal.fg, true);
        m.setGravity(Gravity.CENTER);
        ui.weighted(bar, m);
        Button nextMonth = ui.iconButton(R.drawable.ui_right, "Próximo mês", () -> {
            if (month.isBefore(YearMonth.now())) host.onChangeMonth(month.plusMonths(1));
        });
        ui.setButtonEnabled(nextMonth, month.isBefore(YearMonth.now()));
        bar.addView(nextMonth);
        ui.add(c, bar);
        ui.gap(c, 12);

        int monthBalance = host.balance(month);
        int total = 0, complete = 0, pending = 0;
        for (LocalDate d : store.dates()) {
            if (YearMonth.from(d).equals(month)) {
                int w = Hours.worked(store.read(d));
                if (w >= 0) { total += w; complete++; }
                else pending++;
            }
        }
        ui.add(c, ui.kicker("Resumo mensal"));
        ui.gap(c, 4);
        ui.add(c, ui.label("Saldo do mês", 13, pal.muted, false));
        ui.add(c, ui.metric(Hours.balance(monthBalance), 32, pal.balanceColor(monthBalance)));
        ui.gap(c, 12);
        ui.wide(c, "Exportar todos os registros (CSV)", false, host::onExportCsv);
        ui.wide(c, "Escolher uma data", false, () ->
                ui.showDatePicker(LocalDate.now(), true, (v, y, mo, day) -> host.onOpenDate(LocalDate.of(y, mo + 1, day))));

        LinearLayout a = ui.cardSurface();
        ui.add(a, ui.label("Horas no mês", 12, pal.muted, false));
        ui.gap(a, 4);
        ui.add(a, ui.metric(Hours.duration(total), 20, pal.fg));
        LinearLayout b = ui.cardSurface();
        ui.add(b, ui.label("Dias registrados", 12, pal.muted, false));
        ui.gap(b, 4);
        ui.add(b, ui.metric(String.valueOf(complete + pending), 20, pal.fg));
        ui.add(b, ui.label(JourneyUi.historyDayCounts(complete, pending), 12, pal.muted, false));
        ui.bento(body, a, b);

        if (complete + pending == 0) {
            LinearLayout empty = ui.card(body);
            ui.add(empty, ui.iconLabel("Nenhum registro neste mês", R.drawable.ui_calendar, pal.fg, 16));
            ui.gap(empty, 8);
            ui.add(empty, ui.label("Escolha outra data ou registre sua jornada na tela Hoje.", 14, pal.muted, false));
            ui.gap(empty, 12);
            ui.wide(empty, "Voltar para hoje", false, () -> host.onOpenDate(LocalDate.now()));
            return;
        }

        LinearLayout entries = ui.card(body);
        ui.add(entries, ui.kicker("Histórico"));
        ui.gap(entries, 4);
        ui.add(entries, ui.label("Registros do mês", 18, pal.fg, true));
        ui.gap(entries, 8);
        boolean first = true;
        for (LocalDate d : store.dates()) {
            if (!YearMonth.from(d).equals(month)) continue;
            if (!first) ui.divider(entries);
            first = false;
            int[] p = store.read(d);
            int w = Hours.worked(p);
            LinearLayout entry = ui.vertical();
            entry.setPadding(0, ui.dp(8), 0, ui.dp(8));
            LinearLayout row = ui.horizontal();
            LinearLayout details = ui.vertical();
            ui.add(details, ui.label(d.format(host.dateFormat()), 14, pal.fg, true));
            ui.add(details, ui.label(w < 0 ? "Registro incompleto" : Hours.duration(w), 12, w < 0 ? pal.badgePendingFg : pal.muted, false));
            if (w >= 0) ui.add(details, ui.metric(Hours.balance(w - store.dayTarget(d)), 14, pal.balanceColor(w - store.dayTarget(d))));
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(ui.iconButton(R.drawable.ui_right, "Ver ou editar " + d.format(host.dateFormat()), () -> host.onOpenDate(d)));
            ui.add(entry, row);
            ui.timeline(entry, p);
            ui.add(entries, entry);
        }
    }
}
