package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isBelow;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.PickerActions.setDate;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static org.hamcrest.Matchers.allOf;

import android.widget.DatePicker;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;

@RunWith(AndroidJUnit4.class)
public class NavigationWorkflowTest {
    @Test
    public void opensOnTodayAndStepsOneDayAtATime() {
        LocalDate today = LocalDate.now();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertDay("Today", today);
            onView(withText("Add task")).check(matches(isDisplayed()));
            onView(withContentDescription("Previous day")).perform(click());
            assertDay("Yesterday", today.minusDays(1));
            onView(withContentDescription("Next day")).perform(click());
            assertDay("Today", today);
            onView(withContentDescription("Next day")).perform(click());
            assertDay("Tomorrow", today.plusDays(1));
        }
    }

    @Test
    public void drawerDestinationsKeepTheSelectedDateAcrossAWeekAndYearBoundary() {
        LocalDate sunday = LocalDate.of(2023, 12, 31);
        String relativeTitle = ChronoUnit.DAYS.between(sunday, LocalDate.now()) + " days ago";
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openDestination("Choose Date");
            onView(isAssignableFrom(DatePicker.class)).inRoot(isDialog()).perform(setDate(2023, 12, 31));
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            assertDay(relativeTitle, sunday);
            onView(withText("Daily Entry")).perform(scrollTo()).check(isBelow(withText("Tasks")));

            onView(withContentDescription("Next day")).perform(click());
            assertDay(ChronoUnit.DAYS.between(sunday.plusDays(1), LocalDate.now()) + " days ago",
                    LocalDate.of(2024, 1, 1));
            onView(withContentDescription("Previous day")).perform(click());
            assertDay(relativeTitle, sunday);

            openDestination("Weekly Entry");
            onView(withText(format(LocalDate.of(2023, 12, 25)) + " – " + format(sunday)))
                    .check(matches(isDisplayed()));
            onView(withText("Back")).perform(click());
            assertDay(relativeTitle, sunday);

            openDestination("Backup");
            app.recreate();
            onView(withText("Export backup")).check(matches(isDisplayed()));
            onView(withText("Restore backup")).check(matches(isDisplayed()));
            onView(withText("Back")).perform(click());
            assertDay(relativeTitle, sunday);

            openDestination("Today");
            assertDay("Today", LocalDate.now());
        }
    }

    @Test
    public void rightwardSwipeFromLeftEdgeOpensDrawer() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(isRoot()).perform(new GeneralSwipeAction(Swipe.FAST,
                    view -> new float[]{1, 80 * view.getResources().getDisplayMetrics().density},
                    view -> new float[]{view.getWidth() * 0.85f,
                            80 * view.getResources().getDisplayMetrics().density}, Press.FINGER));
            onView(allOf(withText("Choose Date"), isDisplayed())).check(matches(isDisplayed()));
        }
    }

    private void assertDay(String title, LocalDate date) {
        onView(allOf(withText(title), isDisplayed())).check(matches(isDisplayed()));
        onView(withText(format(date))).check(matches(isDisplayed()));
    }

    private String format(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
    }
}
