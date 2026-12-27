package br.com.pontopessoal;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Tela Hoje: jornada do dia, contagem de almoço, métricas bento e registros. */
final class DayScreen {
    interface Host {
        Store store();
        LocalDate date();
        int balance(java.time.YearMonth monthFilter);
        DateTimeFormatter dateFormat();
        void onChangeDate(LocalDate next);
        void onPrimaryPunch(int slot);
        void onPickSlot(int slot);
        void onConfirmLeaveLaunch(LocalDate leaveDate, boolean done);
        void onShowLeaveLaunches();
    }

    static final class Handles {
        TextView clock, worked, lunchTimer, lunchCaption, workProgressCaption;
        ProgressBar workProgress, lunchProgress;
        Button primaryPunchButton;
        LinearLayout leaveDueCard;
        LocalDate lastLeaveUiDay;
    }

    private DayScreen() {}

    static Handles render(UiKit ui, LinearLayout body, Host host) {
        Handles h = new Handles();
        Store store = host.store();
        LocalDate date = host.date();
        AppPalette pal = ui.p;
        boolean isToday = date.equals(LocalDate.now());
        boolean isWorkday = store.workday(date);
        int[] p = store.read(date);
        boolean hasAny = Hours.hasAny(p);
        int next = JourneyUi.nextSlot(p);

        h.leaveDueCard = ui.cardSurface();
        LinearLayout.LayoutParams pendingLp = new LinearLayout.LayoutParams(-1, -2);
        pendingLp.bottomMargin = ui.dp(12);
        body.addView(h.leaveDueCard, pendingLp);
        refreshLeaveDue(ui, h, host);

        LinearLayout header = ui.card(body);
        LinearLayout bar = ui.horizontal();
        bar.addView(ui.iconButton(R.drawable.ui_left, "Dia anterior", () -> host.onChangeDate(date.minusDays(1))));
        TextView d = ui.label(date.format(host.dateFormat()), 14, pal.fg, true);
        d.setGravity(Gravity.CENTER);
        ui.weighted(bar, d);
        Button nextDay = ui.iconButton(R.drawable.ui_right, "Próximo dia", () -> {
            if (date.isBefore(LocalDate.now())) host.onChangeDate(date.plusDays(1));
        });
        ui.setButtonEnabled(nextDay, date.isBefore(LocalDate.now()));
        bar.addView(nextDay);
        ui.add(header, bar);
        ui.gap(header, 8);

        TextView state = ui.badge(next < 0 ? "Jornada registrada" : !isToday ? "Registro anterior"
                        : Hours.lunchActive(p) ? "Em intervalo" : !isWorkday && !hasAny ? "Dia não útil"
                        : next == 0 ? "Aguardando entrada" : "Jornada em andamento",
                Hours.lunchActive(p) ? pal.badgePendingFg : next < 0 ? pal.success : pal.fg,
                Hours.lunchActive(p) ? pal.badgePendingBg : next < 0 ? pal.badgeActiveBg : pal.surfaceAlt);
        header.addView(state, ui.centeredWrap());
        ui.gap(header, 8);

        String calendarDay = store.calendarLabel(date);
        if (calendarDay != null) {
            TextView holiday = ui.badge(calendarDay, pal.badgePendingFg, pal.badgePendingBg);
            header.addView(holiday, ui.centeredWrap());
            ui.gap(header, 8);
        }

        if (isToday) {
            h.clock = ui.metric("", 40, pal.fg);
            h.clock.setGravity(Gravity.CENTER);
            ui.add(header, h.clock);
        }
        ui.gap(header, 12);
        ui.timeline(header, p);
        ui.gap(header, 12);

        if (isToday && next >= 0) {
            final int slot = next;
            String[] actions = {"Registrar entrada", "Registrar saída para almoço", "Registrar retorno", "Registrar saída"};
            h.primaryPunchButton = ui.wide(header, actions[slot], true, () -> host.onPrimaryPunch(slot));
            if (!isWorkday) ui.add(header, ui.label("Dia não útil: horas registradas contam como extra.", 12, pal.muted, false));
        } else if (!isToday) {
            ui.wide(header, "Voltar para hoje", false, () -> host.onChangeDate(LocalDate.now()));
        }

        if (isToday && Hours.lunchActive(p)) {
            LinearLayout lunch = ui.card(body);
            ui.add(lunch, ui.kicker("Intervalo"));
            ui.gap(lunch, 4);
            ui.add(lunch, ui.iconLabel("Intervalo de almoço", R.drawable.ui_coffee, pal.fg, 16));
            ui.gap(lunch, 8);
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                h.lunchTimer = ui.metric("", 24, pal.fg);
                ui.add(lunch, h.lunchTimer);
                h.lunchCaption = ui.label("Tempo restante", 12, pal.muted, false);
                ui.add(lunch, h.lunchCaption);
                ui.gap(lunch, 8);
                ui.add(lunch, ui.label("Retorno previsto: " + Hours.clock(due), 14, pal.accent, true));
                ui.gap(lunch, 8);
                h.lunchProgress = ui.progressBar(lunch, "Progresso do intervalo");
            } else {
                ui.add(lunch, ui.label("Retorno fora do dia: ajuste o registro.", 14, pal.muted, false));
            }
        }

        int target = store.dayTarget(date);
        int total = Hours.worked(p);

        LinearLayout stats = ui.cardSurface();
        ui.add(stats, ui.iconLabel("Horas trabalhadas", R.drawable.ui_clock, pal.muted, 12));
        ui.gap(stats, 8);
        h.worked = ui.metric("", 20, (!isWorkday && !hasAny) ? pal.muted : pal.fg);
        ui.add(stats, h.worked);
        ui.add(stats, ui.label(target > 0 ? "Meta: " + Hours.duration(target) : "Sem meta (dia não útil)", 12, pal.muted, false));
        if (target > 0 && (isToday || total >= 0)) {
            ui.gap(stats, 8);
            h.workProgress = ui.progressBar(stats, "Progresso da meta diária");
            h.workProgressCaption = ui.label("", 12, pal.muted, false);
            ui.add(stats, h.workProgressCaption);
        }

        LinearLayout bankCard = ui.cardSurface();
        ui.add(bankCard, ui.iconLabel("Banco de horas", R.drawable.ui_wallet, pal.muted, 12));
        ui.gap(bankCard, 8);
        int bank = host.balance(null);
        ui.add(bankCard, ui.metric(Hours.balance(bank), 20, pal.balanceColor(bank)));
        ui.add(bankCard, ui.label("Saldo acumulado total", 12, pal.muted, false));
        ui.add(bankCard, ui.label("Apenas jornadas completas", 12, pal.muted, false));
        if (total >= 0) {
            ui.gap(bankCard, 8);
            ui.add(bankCard, ui.label("Saldo do dia", 12, pal.muted, false));
            ui.add(bankCard, ui.metric(Hours.balance(total - target), 16, pal.balanceColor(total - target)));
        } else if (target > 0) {
            int out = Hours.expectedExit(p, target);
            if (out >= 0) {
                ui.gap(bankCard, 8);
                ui.add(bankCard, ui.label("Saída prevista", 12, pal.muted, false));
                ui.add(bankCard, ui.metric(Hours.clock(out % 1440), 20, pal.accent));
                if (out >= 1440) {
                    ui.add(bankCard, ui.label("+" + Hours.count(out / 1440, "dia", "dias"), 12, pal.badgePendingFg, true));
                    ui.add(bankCard, ui.label("Previsão apenas. Batidas após meia-noite não são suportadas.", 12, pal.muted, false));
                }
            }
        }
        ui.bento(body, stats, bankCard);

        LinearLayout punches = ui.card(body);
        ui.add(punches, ui.kicker("Batidas"));
        ui.gap(punches, 4);
        ui.add(punches, ui.label("Registros do dia", 18, pal.fg, true));
        ui.gap(punches, 8);
        int[] icons = {R.drawable.ui_enter, R.drawable.ui_coffee, R.drawable.ui_enter, R.drawable.ui_exit};
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            if (i > 0) ui.divider(punches);
            LinearLayout row = ui.horizontal();
            row.setMinimumHeight(ui.dim(R.dimen.lcs_touch_target));
            TextView name = ui.iconLabel(Hours.LABELS[i], icons[i], p[i] < 0 ? pal.muted : pal.fg, 13);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            TextView value = ui.metric(Hours.clock(p[i]), 16, p[i] < 0 ? pal.muted : pal.fg);
            value.setPadding(ui.dp(4), 0, ui.dp(4), 0);
            row.addView(value, new LinearLayout.LayoutParams(-2, -2));
            row.addView(ui.iconButton(p[i] < 0 ? R.drawable.ui_plus : R.drawable.ui_edit,
                    (p[i] < 0 ? "Adicionar " : "Editar ") + Hours.LABELS[i], () -> host.onPickSlot(slot)));
            ui.add(punches, row);
        }
        ui.gap(punches, 8);
        ui.add(punches, ui.label("Registre também no sistema oficial da empresa.", 12, pal.muted, false));
        return h;
    }

    static void refreshClock(UiKit ui, Handles h, Store store, LocalDate date) {
        if (h == null) return;
        LocalTime current = LocalTime.now();
        int minute = current.getHour() * 60 + current.getMinute();
        if (h.clock != null) h.clock.setText(current.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        if (h.worked == null && h.lunchTimer == null) return;
        int[] p = store.read(date);
        if (h.lunchTimer != null) {
            int due = Hours.expectedReturn(p, store.lunchDuration());
            if (due >= 0) {
                int left = due * 60 - current.toSecondOfDay();
                long n = Math.abs((long) left);
                h.lunchTimer.setTextColor(left < 0 ? ui.p.badgePendingFg : ui.p.fg);
                h.lunchTimer.setText(String.format(Locale.ROOT, "%02d:%02d:%02d", n / 3600, (n / 60) % 60, n % 60));
                h.lunchCaption.setText(left < 0 ? "Intervalo excedido" : "Tempo restante");
                h.lunchProgress.setProgress(JourneyUi.lunchProgress(p, store.lunchDuration(), current.toSecondOfDay()));
                h.lunchProgress.setProgressTintList(ColorStateList.valueOf(left < 0 ? ui.p.badgePendingFg : ui.p.accent));
            }
        }
        if (h.worked != null) {
            boolean today = date.equals(LocalDate.now());
            h.worked.setText(Hours.dayStatus(p, today, store.workday(date), minute));
            if (h.workProgress != null) {
                int progress = JourneyUi.workProgress(p, store.dayTarget(date), today, minute);
                h.workProgress.setProgress(Math.max(0, progress));
                h.workProgressCaption.setText(progress < 0 ? "Sem progresso disponível" : progress + "% da meta");
            }
        }
    }

    static void refreshLeaveDue(UiKit ui, Handles h, Host host) {
        if (h == null || h.leaveDueCard == null) return;
        LocalDate today = LocalDate.now();
        h.lastLeaveUiDay = today;
        List<LocalDate> due = LeavePolicy.due(host.store().pendingLeaveLaunches(), today);
        h.leaveDueCard.removeAllViews();
        h.leaveDueCard.setVisibility(due.isEmpty() ? View.GONE : View.VISIBLE);
        if (due.isEmpty()) return;
        ui.add(h.leaveDueCard, ui.iconLabel("Lançar folga na empresa", R.drawable.ui_bell, ui.p.badgePendingFg, 16));
        ui.gap(h.leaveDueCard, 8);
        ui.add(h.leaveDueCard, ui.label(due.size() + (due.size() == 1 ? " folga pendente" : " folgas pendentes") + ". Registre no sistema oficial e confirme aqui.", 13, ui.p.muted, false));
        DateTimeFormatter brDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"));
        for (int i = 0; i < Math.min(3, due.size()); i++) {
            LocalDate d = due.get(i);
            ui.gap(h.leaveDueCard, 8);
            ui.add(h.leaveDueCard, ui.label(d.format(brDate)
                    + (LeavePolicy.dueDate(d).isBefore(today) ? " · em atraso" : " · lançar hoje"), 14, ui.p.fg, true));
            ui.wide(h.leaveDueCard, "Marcar como lançada", false, () -> host.onConfirmLeaveLaunch(d, true));
        }
        if (due.size() > 3) ui.wide(h.leaveDueCard, "Ver todas as pendências", false, host::onShowLeaveLaunches);
    }
}
