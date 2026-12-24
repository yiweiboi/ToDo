package com.yiweiboi.todo;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class MonthCalendar {
    private static final YearMonth FIRST_MONTH = YearMonth.of(1, 1);
    private static final YearMonth LAST_MONTH = YearMonth.of(9999, 12);

    private final Context context;
    private final DateTimeFormatter monthFormat;
    private final DateTimeFormatter dateFormat;
    private final Locale locale;
    private final Supplier<LocalDate> earliestDate;
    private final boolean stopAtToday;
    private final LocalDate initialDate;
    private LocalDate today;
    private YearMonth month;
    private AlertDialog dialog;
    private Consumer<LocalDate> onDateSelected;
    private Button previous;
    private Button next;
    private TextView heading;
    private LinearLayout days;
    private ScrollView dayScroll;
    private Button selectedButton;

    MonthCalendar(Context context, LocalDate initial, LocalDate today) {
        this(context, initial, today, null, () -> null, false);
    }

    MonthCalendar(Context context, LocalDate initial, LocalDate today, Bundle position,
                  Supplier<LocalDate> earliestDate, boolean stopAtToday) {
        this.context = context;
        this.today = today;
        this.earliestDate = earliestDate;
        this.stopAtToday = stopAtToday;
        initialDate = initial;
        month = position == null ? YearMonth.from(initial) : YearMonth.parse(position.getString("month"));
        locale = context.getResources().getConfiguration().getLocales().get(0);
        monthFormat = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale);
        dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale);
    }

    Bundle savePosition() {
        Bundle position = new Bundle();
        position.putString("month", month.toString());
        return position;
    }

    void show(int title, Consumer<LocalDate> onDateSelected, Runnable onDismissed) {
        show(title, onDateSelected, onDismissed, null);
    }

    void show(int title, Consumer<LocalDate> onDateSelected, Runnable onDismissed, Runnable onCleared) {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        int inset = dp(12);
        content.setPadding(inset, 0, inset, inset);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        previous = monthButton("‹", R.string.previous_month, -1);
        next = monthButton("›", R.string.next_month, 1);
        heading = new TextView(context);
        heading.setGravity(Gravity.CENTER);
        heading.setTextSize(18);
        ViewCompat.setAccessibilityHeading(heading, true);
        heading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(previous, dp(48), dp(48));
        header.addView(heading, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        header.addView(next, dp(48), dp(48));
        content.addView(header);

        LinearLayout weekdays = new LinearLayout(context);
        for (DayOfWeek weekday : DayOfWeek.values()) {
            TextView label = new TextView(context);
            label.setText(weekday.getDisplayName(TextStyle.SHORT, locale));
            label.setGravity(Gravity.CENTER);
            weekdays.addView(label, new LinearLayout.LayoutParams(0, dp(28), 1));
        }
        content.addView(weekdays);

        days = new LinearLayout(context);
        days.setOrientation(LinearLayout.VERTICAL);
        dayScroll = new ScrollView(context);
        dayScroll.addView(days);
        content.addView(dayScroll, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);

        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(content);
        if (onCleared != null) {
            builder.setNeutralButton(R.string.clear_date, (ignored, which) -> onCleared.run());
        }
        dialog = builder.create();
        Window window = dialog.getWindow();
        // Apply sheet attributes after the floating window installs its theme defaults.
        window.getDecorView();
        Palette.placeSheet(dialog);
        window.setWindowAnimations(
                ValueAnimator.areAnimatorsEnabled() ? R.style.MonthPickerAnimation : 0);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(ignored -> onDismissed.run());
        this.onDateSelected = onDateSelected;
        showMonth();
        dialog.show();
    }

    void dismiss() {
        dialog.setOnDismissListener(null);
        dialog.dismiss();
    }

    void updateToday(LocalDate newToday) {
        if (today.equals(newToday)) {
            return;
        }
        today = newToday;
        showMonth();
    }

    private Button monthButton(String label, int description, int increment) {
        Button button = new Button(context, null, android.R.attr.borderlessButtonStyle);
        button.setText(label);
        button.setTextSize(24);
        button.setContentDescription(context.getString(description));
        button.setPadding(0, 0, 0, 0);
        button.setOnClickListener(view -> {
            month = month.plusMonths(increment);
            showMonth();
        });
        return button;
    }

    private void showMonth() {
        heading.setText(monthFormat.format(month));
        previous.setEnabled(month.isAfter(FIRST_MONTH));
        next.setEnabled(month.isBefore(LAST_MONTH));

        days.removeAllViews();
        selectedButton = null;
        LocalDate first = month.atDay(1);
        int leadingBlanks = first.getDayOfWeek().getValue() - 1;
        int monthLength = month.lengthOfMonth();
        int end = leadingBlanks + monthLength;
        LocalDate earliest = earliestDate.get();
        for (int rowStart = 0; rowStart < end; rowStart += 7) {
            LinearLayout row = new LinearLayout(context);
            for (int column = 0; column < 7; column++) {
                int dayOfMonth = rowStart + column - leadingBlanks + 1;
                View cell = dayOfMonth >= 1 && dayOfMonth <= monthLength
                        ? dateButton(month.atDay(dayOfMonth), earliest) : new View(context);
                row.addView(cell, new LinearLayout.LayoutParams(0, dp(48), 1));
            }
            days.addView(row);
        }
        dayScroll.scrollTo(0, 0);
        if (selectedButton != null) {
            Button visibleSelection = selectedButton;
            visibleSelection.post(() -> visibleSelection.requestRectangleOnScreen(
                    new Rect(0, 0, visibleSelection.getWidth(),
                            visibleSelection.getHeight()), true));
        }
    }

    private Button dateButton(LocalDate date, LocalDate earliest) {
        Button button = new Button(context, null, android.R.attr.borderlessButtonStyle);
        button.setText(String.format(locale, "%d", date.getDayOfMonth()));
        button.setPadding(0, 0, 0, 0);
        button.setTag(date);
        setDateLabel(button, date, date.equals(today));
        boolean available = isSelectable(date, earliest);
        button.setEnabled(available);
        button.setAlpha(available ? 1f : 0.38f);
        boolean isSelected = available && date.equals(initialDate);
        styleDate(button, isSelected);
        if (isSelected) {
            selectedButton = button;
        }
        button.setOnClickListener(view -> {
            onDateSelected.accept(date);
            dialog.dismiss();
        });
        return button;
    }

    private boolean isSelectable(LocalDate date, LocalDate earliest) {
        return (earliest == null || !date.isBefore(earliest))
                && (!stopAtToday || !date.isAfter(today));
    }

    private void setDateLabel(Button button, LocalDate date, boolean isToday) {
        String description = dateFormat.format(date);
        int paintFlags = button.getPaintFlags();
        button.setContentDescription(isToday ? context.getString(R.string.calendar_today, description)
                : description);
        button.setPaintFlags(isToday ? paintFlags | Paint.UNDERLINE_TEXT_FLAG
                : paintFlags & ~Paint.UNDERLINE_TEXT_FLAG);
    }

    private void styleDate(Button button, boolean selected) {
        button.setSelected(selected);
        button.setTextColor(Palette.color(context, selected ? R.attr.paletteOnAccent : R.attr.paletteInk));
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(8));
        background.setColor(selected ? Palette.color(context, R.attr.paletteAccent) : Color.TRANSPARENT);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(8));
        mask.setColor(Color.WHITE);
        int ripple = (Palette.color(context, selected ? R.attr.paletteOnAccent : R.attr.paletteAccent) & 0x00FFFFFF)
                | 0x33000000;
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), background, mask));
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
