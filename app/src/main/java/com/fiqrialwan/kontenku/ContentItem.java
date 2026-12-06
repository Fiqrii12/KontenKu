package com.fiqrialwan.kontenku;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

public class ContentItem {

    public final String id;
    public final String title;
    public final String platform;
    public final String category;
    public final String status;
    public final String notes;
    public final Timestamp scheduledAt;
    public final boolean reminderEnabled;
    public final int reminderHour;
    public final int reminderMinute;

    public ContentItem(DocumentSnapshot document) {
        id = document.getId();
        title = readText(document, "title");
        platform = readText(document, "platform");
        category = readText(document, "category");
        status = readText(document, "status");
        notes = readText(document, "notes");

        Object date = document.get("scheduledAt");
        scheduledAt = date instanceof Timestamp
                ? (Timestamp) date
                : null;

        Boolean enabled = document.getBoolean("reminderEnabled");
        reminderEnabled = enabled != null && enabled;

        Long hour = document.getLong("reminderHour");
        reminderHour = hour != null ? hour.intValue() : 9;

        Long minute = document.getLong("reminderMinute");
        reminderMinute = minute != null ? minute.intValue() : 0;
    }

    private static String readText(
            DocumentSnapshot document,
            String field
    ) {
        Object value = document.get(field);
        return value instanceof String ? (String) value : "";
    }
}