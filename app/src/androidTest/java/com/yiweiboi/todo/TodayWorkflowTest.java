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
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.TemporalAdjusters;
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
        try (TodoStore store = new TodoStore(InstrumentationRegistry.getInstrumentation()
                .getTargetContext())) {
            store.add(earlierTask, yesterday, null);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(allOf(withText("Today"), isDisplayed())).check(matches(isDisplayed()));
            onView(withText(date)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            enterNewTaskTitle(task);
            saveTask();
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", "Completion Date: " + date);

            chooseDate(today, yesterday);
            onView(withText(yesterdayDate)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            onView(inTask(earlierTask, "Mark complete")).check(doesNotExist());
            onView(withText(task)).check(doesNotExist());
            openDestination("Today");
            assertTaskText(task, "Completed", "Completion Date: " + date);
            chooseDate(today, yesterday);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(allOf(withText("Today"), isDisplayed())).check(matches(isDisplayed()));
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
            onView(withText(nextDay.format(dateFormat))).check(matches(isDisplayed()));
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

            chooseDate(today, start.plusDays(1));
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(start.plusDays(1), completion);
            assertTaskText(task, "Completed", "Completion Date: " + completion.format(dateFormat));
            onView(inTask(task, "Undo completion")).perform(scrollTo(), click());
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(completion, today);
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(today, scheduled);
            onView(withText(task)).check(doesNotExist());

            chooseDate(scheduled, today);
            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate("Start Date: " + start.format(dateFormat), scheduled);
            saveTask();
            onView(withText(task)).check(doesNotExist());
            chooseDate(today, scheduled);
            assertTaskText(task, "Incomplete", "Start Date: " + scheduled.format(dateFormat));
            chooseDate(scheduled, scheduled.plusDays(1));
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void dueDateCanEqualStartDateAndBeCleared() {
        LocalDate today = LocalDate.now();
        DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String task = "Due today " + UUID.randomUUID();
        String dueDate = "Due Date: " + today.format(dateFormat);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            enterNewTaskTitle(task);
            pickEditorDate("Set Due Date", today.minusDays(1));
            saveTask();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            pickEditorDate("Due Date: " + today.minusDays(1).format(dateFormat), today);
            saveTask();
            assertTaskText(task, "Incomplete", dueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", dueDate);
            onView(inTask(task, "Due today")).check(doesNotExist());

            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate("Start Date: " + today.format(dateFormat), today.plusDays(1));
            saveTask();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            pickEditorDate("Start Date: " + today.plusDays(1).format(dateFormat), today);
            onView(withText("Clear Due Date")).inRoot(isDialog()).perform(scrollTo(), click());
            saveTask();
            assertTaskText(task, "Completed", "Completion Date: " + today.format(dateFormat));
            onView(inTask(task, dueDate)).check(doesNotExist());
        }
    }

    @Test
    public void lateCompletionAndDateCorrectionsUpdateHistoricalDays() {
        LocalDate sunday = LocalDate.now().with(TemporalAdjusters.previous(DayOfWeek.SUNDAY));
        LocalDate wednesday = sunday.minusDays(4);
        LocalDate thursday = sunday.minusDays(3);
        LocalDate friday = sunday.minusDays(2);
        LocalDate saturday = sunday.minusDays(1);
        DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String task = "Deadline history " + UUID.randomUUID();
        String startDate = "Start Date: " + wednesday.format(dateFormat);
        String initialDueDate = "Due Date: " + thursday.format(dateFormat);
        String correctedDueDate = "Due Date: " + sunday.format(dateFormat);
        String completionDate = "Completion Date: " + saturday.format(dateFormat);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            enterNewTaskTitle(task);
            pickEditorDate("Start Date: Today", wednesday);
            pickEditorDate("Set Due Date", thursday);
            saveTask();
            assertTaskText(task, "Overdue", initialDueDate);
            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed Late", initialDueDate);
            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate("Completion Date: " + LocalDate.now().format(dateFormat), saturday);
            saveTask();

            chooseDate(LocalDate.now(), wednesday);
            assertTaskText(task, "Incomplete", startDate);
            onView(inTask(task, "Due today")).check(doesNotExist());
            chooseDate(wednesday, thursday);
            assertTaskText(task, "Incomplete", initialDueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            chooseDate(thursday, friday);
            assertTaskText(task, "Overdue", initialDueDate);
            onView(inTask(task, completionDate)).check(doesNotExist());
            chooseDate(friday, saturday);
            assertTaskText(task, "Completed Late", completionDate);
            chooseDate(saturday, sunday);
            onView(withText(task)).check(doesNotExist());

            chooseDate(sunday, saturday);
            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickEditorDate(initialDueDate, sunday);
            saveTask();
            assertTaskText(task, "Completed", completionDate);
            chooseDate(saturday, friday);
            assertTaskText(task, "Incomplete", correctedDueDate);
            chooseDate(friday, sunday);
            assertTaskText(task, "Completed", correctedDueDate);
            onView(inTask(task, completionDate)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(inTask(task, "Undo completion")).perform(scrollTo(), click());
            assertTaskText(task, "Incomplete", correctedDueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            chooseDate(sunday, saturday);
            assertTaskText(task, "Incomplete", correctedDueDate);
            onView(inTask(task, completionDate)).check(doesNotExist());
        }
    }

    @Test
    public void futureDueDateShowsCompletionDateAfterEarlyCompletion() {
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusDays(2);
        DateTimeFormatter dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String task = "Finished early " + UUID.randomUUID();
        String dueDate = "Due Date: " + due.format(dateFormat);
        String completionDate = "Completion Date: " + today.format(dateFormat);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            enterNewTaskTitle(task);
            pickEditorDate("Set Due Date", due);
            saveTask();
            chooseDate(today, due);
            assertTaskText(task, "Incomplete", dueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(inTask(task, "Mark complete")).check(doesNotExist());

            openDestination("Today");
            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", completionDate);
            chooseDate(today, today.plusDays(1));
            onView(withText(task)).check(doesNotExist());
            chooseDate(today.plusDays(1), due);
            assertTaskText(task, "Completed", dueDate);
            onView(inTask(task, completionDate)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(inTask(task, "Due today")).check(doesNotExist());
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
