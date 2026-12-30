package br.com.pontopessoal;

import android.content.Context;
import android.content.res.Configuration;

/** Tokens resolvidos da identidade LCS Cloud (Claro Papel ou Escuro Petróleo). */
final class AppPalette {
    final boolean dark;
    final int activityTheme;
    final int dialogTheme;

    final int bg, panel, surfaceAlt, hover;
    final int fg, muted, subtle, controlBorder, focusBorder;
    final int accent, accentSubtle;
    final int ctaFill, ctaHover, ctaBorder, onCta;
    final int success, badgeActiveBg;
    final int badgePendingFg, badgePendingBg;
    final int danger, dangerBg;

    private AppPalette(Context c, boolean dark) {
        this.dark = dark;
        this.activityTheme = dark ? R.style.AppThemeDark : R.style.AppThemeLight;
        this.dialogTheme = dark ? R.style.AppDialogThemeDark : R.style.AppDialogThemeLight;

        bg = c.getColor(dark ? R.color.lcs_dark_bg : R.color.lcs_light_bg);
        panel = c.getColor(dark ? R.color.lcs_dark_surface : R.color.lcs_light_surface);
        surfaceAlt = c.getColor(dark ? R.color.lcs_dark_elevated : R.color.lcs_light_elevated);
        hover = c.getColor(dark ? R.color.lcs_dark_hover : R.color.lcs_light_hover);
        fg = c.getColor(dark ? R.color.lcs_dark_text_primary : R.color.lcs_light_text_primary);
        muted = c.getColor(dark ? R.color.lcs_dark_text_secondary : R.color.lcs_light_text_secondary);
        subtle = c.getColor(dark ? R.color.lcs_dark_border_subtle : R.color.lcs_light_border_subtle);
        controlBorder = c.getColor(dark ? R.color.lcs_dark_border_control : R.color.lcs_light_border_control);
        focusBorder = c.getColor(dark ? R.color.lcs_dark_focus : R.color.lcs_light_focus);
        accent = c.getColor(dark ? R.color.lcs_dark_accent_text : R.color.lcs_light_accent_text);
        accentSubtle = c.getColor(dark ? R.color.lcs_dark_accent_subtle : R.color.lcs_light_accent_subtle);
        ctaFill = c.getColor(dark ? R.color.lcs_dark_cta_fill : R.color.lcs_light_cta_fill);
        ctaHover = c.getColor(dark ? R.color.lcs_dark_cta_hover : R.color.lcs_light_cta_hover);
        ctaBorder = c.getColor(dark ? R.color.lcs_dark_cta_border : R.color.lcs_light_cta_border);
        onCta = c.getColor(dark ? R.color.lcs_dark_text_on_cta : R.color.lcs_light_text_on_cta);
        success = c.getColor(dark ? R.color.lcs_dark_status_success : R.color.lcs_light_status_success);
        badgeActiveBg = c.getColor(dark ? R.color.lcs_dark_status_success_bg : R.color.lcs_light_status_success_bg);
        badgePendingFg = c.getColor(dark ? R.color.lcs_dark_status_warning : R.color.lcs_light_status_warning);
        badgePendingBg = c.getColor(dark ? R.color.lcs_dark_status_warning_bg : R.color.lcs_light_status_warning_bg);
        danger = c.getColor(dark ? R.color.lcs_dark_status_danger : R.color.lcs_light_status_danger);
        dangerBg = c.getColor(dark ? R.color.lcs_dark_status_danger_bg : R.color.lcs_light_status_danger_bg);
    }

    static boolean isSystemDark(Context c) {
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    static boolean resolveDark(Context c, String themeMode) {
        return ThemeMode.resolveDark(themeMode, isSystemDark(c));
    }

    static AppPalette of(Context c, String themeMode) {
        return new AppPalette(c, resolveDark(c, themeMode));
    }

    int balanceColor(int minutes) {
        return minutes < 0 ? danger : minutes > 0 ? success : fg;
    }
}
