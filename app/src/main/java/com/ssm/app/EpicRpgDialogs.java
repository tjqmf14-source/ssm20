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
import java.util.Random;
import java.util.Set;

import static com.ssm.app.LedgerUi.*;

/**
 * 씀 가계부 7대 엔드게임 컨텐츠 전용 인터랙티브 픽셀 RPG 팝업 모음:
 * - ④ 냥이 대장간 도트 무기 8종 & +0~+15 제련 오라
 * - ③ 무한의 심연 탑 100층 로그라이크 등반 & 3택 스킬 카드 드래프트
 * - ⑦ 보스 러시 60초 실시간 타임어택 + 발라트로 연쇄 잭팟 정산
 * - ⑥ 동물 친구 ★6 신화 각성소 (황금 왕관 & 날개 오라)
 */
final class EpicRpgDialogs {
    private EpicRpgDialogs() {}

    private static ScrollView wrapScroll(Activity a, View inner) {
        ScrollView sv = new ScrollView(a);
        sv.addView(inner);
        sv.setVerticalScrollBarEnabled(false);
        return sv;
    }

    /** ④ 냥이 대장간: 8종 도트 무기 구매·장착 & +0~+15 제련 강화! */
    static void showBlacksmith(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14));
        Random rng = new Random();

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            EpicRpgEngine.WeaponDef eq = EpicRpgEngine.equippedWeapon(activity);
            int enhLv = EpicRpgEngine.equippedEnhanceLevel(activity);
            EpicRpgEngine.AuraTier aura = EpicRpgEngine.auraTierForLevel(enhLv);
            float atk = EpicRpgEngine.computeWeaponAttack(eq, enhLv);
            float critPct = EpicRpgEngine.computeWeaponCrit(eq, enhLv) * 100f;

            // 상단 장착 무기 제련 스테이지
            LinearLayout forge = ui.column();
            forge.setGravity(Gravity.CENTER_HORIZONTAL);
            forge.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(14));
            forge.setBackground(ui.softGameSurface(BRAND_DARK, 0xff140c08, 16));

            LinearLayout topPills = ui.row();
            topPills.addView(ui.gamePill("● " + prof.coinBalance(), GOLD, BRAND_DARK));
            topPills.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
            topPills.addView(ui.gamePill(aura.label, aura.color != 0 ? aura.color : 0xff4a3629,
                    aura.color != 0 ? BRAND_DARK : HERO_MUTED));
            forge.addView(topPills);

            PixelSpriteView wpnIcon = new PixelSpriteView(activity, PixelMenuIcons.get(PixelMenuIcons.Id.SWORD));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ui.dp(56), ui.dp(56));
            wlp.topMargin = ui.dp(8);
            forge.addView(wpnIcon, wlp);

            TextView eqName = ui.text(String.format(Locale.KOREA, "%s +%d", eq.name(), enhLv), 16f, GOLD, true);
            ui.add(forge, eqName, 4);
            ui.add(forge, ui.text(String.format(Locale.KOREA, "공격 +%.1f · 치명 +%.1f%% · 슬래시 %.1fx",
                    atk, critPct, aura.slashScale), 12f, HERO_MUTED, false), 2);

            if (enhLv < EpicRpgEngine.MAX_ENHANCE) {
                int cost = EpicRpgEngine.enhanceCostCoins(enhLv);
                int pct = EpicRpgEngine.enhanceSuccessPct(enhLv);
                boolean canPay = prof.coinBalance() >= cost;
                Button enhBtn = ui.button(String.format(Locale.KOREA, "제련 +%d → +%d (●%d · %d%%)",
                        enhLv, enhLv + 1, cost, pct), canPay, v -> {
                    EpicRpgEngine.EnhanceResult res = EpicRpgEngine.enhanceWeapon(activity, eq.id(), rng);
                    if (!res.paid()) {
                        Toast.makeText(activity, "코인이 부족해요 (●" + cost + " 필요)", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SsmHaptics.confirm(v);
                    AdventureDex.playSfx(activity, res.success() ? "treasure" : "jump");
                    Toast.makeText(activity, res.success()
                            ? ("제련 대성공! " + eq.name() + " +" + res.newLevel() + " 달성!")
                            : "제련 실패! (무기는 안전하게 유지됐어요)", Toast.LENGTH_SHORT).show();
                    rebuild[0].run();
                    if (onChanged != null) onChanged.run();
                });
                ui.add(forge, enhBtn, 10);
            } else {
                ui.add(forge, ui.gamePill("★ +15 신화 최고 제련 달성!", GOLD, BRAND_DARK), 8);
            }
            root.addView(forge);

            // 8종 무기 가로 2열 카탈로그
            ui.add(root, ui.sectionRibbon("도트 무기 8종", "오라 진화", LIME_SOFT, BRAND_DARK), 12);
            LinearLayout row = null;
            for (int i = 0; i < EpicRpgEngine.WEAPONS.size(); i++) {
                if (i % 2 == 0) {
                    row = ui.row();
                    ui.add(root, row, 8);
                }
                EpicRpgEngine.WeaponDef w = EpicRpgEngine.WEAPONS.get(i);
                boolean owned = EpicRpgEngine.isWeaponOwned(activity, w.id());
                boolean equipped = w.id().equals(eq.id());
                int wLv = EpicRpgEngine.weaponEnhanceLevel(activity, w.id());
                String badge = equipped ? ("장착 +" + wLv) : (owned ? ("보유 +" + wLv) : ("●" + w.priceCoins()));
                LinearLayout tile = ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.SWORD),
                        46, 46, w.name(), badge,
                        equipped ? BRAND : (owned ? LIME_SOFT : GOLD),
                        equipped ? SURFACE : BRAND_DARK, equipped,
                        v -> {
                            if (EpicRpgEngine.purchaseOrEquipWeapon(activity, w.id())) {
                                SsmHaptics.confirm(v);
                                Toast.makeText(activity, w.name() + " 장착 완료!", Toast.LENGTH_SHORT).show();
                                rebuild[0].run();
                                if (onChanged != null) onChanged.run();
                            } else {
                                Toast.makeText(activity, "코인이 부족해요 (●" + w.priceCoins() + ")", Toast.LENGTH_SHORT).show();
                            }
                        });
                ui.weight(row, tile, i % 2 == 0 ? 0 : 6);
            }
        };
        rebuild[0].run();
        dialogs.builder()
                .setTitle("냥이 대장간 · 무기 제련")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ③ 무한의 심연 탑 100층 로그라이크 등반 & 3택 스킬 카드 드래프트! */
    static void showInfiniteTower(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14));
        Random rng = new Random();
        final List<EpicRpgEngine.TowerSkill>[] pendingDraft = new List[]{null};

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            IdleDefenseEngine.CombatSnapshot snap = IdleDefenseEngine.computeCombatSnapshot(activity, prof.level(), false);
            int curFloor = EpicRpgEngine.towerCurrentFloor(activity);
            int bestFloor = EpicRpgEngine.towerBestFloor(activity);
            List<EpicRpgEngine.TowerSkill> mySkills = EpicRpgEngine.activeTowerSkills(activity);
            int effPow = Math.round(EpicRpgEngine.computeTowerEffectivePower(snap.totalDps(), snap.maxHp(), mySkills));
            int reqPow = EpicRpgEngine.towerFloorRequiredPower(curFloor);

            // 현재 층 보스 스테이지
            LinearLayout stage = ui.column();
            stage.setGravity(Gravity.CENTER_HORIZONTAL);
            stage.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(14));
            stage.setBackground(ui.softGameSurface(BRAND_DARK, 0xff140c08, 16));

            LinearLayout headRow = ui.row();
            headRow.addView(ui.gamePill("현재 " + curFloor + "층", BRAND, SURFACE));
            headRow.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
            headRow.addView(ui.gamePill("최고 " + bestFloor + "/100층", GOLD, BRAND_DARK));
            stage.addView(headRow);

            int bossStageIdx = (curFloor - 1) % 10;
            PixelSpriteView floorEnemy = new PixelSpriteView(activity,
                    (curFloor % 5 == 0) ? MonsterSprites.boss(bossStageIdx, 0) : MonsterSprites.midBoss(bossStageIdx, 0));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ui.dp(74), ui.dp(74));
            flp.topMargin = ui.dp(8);
            stage.addView(floorEnemy, flp);

            ui.add(stage, ui.text(String.format(Locale.KOREA, "내 전투력 %d  vs  %d층 권장 %d",
                    effPow, curFloor, reqPow), 12.5f, effPow >= reqPow * 0.88f ? GOLD : 0xffff8888, true), 6);
            root.addView(stage);

            // 스킬 드래프트 모드 (층 돌파 직후 3장 중 1장 선택!)
            if (pendingDraft[0] != null && !pendingDraft[0].isEmpty()) {
                ui.add(root, ui.sectionRibbon("로그라이크 스킬 3택 1!", "빌드 선택", GOLD, BRAND_DARK), 12);
                for (EpicRpgEngine.TowerSkill sk : pendingDraft[0]) {
                    LinearLayout card = ui.column();
                    card.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
                    card.setBackground(ui.softGameRipple(SURFACE, 0xffd5c4a8, 14));
                    card.addView(ui.text(sk.name(), 14f, BRAND_DARK, true));
                    ui.add(card, ui.text(sk.desc(), 11.5f, MUTED, false), 2);
                    card.setOnClickListener(v -> {
                        SsmHaptics.confirm(v);
                        EpicRpgEngine.addTowerSkill(activity, sk.id());
                        pendingDraft[0] = null;
                        Toast.makeText(activity, "[" + sk.name() + "] 스킬 획득!", Toast.LENGTH_SHORT).show();
                        rebuild[0].run();
                    });
                    ui.add(root, card, 7);
                }
            } else {
                Button fightBtn = ui.button(curFloor + "층 돌파 전투!", true, v -> {
                    EpicRpgEngine.TowerBattleResult res = EpicRpgEngine.attemptTowerFloor(
                            activity, snap.totalDps(), snap.maxHp());
                    if (res.victory()) {
                        SsmHaptics.confirm(v);
                        AdventureDex.playSfx(activity, "treasure");
                        Toast.makeText(activity, String.format(Locale.KOREA,
                                "%d층 돌파! +%d● · +%d XP!", res.floorCleared(), res.coins(), res.xp()), Toast.LENGTH_SHORT).show();
                        pendingDraft[0] = EpicRpgEngine.rollThreeSkillChoices(rng);
                        rebuild[0].run();
                        if (onChanged != null) onChanged.run();
                    } else {
                        SsmHaptics.tick(v);
                        Toast.makeText(activity, "전투력이 부족해요! 대장간 무기 제련·스탯 강화 후 재도전하세요.", Toast.LENGTH_LONG).show();
                    }
                });
                ui.add(root, fightBtn, 12);

                if (curFloor > 1 || !mySkills.isEmpty()) {
                    Button resetBtn = ui.button("1층부터 새 빌드 리셋", false, v -> {
                        EpicRpgEngine.resetTowerRun(activity);
                        pendingDraft[0] = null;
                        rebuild[0].run();
                    });
                    ui.add(root, resetBtn, 6);
                }
            }

            if (!mySkills.isEmpty()) {
                StringBuilder sb = new StringBuilder("보유 빌드 (" + mySkills.size() + "): ");
                for (int i = 0; i < mySkills.size(); i++) {
                    if (i > 0) sb.append(" · ");
                    sb.append(mySkills.get(i).name());
                }
                ui.add(root, ui.text(sb.toString(), 11.5f, BRAND, true), 10);
            }
        };
        rebuild[0].run();
        dialogs.builder()
                .setTitle("무한의 심연 탑 (100층)")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ⑦ 보스 러시 60초 실시간 타임어택 팝업 (연타 + 자동 DPS + ×10 콤보 + 발라트로 잭팟 정산!) */
    static void showBossRush(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable onChanged) {
        if (activity == null) return;
        SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
        IdleDefenseEngine.CombatSnapshot snap = IdleDefenseEngine.computeCombatSnapshot(activity, prof.level(), false);
        Set<String> placedCamp = WorldAdventureEngine.placedCampItems(activity, prof.ownedItems());

        LinearLayout root = ui.column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14));

        TextView timerTv = ui.text("남은 시간 60.0초 · 최고 " + EpicRpgEngine.bossRushBestKills(activity) + "처치",
                14f, BRAND_DARK, true);
        root.addView(timerTv);

        TextView comboTv = ui.gamePill("0처치 · 배수 ×1.0", GOLD, BRAND_DARK);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.topMargin = ui.dp(6);
        root.addView(comboTv, clp);

        PixelSpriteView bossView = new PixelSpriteView(activity, MonsterSprites.boss(0, 0));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ui.dp(96), ui.dp(96));
        blp.topMargin = ui.dp(8);
        root.addView(bossView, blp);

        TextView bossNameTv = ui.text(IdleDefenseEngine.stageBossFor(0).name(), 14.5f, BRAND, true);
        ui.add(root, bossNameTv, 4);

        TextView hpTv = ui.text("HP 100 / 100", 12.5f, DANGER, true);
        hpTv.setGravity(Gravity.CENTER);
        ui.add(root, hpTv, 3);

        final int[] kills = {0};
        final float[] timeLeft = {60.0f};
        final boolean[] running = {false};
        final int[] curMaxHp = {Math.max(40, Math.round(snap.totalDps() * 3.5f))};
        final int[] curHp = {curMaxHp[0]};
        Handler handler = new Handler(Looper.getMainLooper());
        AlertDialog[] dlgRef = new AlertDialog[1];

        Button hitBtn = ui.button("보스 러시 시작! (연타 폭딜)", true, null);
        ui.add(root, hitBtn, 12);

        Runnable syncUi = () -> {
            int bIdx = kills[0] % 10;
            bossView.setBitmap(MonsterSprites.boss(bIdx, kills[0] & 3));
            bossNameTv.setText(IdleDefenseEngine.stageBossFor(bIdx).name());
            hpTv.setText("HP " + Math.max(0, curHp[0]) + " / " + curMaxHp[0]);
            timerTv.setText(String.format(Locale.KOREA, "남은 시간 %.1f초", Math.max(0f, timeLeft[0])));
            comboTv.setText(String.format(Locale.KOREA, "%d처치 · 배수 ×%.1f",
                    kills[0], EpicRpgEngine.bossRushComboMultiplier(kills[0])));
        };

        Runnable[] ticker = new Runnable[1];
        Runnable dealHit = () -> {
            int dmg = Math.max(8, Math.round(snap.catAttack() * 1.45f));
            curHp[0] -= dmg;
            if (curHp[0] <= 0) {
                kills[0]++;
                AdventureDex.playSfx(activity, "treasure");
                curMaxHp[0] = Math.round(curMaxHp[0] * 1.24f + 25);
                curHp[0] = curMaxHp[0];
            }
            syncUi.run();
        };

        ticker[0] = () -> {
            if (!running[0] || activity.isDestroyed() || (dlgRef[0] != null && !dlgRef[0].isShowing())) return;
            timeLeft[0] -= 0.1f;
            // 자동 DPS 틱 반영
            curHp[0] -= Math.max(1, Math.round(snap.totalDps() * 0.12f));
            if (curHp[0] <= 0) {
                kills[0]++;
                curMaxHp[0] = Math.round(curMaxHp[0] * 1.24f + 25);
                curHp[0] = curMaxHp[0];
            }
            syncUi.run();
            if (timeLeft[0] <= 0f) {
                running[0] = false;
                int finalReward = EpicRpgEngine.recordBossRushResult(activity, kills[0]);
                if (dlgRef[0] != null) dlgRef[0].dismiss();
                DopamineEngine.JackpotBreakdown bd = DopamineEngine.computeJackpotBreakdown(
                        activity, Math.max(10, finalReward / 2), prof, placedCamp, new Random());
                DopamineDialogs.showBalatroJackpot(activity, ui,
                        "보스 러시 " + kills[0] + "처치 정산!", bd, onChanged);
                return;
            }
            handler.postDelayed(ticker[0], 100L);
        };

        hitBtn.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            if (!running[0]) {
                running[0] = true;
                hitBtn.setText("폭딜 연타!! (탭!)");
                handler.postDelayed(ticker[0], 100L);
            }
            dealHit.run();
        });

        AlertDialog dlg = dialogs.builder()
                .setTitle("보스 러시 60초 타임어택")
                .setView(root)
                .setNegativeButton("중단", (d, w) -> running[0] = false)
                .create();
        dlgRef[0] = dlg;
        dlg.setOnDismissListener(d -> running[0] = false);
        dlg.show();
    }

    /** ⑥ 동물 친구 ★6 신화 각성소 (황금 왕관 & 날개 오라 + 전투력 대폭 강화!) */
    static void showAwakening(Activity activity, LedgerUi ui, PrivateDialogs dialogs, Runnable onChanged) {
        if (activity == null) return;
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(14));

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(activity);
            Set<String> disc = AdventureDex.discoveredIds(activity);
            List<AnimalCatalog.Species> found = new ArrayList<>();
            for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
                if (disc.contains(sp.dexId())) found.add(sp);
            }

            LinearLayout top = ui.row();
            ui.weight(top, ui.text("★6 신화 각성 · 4.0배 능력치 · ★5 + 가챠 조각 80개!", 12.5f, BRAND_DARK, true), 0);
            top.addView(ui.gamePill("조각 전용", GOLD, BRAND_DARK));
            root.addView(top);

            if (found.isEmpty()) {
                ui.add(root, ui.text("먼저 가챠 뽑기에서 동물 친구와 조각을 모아 보세요!", 13f, MUTED, false), 14);
                return;
            }

            LinearLayout row = null;
            for (int i = 0; i < found.size(); i++) {
                if (i % 3 == 0) {
                    row = ui.row();
                    ui.add(root, row, 10);
                }
                AnimalCatalog.Species sp = found.get(i);
                int curStar = IdleDefenseEngine.starRank(activity, sp.id());
                int curShards = IdleDefenseEngine.shards(activity, sp.id());
                int needShards = IdleDefenseEngine.shardsNeededForNextStar(curStar);
                boolean awakened = EpicRpgEngine.isAnimalAwakened(activity, sp.id()) || curStar >= 6;
                boolean shiny = AddictiveGameEngine.isShinyFound(activity, sp.id());
                boolean canPromote = !awakened && needShards > 0 && curShards >= needShards;
                String badge = awakened
                        ? "★6 각성 (4.0x)"
                        : ("★" + curStar + " " + curShards + "/" + needShards);
                LinearLayout tile = ui.floatingSpriteAction(AnimalCatalog.sprite(sp, 0, shiny), 58, 52,
                        sp.name(), badge,
                        awakened ? GOLD : (canPromote ? BRAND : SOFT),
                        awakened ? BRAND_DARK : (canPromote ? SURFACE : BRAND_DARK),
                        awakened,
                        v -> {
                            if (awakened) {
                                Toast.makeText(activity, sp.name() + "은(는) 이미 ★6 신화 각성(4.0배) 상태예요!", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            if (IdleDefenseEngine.promoteAnimal(activity, sp.id())) {
                                int nextStar = IdleDefenseEngine.starRank(activity, sp.id());
                                if (nextStar >= 6) {
                                    activity.getSharedPreferences("ssm_epic_rpg_v1", Activity.MODE_PRIVATE)
                                            .edit().putBoolean("awk_" + sp.id(), true).apply();
                                }
                                SsmHaptics.confirm(v);
                                AdventureDex.playSfx(activity, "treasure");
                                Toast.makeText(activity, String.format(Locale.KOREA,
                                        "★%d %s 성급 강화 성공! (배율 %.2fx)",
                                        nextStar, sp.name(), IdleDefenseEngine.starMultiplier(nextStar)),
                                        Toast.LENGTH_LONG).show();
                                rebuild[0].run();
                                if (onChanged != null) onChanged.run();
                            } else {
                                Toast.makeText(activity,
                                        "가챠 조각이 부족해요! (★" + curStar + "→★" + (curStar + 1)
                                                + ": " + curShards + "/" + needShards + "조각)",
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                ui.weight(row, tile, i % 3 == 0 ? 0 : 4);
                if (i % 3 == 2 || i == found.size() - 1) {
                    int rem = (3 - ((i + 1) % 3)) % 3;
                    for (int r = 0; r < rem; r++) ui.weight(row, new View(activity), 4);
                }
            }
        };
        rebuild[0].run();
        dialogs.builder()
                .setTitle("동물 ★6 신화 각성소")
                .setView(wrapScroll(activity, root))
                .setNegativeButton("닫기", null)
                .show();
    }
}
