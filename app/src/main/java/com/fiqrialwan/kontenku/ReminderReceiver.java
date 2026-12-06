package com.fiqrialwan.kontenku;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class ReminderReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "kontenku_reminder_channel";
    public static final String EXTRA_CONTENT_ID = "reminderContentId";
    public static final String EXTRA_CONTENT_TITLE = "reminderContentTitle";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }

        String contentId = intent.getStringExtra(EXTRA_CONTENT_ID);
        String contentTitle = intent.getStringExtra(EXTRA_CONTENT_TITLE);

        if (contentId == null || contentId.isEmpty()) {
            return;
        }

        if (contentTitle == null || contentTitle.isEmpty()) {
            contentTitle = context.getString(R.string.app_name);
        }

        createNotificationChannel(context);

        Intent detailIntent = new Intent(context, ContentDetailActivity.class);
        detailIntent.putExtra(ContentDetailActivity.EXTRA_CONTENT_ID, contentId);
        detailIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int requestCode = Math.abs(contentId.hashCode());

        PendingIntent contentPendingIntent = PendingIntent.getActivity(
                context,
                requestCode,
                detailIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String message = context.getString(R.string.notification_body_format, contentTitle);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav_contents)
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);

        try {
            notificationManager.notify(requestCode, builder.build());
        } catch (SecurityException ignored) {
            // Manifest/Runtime notification permission might not be granted
        }
    }

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.notification_channel_name));

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}