package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.hasErrorText;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.CalendarActions.pickTaskEditDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.TaskFormActions.addTask;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.fullTaskDate;
import static com.yiweiboi.todo.TaskFormActions.startTaskDraft;
import static org.hamcrest.Matchers.allOf;

import android.view.View;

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
    public void addTaskWithTheSharedCalendarAndShowItOnItsScheduledDay() {
        LocalDate today = LocalDate.now();
        LocalDate scheduled = today.plusMonths(1);
        String task = "Scheduled capture " + UUID.randomUUID();
        String date = scheduled.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, scheduled);
            chooseTaskDue(null, scheduled, scheduled);
            addTask();

            onView(withText(task)).check(doesNotExist());
            chooseDate(today, scheduled);
            assertTaskText(task, "Incomplete", "Start Date: " + date);
            onView(inTask(task, "Due Date: " + date)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void rejectBlankTitleAndDiscardTheDraftOnCancel() {
        String task = "Cancelled capture " + UUID.randomUUID();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft("   ");
            addTask();
            onView(withId(R.id.task_title)).inRoot(isDialog())
                    .check(matches(hasErrorText("Enter a task title")))
                    .perform(replaceText(task));
            onView(withText("Cancel")).inRoot(isDialog()).perform(click());
            onView(withText(task)).check(doesNotExist());
            app.recreate();
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void cancelCalendarSelectionAndClearDueDateBeforeAdding() {
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusMonths(1);
        String task = "Cleared deadline " + UUID.randomUUID();
        String dueValue = "Due Date: " + fullTaskDate(due);
        String dueOnTask = "Due Date: " + due.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            onView(withText(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            CalendarActions.tapDate(due.getDayOfMonth() == 1 ? due.plusDays(1) : due.minusDays(1));
            onView(withText("Cancel")).inRoot(isDialog()).perform(click());
            onView(withText(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            onView(withText("Clear")).inRoot(isDialog()).perform(click());
            onView(withText("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
            addTask();
            assertTaskText(task, "Incomplete", "Start Date: " + today.format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)));
            onView(inTask(task, dueOnTask)).check(doesNotExist());
        }
    }

    @Test
    public void recreateWhileChoosingAStartDateKeepsTheDraftAndCalendarSelection() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.plusMonths(1);
        LocalDate due = start.plusDays(2);
        String task = "Recreated draft " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            onView(withText("Start Date: " + fullTaskDate(today))).inRoot(isDialog())
                    .perform(scrollTo(), click());
            CalendarActions.browseMonths(today, start);
            CalendarActions.tapDate(start);

            app.recreate();
            onView(withText("Confirm")).inRoot(isDialog()).perform(click());
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withText("Start Date: " + fullTaskDate(start))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            onView(withText("Due Date: " + fullTaskDate(due))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
        }
    }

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
            startTaskDraft(task);
            addTask();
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

            startTaskDraft(carried);
            addTask();
            startTaskDraft(scheduled);
            chooseTaskStart(firstDay, nextDay);
            addTask();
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
    public void openTaskFormUpdatesTheDefaultStartDateWhenTheLocalDateAdvances() {
        TimeZone original = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"));
        String task = "Capture after midnight " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            LocalDate firstDay = LocalDate.now();
            LocalDate nextDay = firstDay.plusDays(1);
            startTaskDraft(task);
            onView(withText("Start Date: " + fullTaskDate(firstDay))).inRoot(isDialog())
                    .check(matches(isDisplayed()));

            app.moveToState(Lifecycle.State.CREATED);
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            onView(withText("Start Date: " + fullTaskDate(nextDay))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            addTask();

            String date = nextDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
            assertTaskText(task, "Incomplete", "Start Date: " + date);
            chooseDate(nextDay, firstDay);
            onView(withText(task)).check(doesNotExist());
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
            startTaskDraft(task);
            chooseTaskStart(today, start);
            addTask();
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));

            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickTaskEditDate("Set Completion Date", scheduled);
            saveTask();
            onView(withText("Completion Date cannot be in the future")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            pickTaskEditDate("Completion Date: " + scheduled.format(dateFormat), start.minusDays(1));
            saveTask();
            onView(withText("Completion Date cannot be before Start Date")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            pickTaskEditDate("Completion Date: " + start.minusDays(1).format(dateFormat), completion);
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
            pickTaskEditDate("Start Date: " + start.format(dateFormat), scheduled);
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
            startTaskDraft(task);
            chooseTaskDue(null, today, today.minusDays(1));
            addTask();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            chooseTaskDue(today.minusDays(1), today, today);
            addTask();
            assertTaskText(task, "Incomplete", dueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));

            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed", dueDate);
            onView(inTask(task, "Due today")).check(doesNotExist());

            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickTaskEditDate("Start Date: " + today.format(dateFormat), today.plusDays(1));
            saveTask();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            pickTaskEditDate("Start Date: " + today.plusDays(1).format(dateFormat), today);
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
            startTaskDraft(task);
            chooseTaskStart(LocalDate.now(), wednesday);
            chooseTaskDue(null, wednesday, thursday);
            addTask();
            assertTaskText(task, "Overdue", initialDueDate);
            onView(inTask(task, "Mark complete")).perform(scrollTo(), click());
            assertTaskText(task, "Completed Late", initialDueDate);
            onView(inTask(task, "Edit dates")).perform(scrollTo(), click());
            pickTaskEditDate("Completion Date: " + LocalDate.now().format(dateFormat), saturday);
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
            pickTaskEditDate(initialDueDate, sunday);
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
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            addTask();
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
