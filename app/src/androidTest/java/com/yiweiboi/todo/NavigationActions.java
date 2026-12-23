package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.isClickable;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.view.View;

import org.hamcrest.Matcher;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

final class NavigationActions {
    private NavigationActions() {}

    static void openDrawer() {
        onView(withContentDescription("Open navigation menu")).perform(click());
    }

    static void openDestination(String label) {
        openDrawer();
        onView(allOf(withText(label), isClickable(), isDisplayed())).perform(click());
    }

    static Matcher<View> withReviewDate(LocalDate date) {
        return withContentDescription(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)));
    }
}
