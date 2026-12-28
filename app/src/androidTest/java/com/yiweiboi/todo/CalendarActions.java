package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.Tap.SINGLE;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static org.hamcrest.Matchers.allOf;

import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Press;
import androidx.test.platform.app.InstrumentationRegistry;

import android.text.format.DateFormat;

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
        browseMonths(source, target);
        tapDate(target);
    }

    static void selectDate(LocalDate source, LocalDate target) {
        browseMonths(source, target);
        tapDate(target);
    }

    static void assertNoConfirmationControls() {
        onView(allOf(withId(android.R.id.button1), isDisplayed())).inRoot(isDialog())
                .check(doesNotExist());
        onView(allOf(withId(android.R.id.button2), isDisplayed())).inRoot(isDialog())
                .check(doesNotExist());
    }

    static void dismissOutside() {
        onView(isRoot()).inRoot(isDialog()).perform(new GeneralClickAction(SINGLE, sheet -> {
            int[] location = new int[2];
            sheet.getLocationOnScreen(location);
            return new float[]{location[0] + sheet.getWidth() / 2f, location[1] / 2f};
        }, Press.FINGER));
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

    static String dayHeading(LocalDate date) {
        Locale locale = calendarLocale();
        return date.format(DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(locale, "EEEE MMMM d"), locale));
    }

    static Locale calendarLocale() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getResources()
                .getConfiguration().getLocales().get(0);
    }
}
