package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 🌈 신화 가챠 소환 엔진:
 * - 소환 레벨 (Lv.1~10): 누적 뽑기 횟수에 따라 에픽/유니크/전설 확률 영구 상승
 * - 50회 전설 천장(Pity) 보장 + 10연차 최소 에픽 1개 보장
 * - 전설 출현 시 '미묘한 전조(눈빛 황금 번쩍임 / 구슬 실금 정적 / 역전 승급 번개)' 결정 로직
 */
final class GachaEngine {

    private static final String PREFS = "ssm_gacha_v1";

    static int SINGLE_COST = 300;
    static int TEN_COST = 2700;
    static int PITY_LIMIT = 50;
    static final int MAX_SUMMON_LEVEL = 10;

    private static final int[] LEVEL_THRESHOLDS = {0, 10, 25, 45, 70, 100, 140, 190, 250, 320};

    /** 소환 연출 시 유저에게 '미묘한 기대감'을 주는 전조 타입 */
    enum ForeshadowTell {
        CALM_BLUE,              // 평온한 푸른 별똥별 (일반/희귀)
        VIOLET_SPARK,           // 소환진 테두리에 미세한 보라 스파크 (에픽/유니크)
        GOLDEN_EYE_FLASH,       // 냥이 눈이 0.25초간 황금빛으로 미세하게 번쩍 + 먼 하늘 황금 유성 (전설 미묘 전조 1)
        GOLD_CRACK_FREEZE,      // 파란 구슬이 0.20초 멈칫하며 금빛 실금이 쩍! 생김 (전설 미묘 전조 2 + 역전 승급)
        DOUBLE_METEOR_FAKEOUT   // 평범해 보이다가 두 번째 황금 미세 유성이 스치며 번개 역전 폭발 (전설 미묘 전조 3 + 역전 승급)
    }

    record RateTable(float mythic, float unique, float epic, float rare, float common) {}

    record PullItem(
            AnimalCatalog.Species species,
            boolean isNew,
            boolean shiny,
            int bonusShards,
            int bonusCoins,
            boolean wasPity
    ) {}

    record SummonBatch(
            List<PullItem> items,
            AnimalCatalog.Rarity highestRarity,
            ForeshadowTell tell,
            boolean fakeOutUpgrade,
            int summonLevel,
            int totalPulls,
            int pityAfter,
            int totalBonusCoins
    ) {}

    private GachaEngine() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int totalPulls(Context c) {
        return c == null ? 0 : prefs(c).getInt("total_pulls", 0);
    }

    static int pityCounter(Context c) {
        return c == null ? 0 : prefs(c).getInt("pity_counter", 0);
    }

    static int summonLevelForPulls(int pulls) {
        int lv = 1;
        for (int i = 0; i < LEVEL_THRESHOLDS.length; i++) {
            if (pulls >= LEVEL_THRESHOLDS[i]) lv = i + 1;
        }
        return Math.min(MAX_SUMMON_LEVEL, lv);
    }

    static int summonLevel(Context c) {
        return summonLevelForPulls(totalPulls(c));
    }

    static int nextLevelThreshold(int currentLevel) {
        if (currentLevel >= MAX_SUMMON_LEVEL) return LEVEL_THRESHOLDS[LEVEL_THRESHOLDS.length - 1];
        return LEVEL_THRESHOLDS[Math.max(1, currentLevel)];
    }

    /** 소환 레벨별 확률표 (합계 1.00). 레벨이 오를수록 전설·유니크·에픽 확률 상승! */
    static RateTable ratesForLevel(int level) {
        float[] custom = GameData.rates();
        if (custom != null) return new RateTable(custom[4],custom[3],custom[2],custom[1],custom[0]);
        int lv = Math.max(1, Math.min(MAX_SUMMON_LEVEL, level));
        float mythic = 0.015f + (lv - 1) * 0.005f;   // 1.5% -> 6.0%
        float unique = 0.055f + (lv - 1) * 0.012f;   // 5.5% -> 16.3%
        float epic = 0.160f + (lv - 1) * 0.016f;     // 16.0% -> 30.4%
        float rare = 0.300f - (lv - 1) * 0.006f;     // 30.0% -> 24.6%
        float common = Math.max(0.05f, 1.0f - (mythic + unique + epic + rare));
        return new RateTable(mythic, unique, epic, rare, common);
    }

    static AnimalCatalog.Rarity rollRarity(int summonLevel, int pitySoFar, boolean guaranteeEpicPlus, Random rng) {
        if (pitySoFar + 1 >= PITY_LIMIT) return AnimalCatalog.Rarity.MYTHIC;
        RateTable rt = ratesForLevel(summonLevel);
        float r = (rng != null ? rng : new Random()).nextFloat();
        if (r < rt.mythic()) return AnimalCatalog.Rarity.MYTHIC;
        if (r < rt.mythic() + rt.unique()) return AnimalCatalog.Rarity.UNIQUE;
        if (r < rt.mythic() + rt.unique() + rt.epic()) return AnimalCatalog.Rarity.EPIC;
        if (guaranteeEpicPlus) return AnimalCatalog.Rarity.EPIC;
        if (r < rt.mythic() + rt.unique() + rt.epic() + rt.rare()) return AnimalCatalog.Rarity.RARE;
        return AnimalCatalog.Rarity.COMMON;
    }

    static AnimalCatalog.Species pickSpeciesForRarity(AnimalCatalog.Rarity rarity, Random rng) {
        return pickSpeciesForRarity(rarity, rng, null);
    }

    static AnimalCatalog.Species pickSpeciesForRarity(AnimalCatalog.Rarity rarity, Random rng, Context context) {
        boolean healerUnlocked = context != null && AdventureDex.discoveredIds(context).contains("ani_LUNAR_KIRIN");
        Random r = rng != null ? rng : new Random();
        List<AnimalCatalog.Species> pool = new ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if ((!LegendaryHealer.isHealer(sp) || healerUnlocked) && GameData.enabled(sp.id()) && sp.rarity() == rarity) pool.add(sp);
        }
        if (pool.isEmpty()) for (var sp : AnimalCatalog.allWithLegends()) if ((!LegendaryHealer.isHealer(sp) || healerUnlocked) && GameData.enabled(sp.id())) pool.add(sp);
        return pool.get(r.nextInt(pool.size()));
    }

    static int rarityRank(AnimalCatalog.Rarity r) {
        if (r == null) return 0;
        return switch (r) {
            case COMMON -> 0;
            case RARE -> 1;
            case EPIC -> 2;
            case UNIQUE -> 3;
            case MYTHIC -> 4;
        };
    }

    /** 최고 등급에 따라 '미묘한 전조' 연출 타입을 결정한다. */
    static ForeshadowTell selectTell(AnimalCatalog.Rarity highest, Random rng) {
        Random r = rng != null ? rng : new Random();
        if (highest == AnimalCatalog.Rarity.MYTHIC) {
            int pick = r.nextInt(3);
            if (pick == 0) return ForeshadowTell.GOLDEN_EYE_FLASH;
            if (pick == 1) return ForeshadowTell.GOLD_CRACK_FREEZE;
            return ForeshadowTell.DOUBLE_METEOR_FAKEOUT;
        }
        if (highest == AnimalCatalog.Rarity.UNIQUE) {
            // 유니크도 30% 확률로 '미묘한 보라 스파크 -> 역전 승급' 기대감 연출
            return ForeshadowTell.VIOLET_SPARK;
        }
        if (highest == AnimalCatalog.Rarity.EPIC) {
            return r.nextFloat() < 0.55f ? ForeshadowTell.VIOLET_SPARK : ForeshadowTell.CALM_BLUE;
        }
        return ForeshadowTell.CALM_BLUE;
    }

    static boolean isFakeOutFor(AnimalCatalog.Rarity highest, ForeshadowTell tell) {
        if (highest == AnimalCatalog.Rarity.MYTHIC) {
            return tell == ForeshadowTell.GOLD_CRACK_FREEZE || tell == ForeshadowTell.DOUBLE_METEOR_FAKEOUT;
        }
        return highest == AnimalCatalog.Rarity.UNIQUE && tell == ForeshadowTell.VIOLET_SPARK;
    }

    /** 코인을 소비하고 1회 또는 10회 소환 실행. 코인 부족 시 null 반환. */
    static SummonBatch performSummon(Context c, int count) {
        if (c == null || (count != 1 && count != 10)) return null;
        int cost = count == 10 ? TEN_COST : SINGLE_COST;
        if (!SsmGameEngine.spendCoins(c, cost)) return null;

        Random rng = new Random();
        int total = totalPulls(c);
        int pity = pityCounter(c);
        int lv = summonLevelForPulls(total);

        List<PullItem> items = new ArrayList<>(count);
        AnimalCatalog.Rarity highest = AnimalCatalog.Rarity.COMMON;
        int totalBonusCoins = 0;
        boolean hasEpicPlus = false;

        for (int i = 0; i < count; i++) {
            boolean needGuarantee = (count == 10 && i == count - 1 && !hasEpicPlus);
            boolean wasPity = (pity + 1 >= PITY_LIMIT);
            AnimalCatalog.Rarity rarity = rollRarity(lv, pity, needGuarantee, rng);
            if (rarity == AnimalCatalog.Rarity.MYTHIC) {
                pity = 0;
            } else {
                pity++;
            }
            if (rarityRank(rarity) >= rarityRank(AnimalCatalog.Rarity.EPIC)) {
                hasEpicPlus = true;
            }
            if (rarityRank(rarity) > rarityRank(highest)) {
                highest = rarity;
            }

            AnimalCatalog.Species sp = pickSpeciesForRarity(rarity, rng, c);
            boolean isNew = AdventureDex.recordDiscovery(c, sp.dexId());
            boolean shiny = sp.isMythic() || rng.nextFloat() < 0.04f;
            int shards = switch (rarity) {
                case MYTHIC -> 2;
                case UNIQUE -> 2;
                default -> 1;
            };
            // Affinity and gacha-only star shards are recorded separately.
            AddictiveGameEngine.recordAnimalEncounter(c, sp.id(), shiny, shards);
            IdleDefenseEngine.addShard(c, sp.id(), shards);
            IdleDefenseEngine.rollAndSaveTrait(c, sp.id(), rarityRank(rarity) >= rarityRank(AnimalCatalog.Rarity.EPIC));

            int bonusCoins = isNew ? 0 : switch (rarity) {
                case MYTHIC -> 15;
                case UNIQUE -> 8;
                case EPIC -> 4;
                case RARE -> 2;
                default -> 1;
            };
            totalBonusCoins += bonusCoins;
            items.add(new PullItem(sp, isNew, shiny, shards, bonusCoins, wasPity));
            total++;
            lv = summonLevelForPulls(total);
        }

        prefs(c).edit()
                .putInt("total_pulls", total)
                .putInt("pity_counter", pity)
                .apply();

        if (totalBonusCoins > 0) {
            SsmGameEngine.grantReward(c, "gacha_dup:" + System.currentTimeMillis(),
                    "gacha_refund", count * 4, totalBonusCoins, LocalDate.now().toString());
        } else {
            SsmGameEngine.grantReward(c, "gacha_xp:" + System.currentTimeMillis(),
                    "gacha_pull", count * 5, 0, LocalDate.now().toString());
        }

        ForeshadowTell tell = selectTell(highest, rng);
        boolean fakeOut = isFakeOutFor(highest, tell);
        return new SummonBatch(items, highest, tell, fakeOut, lv, total, pity, totalBonusCoins);
    }

    static int colorForRarity(AnimalCatalog.Rarity r) {
        if (r == null) return 0xff9ec4e8;
        return switch (r) {
            case MYTHIC -> 0xffffdf3b;  // 전설: 눈부신 황금 노랑
            case UNIQUE -> 0xffb96bff;  // 유니크: 강렬한 보라
            case EPIC -> 0xff5ecbff;    // 에픽: 선명한 하늘/시안
            case RARE -> 0xff6be09a;    // 희귀: 에메랄드 민트
            case COMMON -> 0xffc8d0dc;  // 일반: 밝은 실버
        };
    }

    static String labelForRarity(AnimalCatalog.Rarity r) {
        if (r == null) return "일반";
        return switch (r) {
            case MYTHIC -> "전설";
            case UNIQUE -> "유니크";
            case EPIC -> "에픽";
            case RARE -> "희귀";
            case COMMON -> "일반";
        };
    }
}
