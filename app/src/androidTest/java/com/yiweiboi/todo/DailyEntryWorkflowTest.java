package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.CalendarActions.chooseDate;
import static com.yiweiboi.todo.NavigationActions.openDestination;

import android.view.InputDevice;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;

@RunWith(AndroidJUnit4.class)
public class DailyEntryWorkflowTest {
    @Test
    public void cancelPreservesTheDailyEntrySavedWithDoneAcrossRelaunch() {
        String entry = "Went for a walk.\n\nPlanned tomorrow’s errands.";
        String revised = entry + "\n\nRemember to take a bag.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            writeDraft(openDailyEntry(), entry);
            tapEditorButton("Done");
            assertPreview(entry);
            writeDraft(openDailyEntry().check(matches(withText(entry))), revised);
            tapEditorButton("Cancel");
            assertPreview(entry);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(entry);
        }
    }

    @Test
    public void tappingOutsideSavesTheBackfilledDailyEntryOnItsOwnDate() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String todayEntry = "Today I started reading a new book.";
        String pastEntry = "Yesterday I visited the library.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            writeDraft(openDailyEntry(), todayEntry);
            tapEditorButton("Done");
            chooseDate(today, yesterday);

            writeDraft(openDailyEntry(), "");
            tapEditorButton("Done");
            writeDraft(openDailyEntry(), "Discard this backfill.");
            tapEditorButton("Cancel");
            assertPreview("No Daily Entry for this day.");

            ViewInteraction editor = openDailyEntry();
            writeDraft(editor, pastEntry);
            tapOutsideEditor(editor);
            assertPreview(pastEntry);

            openDestination("Today");
            assertPreview(todayEntry);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(todayEntry);
            chooseDate(today, yesterday);
            assertPreview(pastEntry);
            openDailyEntry().check(matches(withText(pastEntry)));
            tapEditorButton("Cancel");
        }
    }

    private void tapOutsideEditor(ViewInteraction editor) {
        editor.perform(new GeneralClickAction(Tap.SINGLE, view -> {
            View window = view.getRootView();
            int[] position = new int[2];
            window.getLocationOnScreen(position);
            int margin = ViewConfiguration.get(view.getContext()).getScaledWindowTouchSlop() + 1;
            float y = position[1] > 2 * margin ? position[1] - margin : position[1] + window.getHeight() + margin;
            return new float[]{position[0] + window.getWidth() / 2f, y};
        }, Press.FINGER, InputDevice.SOURCE_TOUCHSCREEN, 0));
    }

    private void writeDraft(ViewInteraction editor, String text) {
        editor.perform(replaceText(text), closeSoftKeyboard());
    }

    private void assertPreview(String text) {
        onView(withText(text)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private void tapEditorButton(String text) {
        onView(withText(text)).inRoot(isDialog()).perform(click());
    }

    private ViewInteraction openDailyEntry() {
        onView(withText("Daily Entry")).perform(scrollTo(), click());
        return onView(isAssignableFrom(EditText.class)).inRoot(isDialog());
    }
}
