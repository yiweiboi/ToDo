package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isBelow;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.NavigationActions.withReviewDate;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskCompletion;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.clearTaskDate;
import static com.yiweiboi.todo.TaskFormActions.fullTaskDate;
import static com.yiweiboi.todo.TaskFormActions.inTask;
import static com.yiweiboi.todo.TaskFormActions.openTaskEditor;
import static com.yiweiboi.todo.TaskFormActions.replaceTaskTitle;
import static com.yiweiboi.todo.TaskFormActions.saveTaskEdit;
import static com.yiweiboi.todo.TaskFormActions.startTaskDraft;
import static com.yiweiboi.todo.TaskFormActions.tapOutsideCapture;
import static com.yiweiboi.todo.TaskFormActions.tapSaveAndReturn;
import static org.hamcrest.Matchers.allOf;


import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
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

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, scheduled);
            chooseTaskDue(null, scheduled, scheduled);
            tapOutsideCapture();

            onView(withText(task)).check(doesNotExist());
            chooseDate(today, scheduled);
            assertTaskStatus(task, "Incomplete");
            openTaskEditor(task);
            onView(withContentDescription("Due Date: " + fullTaskDate(scheduled))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void disableBlankSaveAndCommitAValidDraftOnBack() {
        String task = "Back saves capture " + UUID.randomUUID();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft("   ");
            onView(withContentDescription("Save task")).inRoot(isDialog()).check(matches(not(isEnabled())));
            replaceTaskTitle(task);
            pressBack();
            onView(withText(task)).perform(scrollTo()).check(matches(isDisplayed()));
            app.recreate();
            onView(withText(task)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void dismissCalendarOutsideAndClearDueDateBeforeAdding() {
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusMonths(1);
        String task = "Cleared deadline " + UUID.randomUUID();
        String dueValue = "Due Date: " + fullTaskDate(due);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            onView(withContentDescription(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            CalendarActions.browseMonths(due, due.plusMonths(1));
            onView(withContentDescription("Close date picker")).inRoot(isDialog()).perform(click());
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withContentDescription(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            onView(withText("Clear")).inRoot(isDialog()).perform(click());
            onView(withContentDescription("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
            tapOutsideCapture();
            assertTaskStatus(task, "Incomplete");
        }
    }

    @Test
    public void recreateWhileBrowsingStartDatesKeepsTheDraftAndMonth() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.plusMonths(1);
        LocalDate due = start.plusDays(2);
        String task = "Recreated draft " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            onView(withContentDescription("Start Date: " + fullTaskDate(today))).inRoot(isDialog())
                    .perform(scrollTo(), click());
            CalendarActions.browseMonths(today, start);
            app.recreate();
            CalendarActions.tapDate(start);
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withContentDescription("Start Date: " + fullTaskDate(start))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            onView(withContentDescription("Due Date: " + fullTaskDate(due))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
        }
    }

    @Test
    public void addAndCompleteTaskOnTodayThenNavigateAndRelaunch() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String task = "Pick up groceries " + UUID.randomUUID().toString().substring(0, 8);
        String earlierTask = "Water the plants " + UUID.randomUUID().toString().substring(0, 8);

        // Reopen an existing task that was saved before the current day.
        try (TodoStore store = new TodoStore(InstrumentationRegistry.getInstrumentation()
                .getTargetContext())) {
            store.add(earlierTask, yesterday, null);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(allOf(withText("Today"), isDisplayed())).check(matches(isDisplayed()));
            onView(withText(CalendarActions.dayHeading(today))).check(matches(isDisplayed()));
            assertTaskStatus(earlierTask, "Incomplete");
            startTaskDraft(task);
            tapOutsideCapture();
            assertTaskStatus(task, "Incomplete");

            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskStatus(task, "Completed");

            chooseDate(today, yesterday);
            onView(withText(CalendarActions.dayHeading(yesterday))).check(matches(isDisplayed()));
            assertTaskStatus(earlierTask, "Incomplete");
            onView(TaskFormActions.taskCheck(earlierTask)).check(matches(not(isEnabled())));
            onView(withText(task)).check(doesNotExist());
            openDestination("Today");
            assertTaskStatus(task, "Completed");
            chooseDate(today, yesterday);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(allOf(withText("Today"), isDisplayed())).check(matches(isDisplayed()));
            assertTaskStatus(task, "Completed");
            openTaskEditor(task);
            onView(withContentDescription("Completion Date: " + fullTaskDate(today))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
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
            String carried = "Carry " + UUID.randomUUID();
            String scheduled = "Scheduled " + UUID.randomUUID();

            startTaskDraft(carried);
            tapOutsideCapture();
            startTaskDraft(scheduled);
            chooseTaskStart(firstDay, nextDay);
            tapOutsideCapture();
            assertTaskStatus(carried, "Incomplete");
            onView(withText(scheduled)).check(doesNotExist());

            app.moveToState(Lifecycle.State.CREATED);
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            onView(withText(CalendarActions.dayHeading(nextDay))).check(matches(isDisplayed()));
            assertTaskStatus(carried, "Incomplete");
            assertTaskStatus(scheduled, "Incomplete");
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
            onView(withContentDescription("Start Date: " + fullTaskDate(firstDay))).inRoot(isDialog())
                    .check(matches(isDisplayed()));

            openUnsetDate("Due Date");
            app.moveToState(Lifecycle.State.CREATED);
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            assertDateUnavailable(firstDay, firstDay);
            CalendarActions.selectDate(firstDay, nextDay);
            onView(withContentDescription("Start Date: " + fullTaskDate(nextDay))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            onView(withContentDescription("Due Date: " + fullTaskDate(nextDay))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            tapOutsideCapture();

            assertTaskStatus(task, "Incomplete");
            onView(withContentDescription("Previous day")).perform(scrollTo(), click());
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
        String task = "Backdated task " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, start);
            tapOutsideCapture();
            assertTaskStatus(task, "Incomplete");

            openTaskEditor(task);
            openUnsetDate("Completion Date");
            assertDateUnavailable(today, scheduled);
            assertDateUnavailable(scheduled, start.minusDays(1));
            CalendarActions.selectDate(start.minusDays(1), completion);
            onView(withContentDescription("Completion Date: " + fullTaskDate(completion))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            saveTaskEdit();
            onView(withText(task)).check(doesNotExist());

            chooseDate(today, start.plusDays(1));
            assertTaskStatus(task, "Incomplete");
            chooseDate(start.plusDays(1), completion);
            assertTaskStatus(task, "Completed");
            onView(TaskFormActions.taskCheck(task)).check(matches(not(isEnabled())));
            openTaskEditor(task);
            clearTaskDate("Completion Date", completion);
            saveTaskEdit();
            assertTaskStatus(task, "Incomplete");
            chooseDate(completion, today);
            assertTaskStatus(task, "Incomplete");
            chooseDate(today, scheduled);
            onView(withText(task)).check(doesNotExist());

            chooseDate(scheduled, today);
            openTaskEditor(task);
            chooseTaskStart(start, scheduled);
            saveTaskEdit();
            onView(withText(task)).check(doesNotExist());
            chooseDate(today, scheduled);
            assertTaskStatus(task, "Incomplete");
            chooseDate(scheduled, scheduled.plusDays(1));
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void dueDateCanEqualStartDateAndBeCleared() {
        LocalDate today = LocalDate.now();
        String task = "Due today " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            openUnsetDate("Due Date");
            assertDateUnavailable(today, today.minusDays(1));
            CalendarActions.selectDate(today.minusDays(1), today);
            tapOutsideCapture();
            assertTaskStatus(task, "Incomplete");
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));

            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskStatus(task, "Completed");
            onView(inTask(task, "Due today")).check(doesNotExist());

            openTaskEditor(task);
            chooseTaskStart(today, today.plusDays(1));
            tapSaveAndReturn();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            chooseTaskStart(today.plusDays(1), today);
            clearTaskDate("Due Date", today);
            saveTaskEdit();
            assertTaskStatus(task, "Completed");
        }
    }

    @Test
    public void lateCompletionAndDateCorrectionsUpdateHistoricalDays() {
        LocalDate sunday = LocalDate.now().with(TemporalAdjusters.previous(DayOfWeek.SUNDAY));
        LocalDate wednesday = sunday.minusDays(4);
        LocalDate thursday = sunday.minusDays(3);
        LocalDate friday = sunday.minusDays(2);
        LocalDate saturday = sunday.minusDays(1);
        String task = "Deadline history " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(LocalDate.now(), wednesday);
            chooseTaskDue(null, wednesday, thursday);
            tapOutsideCapture();
            assertTaskStatus(task, "Overdue");
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskStatus(task, "Completed Late");
            openTaskEditor(task);
            chooseTaskCompletion(LocalDate.now(), saturday);
            saveTaskEdit();

            chooseDate(LocalDate.now(), wednesday);
            assertTaskStatus(task, "Incomplete");
            onView(inTask(task, "Due today")).check(doesNotExist());
            chooseDate(wednesday, thursday);
            assertTaskStatus(task, "Incomplete");
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            chooseDate(thursday, friday);
            assertTaskStatus(task, "Overdue");
            chooseDate(friday, saturday);
            assertTaskStatus(task, "Completed Late");
            chooseDate(saturday, sunday);
            onView(withText(task)).check(doesNotExist());

            chooseDate(sunday, saturday);
            openTaskEditor(task);
            chooseTaskDue(thursday, wednesday, sunday);
            saveTaskEdit();
            assertTaskStatus(task, "Completed");
            chooseDate(saturday, friday);
            assertTaskStatus(task, "Incomplete");
            chooseDate(friday, sunday);
            assertTaskStatus(task, "Completed");
            onView(TaskFormActions.taskCheck(task)).check(matches(not(isEnabled())));
            openTaskEditor(task);
            clearTaskDate("Completion Date", saturday);
            saveTaskEdit();
            assertTaskStatus(task, "Incomplete");
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            chooseDate(sunday, saturday);
            assertTaskStatus(task, "Incomplete");
        }
    }

    @Test
    public void futureDueDateShowsCompletionDateAfterEarlyCompletion() {
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusDays(2);
        String task = "Finished early " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            tapOutsideCapture();
            chooseDate(today, due);
            assertTaskStatus(task, "Incomplete");
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(TaskFormActions.taskCheck(task)).check(matches(not(isEnabled())));

            openDestination("Today");
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskStatus(task, "Completed");
            chooseDate(today, today.plusDays(1));
            onView(withText(task)).check(doesNotExist());
            chooseDate(today.plusDays(1), due);
            assertTaskStatus(task, "Completed");
            onView(inTask(task, "Due today")).check(doesNotExist());
        }
    }

    @Test
    public void correctedCompletionDateWithoutDueDateUpdatesDailyAndWeeklyReviews() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String task = "Unfinished carryover " + UUID.randomUUID();
        String correctedTitle = "Corrected " + task;

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, yesterday);
            tapOutsideCapture();
            assertTaskStatus(task, "Incomplete");

            openTaskEditor(task);
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            replaceTaskTitle(correctedTitle);
            onView(withContentDescription("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
            chooseTaskCompletion(null, yesterday);
            saveTaskEdit();

            onView(withText(task)).check(doesNotExist());
            onView(withText(correctedTitle)).check(doesNotExist());
            chooseDate(today, yesterday);
            assertTaskStatus(correctedTitle, "Completed");
            onView(withText(task)).check(doesNotExist());
            openWeeklyReviewFor(yesterday);
            assertTaskStatus(correctedTitle, "Completed");
        }
    }

    @Test
    public void systemBackSavesAValidEditAndKeepsAnInvalidEditOpen() {
        String task = "Back edit " + UUID.randomUUID();
        String renamed = task + " saved";
        LocalDate today = LocalDate.now();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            pressBack();
            onView(withText(task)).check(doesNotExist());
            startTaskDraft(task);
            tapOutsideCapture();
            openTaskEditor(task);
            replaceTaskTitle(renamed);
            chooseTaskCompletion(null, today);
            pressBack();
            assertTaskStatus(renamed, "Completed");
            openTaskEditor(renamed);
            clearTaskDate("Completion Date", today);
            replaceTaskTitle("   ");
            pressBack();
            onView(withText("Enter a task title")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void returnArrowKeepsInvalidEditsAndSavesTheCorrectedTask() {
        LocalDate today = LocalDate.now();
        String task = "Reopen " + UUID.randomUUID();
        String renamed = task + " saved";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            tapOutsideCapture();
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            onView(withId(R.id.task_title)).check(doesNotExist());
            assertTaskStatus(task, "Completed");

            openTaskEditor(task);
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withText("Done")).inRoot(isDialog()).check(doesNotExist());
            onView(withText("Cancel")).inRoot(isDialog()).check(doesNotExist());
            clearTaskDate("Completion Date", today);
            replaceTaskTitle("   ");
            tapSaveAndReturn();
            onView(withText("Enter a task title")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription("Completion Date: Not set")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));

            replaceTaskTitle(renamed);
            saveTaskEdit();
            onView(withId(R.id.task_title)).check(doesNotExist());
            assertTaskStatus(renamed, "Incomplete");
            app.recreate();
            assertTaskStatus(renamed, "Incomplete");
        }
    }

    @Test
    public void singleDeletionRequiresConfirmationAndRemovesTheTaskFromOtherDays() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String task = "Delete this task " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, yesterday);
            tapOutsideCapture();

            openTaskEditor(task);
            onView(withContentDescription("Task options")).inRoot(isDialog()).perform(click());
            onView(withText("Delete")).perform(click());
            onView(withText("Delete task?")).inRoot(isDialog()).check(matches(isDisplayed()));
            pressBack();
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(isDisplayed()));

            onView(withContentDescription("Task options")).inRoot(isDialog()).perform(click());
            onView(withText("Delete")).perform(click());
            onView(withText("Confirm Delete")).inRoot(isDialog()).perform(click());
            onView(withText(task)).check(doesNotExist());
            chooseDate(today, yesterday);
            onView(withText(task)).check(doesNotExist());
            openWeeklyReviewFor(yesterday);
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void batchDeletionSupportsSelectingAllAndKeepsSelectionOnCancel() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String first = "First " + suffix;
        String second = "Second " + suffix;
        String keep = "Keep " + suffix;

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            for (String task : new String[]{keep, second, first}) {
                startTaskDraft(task);
                chooseTaskStart(today, yesterday);
                tapOutsideCapture();
            }

            onView(withText(first)).perform(scrollTo(), longClick());
            onView(withText("1 selected")).perform(scrollTo()).check(matches(isDisplayed()))
                    .check(isBelow(withContentDescription("Exit selection")));
            onView(withContentDescription("Previous day")).check(matches(not(isDisplayed())));
            onView(withContentDescription("Selection options")).perform(scrollTo(), click());
            onView(withText("Select all")).perform(click());
            for (String task : new String[]{first, second, keep}) {
                onView(TaskFormActions.taskCheck(task)).check(matches(isChecked()));
            }
            onView(withContentDescription("Exit selection")).perform(scrollTo(), click());
            onView(withContentDescription("Exit selection")).check(doesNotExist());

            onView(withText(first)).perform(scrollTo(), longClick());
            pressBack();
            onView(withText("1 selected")).check(doesNotExist());
            onView(withText(first)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withText(first)).perform(longClick());
            onView(withText(second)).perform(scrollTo(), click());
            onView(withText(keep)).perform(scrollTo(), click(), click());
            onView(withText("Daily Entry")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("2 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription("Selection options")).perform(scrollTo(), click());
            onView(withText("Delete")).perform(click());
            onView(withText("Delete 2 tasks?")).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText("Cancel")).inRoot(isDialog()).perform(click());
            onView(withText("2 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(first)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(second)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription("Selection options")).perform(scrollTo(), click());
            onView(withText("Delete")).perform(click());
            onView(withText("Confirm Delete")).inRoot(isDialog()).perform(click());
            onView(withText("2 selected")).check(doesNotExist());
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withContentDescription("Next day")).perform(scrollTo(), click());
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withContentDescription("Previous day")).perform(scrollTo(), click());
            openWeeklyReviewFor(yesterday);
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    private void openUnsetDate(String field) {
        onView(withText(field + ": Not set")).inRoot(isDialog()).perform(scrollTo(), click());
    }

    private void assertDateUnavailable(LocalDate source, LocalDate invalid) {
        CalendarActions.browseMonths(source, invalid);
        CalendarActions.dateCell(invalid).perform(scrollTo()).check(matches(not(isEnabled())));
    }

    private void openWeeklyReviewFor(LocalDate day) {
        openDestination("Weekly Entry");
        onView(withReviewDate(day)).perform(click());
    }

    private void assertTaskStatus(String title, String status) {
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()));
        boolean completed = status.startsWith("Completed");
        onView(TaskFormActions.taskCheck(title)).perform(scrollTo())
                .check(matches(completed ? isChecked() : not(isChecked())));
        if (!status.equals("Incomplete")) {
            onView(inTask(title, status)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

}
