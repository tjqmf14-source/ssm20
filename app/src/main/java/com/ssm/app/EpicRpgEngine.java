package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 씀 가계부 7대 엔드게임 픽셀 RPG 컨텐츠 통합 엔진:
 * - ④ 냥이 대장간 도트 무기 8종 & +0~+15 제련 오라 (은빛·황금·신화)
 * - ③ 무한의 심연 탑 100층 로그라이크 등반 & 3택 스킬 카드 빌드
 * - ⑥ 동물 친구 ★6 신화 각성 (황금 왕관 & 신화 오라 + 공/방치 대폭 상승)
 * - ⑦ 보스 러시 60초 타임어택 (×1~×10 콤보 배수 & 최고기록)
 * - ⑤ 실시간 시간대/날씨/무지출 연동 히든 보스 조건 판정
 */
final class EpicRpgEngine {
    private static final String PREFS = "epic_rpg_state";
    static final int MAX_ENHANCE = 15;
    static final int MAX_TOWER_FLOOR = 100;

    // ===== ④ 도트 무기 8종 =====
    record WeaponDef(String id, String name, int priceCoins, float baseAtk, float baseCrit,
                     int slashColor, String grade) {}

    static final List<WeaponDef> WEAPONS = List.of(
            new WeaponDef("wood_club", "참나무 몽둥이", 0, 0.5f, 0.002f, 0xffe8b86b, "일반"),
            new WeaponDef("fish_greatsword", "참치 대검", 450, 1.0f, 0.004f, 0xff66c8ff, "레어"),
            new WeaponDef("bamboo_katana", "대나무 카타나", 900, 1.6f, 0.006f, 0xff7ce084, "레어"),
            new WeaponDef("flame_axe", "화염 전투도끼", 1600, 2.4f, 0.009f, 0xffff6a38, "에픽"),
            new WeaponDef("frost_lance", "빙결 장창", 2400, 3.4f, 0.012f, 0xff8ce8ff, "에픽"),
            new WeaponDef("star_twinblades", "별빛 쌍검", 3400, 4.6f, 0.016f, 0xfff8d85c, "유니크"),
            new WeaponDef("dragon_halberd", "용살자 할버드", 4800, 6.0f, 0.020f, 0xffff4268, "유니크"),
            new WeaponDef("eclipse_scythe", "일식의 대낫", 6800, 8.0f, 0.025f, 0xffb86bff, "신화")
    );

    enum AuraTier {
        NONE("기본", 0x00000000, 1.00f),
        SILVER("은빛 광채 (+5)", 0xffcde8ff, 1.15f),
        GOLD("황금 화염 (+8)", 0xfff8d85c, 1.28f),
        MYTHIC("신화 초월 (+12)", 0xffc478ff, 1.42f);

        final String label;
        final int color;
        final float slashScale;
        AuraTier(String label, int color, float slashScale) {
            this.label = label;
            this.color = color;
            this.slashScale = slashScale;
        }
    }

    // ===== ③ 무한의 심연 탑 로그라이크 스킬 카드 9종 =====
    record TowerSkill(String id, String name, String desc, int color, float dpsMult, float hpMult) {}

    static final List<TowerSkill> TOWER_SKILLS = List.of(
            new TowerSkill("chain_lightning", "연쇄 번개", "모든 공격에 번개 추가타 (+6.0% DPS)", 0xfff8d85c, 1.06f, 1.00f),
            new TowerSkill("shadow_clone", "분신 냥이", "공격 시 그림자 분신 동시 타격 (+7.5% DPS)", 0xff9b78ff, 1.075f, 1.00f),
            new TowerSkill("vamp_claw", "흡혈 발톱", "전투마다 체력 회복 (+6.0% 생존력)", 0xffe04e58, 1.02f, 1.06f),
            new TowerSkill("crit_overdrive", "치명 폭주", "치명타 배수 미세 증폭 (+7.0% DPS)", 0xffff7a38, 1.07f, 1.00f),
            new TowerSkill("giant_slash", "거대 참격", "무기 슬래시 범위·위력 강화 (+8.0% DPS)", 0xff66c8ff, 1.08f, 1.00f),
            new TowerSkill("iron_fur", "강철 털갑주", "받는 피해 경감 (+8.0% 생존력)", 0xff8ea6ba, 1.015f, 1.08f),
            new TowerSkill("fever_surge", "피버 폭풍", "공속·피버 가속 (+5.5% DPS · +3.0% 생존)", 0xfff8b84e, 1.055f, 1.03f),
            new TowerSkill("gold_rush", "황금 약탈", "층 돌파 코인 보상 1.15배 +4.0% DPS", 0xff7ce084, 1.04f, 1.01f),
            new TowerSkill("meteor_paw", "유성 냥펀치", "보스/고층 특효 폭발 (+9.5% DPS)", 0xffff4284, 1.095f, 1.00f)
    );

    // ===== ⑤ 히든 보스 =====
    record HiddenBossDef(String id, String name, String triggerLabel, int rewardCoins, int rewardXp) {}

    private EpicRpgEngine() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // =========================================================================
    // ④ 냥이 대장간: 무기 보유 · 장착 · +0~+15 제련
    // =========================================================================

    static WeaponDef weaponById(String id) {
        if (id != null) {
            for (WeaponDef w : WEAPONS) {
                if (w.id().equals(id)) return w;
            }
        }
        return WEAPONS.get(0);
    }

    static String equippedWeaponId(Context c) {
        return c == null ? "wood_club" : prefs(c).getString("eq_weapon", "wood_club");
    }

    static WeaponDef equippedWeapon(Context c) {
        return weaponById(equippedWeaponId(c));
    }

    static boolean isWeaponOwned(Context c, String weaponId) {
        if ("wood_club".equals(weaponId)) return true;
        return c != null && prefs(c).getBoolean("own_wpn_" + weaponId, false);
    }

    static int weaponEnhanceLevel(Context c, String weaponId) {
        if (c == null || weaponId == null) return 0;
        return Math.max(0, Math.min(MAX_ENHANCE, prefs(c).getInt("enh_wpn_" + weaponId, 0)));
    }

    static int equippedEnhanceLevel(Context c) {
        return weaponEnhanceLevel(c, equippedWeaponId(c));
    }

    static AuraTier auraTierForLevel(int enhanceLv) {
        if (enhanceLv >= 12) return AuraTier.MYTHIC;
        if (enhanceLv >= 8) return AuraTier.GOLD;
        if (enhanceLv >= 5) return AuraTier.SILVER;
        return AuraTier.NONE;
    }

    static int enhanceCostCoins(int currentLv) {
        return Math.round(140 + currentLv * 120 + currentLv * currentLv * 28f);
    }

    static int enhanceSuccessPct(int currentLv) {
        if (currentLv < 5) return 100;
        if (currentLv < 8) return 85;
        if (currentLv < 11) return 68;
        if (currentLv < 13) return 52;
        return 38;
    }

    static float computeWeaponAttack(WeaponDef w, int enhanceLv) {
        if (w == null) return 0f;
        float mult = 1.0f + enhanceLv * 0.03f + (enhanceLv >= 12 ? 0.08f : (enhanceLv >= 8 ? 0.04f : 0f));
        return Math.max(0.1f, Math.round(w.baseAtk() * mult * 10f) / 10f);
    }

    static float computeWeaponCrit(WeaponDef w, int enhanceLv) {
        if (w == null) return 0f;
        return w.baseCrit() + enhanceLv * 0.002f;
    }

    static boolean purchaseOrEquipWeapon(Context c, String weaponId) {
        if (c == null) return false;
        WeaponDef w = weaponById(weaponId);
        if (!isWeaponOwned(c, w.id())) {
            if (w.priceCoins() > 0 && !SsmGameEngine.spendCoins(c, w.priceCoins())) return false;
            prefs(c).edit().putBoolean("own_wpn_" + w.id(), true).apply();
        }
        prefs(c).edit().putString("eq_weapon", w.id()).apply();
        return true;
    }

    record EnhanceResult(boolean success, boolean paid, int newLevel, int cost) {}

    static EnhanceResult enhanceWeapon(Context c, String weaponId, Random rng) {
        if (c == null || !isWeaponOwned(c, weaponId)) return new EnhanceResult(false, false, 0, 0);
        int cur = weaponEnhanceLevel(c, weaponId);
        if (cur >= MAX_ENHANCE) return new EnhanceResult(false, false, cur, 0);
        int cost = enhanceCostCoins(cur);
        if (!SsmGameEngine.spendCoins(c, cost)) return new EnhanceResult(false, false, cur, cost);
        int pct = enhanceSuccessPct(cur);
        boolean ok = (rng == null ? new Random() : rng).nextInt(100) < pct;
        int next = ok ? cur + 1 : cur; // 파괴 없음! 안전 제련
        prefs(c).edit().putInt("enh_wpn_" + weaponId, next).apply();
        return new EnhanceResult(ok, true, next, cost);
    }

    // =========================================================================
    // ③ 무한의 심연 탑 (100층 로그라이크 등반)
    // =========================================================================

    static int towerBestFloor(Context c) {
        return c == null ? 0 : Math.max(0, Math.min(MAX_TOWER_FLOOR, prefs(c).getInt("tower_best", 0)));
    }

    static int towerCurrentFloor(Context c) {
        return c == null ? 1 : Math.max(1, Math.min(MAX_TOWER_FLOOR, prefs(c).getInt("tower_cur", 1)));
    }

    static List<TowerSkill> activeTowerSkills(Context c) {
        List<TowerSkill> out = new ArrayList<>();
        if (c == null) return out;
        String raw = prefs(c).getString("tower_skills", "");
        if (raw.isEmpty()) return out;
        for (String id : raw.split(",")) {
            for (TowerSkill sk : TOWER_SKILLS) {
                if (sk.id().equals(id.trim())) { out.add(sk); break; }
            }
        }
        return out;
    }

    static void addTowerSkill(Context c, String skillId) {
        if (c == null || skillId == null || skillId.isEmpty()) return;
        String raw = prefs(c).getString("tower_skills", "");
        String next = raw.isEmpty() ? skillId : (raw + "," + skillId);
        prefs(c).edit().putString("tower_skills", next).apply();
    }

    static void resetTowerRun(Context c) {
        if (c == null) return;
        prefs(c).edit().putInt("tower_cur", 1).putString("tower_skills", "").apply();
    }

    static int towerFloorRequiredPower(int floor) {
        int f = Math.max(1, Math.min(MAX_TOWER_FLOOR, floor));
        return Math.round(14f * (float) Math.pow(1.135, f - 1) + f * 6f);
    }

    static float computeTowerEffectivePower(float baseDps, int maxHp, List<TowerSkill> skills) {
        float dpsM = 1f;
        float hpM = 1f;
        if (skills != null) {
            for (TowerSkill s : skills) {
                dpsM *= s.dpsMult();
                hpM *= s.hpMult();
            }
        }
        return (baseDps * dpsM) * (0.85f + Math.min(1.5f, (maxHp * hpM) / 260f));
    }

    static List<TowerSkill> rollThreeSkillChoices(Random rng) {
        List<TowerSkill> pool = new ArrayList<>(TOWER_SKILLS);
        Collections.shuffle(pool, rng != null ? rng : new Random());
        return pool.subList(0, Math.min(3, pool.size()));
    }

    record TowerBattleResult(boolean victory, int floorCleared, int coins, int xp) {}

    static TowerBattleResult attemptTowerFloor(Context c, float baseDps, int maxHp) {
        int floor = towerCurrentFloor(c);
        List<TowerSkill> skills = activeTowerSkills(c);
        float playerPow = computeTowerEffectivePower(baseDps, maxHp, skills);
        float reqPow = towerFloorRequiredPower(floor);
        boolean win = playerPow >= reqPow * 0.88f;
        if (!win) return new TowerBattleResult(false, floor, 0, 0);

        boolean hasGoldRush = false;
        for (TowerSkill s : skills) if ("gold_rush".equals(s.id())) hasGoldRush = true;
        int coins = Math.max(2, Math.round((3 + floor * 0.8f) * (hasGoldRush ? 1.15f : 1.0f)));
        int xp = 12 + floor * 3;
        int nextBest = Math.max(towerBestFloor(c), floor);
        int nextFloor = Math.min(MAX_TOWER_FLOOR, floor + 1);
        prefs(c).edit().putInt("tower_best", nextBest).putInt("tower_cur", nextFloor).apply();
        SsmGameEngine.grantReward(c, "tower_f" + floor + ":" + System.currentTimeMillis(),
                "tower_clear", xp, coins, LocalDate.now().toString());
        return new TowerBattleResult(true, floor, coins, xp);
    }

    // =========================================================================
    // ⑥ 동물 친구 ★6 신화 각성 (가챠 조각 80개 · ★5 → ★6 전용)
    // =========================================================================

    static final int AWAKEN_SHARD_COST = 80;
    static final int AWAKEN_COIN_COST = 0;

    static boolean isAnimalAwakened(Context c, String animalId) {
        if (c == null || animalId == null) return false;
        return IdleDefenseEngine.starRank(c, animalId) >= 6 || prefs(c).getBoolean("awk_" + animalId, false);
    }

    static int awakenedCount(Context c) {
        if (c == null) return 0;
        int cnt = 0;
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (isAnimalAwakened(c, sp.id())) cnt++;
        }
        return cnt;
    }

    static boolean awakenAnimal(Context c, String animalId) {
        if (c == null || animalId == null || isAnimalAwakened(c, animalId)) return false;
        if (IdleDefenseEngine.starRank(c, animalId) < 5) return false;
        if (!IdleDefenseEngine.promoteAnimal(c, animalId)) return false;
        prefs(c).edit().putBoolean("awk_" + animalId, true).apply();
        return true;
    }

    // =========================================================================
    // ⑦ 보스 러시 60초 타임어택
    // =========================================================================

    static int bossRushBestKills(Context c) {
        return c == null ? 0 : prefs(c).getInt("rush_best_kills", 0);
    }

    static float bossRushComboMultiplier(int kills) {
        if (kills >= 10) return 2.5f;
        if (kills >= 6) return 1.8f;
        if (kills >= 3) return 1.35f;
        if (kills >= 1) return 1.15f;
        return 1.0f;
    }

    static int recordBossRushResult(Context c, int kills) {
        int base = Math.max(4, kills * 4);
        int reward = Math.round(base * bossRushComboMultiplier(kills));
        if (c != null) {
            if (kills > bossRushBestKills(c)) {
                prefs(c).edit().putInt("rush_best_kills", kills).apply();
            }
            SsmGameEngine.grantReward(c, "boss_rush:" + System.currentTimeMillis(),
                    "boss_rush", kills * 12, reward, LocalDate.now().toString());
        }
        return reward;
    }

    // =========================================================================
    // ⑤ 실시간 날씨·시간대 연동 히든 보스 판정
    // =========================================================================

    static HiddenBossDef activeHiddenBoss(LocalTime now, int noSpendStreakDays) {
        int hr = now != null ? now.getHour() : 12;
        if (hr >= 22 || hr <= 4) {
            return new HiddenBossDef("midnight_delivery", "심야 배달의 군주", "🌙 심야 출현 (22시~04시)", 30, 80);
        }
        if (noSpendStreakDays >= 2) {
            return new HiddenBossDef("ascetic_dragon", "무지출 성자 용", "✨ 무지출 연속 보너스 강림", 35, 90);
        }
        return new HiddenBossDef("storm_tycoon", "폭풍우의 충동군주", "⚡ 돌발 천둥 강림", 25, 70);
    }
}
