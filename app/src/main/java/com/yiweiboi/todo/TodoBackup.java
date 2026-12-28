package com.yiweiboi.todo;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.JsonWriter;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TodoBackup {
    private static final String FORMAT = "todo-backup-1";
    private static final String COMPLETION_ORDER = "completion_order";
    private static final String PINNED = "pinned";
    // These names are part of the v1 file format as well as the current SQLite schema.
    private static final List<Section> SECTIONS = Arrays.asList(
            new Section("tasks", Arrays.asList("id", "title", "start_date", "due_date", "completion_date",
                    COMPLETION_ORDER, PINNED)),
            new Section("daily_entries", Arrays.asList("day", "body")),
            new Section("weekly_entries", Arrays.asList("day", "body")));

    private TodoBackup() { }

    static void exportTo(Context context, Uri file) throws IOException {
        try (TodoStore store = new TodoStore(context)) {
            SQLiteDatabase db = store.getWritableDatabase();
            OutputStream output = context.getContentResolver().openOutputStream(file);
            if (output == null) {
                throw new IOException("Could not open backup destination");
            }
            try (JsonWriter writer = new JsonWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8))) {
                db.beginTransactionNonExclusive();
                try {
                    writer.beginObject();
                    writer.name("format").value(FORMAT);
                    for (Section section : SECTIONS) {
                        writeSection(db, writer, section);
                    }
                    writer.endObject();
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            }
        }
    }

    private static void writeSection(SQLiteDatabase db, JsonWriter writer, Section section) throws IOException {
        writer.name(section.table()).beginArray();
        try (Cursor rows = db.query(section.table(), section.columns().toArray(new String[0]),
                null, null, null, null, section.columns().get(0))) {
            while (rows.moveToNext()) {
                writer.beginObject();
                for (int i = 0; i < section.columns().size(); i++) {
                    String column = section.columns().get(i);
                    if (column.equals(COMPLETION_ORDER) && rows.isNull(i)) {
                        continue;
                    }
                    if (column.equals(PINNED) && rows.getInt(i) == 0) {
                        continue;
                    }
                    writer.name(column);
                    if (column.equals(PINNED)) {
                        writer.value(rows.getInt(i) == 1);
                    } else if (column.equals("id") || column.equals(COMPLETION_ORDER)) {
                        writer.value(rows.getLong(i));
                    } else {
                        writer.value(rows.getString(i));
                    }
                }
                writer.endObject();
            }
        }
        writer.endArray();
    }

    static boolean restoreFrom(Context context, Uri file) throws IOException {
        try (TodoStore store = new TodoStore(context)) {
            SQLiteDatabase db = store.getWritableDatabase();
            db.beginTransactionNonExclusive();
            try {
                if (hasRecords(db)) {
                    return false;
                }
                InputStream input = context.getContentResolver().openInputStream(file);
                if (input == null) {
                    throw new IOException("Could not open backup file");
                }
                try (JsonReader reader = new JsonReader(
                        new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()))) {
                    readBackup(db, reader);
                }
                rebaseLargeCompletionOrders(db);
                db.setTransactionSuccessful();
                return true;
            } catch (IllegalStateException | DateTimeParseException | NumberFormatException e) {
                throw new IOException("Invalid ToDo backup", e);
            } finally {
                db.endTransaction();
            }
        }
    }

    private static void rebaseLargeCompletionOrders(SQLiteDatabase db) {
        // A hand-edited backup may leave too little room to allocate new orders.
        try (Cursor rows = db.rawQuery(
                "SELECT MAX(completion_order) FROM tasks", null)) {
            if (!rows.moveToFirst() || rows.getLong(0) <= Long.MAX_VALUE / 2) {
                return;
            }
        }
        List<Long> orderedIds = new ArrayList<>();
        try (Cursor rows = db.rawQuery("""
                SELECT id FROM tasks WHERE completion_order IS NOT NULL
                ORDER BY completion_order, id
                """, null)) {
            while (rows.moveToNext()) {
                orderedIds.add(rows.getLong(0));
            }
        }
        long order = 0;
        for (long id : orderedIds) {
            db.execSQL("UPDATE tasks SET completion_order = ? WHERE id = ?", new Object[]{++order, id});
        }
    }

    private static boolean hasRecords(SQLiteDatabase db) {
        for (Section section : SECTIONS) {
            try (Cursor rows = db.rawQuery("SELECT 1 FROM " + section.table() + " LIMIT 1", null)) {
                if (rows.moveToFirst()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void readBackup(SQLiteDatabase db, JsonReader reader) throws IOException {
        Set<String> fields = new HashSet<>();
        reader.beginObject();
        while (reader.hasNext()) {
            String field = readName(reader, fields);
            if (field.equals("format")) {
                if (!FORMAT.equals(readString(reader))) {
                    throw new IOException("Unsupported ToDo backup format");
                }
            } else {
                Section section = SECTIONS.stream().filter(item -> item.table().equals(field)).findFirst()
                        .orElseThrow(() -> new IOException("Unknown backup section"));
                readSection(db, reader, section);
            }
        }
        reader.endObject();
        if (fields.size() != SECTIONS.size() + 1 || reader.peek() != JsonToken.END_DOCUMENT) {
            throw new IOException("Invalid or incomplete ToDo backup");
        }
    }

    private static void readSection(SQLiteDatabase db, JsonReader reader, Section section) throws IOException {
        reader.beginArray();
        while (reader.hasNext()) {
            ContentValues row = new ContentValues();
            Set<String> columns = new HashSet<>();
            reader.beginObject();
            while (reader.hasNext()) {
                String column = readName(reader, columns);
                if (!section.columns().contains(column)) {
                    throw new IOException("Unknown backup field");
                }
                if (column.equals("id")) {
                    if (reader.peek() != JsonToken.NUMBER) {
                        throw new IOException("Expected a task ID");
                    }
                    row.put(column, Long.parseLong(reader.nextString()));
                } else if (column.equals(PINNED)) {
                    row.put(column, reader.nextBoolean() ? 1 : 0);
                } else if (column.equals(COMPLETION_ORDER)) {
                    if (reader.peek() == JsonToken.NULL) {
                        reader.nextNull();
                    } else {
                        if (reader.peek() != JsonToken.NUMBER) {
                            throw new IOException("Expected a completion order");
                        }
                        long order = Long.parseLong(reader.nextString());
                        if (order <= 0) {
                            throw new IOException("Invalid completion order");
                        }
                        row.put(column, order);
                    }
                } else if (reader.peek() == JsonToken.NULL
                        && (column.equals("due_date") || column.equals("completion_date"))) {
                    reader.nextNull();
                    row.putNull(column);
                } else {
                    String value = readString(reader);
                    switch (column) {
                        case "day", "start_date", "due_date", "completion_date" -> {
                            LocalDate date = LocalDate.parse(value);
                            if (!date.toString().equals(value) || (section.table().equals("weekly_entries")
                                    && date.getDayOfWeek() != DayOfWeek.MONDAY)) {
                                throw new IOException("Invalid backup date");
                            }
                        }
                    }
                    row.put(column, value);
                }
            }
            reader.endObject();
            // Older v1 backups omit the optional order and pin state.
            if (section.table().equals("tasks")) {
                columns.add(COMPLETION_ORDER);
                columns.add(PINNED);
                if (row.containsKey(COMPLETION_ORDER) && row.getAsString("completion_date") == null) {
                    throw new IOException("Completion order requires a completion date");
                }
            }
            if (columns.size() != section.columns().size()) {
                throw new IOException("Missing backup field");
            }
            // A phone's time zone can change what counts as today. Keep the original dates.
            db.insertOrThrow(section.table(), null, row);
        }
        reader.endArray();
    }

    private static String readName(JsonReader reader, Set<String> names) throws IOException {
        String name = reader.nextName();
        if (!names.add(name)) {
            throw new IOException("Duplicate backup field");
        }
        return name;
    }

    private static String readString(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.STRING) {
            throw new IOException("Expected text in ToDo backup");
        }
        return reader.nextString();
    }

    private record Section(String table, List<String> columns) { }
}
