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

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;

@RunWith(AndroidJUnit4.class)
public class DailyEntryWorkflowTest {
    @Test
    public void cancelPreservesTheEntrySavedWithDoneAcrossRelaunch() {
        String entry = "Went for a walk.\n\nPlanned tomorrow’s errands.";
        String revised = entry + "\n\nRemember to take a bag.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openEntry().perform(replaceText(entry), closeSoftKeyboard());
            tapEditorButton("Done");
            assertPreview(entry);
            openEntry().check(matches(withText(entry)))
                    .perform(replaceText(revised), closeSoftKeyboard());
            tapEditorButton("Cancel");
            assertPreview(entry);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(entry);
        }
    }

    @Test
    public void tappingOutsideSavesTheBackfilledEntryOnItsOwnDate() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        String todayEntry = "Today I started reading a new book.";
        String pastEntry = "Yesterday I visited the library.";

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openEntry().perform(replaceText(todayEntry), closeSoftKeyboard());
            tapEditorButton("Done");
            chooseDate(today, yesterday);

            openEntry().perform(replaceText(""), closeSoftKeyboard());
            tapEditorButton("Done");
            openEntry().perform(replaceText("Discard this backfill."), closeSoftKeyboard());
            tapEditorButton("Cancel");
            assertPreview("No Daily Entry for this day.");

            openEntry().perform(replaceText(pastEntry), closeSoftKeyboard());
            tapOutsideEditor();
            assertPreview(pastEntry);

            openDestination("Today");
            assertPreview(todayEntry);
        }

        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            assertPreview(todayEntry);
            chooseDate(today, yesterday);
            assertPreview(pastEntry);
            openEntry().check(matches(withText(pastEntry)));
            tapEditorButton("Cancel");
        }
    }

    private void tapOutsideEditor() {
        onView(isAssignableFrom(EditText.class)).inRoot(isDialog()).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isDisplayed();
            }

            @Override
            public String getDescription() {
                return "Touch outside the editor window";
            }

            @Override
            public void perform(UiController controller, View editor) {
                View window = editor.getRootView();
                long now = SystemClock.uptimeMillis();
                MotionEvent outside = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE,
                        window.getWidth() / 2f, -1, 0);
                try {
                    window.dispatchTouchEvent(outside);
                } finally {
                    outside.recycle();
                }
                controller.loopMainThreadUntilIdle();
            }
        });
    }

    private void assertPreview(String text) {
        onView(withText(text)).perform(scrollTo()).check(matches(isDisplayed()));
    }

    private void tapEditorButton(String text) {
        onView(withText(text)).inRoot(isDialog()).perform(click());
    }

    private ViewInteraction openEntry() {
        onView(withText("Daily Entry")).perform(scrollTo(), click());
        return onView(isAssignableFrom(EditText.class)).inRoot(isDialog());
    }
}
