package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isBelow;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.calendarLocale;
import static com.yiweiboi.todo.CalendarActions.dateCell;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static org.hamcrest.Matchers.allOf;

import android.text.format.DateFormat;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.TimeZone;

@RunWith(AndroidJUnit4.class)
public class NavigationWorkflowTest {
    @Test
    public void drawerCalendarSelectsALeapDayAndDismissesWithoutChanges() {
        LocalDate today = LocalDate.now();
        int leapYear = today.getYear();
        while (!Year.isLeap(leapYear) || !LocalDate.of(leapYear, 2, 29).isAfter(today)) {
            leapYear++;
        }
        LocalDate leapDay = LocalDate.of(leapYear, 2, 29);
        LocalDate december = LocalDate.of(leapYear - 1, 12, 1);
        Locale locale = calendarLocale();
        String pattern = DateFormat.getBestDateTimePattern(locale, "yMMMM");
        DateTimeFormatter months = DateTimeFormatter.ofPattern(pattern, locale);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openDestination("Choose Date");
            dateCell(today).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), isSelected())));
            CalendarActions.browseMonths(today, december);
            onView(withText(months.format(december))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            CalendarActions.browseMonths(december, leapDay);
            onView(withText(months.format(leapDay))).inRoot(isDialog()).check(matches(isDisplayed()));
            for (DayOfWeek weekday : DayOfWeek.values()) {
                onView(withText(weekday.getDisplayName(TextStyle.SHORT, locale))).inRoot(isDialog())
                        .check(matches(isDisplayed()));
            }
            CalendarActions.assertNoConfirmationControls();
            CalendarActions.tapDate(leapDay);
            String title = ChronoUnit.DAYS.between(today, leapDay) == 1 ? "Tomorrow"
                    : ChronoUnit.DAYS.between(today, leapDay) + " days from today";
            assertDay(title, leapDay);

            openDestination("Choose Date");
            onView(withText(months.format(leapDay))).inRoot(isDialog()).check(matches(isDisplayed()));
            dateCell(leapDay).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), isSelected())));
            CalendarActions.browseMonths(leapDay, leapDay.plusMonths(1));
            CalendarActions.dismissOutside();
            assertDay(title, leapDay);

            openDestination("Choose Date");
            CalendarActions.browseMonths(leapDay, leapDay.minusMonths(1));
            pressBack();
            assertDay(title, leapDay);
        }
    }

    @Test
    public void cancelKeepsTheSourceDateWhenTodayChangesInTheCalendar() {
        TimeZone originalZone = TimeZone.getDefault();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"));
            LocalDate source = LocalDate.now();
            openDestination("Today");
            openDestination("Choose Date");
            app.moveToState(Lifecycle.State.STARTED);

            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            dateCell(source).perform(scrollTo()).check(matches(isSelected()));
            LocalDate newToday = source.plusDays(1);
            CalendarActions.browseMonths(source, newToday);
            dateCell(newToday).perform(scrollTo()).check(matches(isDisplayed()));
            CalendarActions.dismissOutside();
            assertDay("Yesterday", source);
        } finally {
            TimeZone.setDefault(originalZone);
        }
    }

    @Test
    public void opensOnTodayAndStepsOneDayAtATime() {
        LocalDate today = LocalDate.now();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertDay("Today", today);
            onView(withContentDescription("Add task")).check(matches(isDisplayed()));
            onView(withContentDescription("Previous day")).perform(scrollTo(), click());
            assertDay("Yesterday", today.minusDays(1));
            onView(withContentDescription("Next day")).perform(scrollTo(), click());
            assertDay("Today", today);
            onView(withContentDescription("Next day")).perform(scrollTo(), click());
            assertDay("Tomorrow", today.plusDays(1));
        }
    }

    @Test
    public void drawerDestinationsKeepTheSelectedDateAcrossAWeekAndYearBoundary() {
        LocalDate sunday = LocalDate.of(2023, 12, 31);
        String relativeTitle = ChronoUnit.DAYS.between(sunday, LocalDate.now()) + " days ago";
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            CalendarActions.chooseDate(LocalDate.now(), sunday);
            assertDay(relativeTitle, sunday);
            onView(withText("Daily Entry")).perform(scrollTo()).check(isBelow(withText("Tasks")));

            onView(withContentDescription("Next day")).perform(scrollTo(), click());
            assertDay(ChronoUnit.DAYS.between(sunday.plusDays(1), LocalDate.now()) + " days ago",
                    LocalDate.of(2024, 1, 1));
            onView(withContentDescription("Previous day")).perform(scrollTo(), click());
            assertDay(relativeTitle, sunday);

            openDestination("Weekly Entry");
            onView(withText(format(LocalDate.of(2023, 12, 25)) + " – " + format(sunday)))
                    .check(matches(isDisplayed()));
            onView(withContentDescription("Back")).perform(scrollTo(), click());
            assertDay(relativeTitle, sunday);

            openDestination("Backup");
            app.recreate();
            onView(withText("Export backup")).check(matches(isDisplayed()));
            onView(withText("Restore backup")).check(matches(isDisplayed()));
            onView(withContentDescription("Back")).perform(scrollTo(), click());
            assertDay(relativeTitle, sunday);

            openDestination("Today");
            assertDay("Today", LocalDate.now());
        }
    }

    @Test
    public void backReturnsToTheSourceDateWhenTheLocalDayChanges() {
        TimeZone originalZone = TimeZone.getDefault();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            for (String destination : new String[]{"Weekly Entry", "Backup"}) {
                TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"));
                LocalDate source = LocalDate.now();
                openDestination("Today");
                openDestination(destination);

                TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
                onView(withContentDescription("Back")).perform(scrollTo(), click());
                assertDay("Yesterday", source);
            }
        } finally {
            TimeZone.setDefault(originalZone);
        }
    }

    @Test
    public void rightwardSwipeFromMiddleOfDailyViewOpensDrawer() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(android.R.id.content)).perform(new GeneralSwipeAction(Swipe.FAST,
                    GeneralLocation.CENTER, GeneralLocation.CENTER_RIGHT, Press.FINGER));
            onView(allOf(withText("Choose Date"), isDisplayed())).check(matches(isDisplayed()));
        }
    }

    @Test
    public void rightwardSwipeFromRightOfCenterOpensDrawer() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(android.R.id.content)).perform(new GeneralSwipeAction(Swipe.FAST,
                    GeneralLocation.translate(GeneralLocation.CENTER, .15f, 0),
                    GeneralLocation.CENTER_RIGHT, Press.FINGER));
            onView(allOf(withText("Choose Date"), isDisplayed())).check(matches(isDisplayed()));
        }
    }

    @Test
    public void rightwardSwipeFromLeftEdgeOpensDrawer() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            NavigationActions.swipeFromLeftEdge();
            onView(allOf(withText("Choose Date"), isDisplayed())).check(matches(isDisplayed()));
        }
    }

    private void assertDay(String title, LocalDate date) {
        onView(allOf(withText(title), isDisplayed())).check(matches(isDisplayed()));
        onView(withText(CalendarActions.dayHeading(date))).check(matches(isDisplayed()));
    }

    private String format(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
    }
}
