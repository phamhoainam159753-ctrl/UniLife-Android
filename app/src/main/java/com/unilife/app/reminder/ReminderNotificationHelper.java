package com.unilife.app.reminder;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.unilife.app.R;
import com.unilife.app.activity.DeadlineActivity;
import com.unilife.app.activity.MainActivity;
import com.unilife.app.activity.ScheduleActivity;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Schedule;
import com.unilife.app.utils.DateTimeUtils;

import java.util.List;

/**
 * Tạo kênh thông báo và hiển thị thông báo tương tác (Xác nhận / Đã xong, Nhắc lại 15p / 30p / 1h / 2h)
 * và Báo cáo đầu ngày cho UniLife.
 */
public final class ReminderNotificationHelper {

    public static final String CHANNEL_SCHEDULE = "unilife_schedule_channel";
    public static final String CHANNEL_DEADLINE = "unilife_deadline_channel";
    public static final String CHANNEL_DIGEST = "unilife_digest_channel";

    public static final String TYPE_SCHEDULE = "SCHEDULE";
    public static final String TYPE_DEADLINE = "DEADLINE";

    private static final int NOTIFICATION_ID_DIGEST = 900_001;

    private ReminderNotificationHelper() {
    }

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }

        NotificationChannel scheduleChannel = new NotificationChannel(
                CHANNEL_SCHEDULE,
                context.getString(R.string.reminder_channel_schedule_name),
                NotificationManager.IMPORTANCE_HIGH);
        scheduleChannel.setDescription(context.getString(R.string.reminder_channel_schedule_desc));

        NotificationChannel deadlineChannel = new NotificationChannel(
                CHANNEL_DEADLINE,
                context.getString(R.string.reminder_channel_deadline_name),
                NotificationManager.IMPORTANCE_HIGH);
        deadlineChannel.setDescription(context.getString(R.string.reminder_channel_deadline_desc));

        NotificationChannel digestChannel = new NotificationChannel(
                CHANNEL_DIGEST,
                context.getString(R.string.reminder_channel_digest_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        digestChannel.setDescription(context.getString(R.string.reminder_channel_digest_desc));

        nm.createNotificationChannel(scheduleChannel);
        nm.createNotificationChannel(deadlineChannel);
        nm.createNotificationChannel(digestChannel);
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static int getScheduleNotificationId(long scheduleId) {
        return 10_000 + (int) (Math.abs(scheduleId) % 40_000);
    }

    public static int getDeadlineNotificationId(long deadlineId) {
        return 60_000 + (int) (Math.abs(deadlineId) % 40_000);
    }

    public static void showScheduleNotification(Context context, Schedule schedule) {
        if (!hasNotificationPermission(context) || schedule == null) {
            return;
        }
        ensureChannels(context);

        int notifId = getScheduleNotificationId(schedule.getId());
        String title = context.getString(R.string.reminder_schedule_title, schedule.getSubjectName());
        String room = schedule.getRoom() != null ? schedule.getRoom().trim() : "";
        String body = room.isEmpty()
                ? context.getString(R.string.reminder_schedule_body_no_room,
                schedule.getStartTime(), schedule.getEndTime())
                : context.getString(R.string.reminder_schedule_body_room,
                schedule.getStartTime(), schedule.getEndTime(), room);

        Intent openIntent = new Intent(context, ScheduleActivity.class);
        PendingIntent contentPi = PendingIntent.getActivity(
                context, notifId, openIntent, immutableFlags());

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_SCHEDULE)
                .setSmallIcon(R.drawable.ic_unilife_logo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, context.getString(R.string.reminder_action_confirm),
                        buildConfirmAction(context, TYPE_SCHEDULE, schedule.getId(), notifId))
                .addAction(0, context.getString(R.string.reminder_action_snooze_15),
                        buildQuickSnoozeAction(context, TYPE_SCHEDULE, schedule.getId(),
                                title, body, notifId, 15))
                .addAction(0, context.getString(R.string.reminder_action_snooze_more),
                        buildSnoozePickerAction(context, TYPE_SCHEDULE, schedule.getId(),
                                title, body, notifId));

        safeNotify(context, notifId, builder.build());
    }

    public static void showDeadlineNotification(Context context, Deadline deadline) {
        if (!hasNotificationPermission(context) || deadline == null) {
            return;
        }
        ensureChannels(context);

        int notifId = getDeadlineNotificationId(deadline.getId());
        String title = context.getString(R.string.reminder_deadline_title, deadline.getTitle());
        String displayDate = DateTimeUtils.formatDisplayDate(deadline.getDueDate());
        String priorityLabel = mapPriorityLabel(context, deadline.getPriority());
        String subject = deadline.getSubjectName() != null ? deadline.getSubjectName().trim() : "";

        String body = subject.isEmpty()
                ? context.getString(R.string.reminder_deadline_body_no_subject, displayDate, priorityLabel)
                : context.getString(R.string.reminder_deadline_body, subject, displayDate, priorityLabel);

        Intent openIntent = new Intent(context, DeadlineActivity.class);
        PendingIntent contentPi = PendingIntent.getActivity(
                context, notifId, openIntent, immutableFlags());

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DEADLINE)
                .setSmallIcon(R.drawable.ic_unilife_logo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, context.getString(R.string.reminder_action_mark_done),
                        buildConfirmAction(context, TYPE_DEADLINE, deadline.getId(), notifId))
                .addAction(0, context.getString(R.string.reminder_action_snooze_15),
                        buildQuickSnoozeAction(context, TYPE_DEADLINE, deadline.getId(),
                                title, body, notifId, 15))
                .addAction(0, context.getString(R.string.reminder_action_snooze_more),
                        buildSnoozePickerAction(context, TYPE_DEADLINE, deadline.getId(),
                                title, body, notifId));

        safeNotify(context, notifId, builder.build());
    }

    public static void showSnoozedNotification(
            Context context, String type, long itemId, String title, String body, int notifId) {
        if (!hasNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);

        String channel = TYPE_DEADLINE.equals(type) ? CHANNEL_DEADLINE : CHANNEL_SCHEDULE;
        Class<?> targetActivity = TYPE_DEADLINE.equals(type)
                ? DeadlineActivity.class : ScheduleActivity.class;
        PendingIntent contentPi = PendingIntent.getActivity(
                context, notifId, new Intent(context, targetActivity), immutableFlags());

        String confirmLabel = TYPE_DEADLINE.equals(type)
                ? context.getString(R.string.reminder_action_mark_done)
                : context.getString(R.string.reminder_action_confirm);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_unilife_logo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, confirmLabel, buildConfirmAction(context, type, itemId, notifId))
                .addAction(0, context.getString(R.string.reminder_action_snooze_15),
                        buildQuickSnoozeAction(context, type, itemId, title, body, notifId, 15))
                .addAction(0, context.getString(R.string.reminder_action_snooze_more),
                        buildSnoozePickerAction(context, type, itemId, title, body, notifId));

        safeNotify(context, notifId, builder.build());
    }

    public static void showDailyDigestNotification(
            Context context, String todayDisplayDate,
            List<Schedule> todaySchedules, List<Deadline> dueDeadlines) {
        if (!hasNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);

        int scheduleCount = todaySchedules != null ? todaySchedules.size() : 0;
        int deadlineCount = dueDeadlines != null ? dueDeadlines.size() : 0;

        String title = context.getString(R.string.reminder_digest_title, todayDisplayDate);
        String summary = (scheduleCount == 0 && deadlineCount == 0)
                ? context.getString(R.string.reminder_digest_empty)
                : context.getString(R.string.reminder_digest_summary, scheduleCount, deadlineCount);

        StringBuilder bigText = new StringBuilder(summary);
        if (scheduleCount > 0) {
            bigText.append("\n\n").append(context.getString(R.string.reminder_digest_section_schedule));
            for (Schedule s : todaySchedules) {
                bigText.append("\n• ").append(s.getStartTime()).append("–").append(s.getEndTime())
                        .append(" ").append(s.getSubjectName());
                if (s.getRoom() != null && !s.getRoom().trim().isEmpty()) {
                    bigText.append(" (").append(s.getRoom().trim()).append(")");
                }
            }
        }
        if (deadlineCount > 0) {
            bigText.append("\n\n").append(context.getString(R.string.reminder_digest_section_deadline));
            for (Deadline d : dueDeadlines) {
                bigText.append("\n• ").append(d.getTitle())
                        .append(" (").append(DateTimeUtils.formatDisplayDate(d.getDueDate())).append(")");
            }
        }

        PendingIntent contentPi = PendingIntent.getActivity(
                context, NOTIFICATION_ID_DIGEST,
                new Intent(context, MainActivity.class), immutableFlags());

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_DIGEST)
                .setSmallIcon(R.drawable.ic_unilife_logo)
                .setContentTitle(title)
                .setContentText(summary)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(bigText.toString()))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentPi);

        safeNotify(context, NOTIFICATION_ID_DIGEST, builder.build());
    }

    private static void safeNotify(Context context, int notifId, android.app.Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            NotificationManagerCompat.from(context).notify(notifId, notification);
        } catch (SecurityException ignored) {
            // Người dùng đã thu hồi quyền thông báo trong lúc đang hiển thị
        }
    }

    public static void cancelNotification(Context context, int notifId) {
        NotificationManagerCompat.from(context).cancel(notifId);
    }

    private static PendingIntent buildConfirmAction(
            Context context, String type, long itemId, int notifId) {
        Intent intent = new Intent(context, ReminderAlarmReceiver.class);
        intent.setAction(ReminderAlarmReceiver.ACTION_CONFIRM);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_TYPE, type);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_ITEM_ID, itemId);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, notifId);
        int reqCode = 700_000 + Math.abs((type + "_confirm_" + itemId).hashCode() % 50_000);
        return PendingIntent.getBroadcast(context, reqCode, intent, immutableFlags());
    }

    private static PendingIntent buildQuickSnoozeAction(
            Context context, String type, long itemId, String title, String body,
            int notifId, int minutes) {
        Intent intent = new Intent(context, ReminderAlarmReceiver.class);
        intent.setAction(ReminderAlarmReceiver.ACTION_SNOOZE);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_TYPE, type);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_ITEM_ID, itemId);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_BODY, body);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, notifId);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_SNOOZE_MINUTES, minutes);
        int reqCode = 750_000 + Math.abs((type + "_snooze_" + itemId + "_" + minutes).hashCode() % 50_000);
        return PendingIntent.getBroadcast(context, reqCode, intent, immutableFlags());
    }

    private static PendingIntent buildSnoozePickerAction(
            Context context, String type, long itemId, String title, String body, int notifId) {
        Intent intent = new Intent(context, SnoozePickerActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_TYPE, type);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_ITEM_ID, itemId);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_BODY, body);
        intent.putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, notifId);
        int reqCode = 800_000 + Math.abs((type + "_picker_" + itemId).hashCode() % 50_000);
        return PendingIntent.getActivity(context, reqCode, intent, immutableFlags());
    }

    private static String mapPriorityLabel(Context context, String priority) {
        if (Deadline.PRIORITY_HIGH.equals(priority)) {
            return context.getString(R.string.deadline_priority_high);
        }
        if (Deadline.PRIORITY_LOW.equals(priority)) {
            return context.getString(R.string.deadline_priority_low);
        }
        return context.getString(R.string.deadline_priority_medium);
    }

    private static int immutableFlags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }
}
