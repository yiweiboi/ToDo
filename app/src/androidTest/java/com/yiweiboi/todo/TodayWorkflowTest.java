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

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.TimeZone;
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

        // Reopen an existing task that was saved before the current day.
        try (TaskStore store = new TaskStore(InstrumentationRegistry.getInstrumentation()
                .getTargetContext())) {
            store.add(earlierTask, yesterday);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Today")).check(matches(isDisplayed()));
            onView(withText(date)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            enterNewTaskTitle(task);
            saveTask();
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", "Completion Date: " + date);

            chooseDate(yesterday);
            onView(withText(yesterdayDate)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            onView(inTask(earlierTask, "Mark complete")).check(doesNotExist());
            onView(withText(task)).check(doesNotExist());
            onView(withText("Back to Today")).perform(scrollTo(), click());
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

    @Test
    public void todayShowsScheduledAndCarriedTasksWhenLocalDateAdvances() {
        TimeZone original = TimeZone.getDefault();
        // Fixed offsets a full day apart advance the app's date without changing the device clock.
        TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"));
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            LocalDate firstDay = LocalDate.now();
            LocalDate nextDay = firstDay.plusDays(1);
            DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
            String carried = "Carry " + UUID.randomUUID();
            String scheduled = "Scheduled " + UUID.randomUUID();

            enterNewTaskTitle(carried);
            saveTask();
            enterNewTaskTitle(scheduled);
            pickEditorDate("Start Date: Today", nextDay);
            saveTask();
            assertTaskText(carried, "Incomplete", "Start Date: " + firstDay.format(dateFormat));
            onView(withText(scheduled)).check(doesNotExist());

            app.moveToState(Lifecycle.State.CREATED);
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            onView(withText(nextDay.format(dateFormat))).perform(scrollTo())
                    .check(matches(isDisplayed()));
            assertTaskText(carried, "Incomplete", "Start Date: " + firstDay.format(dateFormat));
            assertTaskText(scheduled, "Incomplete", "Start Date: " + nextDay.format(dateFormat));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void backdateCompletionAndUndoAcrossDailyLists() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(3);
        LocalDate completion = today.minusDays(1);
        LocalDate scheduled = today.plusDays(2);
        DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String task = "Backdated task " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            enterNewTaskTitle(task);
            pickEditorDate("Start Date: Today", start);
            saveTask();
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));

            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate("Set Completion Date", scheduled);
            saveTask();
            onView(withText("Completion Date cannot be in the future")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            pickEditorDate("Completion Date: " + scheduled.format(dateFormat), start.minusDays(1));
            saveTask();
            onView(withText("Completion Date cannot be before Start Date")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            pickEditorDate("Completion Date: " + start.minusDays(1).format(dateFormat), completion);
            saveTask();
            onView(withText(task)).check(doesNotExist());

            chooseDate(start.plusDays(1));
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(completion);
            assertTaskText(task, "Completed", "Completion Date: " + completion.format(dateFormat));
            onView(inTask(task, "Undo completion")).perform(scrollTo(), click());
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(today);
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(scheduled);
            onView(withText(task)).check(doesNotExist());

            chooseDate(today);
            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate("Start Date: " + start.format(dateFormat), scheduled);
            saveTask();
            onView(withText(task)).check(doesNotExist());
            chooseDate(scheduled);
            assertTaskText(task, "Incomplete", "Start Date: " + scheduled.format(dateFormat));
            chooseDate(scheduled.plusDays(1));
            onView(withText(task)).check(doesNotExist());
        }
    }

    private void saveTask() {
        onView(withText("Save")).inRoot(isDialog()).perform(click());
    }

    private void enterNewTaskTitle(String title) {
        onView(withText("Add task")).perform(scrollTo(), click());
        onView(withId(R.id.task_title)).inRoot(isDialog())
                .perform(replaceText(title), closeSoftKeyboard());
    }

    private void chooseDate(LocalDate date) {
        onView(withText("Choose date")).perform(scrollTo(), click());
        confirmDate(date);
    }

    private void pickEditorDate(String button, LocalDate date) {
        onView(withText(button)).inRoot(isDialog()).perform(scrollTo(), click());
        confirmDate(date);
    }

    private void confirmDate(LocalDate date) {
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
