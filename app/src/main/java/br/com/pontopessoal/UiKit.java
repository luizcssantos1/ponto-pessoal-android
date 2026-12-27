package br.com.pontopessoal;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.time.LocalDate;

/** Fábrica de componentes nativos seguindo a identidade LCS Cloud (Claro Papel / Escuro Petróleo). */
final class UiKit {
    final Activity activity;
    final AppPalette p;

    UiKit(Activity activity, AppPalette palette) {
        this.activity = activity;
        this.p = palette;
    }

    int dp(float n) {
        return Math.round(n * activity.getResources().getDisplayMetrics().density);
    }

    int dim(int id) {
        return activity.getResources().getDimensionPixelSize(id);
    }

    GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    GradientDrawable bordered(int color, int radiusPx, int borderColor, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        if (strokeWidth > 0) d.setStroke(strokeWidth, borderColor);
        return d;
    }

    /**
     * Botão primário usa o verde-lima signature da LCS Cloud (#D4EB73 + texto #132D3B).
     * Botão secundário usa estilo outline nítido com borda 1dp (hierarquia editorial).
     */
    Drawable controlBackground(boolean primary, boolean selected) {
        int radius = dim(R.dimen.lcs_radius_control);
        int fill = primary ? p.ctaFill : selected ? p.accentSubtle : Color.TRANSPARENT;
        int border = primary ? p.ctaBorder : selected ? p.accent : p.controlBorder;
        int pressedFill = primary ? p.ctaHover : p.hover;
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, bordered(p.surfaceAlt, radius, p.subtle, dp(1)));
        states.addState(new int[]{android.R.attr.state_focused}, bordered(fill, radius, p.focusBorder, dp(2)));
        states.addState(new int[]{android.R.attr.state_pressed}, bordered(pressedFill, radius, border, dp(1)));
        states.addState(new int[]{}, bordered(fill, radius, border, dp(1)));
        return new RippleDrawable(ColorStateList.valueOf(p.accentSubtle), states, bordered(p.fg, radius, 0, 0));
    }

    Drawable quietBackground(boolean selected) {
        int radius = dim(R.dimen.lcs_radius_control);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, bordered(selected ? p.accentSubtle : p.surfaceAlt, radius, p.focusBorder, dp(2)));
        states.addState(new int[]{android.R.attr.state_pressed}, bordered(p.hover, radius, p.subtle, 0));
        states.addState(new int[]{}, bordered(selected ? p.accentSubtle : Color.TRANSPARENT, radius, p.subtle, 0));
        return new RippleDrawable(ColorStateList.valueOf(p.accentSubtle), states, shape(p.fg, 8));
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    TextView label(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    TextView kicker(String s) {
        TextView t = label(s.toUpperCase(java.util.Locale.forLanguageTag("pt-BR")), 11, p.accent, true);
        t.setLetterSpacing(0.10f);
        return t;
    }

    TextView metric(String s, int sizeSp, int color) {
        TextView t = label(s, sizeSp, color, true);
        t.setTypeface(Typeface.MONOSPACE);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    void add(LinearLayout parent, View v) {
        parent.addView(v, new LinearLayout.LayoutParams(-1, -2));
    }

    void gap(LinearLayout parent, int dpValue) {
        View v = new View(activity);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(dpValue)));
    }

    void divider(LinearLayout parent) {
        View line = new View(activity);
        line.setBackgroundColor(p.subtle);
        parent.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    void weighted(LinearLayout parent, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(v, lp);
    }

    LinearLayout cardSurface() {
        LinearLayout l = vertical();
        l.setBackground(bordered(p.panel, dim(R.dimen.lcs_radius_card), p.subtle, dp(1)));
        int padding = dim(R.dimen.lcs_card_padding);
        l.setPadding(padding, padding, padding, padding);
        return l;
    }

    LinearLayout card(LinearLayout body) {
        LinearLayout l = cardSurface();
        add(body, l);
        gap(body, 12);
        return l;
    }

    Drawable icon(int id, int color, int sizeDp) {
        Drawable d = activity.getDrawable(id).mutate();
        d.setTint(color);
        d.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return d;
    }

    TextView iconLabel(String text, int resource, int color, int sizeSp) {
        TextView view = label(text, sizeSp, color, true);
        view.setCompoundDrawablesRelative(icon(resource, color, 18), null, null, null);
        view.setCompoundDrawablePadding(dp(8));
        return view;
    }

    Button button(String s, boolean primary, Runnable action) {
        Button b = new Button(activity);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{p.muted, primary ? p.onCta : p.fg}));
        b.setTextSize(14);
        b.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setBackground(controlBackground(primary, false));
        int touch = dim(R.dimen.lcs_touch_target);
        b.setMinHeight(touch);
        b.setMinimumHeight(touch);
        b.setMinWidth(touch);
        b.setMinimumWidth(touch);
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    Button selectionButton(String title, boolean selected, Runnable action) {
        Button b = button(title, false, action);
        b.setBackground(controlBackground(false, selected));
        b.setTextColor(selected ? p.accent : p.fg);
        b.setSelected(selected);
        return b;
    }

    Button quietButton(String text, int resource, String description, boolean selected, Runnable action) {
        Button b = button(text, false, action);
        b.setBackground(quietBackground(selected));
        b.setTextColor(selected ? p.accent : p.fg);
        if (resource != 0) b.setCompoundDrawablesRelative(icon(resource, selected ? p.accent : p.muted, 20), null, null, null);
        b.setCompoundDrawablePadding(dp(4));
        b.setContentDescription(description);
        b.setSelected(selected);
        return b;
    }

    Button iconButton(int resource, String description, Runnable action) {
        Button b = quietButton("", 0, description, false, action);
        b.setCompoundDrawablesRelative(null, icon(resource, p.muted, 20), null, null);
        b.setPadding(dp(8), dp(12), dp(8), dp(8));
        return b;
    }

    Button navButton(String title, int resource, boolean selected, Runnable action) {
        Button b = quietButton(title, 0, title, selected, action);
        b.setCompoundDrawablesRelative(null, icon(resource, selected ? p.accent : p.muted, 22), null, null);
        b.setTextSize(12);
        b.setPadding(dp(4), dp(8), dp(4), dp(8));
        b.setMinimumHeight(dp(64));
        return b;
    }

    void setButtonEnabled(Button b, boolean enabled) {
        b.setEnabled(enabled);
        b.setClickable(enabled);
        b.setAlpha(enabled ? 1f : 0.45f);
    }

    Button wide(LinearLayout parent, String s, boolean primary, Runnable action) {
        Button b = button(s, primary, action);
        add(parent, b);
        gap(parent, 8);
        return b;
    }

    ProgressBar progressBar(LinearLayout parent, String description) {
        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setProgressTintList(ColorStateList.valueOf(p.accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(p.subtle));
        bar.setContentDescription(description);
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dim(R.dimen.lcs_space_2)));
        return bar;
    }

    void bento(LinearLayout body, LinearLayout first, LinearLayout second) {
        Configuration config = activity.getResources().getConfiguration();
        if (config.screenWidthDp >= 360 && config.fontScale <= 1.15f) {
            LinearLayout row = horizontal();
            row.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -1, 1);
            a.setMarginEnd(dim(R.dimen.lcs_grid_gap));
            row.addView(first, a);
            row.addView(second, new LinearLayout.LayoutParams(0, -1, 1));
            add(body, row);
        } else {
            add(body, first);
            gap(body, 8);
            add(body, second);
        }
        gap(body, 12);
    }

    TextView badge(String text, int color, int background) {
        TextView v = label(text, 12, color, true);
        v.setPadding(dp(10), dp(4), dp(10), dp(4));
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(background, 999));
        return v;
    }

    LinearLayout.LayoutParams centeredWrap() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    void timeline(LinearLayout parent, int[] punches) {
        String[] shortNames = {"Entrada", "Almoço", "Retorno", "Saída"};
        LinearLayout row = horizontal();
        row.setGravity(Gravity.TOP);
        int next = JourneyUi.nextSlot(punches);
        FrameLayout frame = new FrameLayout(activity);
        View connectors = new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 3; i++) {
                    paint.setColor(punches[i] >= 0 && punches[i + 1] >= 0 ? p.success : p.subtle);
                    canvas.drawLine(getWidth() * (i + 0.5f) / 4f, dp(14), getWidth() * (i + 1.5f) / 4f, dp(14), paint);
                }
            }
        };
        connectors.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(connectors, new FrameLayout.LayoutParams(-1, dp(28)));
        for (int i = 0; i < 4; i++) {
            LinearLayout step = vertical();
            step.setGravity(Gravity.CENTER);
            boolean done = punches[i] >= 0;
            int color = done ? p.success : i == next ? p.accent : p.muted;
            TextView marker = badge(done ? "✓" : String.valueOf(i + 1), color, done ? p.badgeActiveBg : p.surfaceAlt);
            marker.setPadding(dp(4), 0, dp(4), 0);
            marker.setMinWidth(dp(28));
            marker.setMinHeight(dp(28));
            step.addView(marker, new LinearLayout.LayoutParams(-2, -2));
            gap(step, 4);
            TextView name = label(shortNames[i], 12, p.muted, false);
            name.setGravity(Gravity.CENTER);
            add(step, name);
            TextView value = metric(Hours.clock(punches[i]), 12, done ? p.fg : p.muted);
            value.setGravity(Gravity.CENTER);
            add(step, value);
            step.setContentDescription(Hours.LABELS[i] + ": " + (done ? Hours.clock(punches[i]) : i == next ? "próximo registro" : "pendente"));
            step.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(step, new LinearLayout.LayoutParams(0, -2, 1));
        }
        frame.addView(row, new FrameLayout.LayoutParams(-1, -2));
        add(parent, frame);
    }

    void category(LinearLayout parent, String title, String description, int resource, Runnable onClick) {
        LinearLayout row = horizontal();
        row.setBackground(quietBackground(false));
        row.setPadding(dp(8), dp(12), dp(8), dp(12));
        row.setMinimumHeight(dp(64));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(title + ". " + description);
        row.setOnClickListener(v -> onClick.run());
        ImageView glyph = new ImageView(activity);
        glyph.setImageDrawable(icon(resource, p.accent, 22));
        glyph.setScaleType(ImageView.ScaleType.CENTER);
        glyph.setBackground(shape(p.surfaceAlt, 8));
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(glyph, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout text = vertical();
        text.setPadding(dp(12), 0, dp(8), 0);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        add(text, label(title, 16, p.fg, true));
        add(text, label(description, 12, p.muted, false));
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView chevron = new ImageView(activity);
        chevron.setImageDrawable(icon(R.drawable.ui_right, p.muted, 20));
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(20), dp(20)));
        add(parent, row);
        divider(parent);
    }

    TextView permissionRow(LinearLayout parent, String title, Runnable onClick) {
        LinearLayout row = horizontal();
        row.setBackground(controlBackground(false, false));
        row.setMinimumHeight(dim(R.dimen.lcs_touch_target));
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        TextView titleView = label(title, 14, p.fg, false);
        row.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));

        TextView badge = label("", 12, p.fg, true);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        row.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        add(parent, row);
        gap(parent, 8);
        return badge;
    }

    void updateStatusBadge(TextView badge, boolean active) {
        if (badge == null) return;
        badge.setText(active ? "Ativo" : "Pendente");
        badge.setTextColor(active ? p.success : p.badgePendingFg);
        badge.setBackground(shape(active ? p.badgeActiveBg : p.badgePendingBg, 999));
    }

    AlertDialog.Builder alert() {
        return new AlertDialog.Builder(activity, p.dialogTheme);
    }

    void styleDialogButtons(AlertDialog dialog, boolean neutralDanger) {
        Button pos = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (pos != null) {
            pos.setAllCaps(false);
            pos.setTextColor(p.accent);
        }
        Button neg = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (neg != null) {
            neg.setAllCaps(false);
            neg.setTextColor(p.muted);
        }
        Button neu = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
        if (neu != null) {
            neu.setAllCaps(false);
            neu.setTextColor(neutralDanger ? p.danger : p.muted);
        }
    }

    void showTimePicker(String title, int initialMinutes, boolean allowDelete,
                        TimePickerDialog.OnTimeSetListener listener, Runnable onDelete) {
        TimePickerDialog dialog = new TimePickerDialog(
                activity, p.dialogTheme, listener,
                initialMinutes / 60, initialMinutes % 60, true);
        dialog.setTitle(title);
        dialog.setButton(DialogInterface.BUTTON_POSITIVE, activity.getString(R.string.action_save), dialog);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE, activity.getString(R.string.action_cancel), dialog);
        if (allowDelete && onDelete != null) {
            dialog.setButton(DialogInterface.BUTTON_NEUTRAL, activity.getString(R.string.action_delete), (d, w) -> onDelete.run());
        }
        dialog.show();
        styleDialogButtons(dialog, allowDelete);
    }

    void showDatePicker(LocalDate initial, boolean capToday, DatePickerDialog.OnDateSetListener listener) {
        DatePickerDialog dialog = new DatePickerDialog(
                activity, p.dialogTheme, listener,
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.setButton(DialogInterface.BUTTON_POSITIVE, "Selecionar", dialog);
        dialog.setButton(DialogInterface.BUTTON_NEGATIVE, activity.getString(R.string.action_cancel), dialog);
        if (capToday) dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
        styleDialogButtons(dialog, false);
    }
}
