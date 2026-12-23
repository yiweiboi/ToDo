package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.yiweiboi.todo.NavigationActions.openDestination;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

@RunWith(AndroidJUnit4.class)
public class AppearanceWorkflowTest {
    private static final String BLUE = "Blue and White";
    private static final String PINE = "Paper White and Pine Green";
    private static final String INK = "Gray and Ink Black";

    @Test
    public void drawerStartsCollapsedWithBlueAndWhiteAndResetsAfterDismissal() {
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            openDrawer();
            assertCollapsed(BLUE);
            appearance(BLUE).perform(click());
            onView(withText(BLUE)).check(matches(isChecked()));
            onView(withText(PINE)).check(matches(isDisplayed()));
            onView(withText(INK)).check(matches(isDisplayed()));
            pressBack();

            openDrawer();
            assertCollapsed(BLUE);
        }
    }

    @Test
    public void changesBothAlternatePalettesAndReturnsToBlueOnTheSameDate() {
        String yesterday = LocalDate.now().minusDays(1)
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
        try (ActivityScenario<MainActivity> app = ActivityScenario.launch(MainActivity.class)) {
            onView(withContentDescription("Previous day")).perform(click());
            changePalette(BLUE, PINE, yesterday);

            openDestination("Weekly Entry");
            onView(withText("Back")).perform(click());
            changePalette(PINE, INK, yesterday);

            openDestination("Choose Date");
            pressBack();
            changePalette(INK, BLUE, yesterday);

            openDrawer();
            assertCollapsed(BLUE);
            appearance(BLUE).perform(click());
            onView(withText(BLUE)).check(matches(isChecked()));
        }
    }

    private void changePalette(String current, String next, String date) {
        openDrawer();
        assertCollapsed(current);
        appearance(current).perform(click());
        onView(withText(current)).check(matches(isChecked()));
        onView(withText(next)).check(matches(not(isChecked()))).perform(click());
        onView(allOf(withContentDescription("Appearance · " + next), isDisplayed())).check(doesNotExist());
        onView(withText(date)).check(matches(isDisplayed()));
    }

    private void openDrawer() {
        onView(withContentDescription("Open navigation menu")).perform(click());
    }

    private void assertCollapsed(String palette) {
        appearance(palette).check(matches(isDisplayed()));
        onView(withText(PINE)).check(matches(not(isDisplayed())));
    }

    private ViewInteraction appearance(String palette) {
        return onView(withContentDescription("Appearance · " + palette));
    }
}
