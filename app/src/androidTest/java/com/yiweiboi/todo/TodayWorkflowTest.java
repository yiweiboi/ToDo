package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.PickerActions.setDate;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.view.View;
import android.widget.DatePicker;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class TodayWorkflowTest {
    @Test
    public void addAndCompleteTaskOnTodayThenNavigateAndRelaunch() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String date = today.format(dateFormat);
        String yesterdayDate = yesterday.format(dateFormat);
        String task = "Pick up groceries " + UUID.randomUUID().toString().substring(0, 8);
        String earlierTask = "Water the plants " + UUID.randomUUID().toString().substring(0, 8);

        // The current UI only creates tasks for today, so prepare an earlier day's record.
        try (TaskStore store = new TaskStore(InstrumentationRegistry.getInstrumentation()
                .getTargetContext())) {
            store.add(earlierTask, yesterday);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Today")).check(matches(isDisplayed()));
            onView(withText(date)).check(matches(isDisplayed()));
            onView(withText("Add task")).perform(click());
            onView(withId(R.id.task_title)).inRoot(isDialog())
                    .perform(replaceText(task), closeSoftKeyboard());
            onView(withText("Save")).inRoot(isDialog()).perform(click());
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", "Completion Date: " + date);

            chooseDate(yesterday);
            onView(withText(yesterdayDate)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            onView(inTask(earlierTask, "Mark complete")).check(doesNotExist());
            onView(withText(task)).check(doesNotExist());
            onView(withText("Back to Today")).perform(click());
            assertTaskText(task, "Completed", "Completion Date: " + date);
            chooseDate(yesterday);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Today")).check(matches(isDisplayed()));
            assertTaskText(task, "Completed", "Start Date: " + date);
            onView(inTask(task, "Completion Date: " + date)).perform(scrollTo())
                    .check(matches(isDisplayed()));
        }
    }

    private void chooseDate(LocalDate date) {
        onView(withText("Choose date")).perform(scrollTo(), click());
        onView(isAssignableFrom(DatePicker.class)).inRoot(isDialog())
                .perform(setDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth()));
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private void assertTaskText(String title, String status, String taskDate) {
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(inTask(title, status)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(inTask(title, taskDate)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private Matcher<View> inTask(String title, String text) {
        return allOf(withText(text), isDescendantOfA(allOf(withId(R.id.task_row),
                hasDescendant(withText(title)))));
    }
}
