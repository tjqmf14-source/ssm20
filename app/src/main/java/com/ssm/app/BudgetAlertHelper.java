package com.ssm.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Locale;

/**
 * 선택형 로컬 절약 알림 매니저:
 * - 월 예산 80% / 100% 돌파 시 당월 각 1회 경고 알림
 * - 매일 밤 9시(21:00) 오늘의 소비 정산 / 무지출 칭찬 리마인더 (선택 ON/OFF)
 */
final class BudgetAlertHelper {
    private static final String CHANNEL_ID = "ssm_budget_alerts";
    private static final String PREFS = "visual_preferences";
    static final String KEY_BUDGET_ALERT = "budget_alert_enabled";
    static final String KEY_DAILY_DIGEST = "daily_digest_enabled";
    private static final int NOTIF_BUDGET = 8101;
    private static final int NOTIF_DIGEST = 8102;
    private static final int REQ_DIGEST_ALARM = 8201;
    private static final NumberFormat WON = NumberFormat.getIntegerInstance(Locale.KOREA);

    private BudgetAlertHelper() {}

    static boolean isBudgetAlertEnabled(Context context) {
        return context != null && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_BUDGET_ALERT, true);
    }

    static boolean isDailyDigestEnabled(Context context) {
        return context != null && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_DAILY_DIGEST, false);
    }

    static boolean hasNotificationPermission(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT < 33) return true;
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private static void ensureChannel(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "거지 키우기 절약 알림", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("월 예산 80%·100% 도달 경고와 밤 9시 하루 정산 리마인더");
            nm.createNotificationChannel(ch);
        }
    }

    /** 거래 저장 후 이번 달 예산 80% / 100% 돌파 여부를 확인해 당월 1회씩 로컬 알림 발송. */
    @SuppressLint("MissingPermission")
    static void checkAndNotifyBudgetThreshold(Context context) {
        if (context == null || !isBudgetAlertEnabled(context) || !hasNotificationPermission(context)) return;
        YearMonth ym = YearMonth.now();
        long budget = LedgerPreferences.readBudget(context, ym.toString());
        if (budget <= 0L) return;

        long start = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long expense;
        try (TransactionDb db = new TransactionDb(context)) {
            expense = db.sumByTypeBetween(Transaction.TYPE_EXPENSE, start, end);
        } catch (RuntimeException e) {
            return;
        }

        double ratio = expense / (double) budget;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (ratio >= 1.0 && !prefs.getBoolean("alert_100_" + ym, false)) {
            prefs.edit().putBoolean("alert_100_" + ym, true).putBoolean("alert_80_" + ym, true).apply();
            post(context, NOTIF_BUDGET, "월 예산 100% 도달!",
                    "이번 달 지출이 " + WON.format(expense) + "원이에요. 거지 키우기와 잠시 숨을 골라볼까요?");
        } else if (ratio >= 0.8 && !prefs.getBoolean("alert_80_" + ym, false)) {
            prefs.edit().putBoolean("alert_80_" + ym, true).apply();
            long left = Math.max(0L, budget - expense);
            post(context, NOTIF_BUDGET, "월 예산 80% 도달!",
                    "남은 예산 " + WON.format(left) + "원 · 조금만 아끼면 거지 키우기 산행 성공이에요!");
        }
    }

    /** 매일 밤 9시(21:00) 하루 정산 리마인더 예약 또는 취소. */
    static void scheduleDailyDigest(Context context, boolean enabled) {
        if (context == null) return;
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(
                context.getApplicationContext(), REQ_DIGEST_ALARM,
                new Intent(context.getApplicationContext(), DailyDigestReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!enabled) {
            am.cancel(pi);
            return;
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 21);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    @SuppressLint("MissingPermission")
    static void postDailyDigestNow(Context context) {
        if (context == null || !isDailyDigestEnabled(context) || !hasNotificationPermission(context)) return;
        LocalDate today = LocalDate.now();
        long start = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long todayExpense = 0L;
        try (TransactionDb db = new TransactionDb(context)) {
            todayExpense = db.sumByTypeBetween(Transaction.TYPE_EXPENSE, start, end);
        } catch (RuntimeException ignored) { }

        boolean hideAmounts = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("hide_amounts", false);
        if (todayExpense <= 0L) {
            post(context, NOTIF_DIGEST, "오늘 무지출 달성!",
                    "대단해요! 거지 키우기와 황금 돼지저금통 보상을 확인해 보세요.");
        } else {
            String body = hideAmounts
                    ? "오늘의 소비 산행 기록을 거지 키우기에서 확인해 보세요."
                    : "오늘 소비 " + WON.format(todayExpense) + "원 · 거지 키우기 산행 기록을 확인해 보세요.";
            post(context, NOTIF_DIGEST, "오늘의 소비 산행 정산", body);
        }
    }

    @SuppressLint("MissingPermission")
    private static void post(Context context, int id, String title, String text) {
        ensureChannel(context);
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return;
        PendingIntent openApp = PendingIntent.getActivity(
                context, id,
                new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_ssm_monochrome)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build();
        nm.notify(id, notification);
    }
}
