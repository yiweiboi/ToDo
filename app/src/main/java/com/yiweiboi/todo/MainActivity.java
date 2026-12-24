package com.yiweiboi.todo;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.database.sqlite.SQLiteException;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import androidx.core.view.OneShotPreDrawListener;
import androidx.drawerlayout.widget.DrawerLayout;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.Function;

public final class MainActivity extends Activity {
    private static final String SELECTED_DAY = "selectedDay";
    private static final String WEEK_START = "weekStart";
    private static final String REVIEW_DAY = "reviewDay";
    private static final String BACKUP_OPEN = "backupOpen";
    private static final String TASK_DRAFT = "taskDraft";
    private static final String DAILY_ENTRY_DRAFT = "dailyEntryDraft";
    private static final String APPEARANCE_PALETTE = "appearancePalette";
    private static final int EXPORT_BACKUP = 1;
    private static final int RESTORE_BACKUP = 2;
    private static final int ADD_BUTTON_SIZE = 56;
    private static final int ADD_BUTTON_MARGIN = 16;
    private static final int CAPTURE_OUTSIDE_MIN_HEIGHT = 32;

    private TodoStore store;
    private ScrollView scroll;
    private ImageButton addTaskButton;
    private LinearLayout page;
    private DrawerLayout drawer;
    private NavigationTransition navigation;
    private Runnable collapseAppearance;
    private LinearLayout dailyHeader;
    private TextView dayTitle;
    private TextView dayDate;
    private ScrollView weeklyHeaderScroll;
    private LinearLayout weeklyHeader;
    private LinearLayout weekStrip;
    private Button selectedReviewDate;
    private LocalDate selectedDay;
    private LocalDate weekStart;
    private LocalDate reviewDay;
    private Palette palette;
    private DailyViewState dailyViewBeforePaletteChange;
    private boolean backupOpen;
    private TaskSelection taskSelection;
    private MonthCalendar dateCalendar;
    private TaskForm taskForm;
    private DailyEntryEditor dailyEntryEditor;
    private AlertDialog taskDeletionDialog;
    private AlertDialog backupProgress;
    private BackupJob backupJob;
    private OnBackInvokedCallback backCallback;
    private final BroadcastReceiver calendarChanges = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshScreen();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        palette = Palette.fromSavedName(state == null ? null : state.getString(APPEARANCE_PALETTE));
        setTheme(palette.themeResId);
        super.onCreate(state);
        Object retained = getLastNonConfigurationInstance();
        store = new TodoStore(this);
        if (state != null && state.getString(SELECTED_DAY) != null) {
            selectedDay = LocalDate.parse(state.getString(SELECTED_DAY));
        }

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFocusableInTouchMode(true);
        addDailyHeader(screen);
        weeklyHeader = new LinearLayout(this);
        weeklyHeader.setOrientation(LinearLayout.VERTICAL);
        weeklyHeader.setPadding(dp(20), dp(12), dp(20), 0);
        weeklyHeaderScroll = new ScrollView(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                if (MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) {
                    // Leave room for the date strip and review when the window height is limited.
                    int editorLimit = MeasureSpec.getSize(heightSpec) * 3 / 5;
                    heightSpec = MeasureSpec.makeMeasureSpec(editorLimit, MeasureSpec.AT_MOST);
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        weeklyHeaderScroll.addView(weeklyHeader);
        weeklyHeaderScroll.setVisibility(View.GONE);
        screen.addView(weeklyHeaderScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        weekStrip = new LinearLayout(this);
        weekStrip.setPadding(dp(8), 0, dp(8), 0);
        weekStrip.setVisibility(View.GONE);
        screen.addView(weekStrip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(24));
        scroll.addView(page);
        FrameLayout body = new FrameLayout(this);
        body.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        addTaskButton = captureButton(R.drawable.ic_add_task, R.string.add_task,
                ADD_BUTTON_SIZE / 2, view -> new TaskForm().show(null));
        addTaskButton.setElevation(dp(4));
        addTaskButton.setVisibility(View.GONE);
        FrameLayout.LayoutParams addPosition = new FrameLayout.LayoutParams(
                dp(ADD_BUTTON_SIZE), dp(ADD_BUTTON_SIZE), Gravity.BOTTOM | Gravity.RIGHT);
        addPosition.rightMargin = dp(ADD_BUTTON_MARGIN);
        addPosition.bottomMargin = dp(ADD_BUTTON_MARGIN);
        body.addView(addTaskButton, addPosition);
        screen.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        FrameLayout root = new FrameLayout(this);
        addDrawer(root, screen);
        applyWindowInsets(getWindow(), root);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(root);
        if (retained instanceof DailyViewState dailyView) {
            taskSelection = dailyView.taskSelection();
            OneShotPreDrawListener.add(scroll, () -> {
                scroll.scrollTo(0, dailyView.scrollY());
                navigation.play(dailyView.outgoing(), true);
            });
        }
        if (state != null && state.getString(WEEK_START) != null) {
            LocalDate monday = LocalDate.parse(state.getString(WEEK_START));
            String savedReviewDay = state.getString(REVIEW_DAY);
            renderWeeklyEntry(monday, savedReviewDay == null ? selectedDay
                    : LocalDate.parse(savedReviewDay));
        } else if (state != null && state.getBoolean(BACKUP_OPEN)) {
            showBackup();
        }
        if (retained instanceof BackupJob job) {
            watchBackup(job);
        }
        if (state != null && state.getBundle(TASK_DRAFT) != null) {
            new TaskForm().show(state.getBundle(TASK_DRAFT));
        } else if (state != null && state.getBundle(DAILY_ENTRY_DRAFT) != null) {
            Bundle draft = state.getBundle(DAILY_ENTRY_DRAFT);
            LocalDate day = LocalDate.parse(draft.getString(SELECTED_DAY));
            new DailyEntryEditor(day).show(draft.getString("body"), null);
        }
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
        refreshScreen();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(APPEARANCE_PALETTE, palette.name());
        if (selectedDay != null && (dateCalendar == null || !selectedDay.equals(LocalDate.now()))) {
            state.putString(SELECTED_DAY, selectedDay.toString());
        }
        if (weekStart != null) {
            state.putString(WEEK_START, weekStart.toString());
            state.putString(REVIEW_DAY, reviewDay.toString());
        }
        state.putBoolean(BACKUP_OPEN, backupOpen);
        if (taskForm != null && !taskForm.returning && taskForm.dialog.isShowing()) {
            state.putBundle(TASK_DRAFT, taskForm.saveDraft());
        }
        if (dailyEntryEditor != null && !dailyEntryEditor.returning) {
            state.putBundle(DAILY_ENTRY_DRAFT, dailyEntryEditor.saveDraft());
        }
    }

    @Override
    protected void onStop() {
        unregisterReceiver(calendarChanges);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        unregisterBackCallback();
        if (backupJob != null) {
            backupJob.observer = null;
            backupProgress.dismiss();
        }
        if (dailyEntryEditor != null) {
            dailyEntryEditor.dialog.dismiss();
        }
        if (taskDeletionDialog != null) {
            taskDeletionDialog.dismiss();
        }
        if (dateCalendar != null) {
            dateCalendar.dismiss();
        }
        if (taskForm != null) {
            taskForm.dialog.dismiss();
        }
        store.close();
        super.onDestroy();
    }

    private void refreshScreen() {
        if (backupJob != null || backupOpen) {
            return;
        }
        if (weekStart == null) {
            if (dateCalendar != null) {
                dateCalendar.updateToday(LocalDate.now());
            }
            if (taskForm != null) {
                taskForm.updateStartDate();
            }
            showDay();
        } else {
            showWeekReview();
        }
    }

    private void showDay() {
        LocalDate today = LocalDate.now();
        LocalDate day = currentDay(today);
        if (taskSelection != null && !day.equals(taskSelection.day())) {
            taskSelection = null;
            if (taskDeletionDialog != null) {
                taskDeletionDialog.cancel();
            }
        }
        updateBackCallback();
        boolean isToday = day.equals(today);
        boolean showAdd = isToday && taskSelection == null;
        addTaskButton.setVisibility(showAdd ? View.VISIBLE : View.GONE);
        page.removeAllViews();

        dayTitle.setText(relativeDayTitle(today, day));
        dayDate.setText(format(day));
        Runnable updateSelectionHeader = addDailyTaskHeading();
        addTasks(page, day, today, task -> dailyTaskRow(task, day, isToday, updateSelectionHeader));
        if (!day.isAfter(today)) {
            addDailyEntryCard(day);
        }
        if (showAdd) {
            // Leave enough scrolling space to bring the last card above the floating button.
            page.addView(new View(this), 1, dp(ADD_BUTTON_SIZE + ADD_BUTTON_MARGIN));
        }
    }

    private Runnable addDailyTaskHeading() {
        TaskSelection selection = taskSelection;
        boolean selecting = selection != null;
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        title.addView(tasksHeading());
        TextView count = label("", 16, R.attr.paletteInk, false);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        title.addView(count);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout selectionActions = new LinearLayout(this);
        selectionActions.setGravity(Gravity.CENTER_VERTICAL);
        Button delete = button(R.string.delete,
                selecting ? view -> confirmTaskDeletion(new HashSet<>(selection.ids())) : null);
        selectionActions.addView(delete);
        Button exit = button(R.string.exit_selection_symbol, view -> exitTaskSelection());
        exit.setContentDescription(getString(R.string.exit_selection));
        exit.setMinWidth(0);
        exit.setMinimumWidth(0);
        selectionActions.addView(exit, dp(48), LinearLayout.LayoutParams.WRAP_CONTENT);
        selectionActions.setVisibility(selecting ? View.VISIBLE : View.INVISIBLE);
        header.addView(selectionActions);
        page.addView(header);

        count.setVisibility(selecting ? View.VISIBLE : View.INVISIBLE);

        Runnable update = () -> {
            int size = selecting ? selection.ids().size() : 0;
            count.setText(getString(R.string.tasks_selected, size));
            delete.setEnabled(size > 0);
        };
        update.run();
        return update;
    }

    private TextView tasksHeading() {
        TextView title = label(getString(R.string.tasks), 23, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            title.setAccessibilityHeading(true);
        }
        return title;
    }

    private void addDailyHeader(LinearLayout screen) {
        dailyHeader = new LinearLayout(this);
        dailyHeader.setOrientation(LinearLayout.VERTICAL);
        dailyHeader.setPadding(dp(20), dp(8), dp(20), 0);
        screen.addView(dailyHeader);

        LinearLayout navigation = new LinearLayout(this);
        navigation.setGravity(Gravity.CENTER_VERTICAL);
        dailyHeader.addView(navigation);
        navigation.addView(headerButton("☰", R.string.open_menu, view -> drawer.openDrawer(Gravity.LEFT)));
        navigation.addView(headerButton("‹", R.string.previous_day, view -> stepDay(-1)));
        dayDate = label("", 16, R.attr.paletteMuted, false);
        dayDate.setGravity(Gravity.CENTER);
        navigation.addView(dayDate, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        navigation.addView(headerButton("›", R.string.next_day, view -> stepDay(1)));

        dayTitle = label("", 34, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            dayTitle.setAccessibilityHeading(true);
        }
        dailyHeader.addView(dayTitle);
    }

    private Button headerButton(String symbol, int description, View.OnClickListener action) {
        Button control = button(description, action);
        control.setText(symbol);
        control.setTextSize(22);
        control.setContentDescription(getString(description));
        control.setMinimumWidth(0);
        control.setMinWidth(0);
        control.setPadding(0, 0, 0, 0);
        control.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return control;
    }

    private String relativeDayTitle(LocalDate today, LocalDate day) {
        long offset = ChronoUnit.DAYS.between(today, day);
        if (offset == 0) return getString(R.string.today);
        if (offset == -1) return getString(R.string.yesterday);
        if (offset == 1) return getString(R.string.tomorrow);
        return getString(offset < 0 ? R.string.days_ago : R.string.days_from_today, Math.abs(offset));
    }

    private void stepDay(int delta) {
        LocalDate day = currentDay(LocalDate.now()).plusDays(delta);
        navigation.navigate(delta > 0, () -> selectDay(day));
    }

    private void addDrawer(FrameLayout root, LinearLayout screen) {
        drawer = new DrawerLayout(this);
        root.addView(drawer);
        navigation = new NavigationTransition(screen);
        drawer.addView(navigation, new DrawerLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

        LinearLayout destinations = new LinearLayout(this);
        destinations.setOrientation(LinearLayout.VERTICAL);
        destinations.setPadding(dp(16), dp(12), dp(16), dp(12));
        addDestination(destinations, R.string.today,
                () -> navigation.navigate(true, () -> selectDay(null)));
        addDestination(destinations, R.string.choose_date, this::chooseDate);
        addDestination(destinations, R.string.weekly_entry,
                () -> navigation.navigate(true, this::showWeeklyEntry));
        collapseAppearance = addAppearance(destinations);
        addDestination(destinations, R.string.backup,
                () -> navigation.navigate(true, this::showBackup));

        ScrollView panel = new ScrollView(this);
        panel.setBackgroundColor(paletteColor(R.attr.paletteSurface));
        panel.addView(destinations);
        drawer.addView(panel, new DrawerLayout.LayoutParams(
                dp(280), DrawerLayout.LayoutParams.MATCH_PARENT, Gravity.LEFT));
        drawer.setDrawerTitle(Gravity.LEFT, getString(R.string.navigation_menu));
        drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(View drawerView) {
                collapseAppearance.run();
                updateBackCallback();
            }

            @Override
            public void onDrawerClosed(View drawerView) {
                collapseAppearance.run();
                updateBackCallback();
            }
        });
        setDailyNavigation(true);
    }

    private Runnable addAppearance(LinearLayout destinations) {
        RadioGroup options = new RadioGroup(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPaddingRelative(dp(12), 0, 0, 0);
        Button appearance = button(R.string.appearance, view ->
                setAppearanceExpanded((Button) view, options, options.getVisibility() != View.VISIBLE));
        appearance.setContentDescription(getString(R.string.appearance_palette,
                getString(palette.labelResId)));
        addSpaced(destinations, appearance, 4);
        destinations.addView(options);

        for (Palette choice : Palette.values()) {
            RadioButton option = new RadioButton(this);
            option.setText(choice.labelResId);
            option.setMinHeight(dp(48));
            option.setOnClickListener(view -> selectPalette(choice));
            options.addView(option, LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            option.setChecked(choice == palette);
        }
        setAppearanceExpanded(appearance, options, false);
        return () -> setAppearanceExpanded(appearance, options, false);
    }

    private void setAppearanceExpanded(Button appearance, RadioGroup options, boolean expanded) {
        options.setVisibility(expanded ? View.VISIBLE : View.GONE);
        appearance.setText(getString(R.string.appearance_disclosure, appearance.getContentDescription(),
                expanded ? "▴" : "▾"));
        if (Build.VERSION.SDK_INT >= 30) {
            appearance.setStateDescription(getString(expanded ? R.string.appearance_expanded
                    : R.string.appearance_collapsed));
        }
    }

    private void selectPalette(Palette choice) {
        drawer.closeDrawer(Gravity.LEFT, false);
        if (palette != choice) {
            palette = choice;
            dailyViewBeforePaletteChange = new DailyViewState(
                    scroll.getScrollY(), taskSelection, navigation.capture());
            recreate();
        }
    }

    private void addDestination(LinearLayout panel, int title, Runnable action) {
        addSpaced(panel, button(title, view -> {
            drawer.closeDrawer(Gravity.LEFT, false);
            action.run();
        }), 4);
    }

    private LocalDate currentDay(LocalDate today) {
        return selectedDay == null ? today : selectedDay;
    }

    private void setDailyNavigation(boolean enabled) {
        if (!enabled) {
            taskSelection = null;
            addTaskButton.setVisibility(View.GONE);
        }
        dailyHeader.setVisibility(enabled ? View.VISIBLE : View.GONE);
        drawer.setDrawerLockMode(enabled ? DrawerLayout.LOCK_MODE_UNLOCKED
                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED, Gravity.LEFT);
        if (Build.VERSION.SDK_INT >= 29) {
            // Reserve only the upper left edge for the drawer when system gesture navigation is on.
            drawer.setSystemGestureExclusionRects(enabled
                    ? Collections.singletonList(new Rect(0, 0, dp(24), dp(96)))
                    : Collections.emptyList());
        }
        updateBackCallback();
    }

    private void showBackup() {
        selectedDay = currentDay(LocalDate.now());
        backupOpen = true;
        setDailyNavigation(false);
        page.removeAllViews();
        page.addView(headerButton("←", R.string.back, view -> closeBackup()));
        TextView heading = label(getString(R.string.backup), 26, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        addSpaced(page, heading, 6);
        addSpaced(page, button(R.string.export_backup, view -> chooseBackupFile(EXPORT_BACKUP)), 12);
        addSpaced(page, button(R.string.restore_backup, view -> chooseBackupFile(RESTORE_BACKUP)), 6);
        scroll.scrollTo(0, 0);
    }

    private void closeBackup() {
        navigation.navigate(false, () -> {
            backupOpen = false;
            returnToDay();
        });
    }

    private void chooseBackupFile(int request) {
        boolean exporting = request == EXPORT_BACKUP;
        Intent picker = new Intent(exporting ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        picker.setType(exporting ? "application/json" : "*/*");
        if (exporting) {
            picker.putExtra(Intent.EXTRA_TITLE, "todo-backup-" + LocalDate.now() + ".json");
        }
        try {
            startActivityForResult(picker, request);
        } catch (ActivityNotFoundException e) {
            showBackupMessage(R.string.backup_no_picker);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request == EXPORT_BACKUP || request == RESTORE_BACKUP)
                && result == RESULT_OK && data != null && data.getData() != null && backupJob == null) {
            BackupJob job = new BackupJob();
            watchBackup(job);
            job.start(getApplicationContext(), data.getData(), request == EXPORT_BACKUP);
        }
    }

    @Override
    public Object onRetainNonConfigurationInstance() {
        return dailyViewBeforePaletteChange != null ? dailyViewBeforePaletteChange : backupJob;
    }

    private void watchBackup(BackupJob job) {
        backupJob = job;
        backupProgress = new AlertDialog.Builder(this)
                .setMessage(R.string.backup_working)
                .setCancelable(false)
                .show();
        job.observer = this::finishBackup;
        if (job.result != 0) {
            finishBackup(job.result);
        }
    }

    private void finishBackup(int message) {
        backupJob.observer = null;
        backupJob = null;
        backupProgress.dismiss();
        backupProgress = null;
        refreshScreen();
        showBackupMessage(message);
    }

    private void showBackupMessage(int message) {
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private static final class BackupJob {
        private Consumer<Integer> observer;
        private int result;

        void start(Context context, Uri file, boolean exporting) {
            Handler main = new Handler(Looper.getMainLooper());
            new Thread(() -> {
                int message = transfer(context, file, exporting);
                main.post(() -> {
                    result = message;
                    if (observer != null) {
                        observer.accept(message);
                    }
                });
            }, "ToDo backup").start();
        }

        private int transfer(Context context, Uri file, boolean exporting) {
            try {
                if (exporting) {
                    TodoBackup.exportTo(context, file);
                    return R.string.backup_exported;
                }
                return TodoBackup.restoreFrom(context, file)
                        ? R.string.backup_restored : R.string.backup_requires_empty;
            } catch (IOException | SQLiteException | SecurityException e) {
                return exporting ? R.string.backup_export_failed : R.string.backup_restore_failed;
            }
        }
    }

    private void addTasks(LinearLayout container, LocalDate day, LocalDate today,
                          Function<TodoStore.Task, LinearLayout> rowForTask) {
        List<TodoStore.Task> records = store.forDay(day, today);
        if (records.isEmpty()) {
            addSpaced(container, label(getString(R.string.no_tasks), 16, R.attr.paletteMuted, false), 12);
        }
        for (TodoStore.Task task : records) {
            addSpaced(container, rowForTask.apply(task), 12);
        }
    }

    private void addDailyEntryCard(LocalDate day) {
        String body = store.dailyEntry(day);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(paletteColor(R.attr.paletteNote));
        background.setCornerRadius(dp(14));
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(paletteColor(R.attr.paletteWash)),
                background, null));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setTag(day);
        card.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) {
            card.setScreenReaderFocusable(true);
        }
        card.setOnClickListener(view -> new DailyEntryEditor(day).show(body, view));
        card.addView(label(getString(R.string.daily_entry), 17, R.attr.paletteInk, true));
        TextView preview = body.isEmpty()
                ? label(getString(R.string.no_daily_entry), 14, R.attr.paletteMuted, false)
                : label(body, 14, R.attr.paletteInk, false);
        preview.setMaxLines(2);
        preview.setEllipsize(TextUtils.TruncateAt.END);
        addSpaced(card, preview, 4);
        addSpaced(page, card, 17);
    }

    private final class DailyEntryEditor {
        private final LocalDate day;
        private Dialog dialog;
        private EditText entry;
        private boolean returning;

        DailyEntryEditor(LocalDate day) {
            this.day = day;
        }

        void show(String body, View card) {
            LinearLayout editor = new LinearLayout(MainActivity.this);
            editor.setOrientation(LinearLayout.VERTICAL);
            editor.setBackgroundColor(paletteColor(R.attr.paletteScreen));
            editor.addView(editorHeader(R.string.daily_entry, view -> saveAndReturn(editor)));

            LinearLayout contents = new LinearLayout(MainActivity.this);
            contents.setOrientation(LinearLayout.VERTICAL);
            contents.setPaddingRelative(dp(20), dp(8), dp(20), dp(20));
            contents.addView(label(format(day, FormatStyle.FULL), 14, R.attr.paletteMuted, false));
            entry = entryEditor(R.string.daily_entry_hint, body, 1, Integer.MAX_VALUE);
            LinearLayout.LayoutParams entryPosition = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
            entryPosition.topMargin = dp(8);
            contents.addView(entry, entryPosition);
            editor.addView(contents, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

            dialog = new Dialog(MainActivity.this, palette.themeResId) {
                @Override
                public void cancel() {
                    saveAndReturn(editor);
                }

                @Override
                public boolean dispatchTouchEvent(MotionEvent event) {
                    return returning || super.dispatchTouchEvent(event);
                }
            };
            dailyEntryEditor = this;
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setTitle(R.string.daily_entry);
            dialog.setCanceledOnTouchOutside(false);
            dialog.setOnDismissListener(ignored -> {
                dailyEntryEditor = null;
                if (returning && !isDestroyed()) {
                    View updatedCard = page.findViewWithTag(day);
                    if (updatedCard != null) {
                        updatedCard.requestFocus();
                        if (getSystemService(AccessibilityManager.class).isTouchExplorationEnabled()) {
                            updatedCard.performAccessibilityAction(
                                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        }
                    }
                }
            });
            dialog.setContentView(editor);
            Window window = dialog.getWindow();
            applyWindowInsets(window, editor);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(MATCH_PARENT, MATCH_PARENT);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setWindowAnimations(0);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            entry.requestFocus();
            dialog.show();
            if (card != null && ValueAnimator.areAnimatorsEnabled()) {
                OneShotPreDrawListener.add(editor, () -> animateEditor(editor, card, true, dialog, 0f));
            }
        }

        Bundle saveDraft() {
            Bundle draft = new Bundle();
            draft.putString(SELECTED_DAY, day.toString());
            draft.putString("body", entry.getText().toString());
            return draft;
        }

        private void saveAndReturn(View editor) {
            if (returning) {
                return;
            }
            returning = true;
            String body = entry.getText().toString();
            if (!body.equals(store.dailyEntry(day))) {
                store.saveDailyEntry(day, body);
            }
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(), 0);
            if (!day.equals(currentDay(LocalDate.now()))) {
                selectedDay = day;
            }
            showDay();
            boolean animate = ValueAnimator.areAnimatorsEnabled();
            OneShotPreDrawListener.add(page, () -> {
                View card = page.findViewWithTag(day);
                if (card != null) {
                    card.requestRectangleOnScreen(new Rect(0, 0, card.getWidth(), card.getHeight()), true);
                }
                if (animate) {
                    animateEditor(editor, card, false, dialog, 0f);
                }
            });
            if (!animate) {
                dialog.dismiss();
            }
        }
    }

    private LinearLayout editorHeader(int title, View.OnClickListener saveAction) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(dp(8), dp(8), dp(20), 0);
        header.addView(headerButton("←", R.string.save_and_return, saveAction));
        TextView heading = label(getString(title), 25, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        position.setMarginStart(dp(8));
        header.addView(heading, position);
        return header;
    }

    private void animateEditor(View form, View anchor, boolean opening, Dialog dialog,
                               float anchorOpacity) {
        form.animate().cancel();
        Rect visible = new Rect();
        boolean anchored = anchor != null && anchor.isShown() && anchor.getLocalVisibleRect(visible);
        float scaleX = 0.96f;
        float scaleY = 0.96f;
        float x = 0f;
        float y = 0f;
        if (anchored) {
            int[] position = new int[2];
            anchor.getLocationOnScreen(position);
            visible.offset(position[0], position[1]);
            // Use the layout position even if the opening animation is still in progress.
            View parent = (View) form.getParent();
            parent.getLocationOnScreen(position);
            x = visible.exactCenterX() - position[0] - form.getLeft() - form.getWidth() / 2f;
            y = visible.exactCenterY() - position[1] - form.getTop() - form.getHeight() / 2f;
            scaleX = (float) visible.width() / form.getWidth();
            scaleY = (float) visible.height() / form.getHeight();
        }
        float alpha = anchored ? anchorOpacity : 0f;
        ViewPropertyAnimator motion = form.animate().setDuration(anchored ? 240 : 140);
        if (opening) {
            form.setTranslationX(x);
            form.setTranslationY(y);
            form.setScaleX(scaleX);
            form.setScaleY(scaleY);
            form.setAlpha(alpha);
            motion.translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f).start();
        } else {
            motion.translationX(x).translationY(y).scaleX(scaleX).scaleY(scaleY).alpha(alpha)
                    .withEndAction(dialog::dismiss).start();
        }
    }

    private void showWeeklyEntry() {
        selectedDay = currentDay(LocalDate.now());
        renderWeeklyEntry(TodoStore.startOfWeek(selectedDay), selectedDay);
    }

    private void renderWeeklyEntry(LocalDate monday, LocalDate initialReviewDay) {
        weekStart = monday;
        reviewDay = initialReviewDay;
        setDailyNavigation(false);
        weeklyHeaderScroll.setVisibility(View.VISIBLE);
        weeklyHeaderScroll.scrollTo(0, 0);
        weeklyHeader.addView(headerButton("←", R.string.back, view -> closeWeeklyEntry()));
        TextView heading = label(getString(R.string.weekly_entry), 26, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        addSpaced(weeklyHeader, heading, 6);
        weeklyHeader.addView(label(getString(R.string.week_range, format(monday),
                format(monday.plusDays(6))), 16, R.attr.paletteMuted, false));
        EditText entry = entryEditor(R.string.weekly_entry_hint, store.weeklyEntry(monday), 3, 4);
        entry.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                store.saveWeeklyEntry(monday, text.toString());
            }
        });
        addSpaced(weeklyHeader, entry, 6);
        addWeekDates();
        showWeekReview();
        scroll.scrollTo(0, 0);
    }

    private void addWeekDates() {
        weekStrip.setVisibility(View.VISIBLE);
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        int[][] states = {{android.R.attr.state_selected}, {}};
        ColorStateList fills = new ColorStateList(states,
                new int[]{paletteColor(R.attr.paletteAccent), paletteColor(R.attr.paletteSurface)});
        ColorStateList text = new ColorStateList(states,
                new int[]{paletteColor(R.attr.paletteOnAccent), paletteColor(R.attr.paletteInk)});
        ColorStateList ripple = ColorStateList.valueOf(
                (paletteColor(R.attr.paletteInk) & 0x00FFFFFF) | 0x33000000);
        for (int offset = 0; offset < 7; offset++) {
            LocalDate day = weekStart.plusDays(offset);
            Button date = new Button(this, null, android.R.attr.borderlessButtonStyle);
            date.setText(String.format(locale, "%s\n%d",
                    day.getDayOfWeek().getDisplayName(TextStyle.SHORT, locale), day.getDayOfMonth()));
            date.setContentDescription(format(day, FormatStyle.FULL));
            date.setAllCaps(false);
            date.setTextSize(12);
            date.setTextColor(text);
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dp(8));
            background.setColor(fills);
            date.setBackground(new RippleDrawable(ripple, background, null));
            date.setMinHeight(dp(48));
            date.setPadding(0, dp(4), 0, dp(4));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            weekStrip.addView(date, params);
            if (day.equals(reviewDay)) {
                selectedReviewDate = date;
                date.setSelected(true);
            }
            date.setOnClickListener(view -> {
                if (day.equals(reviewDay)) {
                    return;
                }
                selectedReviewDate.setSelected(false);
                selectedReviewDate = date;
                date.setSelected(true);
                reviewDay = day;
                showWeekReview();
                scroll.scrollTo(0, 0);
            });
        }
    }

    private void showWeekReview() {
        page.removeAllViews();
        LocalDate day = reviewDay;
        page.addView(label(format(day, FormatStyle.FULL), 18, R.attr.paletteInk, true));
        addSpaced(page, label(getString(R.string.daily_entry), 16, R.attr.paletteInk, true), 12);
        String body = store.dailyEntry(day);
        addSpaced(page, body.isEmpty()
                ? label(getString(R.string.no_daily_entry), 16, R.attr.paletteMuted, false)
                : label(body, 16, R.attr.paletteInk, false), 4);
        addSpaced(page, label(getString(R.string.tasks), 16, R.attr.paletteInk, true), 12);
        addTasks(page, day, LocalDate.now(), task -> taskRow(task, day, null));
    }

    @Override
    public void onBackPressed() {
        if (drawer.isDrawerVisible(Gravity.LEFT)) {
            collapseAppearance.run();
            drawer.closeDrawer(Gravity.LEFT);
        } else if (weekStart != null) {
            closeWeeklyEntry();
        } else if (backupOpen) {
            closeBackup();
        } else if (taskSelection != null) {
            exitTaskSelection();
        } else {
            super.onBackPressed();
        }
    }

    private void closeWeeklyEntry() {
        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(weeklyHeader.getWindowToken(), 0);
        navigation.navigate(false, () -> {
            weekStart = null;
            reviewDay = null;
            selectedReviewDate = null;
            weekStrip.removeAllViews();
            weekStrip.setVisibility(View.GONE);
            weeklyHeader.removeAllViews();
            weeklyHeaderScroll.setVisibility(View.GONE);
            returnToDay();
        });
    }

    private void returnToDay() {
        setDailyNavigation(true);
        selectDay(selectedDay);
    }

    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        if (weekStart == null && !backupOpen && taskSelection == null
                && !drawer.isDrawerOpen(Gravity.LEFT)) {
            unregisterBackCallback();
        } else if (backCallback == null) {
            backCallback = this::onBackPressed;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
        }
    }

    private void unregisterBackCallback() {
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
            backCallback = null;
        }
    }

    private EditText entryEditor(int hint, String body, int minLines, int maxLines) {
        EditText entry = new EditText(this);
        entry.setHint(hint);
        entry.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        entry.setGravity(Gravity.TOP | Gravity.START);
        entry.setMinLines(minLines);
        entry.setMaxLines(maxLines);
        entry.setText(body);
        entry.setSelection(entry.length());
        return entry;
    }

    private LinearLayout taskRow(TodoStore.Task task, LocalDate day, View control) {
        LinearLayout row = control == null ? new LinearLayout(this) : new InteractiveTaskRow();
        row.setId(R.id.task_row);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(paletteColor(R.attr.paletteSurface));
        background.setCornerRadius(dp(16));
        row.setBackground(background);

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(label(task.title(), 18, R.attr.paletteInk, true),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (control != null) {
            heading.addView(control, dp(48), dp(48));
        }
        row.addView(heading);
        boolean completed = task.isCompleteAsOf(day);
        TodoStore.TaskStatus status = task.statusOn(day);
        int statusText = switch (status) {
            case INCOMPLETE -> R.string.incomplete;
            case OVERDUE -> R.string.overdue;
            case COMPLETED -> R.string.completed;
            case COMPLETED_LATE -> R.string.completed_late;
        };
        addSpaced(row, label(getString(statusText), 15,
                status == TodoStore.TaskStatus.INCOMPLETE ? R.attr.paletteMuted : R.attr.paletteAccent, true), 4);
        addSpaced(row, label(getString(R.string.start_date, format(task.startDate())),
                14, R.attr.paletteMuted, false), 8);
        if (task.dueDate() != null) {
            boolean dueOnSelectedDay = day.equals(task.dueDate());
            row.addView(label(getString(R.string.due_date, format(task.dueDate())),
                    14, dueOnSelectedDay ? R.attr.paletteAccent : R.attr.paletteMuted, dueOnSelectedDay));
            if (!completed && dueOnSelectedDay) {
                row.addView(label(getString(R.string.due_today), 14, R.attr.paletteAccent, true));
            }
        }
        if (completed) {
            row.addView(label(getString(R.string.completion_date, format(task.completionDate())),
                    14, R.attr.paletteMuted, false));
        }
        return row;
    }

    private LinearLayout dailyTaskRow(TodoStore.Task task, LocalDate day, boolean isToday,
                                       Runnable updateSelectionHeader) {
        TaskSelection selection = taskSelection;
        boolean complete = task.isCompleteAsOf(day);
        boolean canToggle = isToday || complete;
        CheckBox check = new CheckBox(this);
        check.setId(R.id.task_check);
        check.setChecked(selection == null ? complete : selection.ids().contains(task.id()));
        check.setEnabled(selection != null || canToggle);
        int checkLabel = selection != null ? R.string.select_task
                : canToggle ? (complete ? R.string.undo_completion : R.string.mark_complete)
                : R.string.incomplete;
        check.setContentDescription(getString(R.string.task_control_label,
                task.title(), getString(checkLabel)));
        LinearLayout row = taskRow(task, day, check);
        row.setTag(task.id());

        if (selection != null) {
            updateTaskHighlight(row, check.isChecked());
            check.setOnCheckedChangeListener((view, checked) -> {
                if (checked) {
                    selection.ids().add(task.id());
                } else {
                    selection.ids().remove(task.id());
                }
                updateTaskHighlight(row, checked);
                updateSelectionHeader.run();
            });
            row.setOnClickListener(view -> check.toggle());
        } else {
            row.setOnClickListener(view -> new TaskForm().edit(task, row));
            View.OnLongClickListener select = view -> {
                taskSelection = new TaskSelection(day, new HashSet<>(Collections.singleton(task.id())));
                showDay();
                return true;
            };
            row.setOnLongClickListener(select);
            check.setOnLongClickListener(select);
            if (canToggle) {
                check.setOnCheckedChangeListener((view, checked) -> {
                    if (checked) {
                        store.complete(task.id(), LocalDate.now());
                    } else {
                        store.undoCompletion(task.id());
                    }
                    showDay();
                });
            }
        }
        return row;
    }

    private final class InteractiveTaskRow extends LinearLayout {
        InteractiveTaskRow() {
            super(MainActivity.this);
            StateListDrawable highlight = new StateListDrawable();
            int accent = paletteColor(R.attr.paletteAccent);
            highlight.addState(new int[]{android.R.attr.state_hovered},
                    new ColorDrawable(Color.argb(32, Color.red(accent), Color.green(accent),
                            Color.blue(accent))));
            highlight.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
            setForeground(highlight);
        }

        @Override
        public boolean onInterceptHoverEvent(MotionEvent event) {
            // Keep pointer hover on the row as it crosses the checkbox.
            int tool = event.getToolType(0);
            return event.isFromSource(InputDevice.SOURCE_MOUSE)
                    || tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
                    || super.onInterceptHoverEvent(event);
        }
    }

    private void updateTaskHighlight(LinearLayout row, boolean selected) {
        GradientDrawable background = (GradientDrawable) row.getBackground();
        background.setStroke(selected ? dp(2) : 0, paletteColor(R.attr.paletteAccent));
    }

    private record TaskSelection(LocalDate day, Set<Long> ids) {}

    private record DailyViewState(int scrollY, TaskSelection taskSelection, Bitmap outgoing) {}

    private void exitTaskSelection() {
        taskSelection = null;
        showDay();
    }

    private void confirmTaskDeletion(Set<Long> ids) {
        taskDeletionDialog = new AlertDialog.Builder(this)
                .setTitle(getResources().getQuantityString(R.plurals.delete_tasks, ids.size(), ids.size()))
                .setMessage(getResources().getQuantityString(R.plurals.delete_tasks_message, ids.size()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    try {
                        store.deleteTasks(ids);
                        exitTaskSelection();
                    } catch (SQLiteException failure) {
                        Toast.makeText(this, R.string.task_delete_failed, Toast.LENGTH_LONG).show();
                    }
                })
                .create();
        taskDeletionDialog.setOnDismissListener(dialog -> taskDeletionDialog = null);
        taskDeletionDialog.show();
    }

    private void chooseDate() {
        LocalDate today = LocalDate.now();
        LocalDate source = currentDay(today);
        // Keep the source day pinned while the calendar is open across a date change.
        selectedDay = source;
        dateCalendar = new MonthCalendar(this, source, today);
        dateCalendar.show(R.string.choose_date, day -> {
            if (day.equals(source)) {
                selectDay(day);
            } else {
                navigation.navigate(day.isAfter(source), () -> selectDay(day));
            }
        }, () -> {
            dateCalendar = null;
            if (source.equals(selectedDay) && source.equals(LocalDate.now())) {
                selectedDay = null;
            }
        });
    }

    private void selectDay(LocalDate day) {
        taskSelection = null;
        selectedDay = LocalDate.now().equals(day) ? null : day;
        showDay();
        scroll.scrollTo(0, 0);
    }

    private final class TaskForm {
        private Long taskId;
        private String originalTitle;
        private LocalDate chosenStartDate;
        private LocalDate dueDate;
        private LocalDate completionDate;
        private int activePicker;
        private Dialog dialog;
        private EditText title;
        private Button start;
        private Button due;
        private Button completion;
        private TextView error;
        private boolean returning;

        void edit(TodoStore.Task task, View row) {
            taskId = task.id();
            originalTitle = task.title();
            chosenStartDate = task.startDate();
            dueDate = task.dueDate();
            completionDate = task.completionDate();
            show(originalTitle, null, row);
        }

        void show(Bundle draft) {
            if (draft == null) {
                show(null, null, null);
                return;
            }
            if (draft.containsKey("taskId")) {
                taskId = draft.getLong("taskId");
                originalTitle = draft.getString("originalTitle");
            }
            chosenStartDate = restoreDate(draft.getString("chosenStartDate"));
            dueDate = restoreDate(draft.getString("dueDate"));
            completionDate = restoreDate(draft.getString("completionDate"));
            show(draft.getString("title"), draft, null);
        }

        private void show(String initialTitle, Bundle draft, View row) {
            boolean editing = taskId != null;
            LinearLayout form = new LinearLayout(MainActivity.this);
            dialog = new Dialog(MainActivity.this, palette.themeResId) {
                @Override
                public void cancel() {
                    if (editing) {
                        submitEdit(form);
                    } else {
                        super.cancel();
                    }
                }

                @Override
                public boolean dispatchTouchEvent(MotionEvent event) {
                    return returning || super.dispatchTouchEvent(event);
                }
            };
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setTitle(editing ? R.string.edit_task : R.string.add_task);
            dialog.setCanceledOnTouchOutside(false);
            taskForm = this;
            Window backgroundWindow = MainActivity.this.getWindow();
            int backgroundInputMode = backgroundWindow.getAttributes().softInputMode;
            if (!editing) {
                // Keep the activity's viewport fixed while the capture window owns the keyboard.
                backgroundWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            }
            dialog.setOnDismissListener(ignored -> {
                taskForm = null;
                if (!editing) {
                    backgroundWindow.setSoftInputMode(backgroundInputMode);
                }
            });

            form.setOrientation(LinearLayout.VERTICAL);
            LinearLayout actions = new LinearLayout(MainActivity.this);
            if (editing) {
                form.setBackgroundColor(paletteColor(R.attr.paletteScreen));
                form.addView(editorHeader(R.string.edit_task, view -> submitEdit(form)));
            }

            LinearLayout input = new LinearLayout(MainActivity.this);
            input.setOrientation(LinearLayout.VERTICAL);
            input.setPadding(dp(20), dp(12), dp(20), dp(20));
            title = new EditText(MainActivity.this);
            title.setId(R.id.task_title);
            title.setHint(R.string.task_title);
            title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            title.setSingleLine(true);
            if (!editing) {
                title.setTextSize(19);
                title.setMinHeight(dp(48));
            }
            if (initialTitle != null) {
                title.setText(initialTitle);
                title.setSelection(title.length());
            }
            if (editing) {
                addSpaced(input, title, 0);
            } else {
                actions.setGravity(Gravity.CENTER_VERTICAL);
                actions.addView(title, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                ImageButton save = captureButton(R.drawable.ic_save_task, R.string.save_task,
                        10, view -> submitCapture(false));
                LinearLayout.LayoutParams square = new LinearLayout.LayoutParams(dp(48), dp(48));
                square.setMarginStart(dp(10));
                actions.addView(save, square);
                addSpaced(input, actions, 0);
            }

            error = label("", 14, R.attr.paletteError, false);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            error.setVisibility(View.GONE);

            start = button(R.string.choose_start_date, view -> openStartCalendar(null));
            updateStartDate();
            addSpaced(input, start, 12);

            due = button(R.string.choose_due_date, view -> openDueCalendar(null));
            due.setText(taskDate(R.string.due_date, dueDate));
            addSpaced(input, due, 6);
            if (editing) {
                completion = button(R.string.choose_completion_date, view -> openCompletionCalendar(null));
                completion.setText(taskDate(R.string.completion_date, completionDate));
                addSpaced(input, completion, 6);
            }
            addSpaced(input, error, 6);

            ScrollView contents = editing ? new ScrollView(MainActivity.this)
                    : new ScrollView(MainActivity.this) {
                        @Override
                        protected void onMeasure(int widthSpec, int heightSpec) {
                            if (MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) {
                                // A weighted sibling does not reserve height during the first pass.
                                int available = MeasureSpec.getSize(heightSpec);
                                int limit = Math.max(0, available - dp(CAPTURE_OUTSIDE_MIN_HEIGHT));
                                heightSpec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST);
                            }
                            super.onMeasure(widthSpec, heightSpec);
                        }
                    };
            contents.addView(input);
            if (!editing) {
                View outside = new View(MainActivity.this);
                outside.setContentDescription(getString(R.string.close_task_capture));
                outside.setOnClickListener(view -> submitCapture(true));
                form.addView(outside, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
                contents.setBackground(Palette.sheetSurface(MainActivity.this));
            }
            form.addView(contents, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    editing ? 0 : LinearLayout.LayoutParams.WRAP_CONTENT, editing ? 1 : 0));
            dialog.setContentView(form);
            Window window = dialog.getWindow();
            applyWindowInsets(window, form);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(MATCH_PARENT, MATCH_PARENT);
            if (editing) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setWindowAnimations(0);
            } else {
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setDimAmount(0.36f);
                window.setWindowAnimations(
                        ValueAnimator.areAnimatorsEnabled() ? R.style.MonthPickerAnimation : 0);
            }
            title.requestFocus();
            int keyboard = draft != null ? WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
                    : editing ? WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    : WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE;
            window.setSoftInputMode(keyboard | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            dialog.show();
            if (row != null && ValueAnimator.areAnimatorsEnabled()) {
                OneShotPreDrawListener.add(form, () -> animateEditor(form, row, true, dialog, 1f));
            }
            if (draft != null) {
                int picker = draft.getInt("activePicker");
                if (picker == R.string.choose_start_date) {
                    openStartCalendar(draft.getBundle("calendar"));
                } else if (picker == R.string.choose_due_date) {
                    openDueCalendar(draft.getBundle("calendar"));
                } else if (picker == R.string.choose_completion_date) {
                    openCompletionCalendar(draft.getBundle("calendar"));
                }
            }
        }

        private void submitEdit(View form) {
            if (returning) {
                return;
            }
            String enteredTitle = title.getText().toString();
            if (isBlankTitle(enteredTitle)) {
                showTitleError();
                return;
            }
            String newTitle = enteredTitle.equals(originalTitle) ? null : enteredTitle.trim();
            if (!save(newTitle)) {
                return;
            }
            returning = true;
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(title.getWindowToken(), 0);
            showDay();
            if (ValueAnimator.areAnimatorsEnabled()) {
                OneShotPreDrawListener.add(page, () ->
                        animateEditor(form, page.findViewWithTag(taskId), false, dialog, 1f));
            } else {
                dialog.dismiss();
            }
        }

        private void submitCapture(boolean closeSheet) {
            String enteredTitle = title.getText().toString();
            if (isBlankTitle(enteredTitle)) {
                if (closeSheet) {
                    dialog.dismiss();
                } else {
                    showTitleError();
                }
                return;
            }
            if (!save(enteredTitle.trim())) {
                return;
            }
            if (closeSheet) {
                dialog.dismiss();
            } else {
                chosenStartDate = null;
                dueDate = null;
                updateStartDate();
                due.setText(taskDate(R.string.due_date, null));
                error.setVisibility(View.GONE);
                title.setText("");
                title.setError(null);
                title.requestFocus();
            }
            showDay();
        }

        private boolean isBlankTitle(String value) {
            return value.codePoints().allMatch(
                    c -> Character.isWhitespace(c) || Character.isSpaceChar(c));
        }

        private void showTitleError() {
            title.requestFocus();
            title.setError(getString(R.string.title_required));
        }

        Bundle saveDraft() {
            Bundle draft = new Bundle();
            draft.putString("title", title.getText().toString());
            if (taskId != null) {
                draft.putLong("taskId", taskId);
                draft.putString("originalTitle", originalTitle);
            }
            if (chosenStartDate != null) {
                draft.putString("chosenStartDate", chosenStartDate.toString());
            }
            if (dueDate != null) {
                draft.putString("dueDate", dueDate.toString());
            }
            if (completionDate != null) {
                draft.putString("completionDate", completionDate.toString());
            }
            if (activePicker != 0 && dateCalendar != null) {
                draft.putInt("activePicker", activePicker);
                draft.putBundle("calendar", dateCalendar.savePosition());
            }
            return draft;
        }

        private LocalDate restoreDate(String date) {
            return date == null ? null : LocalDate.parse(date);
        }

        private LocalDate effectiveStartDate() {
            return chosenStartDate == null ? LocalDate.now() : chosenStartDate;
        }

        void updateStartDate() {
            start.setText(taskDate(R.string.start_date, effectiveStartDate()));
        }

        private void openStartCalendar(Bundle position) {
            openCalendar(R.string.choose_start_date, effectiveStartDate(), picked -> {
                chosenStartDate = picked;
                updateStartDate();
            }, false, position);
        }

        private void openDueCalendar(Bundle position) {
            LocalDate initial = dueDate == null ? effectiveStartDate() : dueDate;
            openCalendar(R.string.choose_due_date, initial, picked -> {
                dueDate = picked;
                due.setText(taskDate(R.string.due_date, dueDate));
            }, dueDate != null, position);
        }

        private void openCompletionCalendar(Bundle position) {
            LocalDate today = LocalDate.now();
            LocalDate start = effectiveStartDate();
            LocalDate initial = completionDate;
            if (initial == null) {
                initial = start.isAfter(today) ? start : today;
            }
            openCalendar(R.string.choose_completion_date, initial, picked -> {
                completionDate = picked;
                completion.setText(taskDate(R.string.completion_date, completionDate));
            }, completionDate != null, position);
        }

        private void openCalendar(int caption, LocalDate initial, Consumer<LocalDate> updateDate,
                                  boolean canClear, Bundle position) {
            Consumer<LocalDate> selectDate = picked -> {
                updateDate.accept(picked);
                error.setVisibility(View.GONE);
            };
            activePicker = caption;
            Supplier<LocalDate> earliestDate = caption == R.string.choose_start_date
                    ? () -> null : this::effectiveStartDate;
            dateCalendar = new MonthCalendar(MainActivity.this, initial, LocalDate.now(), position,
                    earliestDate, caption == R.string.choose_completion_date);
            dateCalendar.show(caption, selectDate, () -> {
                activePicker = 0;
                dateCalendar = null;
            }, canClear ? () -> selectDate.accept(null) : null);
        }

        private String taskDate(int field, LocalDate date) {
            return getString(field, date == null ? getString(R.string.date_not_set)
                    : format(date, FormatStyle.LONG));
        }

        private boolean save(String newTitle) {
            try {
                TodoStore.DateUpdate result = taskId == null
                        ? store.add(newTitle, effectiveStartDate(), dueDate)
                        : store.editTask(taskId, newTitle, effectiveStartDate(), dueDate,
                                completionDate, LocalDate.now());
                switch (result) {
                    case SAVED -> { return true; }
                    case DUE_BEFORE_START -> error.setText(R.string.due_before_start);
                    case COMPLETION_BEFORE_START -> error.setText(R.string.completion_before_start);
                    case COMPLETION_IN_FUTURE -> error.setText(R.string.completion_in_future);
                }
            } catch (SQLiteException failure) {
                error.setText(taskId == null ? R.string.task_add_failed : R.string.task_edit_failed);
            }
            updateStartDate();
            error.setVisibility(View.VISIBLE);
            OneShotPreDrawListener.add(error, () -> error.requestRectangleOnScreen(
                    new Rect(0, 0, error.getWidth(), error.getHeight()), true));
            return false;
        }
    }

    private int paletteColor(int attribute) {
        return Palette.color(this, attribute);
    }

    private TextView label(String text, int size, int colorAttribute, boolean bold) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(paletteColor(colorAttribute));
        if (bold) {
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return label;
    }

    private Button button(int text, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(paletteColor(R.attr.paletteAccent));
        button.setOnClickListener(action);
        return button;
    }

    private ImageButton captureButton(int icon, int description, int radius,
                                      View.OnClickListener action) {
        ImageButton button = new ImageButton(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(paletteColor(R.attr.paletteAccent));
        shape.setCornerRadius(dp(radius));
        ColorStateList ripple = ColorStateList.valueOf(paletteColor(R.attr.paletteWash));
        button.setBackground(new RippleDrawable(ripple, shape, null));
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(paletteColor(R.attr.paletteOnAccent)));
        button.setScaleType(ImageButton.ScaleType.CENTER);
        button.setPadding(0, 0, 0, 0);
        button.setContentDescription(getString(description));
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

    private void applyWindowInsets(Window window, View root) {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                int types = WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout();
                int adjustment = window.getAttributes().softInputMode
                        & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST;
                if (adjustment != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING) {
                    types |= WindowInsets.Type.ime();
                }
                var safe = insets.getInsets(types);
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
    }

    private String format(LocalDate date) {
        return format(date, FormatStyle.MEDIUM);
    }

    private String format(LocalDate date, FormatStyle style) {
        return date.format(DateTimeFormatter.ofLocalizedDate(style)
                .withLocale(getResources().getConfiguration().getLocales().get(0)));
    }
}
