package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.clearTaskDate;
import static com.yiweiboi.todo.TaskFormActions.fullTaskDate;
import static com.yiweiboi.todo.TaskFormActions.replaceTaskTitle;
import static com.yiweiboi.todo.TaskFormActions.tapOutsideCapture;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class TaskCaptureWorkflowTest {
    @Test
    public void savesConsecutiveTasksAndResetsTheDraftAfterEachSave() {
        LocalDate today = LocalDate.now();
        String first = "First capture " + UUID.randomUUID();
        String second = "Second capture " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openCapture();
            assertFreshDraft(today);
            replaceTaskTitle(first);
            chooseTaskStart(today, today.minusDays(1));
            chooseTaskDue(null, today.minusDays(1), today.plusDays(1));
            saveAndContinue();
            assertFreshDraft(today);
            replaceTaskTitle(second);
            saveAndContinue();
            assertFreshDraft(today);
            tapOutsideCapture();

            assertSaved(first);
            assertSaved(second);
        }
    }

    @Test
    public void outsideTapSavesAValidDraftAndClosesABlankDraft() {
        String task = "Save on outside tap " + UUID.randomUUID();
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openCapture();
            replaceTaskTitle("   ");
            tapOutsideCapture();
            assertCaptureClosed();

            openCapture();
            replaceTaskTitle(task);
            tapOutsideCapture();
            assertCaptureClosed();
            app.recreate();
            assertSaved(task);
        }
    }

    @Test
    public void invalidDatesKeepTheDraftUntilTheyAreCorrected() {
        LocalDate today = LocalDate.now();
        String task = "Corrected capture " + UUID.randomUUID();

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openCapture();
            replaceTaskTitle(task);
            chooseTaskStart(today, today.minusDays(2));
            chooseTaskDue(null, today.minusDays(2), today.minusDays(1));
            chooseTaskStart(today.minusDays(2), today);

            saveAndContinue();
            assertInvalidDraft(task);
            tapOutsideCapture();
            assertInvalidDraft(task);

            clearTaskDate("Due Date", today.minusDays(1));
            tapOutsideCapture();
            assertCaptureClosed();
            assertSaved(task);
        }
    }

    private static void openCapture() {
        onView(withContentDescription("Add task")).perform(click());
    }

    private static void saveAndContinue() {
        onView(withContentDescription("Save task")).inRoot(isDialog()).perform(click());
    }

    private static void assertFreshDraft(LocalDate today) {
        onView(withId(R.id.task_title)).inRoot(isDialog())
                .check(matches(hasFocus())).check(matches(withText("")));
        onView(withContentDescription("Start Date: " + fullTaskDate(today))).inRoot(isDialog())
                .check(matches(isDisplayed()));
        onView(withContentDescription("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
    }

    private static void assertInvalidDraft(String task) {
        onView(withText("Due Date cannot be before Start Date")).inRoot(isDialog())
                .perform(scrollTo()).check(matches(isDisplayed()));
        onView(withId(R.id.task_title)).inRoot(isDialog()).check(matches(withText(task)));
    }

    private static void assertCaptureClosed() {
        onView(withId(R.id.task_title)).check(doesNotExist());
    }

    private static void assertSaved(String title) {
        onView(withText(title)).perform(scrollTo()).check(matches(isDisplayed()));
    }
}
