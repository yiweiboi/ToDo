package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;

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
    public void tappingTheEmptyCardAndThenItsPreviewSavesBothEdits() {
        String entry = "Went for a walk.";
        String revised = entry + "\nPlanned tomorrow’s errands.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            writeDraft(openDailyEntry("Daily Entry"), "");
            saveAndReturn();
            assertPreview("No Daily Entry for this day.");
            onView(withText("Write entry")).check(doesNotExist());

            writeDraft(openDailyEntry("No Daily Entry for this day.").check(matches(withText(""))), entry);
            onView(withText("Done")).inRoot(isDialog()).check(doesNotExist());
            onView(withText("Cancel")).inRoot(isDialog()).check(doesNotExist());
            saveAndReturn();
            assertPreview(entry);
            onView(withText("Edit")).check(doesNotExist());

            writeDraft(openDailyEntry(entry).check(matches(withText(entry))), revised);
            saveAndReturn();
            assertPreview(revised);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(revised);
        }
    }

    @Test
    public void savingAPastEntryUpdatesOnlyThatDatesPreviewAcrossRelaunch() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String todayEntry = "Today I started reading a new book.";
        String pastEntry = "Yesterday I visited the library.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            writeDraft(openDailyEntry("Daily Entry"), todayEntry);
            saveAndReturn();
            chooseDate(today, yesterday);

            writeDraft(openDailyEntry("Daily Entry"), pastEntry);
            saveAndReturn();
            assertPreview(pastEntry);

            openDestination("Today");
            assertPreview(todayEntry);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(todayEntry);
            chooseDate(today, yesterday);
            assertPreview(pastEntry);
            openDailyEntry(pastEntry).check(matches(withText(pastEntry)));
            saveAndReturn();
        }
    }

    private void writeDraft(ViewInteraction editor, String text) {
        editor.perform(replaceText(text), closeSoftKeyboard());
    }

    private void assertPreview(String text) {
        onView(withText(text)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private void saveAndReturn() {
        onView(withContentDescription("Save and return")).inRoot(isDialog()).perform(click());
    }

    private ViewInteraction openDailyEntry(String cardText) {
        onView(withText(cardText)).perform(scrollTo(), click());
        return onView(isAssignableFrom(EditText.class)).inRoot(isDialog());
    }
}
