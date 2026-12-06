package com.fiqrialwan.kontenku;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

public class ReminderManager {

    public static void scheduleReminder(
            Context context,
            String contentId,
            String title,
            long scheduleDateMillis,
            boolean reminderEnabled,
            int hour,
            int minute,
            String status
    ) {
        if (context == null || contentId == null || contentId.isEmpty()) {
            return;
        }

        // Cancel reminder if status is "Terbit", reminder disabled, or schedule invalid
        if (!reminderEnabled
                || "Terbit".equalsIgnoreCase(status)
                || scheduleDateMillis <= 0) {
            cancelReminder(context, contentId);
            return;
        }

        Calendar triggerTime = Calendar.getInstance();
        triggerTime.setTimeInMillis(scheduleDateMillis);
        triggerTime.set(Calendar.HOUR_OF_DAY, hour);
        triggerTime.set(Calendar.MINUTE, minute);
        triggerTime.set(Calendar.SECOND, 0);
        triggerTime.set(Calendar.MILLISECOND, 0);

        long triggerMillis = triggerTime.getTimeInMillis();

        if (triggerMillis < System.currentTimeMillis()) {
            cancelReminder(context, contentId);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            return;
        }

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(ReminderReceiver.EXTRA_CONTENT_ID, contentId);
        intent.putExtra(ReminderReceiver.EXTRA_CONTENT_TITLE, title);

        int requestCode = Math.abs(contentId.hashCode());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                );
            } else {
                alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                );
            }
        } catch (SecurityException exception) {
            // Permission to schedule exact alarm might not be granted
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
            );
        }
    }

    public static void cancelReminder(Context context, String contentId) {
        if (context == null || contentId == null || contentId.isEmpty()) {
            return;
        }

        int requestCode = Math.abs(contentId.hashCode());
        Intent intent = new Intent(context, ReminderReceiver.class);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );

        if (pendingIntent != null) {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager != null) {
                alarmManager.cancel(pendingIntent);
            }
            pendingIntent.cancel();
        }
    }
}