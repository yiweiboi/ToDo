package com.yiweiboi.todo;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class TaskStore extends SQLiteOpenHelper {
    TaskStore(Context context) {
        super(context, "todo.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("""
                CREATE TABLE tasks (
                    id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    start_date TEXT NOT NULL,
                    completion_date TEXT CHECK (completion_date >= start_date)
                )
                """);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing task database migration from " + oldVersion);
    }

    List<Task> forDay(LocalDate day) {
        String date = day.toString();
        List<Task> tasks = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("tasks",
                new String[]{"id", "title", "start_date", "completion_date"},
                "start_date = ? OR completion_date = ?", new String[]{date, date},
                null, null, "id DESC")) {
            while (rows.moveToNext()) {
                tasks.add(new Task(rows.getLong(0), rows.getString(1),
                        LocalDate.parse(rows.getString(2)),
                        rows.isNull(3) ? null : LocalDate.parse(rows.getString(3))));
            }
        }
        return tasks;
    }

    void add(String title, LocalDate today) {
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("start_date", today.toString());
        getWritableDatabase().insertOrThrow("tasks", null, values);
    }

    void complete(long id, LocalDate today) {
        ContentValues values = new ContentValues();
        values.put("completion_date", today.toString());
        getWritableDatabase().update("tasks", values,
                "id = ? AND completion_date IS NULL AND start_date <= ?",
                new String[]{Long.toString(id), today.toString()});
    }

    record Task(long id, String title, LocalDate startDate, LocalDate completionDate) {
        boolean isCompleteAsOf(LocalDate day) {
            return completionDate != null && !completionDate.isAfter(day);
        }
    }
}
