package com.yiweiboi.todo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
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
import java.util.function.Consumer;

public final class MainActivity extends Activity {
    private static final String SELECTED_DAY = "selectedDay";

    private TaskStore tasks;
    private ScrollView scroll;
    private LinearLayout page;
    private LocalDate selectedDay;
    private AlertDialog dailyEntryEditor;
    private final BroadcastReceiver calendarChanges = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            showDay();
        }
    };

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
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(calendarChanges, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(calendarChanges, filter);
        }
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
    protected void onStop() {
        unregisterReceiver(calendarChanges);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (dailyEntryEditor != null) {
            dailyEntryEditor.dismiss();
        }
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
        if (!day.isAfter(today)) {
            addSpaced(page, button(R.string.daily_entry, view -> showDailyEntry(day)), 6);
        }

        TextView tasksHeading = label(getString(R.string.tasks), 23, R.color.ink, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
            tasksHeading.setAccessibilityHeading(true);
        }
        addSpaced(page, tasksHeading, 20);
        if (isToday) {
            addSpaced(page, button(R.string.add_task, view -> new TaskEditor(null).show()), 6);
        }

        List<TaskStore.Task> records = tasks.forDay(day, today);
        if (records.isEmpty()) {
            addSpaced(page, label(getString(R.string.no_tasks), 16, R.color.muted, false), 12);
        }
        for (TaskStore.Task task : records) {
            addSpaced(page, taskRow(task, day, isToday), 12);
        }
    }

    private void showDailyEntry(LocalDate day) {
        LinearLayout input = new LinearLayout(this);
        input.setOrientation(LinearLayout.VERTICAL);
        input.setPadding(dp(24), dp(8), dp(24), 0);
        input.addView(label(format(day), 16, R.color.muted, false));

        EditText entry = new EditText(this);
        entry.setHint(R.string.daily_entry_hint);
        entry.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        entry.setGravity(Gravity.TOP | Gravity.START);
        entry.setMinLines(4);
        entry.setMaxLines(10);
        entry.setText(tasks.dailyEntry(day));
        entry.setSelection(entry.length());
        entry.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                tasks.saveDailyEntry(day, text.toString());
            }
        });
        addSpaced(input, entry, 6);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.daily_entry)
                .setView(input)
                .setPositiveButton(R.string.done, null)
                .create();
        dailyEntryEditor = dialog;
        dialog.setOnDismissListener(ignored -> dailyEntryEditor = null);
        entry.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
    }

    private View taskRow(TaskStore.Task task, LocalDate day, boolean isToday) {
        LinearLayout row = new LinearLayout(this);
        row.setId(R.id.task_row);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(R.color.card));
        background.setCornerRadius(dp(16));
        row.setBackground(background);

        row.addView(label(task.title(), 18, R.color.ink, true));
        boolean completed = task.isCompleteAsOf(day);
        TaskStore.TaskStatus status = task.statusOn(day);
        int statusText = switch (status) {
            case INCOMPLETE -> R.string.incomplete;
            case OVERDUE -> R.string.overdue;
            case COMPLETED -> R.string.completed;
            case COMPLETED_LATE -> R.string.completed_late;
        };
        addSpaced(row, label(getString(statusText), 15,
                status == TaskStore.TaskStatus.INCOMPLETE ? R.color.muted : R.color.accent, true), 4);
        addSpaced(row, label(getString(R.string.start_date, format(task.startDate())),
                14, R.color.muted, false), 8);
        if (task.dueDate() != null) {
            boolean dueOnSelectedDay = day.equals(task.dueDate());
            row.addView(label(getString(R.string.due_date, format(task.dueDate())),
                    14, dueOnSelectedDay ? R.color.accent : R.color.muted, dueOnSelectedDay));
            if (!completed && dueOnSelectedDay) {
                row.addView(label(getString(R.string.due_today), 14, R.color.accent, true));
            }
        }
        if (completed) {
            row.addView(label(getString(R.string.completion_date, format(task.completionDate())),
                    14, R.color.muted, false));
            addSpaced(row, button(R.string.undo_completion, view -> {
                tasks.undoCompletion(task.id());
                showDay();
            }), 6);
        } else if (isToday) {
            addSpaced(row, button(R.string.mark_complete, view -> {
                tasks.complete(task.id(), LocalDate.now());
                showDay();
            }), 6);
        }
        addSpaced(row, button(R.string.edit_dates, view -> new TaskEditor(task).show()), 6);
        return row;
    }

    private void chooseDate(LocalDate day) {
        pickDate(day, picked -> selectDay(picked.equals(LocalDate.now()) ? null : picked));
    }

    private void pickDate(LocalDate initial, Consumer<LocalDate> onPicked) {
        new DatePickerDialog(this, (picker, year, month, date) ->
                onPicked.accept(LocalDate.of(year, month + 1, date)),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
    }

    private void selectDay(LocalDate day) {
        selectedDay = day;
        showDay();
        scroll.scrollTo(0, 0);
    }

    private final class TaskEditor {
        private final TaskStore.Task task;
        private LocalDate startDate;
        private LocalDate dueDate;
        private LocalDate completionDate;

        TaskEditor(TaskStore.Task task) {
            this.task = task;
            startDate = task == null ? null : task.startDate();
            dueDate = task == null ? null : task.dueDate();
            completionDate = task == null ? null : task.completionDate();
        }

        void show() {
            LinearLayout input = new LinearLayout(MainActivity.this);
            input.setOrientation(LinearLayout.VERTICAL);
            input.setPadding(dp(24), dp(8), dp(24), 0);
            EditText title;
            if (task == null) {
                title = new EditText(MainActivity.this);
                title.setId(R.id.task_title);
                title.setHint(R.string.task_title);
                title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                title.setSingleLine(true);
                addSpaced(input, title, 0);
            } else {
                title = null;
                addSpaced(input, label(task.title(), 18, R.color.ink, true), 0);
            }

            TextView error = label("", 14, android.R.color.holo_red_dark, false);
            error.setVisibility(View.GONE);
            Button start = button(R.string.choose_date, view -> pickDate(effectiveStartDate(), picked -> {
                startDate = picked;
                ((Button) view).setText(getString(R.string.start_date, format(picked)));
                error.setVisibility(View.GONE);
            }));
            String startText = startDate == null ? getString(R.string.today) : format(startDate);
            start.setText(getString(R.string.start_date, startText));
            addSpaced(input, start, 6);

            Button due = button(R.string.set_due_date, null);
            Button clearDue = button(R.string.clear_due_date, view -> {
                dueDate = null;
                due.setText(R.string.set_due_date);
                view.setVisibility(View.GONE);
                error.setVisibility(View.GONE);
            });
            due.setOnClickListener(view ->
                    pickDate(dueDate == null ? effectiveStartDate() : dueDate, picked -> {
                        dueDate = picked;
                        due.setText(getString(R.string.due_date, format(picked)));
                        clearDue.setVisibility(View.VISIBLE);
                        error.setVisibility(View.GONE);
                    }));
            clearDue.setVisibility(dueDate == null ? View.GONE : View.VISIBLE);
            if (dueDate != null) {
                due.setText(getString(R.string.due_date, format(dueDate)));
            }
            addSpaced(input, due, 6);
            addSpaced(input, clearDue, 0);

            if (task != null) {
                Button completion = button(R.string.set_completion_date, view ->
                        pickDate(completionDate == null ? LocalDate.now() : completionDate, picked -> {
                            completionDate = picked;
                            ((Button) view).setText(getString(R.string.completion_date, format(picked)));
                            error.setVisibility(View.GONE);
                        }));
                if (completionDate != null) {
                    completion.setText(getString(R.string.completion_date, format(completionDate)));
                }
                addSpaced(input, completion, 6);
            }
            addSpaced(input, error, 6);

            ScrollView contents = new ScrollView(MainActivity.this);
            contents.addView(input);
            AlertDialog dialog = new AlertDialog.Builder(MainActivity.this)
                    .setTitle(task == null ? R.string.add_task : R.string.edit_dates)
                    .setView(contents)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.save, null)
                    .create();
            dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(view -> {
                        if (save(title, error)) {
                            dialog.dismiss();
                            showDay();
                        }
                    }));
            if (task == null) {
                title.requestFocus();
                dialog.getWindow().setSoftInputMode(
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            }
            dialog.show();
        }

        private boolean save(EditText title, TextView error) {
            TaskStore.DateUpdate result;
            if (task == null) {
                String name = title.getText().toString().trim();
                if (name.isEmpty()) {
                    title.setError(getString(R.string.title_required));
                    return false;
                }
                result = tasks.add(name, effectiveStartDate(), dueDate);
            } else {
                result = tasks.updateDates(task.id(), startDate, dueDate, completionDate, LocalDate.now());
            }
            switch (result) {
                case SAVED -> { return true; }
                case DUE_BEFORE_START -> error.setText(R.string.due_before_start);
                case COMPLETION_BEFORE_START -> error.setText(R.string.completion_before_start);
                case COMPLETION_IN_FUTURE -> error.setText(R.string.completion_in_future);
            }
            error.setVisibility(View.VISIBLE);
            return false;
        }

        private LocalDate effectiveStartDate() {
            return startDate == null ? LocalDate.now() : startDate;
        }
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
