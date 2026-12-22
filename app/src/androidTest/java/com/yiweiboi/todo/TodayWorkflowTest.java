package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.PickerActions.setDate;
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
        String date = today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
        String task = "Pick up groceries " + UUID.randomUUID().toString().substring(0, 8);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Today")).check(matches(isDisplayed()));
            onView(withText(date)).check(matches(isDisplayed()));
            onView(withText("Add task")).perform(click());
            onView(withId(R.id.task_title)).perform(replaceText(task), closeSoftKeyboard());
            onView(withText("Save")).perform(click());
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", "Completion Date: " + date);

            onView(withText("Choose date")).perform(scrollTo(), click());
            onView(isAssignableFrom(DatePicker.class))
                    .perform(setDate(yesterday.getYear(), yesterday.getMonthValue(),
                            yesterday.getDayOfMonth()));
            onView(withId(android.R.id.button1)).perform(click());
            onView(withText(yesterday.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))))
                    .check(matches(isDisplayed()));
            onView(withText(task)).check(doesNotExist());
            onView(withText("Back to Today")).perform(click());
            assertTaskText(task, "Completed", "Completion Date: " + date);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertTaskText(task, "Completed", "Start Date: " + date);
            onView(inTask(task, "Completion Date: " + date)).perform(scrollTo())
                    .check(matches(isDisplayed()));
        }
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
