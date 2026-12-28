package com.yiweiboi.todo;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class TodoStore extends SQLiteOpenHelper {
    // Parameter 1 is the new Completion Date. Allocate its order in the same write.
    private static final String NEXT_COMPLETION_ORDER = """
            (SELECT COALESCE(MAX(completion_order), 0) + 1 FROM tasks WHERE completion_date = ?1)
            """;

    TodoStore(Context context) {
        super(context, "todo.db", null, 7);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("""
                CREATE TABLE tasks (
                    id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    start_date TEXT NOT NULL,
                    completion_date TEXT CHECK (completion_date >= start_date),
                    completion_order INTEGER,
                    due_date TEXT CHECK (due_date >= start_date),
                    pinned INTEGER NOT NULL DEFAULT 0 CHECK (pinned IN (0, 1))
                )
                """);
        createDailyEntries(db);
        createWeeklyEntries(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN due_date TEXT CHECK (due_date >= start_date)");
        }
        if (oldVersion < 3) {
            createDailyEntries(db);
        }
        if (oldVersion < 4) {
            createWeeklyEntries(db);
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN completion_order INTEGER");
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0 CHECK (pinned IN (0, 1))");
        }
    }

    private void createDailyEntries(SQLiteDatabase db) {
        db.execSQL("""
                CREATE TABLE daily_entries (
                    day TEXT PRIMARY KEY NOT NULL,
                    body TEXT NOT NULL
                )
                """);
    }

    private void createWeeklyEntries(SQLiteDatabase db) {
        db.execSQL("""
                CREATE TABLE weekly_entries (
                    day TEXT PRIMARY KEY NOT NULL,
                    body TEXT NOT NULL
                )
                """);
    }

    String dailyEntry(LocalDate day) {
        return entry("daily_entries", day);
    }

    void saveDailyEntry(LocalDate day, String body) {
        saveEntry("daily_entries", day, body);
    }

    static LocalDate startOfWeek(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    String weeklyEntry(LocalDate day) {
        return entry("weekly_entries", startOfWeek(day));
    }

    void saveWeeklyEntry(LocalDate day, String body) {
        saveEntry("weekly_entries", startOfWeek(day), body);
    }

    private String entry(String table, LocalDate day) {
        try (Cursor rows = getReadableDatabase().query(table, new String[]{"body"},
                "day = ?", new String[]{day.toString()}, null, null, null)) {
            return rows.moveToFirst() ? rows.getString(0) : "";
        }
    }

    private void saveEntry(String table, LocalDate day, String body) {
        ContentValues values = new ContentValues();
        values.put("day", day.toString());
        values.put("body", body);
        getWritableDatabase().replaceOrThrow(table, null, values);
    }

    List<Task> forDay(LocalDate day, LocalDate today) {
        String date = day.toString();
        boolean future = day.isAfter(today);
        String selection = future ? "due_date = ?1 OR start_date = ?1"
                : "due_date = ?1 OR (start_date <= ?1 AND (completion_date IS NULL OR completion_date >= ?1))";
        List<Task> tasks = new ArrayList<>();
        // Group by the status on the reviewed day. Within each completion date,
        // SQLite sorts missing orders after recorded orders and ID breaks any tie.
        // Keep the saved pin while a task is complete, and expose it only for active tasks.
        String query = String.format("""
                SELECT id, title, start_date, due_date, completion_date, pinned,
                       CASE WHEN completion_date IS NULL THEN pinned ELSE 0 END AS active_pin
                FROM tasks WHERE %s
                ORDER BY CASE WHEN completion_date <= ?1 THEN 1 ELSE 0 END,
                         active_pin DESC,
                         CASE WHEN completion_date <= ?1 THEN completion_date END DESC,
                         CASE WHEN completion_date <= ?1 THEN completion_order END DESC,
                         id DESC
                """, selection);
        try (Cursor rows = getReadableDatabase().rawQuery(query, new String[]{date})) {
            while (rows.moveToNext()) {
                tasks.add(new Task(rows.getLong(0), rows.getString(1),
                        LocalDate.parse(rows.getString(2)),
                        rows.isNull(3) ? null : LocalDate.parse(rows.getString(3)),
                        rows.isNull(4) ? null : LocalDate.parse(rows.getString(4)),
                        rows.getInt(5) != 0));
            }
        }
        return tasks;
    }

    DateUpdate add(String title, LocalDate startDate, LocalDate dueDate) {
        DateUpdate validation = validateDateOrder(startDate, dueDate, null);
        if (validation != DateUpdate.SAVED) {
            return validation;
        }
        ContentValues values = taskDates(startDate, dueDate);
        values.put("title", title);
        getWritableDatabase().insertOrThrow("tasks", null, values);
        return DateUpdate.SAVED;
    }

    void complete(long id, LocalDate today) {
        getWritableDatabase().execSQL(String.format("""
                UPDATE tasks
                SET completion_date = ?1, completion_order = %s
                WHERE id = ?2 AND completion_date IS NULL AND start_date <= ?1
                """, NEXT_COMPLETION_ORDER), new Object[]{today.toString(), id});
    }

    DateUpdate editTask(long id, String newTitle, LocalDate startDate, LocalDate dueDate,
                        LocalDate completionDate, LocalDate today, Boolean pinned) {
        DateUpdate validation = validateDateOrder(startDate, dueDate, completionDate);
        if (validation != DateUpdate.SAVED) {
            return validation;
        }
        if (completionDate != null && completionDate.isAfter(today)) {
            return DateUpdate.COMPLETION_IN_FUTURE;
        }
        getWritableDatabase().execSQL(String.format("""
                UPDATE tasks
                SET completion_date = ?1, title = COALESCE(?2, title), start_date = ?3, due_date = ?4,
                    pinned = CASE WHEN ?1 IS NULL THEN COALESCE(?6, pinned) ELSE pinned END,
                    completion_order = CASE
                        WHEN ?1 IS NULL THEN NULL
                        WHEN completion_date = ?1 THEN completion_order
                        ELSE %s
                    END
                WHERE id = ?5
                """, NEXT_COMPLETION_ORDER), new Object[]{
                completionDate == null ? null : completionDate.toString(),
                newTitle, startDate.toString(), dueDate == null ? null : dueDate.toString(), id,
                pinned == null ? null : pinned ? 1 : 0
        });
        return DateUpdate.SAVED;
    }

    private DateUpdate validateDateOrder(LocalDate startDate, LocalDate dueDate,
                                         LocalDate completionDate) {
        if (dueDate != null && dueDate.isBefore(startDate)) {
            return DateUpdate.DUE_BEFORE_START;
        }
        if (completionDate != null && completionDate.isBefore(startDate)) {
            return DateUpdate.COMPLETION_BEFORE_START;
        }
        return DateUpdate.SAVED;
    }

    private ContentValues taskDates(LocalDate startDate, LocalDate dueDate) {
        ContentValues values = new ContentValues();
        values.put("start_date", startDate.toString());
        values.put("due_date", dueDate == null ? null : dueDate.toString());
        return values;
    }

    void undoCompletion(long id) {
        getWritableDatabase().execSQL(
                "UPDATE tasks SET completion_date = NULL, completion_order = NULL WHERE id = ?",
                new Object[]{id});
    }

    void deleteTasks(Collection<Long> ids) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (long id : ids) {
                db.delete("tasks", "id = ?", new String[]{Long.toString(id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    enum DateUpdate {
        SAVED,
        DUE_BEFORE_START,
        COMPLETION_BEFORE_START,
        COMPLETION_IN_FUTURE
    }

    enum TaskStatus {
        INCOMPLETE,
        OVERDUE,
        COMPLETED,
        COMPLETED_LATE
    }

    record Task(long id, String title, LocalDate startDate, LocalDate dueDate,
                LocalDate completionDate, boolean savedPin) {
        boolean pinned() {
            return completionDate == null && savedPin;
        }

        boolean isCompleteAsOf(LocalDate day) {
            return completionDate != null && !completionDate.isAfter(day);
        }

        TaskStatus statusOn(LocalDate day) {
            if (isCompleteAsOf(day)) {
                return dueDate != null && completionDate.isAfter(dueDate)
                        ? TaskStatus.COMPLETED_LATE : TaskStatus.COMPLETED;
            }
            return dueDate != null && day.isAfter(dueDate) ? TaskStatus.OVERDUE : TaskStatus.INCOMPLETE;
        }
    }
}
