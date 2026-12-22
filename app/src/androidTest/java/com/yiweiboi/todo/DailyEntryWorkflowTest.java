package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.contrib.PickerActions.setDate;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.widget.DatePicker;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;

@RunWith(AndroidJUnit4.class)
public class DailyEntryWorkflowTest {
    @Test
    public void todayEntryAutosavesParagraphsAcrossReopeningAndRelaunch() {
        String entry = "Went for a walk.\n\nPlanned tomorrow’s errands.";
        String revised = entry + "\n\nRemember to take a bag.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openEntry().perform(replaceText(entry), closeSoftKeyboard());
            closeEntry();
            openEntry().check(matches(withText(entry))).perform(replaceText(revised));
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openEntry().check(matches(withText(revised)));
            closeEntry();
        }
    }

    @Test
    public void backfilledEntryStaysWithItsDateAcrossNavigationAndRelaunch() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        String todayEntry = "Today I started reading a new book.";
        String pastEntry = "Yesterday I visited the library.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openEntry().perform(replaceText(todayEntry), closeSoftKeyboard());
            closeEntry();
            chooseDate(yesterday);
            openEntry().perform(replaceText(pastEntry), closeSoftKeyboard());
            closeEntry();

            onView(withText("Back to Today")).perform(scrollTo(), click());
            openEntry().check(matches(withText(todayEntry)));
            closeEntry();
            chooseDate(yesterday);
            openEntry().check(matches(withText(pastEntry)));
            closeEntry();
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            chooseDate(yesterday);
            openEntry().check(matches(withText(pastEntry)));
            closeEntry();
        }
    }

    private void chooseDate(LocalDate date) {
        onView(withText("Choose date")).perform(scrollTo(), click());
        onView(isAssignableFrom(DatePicker.class)).inRoot(isDialog())
                .perform(setDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth()));
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private void closeEntry() {
        onView(withText("Done")).inRoot(isDialog()).perform(click());
    }

    private ViewInteraction openEntry() {
        onView(withText("Daily Entry")).perform(scrollTo(), click());
        return onView(isAssignableFrom(EditText.class)).inRoot(isDialog());
    }
}
