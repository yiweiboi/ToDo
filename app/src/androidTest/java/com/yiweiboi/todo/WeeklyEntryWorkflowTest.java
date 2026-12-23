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
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.TaskFormActions.addTask;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.openTaskForm;
import static org.hamcrest.Matchers.allOf;

import android.widget.DatePicker;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class WeeklyEntryWorkflowTest {
    @Test
    public void pastWeekAutosavesAcrossDaysAndRelaunchButMondayStartsANewEntry() {
        LocalDate sunday = LocalDate.now().minusWeeks(5)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        String reflection = "Reviewed the week.\n\nPlans: " + UUID.randomUUID();
        String nextReflection = "Started a new week.\n\nFocus: " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            chooseDate(LocalDate.now(), sunday);
            openWeek();
            onView(isAssignableFrom(EditText.class)).perform(replaceText(reflection), closeSoftKeyboard());

            tap("Back");
            chooseDate(sunday, sunday.minusDays(6));
            openWeek();
            onView(isAssignableFrom(EditText.class)).check(matches(withText(reflection)));

            tap("Back");
            chooseDate(sunday.minusDays(6), sunday.plusDays(1));
            openWeek();
            onView(withText(reflection)).check(doesNotExist());
            onView(isAssignableFrom(EditText.class)).perform(replaceText(nextReflection));
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            chooseDate(LocalDate.now(), sunday.plusDays(1));
            openWeek();
            onView(isAssignableFrom(EditText.class)).check(matches(withText(nextReflection)));
            tap("Back");
            chooseDate(sunday.plusDays(1), sunday);
            openWeek();
            onView(isAssignableFrom(EditText.class)).check(matches(withText(reflection)));
        }
    }

    @Test
    public void weekShowsDailyEntryAndHistoricalTaskStatusWhileEditing() {
        LocalDate sunday = LocalDate.now().with(TemporalAdjusters.previous(DayOfWeek.SUNDAY));
        LocalDate wednesday = sunday.minusDays(4);
        LocalDate thursday = sunday.minusDays(3);
        LocalDate friday = sunday.minusDays(2);
        LocalDate saturday = sunday.minusDays(1);
        DateTimeFormatter dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
        String task = "Weekly deadline " + UUID.randomUUID();
        String dailyEntry = "Started preparing for the trip.\n\nNeed a smaller bag.";
        String reflection = "Reviewing what I finished this week.";
        String startDate = "Start Date: " + wednesday.format(dates);
        String dueDate = "Due Date: " + thursday.format(dates);
        String completionDate = "Completion Date: " + saturday.format(dates);

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openTaskForm(task);
            chooseTaskStart(LocalDate.now(), wednesday);
            chooseTaskDue(null, wednesday, thursday);
            addTask();
            taskText(task, "Edit dates").perform(scrollTo(), click());
            pickTaskDate("Set Completion Date", saturday);
            onView(withText("Save")).inRoot(isDialog()).perform(click());

            chooseDate(LocalDate.now(), wednesday);
            tap("Daily Entry");
            onView(isAssignableFrom(EditText.class)).inRoot(isDialog())
                    .perform(replaceText(dailyEntry), closeSoftKeyboard());
            onView(withText("Done")).inRoot(isDialog()).perform(click());
            onView(withText(dailyEntry)).perform(scrollTo()).check(matches(isDisplayed()));
            openWeek();
            onView(isAssignableFrom(EditText.class)).perform(replaceText(reflection), closeSoftKeyboard());
            onView(withText(dailyEntry)).check(doesNotExist());

            toggleDay("Show", wednesday);
            onView(withText(dailyEntry)).perform(scrollTo()).check(matches(isDisplayed()));
            assertTask(task, "Incomplete", startDate);
            taskText(task, "Due today").check(doesNotExist());
            toggleDay("Hide", wednesday);
            onView(withText(dailyEntry)).check(doesNotExist());

            toggleDay("Show", thursday);
            assertTask(task, "Incomplete", dueDate);
            taskText(task, "Due today").perform(scrollTo()).check(matches(isDisplayed()));
            toggleDay("Hide", thursday);

            toggleDay("Show", friday);
            assertTask(task, "Overdue", dueDate);
            taskText(task, completionDate).check(doesNotExist());
            toggleDay("Hide", friday);

            toggleDay("Show", saturday);
            assertTask(task, "Completed Late", completionDate);
            onView(isAssignableFrom(EditText.class)).check(matches(allOf(isDisplayed(), withText(reflection))));
            toggleDay("Hide", saturday);
            toggleDay("Show", sunday);
            onView(withText(task)).check(doesNotExist());

            tap("Back");
            chooseDate(wednesday, saturday);
            taskText(task, "Edit dates").perform(scrollTo(), click());
            pickTaskDate(dueDate, sunday);
            onView(withText("Save")).inRoot(isDialog()).perform(click());

            openWeek();
            toggleDay("Show", friday);
            assertTask(task, "Incomplete", "Due Date: " + sunday.format(dates));
            toggleDay("Hide", friday);
            toggleDay("Show", sunday);
            assertTask(task, "Completed", completionDate);
            taskText(task, "Due Date: " + sunday.format(dates)).perform(scrollTo())
                    .check(matches(isDisplayed()));
        }
    }

    private void toggleDay(String action, LocalDate day) {
        tap(action + " " + day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)));
    }

    private void pickTaskDate(String control, LocalDate date) {
        onView(withText(control)).inRoot(isDialog()).perform(scrollTo(), click());
        confirmDate(date);
    }

    private void assertTask(String title, String status, String dateMarker) {
        taskText(title, status).perform(scrollTo()).check(matches(isDisplayed()));
        taskText(title, dateMarker).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private ViewInteraction taskText(String title, String text) {
        return onView(allOf(withText(text), isDescendantOfA(allOf(withId(R.id.task_row),
                hasDescendant(withText(title))))));
    }

    private void confirmDate(LocalDate date) {
        onView(isAssignableFrom(DatePicker.class)).inRoot(isDialog())
                .perform(setDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth()));
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private void openWeek() {
        openDestination("Weekly Entry");
    }

    private void tap(String text) {
        onView(withText(text)).perform(scrollTo(), click());
    }
}
