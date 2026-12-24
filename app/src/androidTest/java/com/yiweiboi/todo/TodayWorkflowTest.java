package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasErrorText;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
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
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.view.View;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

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
            tapOutsideCapture();

            onView(withText(task)).check(doesNotExist());
            chooseDate(today, scheduled);
            assertTaskText(task, "Incomplete", "Start Date: " + date);
            onView(inTask(task, "Due Date: " + date)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    @Test
    public void rejectBlankTitleOnSaveAndDiscardTheDraftOnBack() {
        String task = "Cancelled capture " + UUID.randomUUID();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft("   ");
            onView(withContentDescription("Save task")).inRoot(isDialog()).perform(click());
            onView(withId(R.id.task_title)).inRoot(isDialog())
                    .check(matches(hasErrorText("Enter a task title")));
            replaceTaskTitle(task);
            pressBack();
            onView(withText(task)).check(doesNotExist());
            app.recreate();
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void dismissCalendarOutsideAndClearDueDateBeforeAdding() {
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusMonths(1);
        String task = "Cleared deadline " + UUID.randomUUID();
        String dueValue = "Due Date: " + fullTaskDate(due);
        String dueOnTask = "Due Date: " + due.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskDue(null, today, due);
            onView(withText(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            CalendarActions.browseMonths(due, due.plusMonths(1));
            CalendarActions.dismissOutside();
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withText(dueValue)).inRoot(isDialog()).perform(scrollTo(), click());
            onView(withText("Clear")).inRoot(isDialog()).perform(click());
            onView(withText("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
            tapOutsideCapture();
            assertTaskText(task, "Incomplete", "Start Date: " + today.format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)));
            onView(inTask(task, dueOnTask)).check(doesNotExist());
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
            onView(withText("Start Date: " + fullTaskDate(today))).inRoot(isDialog())
                    .perform(scrollTo(), click());
            CalendarActions.browseMonths(today, start);
            app.recreate();
            CalendarActions.tapDate(start);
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
            tapOutsideCapture();
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskText(task, "Completed", "Completion Date: " + date);

            chooseDate(today, yesterday);
            onView(withText(yesterdayDate)).check(matches(isDisplayed()));
            assertTaskText(earlierTask, "Incomplete", "Start Date: " + yesterdayDate);
            onView(TaskFormActions.taskCheck(earlierTask)).check(matches(not(isEnabled())));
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
            tapOutsideCapture();
            startTaskDraft(scheduled);
            chooseTaskStart(firstDay, nextDay);
            tapOutsideCapture();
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

            openUnsetDate("Due Date");
            app.moveToState(Lifecycle.State.CREATED);
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+12:00"));
            app.moveToState(Lifecycle.State.RESUMED);
            assertDateUnavailable(firstDay, firstDay);
            CalendarActions.selectDate(firstDay, nextDay);
            onView(withText("Start Date: " + fullTaskDate(nextDay))).inRoot(isDialog())
                    .check(matches(isDisplayed()));
            onView(withText("Due Date: " + fullTaskDate(nextDay))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            tapOutsideCapture();

            String date = nextDay.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
            assertTaskText(task, "Incomplete", "Start Date: " + date);
            onView(withContentDescription("Previous day")).perform(click());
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
            tapOutsideCapture();
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));

            openTaskEditor(task);
            openUnsetDate("Completion Date");
            assertDateUnavailable(today, scheduled);
            assertDateUnavailable(scheduled, start.minusDays(1));
            CalendarActions.selectDate(start.minusDays(1), completion);
            onView(withText("Completion Date: " + fullTaskDate(completion))).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            saveTaskEdit();
            onView(withText(task)).check(doesNotExist());

            chooseDate(today, start.plusDays(1));
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(start.plusDays(1), completion);
            assertTaskText(task, "Completed", "Completion Date: " + completion.format(dateFormat));
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(completion, today);
            assertTaskText(task, "Incomplete", "Start Date: " + start.format(dateFormat));
            chooseDate(today, scheduled);
            onView(withText(task)).check(doesNotExist());

            chooseDate(scheduled, today);
            openTaskEditor(task);
            chooseTaskStart(start, scheduled);
            saveTaskEdit();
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
            openUnsetDate("Due Date");
            assertDateUnavailable(today, today.minusDays(1));
            CalendarActions.selectDate(today.minusDays(1), today);
            tapOutsideCapture();
            assertTaskText(task, "Incomplete", dueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));

            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskText(task, "Completed", dueDate);
            onView(inTask(task, "Due today")).check(doesNotExist());

            openTaskEditor(task);
            chooseTaskStart(today, today.plusDays(1));
            tapSaveAndReturn();
            onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));
            chooseTaskStart(today.plusDays(1), today);
            clearTaskDate("Due Date", today);
            saveTaskEdit();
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
            tapOutsideCapture();
            assertTaskText(task, "Overdue", initialDueDate);
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskText(task, "Completed Late", initialDueDate);
            openTaskEditor(task);
            chooseTaskCompletion(LocalDate.now(), saturday);
            saveTaskEdit();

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
            openTaskEditor(task);
            chooseTaskDue(thursday, wednesday, sunday);
            saveTaskEdit();
            assertTaskText(task, "Completed", completionDate);
            chooseDate(saturday, friday);
            assertTaskText(task, "Incomplete", correctedDueDate);
            chooseDate(friday, sunday);
            assertTaskText(task, "Completed", correctedDueDate);
            onView(inTask(task, completionDate)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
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
            tapOutsideCapture();
            chooseDate(today, due);
            assertTaskText(task, "Incomplete", dueDate);
            onView(inTask(task, "Due today")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(TaskFormActions.taskCheck(task)).check(matches(not(isEnabled())));

            openDestination("Today");
            onView(TaskFormActions.taskCheck(task)).perform(scrollTo(), click());
            assertTaskText(task, "Completed", completionDate);
            chooseDate(today, today.plusDays(1));
            onView(withText(task)).check(doesNotExist());
            chooseDate(today.plusDays(1), due);
            assertTaskText(task, "Completed", dueDate);
            onView(inTask(task, completionDate)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(inTask(task, "Due today")).check(doesNotExist());
        }
    }

    @Test
    public void correctedCompletionDateWithoutDueDateUpdatesDailyAndWeeklyReviews() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String date = yesterday.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
        String task = "Unfinished carryover " + UUID.randomUUID();
        String correctedTitle = "Corrected " + task;

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(today, yesterday);
            tapOutsideCapture();
            assertTaskText(task, "Incomplete", "Start Date: " + date);

            openTaskEditor(task);
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            replaceTaskTitle(correctedTitle);
            onView(withText("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
            chooseTaskCompletion(null, yesterday);
            saveTaskEdit();

            onView(withText(task)).check(doesNotExist());
            onView(withText(correctedTitle)).check(doesNotExist());
            chooseDate(today, yesterday);
            assertTaskText(correctedTitle, "Completed", "Completion Date: " + date);
            onView(withText(task)).check(doesNotExist());
            openWeeklyReviewFor(yesterday);
            assertTaskText(correctedTitle, "Completed", "Completion Date: " + date);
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
            onView(inTask(task, "Completed")).perform(scrollTo()).check(matches(isDisplayed()));

            openTaskEditor(task);
            onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
            onView(withText("Done")).inRoot(isDialog()).check(doesNotExist());
            onView(withText("Cancel")).inRoot(isDialog()).check(doesNotExist());
            clearTaskDate("Completion Date", today);
            replaceTaskTitle("   ");
            tapSaveAndReturn();
            onView(withId(R.id.task_title)).inRoot(isDialog())
                    .check(matches(hasErrorText("Enter a task title")));
            onView(withText("Completion Date: Not set")).inRoot(isDialog())
                    .perform(scrollTo()).check(matches(isDisplayed()));

            replaceTaskTitle(renamed);
            saveTaskEdit();
            onView(withId(R.id.task_title)).check(doesNotExist());
            onView(inTask(renamed, "Incomplete")).perform(scrollTo()).check(matches(isDisplayed()));
            app.recreate();
            onView(inTask(renamed, "Incomplete")).perform(scrollTo()).check(matches(isDisplayed()));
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

            onView(withText(task)).perform(scrollTo(), longClick());
            onView(withText("1 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("Delete")).perform(scrollTo(), click());
            onView(withText("Delete task?")).inRoot(isDialog()).check(matches(isDisplayed()));
            pressBack();
            onView(withText(task)).check(matches(isDisplayed()));

            onView(withText("Delete")).perform(scrollTo(), click());
            onView(withText("Delete")).inRoot(isDialog()).perform(click());
            onView(withText(task)).check(doesNotExist());
            chooseDate(today, yesterday);
            onView(withText(task)).check(doesNotExist());
            openWeeklyReviewFor(yesterday);
            onView(withText(task)).check(doesNotExist());
        }
    }

    @Test
    public void batchDeletionKeepsSelectionOnCancelAndClearsItWhenLeavingTheDay() {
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

            onView(withText(first)).perform(scrollTo());
            AtomicInteger entryPosition = new AtomicInteger();
            onView(withText("Daily Entry")).check((view, missing) -> entryPosition.set(positionOnScreen(view)));
            onView(withText(first)).perform(longClick());
            onView(withText("Daily Entry")).check((view, missing) ->
                    assertEquals(entryPosition.get(), positionOnScreen(view)));
            onView(withText("1 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withContentDescription("Exit selection")).perform(click());
            onView(withText("1 selected")).check(doesNotExist());

            onView(withText(first)).perform(scrollTo(), longClick());
            onView(withContentDescription("Previous day")).perform(click());
            onView(withText("1 selected")).check(doesNotExist());
            onView(withText(first)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withText(first)).perform(longClick());
            onView(withText(second)).perform(scrollTo(), click());
            onView(withText(keep)).perform(scrollTo(), click(), click());
            onView(withText("Daily Entry")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("2 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("Delete")).perform(scrollTo(), click());
            onView(withText("Delete 2 tasks?")).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText("Cancel")).inRoot(isDialog()).perform(click());
            onView(withText("2 selected")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(first)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText(second)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("Delete")).perform(scrollTo(), click());
            onView(withText("Delete")).inRoot(isDialog()).perform(click());
            onView(withText("2 selected")).check(doesNotExist());
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withContentDescription("Next day")).perform(click());
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));

            onView(withContentDescription("Previous day")).perform(click());
            openWeeklyReviewFor(yesterday);
            onView(withText(first)).check(doesNotExist());
            onView(withText(second)).check(doesNotExist());
            onView(withText(keep)).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    private int positionOnScreen(View view) {
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return position[1];
    }

    private void openWeeklyReviewFor(LocalDate day) {
        openDestination("Weekly Entry");
        onView(withReviewDate(day)).perform(click());
    }

    private void assertTaskText(String title, String status, String taskDate) {
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(inTask(title, status)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(inTask(title, taskDate)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private void openUnsetDate(String field) {
        onView(withText(field + ": Not set")).inRoot(isDialog()).perform(scrollTo(), click());
    }

    private void assertDateUnavailable(LocalDate source, LocalDate invalid) {
        CalendarActions.browseMonths(source, invalid);
        CalendarActions.dateCell(invalid).perform(scrollTo()).check(matches(not(isEnabled())));
    }

}
