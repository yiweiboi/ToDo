package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.PositionAssertions.isAbove;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static com.yiweiboi.todo.NavigationActions.withReviewDate;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskCompletion;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskDue;
import static com.yiweiboi.todo.TaskFormActions.chooseTaskStart;
import static com.yiweiboi.todo.TaskFormActions.clearTaskDate;
import static com.yiweiboi.todo.TaskFormActions.inTask;
import static com.yiweiboi.todo.TaskFormActions.openTaskEditor;
import static com.yiweiboi.todo.TaskFormActions.replaceTaskTitle;
import static com.yiweiboi.todo.TaskFormActions.saveTaskEdit;
import static com.yiweiboi.todo.TaskFormActions.startTaskDraft;
import static com.yiweiboi.todo.TaskFormActions.tapOutsideCapture;
import static com.yiweiboi.todo.TaskFormActions.taskCheck;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.net.Uri;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class TaskOrderingWorkflowTest {
    @Test
    public void editorCanPinAndUnpinATaskAcrossActivityRecreation() {
        String suffix = " " + UUID.randomUUID().toString().substring(0, 8);
        String older = "Older task" + suffix;
        String newer = "Newer task" + suffix;
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            add(older);
            add(newer);
            assertOrder(newer, older);

            openTaskEditor(older);
            EditorActions.chooseOptionAndReturn(R.string.pin_task);
            onView(withId(R.id.task_title)).check(doesNotExist());
            app.recreate();
            assertOrder(older, newer);
            var pinnedRow = allOf(withId(R.id.task_row), hasDescendant(withText(older)));
            onView(pinnedRow).check(matches(hasDescendant(withContentDescription(R.string.task_pinned))));

            openTaskEditor(older);
            EditorActions.chooseOptionAndReturn(R.string.unpin_task);
            assertOrder(newer, older);
            onView(pinnedRow).check(matches(not(hasDescendant(withContentDescription(R.string.task_pinned)))));
        }
    }

    @Test
    public void undoingCompletionRestoresPinsFromTheListAndEditor() {
        String suffix = " " + UUID.randomUUID().toString().substring(0, 8);
        String checked = "Checked task" + suffix;
        String edited = "Edited task" + suffix;
        var pin = hasDescendant(withContentDescription(R.string.task_pinned));
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            for (String task : new String[]{checked, edited}) {
                add(task);
                openTaskEditor(task);
                EditorActions.chooseOptionAndReturn(R.string.pin_task);
                onView(allOf(withId(R.id.task_row), hasDescendant(withText(task)))).check(matches(pin));
            }

            openTaskEditor(edited);
            chooseTaskCompletion(null, LocalDate.now());
            saveTaskEdit();
            toggle(checked);
            app.recreate();
            for (String task : new String[]{checked, edited}) {
                onView(taskCheck(task)).check(matches(isChecked()));
                onView(allOf(withId(R.id.task_row), hasDescendant(withText(task)))).check(matches(not(pin)));
            }

            openTaskEditor(edited);
            clearTaskDate("Completion Date", LocalDate.now());
            saveTaskEdit();
            onView(taskCheck(edited)).check(matches(not(isChecked())));
            onView(allOf(withId(R.id.task_row), hasDescendant(withText(edited)))).check(matches(pin));

            toggle(checked);
            onView(taskCheck(checked)).check(matches(not(isChecked())));
            onView(allOf(withId(R.id.task_row), hasDescendant(withText(checked)))).check(matches(pin));
        }
    }

    @Test
    public void dailyListKeepsUnfinishedOrderAndRemembersLatestCompletions() {
        String suffix = " " + UUID.randomUUID().toString().substring(0, 8);
        String checkedLast = "Added first" + suffix;
        String unfinishedFirst = "Unfinished first" + suffix;
        String checkedFirst = "Added third" + suffix;
        String unfinishedLast = "Unfinished last" + suffix;
        String renamed = "Renamed task" + suffix;

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            add(checkedLast);
            add(unfinishedLast);
            add(checkedFirst);
            add(unfinishedFirst);
            toggle(checkedLast);
            toggle(checkedFirst);
            assertOrder(unfinishedFirst, unfinishedLast, checkedFirst, checkedLast);

            toggle(checkedLast);
            onView(taskCheck(checkedLast)).check(matches(not(isChecked())));
            assertOrder(unfinishedFirst, unfinishedLast, checkedLast, checkedFirst);

            toggle(checkedLast);
            assertOrder(unfinishedFirst, unfinishedLast, checkedLast, checkedFirst);
            openTaskEditor(checkedFirst);
            replaceTaskTitle(renamed);
            saveTaskEdit();
            assertOrder(unfinishedFirst, unfinishedLast, checkedLast, renamed);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertOrder(unfinishedFirst, unfinishedLast, checkedLast, renamed);
        }
    }

    @Test
    public void weeklyReviewSortsByCompletionDateAndReflectsDateCorrections() {
        LocalDate today = LocalDate.now();
        LocalDate sunday = today.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY));
        LocalDate saturday = sunday.minusDays(1);
        String suffix = " " + UUID.randomUUID().toString().substring(0, 8);
        String moved = "Corrected completion" + suffix;
        String latest = "Sunday completion" + suffix;
        String earlier = "Saturday completion" + suffix;
        String unfinished = "Still unfinished" + suffix;

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            addForWeekend(moved, today, saturday, sunday);
            addForWeekend(latest, today, saturday, sunday);
            addForWeekend(earlier, today, saturday, sunday);
            addForWeekend(unfinished, today, saturday, sunday);
            chooseDate(today, sunday);
            setCompletion(latest, null, sunday);
            setCompletion(earlier, null, saturday);
            setCompletion(moved, null, saturday);

            openDestination("Weekly Entry");
            assertOrder(unfinished, latest, moved, earlier);
            onView(withReviewDate(saturday)).perform(click());
            assertOrder(unfinished, latest, moved, earlier);
            onView(inTask(latest, "Completed")).check(doesNotExist());

            onView(withContentDescription("Back")).perform(scrollTo(), click());
            setCompletion(moved, saturday, sunday);
            openDestination("Weekly Entry");
            assertOrder(unfinished, moved, latest, earlier);
            onView(withReviewDate(saturday)).perform(click());
            assertOrder(unfinished, latest, moved, earlier);
            onView(inTask(moved, "Completed")).check(doesNotExist());
        }
    }

    @Test
    public void legacyBackupUsesStableOrderAndRoundTripKeepsNewCompletions() throws Exception {
        Context context = getInstrumentation().getTargetContext();
        Path fixture = Files.createTempDirectory(context.getCacheDir().toPath(), "task-order-");
        Path database = context.getDatabasePath("todo.db").toPath();
        Path original = fixture.resolve("original");
        Path legacy = fixture.resolve("legacy.json");
        Path exported = fixture.resolve("exported.json");
        LocalDate today = LocalDate.now();
        if (Files.exists(database.getParent())) {
            Files.move(database.getParent(), original);
        }
        try {
            Files.write(legacy, String.format("""
                    {"format":"todo-backup-1","tasks":[
                      {"id":2,"title":"Legacy higher ID","start_date":"%1$s","due_date":null,"completion_date":"%1$s"},
                      {"id":1,"title":"Legacy lower ID","start_date":"%1$s","due_date":null,"completion_date":"%1$s"}
                    ],"daily_entries":[],"weekly_entries":[]}
                    """, today).getBytes(StandardCharsets.UTF_8));
            assertTrue(TodoBackup.restoreFrom(context, Uri.fromFile(legacy.toFile())));
            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                assertOrder("Legacy higher ID", "Legacy lower ID");
                toggle("Legacy higher ID");
                toggle("Legacy higher ID");
                toggle("Legacy lower ID");
                toggle("Legacy lower ID");
                assertOrder("Legacy lower ID", "Legacy higher ID");
            }

            TodoBackup.exportTo(context, Uri.fromFile(exported.toFile()));
            assertTrue(context.deleteDatabase("todo.db"));
            assertTrue(TodoBackup.restoreFrom(context, Uri.fromFile(exported.toFile())));
            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                assertOrder("Legacy lower ID", "Legacy higher ID");
                toggle("Legacy higher ID");
                toggle("Legacy higher ID");
                assertOrder("Legacy higher ID", "Legacy lower ID");
            }

            Files.write(exported, String.format("""
                    {"format":"todo-backup-1","tasks":[
                      {"id":2,"title":"Higher ID","start_date":"%1$s","due_date":null,
                       "completion_date":"%1$s","completion_order":9223372036854775806},
                      {"id":1,"title":"Lower ID","start_date":"%1$s","due_date":null,
                       "completion_date":"%1$s","completion_order":9223372036854775807}
                    ],"daily_entries":[],"weekly_entries":[]}
                    """, today).getBytes(StandardCharsets.UTF_8));
            assertTrue(context.deleteDatabase("todo.db"));
            assertTrue(TodoBackup.restoreFrom(context, Uri.fromFile(exported.toFile())));
            try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
                assertOrder("Lower ID", "Higher ID");
                toggle("Higher ID");
                toggle("Higher ID");
                toggle("Lower ID");
                toggle("Lower ID");
                assertOrder("Lower ID", "Higher ID");
            }
        } finally {
            context.deleteDatabase("todo.db");
            if (Files.exists(original)) {
                Files.deleteIfExists(database.getParent());
                Files.move(original, database.getParent());
            }
            Files.deleteIfExists(exported);
            Files.deleteIfExists(legacy);
            Files.delete(fixture);
        }
    }

    private static void assertOrder(String... titles) {
        for (int i = 0; i + 1 < titles.length; i++) {
            onView(withText(titles[i])).check(isAbove(withText(titles[i + 1])));
        }
    }

    private static void add(String title) {
        startTaskDraft(title);
        tapOutsideCapture();
    }

    private static void addForWeekend(String title, LocalDate today, LocalDate start, LocalDate due) {
        startTaskDraft(title);
        chooseTaskStart(today, start);
        chooseTaskDue(null, start, due);
        tapOutsideCapture();
    }

    private static void setCompletion(String title, LocalDate current, LocalDate date) {
        openTaskEditor(title);
        chooseTaskCompletion(current, date);
        saveTaskEdit();
    }

    private static void toggle(String title) {
        onView(taskCheck(title)).perform(scrollTo(), click());
    }
}
