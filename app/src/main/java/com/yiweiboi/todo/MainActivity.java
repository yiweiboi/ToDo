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
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.AnimationUtils;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import androidx.core.view.OneShotPreDrawListener;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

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
    private static final int ADD_BUTTON_SIZE = 58;
    private static final int ADD_BUTTON_MARGIN = 18;
    private static final int CAPTURE_OUTSIDE_MIN_HEIGHT = 32;
    private static final int SHEET_SLIDE_DURATION = 200;

    private TodoStore store;
    private ScrollView scroll;
    private ImageButton addTaskButton;
    private LinearLayout page;
    private DailyDrawer drawer;
    private NavigationTransition navigation;
    private Runnable collapseAppearance;
    private Button todayDestination;
    private LinearLayout dailyHeader;
    private FrameLayout dailyHeaderArea;
    private TextView dayTitle;
    private TextView dayDate;
    private LinearLayout weekStrip;
    private LinearLayout weekReview;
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
    private Dialog taskDeletionDialog;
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

        createDailyHeader();
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(21), 0, dp(21), dp(22));
        scroll.addView(page);
        addTaskButton = captureButton(R.drawable.ic_add_task, R.string.add_task,
                ADD_BUTTON_SIZE / 2, view -> new TaskForm().show(null));
        addTaskButton.setElevation(dp(4));
        addTaskButton.setVisibility(View.GONE);
        addDrawer();
        applyWindowInsets(getWindow(), drawer);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(drawer);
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
        TaskSelection selection = taskSelection;
        drawer.setEnabledForDailyView(selection == null);
        updateBackCallback();
        boolean isToday = day.equals(today);
        boolean showAdd = isToday && selection == null;
        addTaskButton.setVisibility(showAdd ? View.VISIBLE : View.GONE);
        page.removeAllViews();
        int bottomPadding = isToday ? ADD_BUTTON_SIZE + ADD_BUTTON_MARGIN + 14 : 22;
        page.setPadding(dp(21), 0, dp(21), dp(bottomPadding));

        dayTitle.setText(relativeDayTitle(today, day));
        dayDate.setText(formatDayHeading(day));
        todayDestination.setBackground(pressBackground(
                isToday ? R.attr.paletteWash : R.attr.paletteSurface, 10));
        todayDestination.setTextColor(paletteColor(isToday ? R.attr.paletteAccent : R.attr.paletteInk));
        List<TodoStore.Task> records = store.forDay(day, today);
        int remaining = (int) records.stream().filter(task -> !task.isCompleteAsOf(day)).count();
        Runnable updateSelectionHeader = null;
        dailyHeaderArea.removeAllViews();
        dailyHeader.setVisibility(selection == null ? View.VISIBLE : View.INVISIBLE);
        dailyHeaderArea.addView(dailyHeader, MATCH_PARENT, WRAP_CONTENT);
        page.addView(dailyHeaderArea);
        if (selection != null) {
            updateSelectionHeader = addTaskSelectionHeader(selection, records.size());
        }
        addDailyTaskHeading(remaining, selection != null);
        addTasks(page, records, day, true, isToday, updateSelectionHeader);
        if (!day.isAfter(today)) {
            addDailyEntryCard(day);
        }
    }

    private void showDayAfterTaskToggle(long toggledTaskId) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            showDay();
            return;
        }
        Map<Long, Float> oldPositions = new HashMap<>();
        int oldScrollY = scroll.getScrollY();
        for (int index = 0; index < page.getChildCount(); index++) {
            View row = page.getChildAt(index);
            if (row.getTag() instanceof Long taskId) {
                oldPositions.put(taskId, row.getY() - oldScrollY);
            }
        }

        showDay();
        View toggledRow = page.findViewWithTag(toggledTaskId);
        if (toggledRow == null) return;
        OneShotPreDrawListener.add(toggledRow, () -> {
            int scrollY = scroll.getScrollY();
            int viewportHeight = scroll.getHeight();
            PathInterpolator easing = new PathInterpolator(.2f, .7f, .24f, 1f);
            for (int index = 0; index < page.getChildCount(); index++) {
                View row = page.getChildAt(index);
                Float oldY = oldPositions.get(row.getTag());
                if (oldY == null) continue;
                int newY = row.getTop() - scrollY;
                int height = row.getHeight();
                if (oldY == newY || Math.max(oldY, newY) + height <= 0
                        || Math.min(oldY, newY) >= viewportHeight) continue;

                if (row == toggledRow) {
                    Drawable originalBackground = row.getBackground();
                    row.setBackgroundColor(paletteColor(R.attr.paletteScreen));
                    row.setTranslationZ(dp(2));
                    row.animate().withEndAction(() -> {
                        row.setTranslationZ(0);
                        row.setBackground(originalBackground);
                    });
                }
                row.setTranslationY(oldY - newY);
                row.animate().translationY(0).setDuration(240).setInterpolator(easing).start();
            }
        });
    }

    private void addDailyTaskHeading(int remaining, boolean selecting) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(44));
        header.addView(tasksHeading());
        TextView count = label(getString(R.string.tasks_remaining, remaining),
                12, R.attr.paletteMuted, false);
        count.setPaddingRelative(dp(5), 0, 0, 0);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        count.setVisibility(selecting ? View.INVISIBLE : View.VISIBLE);
        header.addView(count, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        page.addView(header);
    }

    private Runnable addTaskSelectionHeader(TaskSelection selection, int taskCount) {
        LinearLayout header = dailyHeaderContent();
        LinearLayout controls = addDailyHeaderControls(header);
        controls.addView(selectionHeaderButton(R.drawable.ic_selection_close, R.string.exit_selection,
                view -> exitTaskSelection()));
        controls.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        controls.addView(selectionHeaderButton(R.drawable.ic_selection_options, R.string.selection_options, view -> {
            PopupMenu menu = new PopupMenu(this, view, Gravity.END);
            menu.getMenu().add(R.string.select_all).setEnabled(selection.ids().size() < taskCount)
                    .setOnMenuItemClickListener(item -> {
                        for (int index = 0; index < page.getChildCount(); index++) {
                            View row = page.getChildAt(index);
                            if (row.getId() == R.id.task_row) {
                                CheckBox check = row.findViewById(R.id.task_check);
                                check.setChecked(true);
                            }
                        }
                        return true;
                    });
            menu.getMenu().add(R.string.delete).setEnabled(!selection.ids().isEmpty())
                    .setOnMenuItemClickListener(item -> {
                        confirmTaskDeletion(new HashSet<>(selection.ids()), this::exitTaskSelection);
                        return true;
                    });
            menu.show();
        }));
        TextView count = pageHeading("");
        count.setSingleLine(true);
        count.setEllipsize(TextUtils.TruncateAt.END);
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addSpaced(header, count, 0);
        dailyHeaderArea.addView(header, MATCH_PARENT, WRAP_CONTENT);
        Runnable update = () -> count.setText(getString(R.string.tasks_selected, selection.ids().size()));
        update.run();
        return update;
    }

    private TextView tasksHeading() {
        TextView title = label(getString(R.string.tasks), 17, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            title.setAccessibilityHeading(true);
        }
        return title;
    }

    private void createDailyHeader() {
        dailyHeaderArea = new FrameLayout(this);
        dailyHeader = dailyHeaderContent();
        LinearLayout navigation = addDailyHeaderControls(dailyHeader);
        Button menu = headerButton("☰", R.string.open_menu, view -> drawer.open());
        menu.setTextColor(paletteColor(R.attr.paletteInk));
        navigation.addView(menu);
        navigation.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        navigation.addView(headerButton("‹", R.string.previous_day, view -> stepDay(-1)));
        dayDate = label("", 13, R.attr.paletteMuted, false);
        dayDate.setId(R.id.day_date);
        dayDate.setGravity(Gravity.CENTER);
        dayDate.setMaxLines(2);
        dayDate.setMinWidth(dp(112));
        navigation.addView(dayDate, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        navigation.addView(headerButton("›", R.string.next_day, view -> stepDay(1)));

        dayTitle = pageHeading("");
        addSpaced(dailyHeader, dayTitle, 0);
    }

    private LinearLayout dailyHeaderContent() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(0, 0, 0, dp(20));
        return header;
    }

    private LinearLayout addDailyHeaderControls(LinearLayout header) {
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        position.setMargins(-dp(4), dp(12), -dp(4), dp(8));
        header.addView(controls, position);
        return controls;
    }

    private ImageButton selectionHeaderButton(int icon, int description, View.OnClickListener action) {
        ImageButton button = new ImageButton(this, null, android.R.attr.borderlessButtonStyle);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(paletteColor(R.attr.paletteInk)));
        button.setPadding(0, 0, 0, 0);
        button.setScaleType(ImageButton.ScaleType.CENTER);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        button.setContentDescription(getString(description));
        button.setOnClickListener(action);
        return button;
    }

    private Button headerButton(String symbol, int description, View.OnClickListener action) {
        Button control = button(description, action);
        control.setText(symbol);
        control.setTextSize(22);
        control.setContentDescription(getString(description));
        control.setMinimumWidth(0);
        control.setMinWidth(0);
        control.setPadding(0, 0, 0, 0);
        control.setMinHeight(0);
        control.setMinimumHeight(0);
        control.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        return control;
    }

    private ImageButton backButton(int description, View.OnClickListener action) {
        ImageButton control = new ImageButton(this, null, android.R.attr.borderlessButtonStyle);
        control.setImageResource(R.drawable.ic_save_task);
        control.setImageTintList(ColorStateList.valueOf(paletteColor(R.attr.paletteAccent)));
        control.setScaleType(ImageButton.ScaleType.CENTER);
        control.setRotation(-90);
        control.setContentDescription(getString(description));
        control.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        control.setOnClickListener(action);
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

    private void addDrawer() {
        LinearLayout destinations = new LinearLayout(this);
        destinations.setOrientation(LinearLayout.VERTICAL);
        destinations.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout drawerHeading = new LinearLayout(this);
        drawerHeading.setGravity(Gravity.CENTER_VERTICAL);
        drawerHeading.addView(label(getString(R.string.app_name), 17, R.attr.paletteInk, true),
                new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        drawerHeading.addView(headerButton("×", R.string.close_menu,
                view -> drawer.close()));
        destinations.addView(drawerHeading);
        todayDestination = addDestination(destinations, R.string.today,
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
        if (Build.VERSION.SDK_INT >= 28) {
            panel.setAccessibilityPaneTitle(getString(R.string.navigation_menu));
        }
        navigation = new NavigationTransition(scroll);
        FrameLayout body = new FrameLayout(this);
        body.addView(navigation, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        FrameLayout.LayoutParams addPosition = new FrameLayout.LayoutParams(
                dp(ADD_BUTTON_SIZE), dp(ADD_BUTTON_SIZE), Gravity.BOTTOM | Gravity.END);
        addPosition.setMarginEnd(dp(ADD_BUTTON_MARGIN));
        addPosition.bottomMargin = dp(ADD_BUTTON_MARGIN);
        body.addView(addTaskButton, addPosition);
        drawer = new DailyDrawer(body, panel);
        setDailyNavigation(true);
    }

    private Runnable addAppearance(LinearLayout destinations) {
        RadioGroup options = new RadioGroup(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPaddingRelative(dp(5), 0, 0, 0);
        LinearLayout appearance = new LinearLayout(this);
        appearance.setGravity(Gravity.CENTER_VERTICAL);
        appearance.setMinimumHeight(dp(42));
        appearance.setPaddingRelative(dp(11), 0, dp(11), 0);
        appearance.setBackground(pressBackground(R.attr.paletteSurface, 10));
        appearance.setOnClickListener(view ->
                setAppearanceExpanded(view, options, options.getVisibility() != View.VISIBLE));
        appearance.setContentDescription(getString(R.string.appearance_palette,
                getString(palette.labelResId)));
        appearance.setFocusable(true);
        appearance.addView(label(getString(R.string.appearance), 14, R.attr.paletteInk, false),
                new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        appearance.addView(label(getString(palette.labelResId), 11, R.attr.paletteMuted, false));
        addSpaced(destinations, appearance, 0);
        destinations.addView(options);

        for (Palette choice : Palette.values()) {
            RadioButton option = new RadioButton(this);
            option.setText(choice.labelResId);
            option.setMinHeight(dp(42));
            option.setButtonDrawable((Drawable) null);
            option.setPaddingRelative(dp(11), 0, dp(11), 0);
            option.setTextSize(14);
            option.setTextColor(paletteColor(choice == palette ? R.attr.paletteAccent : R.attr.paletteInk));
            option.setBackground(pressBackground(
                    choice == palette ? R.attr.paletteWash : R.attr.paletteSurface, 10));
            GradientDrawable swatch = new GradientDrawable();
            swatch.setShape(GradientDrawable.OVAL);
            swatch.setColor(Palette.color(new android.view.ContextThemeWrapper(this, choice.themeResId),
                    R.attr.paletteAccent));
            swatch.setBounds(0, 0, dp(11), dp(11));
            option.setCompoundDrawablePadding(dp(10));
            Drawable check = null;
            if (choice == palette) {
                check = getDrawable(R.drawable.ic_palette_check);
                check.setBounds(0, 0, dp(15), dp(15));
                check.setTint(paletteColor(R.attr.paletteAccent));
            }
            option.setCompoundDrawablesRelative(swatch, null, check, null);
            option.setOnClickListener(view -> selectPalette(choice));
            options.addView(option, LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            option.setChecked(choice == palette);
        }
        setAppearanceExpanded(appearance, options, false);
        return () -> setAppearanceExpanded(appearance, options, false);
    }

    private void setAppearanceExpanded(View appearance, RadioGroup options, boolean expanded) {
        options.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (Build.VERSION.SDK_INT >= 30) {
            appearance.setStateDescription(getString(expanded ? R.string.appearance_expanded
                    : R.string.appearance_collapsed));
        }
    }

    private void selectPalette(Palette choice) {
        drawer.close();
        if (palette != choice) {
            palette = choice;
            dailyViewBeforePaletteChange = new DailyViewState(
                    scroll.getScrollY(), taskSelection, navigation.capture());
            recreate();
        }
    }

    private Button addDestination(LinearLayout panel, int title, Runnable action) {
        Button destination = button(title, view -> {
            drawer.close();
            action.run();
        });
        destination.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        destination.setMinHeight(dp(49));
        destination.setTextColor(paletteColor(R.attr.paletteInk));
        destination.setBackground(pressBackground(R.attr.paletteSurface, 10));
        addSpaced(panel, destination, 0);
        return destination;
    }

    private LocalDate currentDay(LocalDate today) {
        return selectedDay == null ? today : selectedDay;
    }

    private final class DailyDrawer extends FrameLayout {
        private static final int SLIDE_DURATION = 180;
        private final View body;
        private final View panel;
        private final View scrim;
        private boolean enabled = true;
        private boolean closing;
        private float downX;
        private float downY;
        private boolean tracking;
        private boolean consumingSwipe;

        DailyDrawer(View body, View panel) {
            super(MainActivity.this);
            this.body = body;
            this.panel = panel;
            addView(body, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
            scrim = new View(MainActivity.this);
            scrim.setBackgroundColor(0x61000000);
            scrim.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            scrim.setOnClickListener(view -> close());
            scrim.setVisibility(GONE);
            addView(scrim, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
            panel.setVisibility(GONE);
            panel.setClickable(true);
            panel.setElevation(dp(8));
            addView(panel, new LayoutParams(dp(270), MATCH_PARENT, Gravity.LEFT));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int available = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            panel.getLayoutParams().width = Math.min(dp(270), Math.round(.79f * available));
            super.onMeasure(widthSpec, heightSpec);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            updateGestureExclusion();
        }

        void setEnabledForDailyView(boolean enabled) {
            this.enabled = enabled;
            if (!enabled) {
                tracking = false;
                close();
            }
            updateGestureExclusion();
        }

        private void updateGestureExclusion() {
            if (Build.VERSION.SDK_INT < 29) return;
            int left = getPaddingLeft();
            int top = getPaddingTop();
            int right = Math.min(getWidth() - getPaddingRight(), left + dp(34));
            int bottom = Math.min(getHeight() - getPaddingBottom(), top + dp(200));
            // The upper edge strip starts below the status bar and leaves room for system Back.
            setSystemGestureExclusionRects(enabled && left < right && top < bottom
                    ? Collections.singletonList(new Rect(left, top, right, bottom))
                    : Collections.emptyList());
        }

        boolean isOpen() {
            return panel.getVisibility() == VISIBLE;
        }

        void open() {
            if (!enabled || isOpen()) return;
            collapseAppearance.run();
            scrim.setVisibility(VISIBLE);
            panel.setVisibility(VISIBLE);
            body.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            if (ValueAnimator.areAnimatorsEnabled()) {
                panel.setTranslationX(-panel.getLayoutParams().width);
                panel.animate().translationX(0).setDuration(SLIDE_DURATION)
                        .setInterpolator(new PathInterpolator(0f, 0f, .58f, 1f)).start();
                scrim.setAlpha(0);
                scrim.animate().alpha(1).setDuration(SLIDE_DURATION).start();
            }
            updateBackCallback();
        }

        void close() {
            if (!isOpen() || closing) return;
            closing = true;
            tracking = false;
            panel.animate().cancel();
            scrim.animate().cancel();
            if (ValueAnimator.areAnimatorsEnabled()) {
                panel.animate().translationX(-panel.getWidth()).setDuration(SLIDE_DURATION)
                        .setInterpolator(new PathInterpolator(.42f, 0f, 1f, 1f))
                        .withEndAction(this::finishClosing).start();
                scrim.animate().alpha(0).setDuration(SLIDE_DURATION).start();
            } else {
                finishClosing();
            }
        }

        private void finishClosing() {
            panel.setTranslationX(0);
            panel.setVisibility(GONE);
            scrim.animate().cancel();
            scrim.setVisibility(GONE);
            scrim.setAlpha(1);
            closing = false;
            body.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            collapseAppearance.run();
            updateBackCallback();
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (closing) return true;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                consumingSwipe = false;
                downX = event.getX();
                downY = event.getY();
                tracking = enabled;
            } else if (consumingSwipe) {
                return true;
            } else if (tracking && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)) {
                float dx = event.getX() - downX;
                float dy = Math.abs(event.getY() - downY);
                float travel = isOpen() ? -dx : dx;
                if (travel >= dp(38) && travel >= 1.4f * dy) {
                    tracking = false;
                    consumingSwipe = true;
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    if (dx > 0) open();
                    else close();
                    return true;
                }
                if (action == MotionEvent.ACTION_UP || (dy >= dp(24) && dy > Math.abs(dx))) {
                    tracking = false;
                }
            } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                tracking = false;
            }
            return super.dispatchTouchEvent(event) || tracking;
        }
    }

    private void setDailyNavigation(boolean enabled) {
        if (!enabled) {
            taskSelection = null;
            addTaskButton.setVisibility(View.GONE);
        }
        drawer.setEnabledForDailyView(enabled);
        updateBackCallback();
    }

    private void showBackup() {
        selectedDay = currentDay(LocalDate.now());
        backupOpen = true;
        setDailyNavigation(false);
        page.removeAllViews();
        page.setPadding(dp(21), 0, dp(21), dp(22));
        addSecondaryHeader(R.string.backup, view -> closeBackup());
        LinearLayout actions = new LinearLayout(this);
        actions.addView(button(R.string.export_backup, view -> chooseBackupFile(EXPORT_BACKUP)));
        actions.addView(button(R.string.restore_backup, view -> chooseBackupFile(RESTORE_BACKUP)));
        addSpaced(page, label(getString(R.string.local_backup), 17, R.attr.paletteInk, true), 0);
        addSpaced(page, actions, 0);
        scroll.scrollTo(0, 0);
    }

    private void addSecondaryHeader(int title, View.OnClickListener back) {
        LinearLayout.LayoutParams backPosition = new LinearLayout.LayoutParams(dp(44), dp(44));
        backPosition.setMargins(-dp(4), dp(12), 0, dp(8));
        page.addView(backButton(R.string.back, back), backPosition);
        TextView heading = pageHeading(getString(title));
        LinearLayout.LayoutParams headingPosition = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        headingPosition.bottomMargin = dp(20);
        page.addView(heading, headingPosition);
    }

    private TextView pageHeading(String title) {
        TextView heading = label(title, 33, R.attr.paletteInk, true);
        heading.setLetterSpacing(-.055f);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        return heading;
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

    private void addTasks(LinearLayout container, List<TodoStore.Task> records, LocalDate day,
                          boolean daily, boolean canToggle, Runnable updateSelectionHeader) {
        if (records.isEmpty()) {
            addSpaced(container, label(getString(R.string.no_tasks), 14, R.attr.paletteMuted, false), 4);
        }
        for (int index = 0; index < records.size(); index++) {
            if (index > 0) addDivider(container);
            container.addView(taskRow(records.get(index), day, daily, canToggle, updateSelectionHeader));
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
        card.setPadding(dp(14), dp(12), dp(14), dp(13));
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
        preview.setLineSpacing(dp(5), 1f);
        addSpaced(card, preview, 6);
        addSpaced(page, card, 17);
    }

    private final class DailyEntryEditor {
        private final LocalDate day;
        private Dialog dialog;
        private EditText entry;
        private EditorTransition transition;
        private boolean returning;

        DailyEntryEditor(LocalDate day) {
            this.day = day;
        }

        void show(String body, View card) {
            LinearLayout editor = new LinearLayout(MainActivity.this);
            editor.setOrientation(LinearLayout.VERTICAL);
            editor.addView(editorHeader(R.string.daily_entry, view -> saveAndReturn(), null));

            LinearLayout contents = new LinearLayout(MainActivity.this);
            contents.setOrientation(LinearLayout.VERTICAL);
            contents.setPaddingRelative(dp(21), 0, dp(21), dp(22));
            contents.addView(label(format(day, FormatStyle.FULL), 14, R.attr.paletteMuted, false));
            entry = entryEditor(R.string.daily_entry_hint, body, 1, Integer.MAX_VALUE);
            LinearLayout.LayoutParams entryPosition = new LinearLayout.LayoutParams(
                    MATCH_PARENT, Math.max(dp(210), navigation.getHeight() / 2));
            entryPosition.topMargin = dp(6);
            contents.addView(entry, entryPosition);
            ScrollView editorScroll = new ScrollView(MainActivity.this);
            editorScroll.addView(contents);
            editor.addView(editorScroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

            dialog = new Dialog(MainActivity.this, palette.themeResId) {
                @Override
                public void cancel() {
                    saveAndReturn();
                }

                @Override
                public boolean onKeyUp(int keyCode, KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                        cancel();
                        return true;
                    }
                    return super.onKeyUp(keyCode, event);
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
            transition = installEditor(dialog, editor);
            editor.setFocusableInTouchMode(true);
            editor.requestFocus();
            dialog.show();
            if (ValueAnimator.areAnimatorsEnabled()) {
                OneShotPreDrawListener.add(transition, () -> transition.play(card, true, true, null));
            }
        }

        Bundle saveDraft() {
            Bundle draft = new Bundle();
            draft.putString(SELECTED_DAY, day.toString());
            draft.putString("body", entry.getText().toString());
            return draft;
        }

        private void saveAndReturn() {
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
            returnFromEditor(transition, dialog, day, true);
        }
    }

    private LinearLayout editorHeader(int title, View.OnClickListener saveAction, View options) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPaddingRelative(dp(17), dp(12), dp(17), dp(20));
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(backButton(R.string.save_and_return, saveAction));
        if (options != null) {
            controls.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
            controls.addView(options);
        }
        header.addView(controls, MATCH_PARENT, WRAP_CONTENT);
        TextView heading = label(getString(title), 26, R.attr.paletteInk, true);
        if (Build.VERSION.SDK_INT >= 28) {
            heading.setAccessibilityHeading(true);
        }
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        position.setMarginStart(dp(4));
        position.topMargin = dp(8);
        header.addView(heading, position);
        return header;
    }

    private EditorTransition installEditor(Dialog dialog, View content) {
        FrameLayout root = new FrameLayout(this);
        EditorTransition transition = new EditorTransition(navigation, content);
        root.addView(transition, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        dialog.setContentView(root);
        Window window = dialog.getWindow();
        applyWindowInsets(window, root);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(MATCH_PARENT, MATCH_PARENT);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setWindowAnimations(0);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return transition;
    }

    private void returnFromEditor(EditorTransition transition, Dialog dialog, Object tag, boolean journal) {
        int scrollPosition = scroll.getScrollY();
        showDay();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            dialog.dismiss();
            return;
        }
        OneShotPreDrawListener.add(page, () -> {
            scroll.scrollTo(0, scrollPosition);
            transition.play(page.findViewWithTag(tag), journal, false, dialog::dismiss);
        });
    }

    private void showWeeklyEntry() {
        selectedDay = currentDay(LocalDate.now());
        renderWeeklyEntry(TodoStore.startOfWeek(selectedDay), selectedDay);
    }

    private void renderWeeklyEntry(LocalDate monday, LocalDate initialReviewDay) {
        weekStart = monday;
        reviewDay = initialReviewDay;
        setDailyNavigation(false);
        page.removeAllViews();
        page.setPadding(dp(21), 0, dp(21), dp(22));
        addSecondaryHeader(R.string.weekly_entry, view -> closeWeeklyEntry());
        addSpaced(page, label(getString(R.string.week_range, format(monday),
                format(monday.plusDays(6))), 12, R.attr.paletteMuted, false), 0);
        LinearLayout notebook = panel(R.attr.paletteNote);
        LinearLayout noteHeading = new LinearLayout(this);
        noteHeading.setGravity(Gravity.CENTER_VERTICAL);
        TextView noteLabel = label(getString(R.string.weekly_note), 15, R.attr.paletteInk, true);
        noteHeading.addView(noteLabel, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        noteHeading.addView(label(getString(R.string.autosaved), 11, R.attr.paletteMuted, false));
        notebook.addView(noteHeading);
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
        entry.setId(View.generateViewId());
        noteLabel.setLabelFor(entry.getId());
        LinearLayout.LayoutParams notePosition = new LinearLayout.LayoutParams(MATCH_PARENT, dp(110));
        notePosition.topMargin = dp(6);
        notePosition.bottomMargin = dp(10);
        notebook.addView(entry, notePosition);
        addSpaced(page, notebook, 8);
        addSpaced(page, label(getString(R.string.daily_review), 17, R.attr.paletteInk, true), 14);
        weekStrip = new LinearLayout(this);
        weekStrip.setPadding(dp(4), dp(4), dp(4), dp(4));
        weekStrip.setBackground(rounded(R.attr.paletteNote, 12));
        addSpaced(page, weekStrip, 9);
        addWeekDates();
        weekReview = new LinearLayout(this);
        weekReview.setOrientation(LinearLayout.VERTICAL);
        addSpaced(page, weekReview, 13);
        showWeekReview();
        scroll.scrollTo(0, 0);
    }

    private void addWeekDates() {
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        int[][] states = {{android.R.attr.state_selected}, {}};
        ColorStateList fills = new ColorStateList(states,
                new int[]{paletteColor(R.attr.paletteAccent), paletteColor(R.attr.paletteNote)});
        ColorStateList text = new ColorStateList(states,
                new int[]{paletteColor(R.attr.paletteOnAccent), paletteColor(R.attr.paletteInk)});
        ColorStateList ripple = ColorStateList.valueOf(
                (paletteColor(R.attr.paletteInk) & 0x00FFFFFF) | 0x33000000);
        for (int offset = 0; offset < 7; offset++) {
            LocalDate day = weekStart.plusDays(offset);
            Button date = new Button(this, null, android.R.attr.borderlessButtonStyle);
            TextStyle weekdayStyle = "zh".equals(locale.getLanguage()) ? TextStyle.NARROW : TextStyle.SHORT;
            date.setText(String.format(locale, "%s\n%d",
                    day.getDayOfWeek().getDisplayName(weekdayStyle, locale), day.getDayOfMonth()));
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
            });
        }
    }

    private void showWeekReview() {
        weekReview.removeAllViews();
        LocalDate day = reviewDay;
        weekReview.addView(label(formatDayHeading(day), 15, R.attr.paletteInk, true));
        addSpaced(weekReview, label(getString(R.string.daily_entry), 13, R.attr.paletteInk, true), 8);
        String body = store.dailyEntry(day);
        addSpaced(weekReview, body.isEmpty()
                ? label(getString(R.string.no_review_daily_entry), 14, R.attr.paletteMuted, false)
                : label(body, 14, R.attr.paletteInk, false), 2);
        addSpaced(weekReview, label(getString(R.string.tasks), 13, R.attr.paletteInk, true), 7);
        addTasks(weekReview, store.forDay(day, LocalDate.now()), day, false, false, null);
    }

    @Override
    public void onBackPressed() {
        if (drawer.isOpen()) {
            drawer.close();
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
                .hideSoftInputFromWindow(page.getWindowToken(), 0);
        navigation.navigate(false, () -> {
            weekStart = null;
            reviewDay = null;
            selectedReviewDate = null;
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
                && !drawer.isOpen()) {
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
        entry.setTextColor(paletteColor(R.attr.paletteInk));
        entry.setHintTextColor(paletteColor(R.attr.paletteMuted));
        entry.setTextSize(16);
        GradientDrawable field = rounded(R.attr.paletteScreen, 9);
        field.setStroke(dp(1), paletteColor(R.attr.paletteLine));
        entry.setBackground(field);
        entry.setPadding(dp(9), dp(8), dp(9), dp(8));
        entry.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        entry.setGravity(Gravity.TOP | Gravity.START);
        entry.setMinLines(minLines);
        entry.setMaxLines(maxLines);
        entry.setText(body);
        entry.setSelection(entry.length());
        return entry;
    }

    private LinearLayout taskRow(TodoStore.Task task, LocalDate day, boolean daily,
                                 boolean canToggle, Runnable updateSelectionHeader) {
        TaskSelection selection = daily ? taskSelection : null;
        boolean complete = task.isCompleteAsOf(day);
        LinearLayout row = daily ? new InteractiveTaskRow() : new LinearLayout(this);
        if (daily) {
            row.setTag(task.id());
        }
        row.setId(R.id.task_row);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(45));

        CheckBox check = new CheckBox(this);
        check.setId(R.id.task_check);
        check.setPadding(0, 0, 0, 0);
        check.setButtonDrawable((Drawable) null);
        Drawable checkedIcon = getDrawable(R.drawable.ic_task_checked);
        checkedIcon.setTint(paletteColor(R.attr.paletteAccent));
        Drawable uncheckedIcon = getDrawable(R.drawable.ic_task_unchecked);
        uncheckedIcon.setTint(paletteColor(R.attr.paletteMuted));
        StateListDrawable checkbox = new StateListDrawable();
        checkbox.addState(new int[]{android.R.attr.state_checked}, checkedIcon);
        checkbox.addState(new int[0], uncheckedIcon);
        check.setForeground(checkbox);
        check.setForegroundGravity(Gravity.CENTER);
        check.setChecked(selection == null ? complete : selection.ids().contains(task.id()));
        check.setEnabled(canToggle || selection != null);
        int checkLabel = selection != null ? R.string.select_task
                : complete ? R.string.completed : R.string.incomplete;
        if (canToggle && selection == null) {
            checkLabel = complete ? R.string.undo_completion : R.string.mark_complete;
        }
        check.setContentDescription(getString(R.string.task_control_label,
                task.title(), getString(checkLabel)));
        row.addView(check, dp(daily ? 44 : 28), dp(45));

        TextView title = label(task.title(), 14, complete ? R.attr.paletteMuted : R.attr.paletteInk, false);
        title.setPaddingRelative(dp(4), dp(6), 0, dp(6));
        if (complete) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        row.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        TodoStore.TaskStatus status = task.statusOn(day);
        int statusText = switch (status) {
            case COMPLETED -> R.string.completed;
            case COMPLETED_LATE -> R.string.completed_late;
            case OVERDUE -> R.string.overdue;
            case INCOMPLETE -> day.equals(task.dueDate()) ? R.string.due_today : 0;
        };
        if (statusText != 0) {
            int color = status == TodoStore.TaskStatus.OVERDUE || status == TodoStore.TaskStatus.COMPLETED_LATE
                    ? R.attr.paletteError : R.attr.paletteMuted;
            TextView badge = label(getString(statusText), 11, color, false);
            badge.setPaddingRelative(dp(8), 0, dp(daily ? 0 : 4), 0);
            badge.setMaxWidth(dp(88));
            row.addView(badge);
        }
        if (task.pinned()) {
            ImageView pin = new ImageView(this);
            pin.setImageResource(R.drawable.ic_task_pin);
            pin.setImageTintList(ColorStateList.valueOf(paletteColor(R.attr.paletteAccent)));
            pin.setContentDescription(getString(R.string.task_pinned));
            LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(dp(16), dp(16));
            position.setMarginStart(dp(8));
            row.addView(pin, position);
        }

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
        } else if (daily) {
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
                    showDayAfterTaskToggle(task.id());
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
        row.setBackground(selected ? rounded(R.attr.paletteWash, 8) : null);
    }

    private record TaskSelection(LocalDate day, Set<Long> ids) {}

    private record DailyViewState(int scrollY, TaskSelection taskSelection, Bitmap outgoing) {}

    private void exitTaskSelection() {
        taskSelection = null;
        navigation.crossfade(this::showDay);
    }

    private void confirmTaskDeletion(Set<Long> ids, Runnable onDeleted) {
        Dialog confirmation = new Dialog(this);
        taskDeletionDialog = confirmation;
        confirmation.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(17), dp(17), dp(17), dp(17));
        sheet.addView(label(getResources().getQuantityString(R.plurals.delete_tasks, ids.size(), ids.size()),
                17, R.attr.paletteInk, true));
        addSpaced(sheet, label(getResources().getQuantityString(R.plurals.delete_tasks_message, ids.size()),
                12, R.attr.paletteMuted, false), 8);
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END);
        Button cancel = button(android.R.string.cancel, view -> confirmation.dismiss());
        cancel.setTextColor(paletteColor(R.attr.paletteInk));
        actions.addView(cancel);
        Button delete = button(R.string.confirm_delete, view -> {
                    try {
                        store.deleteTasks(ids);
                        confirmation.dismiss();
                        onDeleted.run();
                    } catch (SQLiteException failure) {
                        Toast.makeText(this, R.string.task_delete_failed, Toast.LENGTH_LONG).show();
                    }
                });
        delete.setTextColor(paletteColor(R.attr.paletteError));
        actions.addView(delete);
        addSpaced(sheet, actions, 8);
        confirmation.setContentView(sheet);
        confirmation.getWindow().getDecorView();
        Palette.placeSheet(confirmation);
        confirmation.getWindow().setWindowAnimations(0);
        confirmation.setCanceledOnTouchOutside(true);
        confirmation.setOnDismissListener(dialog -> taskDeletionDialog = null);
        confirmation.show();
        cancel.requestFocus();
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
        private boolean pinned;
        private LocalDate chosenStartDate;
        private LocalDate dueDate;
        private LocalDate completionDate;
        private int activePicker;
        private Dialog dialog;
        private EditText title;
        private TaskDateField start;
        private TaskDateField due;
        private TaskDateField completion;
        private TextView error;
        private EditorTransition transition;
        private ScrollView captureContents;
        private ScrollView captureCalendar;
        private boolean captureCalendarClosing;
        private View captureOutside;
        private FrameLayout captureSheet;
        private boolean returning;

        void edit(TodoStore.Task task, View row) {
            taskId = task.id();
            originalTitle = task.title();
            pinned = task.savedPin();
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
                pinned = draft.getBoolean("pinned");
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
                        submitEdit();
                    } else if (captureCalendar != null) {
                        dateCalendar.dismiss();
                    } else {
                        submitCapture(true);
                    }
                }

                @Override
                public boolean onKeyUp(int keyCode, KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                        cancel();
                        return true;
                    }
                    return super.onKeyUp(keyCode, event);
                }

                @Override
                public boolean dispatchTouchEvent(MotionEvent event) {
                    return returning || captureCalendarClosing || super.dispatchTouchEvent(event);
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
                } else if (returning && !isDestroyed()) {
                    View updatedRow = page.findViewWithTag(taskId);
                    if (updatedRow != null && updatedRow.getLocalVisibleRect(new Rect())) {
                        updatedRow.requestFocus();
                        if (getSystemService(AccessibilityManager.class).isTouchExplorationEnabled()) {
                            updatedRow.performAccessibilityAction(
                                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        }
                    }
                }
            });

            form.setOrientation(LinearLayout.VERTICAL);
            LinearLayout actions = new LinearLayout(MainActivity.this);
            if (editing) {
                form.addView(editorHeader(R.string.tasks, view -> submitEdit(),
                        headerButton("⋮", R.string.task_options, this::showTaskOptions)));
            }

            LinearLayout input = new LinearLayout(MainActivity.this);
            input.setOrientation(LinearLayout.VERTICAL);
            input.setPadding(dp(editing ? 21 : 20), dp(editing ? 0 : 14),
                    dp(editing ? 21 : 20), dp(editing ? 22 : 18));
            title = new EditText(MainActivity.this);
            title.setId(R.id.task_title);
            title.setHint(R.string.task_title_hint);
            title.setContentDescription(getString(R.string.task_title));
            title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            title.setSingleLine(true);
            title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(
                    Math.max(80, initialTitle == null ? 0 : initialTitle.length()))});
            title.setTextSize(editing ? 16 : 18);
            title.setPaddingRelative(dp(editing ? 8 : 12), 0, dp(editing ? 8 : 12), 0);
            title.setMinHeight(dp(48));
            title.setTextColor(paletteColor(R.attr.paletteInk));
            title.setHintTextColor(paletteColor(R.attr.paletteMuted));
            GradientDrawable field = rounded(R.attr.paletteScreen, 9);
            field.setStroke(dp(1), paletteColor(R.attr.paletteLine));
            GradientDrawable focusedField = rounded(R.attr.paletteScreen, 9);
            focusedField.setStroke(dp(2), paletteColor(R.attr.paletteAccent));
            StateListDrawable titleBackground = new StateListDrawable();
            titleBackground.addState(new int[]{android.R.attr.state_focused}, focusedField);
            titleBackground.addState(new int[0], field);
            title.setBackground(titleBackground);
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
                save.setEnabled(!isBlankTitle(title.getText().toString()));
                save.setAlpha(save.isEnabled() ? 1f : .48f);
                title.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

                    @Override
                    public void onTextChanged(CharSequence text, int start, int before, int count) {
                        save.setEnabled(!isBlankTitle(text.toString()));
                        save.setAlpha(save.isEnabled() ? 1f : .48f);
                    }

                    @Override
                    public void afterTextChanged(Editable text) {}
                });
                title.setImeOptions(EditorInfo.IME_ACTION_SEND);
                title.setOnEditorActionListener((view, action, event) -> {
                    boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
                    if (action != EditorInfo.IME_ACTION_SEND && !enter) return false;
                    if (save.isEnabled() && (event == null || event.getAction() == KeyEvent.ACTION_DOWN)) {
                        submitCapture(false);
                    }
                    return true;
                });
                LinearLayout.LayoutParams square = new LinearLayout.LayoutParams(dp(48), dp(48));
                square.setMarginStart(dp(10));
                actions.addView(save, square);
                addSpaced(input, actions, 0);
            }

            error = label("", 13, R.attr.paletteError, false);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            error.setVisibility(View.GONE);
            title.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence text, int start, int before, int count) {
                    error.setVisibility(View.GONE);
                }

                @Override
                public void afterTextChanged(Editable text) {}
            });

            LinearLayout dates = new LinearLayout(MainActivity.this);
            dates.setOrientation(LinearLayout.VERTICAL);
            addSpaced(input, dates, editing ? 18 : 10);
            if (editing) addDivider(dates);
            start = new TaskDateField(R.string.choose_start_date, R.string.start_date,
                    editing, view -> openStartCalendar(null));
            updateStartDate();
            addFormDate(dates, start, true);

            due = new TaskDateField(R.string.choose_due_date, R.string.due_date,
                    editing, view -> openDueCalendar(null));
            due.setDate(dueDate);
            addFormDate(dates, due, editing);
            if (editing) {
                completion = new TaskDateField(R.string.choose_completion_date, R.string.completion_date,
                        true, view -> openCompletionCalendar(null));
                completion.setDate(completionDate);
                addFormDate(dates, completion, true);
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
            if (editing) {
                form.addView(contents, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
            } else {
                captureContents = contents;
                captureOutside = new View(MainActivity.this);
                captureOutside.setContentDescription(getString(R.string.close_task_capture));
                captureOutside.setOnClickListener(view -> dialog.cancel());
                form.addView(captureOutside, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
                contents.setBackground(Palette.sheetSurface(MainActivity.this));
                // Both surfaces share a bottom anchor while the calendar slides away.
                captureSheet = new FrameLayout(MainActivity.this);
                captureSheet.addView(contents, new FrameLayout.LayoutParams(
                        MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));
                form.addView(captureSheet, MATCH_PARENT, WRAP_CONTENT);
            }
            Window window = dialog.getWindow();
            if (editing) {
                transition = installEditor(dialog, form);
                form.setFocusableInTouchMode(true);
                form.requestFocus();
            } else {
                dialog.setContentView(form);
                applyWindowInsets(window, form);
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                window.setLayout(MATCH_PARENT, MATCH_PARENT);
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                form.setBackgroundColor(0x5C000000);
                window.setWindowAnimations(0);
                int keyboard = draft == null ? WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                        : WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED;
                window.setSoftInputMode(keyboard | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                title.requestFocus();
            }
            dialog.show();
            if (editing && ValueAnimator.areAnimatorsEnabled()) {
                OneShotPreDrawListener.add(transition, () -> transition.play(row, false, true, null));
            } else if (!editing && (draft == null || draft.getInt("activePicker") == 0)) {
                slideInSheet(contents);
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

        private void submitEdit() {
            submitEdit(null);
        }

        private void submitEdit(Boolean newPinned) {
            if (returning) {
                return;
            }
            String enteredTitle = title.getText().toString();
            if (isBlankTitle(enteredTitle)) {
                showTitleError();
                return;
            }
            String newTitle = enteredTitle.equals(originalTitle) ? null : enteredTitle.trim();
            if (!save(newTitle, newPinned)) {
                return;
            }
            finishEdit();
        }

        private void showTaskOptions(View anchor) {
            if (returning) return;
            PopupMenu menu = new PopupMenu(MainActivity.this, anchor, Gravity.END);
            if (completionDate == null) {
                menu.getMenu().add(pinned ? R.string.unpin_task : R.string.pin_task)
                        .setOnMenuItemClickListener(item -> {
                            submitEdit(!pinned);
                            return true;
                        });
            }
            menu.getMenu().add(R.string.delete).setOnMenuItemClickListener(item -> {
                confirmTaskDeletion(Collections.singleton(taskId), () -> {
                    dialog.dismiss();
                    navigation.crossfade(MainActivity.this::showDay);
                });
                return true;
            });
            menu.show();
        }

        private void finishEdit() {
            returning = true;
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(title.getWindowToken(), 0);
            returnFromEditor(transition, dialog, taskId, false);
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
            if (!save(enteredTitle.trim(), null)) {
                return;
            }
            if (closeSheet) {
                dialog.dismiss();
            } else {
                chosenStartDate = null;
                dueDate = null;
                updateStartDate();
                due.setDate(null);
                error.setVisibility(View.GONE);
                title.setText("");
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
            error.setText(R.string.title_required);
            showTaskError();
        }

        Bundle saveDraft() {
            Bundle draft = new Bundle();
            draft.putString("title", title.getText().toString());
            if (taskId != null) {
                draft.putLong("taskId", taskId);
                draft.putString("originalTitle", originalTitle);
                draft.putBoolean("pinned", pinned);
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
            if (activePicker != 0 && dateCalendar != null && !captureCalendarClosing) {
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
            start.setDate(effectiveStartDate());
        }

        private void openStartCalendar(Bundle position) {
            openCalendar(R.string.choose_start_date, effectiveStartDate(), picked -> {
                chosenStartDate = picked;
                updateStartDate();
            }, false, position);
        }

        private void openDueCalendar(Bundle position) {
            openCalendar(R.string.choose_due_date, dueDate, picked -> {
                dueDate = picked;
                due.setDate(dueDate);
            }, dueDate != null, position);
        }

        private void openCompletionCalendar(Bundle position) {
            openCalendar(R.string.choose_completion_date, completionDate, picked -> {
                completionDate = picked;
                completion.setDate(completionDate);
            }, completionDate != null, position);
        }

        private void openCalendar(int caption, LocalDate initial, Consumer<LocalDate> updateDate,
                                  boolean canClear, Bundle position) {
            if (activePicker != 0) return;
            Consumer<LocalDate> selectDate = picked -> {
                if (captureCalendarClosing) return;
                updateDate.accept(picked);
                error.setVisibility(View.GONE);
            };
            activePicker = caption;
            Supplier<LocalDate> earliestDate = caption == R.string.choose_start_date
                    ? () -> null : this::effectiveStartDate;
            dateCalendar = new MonthCalendar(MainActivity.this, initial, LocalDate.now(), position,
                    earliestDate, caption == R.string.choose_completion_date);
            TaskDateField trigger = caption == R.string.choose_start_date ? start
                    : caption == R.string.choose_due_date ? due : completion;
            Runnable restoreField = () -> {
                activePicker = 0;
                dateCalendar = null;
                trigger.restoreNavigationFocus();
            };
            Runnable clear = canClear ? () -> selectDate.accept(null) : null;
            if (taskId != null) {
                dateCalendar.show(caption, selectDate, restoreField, clear);
                return;
            }

            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(title.getWindowToken(), 0);
            captureContents.animate().cancel();
            captureContents.setTranslationY(0);
            captureContents.setVisibility(View.GONE);
            captureOutside.setContentDescription(getString(R.string.close_calendar));
            captureCalendar = new ScrollView(MainActivity.this);
            captureCalendar.setBackground(Palette.sheetSurface(MainActivity.this));
            captureCalendar.addView(dateCalendar.createContent(caption, selectDate,
                    () -> closeCaptureCalendar(restoreField), clear));
            captureSheet.addView(captureCalendar, new FrameLayout.LayoutParams(
                    MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));
            dateCalendar.focusDate();
            slideInSheet(captureCalendar);
        }

        private void closeCaptureCalendar(Runnable restoreField) {
            if (captureCalendarClosing) return;
            captureCalendarClosing = true;
            Runnable finish = () -> {
                captureSheet.removeView(captureCalendar);
                captureCalendar = null;
                captureCalendarClosing = false;
                captureContents.setVisibility(View.VISIBLE);
                captureOutside.setContentDescription(getString(R.string.close_task_capture));
                restoreField.run();
            };
            if (!ValueAnimator.areAnimatorsEnabled() || captureCalendar.getHeight() == 0) {
                finish.run();
                return;
            }

            captureContents.setAlpha(0);
            captureContents.setTranslationY(dp(10));
            captureContents.setVisibility(View.VISIBLE);
            captureContents.animate().alpha(1).translationY(0).setDuration(SHEET_SLIDE_DURATION)
                    .setInterpolator(AnimationUtils.loadInterpolator(MainActivity.this,
                            R.interpolator.prototype_ease_out)).start();
            captureCalendar.animate().cancel();
            captureCalendar.animate().translationY(captureCalendar.getHeight())
                    .setDuration(SHEET_SLIDE_DURATION)
                    .setInterpolator(AnimationUtils.loadInterpolator(MainActivity.this,
                            R.interpolator.prototype_ease_in))
                    .withEndAction(finish).start();
        }

        private boolean save(String newTitle, Boolean newPinned) {
            try {
                TodoStore.DateUpdate result = taskId == null
                        ? store.add(newTitle, effectiveStartDate(), dueDate)
                        : store.editTask(taskId, newTitle, effectiveStartDate(), dueDate,
                                completionDate, LocalDate.now(), newPinned);
                switch (result) {
                    case SAVED -> { return true; }
                    case DUE_BEFORE_START -> showDateError(due, R.string.due_before_start);
                    case COMPLETION_BEFORE_START ->
                            showDateError(completion, R.string.completion_before_start);
                    case COMPLETION_IN_FUTURE ->
                            showDateError(completion, R.string.completion_in_future);
                }
            } catch (SQLiteException failure) {
                error.setText(newPinned != null ? R.string.task_pin_failed
                        : taskId == null ? R.string.task_add_failed : R.string.task_edit_failed);
            }
            updateStartDate();
            showTaskError();
            return false;
        }

        private void showTaskError() {
            error.setVisibility(View.VISIBLE);
            OneShotPreDrawListener.add(error, () -> error.requestRectangleOnScreen(
                    new Rect(0, 0, error.getWidth(), error.getHeight()), true));
        }

        private void showDateError(TaskDateField field, int message) {
            error.setText(message);
            field.restoreNavigationFocus();
        }
    }

    private final class TaskDateField extends LinearLayout {
        private final int description;
        private final TextView value;

        TaskDateField(int caption, int description, boolean editing, View.OnClickListener action) {
            super(MainActivity.this);
            this.description = description;
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(editing ? 54 : 42));
            setPaddingRelative(dp(4), dp(4), dp(4), dp(4));
            setBackground(pressBackground(editing ? R.attr.paletteScreen : R.attr.paletteSurface,
                    editing ? 0 : 8));
            setOnClickListener(action);
            setFocusable(true);
            TextView name = label(getString(caption), 14, R.attr.paletteInk, false);
            name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            value = label("", 14, R.attr.paletteAccent, false);
            value.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            value.setGravity(Gravity.END);
            value.setPaddingRelative(dp(5), 0, 0, 0);
            addView(value, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            TextView chevron = label("›", 14, R.attr.paletteInk, false);
            chevron.setPaddingRelative(dp(5), 0, 0, 0);
            chevron.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(chevron);
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return Button.class.getName();
        }

        void restoreNavigationFocus() {
            // Touch-mode input focus would consume the first tap on an unfocused date field.
            requestFocus();
            if (getSystemService(AccessibilityManager.class).isTouchExplorationEnabled()) {
                performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
            }
        }

        void setDate(LocalDate date) {
            String text = date == null ? getString(R.string.date_not_set) : format(date, FormatStyle.LONG);
            value.setText(text);
            setContentDescription(getString(description, text));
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
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setText(text);
        button.setMinHeight(dp(42));
        button.setMinimumHeight(dp(42));
        button.setPaddingRelative(dp(11), 0, dp(11), 0);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{paletteColor(R.attr.paletteMuted), paletteColor(R.attr.paletteAccent)}));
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

    private GradientDrawable rounded(int fill, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(paletteColor(fill));
        background.setCornerRadius(dp(radius));
        return background;
    }

    private RippleDrawable pressBackground(int fill, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(paletteColor(R.attr.paletteWash)),
                rounded(fill, radius), null);
    }

    private LinearLayout panel(int fill) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(rounded(fill, 14));
        panel.setPadding(dp(14), dp(8), dp(14), dp(12));
        return panel;
    }

    private void addDivider(LinearLayout container) {
        View divider = new View(this);
        divider.setBackgroundColor(paletteColor(R.attr.paletteLine));
        container.addView(divider, MATCH_PARENT, dp(1));
    }

    private void addFormDate(LinearLayout container, TaskDateField date, boolean divider) {
        addSpaced(container, date, 0);
        if (divider) addDivider(container);
    }

    private void slideInSheet(View surface) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        OneShotPreDrawListener.add(surface, () -> {
            surface.setTranslationY(surface.getHeight());
            surface.animate().translationY(0).setDuration(SHEET_SLIDE_DURATION)
                    .setInterpolator(AnimationUtils.loadInterpolator(this, R.interpolator.prototype_ease_out))
                    .start();
        });
    }

    private String formatDayHeading(LocalDate day) {
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        return day.format(DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(locale, "EEEE MMMM d"), locale));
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
