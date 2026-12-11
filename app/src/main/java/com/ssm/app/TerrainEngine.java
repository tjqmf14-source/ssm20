package com.ssm.app;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure data-driven spending mountain & budget status engine (PRD Sections 07 & 08).
 * Separates terrain slope (day-over-day spending delta) from character mood (budget pace).
 */
final class TerrainEngine {
    static final double WEIGHT_DAILY = 0.60;
    static final double WEIGHT_MONTHLY = 0.40;

    enum Slope { DOWNHILL, FLAT, UPHILL, STEEP_UPHILL }

    enum Mood {
        VERY_RELAXED("매우 여유로움"),
        COMFORTABLE("편안함"),
        NORMAL("산행 중"),
        TIRED("조금 피곤함"),
        STRUGGLING("힘든 산행"),
        NO_BUDGET("예산 미설정");

        final String label;
        Mood(String label) { this.label = label; }
    }

    record BudgetMetrics(
            long todayExpense,
            long monthExpense,
            long monthlyBudget,
            long fixedBudget,
            long variableBudget,
            long dailyBaseline,
            long remainingBudget,
            long dailyRecommended,
            double dailyRatio,
            double monthlyPace,
            double compositeIndex,
            boolean monthlyOverBudget,
            Mood mood,
            Slope slope,
            String statusMessage
    ) {}

    record DayPoint(
            int dayOfMonth,
            long expense,
            boolean future,
            boolean refundValley,
            float normalizedX,
            float normalizedHeight
    ) {}

    record TerrainProfile(
            YearMonth month,
            int currentDayIndex,
            List<DayPoint> points,
            long maxExpense,
            int peakDayIndex,
            int calmestDayIndex,
            BudgetMetrics metrics
    ) {}

    private TerrainEngine() {}

    static TerrainProfile build(YearMonth month, long[] dailyExpenses, long monthlyBudget,
                                long fixedBudget, LocalDate today) {
        int daysInMonth = month.lengthOfMonth();
        long[] safeDays = new long[daysInMonth];
        if (dailyExpenses != null) {
            System.arraycopy(dailyExpenses, 0, safeDays, 0, Math.min(daysInMonth, dailyExpenses.length));
        }

        boolean isCurrentMonth = month.equals(YearMonth.from(today));
        boolean isFutureMonth = month.isAfter(YearMonth.from(today));
        int currentDayIndex = isFutureMonth ? 0
                : (isCurrentMonth ? Math.max(0, Math.min(daysInMonth - 1, today.getDayOfMonth() - 1)) : daysInMonth - 1);

        long maxExpense = 0L;
        long monthTotal = 0L;
        int peakIdx = 0;
        int calmIdx = 0;
        long minRecorded = Long.MAX_VALUE;

        for (int i = 0; i < daysInMonth; i++) {
            boolean future = isFutureMonth || (isCurrentMonth && i > currentDayIndex);
            if (!future) {
                long v = safeDays[i];
                monthTotal += v;
                if (v > maxExpense) {
                    maxExpense = v;
                    peakIdx = i;
                }
                if (v >= 0 && v < minRecorded) {
                    minRecorded = v;
                    calmIdx = i;
                }
            }
        }

        long scaleMax = Math.max(10_000L, maxExpense);
        List<DayPoint> points = new ArrayList<>(daysInMonth);
        for (int i = 0; i < daysInMonth; i++) {
            boolean future = isFutureMonth || (isCurrentMonth && i > currentDayIndex);
            long v = future ? 0L : safeDays[i];
            boolean refundValley = !future && v < 0L;
            float normX = daysInMonth <= 1 ? 0.5f : (float) i / (daysInMonth - 1);
            // Map actual spending cleanly into [0.08..0.92] so mountains never clip sky or floor.
            float normH = future ? 0.08f
                    : (refundValley ? 0.04f : (0.10f + 0.80f * Math.min(1f, (float) v / (float) scaleMax)));
            points.add(new DayPoint(i + 1, v, future, refundValley, normX, normH));
        }

        long todaySpend = isFutureMonth ? 0L : safeDays[currentDayIndex];
        long prevSpend = (!isFutureMonth && currentDayIndex > 0) ? safeDays[currentDayIndex - 1] : todaySpend;
        Slope slope = computeSlope(todaySpend, prevSpend, Math.max(10_000L, monthlyBudget / Math.max(1, daysInMonth)));
        BudgetMetrics metrics = evaluateBudget(month, currentDayIndex + 1, todaySpend, monthTotal,
                monthlyBudget, fixedBudget, slope);

        return new TerrainProfile(month, currentDayIndex, points, maxExpense, peakIdx, calmIdx, metrics);
    }

    static Slope computeSlope(long todaySpend, long yesterdaySpend, long referenceUnit) {
        long delta = todaySpend - yesterdaySpend;
        long mild = Math.max(3_000L, referenceUnit / 5L);
        long steep = Math.max(15_000L, referenceUnit);
        if (delta >= steep) return Slope.STEEP_UPHILL;
        if (delta >= mild) return Slope.UPHILL;
        if (delta <= -mild) return Slope.DOWNHILL;
        return Slope.FLAT;
    }

    static BudgetMetrics evaluateBudget(YearMonth month, int elapsedDays, long todayExpense,
                                        long monthExpense, long monthlyBudget, long fixedBudget, Slope slope) {
        int totalDays = month.lengthOfMonth();
        int clampedElapsed = Math.max(1, Math.min(totalDays, elapsedDays));
        int remainingDays = Math.max(1, totalDays - clampedElapsed + 1);

        long safeFixed = Math.max(0L, fixedBudget);
        long variableBudget = Math.max(0L, monthlyBudget - safeFixed);
        long variableSpent = Math.max(0L, monthExpense - Math.min(safeFixed, Math.max(0L, monthExpense)));

        if (monthlyBudget <= 0L || variableBudget <= 0L) {
            String msg = todayExpense <= 0L
                    ? "예산을 정하면 거지 키우기의 산행 난이도가 열려요!"
                    : "오늘도 천천히 가보자냥. 예산을 정해보자냥!";
            return new BudgetMetrics(todayExpense, monthExpense, monthlyBudget, safeFixed, variableBudget,
                    0L, 0L, 0L, 0.0, 0.0, 0.0, false, Mood.NO_BUDGET, slope, msg);
        }

        long dailyBaseline = Math.max(1L, variableBudget / totalDays);
        long plannedToDate = Math.max(1L, dailyBaseline * clampedElapsed);
        long remainingBudget = monthlyBudget - monthExpense;
        long dailyRecommended = Math.max(0L, remainingBudget) / remainingDays;

        double dailyRatio = Math.max(0.0, todayExpense / (double) dailyBaseline);
        double monthlyPace = Math.max(0.0, variableSpent / (double) plannedToDate);
        double composite = dailyRatio * WEIGHT_DAILY + monthlyPace * WEIGHT_MONTHLY;
        boolean overBudget = remainingBudget < 0L;

        Mood mood;
        if (overBudget || composite >= 1.0) mood = Mood.STRUGGLING;
        else if (composite >= 0.80) mood = Mood.TIRED;
        else if (composite >= 0.60) mood = Mood.NORMAL;
        else if (composite >= 0.30) mood = Mood.COMFORTABLE;
        else mood = Mood.VERY_RELAXED;

        String message = pickMessage(mood, overBudget, clampedElapsed);
        return new BudgetMetrics(todayExpense, monthExpense, monthlyBudget, safeFixed, variableBudget,
                dailyBaseline, remainingBudget, dailyRecommended, dailyRatio, monthlyPace, composite,
                overBudget, mood, slope, message);
    }

    static float sampleHeight(List<DayPoint> points, float normalizedX) {
        if (points == null || points.isEmpty()) return 0.12f;
        if (points.size() == 1) return points.get(0).normalizedHeight();
        float clamped = Math.max(0f, Math.min(1f, normalizedX));
        float pos = clamped * (points.size() - 1);
        int left = Math.min(points.size() - 2, (int) Math.floor(pos));
        float t = pos - left;
        return points.get(left).normalizedHeight() * (1f - t) + points.get(left + 1).normalizedHeight() * t;
    }

    private static String pickMessage(Mood mood, boolean overBudget, int seed) {
        if (overBudget) {
            return seed % 2 == 0 ? "월간 예산을 넘었다냥! 잠깐 숨 고르자냥." : "배낭이 무겁다냥… 천천히 내려가보자냥.";
        }
        return switch (mood) {
            case VERY_RELAXED -> new String[]{
                    "오늘은 발걸음이 가볍다냥!",
                    "배낭이 가벼워서 신난다냥!",
                    "오늘은 나비나 구경하자냥."
            }[seed % 3];
            case COMFORTABLE -> new String[]{
                    "냥냥, 산책하기 좋은 날이다냥.",
                    "기분 좋게 걷고 있다냥!",
                    "이 페이스 그대로 가보자냥."
            }[seed % 3];
            case NORMAL -> new String[]{
                    "오늘도 천천히 가보자냥.",
                    "조금씩 오르고 있다냥.",
                    "잠깐 쉬었다 가도 된다냥."
            }[seed % 3];
            case TIRED -> new String[]{
                    "조금 가팔라졌다냥… 힘내보자냥.",
                    "물 한 모금 마시고 가자냥!",
                    "슬슬 배낭이 묵직하다냥."
            }[seed % 3];
            case STRUGGLING -> new String[]{
                    "헉헉… 오늘 산이 좀 높다냥.",
                    "배낭에 뭐가 이렇게 많다냥?",
                    "집사가 오늘 열심히 썼다냥."
            }[seed % 3];
            case NO_BUDGET -> "예산을 정하면 거지 키우기의 산행이 시작돼요!";
        };
    }
}
