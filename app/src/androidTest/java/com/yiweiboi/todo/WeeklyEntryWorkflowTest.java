package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isLeftOf;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isClickable;
import static androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.NavigationActions.withReviewDate;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskCompletion;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.openTaskEditor;
import static com.yiweiboi.todo.TaskFormActions.saveTaskEdit;
import static com.yiweiboi.todo.TaskFormActions.startTaskDraft;
import static com.yiweiboi.todo.TaskFormActions.tapOutsideCapture;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class WeeklyEntryWorkflowTest {
    @Test
    public void pastWeekAutosavesAcrossDaysAndRelaunchButMondayStartsANewEntry() {
        LocalDate sunday = LocalDate.now().minusWeeks(5)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        String opening = "Reviewed the week.";
        String reflection = opening + "\n\nPlans: " + UUID.randomUUID();
        String nextReflection = "Started a new week.\n\nFocus: " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            chooseDate(LocalDate.now(), sunday);
            openWeek();
            for (LocalDate day = sunday.minusDays(6); day.isBefore(sunday); day = day.plusDays(1)) {
                reviewDate(day).check(matches(isCompletelyDisplayed()))
                        .check(isLeftOf(withReviewDate(day.plusDays(1))));
            }
            reviewDate(sunday).check(matches(allOf(isCompletelyDisplayed(), isSelected())));
            reviewDate(sunday.minusDays(7)).check(doesNotExist());
            reviewDate(sunday.plusDays(1)).check(doesNotExist());
            onView(withText("No Daily Entry for this day.")).perform(scrollTo())
                    .check(matches(isDisplayed()));
            onView(withText("No tasks for this day.")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(isAssignableFrom(EditText.class)).perform(scrollTo(), click(), replaceText(opening));
            selectReviewDate(sunday.minusDays(6));
            reviewDate(sunday).check(matches(not(isSelected())));
            onView(isAssignableFrom(EditText.class))
                    .check(matches(allOf(isDisplayed(), hasFocus(), withText(opening))))
                    .perform(replaceText(reflection), closeSoftKeyboard());

            goBack();
            chooseDate(sunday, sunday.minusDays(6));
            openWeek();
            onView(isAssignableFrom(EditText.class)).check(matches(withText(reflection)));

            goBack();
            chooseDate(sunday.minusDays(6), sunday.plusDays(1));
            openWeek();
            reviewDate(sunday.plusDays(1)).check(matches(isSelected()));
            reviewDate(sunday).check(doesNotExist());
            onView(withText(reflection)).check(doesNotExist());
            onView(isAssignableFrom(EditText.class)).perform(replaceText(nextReflection));
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            chooseDate(LocalDate.now(), sunday.plusDays(1));
            openWeek();
            onView(isAssignableFrom(EditText.class)).check(matches(withText(nextReflection)));
            goBack();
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
        String task = "Weekly deadline " + UUID.randomUUID();
        String dailyEntry = "Started preparing for the trip.\n\nNeed a smaller bag.";
        String reflection = "Reviewing what I finished this week.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            startTaskDraft(task);
            chooseTaskStart(LocalDate.now(), wednesday);
            chooseTaskDue(null, wednesday, thursday);
            tapOutsideCapture();
            openTaskEditor(task);
            chooseTaskCompletion(null, saturday);
            saveTaskEdit();

            chooseDate(LocalDate.now(), wednesday);
            tap("Daily Entry");
            onView(isAssignableFrom(EditText.class)).inRoot(isDialog())
                    .perform(replaceText(dailyEntry), closeSoftKeyboard());
            EditorActions.saveAndReturn();
            onView(withText(dailyEntry)).check(matches(isDisplayed()));
            openWeek();
            reviewDate(wednesday).check(matches(isSelected()));
            onView(isAssignableFrom(EditText.class)).perform(replaceText(reflection), closeSoftKeyboard());

            onView(withText(dailyEntry)).perform(scrollTo())
                    .check(matches(allOf(isDisplayed(), not(isClickable()))));
            assertTaskStatus(task, "Incomplete");
            onView(withContentDescription("Task options")).check(doesNotExist());
            onView(TaskFormActions.taskCheck(task)).check(matches(not(isEnabled())));
            taskText(task, "Due today").check(doesNotExist());

            selectReviewDate(thursday);
            onView(withText(dailyEntry)).check(doesNotExist());
            assertTaskStatus(task, "Incomplete");
            taskText(task, "Due today").perform(scrollTo()).check(matches(isDisplayed()));

            selectReviewDate(friday);
            assertTaskStatus(task, "Overdue");

            selectReviewDate(saturday);
            assertTaskStatus(task, "Completed Late");
            onView(isAssignableFrom(EditText.class)).check(matches(allOf(isDisplayed(), withText(reflection))));
            selectReviewDate(sunday);
            onView(withText(task)).check(doesNotExist());

            goBack();
            chooseDate(wednesday, saturday);
            openTaskEditor(task);
            chooseTaskDue(thursday, wednesday, sunday);
            saveTaskEdit();

            openWeek();
            reviewDate(saturday).check(matches(isSelected()));
            selectReviewDate(friday);
            assertTaskStatus(task, "Incomplete");
            selectReviewDate(sunday);
            assertTaskStatus(task, "Completed");
        }
    }

    private void selectReviewDate(LocalDate day) {
        reviewDate(day).perform(scrollTo(), click()).check(matches(isSelected()));
    }

    private void assertTaskStatus(String title, String status) {
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(TaskFormActions.taskCheck(title)).perform(scrollTo())
                .check(matches(allOf(not(isEnabled()), status.startsWith("Completed")
                        ? isChecked() : not(isChecked()))));
        if (!status.equals("Incomplete")) {
            taskText(title, status).perform(scrollTo()).check(matches(isDisplayed()));
        }
    }

    private ViewInteraction taskText(String title, String text) {
        return onView(allOf(withText(text), isDescendantOfA(allOf(withId(R.id.task_row),
                hasDescendant(withText(title))))));
    }

    private void openWeek() {
        openDestination("Weekly Entry");
    }

    private ViewInteraction reviewDate(LocalDate day) {
        return onView(withReviewDate(day));
    }

    private void tap(String text) {
        onView(withText(text)).perform(scrollTo(), click());
    }

    private void goBack() {
        onView(withContentDescription("Back")).perform(scrollTo(), click());
    }
}
