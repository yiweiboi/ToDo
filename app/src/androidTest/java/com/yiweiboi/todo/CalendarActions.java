package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.NavigationActions.openDestination;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;

final class CalendarActions {
    private CalendarActions() {}

    static void chooseDate(LocalDate source, LocalDate target) {
        openDestination("Choose Date");
        browseMonths(source, target);
        tapDate(target);
        onView(withText("Confirm")).inRoot(isDialog()).perform(click());
    }

    static void browseMonths(LocalDate source, LocalDate target) {
        long delta = ChronoUnit.MONTHS.between(YearMonth.from(source), YearMonth.from(target));
        String direction = delta < 0 ? "Previous month" : "Next month";
        for (long step = 0; step < Math.abs(delta); step++) {
            onView(withContentDescription(direction)).inRoot(isDialog()).perform(click());
        }
    }

    static void tapDate(LocalDate date) {
        String description = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL));
        if (date.equals(LocalDate.now())) {
            description += ", Today";
        }
        onView(withContentDescription(description)).inRoot(isDialog()).perform(scrollTo(), click());
    }
}
