package com.yiweiboi.todo;

import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isAbove;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.NavigationActions.withReviewDate;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskCompletion;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.openTaskEditor;
import static com.yiweiboi.todo.TaskFormActions.saveTaskEdit;
import static com.yiweiboi.todo.TaskFormActions.startTaskDraft;
import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.fail;

import android.app.UiAutomation;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import java.util.function.Predicate;

@RunWith(AndroidJUnit4.class)
public class BackupWorkflowTest {
    @Test
    public void restoresTaskHistoryAndBothEntriesOnAnEmptyInstallation() throws Exception {
        LocalDate completion = LocalDate.now().with(TemporalAdjusters.previous(DayOfWeek.SATURDAY));
        LocalDate start = completion.minusDays(3);
        LocalDate due = completion.minusDays(2);
        String task = "Send the application";
        String completedLast = "File the confirmation";
        String unfinished = "Pack lunch";
        String deletedFirst = "Old reminder";
        String deletedSecond = "Duplicate reminder";
        String daily = "Sent the application.\n\nRésumé attached.";
        String weekly = "This week\n\nMade time to reflect.";
        String filename = "todo-test-" + UUID.randomUUID() + ".json";
        Context context = getInstrumentation().getTargetContext();
        Path databaseDirectory = context.getDatabasePath("todo.db").toPath().getParent();
        Path testDirectory = Files.createTempDirectory(context.getCacheDir().toPath(), "backup-test-");
        Path original = testDirectory.resolve("original");
        if (Files.exists(databaseDirectory)) {
            Files.move(databaseDirectory, original);
        }

        try {
            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                addTask(completedLast, start, due);
                addTask(task, start, due);
                openTaskEditor(task);
                chooseTaskCompletion(null, completion);
                saveTaskEdit();
                openTaskEditor(completedLast);
                chooseTaskCompletion(null, completion);
                saveTaskEdit();
                addTask(unfinished, start, null);
                addTask(deletedFirst, start, null);
                addTask(deletedSecond, start, null);
                onView(withText(deletedFirst)).perform(scrollTo(), longClick());
                tap(deletedSecond);
                onView(withContentDescription("Selection options")).perform(scrollTo(), click());
                onView(withText("Delete")).perform(click());
                onView(withText("Confirm Delete")).inRoot(isDialog()).perform(click());
                chooseDate(LocalDate.now(), completion);
                tap("Daily Entry");
                onView(isAssignableFrom(EditText.class)).inRoot(isDialog())
                        .perform(replaceText(daily), closeSoftKeyboard());
                EditorActions.saveAndReturn();
                openDestination("Weekly Entry");
                onView(isAssignableFrom(EditText.class)).perform(replaceText(weekly), closeSoftKeyboard());
                tap("Back");
                openBackupAction("Export backup");
                openDownloads();
                Bundle name = new Bundle();
                name.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, filename);
                waitForNode("backup filename editor", node -> node.isEditable()
                        && node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, name));
                clickExternalText("Save");
                waitForText("Backup exported.");
                onView(withText("OK")).inRoot(isDialog()).perform(click());
                tap("Back");
                onView(withText(CalendarActions.dayHeading(completion))).check(matches(isDisplayed()));
            }

            clearFixtureDatabase(context, databaseDirectory);
            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                onView(withText("No tasks for this day.")).perform(scrollTo()).check(matches(isDisplayed()));
                openBackupAction("Restore backup");
                openDownloads();
                clickExternalText(filename);
                waitForText("Backup restored.");
                onView(withText("OK")).inRoot(isDialog()).perform(click());
            }

            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                chooseDate(LocalDate.now(), completion);
                onView(withText(unfinished)).check(isAbove(withText(completedLast)));
                onView(withText(completedLast)).check(isAbove(withText(task)));
                assertTaskText(task, "Completed Late");
                TaskFormActions.openTaskEditor(task);
                assertEditorDate("Start Date: ", start);
                assertEditorDate("Due Date: ", due);
                assertEditorDate("Completion Date: ", completion);
                EditorActions.saveAndReturn();
                onView(TaskFormActions.taskCheck(unfinished)).perform(scrollTo()).check(matches(not(isChecked())));
                onView(withText(deletedFirst)).check(doesNotExist());
                onView(withText(deletedSecond)).check(doesNotExist());
                TaskFormActions.openTaskEditor(unfinished);
                onView(withContentDescription("Due Date: Not set")).inRoot(isDialog()).check(matches(isDisplayed()));
                EditorActions.saveAndReturn();
                onView(withText(daily)).perform(scrollTo()).check(matches(isDisplayed()));
                chooseDate(completion, completion.minusDays(1));
                assertTaskText(task, "Overdue");
                openDestination("Weekly Entry");
                onView(isAssignableFrom(EditText.class)).check(matches(withText(weekly)));
                onView(withReviewDate(completion)).perform(click());
                assertTaskText(task, "Completed Late");
                onView(TaskFormActions.taskCheck(unfinished)).perform(scrollTo()).check(matches(not(isChecked())));
                onView(withText(daily)).perform(scrollTo()).check(matches(isDisplayed()));
            }
        } finally {
            clearFixtureDatabase(context, databaseDirectory);
            if (Files.exists(original)) {
                Files.move(original, databaseDirectory);
            }
            Files.delete(testDirectory);
            try (var ignored = getInstrumentation().getUiAutomation().executeShellCommand(
                    "rm -f /sdcard/Download/" + filename)) {
                // The file picker saves the exported fixture outside the app database.
            }
        }
    }

    private void clearFixtureDatabase(Context context, Path directory) throws Exception {
        if (Files.exists(directory)) {
            context.deleteDatabase("todo.db");
            Files.delete(directory);
        }
    }

    private void openBackupAction(String action) {
        openDestination("Backup");
        tap(action);
    }

    private void addTask(String title, LocalDate start, LocalDate due) {
        startTaskDraft(title);
        chooseTaskStart(LocalDate.now(), start);
        if (due != null) {
            chooseTaskDue(null, start, due);
        }
        TaskFormActions.tapOutsideCapture();
    }

    private void assertEditorDate(String label, LocalDate date) {
        onView(withContentDescription(label + TaskFormActions.fullTaskDate(date))).inRoot(isDialog())
                .perform(scrollTo()).check(matches(isDisplayed()));
    }

    private void assertTaskText(String title, String text) {
        taskText(title, text).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private ViewInteraction taskText(String title, String text) {
        return onView(allOf(withText(text), isDescendantOfA(allOf(withId(R.id.task_row),
                hasDescendant(withText(title))))));
    }


    private void tap(String text) {
        onView(withText(text)).perform(scrollTo(), click());
    }

    private void openDownloads() {
        waitForNode("file picker locations", node -> node.getContentDescription() != null
                && "Show roots".contentEquals(node.getContentDescription()) && clickAncestor(node));
        clickExternalText("Downloads");
    }

    private void clickExternalText(String text) {
        waitForNode(text, node -> node.getText() != null
                && text.equalsIgnoreCase(node.getText().toString()) && clickAncestor(node));
    }

    private boolean clickAncestor(AccessibilityNodeInfo node) {
        for (AccessibilityNodeInfo item = node; item != null; item = item.getParent()) {
            if (item.isClickable() && item.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true;
            }
        }
        return false;
    }

    private void waitForText(String text) {
        waitForNode(text, node -> hasText(node, text));
    }

    private boolean hasText(AccessibilityNodeInfo node, String text) {
        return node.getText() != null && text.contentEquals(node.getText());
    }

    private void waitForNode(String description, Predicate<AccessibilityNodeInfo> action) {
        UiAutomation automation = getInstrumentation().getUiAutomation();
        long deadline = SystemClock.uptimeMillis() + 10_000;
        do {
            if (visit(automation.getRootInActiveWindow(), action)) {
                return;
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Could not find " + description);
    }

    private boolean visit(AccessibilityNodeInfo node, Predicate<AccessibilityNodeInfo> action) {
        if (node == null) {
            return false;
        }
        if (action.test(node)) {
            return true;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (visit(node.getChild(i), action)) {
                return true;
            }
        }
        return false;
    }
}
