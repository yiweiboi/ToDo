package com.yiweiboi.todo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;

public final class MainActivity extends Activity {
    private static final String SELECTED_DAY = "selectedDay";

    private TaskStore tasks;
    private ScrollView scroll;
    private LinearLayout page;
    private LocalDate selectedDay;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        tasks = new TaskStore(this);
        if (state != null && state.getString(SELECTED_DAY) != null) {
            selectedDay = LocalDate.parse(state.getString(SELECTED_DAY));
        }

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(24));
        scroll.addView(page);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                var safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        showDay();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (selectedDay != null) {
            state.putString(SELECTED_DAY, selectedDay.toString());
        }
    }

    @Override
    protected void onDestroy() {
        tasks.close();
        super.onDestroy();
    }

    private void showDay() {
        LocalDate today = LocalDate.now();
        LocalDate day = selectedDay == null ? today : selectedDay;
        boolean isToday = day.equals(today);
        page.removeAllViews();

        TextView heading = label(getString(isToday ? R.string.today : R.string.selected_day),
                34, R.color.ink, true);
        page.addView(heading);
        page.addView(label(format(day), 16, R.color.muted, false));
        addSpaced(page, button(R.string.choose_date, view -> chooseDate(day)), 12);
        if (!isToday) {
            page.addView(button(R.string.back_to_today, view -> selectDay(null)));
        }

        TextView tasksHeading = label(getString(R.string.tasks), 23, R.color.ink, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
            tasksHeading.setAccessibilityHeading(true);
        }
        addSpaced(page, tasksHeading, 20);
        if (isToday) {
            addSpaced(page, button(R.string.add_task, view -> addTask()), 6);
        }

        List<TaskStore.Task> records = tasks.forDay(day);
        if (records.isEmpty()) {
            addSpaced(page, label(getString(R.string.no_tasks), 16, R.color.muted, false), 12);
        }
        for (TaskStore.Task task : records) {
            addSpaced(page, taskRow(task, day, today), 12);
        }
    }

    private View taskRow(TaskStore.Task task, LocalDate day, LocalDate today) {
        LinearLayout row = new LinearLayout(this);
        row.setId(R.id.task_row);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(R.color.card));
        background.setCornerRadius(dp(16));
        row.setBackground(background);

        row.addView(label(task.title(), 18, R.color.ink, true));
        boolean completed = task.completedOn(day);
        addSpaced(row, label(getString(completed ? R.string.completed : R.string.incomplete),
                15, completed ? R.color.accent : R.color.muted, true), 4);
        addSpaced(row, label(getString(R.string.start_date, format(task.startDate())),
                14, R.color.muted, false), 8);
        if (task.completionDate() != null) {
            row.addView(label(getString(R.string.completion_date, format(task.completionDate())),
                    14, R.color.muted, false));
        } else if (!task.startDate().isAfter(today)) {
            addSpaced(row, button(R.string.mark_complete, view -> {
                tasks.complete(task.id(), LocalDate.now());
                showDay();
            }), 6);
        }
        return row;
    }

    private void chooseDate(LocalDate day) {
        new DatePickerDialog(this, (picker, year, month, date) -> {
            LocalDate picked = LocalDate.of(year, month + 1, date);
            selectDay(picked.equals(LocalDate.now()) ? null : picked);
        }, day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth()).show();
    }

    private void selectDay(LocalDate day) {
        selectedDay = day;
        showDay();
        scroll.scrollTo(0, 0);
    }

    private void addTask() {
        EditText title = new EditText(this);
        title.setId(R.id.task_title);
        title.setHint(R.string.task_title);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        title.setSingleLine(true);
        LinearLayout input = new LinearLayout(this);
        input.setPadding(dp(24), dp(8), dp(24), 0);
        input.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.add_task)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String name = title.getText().toString().trim();
                    if (name.isEmpty()) {
                        title.setError(getString(R.string.title_required));
                        return;
                    }
                    tasks.add(name, LocalDate.now());
                    dialog.dismiss();
                    selectDay(null);
                }));
        title.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(getColor(color));
        if (bold) {
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return label;
    }

    private Button button(int text, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(getColor(R.color.accent));
        button.setOnClickListener(action);
        return button;
    }

    private void addSpaced(LinearLayout parent, View view, int margin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(margin);
        parent.addView(view, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String format(LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(getResources().getConfiguration().getLocales().get(0)));
    }
}
