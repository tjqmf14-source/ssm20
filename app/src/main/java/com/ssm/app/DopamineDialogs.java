package com.ssm.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.ssm.app.LedgerUi.*;

/**
 * 거지 키우기 10대 고도파민 컨텐츠 전용 인터랙티브 팝업 모음:
 * - ③ 8비트 황금 캡슐 뽑기 (갓챠 + 10회 천장)
 * - ④ 발라트로식 연쇄 배수 잭팟 정산 쇼
 * - ① 절약 알 부화 팡파르
 * - ⑤ 숲속 도토리 주식시장
 * - ⑦ 캠프파이어 보글보글 요리 도감(20종)
 * - ⑥ 동물 3마리 비밀 보물섬 원정대
 * - ⑩ 히든 업적(???) & 황금 트로피 진열장 15종
 */
final class DopamineDialogs {
    private DopamineDialogs() {}

    private static ScrollView wrapScroll(Activity a, View inner) {
        ScrollView sv = new ScrollView(a);
        sv.addView(inner);
        sv.setVerticalScrollBarEnabled(false);
        return sv;
    }

    /** ① 신비의 절약 알 부화 팡파르 팝업 */
    static void showEggHatch(Activity activity, LedgerUi ui, DopamineEngine.HatchResult res, Runnable onDone) {
        if (activity == null || res == null) return;
        LinearLayout box = ui.column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(14));

        TextView tag = ui.pixelLabel(res.shiny() ? "✨ 전설의 반짝이 부화!!" : (res.isNewDex() ? "🎉 NEW 도감 등록!" : "🥚 부화 성공!"),
                12, BRAND_DARK);
        tag.setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5));
        tag.setBackground(ui.shape(res.shiny() ? GOLD : LIME, 99, 0));
        box.addView(tag);

        ImageView img = new ImageView(activity);
        Bitmap raw = AnimalCatalog.sprite(res.species(), 0, res.shiny());
        img.setImageBitmap(Bitmap.createScaledBitmap(raw, ui.dp(96), ui.dp(88), false));
        img.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(106), ui.dp(96));
        ilp.topMargin = ui.dp(12);
        box.addView(img, ilp);

        ui.add(box, ui.heading((res.shiny() ? "✨ " : "") + res.species().name(), 20), 8);
        ui.add(box, ui.text(String.format(Locale.KOREA, "%s · %s · +%d● · +%d XP",
                res.species().sizeTier().label, res.species().motionKind().label, res.coins(), res.xp()),
                12, MUTED, true), 4);
        ui.add(box, ui.text("동행 파트너 지정은 [모험 > 도감], 보상 장비 착용·탈착은 [모험 > 꾸미기]에서 가능해요!",
                11, BRAND, false), 6);

        AdventureDex.playSfx(activity, "treasure");
        PixelDialogStyler.builder(activity)
                .setTitle("🥚 빠직!! 신비의 알이 부화했어요!")
                .setView(box)
                .setPositiveButton("반가워!", (d, w) -> { if (onDone != null) onDone.run(); })
                .setOnCancelListener(d -> { if (onDone != null) onDone.run(); })
                .show();
    }

    /** ③ 8비트 황금 캡슐 뽑기(갓챠 + 10회 전설 천장) 팝업 */
    static void showGacha(Activity activity, LedgerUi ui, Runnable onChanged) {
        if (activity == null) return;
        Handler handler = new Handler(Looper.getMainLooper());
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(12));

        TextView headerInfo = ui.text("", 12, MUTED, true);
        root.addView(headerInfo);

        LinearLayout stage = ui.bentoCard(BRAND_DARK, GOLD, 16);
        stage.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView rarityBadge = ui.pixelLabel("8비트 황금 캡슐 머신", 12, BRAND_DARK);
        rarityBadge.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4));
        rarityBadge.setBackground(ui.shape(GOLD, 99, 0));
        stage.addView(rarityBadge);

        ImageView preview = new ImageView(activity);
        Bitmap defaultCat = PixelCatSprites.cat(PixelCatSprites.Pose.HAPPY_0, "hat_astro", "scarf_cape", "pack_wings");
        preview.setImageBitmap(Bitmap.createScaledBitmap(defaultCat, ui.dp(76), ui.dp(64), false));
        preview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ui.dp(88), ui.dp(72));
        plp.topMargin = ui.dp(10);
        stage.addView(preview, plp);

        TextView resultTitle = ui.text("전설 한정 코스튬 & 랜드마크에 도전!", 15, SURFACE, true);
        resultTitle.setGravity(Gravity.CENTER);
        ui.add(stage, resultTitle, 8);
        TextView resultDesc = ui.text("우주 헬멧 · 마법사 망토 · 천사 날개 · 노천 온천 · 미니 열기구 · 별빛 분수대", 11, HERO_MUTED, false);
        resultDesc.setGravity(Gravity.CENTER);
        ui.add(stage, resultDesc, 4);
        ui.add(root, stage, 10);

        Button pullBtn = ui.button("🎰 " + DopamineEngine.GACHA_COST + "● 캡슐 돌리기!", true, null);
        pullBtn.setBackground(ui.ripple(LIME, 14, 0));
        pullBtn.setTextColor(BRAND_DARK);
        ui.add(root, pullBtn, 12);

        Runnable syncHeader = () -> {
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            int pity = DopamineEngine.gachaPityCount(activity);
            headerInfo.setText(String.format(Locale.KOREA, "보유 ● %d 코인 · 전설 천장 %d / %d회",
                    prof.coinBalance(), pity, DopamineEngine.GACHA_PITY_MAX));
            pullBtn.setEnabled(prof.coinBalance() >= DopamineEngine.GACHA_COST);
        };
        syncHeader.run();

        pullBtn.setOnClickListener(v -> {
            SsmHaptics.confirm(v);
            DopamineEngine.GachaPullResult res = DopamineEngine.pullGacha(activity);
            if (res == null) {
                Toast.makeText(activity, "절약 코인이 부족해요 (" + DopamineEngine.GACHA_COST + "● 필요)", Toast.LENGTH_SHORT).show();
                return;
            }
            pullBtn.setEnabled(false);
            rarityBadge.setText("드르르륵...");
            rarityBadge.setBackground(ui.shape(SOFT, 99, 0));
            resultTitle.setText("황금 캡슐이 굴러 나오고 있어요!");
            resultDesc.setText("두근두근...");
            AdventureDex.playSfx(activity, "jump");

            handler.postDelayed(() -> {
                if (activity.isDestroyed()) return;
                DopamineEngine.GachaReward rw = res.reward();
                rarityBadge.setText(rw.rarity().label);
                rarityBadge.setBackground(ui.shape(rw.rarity().color, 99, 0));
                rarityBadge.setTextColor(rw.rarity() == DopamineEngine.GachaRarity.LEGENDARY ? BRAND_DARK : SURFACE);
                String dupTag = res.duplicate() ? String.format(Locale.KOREA, " (중복 환급 +%d●)", res.coinsGranted()) : "";
                resultTitle.setText(String.format(Locale.KOREA, "%s%s", rw.name(), dupTag));
                String descSuffix = !"consumable".equals(rw.slot()) ? "\n(모험 > 꾸미기 장비칸에서 자유롭게 착용·탈착 가능!)" : "";
                resultDesc.setText(String.format(Locale.KOREA, "%s%s", rw.desc(), descSuffix));
                if (SsmGameEngine.SLOT_CAMP.equals(rw.slot())) {
                    Bitmap b = WorldAdventureEngine.campItemPreview(rw.id());
                    preview.setImageBitmap(Bitmap.createScaledBitmap(b, ui.dp(68), ui.dp(60), false));
                } else if (!"consumable".equals(rw.slot())) {
                    Bitmap b = PixelCatSprites.cat(PixelCatSprites.Pose.HAPPY_0,
                            SsmGameEngine.SLOT_HAT.equals(rw.slot()) ? rw.id() : "",
                            SsmGameEngine.SLOT_SCARF.equals(rw.slot()) ? rw.id() : "",
                            SsmGameEngine.SLOT_PACK.equals(rw.slot()) ? rw.id() : "");
                    preview.setImageBitmap(Bitmap.createScaledBitmap(b, ui.dp(76), ui.dp(64), false));
                }
                SsmHaptics.confirm(v);
                AdventureDex.playSfx(activity, rw.rarity() == DopamineEngine.GachaRarity.LEGENDARY ? "treasure" : "pet");
                syncHeader.run();
                if (onChanged != null) onChanged.run();
            }, 520L);
        });

        PixelDialogStyler.builder(activity)
                .setTitle("🎰 8비트 황금 캡슐 뽑기")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ④ 발라트로(Balatro)식 연쇄 배수 잭팟 정산 쇼 팝업 */
    static void showBalatroJackpot(Activity activity, LedgerUi ui, String title,
                                   DopamineEngine.JackpotBreakdown bd, Runnable onDone) {
        if (activity == null || bd == null) return;
        Handler handler = new Handler(Looper.getMainLooper());
        LinearLayout box = ui.column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(ui.dp(20), ui.dp(14), ui.dp(20), ui.dp(14));

        TextView bigScore = ui.pixelLabel(bd.baseCoins() + "●", 30, BRAND);
        box.addView(bigScore);
        TextView sub = ui.text("기본 보상에서 배수 연쇄 점화 중...", 12, MUTED, true);
        ui.add(box, sub, 4);

        LinearLayout stepsBox = ui.column();
        ui.add(box, stepsBox, 10);

        AlertDialog dialog = PixelDialogStyler.builder(activity)
                .setTitle("💥 " + title)
                .setView(box)
                .setPositiveButton("대박 수령!", (d, w) -> { if (onDone != null) onDone.run(); })
                .setOnCancelListener(d -> { if (onDone != null) onDone.run(); })
                .create();
        dialog.show();

        float running = bd.baseCoins();
        for (int i = 0; i < bd.steps().size(); i++) {
            final DopamineEngine.MultiplierStep step = bd.steps().get(i);
            running *= step.factor();
            final int displayVal = (i == bd.steps().size() - 1) ? bd.finalCoins() : Math.round(running);
            final boolean isLast = (i == bd.steps().size() - 1);
            handler.postDelayed(() -> {
                if (activity.isDestroyed() || !dialog.isShowing()) return;
                TextView pill = ui.text(String.format(Locale.KOREA, "%s  ×%.2f!", step.label(), step.factor()),
                        13, step.critical() ? BRAND_DARK : INK, true);
                pill.setGravity(Gravity.CENTER);
                pill.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
                pill.setBackground(ui.shape(step.critical() ? GOLD : LIME_SOFT, 12, step.critical() ? BRAND : LIME_LINE));
                ui.add(stepsBox, pill, 6);
                bigScore.setText(String.format(Locale.KOREA, "%d●", displayVal));
                if (isLast) {
                    sub.setText(bd.megaCrit() ? "🔥 MEGA CRITICAL JACKPOT!!" : "✨ 배수 잭팟 정산 완료!");
                    sub.setTextColor(BRAND);
                }
                SsmHaptics.confirm(bigScore);
                AdventureDex.playSfx(activity, step.critical() ? "treasure" : "jump");
            }, 340L * (i + 1));
        }
        if (bd.steps().isEmpty()) {
            sub.setText("✨ 보상 정산 완료!");
        }
    }

    /** ⑤ 숲속 도토리 무 주식시장 팝업 (실시간 12시간 인터랙티브 차트 + 종목별 미니 그래프!) */
    static void showStockMarket(Activity activity, LedgerUi ui, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(12));
        final int[] selectedIdx = {0};

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            LocalDate today = LocalDate.now();
            LocalTime nowT = LocalTime.now();
            int hr = nowT.getHour();
            int remMin = DopamineEngine.minutesUntilNextMarketRefresh(nowT);

            LinearLayout hdr = ui.row();
            LinearLayout hdrCopy = ui.column();
            hdrCopy.addView(ui.pixelLabel(String.format(Locale.KOREA, "● %d 코인 · %02d시 장",
                    prof.coinBalance(), hr), 12f, BRAND));
            ui.add(hdrCopy, ui.text("다음 시세 갱신 " + remMin + "분 후 · 10분마다 변동", 10.5f, MUTED, false), 2);
            ui.weight(hdr, hdrCopy, 0);
            TextView refBtn = ui.pixelLabel("🔄 갱신", 10, BRAND_DARK);
            refBtn.setPadding(ui.dp(9), ui.dp(6), ui.dp(9), ui.dp(7));
            refBtn.setBackground(ui.bevelRipple(GOLD, 6, LedgerUi.PIXEL_OUTLINE, 0xffb36c1e));
            refBtn.setOnClickListener(v -> {
                SsmHaptics.tick(v);
                rebuild[0].run();
            });
            hdr.addView(refBtn);
            root.addView(hdr);

            List<DopamineEngine.StockQuote> quotes = DopamineEngine.loadMarketQuotes(activity, today, nowT);

            // 0. 내 주식 총 평가손익 & 총 수익률(+/-) 요약 바!
            int totalCost = 0;
            int totalEval = 0;
            for (DopamineEngine.StockQuote sq : quotes) {
                if (sq.ownedQty() > 0) {
                    totalCost += sq.ownedQty() * Math.max(1, sq.avgBuyPrice());
                    totalEval += sq.ownedQty() * sq.currentPrice();
                }
            }
            LinearLayout pnlBar = ui.row();
            pnlBar.setPadding(ui.dp(10), ui.dp(7), ui.dp(10), ui.dp(7));
            if (totalCost > 0) {
                int totalPnl = totalEval - totalCost;
                double totalPct = (totalPnl * 100.0) / totalCost;
                boolean up = totalPnl >= 0;
                int pnlColor = totalPnl > 0 ? 0xffd93848 : (totalPnl < 0 ? 0xff2574c4 : BRAND_DARK);
                int barBg = totalPnl > 0 ? 0xffffeff0 : (totalPnl < 0 ? 0xffeef5ff : SOFT);
                int barBorder = totalPnl > 0 ? 0xfff0b4ba : (totalPnl < 0 ? 0xffb4cef0 : LINE);
                pnlBar.setBackground(ui.shape(barBg, 9, barBorder));
                String sign = up ? "+" : "";
                String pnlTxt = String.format(Locale.KOREA, "내 총 수익률 %s%.1f%% (%s%d●)",
                        sign, totalPct, sign, totalPnl);
                ui.weight(pnlBar, ui.text(pnlTxt, 11.5f, pnlColor, true), 0);
                pnlBar.addView(ui.text("총 평가 " + totalEval + "●", 10.5f, MUTED, true));
            } else {
                pnlBar.setBackground(ui.shape(SOFT, 9, LINE));
                ui.weight(pnlBar, ui.text("보유 종목 없음 · 매수하면 내 수익률(+/-)이 실시간 표시돼요", 10.5f, MUTED, false), 0);
            }
            ui.add(root, pnlBar, 7);

            int sel = Math.max(0, Math.min(quotes.size() - 1, selectedIdx[0]));
            DopamineEngine.StockQuote heroQ = quotes.get(sel);

            // 1. 대형 12시간 실시간 캔버스 시세 그래프!
            StockChartView heroChart = new StockChartView(activity, false);
            List<Integer> heroHist = DopamineEngine.recentMarketPrices(heroQ.def(), sel, today, nowT, 73);
            String heroTitle = String.format(Locale.KOREA, "%s %s  %d● (%s%d%%)",
                    heroQ.def().emoji(), heroQ.def().name(), heroQ.currentPrice(),
                    heroQ.pctChange() >= 0 ? "+" : "", heroQ.pctChange());
            heroChart.setMarketData(heroHist, heroQ.def().basePrice(),
                    heroQ.ownedQty() > 0 ? heroQ.avgBuyPrice() : 0, nowT.getHour()*60+nowT.getMinute()/10*10, heroTitle);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(146));
            hlp.topMargin = ui.dp(8);
            root.addView(heroChart, hlp);

            // 속보 뉴스 티커
            TextView news = ui.text(DopamineEngine.hourlyMarketHeadline(today, hr), 10.5f, BRAND_DARK, true);
            news.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
            news.setBackground(ui.shape(LIME_SOFT, 8, LIME_LINE));
            ui.add(root, news, 7);

            // 2. 종목 카드 (탭하면 상단 메인 차트 전환 + 각 카드에 8시간 미니 그래프 내장!)
            for (int qi = 0; qi < quotes.size(); qi++) {
                final int idx = qi;
                DopamineEngine.StockQuote q = quotes.get(qi);
                boolean isSelected = idx == sel;
                LinearLayout card = ui.bentoCard(isSelected ? 0xfffff8e6 : SOFT, isSelected ? GOLD : LINE, 10);
                card.setOnClickListener(v -> {
                    SsmHaptics.tick(v);
                    selectedIdx[0] = idx;
                    rebuild[0].run();
                });

                LinearLayout top = ui.row();
                LinearLayout nameCol = ui.column();
                nameCol.addView(ui.text(q.def().emoji() + " " + q.def().name() + "  " + q.currentPrice() + "●",
                        13f, INK, true));
                String pctStr = (q.pctChange() >= 0 ? "+" : "") + q.pctChange() + "% · " + q.tag();
                nameCol.addView(ui.text(pctStr, 10.5f, q.pctChange() >= 0 ? 0xffd93848 : 0xff2574c4, true));
                ui.weight(top, nameCol, 0);

                // 종목별 미니 실시간 스파크라인 그래프!
                StockChartView spark = new StockChartView(activity, true);
                spark.setMarketData(DopamineEngine.recentMarketPrices(q.def(), idx, today, nowT, 24),
                        q.def().basePrice(), q.ownedQty() > 0 ? q.avgBuyPrice() : 0, nowT.getHour()*60+nowT.getMinute()/10*10, "");
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ui.dp(92), ui.dp(38));
                slp.leftMargin = ui.dp(8);
                top.addView(spark, slp);
                card.addView(top);

                if (q.ownedQty() > 0) {
                    int avg = Math.max(1, q.avgBuyPrice());
                    int pnl = (q.currentPrice() - avg) * q.ownedQty();
                    double myPct = ((q.currentPrice() - avg) * 100.0) / avg;
                    String sign = pnl >= 0 ? "+" : "";
                    int myColor = pnl > 0 ? 0xffd93848 : (pnl < 0 ? 0xff2574c4 : MUTED);
                    String holdStr = String.format(Locale.KOREA,
                            "보유 %d주 · 평단 %d● · 평가 %d●",
                            q.ownedQty(), avg, q.ownedQty() * q.currentPrice());
                    String myRetStr = String.format(Locale.KOREA,
                            "내 수익률 %s%.1f%% (%s%d●)", sign, myPct, sign, pnl);
                    ui.add(card, ui.text(holdStr, 10.5f, MUTED, false), 4);
                    ui.add(card, ui.text(myRetStr, 11.5f, myColor, true), 2);
                } else {
                    String holdStr = "기준가 " + q.def().basePrice() + "● · 눌러서 상단 차트 크게 보기";
                    ui.add(card, ui.text(holdStr, 10.5f, MUTED, false), 4);
                }

                LinearLayout btns = ui.row();
                boolean canBuy1 = prof.coinBalance() >= q.currentPrice();
                Button buy1 = ui.button("1개 매수", canBuy1, v -> {
                    SsmHaptics.tick(v);
                    selectedIdx[0] = idx;
                    if (DopamineEngine.buyStock(activity, q, 1)) {
                        Toast.makeText(activity, q.def().name() + " 1개 매수 완료!", Toast.LENGTH_SHORT).show();
                        rebuild[0].run();
                        if (onChanged != null) onChanged.run();
                    } else {
                        Toast.makeText(activity, "코인이 부족해요", Toast.LENGTH_SHORT).show();
                    }
                });
                if (canBuy1) {
                    buy1.setBackground(ui.bevelRipple(LIME, 6, LedgerUi.PIXEL_OUTLINE, 0xffb36c1e));
                    buy1.setTextColor(BRAND_DARK);
                }
                buy1.setTextSize(10.5f);
                buy1.setMinHeight(ui.dp(32));
                buy1.setMinimumHeight(ui.dp(32));
                ui.weight(btns, buy1, 0);

                boolean canBuy5 = prof.coinBalance() >= q.currentPrice() * 5;
                Button buy5 = ui.button("5개 매수", canBuy5, v -> {
                    SsmHaptics.tick(v);
                    selectedIdx[0] = idx;
                    if (DopamineEngine.buyStock(activity, q, 5)) {
                        Toast.makeText(activity, q.def().name() + " 5개 대량 매수!", Toast.LENGTH_SHORT).show();
                        rebuild[0].run();
                        if (onChanged != null) onChanged.run();
                    } else {
                        Toast.makeText(activity, "5개 매수 코인이 부족해요", Toast.LENGTH_SHORT).show();
                    }
                });
                buy5.setTextSize(10.5f);
                buy5.setMinHeight(ui.dp(32));
                buy5.setMinimumHeight(ui.dp(32));
                ui.weight(btns, buy5, 5);

                Button sellAll = ui.button(q.ownedQty() > 0 ? "전량 매도" : "매도", false, v -> {
                    if (q.ownedQty() <= 0) return;
                    SsmHaptics.confirm(v);
                    selectedIdx[0] = idx;
                    int avg = Math.max(1, q.avgBuyPrice());
                    int realizedPnl = (q.currentPrice() - avg) * q.ownedQty();
                    int rev = DopamineEngine.sellStock(activity, q, q.ownedQty());
                    AdventureDex.playSfx(activity, "treasure");
                    String pnlNote = realizedPnl >= 0 ? (" (+" + realizedPnl + "● 수익!)") : (" (" + realizedPnl + "● 손실)");
                    Toast.makeText(activity, q.def().name() + " 전량 매도! +" + rev + "●" + pnlNote, Toast.LENGTH_SHORT).show();
                    rebuild[0].run();
                    if (onChanged != null) onChanged.run();
                });
                sellAll.setEnabled(q.ownedQty() > 0);
                sellAll.setTextSize(10.5f);
                sellAll.setMinHeight(ui.dp(32));
                sellAll.setMinimumHeight(ui.dp(32));
                ui.weight(btns, sellAll, 5);
                ui.add(card, btns, 6);
                ui.add(root, card, 7);
            }
        };
        rebuild[0].run();

        var dialog = PixelDialogStyler.builder(activity)
                .setTitle("📈 알뜰 주식시장")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
        android.os.Handler marketTimer=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable pulse=new Runnable(){public void run(){if(!dialog.isShowing()||activity.isFinishing())return;rebuild[0].run();marketTimer.postDelayed(this,DopamineEngine.millisUntilNextMarketRefresh(java.time.LocalTime.now()));}};
        marketTimer.postDelayed(pulse,DopamineEngine.millisUntilNextMarketRefresh(java.time.LocalTime.now()));
        dialog.setOnDismissListener(d->marketTimer.removeCallbacks(pulse));
    }

    /** ⑦ 캠프파이어 보글보글 요리 도감(20종) & 1시간 버프 팝업 */
    static void showCooking(Activity activity, LedgerUi ui, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));
        final String[] picked = {null, null};

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            long now = System.currentTimeMillis();
            DopamineEngine.ActiveCookBuff buff = DopamineEngine.activeCookBuff(activity, now);
            Set<String> dex = DopamineEngine.discoveredRecipes(activity);
            if (buff.isActive(now)) {
                TextView activeLine = ui.text(String.format(Locale.KOREA, "🔥 버프 활성: %s (%s · %d분 남음)",
                        buff.recipeName(), buff.buffDesc(), buff.remainMinutes(now)), 12, BRAND_DARK, true);
                activeLine.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
                activeLine.setBackground(ui.shape(GOLD, 12, 0));
                root.addView(activeLine);
            }
            ui.add(root, ui.text(String.format(Locale.KOREA, "요리 도감 %d / %d종 · 재료 2개를 골라 모닥불 냄비에 넣으세요!",
                    dex.size(), DopamineEngine.RECIPES.size()), 12, MUTED, true), 6);

            LinearLayout grid = null;
            for (int i = 0; i < DopamineEngine.INGREDIENTS.size(); i++) {
                if (i % 3 == 0) {
                    grid = ui.row();
                    ui.add(root, grid, 6);
                }
                DopamineEngine.IngredientDef ing = DopamineEngine.INGREDIENTS.get(i);
                int cnt = DopamineEngine.ingredientCount(activity, ing.id());
                int selCount = (ing.id().equals(picked[0]) ? 1 : 0) + (ing.id().equals(picked[1]) ? 1 : 0);
                LinearLayout tile = ui.column();
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(8));
                tile.setBackground(ui.ripple(selCount > 0 ? LIME_SOFT : SOFT, 12, selCount > 0 ? BRAND : LINE));
                tile.addView(ui.text(ing.emoji() + " " + ing.name(), 12, cnt > 0 ? INK : MUTED, true));
                tile.addView(ui.text(String.format(Locale.KOREA, "보유 %d%s", cnt, selCount > 0 ? " (선택)" : ""),
                        10, selCount > 0 ? BRAND : MUTED, false));
                tile.setOnClickListener(v -> {
                    if (cnt <= 0) {
                        Toast.makeText(activity, "낚시·원정·보스전에서 재료를 모을 수 있어요!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SsmHaptics.tick(v);
                    if (picked[0] == null) picked[0] = ing.id();
                    else if (picked[1] == null) {
                        if (ing.id().equals(picked[0]) && cnt < 2) {
                            Toast.makeText(activity, "같은 재료 2개를 넣으려면 2개 이상 필요해요", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        picked[1] = ing.id();
                    } else {
                        picked[0] = ing.id();
                        picked[1] = null;
                    }
                    rebuild[0].run();
                });
                ui.weight(grid, tile, i % 3 == 0 ? 0 : 6);
            }

            boolean ready = picked[0] != null && picked[1] != null;
            Button cookBtn = ui.button(ready ? "🍳 보글보글 요리 시작!" : "재료 2개를 선택해 주세요", ready, v -> {
                if (!ready) return;
                SsmHaptics.confirm(v);
                DopamineEngine.RecipeDef dish = DopamineEngine.cookIngredients(activity, picked[0], picked[1]);
                picked[0] = null;
                picked[1] = null;
                if (dish != null) {
                    AdventureDex.playSfx(activity, "treasure");
                    Toast.makeText(activity, "🍳 " + dish.name() + " 완성! " + dish.buffDesc(), Toast.LENGTH_LONG).show();
                    rebuild[0].run();
                    if (onChanged != null) onChanged.run();
                }
            });
            if (ready) {
                cookBtn.setBackground(ui.ripple(LIME, 14, 0));
                cookBtn.setTextColor(BRAND_DARK);
            }
            ui.add(root, cookBtn, 10);

            ui.add(root, ui.text("완성한 요리 도감 (" + dex.size() + "/20)", 12, BRAND_DARK, true), 10);
            StringBuilder sb = new StringBuilder();
            for (DopamineEngine.RecipeDef r : DopamineEngine.RECIPES) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(dex.contains(r.id()) ? ("✓ " + r.name()) : "???");
            }
            ui.add(root, ui.text(sb.toString(), 11, MUTED, false), 4);
        };
        rebuild[0].run();

        PixelDialogStyler.builder(activity)
                .setTitle("🍳 캠프파이어 보글보글 요리")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ⑥ 동물 3마리 비밀 보물섬 원정대 팝업 */
    static void showExpedition(Activity activity, LedgerUi ui, SsmGameEngine.PlayerProfile profile,
                               Set<String> placedCamp, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));
        Set<String> selectedIds = new LinkedHashSet<>();

        // 기본으로 발견한 동물 3마리 자동 체크
        Set<String> disc = AdventureDex.discoveredIds(activity);
        List<AnimalCatalog.Species> foundList = new ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) {
            if (disc.contains(sp.dexId())) {
                foundList.add(sp);
                if (selectedIds.size() < 3) selectedIds.add(sp.id());
            }
        }

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            long now = System.currentTimeMillis();
            DopamineEngine.ActiveExpedition exp = DopamineEngine.loadExpedition(activity);
            if (exp.active()) {
                StringBuilder teamNames = new StringBuilder();
                for (String id : exp.animalIds()) {
                    if (teamNames.length() > 0) teamNames.append(", ");
                    teamNames.append(AnimalCatalog.findById(id).name());
                }
                root.addView(ui.text("🏝️ 원정대 팀: " + teamNames, 14, INK, true));
                ui.add(root, ui.text("팀 시너지 보너스: +" + exp.powerBonusPct() + "%", 12, BRAND, true), 4);
                if (exp.ready(now)) {
                    Button claim = ui.button("🎁 비밀섬 원정 보상 수령 (발라트로 배수 잭팟!)", true, v -> {
                        SsmHaptics.confirm(v);
                        int baseCoins = DopamineEngine.claimExpedition(activity);
                        DopamineEngine.JackpotBreakdown bd = DopamineEngine.computeJackpotBreakdown(
                                activity, Math.max(30, baseCoins), profile, placedCamp, new java.util.Random());
                        int extra = Math.max(0, bd.finalCoins() - baseCoins);
                        if (extra > 0) {
                            SsmGameEngine.grantReward(activity, "exp_jkp:" + System.currentTimeMillis(),
                                    "expedition_jackpot", 15, extra, LocalDate.now().toString());
                        }
                        showBalatroJackpot(activity, ui, "비밀섬 원정 잭팟 정산!", bd, () -> {
                            rebuild[0].run();
                            if (onChanged != null) onChanged.run();
                        });
                    });
                    claim.setBackground(ui.ripple(GOLD, 14, 0));
                    claim.setTextColor(BRAND_DARK);
                    ui.add(root, claim, 12);
                } else {
                    ui.add(root, ui.text(String.format(Locale.KOREA, "⏳ 보물섬 탐험 중... 약 %d분 후 귀환 예정!",
                            exp.remainMinutes(now)), 13, MUTED, true), 8);
                }
                return;
            }

            if (foundList.isEmpty()) {
                root.addView(ui.text("먼저 산행에서 숲속 동물 친구를 1마리 이상 만나보세요!", 13, MUTED, false));
                return;
            }
            root.addView(ui.text("원정대 멤버 선택 (" + selectedIds.size() + "/3) · 대형+비행+친밀도 조합 시 보상 UP!", 12, BRAND, true));
            LinearLayout row = null;
            int limit = Math.min(12, foundList.size());
            for (int i = 0; i < limit; i++) {
                if (i % 3 == 0) {
                    row = ui.row();
                    ui.add(root, row, 6);
                }
                AnimalCatalog.Species sp = foundList.get(i);
                boolean sel = selectedIds.contains(sp.id());
                TextView chip = ui.text((sel ? "✓ " : "") + sp.name(), 11, sel ? SURFACE : INK, sel);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(ui.dp(6), ui.dp(7), ui.dp(6), ui.dp(7));
                chip.setBackground(ui.ripple(sel ? BRAND : SOFT, 10, sel ? 0 : LINE));
                chip.setOnClickListener(v -> {
                    SsmHaptics.tick(v);
                    if (sel) selectedIds.remove(sp.id());
                    else if (selectedIds.size() < 3) selectedIds.add(sp.id());
                    rebuild[0].run();
                });
                ui.weight(row, chip, i % 3 == 0 ? 0 : 6);
            }

            ui.add(root, ui.text("원정 코스 선택", 13, INK, true), 12);
            for (DopamineEngine.ExpeditionTier tier : DopamineEngine.EXPEDITIONS) {
                Button go = ui.button(tier.title() + " · " + tier.lootDesc(), !selectedIds.isEmpty(), v -> {
                    if (selectedIds.isEmpty()) return;
                    SsmHaptics.confirm(v);
                    DopamineEngine.startExpedition(activity, tier.hours(), new ArrayList<>(selectedIds));
                    Toast.makeText(activity, "🏝️ " + tier.title() + " 출발!", Toast.LENGTH_SHORT).show();
                    rebuild[0].run();
                    if (onChanged != null) onChanged.run();
                });
                go.setBackground(ui.ripple(LIME_SOFT, 12, LIME_LINE));
                go.setTextColor(BRAND_DARK);
                go.setTextSize(12);
                ui.add(root, go, 6);
            }
        };
        rebuild[0].run();

        PixelDialogStyler.builder(activity)
                .setTitle("🏝️ 동물 3마리 비밀 보물섬 원정대")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ⑩ 히든 업적(???) & 황금 트로피 진열장 15종 팝업 */
    static void showTrophies(Activity activity, LedgerUi ui, SsmGameEngine.PlayerProfile profile,
                             int animalCount, Runnable onChanged) {
        if (activity == null) return;
        DopamineEngine.evaluateAutoTrophies(activity, profile, animalCount);
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            Set<String> unlocked = DopamineEngine.unlockedTrophies(activity);
            Set<String> claimed = DopamineEngine.claimedTrophies(activity);
            root.addView(ui.text(String.format(Locale.KOREA, "달성한 히든 트로피 %d / %d개",
                    unlocked.size(), DopamineEngine.TROPHIES.size()), 13, BRAND, true));

            for (DopamineEngine.TrophyDef tr : DopamineEngine.TROPHIES) {
                boolean isOpen = unlocked.contains(tr.id());
                boolean isClaimed = claimed.contains(tr.id());
                LinearLayout row = ui.row();
                row.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
                row.setBackground(ui.shape(isOpen ? LIME_SOFT : SOFT, 12, isOpen ? GOLD : LINE));
                LinearLayout col = ui.column();
                col.addView(ui.text(isOpen ? ("🏆 " + tr.title()) : "🔒 ??? (히든 업적)", 13, isOpen ? BRAND_DARK : MUTED, true));
                ui.add(col, ui.text(isOpen ? tr.unlockedDesc() : ("힌트: " + tr.hiddenHint()), 11, MUTED, false), 2);
                ui.weight(row, col, 0);
                if (isClaimed) {
                    TextView done = ui.pixelLabel("수령 완료", 10, MUTED);
                    done.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
                    done.setBackground(ui.shape(MIST, 99, 0));
                    row.addView(done);
                } else if (isOpen) {
                    Button claim = ui.button("+" + tr.coinReward() + "●", true, v -> {
                        SsmHaptics.confirm(v);
                        int c = DopamineEngine.claimTrophyReward(activity, tr);
                        if (c > 0) {
                            AdventureDex.playSfx(activity, "treasure");
                            Toast.makeText(activity, "🏆 " + tr.title() + " 보상 +" + c + "● 수령!", Toast.LENGTH_SHORT).show();
                            rebuild[0].run();
                            if (onChanged != null) onChanged.run();
                        }
                    });
                    claim.setBackground(ui.ripple(GOLD, 10, 0));
                    claim.setTextColor(BRAND_DARK);
                    claim.setTextSize(11);
                    claim.setMinHeight(ui.dp(34));
                    claim.setMinimumHeight(ui.dp(34));
                    row.addView(claim);
                } else {
                    TextView rw = ui.pixelLabel("+" + tr.coinReward() + "●", 10, MUTED);
                    row.addView(rw);
                }
                ui.add(root, row, 6);
            }
        };
        rebuild[0].run();

        PixelDialogStyler.builder(activity)
                .setTitle("🏆 히든 업적 & 황금 트로피 진열장")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }
}
