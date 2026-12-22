package br.com.pontopessoal;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.LocalTime;

/** Widget da tela inicial exibindo o próximo horário previsto (retorno do almoço ou saída). */
public class PontoWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
    }

    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PontoWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews views = buildViews(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    private static RemoteViews buildViews(Context context) {
        Store store = new Store(context);
        LocalDate today = LocalDate.now();
        int[] p = store.read(today);
        boolean workday = store.workday(today);
        String atypical = store.atypical(today);
        int target = store.dayTarget(today);
        int worked = Hours.worked(p);
        LocalTime nowTime = LocalTime.now();
        int nowMin = nowTime.getHour() * 60 + nowTime.getMinute();

        Hours.Next next = Hours.nextEvent(p, workday, atypical, store.lunchDuration(), target, store.schedule(0));

        String workedText;
        if (worked >= 0) {
            workedText = Hours.duration(worked) + " (" + Hours.balance(store.dayBalance(today)) + ")";
        } else if (Hours.hasAny(p)) {
            workedText = Hours.duration(Hours.partial(p, nowMin));
        } else {
            workedText = target > 0 ? "Meta " + Hours.duration(target) : "Sem meta";
        }

        String valueText;
        if (next.at >= 0) {
            valueText = Hours.clock(next.at);
        } else if (worked >= 0) {
            valueText = Hours.duration(worked);
        } else if (Hours.hasAny(p)) {
            valueText = Hours.duration(Hours.partial(p, nowMin));
        } else {
            valueText = "--:--";
        }

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_ponto);
        views.setTextViewText(R.id.widget_title, "Ponto Pessoal");
        views.setTextViewText(R.id.widget_worked, workedText);
        views.setTextViewText(R.id.widget_label, next.label);
        views.setTextViewText(R.id.widget_value, valueText);

        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(context, 400, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, tap);
        return views;
    }
}
