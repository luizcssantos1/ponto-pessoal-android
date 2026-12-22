package br.com.pontopessoal;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Atalho configurável para o app ou site oficial de ponto da empresa. */
final class OfficialShortcut {
    static final String TYPE_APP = "app";
    static final String TYPE_URL = "url";

    private OfficialShortcut() {}

    static boolean configured(Store s) {
        String type = s.prefs.getString("official_type", null);
        String target = s.prefs.getString("official_target", null);
        return (TYPE_APP.equals(type) || TYPE_URL.equals(type)) && target != null && !target.isEmpty();
    }

    static String label(Store s) {
        if (!configured(s)) return "Não configurado";
        String label = s.prefs.getString("official_label", null);
        return label != null && !label.isEmpty() ? label : s.prefs.getString("official_target", "");
    }

    static boolean autoOpen(Store s) {
        return configured(s) && s.prefs.getBoolean("official_auto_open", false);
    }

    static boolean tracking(Store s) {
        return s.prefs.getBoolean("official_tracking", true);
    }

    static void setApp(Store s, String packageName, String label) {
        s.prefs.edit().putString("official_type", TYPE_APP).putString("official_target", packageName)
                .putString("official_label", label).apply();
    }

    static void setUrl(Store s, String url) {
        Uri uri = Uri.parse(url);
        String host = uri.getHost();
        s.prefs.edit().putString("official_type", TYPE_URL).putString("official_target", url)
                .putString("official_label", host != null ? host : url).apply();
    }

    static void clear(Store s) {
        s.prefs.edit().remove("official_type").remove("official_target").remove("official_label")
                .remove("official_auto_open").apply();
    }

    static Intent intent(Context c, Store s) {
        if (!configured(s)) return null;
        String type = s.prefs.getString("official_type", null);
        String target = s.prefs.getString("official_target", null);
        Intent i = null;
        if (TYPE_APP.equals(type)) {
            i = c.getPackageManager().getLaunchIntentForPackage(target);
        } else if (TYPE_URL.equals(type) && Hours.normalizeUrl(target) != null) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse(target));
        }
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    static boolean open(Context c, Store s) {
        Intent i = intent(c, s);
        if (i == null) return false;
        try {
            c.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
