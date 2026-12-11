package com.ssm.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.NumberFormat;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/**
 * ⚔️ 4×2 픽셀 RPG 홈 위젯 전용 고해상도 캔버스 렌더러:
 * - 빈공간 0% 알짜배기 구성: 좌측 초대형 치즈냥이(+동행동물) 배틀 언덕 / 우측 RPG 상태창(순소비 + 예산 HP 바 + +기록 버튼)
 * - 앱과 100% 동일한 도트 팔레트, 시간대별 하늘(낮/노을/밤), Galmuri11 도트 폰트 적용
 */
final class SsmWidgetPixelRenderer {

    private static final NumberFormat WON = NumberFormat.getIntegerInstance(Locale.KOREA);

    // 4×2 와이드 위젯 기준 고해상도 캔버스 (2.15:1 비율 -> 946×440px, 픽셀 선명도 극대화)
    static final int W = 946;
    static final int H = 440;

    private SsmWidgetPixelRenderer() {}

    static Bitmap renderWide4x2(Context context, SsmWidgetHelper.WidgetState state) {
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        Paint pixel = new Paint();
        pixel.setFilterBitmap(false);
        pixel.setDither(false);

        Typeface boldTf = LedgerUi.pixelTypeface(context, true);
        Typeface regTf = LedgerUi.pixelTypeface(context, false);
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setTypeface(boldTf);

        int hour = LocalTime.now().getHour();
        boolean isNight = hour >= 20 || hour < 6;
        boolean isSunset = hour >= 17 && hour < 20;

        // 1. 픽셀 도트 하늘 배경 (시간대별 3단 밴드 + 둥근 모서리 클리핑)
        RectF cardRect = new RectF(6, 6, W - 6, H - 6);
        int skyTop = isNight ? 0xff161b3a : (isSunset ? 0xff5a3c63 : 0xff62a8d9);
        int skyMid = isNight ? 0xff222952 : (isSunset ? 0xffc46a56 : 0xff8ecae6);
        int skyLow = isNight ? 0xff2f3564 : (isSunset ? 0xfff0aa66 : 0xffcce8f4);
        if (state.overBudget() && !state.privacyHidden()) {
            skyTop = 0xff3b1d28;
            skyMid = 0xff662c3b;
            skyLow = 0xff8f444e;
        }

        fill.setColor(skyTop);
        c.drawRoundRect(cardRect, 28, 28, fill);
        c.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(cardRect, 28, 28, android.graphics.Path.Direction.CW);
        c.clipPath(clip);

        fill.setColor(skyMid);
        c.drawRect(0, H * 0.34f, W, H, fill);
        fill.setColor(skyLow);
        c.drawRect(0, H * 0.62f, W, H, fill);

        // 해 / 달 / 도트 별 / 도트 구름
        if (isNight) {
            fill.setColor(0xddfff3b0);
            int[][] stars = {{52, 86}, {122, 68}, {210, 94}, {310, 74}, {392, 108}, {468, 76}};
            for (int[] s : stars) c.drawRect(s[0], s[1], s[0] + 6, s[1] + 6, fill);
            fill.setColor(0xfffff099);
            c.drawRect(344, 72, 384, 112, fill);
            fill.setColor(skyTop);
            c.drawRect(360, 72, 390, 98, fill);
        } else {
            // 픽셀 태양
            fill.setColor(0x44ffe47a);
            c.drawCircle(358, 98, 42, fill);
            fill.setColor(0xffffe259);
            c.drawRect(338, 78, 378, 118, fill);
            fill.setColor(0xfffff8be);
            c.drawRect(346, 86, 370, 110, fill);
            // 픽셀 구름
            fill.setColor(0xeefffdf5);
            c.drawRect(64, 86, 148, 108, fill);
            c.drawRect(82, 72, 130, 88, fill);
            c.drawRect(220, 112, 286, 130, fill);
            c.drawRect(236, 100, 270, 114, fill);
        }

        // 2. 원경 픽셀 산 & 전경 계단식 도트 언덕 (앱 홈 화면과 100% 통일감!)
        int farHill = isNight ? 0xff2c4552 : (isSunset ? 0xff705c64 : 0xff6da37a);
        int grassTop = isNight ? 0xff3b6e52 : (isSunset ? 0xff6a8f4e : 0xff73b85c);
        int grassHi = isNight ? 0xff4f8a66 : (isSunset ? 0xff8bb062 : 0xff98d46c);
        int soilCol = isNight ? 0xff3b271c : 0xff7a4d2f;
        int soilDark = isNight ? 0xff281a12 : 0xff5a351e;

        // 원경 산맥 (도트 계단형)
        fill.setColor(farHill);
        for (int x = 0; x < W; x += 16) {
            float wave = (float) Math.sin(x * 0.009f + 0.5f) * 34f + (float) Math.cos(x * 0.017f) * 18f;
            float topY = H * 0.56f + wave;
            c.drawRect(x, topY, x + 17, H, fill);
        }

        // 전경 언덕 (좌측 냥이가 서는 평탄 + 완만 언덕)
        float groundY = H - 94f;
        fill.setColor(soilDark);
        c.drawRect(0, groundY + 26, W, H, fill);
        fill.setColor(soilCol);
        c.drawRect(0, groundY + 14, W, groundY + 34, fill);
        fill.setColor(grassTop);
        c.drawRect(0, groundY, W, groundY + 22, fill);
        fill.setColor(grassHi);
        c.drawRect(0, groundY, W, groundY + 8, fill);

        // 도트 잔디/꽃 포인트
        fill.setColor(0xfff8d85c);
        c.drawRect(36, groundY + 6, 44, groundY + 14, fill);
        c.drawRect(388, groundY + 8, 396, groundY + 16, fill);
        fill.setColor(0xfff79ab0);
        c.drawRect(342, groundY + 5, 350, groundY + 13, fill);

        // 3. 좌측 메인 무대: 초대형 치즈냥이 + 동행 동물 1마리! (비율 꽉 채움)
        // 냥이 아래 픽셀 그림자
        fill.setColor(0x441a100c);
        c.drawRect(76, groundY + 2, 314, groundY + 18, fill);

        // 무지출 황금 방어막 / 오라 연출
        boolean zeroToday = !state.privacyHidden() && state.todayExpense() == 0L;
        if (zeroToday) {
            fill.setColor(0x3affdf4d);
            c.drawCircle(198, groundY - 96, 118, fill);
            stroke.setStrokeWidth(4f);
            stroke.setColor(0x99ffe66d);
            c.drawCircle(198, groundY - 96, 112, stroke);
        }

        // 초대형 치즈냥이 (원본 24×20 -> scale 10 = 240×200px! 위젯 높이의 절반 이상 차지!)
        PixelCatSprites.Pose pose = state.overBudget() ? PixelCatSprites.Pose.TIRED_0 : PixelCatSprites.Pose.HAPPY_0;
        Bitmap catRaw = PixelCatSprites.cat(pose, state.hat(), state.scarf(), state.pack(), state.skin());
        int catScale = 10;
        float catW = catRaw.getWidth() * catScale;
        float catH = catRaw.getHeight() * catScale;
        float catLeft = 74f;
        float catTop = groundY - catH + 10f;
        PixelCatSprites.drawPixelBitmap(c, catRaw, catLeft, catTop, catScale, false, pixel);

        // 동행 동물 1마리 (있으면 냥이 옆/위에 깜찍하게 함께 배치 + 유니크 보라 / 전설 노랑 오라!)
        try {
            List<IdleDefenseEngine.SquadMember> squad = IdleDefenseEngine.loadSquad(context, 1.0f);
            if (!squad.isEmpty()) {
                IdleDefenseEngine.SquadMember m = squad.get(0);
                AnimalCatalog.Species sp = m.species();
                Bitmap spBmp = AnimalCatalog.sprite(sp, 0, m.shiny());
                int spScale = sp.isFlyer() ? 5 : 6;
                float sw = spBmp.getWidth() * spScale;
                float sh = spBmp.getHeight() * spScale;
                float spCx = sp.isFlyer() ? 356f : 362f;
                float spTop = sp.isFlyer() ? (groundY - 196f) : (groundY - sh + 8f);
                if (sp.isMythic()) {
                    fill.setColor(0x4affdf3b);
                    c.drawCircle(spCx, spTop + sh * 0.5f, Math.max(sw, sh) * 0.62f, fill);
                } else if (sp.rarity() == AnimalCatalog.Rarity.UNIQUE) {
                    fill.setColor(0x4ab96bff);
                    c.drawCircle(spCx, spTop + sh * 0.5f, Math.max(sw, sh) * 0.62f, fill);
                }
                PixelCatSprites.drawPixelBitmap(c, spBmp, spCx - sw * 0.5f, spTop, spScale, false, pixel);
            }
        } catch (RuntimeException ignored) { }

        // 4. 상단 슬림 RPG 리본 바 (스테이지 · 레벨 · 코인 · 방치 수확)
        fill.setColor(0xd8241712);
        c.drawRect(0, 0, W, 56, fill);
        fill.setColor(0xfff8d55c);
        c.drawRect(0, 54, W, 58, fill);

        txt.setTypeface(boldTf);
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTextSize(25f);
        txt.setColor(0xfff8d85c);
        c.drawText("Lv." + state.level(), 22, 39, txt);

        txt.setColor(0xfffff7e6);
        txt.setTextSize(23f);
        c.drawText("· " + state.worldName(), 118, 39, txt);

        // 우측 상단 코인 & 방치수확 뱃지
        txt.setTextAlign(Paint.Align.RIGHT);
        txt.setTextSize(23f);
        String topRight = state.idleCoins() > 0
                ? ("●" + state.coins() + "  |  수확 +" + state.idleCoins() + "●")
                : ("● " + state.coins() + " 코인");
        txt.setColor(state.idleCoins() > 0 ? 0xff9dff7a : 0xfff8d85c);
        c.drawText(topRight, W - 22, 39, txt);

        // 5. 우측 RPG 스테이터스 패널 (빈공간 없이 꽉 채운 가계부 핵심 정보!)
        RectF panel = new RectF(434, 72, W - 18, H - 18);
        fill.setColor(0xe6261913);
        c.drawRoundRect(panel, 20, 20, fill);
        stroke.setStrokeWidth(4f);
        stroke.setColor(0xffc99342);
        c.drawRoundRect(panel, 20, 20, stroke);
        stroke.setStrokeWidth(2f);
        stroke.setColor(0x44fff3cf);
        c.drawRoundRect(new RectF(panel.left + 5, panel.top + 5, panel.right - 5, panel.bottom - 5), 16, 16, stroke);

        float px = panel.left + 22f;
        float pr = panel.right - 22f;

        // (1) 이번 달 순소비 라벨 + 상태 뱃지
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTypeface(regTf);
        txt.setTextSize(22f);
        txt.setColor(0xffe8d5be);
        String headLbl = state.locked() ? "거지 키우기 잠금됨" : (state.monthLabel() + " 순소비");
        c.drawText(headLbl, px, panel.top + 38, txt);

        // 우측 미니 상태 태그 (무지출 방어막 / 예산초과 등)
        txt.setTextAlign(Paint.Align.RIGHT);
        txt.setTypeface(boldTf);
        txt.setTextSize(20f);
        String badge = state.privacyHidden() ? "숨김"
                : (state.overBudget() ? "⚠ 예산초과" : (zeroToday ? "🛡 무지출 방어" : ("오늘 " + SsmWidgetHelper.formatCompactWon(state.todayExpense()))));
        txt.setColor(state.overBudget() ? 0xffff7a85 : (zeroToday ? 0xff92f078 : 0xfff8d85c));
        c.drawText(badge, pr, panel.top + 38, txt);

        // (2) 이번 달 총 지출 금액 (초대형 선명 도트 볼드!)
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTypeface(boldTf);
        String amountStr = state.privacyHidden() ? "•••• 원" : (WON.format(state.expense()) + "원");
        float amtSize = amountStr.length() > 11 ? 42f : (amountStr.length() > 9 ? 48f : 54f);
        txt.setTextSize(amtSize);
        txt.setColor(0xff140c08);
        c.drawText(amountStr, px + 3, panel.top + 104, txt); // 도트 그림자
        txt.setColor(0xffffffff);
        c.drawText(amountStr, px, panel.top + 101, txt);

        // (3) RPG 예산 HP 바!
        float barTop = panel.top + 126f;
        float barH = 34f;
        RectF barBg = new RectF(px, barTop, pr, barTop + barH);
        fill.setColor(0xff140c08);
        c.drawRoundRect(barBg, 8, 8, fill);

        float hpRatio;
        String hpLabel;
        if (state.privacyHidden()) {
            hpRatio = 0f;
            hpLabel = state.locked() ? "LOCKED" : "HIDDEN";
        } else if (state.budget() > 0) {
            long left = state.budget() - state.expense();
            hpRatio = Math.max(0f, Math.min(1f, (float) left / (float) state.budget()));
            hpLabel = left >= 0
                    ? ("HP 남은 " + SsmWidgetHelper.formatCompactWon(left) + " (" + Math.round(hpRatio * 100) + "%)")
                    : ("HP 초과 -" + SsmWidgetHelper.formatCompactWon(Math.abs(left)));
        } else {
            hpRatio = state.count() > 0 ? 0.65f : 0.15f;
            hpLabel = "이번 달 " + state.count() + "건 기록";
        }

        int hpColor = hpRatio > 0.45f ? 0xff62cc5a : (hpRatio > 0.20f ? 0xfff5b938 : 0xffe84a5f);
        int hpHi = hpRatio > 0.45f ? 0xff92e87d : (hpRatio > 0.20f ? 0xffffdc73 : 0xffff7a8a);
        if (hpRatio > 0.01f) {
            float fillW = Math.max(14f, (barBg.width() - 8f) * hpRatio);
            RectF barFg = new RectF(barBg.left + 4, barBg.top + 4, barBg.left + 4 + fillW, barBg.bottom - 4);
            fill.setColor(hpColor);
            c.drawRoundRect(barFg, 5, 5, fill);
            fill.setColor(hpHi);
            c.drawRect(barFg.left + 2, barFg.top + 2, barFg.right - 2, barFg.top + 9, fill);
        }
        stroke.setStrokeWidth(2.5f);
        stroke.setColor(0xff8c6239);
        c.drawRoundRect(barBg, 8, 8, stroke);

        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(boldTf);
        txt.setTextSize(19f);
        txt.setColor(0xff140c08);
        c.drawText(hpLabel, barBg.centerX() + 2, barBg.bottom - 8, txt);
        txt.setColor(0xffffffff);
        c.drawText(hpLabel, barBg.centerX(), barBg.bottom - 10, txt);

        // (4) 하단 알짜 정보 + [+ 지출 기록] 픽셀 버튼!
        float botTop = barTop + barH + 18f;
        float btnW = 148f;
        float btnH = panel.bottom - 16f - botTop;
        RectF addBtn = new RectF(pr - btnW, botTop, pr, panel.bottom - 16f);

        // 좌측 미니 스탯 2줄 (냥이 한마디 / 무기 & 건수)
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTypeface(boldTf);
        txt.setTextSize(21f);
        txt.setColor(0xfff8d85c);
        c.drawText("⚔ " + state.weaponLabel(), px, botTop + 30f, txt);

        txt.setTypeface(regTf);
        txt.setTextSize(19f);
        txt.setColor(0xffd4c2ad);
        String quoteShort = state.privacyHidden() ? "터치하여 열기" : trimTo(state.quote(), 14);
        c.drawText(quoteShort, px, botTop + 62f, txt);

        // 우측 하단 황금 픽셀 [+ 기록] 버튼
        fill.setColor(0xffb56e18);
        c.drawRoundRect(new RectF(addBtn.left, addBtn.top + 5, addBtn.right, addBtn.bottom + 5), 14, 14, fill);
        fill.setColor(0xfff8c846);
        c.drawRoundRect(addBtn, 14, 14, fill);
        fill.setColor(0xffffe68c);
        c.drawRect(addBtn.left + 8, addBtn.top + 4, addBtn.right - 8, addBtn.top + 11, fill);
        stroke.setStrokeWidth(3f);
        stroke.setColor(0xff2b1d16);
        c.drawRoundRect(addBtn, 14, 14, stroke);

        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(boldTf);
        txt.setTextSize(25f);
        txt.setColor(0xff2b1d16);
        c.drawText("+ 기록", addBtn.centerX(), addBtn.centerY() + 9, txt);

        // 좌측 하단 풀밭 위 작은 말풍선/스탯 태그 (빈공간 완벽 제거!)
        RectF leftTag = new RectF(18, H - 64, 416, H - 18);
        fill.setColor(0xcc241712);
        c.drawRoundRect(leftTag, 12, 12, fill);
        stroke.setStrokeWidth(2.5f);
        stroke.setColor(0xff9c6b36);
        c.drawRoundRect(leftTag, 12, 12, stroke);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(boldTf);
        txt.setTextSize(20f);
        txt.setColor(0xfffff2cf);
        String leftStatus = state.privacyHidden()
                ? "🐾 터치해서 씀 가계부 열기"
                : ("🐾 " + state.moodLabel() + " · " + state.count() + "건 기록");
        c.drawText(leftStatus, leftTag.centerX(), leftTag.centerY() + 7, txt);

        c.restore();

        // 6. 전체 외곽선 (에스프레소 2px + 황금 이너 1px 픽셀 프레임!)
        stroke.setStrokeWidth(6f);
        stroke.setColor(0xff2b1d16);
        c.drawRoundRect(cardRect, 28, 28, stroke);
        stroke.setStrokeWidth(2.5f);
        stroke.setColor(0x88f8d55c);
        c.drawRoundRect(new RectF(11, 11, W - 11, H - 11), 24, 24, stroke);

        return out;
    }

    private static String trimTo(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
