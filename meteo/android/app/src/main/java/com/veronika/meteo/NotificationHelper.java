package com.veronika.meteo;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class NotificationHelper {
    public static final String PREFS = "meteo_prefs";
    private static final String CHANNEL_INFO = "meteo_info";
    private static final String CHANNEL_WARN = "meteo_warn";
    private static final String CHANNEL_EMERGENCY = "meteo_emergency";

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_INFO, "Информационные", NotificationManager.IMPORTANCE_DEFAULT));
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_WARN, "Предупреждающие", NotificationManager.IMPORTANCE_HIGH));
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_EMERGENCY, "Экстренные", NotificationManager.IMPORTANCE_MAX));
    }

    public static void notifyByConditions(Context context, int kp, int pressure, double tempDelta) {
        boolean kpEnabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("notify_kp", true);
        boolean pressureEnabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("notify_pressure", true);
        boolean tempEnabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("notify_temp", true);
        if (kpEnabled && kp >= 5) {
            send(context, 101, CHANNEL_WARN, "Магнитная буря", "Kp-индекс повышен: " + kp);
        }
        if (pressureEnabled && pressure <= 734) {
            send(context, 102, CHANNEL_EMERGENCY, "Резкое падение давления", "Давление " + pressure + " мм рт.ст.");
        }
        if (tempEnabled && Math.abs(tempDelta) > 10) {
            send(context, 103, CHANNEL_INFO, "Перепад температуры", "Перепад " + Math.round(tempDelta) + "°C за сутки.");
        }
    }

    public static boolean sendTestNotifications(Context context) {
        if (!canPostNotifications(context)) return false;
        send(context, 201, CHANNEL_INFO, "Тест: информационное", "Тестовое уведомление о перепаде температуры.");
        send(context, 202, CHANNEL_WARN, "Тест: предупреждение", "Тестовое уведомление о магнитной буре.");
        send(context, 203, CHANNEL_EMERGENCY, "Тест: экстренное", "Тестовое уведомление о падении давления.");
        return true;
    }

    private static void send(Context context, int id, String channel, String title, String text) {
        if (!canPostNotifications(context)) {
            return;
        }
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);
        NotificationManagerCompat.from(context).notify(id, builder.build());
    }

    private static boolean canPostNotifications(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }
}
