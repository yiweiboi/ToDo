package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;

import android.os.SystemClock;
import android.view.View;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;

import org.hamcrest.Matcher;

final class EditorActions {
    private EditorActions() {}

    static void saveAndReturn() {
        ViewAction tap = click();
        onView(withContentDescription(R.string.save_and_return)).inRoot(isDialog()).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return tap.getConstraints();
            }

            @Override
            public String getDescription() {
                return "Save and wait for the editor to close";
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
                    throw new AssertionError("The editor stayed open after saving");
                }
            }
        });
    }
}
