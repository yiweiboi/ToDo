package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.isClickable;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;

import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;

import org.hamcrest.Matcher;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

final class NavigationActions {
    private NavigationActions() {}

    static void openDrawer() {
        onView(withContentDescription("Open navigation menu")).perform(scrollTo(), click());
    }

    static void swipeFromLeftEdge() {
        onView(withId(android.R.id.content)).perform(new GeneralSwipeAction(Swipe.FAST,
                view -> edgePoint(view, 0), view -> edgePoint(view, .85f), Press.FINGER));
    }

    private static float[] edgePoint(View view, float widthFraction) {
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        int available = view.getWidth();
        WindowInsets insets = view.getRootWindowInsets();
        if (Build.VERSION.SDK_INT >= 30 && insets != null) {
            Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            position[0] += safe.left;
            position[1] += safe.top;
            available -= safe.left + safe.right;
        }
        return new float[]{position[0] + 1 + available * widthFraction,
                position[1] + 48 * view.getResources().getDisplayMetrics().density};
    }

    static void openDestination(String label) {
        openDrawer();
        onView(allOf(withText(label), isClickable(), isDisplayed())).perform(click());
    }

    static Matcher<View> withReviewDate(LocalDate date) {
        return withContentDescription(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)));
    }
}
