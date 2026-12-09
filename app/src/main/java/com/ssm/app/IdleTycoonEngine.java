package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 지출냥이 도파민 방치형 타이쿤 엔진:
 * - 오프라인/실시간 자동 생산 (최대 8시간 → 보물 창고 업그레이드 시 24시간 + 현무 동행 시 +4시간)
 * - 5종 캠프 자동 생산 시설 (Lv.1~50 업그레이드 + 발견한 104종 동물 일꾼 배치 & 희귀도·반짝이·친밀도 배수!)
 * - 실제 예산 절약률 연동 배수 (무지출 2.0x · 절약 1.5x · 안정 1.2x · 휴식 0.9x)
 * - 3종 방치 자동화 업그레이드 (창고 용량 · 오프라인 자동 부화 온열등 · 황금 자석 배낭)
 * - 수확 시 22% 확률 대풍년 크리티컬(×1.5배) + 알 부화/메가 피버 동시 적립!
 */
final class IdleTycoonEngine {
    private static final String PREFS = "idle_tycoon_state";
    private static final String KEY_LAST_HARVEST = "last_harvest_ms";
    private static final String KEY_TOTAL_HARVESTED = "total_harvested_coins";
    private static final String KEY_HARVEST_COUNT = "harvest_count";
    private static final String KEY_STORAGE_LV = "auto_storage_lv";
    private static final String KEY_EGG_WARMER_LV = "auto_egg_lv";
    private static final String KEY_MAGNET_LV = "auto_magnet_lv";

    record FacilityDef(String id, String emoji, String name, String desc,
                       int unlockCost, float baseCoinsPerMin, float gainPerLevel,
                       float eggPerHour, float feverPerHour) {}

    record FacilityState(FacilityDef def, int level, String workerId, AnimalCatalog.Species worker,
                         float workerMult, float coinsPerMin, int nextCost) {}

    record AutoUpgradeDef(String id, String emoji, String name, int maxLevel, int[] costs, String[] effectLabels) {}

    record HarvestPreview(int elapsedMinutes, int maxCapMinutes, int fillPercent,
                          int coins, int xp, int eggProgress, int feverCharge,
                          float coinsPerMin, float savingMult, String savingLabel) {
        boolean readyToClaim() { return coins >= 1; }
    }

    record HarvestResult(int coins, int xp, int eggProgress, int feverCharge,
                         boolean criticalBoom, int elapsedMinutes) {}

    static final List<FacilityDef> FACILITIES = List.of(
            new FacilityDef("acorn_mill", "🌰", "도토리 방앗간", "기본 방치 코인을 꾸준히 빻아내요",
                    0, 0.04f, 0.025f, 0f, 0f),
            new FacilityDef("river_trap", "🎣", "냇가 통발 낚시터", "물고기와 반짝 코인을 자동 수확해요",
                    950, 0.09f, 0.05f, 0f, 0.8f),
            new FacilityDef("honey_apiary", "🍯", "숲속 황금 양봉장", "달콤한 야생 꿀로 풍성한 코인 생산",
                    2400, 0.18f, 0.09f, 0.8f, 1.2f),
            new FacilityDef("star_observatory", "🔭", "별빛 천문대", "오프라인 동안 알 부화·경험치 자동 충전!",
                    4800, 0.32f, 0.15f, 2.5f, 1.8f),
            new FacilityDef("cheese_bakery", "🔥", "치즈 붕어빵 화덕", "전설 방치 수익 + 메가 피버 고속 충전!",
                    9000, 0.55f, 0.25f, 2.2f, 3.2f)
    );

    static final AutoUpgradeDef UPGRADE_STORAGE = new AutoUpgradeDef(
            KEY_STORAGE_LV, "🧺", "대형 보물 창고", 5,
            new int[]{0, 600, 1300, 2400, 4000},
            new String[]{"최대 8시간 보관", "최대 12시간 보관", "최대 16시간 보관", "최대 20시간 보관", "최대 24시간 보관"});

    static final AutoUpgradeDef UPGRADE_EGG_WARMER = new AutoUpgradeDef(
            KEY_EGG_WARMER_LV, "🥚", "자동 부화 보온등", 3,
            new int[]{750, 1600, 3000},
            new String[]{"미설치", "오프라인 알 +6%/시간", "오프라인 알 +12%/시간", "오프라인 알 +20%/시간"});

    static final AutoUpgradeDef UPGRADE_MAGNET = new AutoUpgradeDef(
            KEY_MAGNET_LV, "🧲", "황금 자석 배낭", 3,
            new int[]{800, 1800, 3400},
            new String[]{"기본 효율", "전체 방치 수익 +5.0%", "전체 방치 수익 +10.0%", "전체 방치 수익 +15.0%"});

    private IdleTycoonEngine() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static float computeSavingMultiplier(long todayExpense, long monthExpense, long budget) {
        if (todayExpense <= 0L) return 1.35f;
        if (budget > 0L && monthExpense <= budget * 0.50) return 1.20f;
        if (budget <= 0L || monthExpense <= budget) return 1.05f;
        return 0.90f;
    }

    static String savingMultiplierLabel(long todayExpense, long monthExpense, long budget) {
        if (todayExpense <= 0L) return "무지출 황금 가속 ×1.35";
        if (budget > 0L && monthExpense <= budget * 0.50) return "절약 쾌속 ×1.20";
        if (budget <= 0L || monthExpense <= budget) return "안정 산행 ×1.05";
        return "휴식 모드 ×0.90";
    }

    static int facilityLevel(Context context, String facilityId) {
        if (context == null) return "acorn_mill".equals(facilityId) ? 1 : 0;
        int defLv = "acorn_mill".equals(facilityId) ? 1 : 0;
        return Math.max(defLv, prefs(context).getInt("fac_lv_" + facilityId, defLv));
    }

    static String assignedWorkerId(Context context, String facilityId) {
        if (context == null) return "";
        return prefs(context).getString("fac_worker_" + facilityId, "");
    }

    static void assignWorker(Context context, String facilityId, String speciesId) {
        if (context == null || facilityId == null) return;
        SharedPreferences p = prefs(context);
        SharedPreferences.Editor ed = p.edit();
        // 같은 동물이 다른 시설에 배치돼 있으면 이전 슬롯에서 이동
        if (speciesId != null && !speciesId.isEmpty()) {
            for (FacilityDef f : FACILITIES) {
                if (!f.id().equals(facilityId) && speciesId.equals(p.getString("fac_worker_" + f.id(), ""))) {
                    ed.putString("fac_worker_" + f.id(), "");
                }
            }
        }
        ed.putString("fac_worker_" + facilityId, speciesId == null ? "" : speciesId).apply();
    }

    static int upgradeCostForFacility(FacilityDef def, int currentLv) {
        if (currentLv <= 0) return def.unlockCost();
        return Math.max(300, Math.round((def.unlockCost() == 0 ? 320f : def.unlockCost() * 0.75f)
                * (float) Math.pow(1.36, currentLv - 1)));
    }

    static boolean upgradeFacility(Context context, String facilityId) {
        if (context == null) return false;
        FacilityDef def = null;
        for (FacilityDef f : FACILITIES) {
            if (f.id().equals(facilityId)) { def = f; break; }
        }
        if (def == null) return false;
        int lv = facilityLevel(context, facilityId);
        if (lv >= 50) return false;
        int cost = upgradeCostForFacility(def, lv);
        if (!SsmGameEngine.spendCoins(context, cost)) return false;
        prefs(context).edit().putInt("fac_lv_" + facilityId, lv + 1).apply();
        return true;
    }

    static int autoUpgradeLevel(Context context, String key) {
        if (context == null) return KEY_STORAGE_LV.equals(key) ? 1 : 0;
        int def = KEY_STORAGE_LV.equals(key) ? 1 : 0;
        return prefs(context).getInt(key, def);
    }

    static int nextAutoUpgradeCost(AutoUpgradeDef def, int curLv) {
        if (curLv >= def.maxLevel()) return -1;
        int idx = KEY_STORAGE_LV.equals(def.id()) ? curLv : curLv;
        if (idx < 0 || idx >= def.costs().length) return -1;
        return def.costs()[idx];
    }

    static boolean buyAutoUpgrade(Context context, AutoUpgradeDef def) {
        if (context == null || def == null) return false;
        int lv = autoUpgradeLevel(context, def.id());
        int cost = nextAutoUpgradeCost(def, lv);
        if (cost <= 0 || !SsmGameEngine.spendCoins(context, cost)) return false;
        prefs(context).edit().putInt(def.id(), lv + 1).apply();
        return true;
    }

    static int maxStorageHours(Context context) {
        int lv = Math.max(1, Math.min(5, autoUpgradeLevel(context, KEY_STORAGE_LV)));
        int hours = 4 + lv * 4; // 8, 12, 16, 20, 24h
        AnimalCatalog.Species partner = WorldAdventureEngine.selectedPartner(context);
        if (partner != null && "BLACK_TORTOISE".equals(partner.id())) {
            hours += 4; // 현무 성수 동행 시 +4시간!
        }
        return hours;
    }

    static float magnetMultiplier(Context context) {
        return switch (autoUpgradeLevel(context, KEY_MAGNET_LV)) {
            case 1 -> 1.05f;
            case 2 -> 1.10f;
            case 3 -> 1.15f;
            default -> 1.0f;
        };
    }

    static float eggWarmerPerHour(Context context) {
        return switch (autoUpgradeLevel(context, KEY_EGG_WARMER_LV)) {
            case 1 -> 6f;
            case 2 -> 12f;
            case 3 -> 20f;
            default -> 0f;
        };
    }

    static List<FacilityState> loadFacilities(Context context) {
        List<FacilityState> out = new ArrayList<>(FACILITIES.size());
        float mag = magnetMultiplier(context);
        int playerLv = context != null ? SsmGameEngine.loadProfile(context).level() : 1;
        float levelBonus = SsmGameEngine.levelIdleMultiplier(playerLv);
        AnimalCatalog.Species partner = WorldAdventureEngine.selectedPartner(context);
        float dragonBonus = (partner != null && "AZURE_DRAGON".equals(partner.id())) ? 1.35f : 1.0f;
        for (FacilityDef def : FACILITIES) {
            int lv = facilityLevel(context, def.id());
            String wid = assignedWorkerId(context, def.id());
            AnimalCatalog.Species worker = (wid != null && !wid.isEmpty()) ? AnimalCatalog.findById(wid) : null;
            float wMult = 1.0f;
            if (worker != null) {
                wMult = worker.rarity().idleMult;
                if (AddictiveGameEngine.isShinyFound(context, worker.id())) wMult += 0.35f;
                int aff = AddictiveGameEngine.affinityLevel(context, worker.id());
                wMult += Math.min(5, aff) * 0.10f;
            }
            float cpm = lv <= 0 ? 0f : (def.baseCoinsPerMin() + (lv - 1) * def.gainPerLevel())
                    * wMult * mag * dragonBonus * levelBonus;
            out.add(new FacilityState(def, lv, wid, worker, wMult, cpm, upgradeCostForFacility(def, lv)));
        }
        return out;
    }

    static HarvestPreview pendingHarvest(Context context, long nowMs, long todayExpense, long monthExpense, long budget) {
        float savingMult = computeSavingMultiplier(todayExpense, monthExpense, budget);
        String savingLabel = savingMultiplierLabel(todayExpense, monthExpense, budget);
        if (context == null) {
            return new HarvestPreview(0, 480, 0, 0, 0, 0, 0, 0f, savingMult, savingLabel);
        }
        SharedPreferences p = prefs(context);
        long lastMs = p.getLong(KEY_LAST_HARVEST, 0L);
        if (lastMs <= 0L) {
            // 초기화 직후에는 깔끔하게 0% (0 코인)부터 생산 시작!
            lastMs = nowMs;
            p.edit().putLong(KEY_LAST_HARVEST, lastMs).apply();
        }
        int capMinutes = maxStorageHours(context) * 60;
        long rawMin = Math.max(0L, (nowMs - lastMs) / 60_000L);
        int elapsed = (int) Math.min(capMinutes, rawMin);

        List<FacilityState> facs = loadFacilities(context);
        float totalCpm = 0f;
        float totalEggHr = eggWarmerPerHour(context);
        float totalFeverHr = 0f;
        for (FacilityState fs : facs) {
            if (fs.level() <= 0) continue;
            totalCpm += fs.coinsPerMin();
            totalEggHr += fs.def().eggPerHour() * (1f + (fs.level() - 1) * 0.12f);
            totalFeverHr += fs.def().feverPerHour() * (1f + (fs.level() - 1) * 0.10f);
        }
        AnimalCatalog.Species partner = WorldAdventureEngine.selectedPartner(context);
        if (partner != null && "VERMILION_BIRD".equals(partner.id())) {
            totalEggHr *= 2.0f;
            totalFeverHr *= 2.0f;
        }
        float effectiveCpm = Math.min((float)GameData.number("idle.cap", 1.5), totalCpm * savingMult);
        int coins = Math.round(effectiveCpm * elapsed);
        int xp = Math.max(0, Math.round(coins * 0.25f));
        int eggProg = Math.min(60, Math.round(totalEggHr * (elapsed / 60f)));
        int fever = Math.min(45, Math.round(totalFeverHr * (elapsed / 60f)));
        int fillPct = capMinutes > 0 ? Math.min(100, Math.round(elapsed * 100f / capMinutes)) : 0;
        return new HarvestPreview(elapsed, capMinutes, fillPct, coins, xp, eggProg, fever,
                effectiveCpm, savingMult, savingLabel);
    }

    static HarvestResult claimHarvest(Context context, long nowMs, long todayExpense, long monthExpense, long budget) {
        HarvestPreview pv = pendingHarvest(context, nowMs, todayExpense, monthExpense, budget);
        if (context == null || !pv.readyToClaim()) return null;
        Random rng = new Random(nowMs ^ pv.coins());
        boolean crit = pv.elapsedMinutes() >= 20 && rng.nextFloat() < 0.15f;
        int finalCoins = crit ? Math.round(pv.coins() * 1.5f) : pv.coins();
        int finalXp = crit ? Math.round(pv.xp() * 1.4f) : pv.xp();

        SharedPreferences p = prefs(context);
        p.edit()
                .putLong(KEY_LAST_HARVEST, nowMs)
                .putInt(KEY_TOTAL_HARVESTED, p.getInt(KEY_TOTAL_HARVESTED, 0) + finalCoins)
                .putInt(KEY_HARVEST_COUNT, p.getInt(KEY_HARVEST_COUNT, 0) + 1)
                .apply();
        SsmGameEngine.grantReward(context, "idle_harvest:" + nowMs, "idle_harvest",
                Math.max(1, finalXp), finalCoins, LocalDate.now().toString());
        if (pv.eggProgress() > 0) DopamineEngine.addEggProgress(context, pv.eggProgress(), null);
        if (pv.feverCharge() > 0) DopamineEngine.addMegaFeverCharge(context, pv.feverCharge());
        if (crit || finalCoins >= 50) {
            AdventureDex.recordDiscovery(context, "wonder_IDLE_HARVEST");
        }
        return new HarvestResult(finalCoins, finalXp, pv.eggProgress(), pv.feverCharge(), crit, pv.elapsedMinutes());
    }

    static int totalHarvestedCoins(Context context) {
        return context == null ? 0 : prefs(context).getInt(KEY_TOTAL_HARVESTED, 0);
    }

    static String formatRate(float coinsPerMin) {
        return String.format(Locale.KOREA, "+%.1f●/분", coinsPerMin);
    }
}
