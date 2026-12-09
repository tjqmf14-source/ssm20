package com.ssm.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.ssm.app.LedgerUi.*;

final class AdventureMomentsDialogs {
    private AdventureMomentsDialogs() {}

    static void showHub(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable changed) {
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));
        OfflineStoryEngine.Story pending;
        List<OfflineStoryEngine.Story> history;
        try (AdventureMomentsStore store = new AdventureMomentsStore(activity)) {
            pending = store.pending(); history = store.history();
        }
        root.addView(ui.text("앱을 5분 이상 떠나 있는 동안 친구들이 작은 모험을 떠나요. 사건 보물은 방치 창고 수확과 별도로 한 번만 받을 수 있어요.", 13, MUTED, false));
        if (pending != null) ui.add(root, ui.button("집사가 없는 사이에… · 새 사건 보기", true,
                v -> showReplay(activity, ui, dialogs, pending, false, false, changed)), 12);
        ui.add(root, ui.button("체험 리플레이 · 보상 없음", false, v -> {
            long start = 1_800_000_000_000L;
            showReplay(activity, ui, dialogs, OfflineStoryEngine.generate(start, start + 8 * 3_600_000L,
                    480, "치즈냥이", "초록 숲", 0), true, false, changed);
        }), 8);
        ui.add(root, ui.heading("지난 모험 · 최근 20개", 14), 16);
        if (history.isEmpty()) ui.add(root, ui.text("첫 번째 사건이 이곳에 기록될 거예요.", 12, MUTED, false), 6);
        for (var story : history) ui.add(root, ui.button(story.world() + " · " + story.minutes() + "분 모험 · 보상 수령 완료", false,
                v -> showReplay(activity, ui, dialogs, story, false, true, changed)), 6);
        dialogs.builder().setTitle("캠프 사건 기록").setView(scroll(activity, root)).setPositiveButton("닫기", null).show();
    }

    static void showReplay(Activity activity, LedgerUi ui, PrivateDialogs dialogs,
                           OfflineStoryEngine.Story story, boolean demo, boolean collected, Runnable changed) {
        if (story == null || activity.isFinishing() || activity.isDestroyed()) return;
        Handler handler = new Handler(Looper.getMainLooper());
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));
        TextView progress = ui.pixelLabel("", 11, BRAND);
        root.addView(progress);
        StoryReplayView stage = new StoryReplayView(activity, story);
        ui.add(root, stage, 8);
        stage.setLayoutParams(new LinearLayout.LayoutParams(-1, ui.dp(172)));
        TextView title = ui.heading("", 19);
        ui.add(root, title, 12);
        TextView body = ui.text("", 13, INK, false);
        body.setMinLines(3);
        ui.add(root, body, 8);
        if (demo) ui.add(root, ui.text("체험 영상입니다. 코인·경험치·유물은 지급되지 않아요.", 11, MUTED, false), 8);
        if (collected) ui.add(root, ui.text("이미 보상을 받은 모험입니다.", 11, MUTED, false), 8);
        AlertDialog dialog = dialogs.builder().setTitle("집사가 없는 사이에…")
                .setView(scroll(activity, root)).setPositiveButton("다음 장면", null)
                .setNegativeButton("나중에", null).setNeutralButton("끝 장면", null).create();
        int[] index = {0};
        Runnable[] advance = new Runnable[1];
        Runnable render = () -> {
            var scene = story.scenes().get(index[0]);
            progress.setText(String.format(Locale.KOREA, "%s · %d / %d", demo ? "체험" : story.world(), index[0] + 1, story.scenes().size()));
            title.setText(scene.title()); body.setText(scene.body()); stage.setScene(index[0]);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(index[0] == story.scenes().size() - 1
                    ? (demo || collected ? "닫기" : "보물 받기") : "다음 장면");
        };
        advance[0] = () -> {
            if (!dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
            if (index[0] < story.scenes().size() - 1) { index[0]++; render.run(); handler.postDelayed(advance[0], 1600); }
        };
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { handler.removeCallbacksAndMessages(null); }
        });
        dialog.show(); render.run();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            handler.removeCallbacksAndMessages(null); index[0] = story.scenes().size() - 1; render.run();
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            handler.removeCallbacksAndMessages(null);
            if (index[0] < story.scenes().size() - 1) { index[0]++; render.run(); return; }
            if (!demo && !collected) {
                try (AdventureMomentsStore store = new AdventureMomentsStore(activity)) {
                    if (store.collect(story.id())) {
                        Toast.makeText(activity, "보물 수령! +" + story.coins() + "● · +" + story.xp() + " XP"
                                + (story.relicId().isEmpty() ? "" : " · 새 유물 해금!"), Toast.LENGTH_LONG).show();
                    }
                }
                changed.run();
            }
            dialog.dismiss();
        });
        boolean minimal = activity.getSharedPreferences("visual_preferences", Activity.MODE_PRIVATE).getBoolean("game_minimal", false);
        if (!minimal && android.animation.ValueAnimator.areAnimatorsEnabled()) handler.postDelayed(advance[0], 1600);
    }

    static void showCircuit(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable changed) {
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(14));
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            List<String> slots = RelicCircuitState.slots(activity);
            RelicCircuitEngine.ResonanceSummary res = RelicCircuitState.evaluate(activity);

            // 1. 상단 비주얼 픽셀 회로도 + 실시간 공명 판정 & 합산 RPG 패시브 패널
            LinearLayout hero = ui.gamePanel(BRAND_DARK, GOLD, 0xff120a07, 8, 12);
            hero.addView(ui.pixelLabel(res.title(), 11.5f, res.linkedSteps() >= 2 ? GOLD : 0xffffa67a));
            ui.add(hero, ui.pixelLabel(RelicCircuitEngine.formatSlotFlow(slots), 10, SURFACE), 5);
            ui.add(hero, ui.text(res.hint(), 10.5f, HERO_MUTED, false), 3);
            ui.add(hero, ui.pixelLabel(String.format(Locale.KOREA,
                    "보유 ● %d · 장착 패시브: 공+%.1f · 방+%.1f · HP+%.1f · 치+%.1f%%",
                    prof.coinBalance(), res.totalAtk(), res.totalDef(), res.totalHp(),
                    res.totalCrit() * 100f), 9.5f, LIME_SOFT), 6);

            // 원탭 추천 빌드 프리셋 버튼 2종
            LinearLayout preRow = ui.row();
            TextView pre1 = ui.pixelLabel("⚡ 번개 분신 빌드", 9.5f, BRAND_DARK);
            pre1.setGravity(Gravity.CENTER);
            pre1.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(8));
            pre1.setBackground(ui.bevelRipple(GOLD, 6, PIXEL_OUTLINE, 0xffb36c1e));
            pre1.setOnClickListener(v -> {
                SsmHaptics.confirm(v);
                RelicCircuitState.applyRecommendedPreset(activity, 0);
                rebuild[0].run(); changed.run();
            });
            ui.weight(preRow, pre1, 0);

            TextView pre2 = ui.pixelLabel("🔥 원소 생존/극딜", 9.5f, SURFACE);
            pre2.setGravity(Gravity.CENTER);
            pre2.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(8));
            pre2.setBackground(ui.bevelRipple(BRAND, 6, PIXEL_OUTLINE, 0xff8a300d));
            pre2.setOnClickListener(v -> {
                SsmHaptics.confirm(v);
                RelicCircuitState.applyRecommendedPreset(activity, 1);
                rebuild[0].run(); changed.run();
            });
            ui.weight(preRow, pre2, 6);
            ui.add(hero, preRow, 8);
            root.addView(hero);

            // 2. 3개 슬롯 장착 & 즉시 강화 카드 (1: 기동 / 2: 증폭 / 3: 피니시)
            String[] slotRoles = {"1번 슬롯 · 기동(트리거)", "2번 슬롯 · 증폭(코어)", "3번 슬롯 · 피니시(폭발)"};
            for (int i = 0; i < 3; i++) {
                final int slot = i;
                RelicCircuitEngine.Relic equipped = RelicCircuitEngine.find(slots.get(i));
                LinearLayout card = ui.card(11);
                LinearLayout head = ui.row();
                if (equipped != null) {
                    head.addView(ui.relicIcon(equipped.id()), new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
                }
                LinearLayout titleCol = ui.column();
                titleCol.addView(ui.pixelLabel(slotRoles[i], 9.5f, BRAND));
                if (equipped == null) {
                    titleCol.addView(ui.heading("빈 슬롯 (유물을 장착하세요)", 13.5f));
                } else {
                    int lv = RelicCircuitState.level(activity, equipped.id());
                    titleCol.addView(ui.text(String.format(Locale.KOREA, "[%s] %s Lv.%d",
                            equipped.tier().label, equipped.name(), lv), 13.5f, INK, true));
                    ui.add(titleCol, ui.pixelLabel("패시브: " + equipped.passiveLabel(lv), 9.5f, equipped.tier().color), 2);
                }
                ui.weight(head, titleCol, equipped != null ? 8 : 0);
                card.addView(head);
                if (equipped != null) {
                    ui.add(card, ui.text("발동: " + equipped.description(), 11, MUTED, false), 5);
                }

                LinearLayout btnRow = ui.row();
                if (equipped != null) {
                    int lv = RelicCircuitState.level(activity, equipped.id());
                    int upCost = RelicCircuitEngine.upgradeCost(equipped, lv);
                    boolean maxLv = lv >= RelicCircuitEngine.MAX_RELIC_LEVEL;
                    Button upBtn = ui.button(maxLv ? "MAX" : ("⬆️ 강화 ●" + upCost), !maxLv && prof.coinBalance() >= upCost, v -> {
                        if (maxLv) return;
                        if (!RelicCircuitState.upgradeRelic(activity, equipped.id())) {
                            Toast.makeText(activity, "강화 코인(●" + upCost + ")이 부족해요!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        SsmHaptics.confirm(v);
                        AdventureDex.playSfx(activity, "treasure");
                        Toast.makeText(activity, equipped.name() + " Lv." + (lv + 1) + " 강화 성공!", Toast.LENGTH_SHORT).show();
                        rebuild[0].run(); changed.run();
                    });
                    upBtn.setTextSize(11);
                    upBtn.setMinHeight(ui.dp(36));
                    upBtn.setMinimumHeight(ui.dp(36));
                    ui.weight(btnRow, upBtn, 0);
                }

                Button pickBtn = ui.button(equipped == null ? "+ 유물 장착" : "교체", equipped == null, v -> {
                    List<String> ids = new ArrayList<>();
                    List<String> labels = new ArrayList<>();
                    ids.add(""); labels.add("슬롯 비우기");
                    for (RelicCircuitEngine.Relic relic : RelicCircuitEngine.CATALOG) {
                        if (RelicCircuitState.isUnlocked(activity, relic.id())) {
                            int lv = RelicCircuitState.level(activity, relic.id());
                            ids.add(relic.id());
                            labels.add(String.format(Locale.KOREA, "[%s/%s] %s Lv.%d · %s",
                                    relic.role().label, relic.tier().label, relic.name(), lv, relic.description()));
                        }
                    }
                    dialogs.builder().setTitle(slotRoles[slot] + " 선택")
                            .setItems(labels.toArray(new String[0]), (d, which) -> {
                                RelicCircuitState.equip(activity, slot, ids.get(which));
                                SsmHaptics.confirm(v);
                                rebuild[0].run(); changed.run();
                            }).setNegativeButton("취소", null).show();
                });
                pickBtn.setTextSize(11);
                pickBtn.setMinHeight(ui.dp(36));
                pickBtn.setMinimumHeight(ui.dp(36));
                ui.weight(btnRow, pickBtn, equipped != null ? 6 : 0);
                ui.add(card, btnRow, 8);
                ui.add(root, card, 8);
            }

            // 3. 유물 제작소 / 도감 (잠긴 유물도 코인으로 직접 제작하거나 오프라인 사건으로 해금!)
            ui.add(root, ui.heading("⚒️ 유물 도감 & 공방 제작 (9종)", 14), 14);
            for (RelicCircuitEngine.Relic relic : RelicCircuitEngine.CATALOG) {
                boolean unlocked = RelicCircuitState.isUnlocked(activity, relic.id());
                int lv = RelicCircuitState.level(activity, relic.id());
                LinearLayout row = ui.row();
                row.setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7));
                row.setBackground(ui.shape(unlocked ? LIME_SOFT : SOFT, 7, unlocked ? relic.tier().color : LINE));
                row.addView(ui.relicIcon(relic.id()), new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)));
                LinearLayout info = ui.column();
                info.addView(ui.text(String.format(Locale.KOREA, "[%s·%s] %s%s",
                        relic.role().label, relic.tier().label, relic.name(), unlocked ? (" Lv." + lv) : ""),
                        12, unlocked ? INK : MUTED, true));
                ui.add(info, ui.text(relic.description() + "\n패시브: " + relic.passiveLabel(lv), 10, MUTED, false), 2);
                ui.weight(row, info, 8);
                if (unlocked) {
                    row.addView(ui.gameBadge("보유", GOLD, BRAND_DARK, 0));
                } else if (relic.forgeCost() > 0) {
                    boolean canForge = prof.coinBalance() >= relic.forgeCost();
                    TextView forgeBtn = ui.pixelLabel("⚒️ " + relic.forgeCost() + "●", 10, canForge ? BRAND_DARK : MUTED);
                    forgeBtn.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(7));
                    forgeBtn.setBackground(ui.bevelRipple(canForge ? GOLD : MIST, 6, PIXEL_OUTLINE, 0xffbba07c));
                    forgeBtn.setOnClickListener(v -> {
                        if (!RelicCircuitState.forgeUnlock(activity, relic.id())) {
                            Toast.makeText(activity, "제작 코인(●" + relic.forgeCost() + ")이 부족해요! (오프라인 모험에서도 발견 가능)", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        SsmHaptics.confirm(v);
                        AdventureDex.playSfx(activity, "treasure");
                        Toast.makeText(activity, "⚒️ " + relic.name() + " 제작 완료! 슬롯에 장착해 보세요!", Toast.LENGTH_LONG).show();
                        rebuild[0].run(); changed.run();
                    });
                    row.addView(forgeBtn);
                }
                ui.add(root, row, 6);
            }
        };
        rebuild[0].run();
        dialogs.builder().setTitle("⚡ RPG 유물 연쇄 회로 (3슬롯)")
                .setView(scroll(activity, root)).setPositiveButton("전투 복귀", (d, w) -> changed.run()).show();
    }

    private static ScrollView scroll(Activity activity, View view) {
        ScrollView scroll = new ScrollView(activity); scroll.addView(view); return scroll;
    }
}
