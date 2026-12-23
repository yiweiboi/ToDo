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
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static org.hamcrest.Matchers.allOf;

import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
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
import java.util.TimeZone;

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
    public void backReturnsToTheSourceDateWhenTheLocalDayChanges() {
        TimeZone originalZone = TimeZone.getDefault();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            for (String destination : new String[]{"Weekly Entry", "Backup"}) {
                TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"));
                LocalDate source = LocalDate.now();
                openDestination("Today");
                openDestination(destination);

                TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
                onView(withText("Back")).perform(click());
                assertDay("Yesterday", source);
            }
        } finally {
            TimeZone.setDefault(originalZone);
        }
    }

    @Test
    public void rightwardSwipeFromLeftEdgeOpensDrawer() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(android.R.id.content)).perform(new GeneralSwipeAction(Swipe.FAST,
                    view -> edgeSwipePoint(view, 0), view -> edgeSwipePoint(view, 0.85f), Press.FINGER));
            onView(allOf(withText("Choose Date"), isDisplayed())).check(matches(isDisplayed()));
        }
    }

    private float[] edgeSwipePoint(View view, float widthFraction) {
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        int safeWidth = view.getWidth();
        WindowInsets windowInsets = view.getRootWindowInsets();
        if (Build.VERSION.SDK_INT >= 30 && windowInsets != null) {
            Insets insets = windowInsets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            position[0] += insets.left;
            position[1] += insets.top;
            safeWidth -= insets.left + insets.right;
        }
        return new float[]{position[0] + 1 + safeWidth * widthFraction,
                position[1] + 48 * view.getResources().getDisplayMetrics().density};
    }

    private void assertDay(String title, LocalDate date) {
        onView(allOf(withText(title), isDisplayed())).check(matches(isDisplayed()));
        onView(withText(format(date))).check(matches(isDisplayed()));
    }

    private String format(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
    }
}
