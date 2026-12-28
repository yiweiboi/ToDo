package com.yiweiboi.todo;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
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
import android.graphics.Typeface;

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
    private Dialog dialog;
    private Runnable onClosed;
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
        LocalDate earliest = earliestDate.get();
        LocalDate anchor = initial != null ? initial
                : earliest != null && earliest.isAfter(today) ? earliest : today;
        month = position == null ? YearMonth.from(anchor) : YearMonth.parse(position.getString("month"));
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
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setTitle(title);
        dialog.setContentView(createContent(title, onDateSelected, dialog::dismiss, onCleared));
        Window window = dialog.getWindow();
        window.getDecorView();
        Palette.placeSheet(dialog);
        window.setWindowAnimations(
                ValueAnimator.areAnimatorsEnabled() ? R.style.MonthPickerAnimation : 0);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(ignored -> onDismissed.run());
        dialog.show();
        focusDate();
    }

    LinearLayout createContent(int title, Consumer<LocalDate> onDateSelected, Runnable onClosed,
                               Runnable onCleared) {
        this.onDateSelected = onDateSelected;
        this.onClosed = onClosed;
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        int inset = dp(17);
        content.setPadding(inset, inset, inset, inset);
        TextView caption = new TextView(context);
        caption.setText(title);
        caption.setTextSize(17);
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(caption, true);
        content.addView(caption);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        previous = monthButton("‹", R.string.previous_month, -1);
        next = monthButton("›", R.string.next_month, 1);
        heading = new TextView(context);
        heading.setGravity(Gravity.CENTER);
        heading.setTextSize(15);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        ViewCompat.setAccessibilityHeading(heading, true);
        heading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(previous, dp(44), dp(44));
        header.addView(heading, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        header.addView(next, dp(44), dp(44));
        LinearLayout.LayoutParams headerPosition = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        headerPosition.topMargin = dp(10);
        content.addView(header, headerPosition);

        LinearLayout weekdays = new LinearLayout(context);
        for (DayOfWeek weekday : DayOfWeek.values()) {
            TextView label = new TextView(context);
            label.setText(weekday.getDisplayName(TextStyle.SHORT, locale));
            label.setTextSize(12);
            label.setTextColor(Palette.color(context, R.attr.paletteMuted));
            label.setGravity(Gravity.CENTER);
            weekdays.addView(label, new LinearLayout.LayoutParams(0, dp(30), 1));
        }
        content.addView(weekdays);

        days = new LinearLayout(context);
        days.setOrientation(LinearLayout.VERTICAL);
        dayScroll = new ScrollView(context);
        dayScroll.addView(days);
        content.addView(dayScroll, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 1));
        if (onCleared != null) {
            Button clear = new Button(context, null, android.R.attr.borderlessButtonStyle);
            clear.setText(R.string.clear_date);
            clear.setTextSize(14);
            clear.setTextColor(Palette.color(context, R.attr.paletteAccent));
            clear.setAllCaps(false);
            clear.setOnClickListener(view -> {
                onCleared.run();
                onClosed.run();
            });
            LinearLayout.LayoutParams clearPosition = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, dp(42));
            clearPosition.gravity = Gravity.END;
            clearPosition.topMargin = dp(8);
            content.addView(clear, clearPosition);
        }
        showMonth();
        return content;
    }

    void focusDate() {
        View focus = selectedButton != null ? selectedButton : previous;
        focus.requestFocus();
    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
        else onClosed.run();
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
        button.setTextSize(21);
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
                LinearLayout.LayoutParams cellPosition = new LinearLayout.LayoutParams(0, dp(40), 1);
                cellPosition.setMargins(dp(1), dp(1), dp(1), dp(1));
                row.addView(cell, cellPosition);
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
        button.setAlpha(available ? 1f : 0.35f);
        boolean isSelected = available && date.equals(initialDate);
        styleDate(button, isSelected);
        if (isSelected) {
            selectedButton = button;
        }
        button.setOnClickListener(view -> {
            onDateSelected.accept(date);
            onClosed.run();
        });
        return button;
    }

    private boolean isSelectable(LocalDate date, LocalDate earliest) {
        return (earliest == null || !date.isBefore(earliest))
                && (!stopAtToday || !date.isAfter(today));
    }

    private void setDateLabel(Button button, LocalDate date, boolean isToday) {
        String description = dateFormat.format(date);
        button.setContentDescription(isToday ? context.getString(R.string.calendar_today, description)
                : description);
    }

    private void styleDate(Button button, boolean selected) {
        button.setSelected(selected);
        boolean isToday = today.equals(button.getTag());
        button.setTextColor(Palette.color(context, selected ? R.attr.paletteOnAccent
                : isToday ? R.attr.paletteAccent : R.attr.paletteInk));
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        if (!selected && today.equals(button.getTag())) {
            background.setStroke(dp(1), Palette.color(context, R.attr.paletteAccent));
        }
        background.setColor(selected ? Palette.color(context, R.attr.paletteAccent) : Color.TRANSPARENT);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        int ripple = (Palette.color(context, selected ? R.attr.paletteOnAccent : R.attr.paletteAccent) & 0x00FFFFFF)
                | 0x33000000;
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), background, mask));
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
