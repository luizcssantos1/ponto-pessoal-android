package br.com.pontopessoal;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** Serialização do backup completo (registros e ajustes) em JSON. */
final class Backup {
    static final String APP = "ponto-pessoal";
    static final int VERSION = 1;
    static final int MAX_BYTES = 5 * 1024 * 1024;

    private static final Pattern PUNCH = Pattern.compile("p_\\d{4}-\\d{2}-\\d{2}_[0-3]");
    private static final Pattern TARGET = Pattern.compile("target_\\d{4}-\\d{2}-\\d{2}");

    private Backup() {}

    static String toJson(Map<String, ?> all, String exportedAt) {
        try {
            JSONObject ints = new JSONObject(), bools = new JSONObject(), strings = new JSONObject();
            JSONObject longs = new JSONObject(), floats = new JSONObject();
            for (Map.Entry<String, ?> e : new TreeMap<>(all).entrySet()) {
                Object v = e.getValue();
                if (v instanceof Integer) ints.put(e.getKey(), v);
                else if (v instanceof Boolean) bools.put(e.getKey(), v);
                else if (v instanceof String) strings.put(e.getKey(), v);
                else if (v instanceof Long) longs.put(e.getKey(), v);
                else if (v instanceof Float) floats.put(e.getKey(), ((Float) v).doubleValue());
            }
            JSONObject data = new JSONObject();
            data.put("int", ints);
            data.put("bool", bools);
            data.put("string", strings);
            data.put("long", longs);
            data.put("float", floats);
            JSONObject root = new JSONObject();
            root.put("app", APP);
            root.put("version", VERSION);
            root.put("exportedAt", exportedAt);
            root.put("data", data);
            return root.toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Lê e valida um backup. Lança IllegalArgumentException com mensagem amigável se inválido. */
    static Map<String, Object> fromJson(String json) {
        if (json == null) throw new IllegalArgumentException("Arquivo vazio.");
        String s = json.startsWith("\uFEFF") ? json.substring(1) : json;
        JSONObject root;
        try {
            root = new JSONObject(s);
        } catch (JSONException e) {
            throw new IllegalArgumentException("O arquivo não é um backup JSON válido.");
        }
        if (!APP.equals(root.optString("app"))) {
            throw new IllegalArgumentException("O arquivo não é um backup do Ponto Pessoal.");
        }
        int version = root.optInt("version", -1);
        if (version < 1 || version > VERSION) {
            throw new IllegalArgumentException("Versão de backup não suportada.");
        }
        JSONObject data = root.optJSONObject("data");
        if (data == null) throw new IllegalArgumentException("Backup sem dados.");

        Map<String, Object> out = new LinkedHashMap<>();
        readSection(data, "int", out, Integer.class);
        readSection(data, "bool", out, Boolean.class);
        readSection(data, "string", out, String.class);
        readSection(data, "long", out, Long.class);
        readSection(data, "float", out, Float.class);

        for (Map.Entry<String, Object> e : out.entrySet()) validate(e.getKey(), e.getValue());
        return out;
    }

    private static void readSection(JSONObject data, String name, Map<String, Object> out, Class<?> type) {
        JSONObject section = data.optJSONObject(name);
        if (section == null) return;
        Iterator<String> keys = section.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            Object v = section.opt(k);
            Object converted;
            if (type == Boolean.class) {
                if (!(v instanceof Boolean)) throw invalid(k);
                converted = v;
            } else if (type == String.class) {
                if (!(v instanceof String)) throw invalid(k);
                converted = v;
            } else {
                if (!(v instanceof Number)) throw invalid(k);
                Number n = (Number) v;
                if (type == Integer.class) {
                    if (n.doubleValue() != Math.rint(n.doubleValue())
                            || n.longValue() < Integer.MIN_VALUE || n.longValue() > Integer.MAX_VALUE) throw invalid(k);
                    converted = n.intValue();
                } else if (type == Long.class) {
                    converted = n.longValue();
                } else {
                    converted = n.floatValue();
                }
            }
            if (out.containsKey(k)) throw new IllegalArgumentException("Chave duplicada no backup: " + k);
            out.put(k, converted);
        }
    }

    private static void validate(String key, Object value) {
        if (key.startsWith("p_")) {
            if (!PUNCH.matcher(key).matches() || !(value instanceof Integer)) throw invalid(key);
            int v = (Integer) value;
            if (v < 0 || v >= 1440) throw invalid(key);
        } else if (key.startsWith("target_")) {
            if (!TARGET.matcher(key).matches() || !(value instanceof Integer)) throw invalid(key);
            int v = (Integer) value;
            if (v < 0 || v >= 1440) throw invalid(key);
        } else if (key.startsWith("atypical_")) {
            if (!(value instanceof String) || !Hours.isAtypical((String) value)) throw invalid(key);
        }
    }

    private static IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException("Valor inválido no backup: " + key);
    }

    /** Quantidade de datas distintas com registros ou marcações no backup. */
    static int dayCount(Map<String, Object> data) {
        java.util.Set<String> days = new java.util.HashSet<>();
        for (String k : data.keySet()) {
            if (k.startsWith("p_") && k.length() >= 12) days.add(k.substring(2, 12));
            else if (k.startsWith("atypical_") && k.length() >= 19) days.add(k.substring(9, 19));
        }
        return days.size();
    }
}
