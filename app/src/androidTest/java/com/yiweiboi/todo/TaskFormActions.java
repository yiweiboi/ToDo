package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.calendarLocale;
import static com.yiweiboi.todo.CalendarActions.selectDate;
import static org.hamcrest.Matchers.allOf;

import android.os.SystemClock;
import android.view.View;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;

import org.hamcrest.Matcher;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

final class TaskFormActions {
    private TaskFormActions() {}

    static void startTaskDraft(String title) {
        onView(withContentDescription("Add task")).perform(click());
        replaceTaskTitle(title);
    }

    static void replaceTaskTitle(String title) {
        onView(withId(R.id.task_title)).inRoot(isDialog())
                .perform(replaceText(title), closeSoftKeyboard());
    }

    static void openTaskEditor(String title) {
        onView(inTask(title, title)).perform(scrollTo(), click());
    }

    static void chooseTaskStart(LocalDate current, LocalDate target) {
        openTaskDate("Start Date", current);
        selectDate(current, target);
    }

    static void chooseTaskDue(LocalDate current, LocalDate start, LocalDate target) {
        openTaskDate("Due Date", current);
        selectDate(current == null ? start : current, target);
    }

    static void chooseTaskCompletion(LocalDate current, LocalDate target) {
        openTaskDate("Completion Date", current);
        selectDate(current == null ? LocalDate.now() : current, target);
    }

    static void clearTaskDate(String field, LocalDate current) {
        openTaskDate(field, current);
        onView(withText("Clear")).inRoot(isDialog()).perform(click());
    }

    private static void openTaskDate(String field, LocalDate current) {
        String value = current == null ? "Not set" : fullTaskDate(current);
        onView(withText(field + ": " + value)).inRoot(isDialog()).perform(scrollTo(), click());
    }

    static void tapOutsideCapture() {
        onView(withContentDescription("Save and close task capture")).inRoot(isDialog()).perform(click());
    }

    static void tapSaveAndReturn() {
        onView(withContentDescription("Save and return")).inRoot(isDialog()).perform(click());
    }

    static void saveTaskEdit() {
        ViewAction tap = click();
        onView(withContentDescription("Save and return")).inRoot(isDialog()).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return tap.getConstraints();
            }

            @Override
            public String getDescription() {
                return "Save the task and wait for its editor to close";
            }

            @Override
            public void perform(UiController ui, View arrow) {
                View editorWindow = arrow.getRootView();
                tap.perform(ui, arrow);
                long deadline = SystemClock.uptimeMillis() + 3000;
                while (editorWindow.isAttachedToWindow() && SystemClock.uptimeMillis() < deadline) {
                    ui.loopMainThreadForAtLeast(16);
                }
                if (editorWindow.isAttachedToWindow()) {
                    throw new AssertionError("The task editor stayed open after saving");
                }
            }
        });
    }

    static Matcher<View> taskCheck(String title) {
        return allOf(withId(R.id.task_check), inTaskRow(title));
    }

    static Matcher<View> inTask(String title, String text) {
        return allOf(withText(text), inTaskRow(title));
    }

    private static Matcher<View> inTaskRow(String title) {
        return isDescendantOfA(allOf(withId(R.id.task_row), hasDescendant(withText(title))));
    }

    static String fullTaskDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(calendarLocale()));
    }
}
