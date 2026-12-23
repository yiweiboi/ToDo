package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.contrib.PickerActions.setDate;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.NavigationActions.openDestination;

import android.widget.DatePicker;

import androidx.test.espresso.ViewInteraction;
import androidx.test.platform.app.InstrumentationRegistry;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

final class CalendarActions {
    private CalendarActions() {}

    static void chooseDate(LocalDate source, LocalDate target) {
        openDestination("Choose Date");
        selectAndConfirm(source, target);
    }

    static void selectAndConfirm(LocalDate source, LocalDate target) {
        browseMonths(source, target);
        tapDate(target);
        onView(withText("Confirm")).inRoot(isDialog()).perform(click());
    }

    static void pickTaskEditDate(String field, LocalDate date) {
        onView(withText(field)).inRoot(isDialog()).perform(scrollTo(), click());
        onView(isAssignableFrom(DatePicker.class)).inRoot(isDialog())
                .perform(setDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth()));
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    static void browseMonths(LocalDate source, LocalDate target) {
        long delta = ChronoUnit.MONTHS.between(YearMonth.from(source), YearMonth.from(target));
        String direction = delta < 0 ? "Previous month" : "Next month";
        for (long step = 0; step < Math.abs(delta); step++) {
            onView(withContentDescription(direction)).inRoot(isDialog()).perform(click());
        }
    }

    static void tapDate(LocalDate date) {
        dateCell(date).perform(scrollTo(), click());
    }

    static ViewInteraction dateCell(LocalDate date) {
        String description = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
                .withLocale(calendarLocale()));
        if (date.equals(LocalDate.now())) {
            description += ", Today";
        }
        return onView(withContentDescription(description)).inRoot(isDialog());
    }

    static Locale calendarLocale() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getResources()
                .getConfiguration().getLocales().get(0);
    }
}
