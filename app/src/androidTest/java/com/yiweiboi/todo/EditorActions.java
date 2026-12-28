package com.yiweiboi.todo;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.os.SystemClock;
import android.view.View;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;

import org.hamcrest.Matcher;

import java.util.concurrent.atomic.AtomicReference;

final class EditorActions {
    private EditorActions() {}

    static void saveAndReturn() {
        onView(withContentDescription(R.string.save_and_return)).inRoot(isDialog())
                .perform(tapAndWaitForEditor(null));
    }

    static void chooseOptionAndReturn(int option) {
        AtomicReference<View> editor = new AtomicReference<>();
        onView(withContentDescription(R.string.task_options)).inRoot(isDialog())
                .check((view, missing) -> {
                    if (missing != null) throw missing;
                    editor.set(view.getRootView());
                })
                .perform(click());
        onView(withText(option)).perform(tapAndWaitForEditor(editor.get()));
    }

    private static ViewAction tapAndWaitForEditor(View editor) {
        ViewAction tap = click();
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return tap.getConstraints();
            }

            @Override
            public String getDescription() {
                return "Tap and wait for the editor to close";
            }

            @Override
            public void perform(UiController ui, View control) {
                View editorWindow = editor == null ? control.getRootView() : editor;
                tap.perform(ui, control);
                long deadline = SystemClock.uptimeMillis() + 3000;
                while (editorWindow.isAttachedToWindow() && SystemClock.uptimeMillis() < deadline) {
                    ui.loopMainThreadForAtLeast(16);
                }
                if (editorWindow.isAttachedToWindow()) {
                    throw new AssertionError("The editor stayed open after the action");
                }
            }
        };
    }
}
