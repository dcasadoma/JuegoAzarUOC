package com.uoc.juegoazaruoc;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;

public class NotificationHelper {

    public static final String CHANNEL_ID = "victory_channel_uoc_v5";
    private static final long[] VIBRATION_PATTERN = new long[]{0L, 250L, 120L, 250L};
    private static int nextNotifId = 1001;

    public static void showVictoryNotification(Context context, int reward, String elapsedTime, int currentCoins) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (soundUri == null) {
            soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        }

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.notif_channel_desc));
            if (soundUri != null) {
                channel.setSound(soundUri, audioAttributes);
            }
            channel.enableVibration(true);
            channel.setVibrationPattern(VIBRATION_PATTERN);
            manager.createNotificationChannel(channel);
        }

        int notifId = nextNotifId++;
        if (nextNotifId > 1999) {
            nextNotifId = 1001;
        }

        Intent detailIntent = new Intent(context, VictoryDetailActivity.class);
        detailIntent.putExtra(VictoryDetailActivity.EXTRA_REWARD, reward);
        detailIntent.putExtra(VictoryDetailActivity.EXTRA_TIME, elapsedTime);
        detailIntent.putExtra(VictoryDetailActivity.EXTRA_COINS, currentCoins);
        detailIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                detailIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Bitmap largeIcon = BitmapFactory.decodeResource(context.getResources(), R.mipmap.ic_launcher);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.symbol_seven)
                .setLargeIcon(largeIcon)
                .setColor(Color.parseColor("#6200EE"))
                .setContentTitle(context.getString(R.string.notif_win_title))
                .setContentText(context.getString(R.string.notif_win_text, reward, elapsedTime))
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setDefaults(NotificationCompat.DEFAULT_SOUND | NotificationCompat.DEFAULT_VIBRATE);
            builder.setVibrate(VIBRATION_PATTERN);
        } else if (soundUri != null) {
            builder.setSound(soundUri);
            builder.setVibrate(VIBRATION_PATTERN);
        }

        manager.notify(notifId, builder.build());
    }
}