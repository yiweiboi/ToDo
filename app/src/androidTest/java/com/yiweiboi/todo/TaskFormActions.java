package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.calendarLocale;
import static com.yiweiboi.todo.CalendarActions.selectAndConfirm;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

final class TaskFormActions {
    private TaskFormActions() {}

    static void startTaskDraft(String title) {
        onView(withText("Add")).perform(scrollTo(), click());
        onView(withId(R.id.task_title)).inRoot(isDialog())
                .perform(replaceText(title), closeSoftKeyboard());
    }

    static void chooseTaskStart(LocalDate current, LocalDate target) {
        onView(withText("Start Date: " + fullTaskDate(current))).inRoot(isDialog())
                .perform(scrollTo(), click());
        selectAndConfirm(current, target);
    }

    static void chooseTaskDue(LocalDate current, LocalDate start, LocalDate target) {
        String value = current == null ? "Not set" : fullTaskDate(current);
        onView(withText("Due Date: " + value)).inRoot(isDialog()).perform(scrollTo(), click());
        selectAndConfirm(current == null ? start : current, target);
    }

    static void addTask() {
        onView(withText("Add")).inRoot(isDialog()).perform(click());
    }

    static String fullTaskDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(calendarLocale()));
    }
}
