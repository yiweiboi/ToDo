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
    TodoStore(Context context) {
        super(context, "todo.db", null, 4);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("""
                CREATE TABLE tasks (
                    id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    start_date TEXT NOT NULL,
                    completion_date TEXT CHECK (completion_date >= start_date),
                    due_date TEXT CHECK (due_date >= start_date)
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
        String selection = future ? "due_date = ? OR start_date = ?"
                : "due_date = ? OR (start_date <= ? AND (completion_date IS NULL OR completion_date >= ?))";
        String[] selectionArgs = future ? new String[]{date, date} : new String[]{date, date, date};
        List<Task> tasks = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("tasks",
                new String[]{"id", "title", "start_date", "due_date", "completion_date"},
                selection, selectionArgs,
                null, null, "id DESC")) {
            while (rows.moveToNext()) {
                tasks.add(new Task(rows.getLong(0), rows.getString(1),
                        LocalDate.parse(rows.getString(2)),
                        rows.isNull(3) ? null : LocalDate.parse(rows.getString(3)),
                        rows.isNull(4) ? null : LocalDate.parse(rows.getString(4))));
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
        ContentValues values = new ContentValues();
        values.put("completion_date", today.toString());
        getWritableDatabase().update("tasks", values,
                "id = ? AND completion_date IS NULL AND start_date <= ?",
                new String[]{Long.toString(id), today.toString()});
    }

    DateUpdate editTask(long id, String newTitle, LocalDate startDate, LocalDate dueDate,
                        LocalDate completionDate, LocalDate today) {
        DateUpdate validation = validateDateOrder(startDate, dueDate, completionDate);
        if (validation != DateUpdate.SAVED) {
            return validation;
        }
        if (completionDate != null && completionDate.isAfter(today)) {
            return DateUpdate.COMPLETION_IN_FUTURE;
        }
        ContentValues values = taskDates(startDate, dueDate);
        if (newTitle != null) {
            values.put("title", newTitle);
        }
        values.put("completion_date", completionDate == null ? null : completionDate.toString());
        updateTask(id, values);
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
        ContentValues values = new ContentValues();
        values.putNull("completion_date");
        updateTask(id, values);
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

    private void updateTask(long id, ContentValues values) {
        getWritableDatabase().update("tasks", values, "id = ?", new String[]{Long.toString(id)});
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
                LocalDate completionDate) {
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
