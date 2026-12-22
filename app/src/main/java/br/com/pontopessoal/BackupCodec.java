package br.com.pontopessoal;

import org.json.*;
import java.time.*;
import java.util.*;

/** Versioned, strictly validated local snapshot. No Android preferences or I/O in codec. */
final class BackupCodec {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final String FORMAT = "br.com.pontopessoal.backup";
    private BackupCodec() {}

    static boolean managed(String k) {
        return k.equals("target") || k.equals("lunch_duration") || k.equals("days")
                || k.equals("reminders") || k.equals("holidays_national") || k.equals("holidays_maringa")
                || k.equals("locality") || k.equals("holiday_targets_v1")
                || k.startsWith("schedule_") || k.startsWith("p_") || k.startsWith("target_")
                || k.startsWith("holiday_override_") || k.startsWith("leave_launch_") || k.startsWith("annual_holiday_");
    }

    static String encode(Map<String,?> source) throws JSONException {
        JSONObject values=new JSONObject();
        for (Map.Entry<String,?> e:source.entrySet()) if (managed(e.getKey())) values.put(e.getKey(),e.getValue());
        JSONObject root=new JSONObject();
        root.put("format",FORMAT);
        root.put("schema",1);
        root.put("values",values);
        String json=root.toString(2);
        decode(json); // Never export a file that the same version cannot restore.
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES) throw new IllegalArgumentException("Backup muito grande.");
        return json;
    }

    private static int integer(Object value,int min,int max) {
        if (!(value instanceof Integer || value instanceof Long)) throw new IllegalArgumentException("Valor inteiro inválido.");
        long n=((Number)value).longValue();
        if(n<min || n>max) throw new IllegalArgumentException("Valor fora do limite.");
        return (int)n;
    }

    private static LocalDate date(String text) {
        if (!text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException("Data inválida.");
        return LocalDate.parse(text);
    }

    private static String name(Object value) {
        if (!(value instanceof String)) throw new IllegalArgumentException("Nome inválido.");
        String s=(String)value;
        if(s.trim().isEmpty() || s.length()>100 || s.matches("(?s).*\\p{Cntrl}.*")) throw new IllegalArgumentException("Nome inválido.");
        return s;
    }

    static Map<String,Object> decode(String json) throws JSONException {
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES) throw new IllegalArgumentException("Backup muito grande.");
        JSONTokener tokener=new JSONTokener(json);
        Object parsed=tokener.nextValue();
        if (!(parsed instanceof JSONObject) || tokener.nextClean()!=0) throw new IllegalArgumentException("JSON inválido.");
        JSONObject root=(JSONObject)parsed;
        if(!FORMAT.equals(root.optString("format")) || integer(root.get("schema"),1,1)!=1) throw new IllegalArgumentException("Formato de backup incompatível.");
        JSONObject values=root.getJSONObject("values");
        Map<String,Object> result=new TreeMap<>();
        Map<LocalDate,int[]> punches=new HashMap<>();
        Iterator<String> keys=values.keys();
        while(keys.hasNext()) {
            String k=keys.next();
            Object v=values.get(k);
            if(!managed(k)) throw new IllegalArgumentException("Campo não reconhecido.");
            if(k.equals("target") || k.equals("lunch_duration")) v=integer(v,1,1439);
            else if(k.equals("days")) v=integer(v,0,127);
            else if(k.equals("locality")) v=name(v);
            else if(k.equals("reminders") || k.equals("holidays_national") || k.equals("holidays_maringa") || k.equals("holiday_targets_v1")) {
                if(!(v instanceof Boolean)) throw new IllegalArgumentException("Configuração inválida.");
            } else if(k.matches("schedule_[0-3]")) v=integer(v,0,1439);
            else if(k.matches("p_[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-3]")) {
                LocalDate d=date(k.substring(2,12));
                int[] p=punches.computeIfAbsent(d,ignored->new int[]{-1,-1,-1,-1});
                int slot=k.charAt(13)-'0';
                v=integer(v,0,1439);p[slot]=(Integer)v;
            } else if(k.startsWith("target_")) {
                date(k.substring(7));v=integer(v,0,1439);
            } else if(k.startsWith("holiday_override_")) {
                date(k.substring(17));v=integer(v,0,2);
            } else if(k.startsWith("leave_launch_")) {
                date(k.substring(13));if(!(v instanceof Boolean)) throw new IllegalArgumentException("Folga inválida.");
            } else if(k.startsWith("annual_holiday_")) {
                String day=k.substring(15);
                if(!day.matches("[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException("Feriado inválido.");
                MonthDay.parse("--"+day);v=name(v);
            } else throw new IllegalArgumentException("Campo inválido.");
            result.put(k,v);
        }
        if(!Boolean.TRUE.equals(result.get("holiday_targets_v1")) || !result.containsKey("locality")) throw new IllegalArgumentException("Backup incompleto.");
        for(Map.Entry<LocalDate,int[]> e:punches.entrySet()) {
            if(!Hours.valid(e.getValue()) || !result.containsKey("target_"+e.getKey())) throw new IllegalArgumentException("Batidas ou meta inválidas.");
        }
        for(String k:result.keySet()) {
            if(k.startsWith("target_") && !punches.containsKey(date(k.substring(7)))) throw new IllegalArgumentException("Meta sem registro.");
            if(k.startsWith("leave_launch_") && !Integer.valueOf(HolidayCalendar.OFF).equals(result.get("holiday_override_"+k.substring(13)))) throw new IllegalArgumentException("Lançamento sem folga.");
        }
        return result;
    }

    static int recordedDays(Map<String,Object> snapshot) {
        return (int)snapshot.keySet().stream().filter(k->k.startsWith("target_")).count();
    }
}
