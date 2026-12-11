package com.ssm.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 1시간 갱신 숲속 도토리 주식시장 전용 실시간 라인·영역 그래프 뷰.
 * - 한국 주식 컬러 규칙: 기준가 대비 상승(빨강 #ff5b62) / 하락(파랑 #5ec8ff)
 * - full 모드: 12시간 추이 + 최고/최저/기준가/보유 평단가 점선 + 시각 축 + 현재가 발광 포인트
 * - compact 모드: 종목 카드 / 미니게임 허브에 들어가는 미니 스파크라인 차트
 */
final class StockChartView extends View {
    private final float density;
    private final boolean compact;
    private List<Integer> prices = new ArrayList<>();
    private int basePrice = 20;
    private int avgBuyPrice = 0; // > 0 일 때만 평단가 점선 표시
    private int currentHour = 12;
    private int intervalMinutes=60,currentMinute=720;
    private String headerLabel = "";

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint refPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint avgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    StockChartView(Context context, boolean compact) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.compact = compact;

        bgPaint.setStyle(Paint.Style.FILL);
        bgPaint.setColor(compact ? 0xff221b17 : 0xff1a1411);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(compact ? 1f : 1.5f));
        borderPaint.setColor(compact ? 0xff45362d : 0xff5a4538);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1f));
        gridPaint.setColor(0xff302620);

        refPaint.setStyle(Paint.Style.STROKE);
        refPaint.setStrokeWidth(dp(1f));
        refPaint.setColor(0xff9b8a78);
        refPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(3)}, 0));

        avgPaint.setStyle(Paint.Style.STROKE);
        avgPaint.setStrokeWidth(dp(1.2f));
        avgPaint.setColor(0xfff8d85c);
        avgPaint.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(3)}, 0));

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(compact ? 2.0f : 2.6f));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);
        dotPaint.setStyle(Paint.Style.FILL);

        textPaint.setTypeface(LedgerUi.pixelTypeface(context, false));
        textPaint.setTextSize(dp(11.5f));
        textPaint.setColor(0xffb5a394);

        titlePaint.setTypeface(LedgerUi.pixelTypeface(context, true));
        titlePaint.setTextSize(dp(13.0f));
        titlePaint.setColor(0xfff5ead6);
    }

    void setMarketData(List<Integer> prices,int base,int avg,int minute,String label){setData(prices,base,avg,minute/60,label);intervalMinutes=10;currentMinute=minute;invalidate();}
    private float dp(float v) {
        return v * density;
    }

    void setData(List<Integer> hourlyPrices, int basePrice, int avgBuyPrice, int currentHour, String headerLabel) {
        this.prices = hourlyPrices == null ? new ArrayList<>() : new ArrayList<>(hourlyPrices);
        this.basePrice = Math.max(1, basePrice);
        this.avgBuyPrice = Math.max(0, avgBuyPrice);
        this.currentHour = currentHour;this.currentMinute=currentHour*60;this.intervalMinutes=60;
        this.headerLabel = headerLabel == null ? "" : headerLabel;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float r = dp(compact ? 6f : 10f);
        cardRect.set(dp(1), dp(1), w - dp(1), h - dp(1));
        canvas.drawRoundRect(cardRect, r, r, bgPaint);
        canvas.drawRoundRect(cardRect, r, r, borderPaint);

        if (prices.isEmpty()) return;

        int minV = basePrice;
        int maxV = basePrice;
        for (int p : prices) {
            if (p < minV) minV = p;
            if (p > maxV) maxV = p;
        }
        if (avgBuyPrice > 0) {
            if (avgBuyPrice < minV) minV = avgBuyPrice;
            if (avgBuyPrice > maxV) maxV = avgBuyPrice;
        }
        int padSpan = Math.max(4, Math.round((maxV - minV) * 0.18f));
        int lo = Math.max(0, minV - padSpan);
        int hi = Math.max(lo + 6, maxV + padSpan);

        int lastPrice = prices.get(prices.size() - 1);
        boolean isUp = lastPrice >= basePrice;
        int accent = isUp ? 0xffff5b62 : 0xff5ec8ff;
        int accentGlow = isUp ? 0x55ff5b62 : 0x555ec8ff;
        int accentFillTop = isUp ? 0x58ff5b62 : 0x585ec8ff;

        float leftPad = compact ? dp(6) : dp(36);
        float rightPad = compact ? dp(8) : dp(12);
        float topPad = compact ? dp(6) : dp(26);
        float bottomPad = compact ? dp(6) : dp(20);
        float plotW = Math.max(1f, w - leftPad - rightPad);
        float plotH = Math.max(1f, h - topPad - bottomPad);

        // 가로 그리드 & 가격 라벨 (full 모드)
        if (!compact) {
            for (int i = 0; i <= 3; i++) {
                float frac = i / 3f;
                float gy = topPad + frac * plotH;
                canvas.drawLine(leftPad, gy, leftPad + plotW, gy, gridPaint);
                int val = Math.round(hi - frac * (hi - lo));
                textPaint.setTextAlign(Paint.Align.RIGHT);
                canvas.drawText(val + "●", leftPad - dp(4), gy + dp(3), textPaint);
            }
            // 상단 타이틀 + 고가/저가 요약
            int hiReal = prices.get(0), loReal = prices.get(0);
            for (int p : prices) {
                if (p > hiReal) hiReal = p;
                if (p < loReal) loReal = p;
            }
            titlePaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(headerLabel, dp(10), dp(16), titlePaint);
            textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setColor(0xffd6c7b8);
            canvas.drawText(String.format(Locale.KOREA, "고 %d · 저 %d", hiReal, loReal), w - dp(10), dp(16), textPaint);
            textPaint.setColor(0xffb5a394);
        }

        // 기준가 점선
        float baseY = topPad + (1f - (basePrice - lo) / (float) (hi - lo)) * plotH;
        canvas.drawLine(leftPad, baseY, leftPad + plotW, baseY, refPaint);

        // 보유 평단가 점선 (황금색)
        if (avgBuyPrice > 0) {
            float avgY = topPad + (1f - (avgBuyPrice - lo) / (float) (hi - lo)) * plotH;
            canvas.drawLine(leftPad, avgY, leftPad + plotW, avgY, avgPaint);
            if (!compact) {
                textPaint.setTextAlign(Paint.Align.RIGHT);
                textPaint.setColor(0xfff8d85c);
                canvas.drawText("평단 " + avgBuyPrice + "●", leftPad + plotW, Math.max(topPad + dp(10), avgY - dp(3)), textPaint);
                textPaint.setColor(0xffb5a394);
            }
        }

        // 시세折선 + 그라데이션 영역
        linePath.reset();
        fillPath.reset();
        int n = prices.size();
        float lastX = leftPad;
        float lastY = topPad + plotH * 0.5f;
        for (int i = 0; i < n; i++) {
            float x = (n == 1) ? (leftPad + plotW * 0.5f) : (leftPad + (i / (float) (n - 1)) * plotW);
            float y = topPad + (1f - (prices.get(i) - lo) / (float) (hi - lo)) * plotH;
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, topPad + plotH);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            lastX = x;
            lastY = y;
        }
        fillPath.lineTo(lastX, topPad + plotH);
        fillPath.close();

        fillPaint.setShader(new LinearGradient(0, topPad, 0, topPad + plotH,
                accentFillTop, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawPath(fillPath, fillPaint);

        linePaint.setColor(accent);
        canvas.drawPath(linePath, linePaint);

        // 데이터 포인트 (full 모드) + 시간 축
        if (!compact) {
            float sq = dp(2.2f);
            for (int i = 0; i < n; i++) {
                float x = (n == 1) ? (leftPad + plotW * 0.5f) : (leftPad + (i / (float) (n - 1)) * plotW);
                float y = topPad + (1f - (prices.get(i) - lo) / (float) (hi - lo)) * plotH;
                if (i < n - 1) {
                    dotPaint.setColor(accent);
                    canvas.drawRect(x - sq, y - sq, x + sq, y + sq, dotPaint);
                }
                if (i == 0 || i == n / 3 || i == (n * 2) / 3 || i == n - 1) {
                    int minuteLabel = Math.floorMod(currentMinute - (n - 1 - i)*intervalMinutes, 1440);
                    textPaint.setTextAlign(i == n - 1 ? Paint.Align.RIGHT : (i == 0 ? Paint.Align.LEFT : Paint.Align.CENTER));
                    canvas.drawText(i == n - 1 ? "현재" : String.format(Locale.KOREA, "%02d:%02d", minuteLabel/60,minuteLabel%60),
                            x, h - dp(5), textPaint);
                }
            }
        }

        // 현재가 발광 포인트 (오른쪽 끝)
        dotPaint.setColor(accentGlow);
        canvas.drawCircle(lastX, lastY, dp(compact ? 4.8f : 6.8f), dotPaint);
        dotPaint.setColor(accent);
        canvas.drawCircle(lastX, lastY, dp(compact ? 2.6f : 3.6f), dotPaint);
        dotPaint.setColor(0xfffffdf7);
        canvas.drawCircle(lastX, lastY, dp(compact ? 1.2f : 1.7f), dotPaint);
    }
}
