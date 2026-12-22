package br.com.pontopessoal;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/** Offline calendar based on the legal references in docs/holidays.md (reviewed 2026-12-22). */
final class HolidayCalendar {
    static final int AUTO = 0, OFF = 1, WORK = 2;
    static final String MARINGA = "Maringá — PR";
    private HolidayCalendar() {}

    // Gregorian computus (Meeus/Jones/Butcher).
    static LocalDate easter(int year) {
        int a=year%19, b=year/100, c=year%100, d=b/4, e=b%4;
        int f=(b+8)/25, g=(b-f+1)/3, h=(19*a+b-d-g+15)%30;
        int i=c/4, k=c%4, l=(32+2*e+2*i-h-k)%7, m=(a+11*h+22*l)/451;
        int n=h+l-7*m+114;
        return LocalDate.of(year,n/31,n%31+1);
    }

    static Map<LocalDate,String> holidays(int year, boolean national, boolean maringa) {
        Map<LocalDate,String> map=new TreeMap<>();
        if (national) {
            map.put(LocalDate.of(year,1,1),"Confraternização Universal");
            map.put(LocalDate.of(year,4,21),"Tiradentes");
            map.put(LocalDate.of(year,5,1),"Dia do Trabalhador");
            map.put(LocalDate.of(year,9,7),"Independência do Brasil");
            map.put(LocalDate.of(year,10,12),"Nossa Senhora Aparecida");
            map.put(LocalDate.of(year,11,2),"Finados");
            map.put(LocalDate.of(year,11,15),"Proclamação da República");
            if (year>=2024) map.put(LocalDate.of(year,11,20),"Consciência Negra");
            map.put(LocalDate.of(year,12,25),"Natal");
        }
        // Good Friday is a religious holiday in the federal annual calendar and local law.
        if (national || maringa) map.put(easter(year).minusDays(2),"Paixão de Cristo");
        if (maringa) {
            // TJPR 0049703-68.2026.8.16.0000: keep the historical date, not a movable Monday.
            map.put(LocalDate.of(year,5,10),"Aniversário de Maringá");
            map.put(easter(year).plusDays(60),"Corpus Christi");
            map.put(LocalDate.of(year,8,15),"Nossa Senhora da Glória");
        }
        return map;
    }

    static Map<LocalDate,String> optional(int year, boolean maringa) {
        Map<LocalDate,String> map=new TreeMap<>();
        LocalDate easter=easter(year);
        map.put(easter.minusDays(48),"Carnaval (segunda)");
        map.put(easter.minusDays(47),"Carnaval (terça)");
        map.put(easter.minusDays(46),"Quarta-feira de Cinzas");
        if (!maringa) map.put(easter.plusDays(60),"Corpus Christi (verificar localidade)");
        map.put(LocalDate.of(year,12,19),"Emancipação Política do Paraná");
        map.put(LocalDate.of(year,12,24),"Véspera de Natal");
        map.put(LocalDate.of(year,12,31),"Véspera de Ano Novo");
        return map;
    }

    static Map<LocalDate,String> withAnnual(int year,boolean national,boolean maringa,Map<java.time.MonthDay,String> annual) {
        Map<LocalDate,String> map=holidays(year,national,maringa);
        for (Map.Entry<java.time.MonthDay,String> entry:annual.entrySet()) {
            if (entry.getKey().isValidYear(year)) map.put(entry.getKey().atYear(year),entry.getValue());
        }
        return map;
    }

    static boolean workday(LocalDate d, int days, boolean national, boolean maringa, int override) {
        return workday(d,days,holidays(d.getYear(),national,maringa),override);
    }

    static boolean workday(LocalDate d,int days,Map<LocalDate,String> holidays,int override) {
        if (override==OFF) return false;
        if (override==WORK) return true;
        return Hours.isWorkday(days,d.getDayOfWeek().getValue()) && !holidays.containsKey(d);
    }

    static int target(int defaultTarget, Integer frozenTarget, boolean plannedWorkday) {
        return frozenTarget!=null ? frozenTarget : plannedWorkday ? defaultTarget : 0;
    }
}
