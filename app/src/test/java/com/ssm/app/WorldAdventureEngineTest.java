package com.ssm.app;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class WorldAdventureEngineTest {
    @Test public void monthlyTitleReflectsSpendingAndCollectionPersonality() {
        assertEquals("숲속의 친구왕", WorldAdventureEngine.computeMonthlyTitle(List.of(), 100_000L, 500_000L, 5, 50));
        assertEquals("전설의 구두쇠냥", WorldAdventureEngine.computeMonthlyTitle(List.of(), 300_000L, 1_000_000L, 12, 5));
        assertEquals("카페인 탐험가", WorldAdventureEngine.computeMonthlyTitle(
                List.of(new TransactionDb.CategoryTotal("카페", 30_000L, 6)), 100_000L, 0L, 6, 3));
        assertEquals("미식 산행가", WorldAdventureEngine.computeMonthlyTitle(
                List.of(new TransactionDb.CategoryTotal("식비", 50_000L, 5)), 100_000L, 0L, 5, 3));
        assertEquals("택배 수집가", WorldAdventureEngine.computeMonthlyTitle(
                List.of(new TransactionDb.CategoryTotal("쇼핑", 40_000L, 3)), 100_000L, 0L, 3, 3));
        assertEquals("계획형 등산가", WorldAdventureEngine.computeMonthlyTitle(List.of(), 80_000L, 0L, 12, 2));
    }

    @Test public void bossNamesAndPartnerBuffsAreDistinct() {
        assertEquals("야식 치킨 골렘", WorldAdventureEngine.bossNameForCategory("식비"));
        assertEquals("에스프레소 마왕", WorldAdventureEngine.bossNameForCategory("카페"));
        assertEquals("충동 택배 괴수", WorldAdventureEngine.bossNameForCategory("쇼핑"));
        assertFalse(WorldAdventureEngine.partnerBuffLabel(AnimalCatalog.ALL.get(0)).isBlank());
        assertFalse(WorldAdventureEngine.partnerBuffLabel(AnimalCatalog.ALL.get(99)).isBlank());
    }

    @Test public void dexMilestonesAreOrderedAndRewarding() {
        int prevTarget = 0;
        for (WorldAdventureEngine.DexMilestone m : WorldAdventureEngine.DEX_MILESTONES) {
            assertEquals(true, m.requiredAnimals() > prevTarget);
            assertEquals(true, m.xpReward() > 0 && m.coinReward() > 0);
            prevTarget = m.requiredAnimals();
        }
        assertEquals(100, prevTarget);
    }

    @Test public void expandedCategoryClassifierRecognizesCommonKoreanMerchants() {
        assertEquals("식비", CategoryClassifier.classify("밥상극장", "네이버페이 결제"));
        assertEquals("생활", CategoryClassifier.classify("지에스(GS)25 역삼점", ""));
        assertEquals("쇼핑", CategoryClassifier.classify("올리브영 강남점", ""));
        assertEquals("구독", CategoryClassifier.classify("구글페이먼트코리아", ""));
        assertEquals("카페", CategoryClassifier.classify("빽다방 선릉점", ""));
    }

    @Test public void animalSizeTiersFollowRealisticScaleRelativeToCat() {
        assertEquals(AnimalCatalog.SizeTier.TINY, AnimalCatalog.findById("FROG").sizeTier());
        assertEquals(AnimalCatalog.SizeTier.SMALL, AnimalCatalog.findById("BUNNY").sizeTier());
        assertEquals(AnimalCatalog.SizeTier.MEDIUM, AnimalCatalog.findById("SHIBA").sizeTier());
        assertEquals(AnimalCatalog.SizeTier.MEDIUM, AnimalCatalog.findById("PEACOCK").sizeTier());
        assertEquals(AnimalCatalog.SizeTier.LARGE, AnimalCatalog.findById("PONY").sizeTier());
        assertEquals(AnimalCatalog.SizeTier.GIANT, AnimalCatalog.findById("POLAR_BEAR").sizeTier());
        assertEquals(true, AnimalCatalog.renderScale(AnimalCatalog.findById("FROG"), 3f)
                < AnimalCatalog.renderScale(AnimalCatalog.findById("SHIBA"), 3f));
    }

    @Test public void addictiveEngineRulesAndTiersWorkDeterministically() {
        assertEquals(0, AddictiveGameEngine.affinityLevelFromCount(0));
        assertEquals(1, AddictiveGameEngine.affinityLevelFromCount(1));
        assertEquals(3, AddictiveGameEngine.affinityLevelFromCount(6));
        assertEquals(5, AddictiveGameEngine.affinityLevelFromCount(15));
        assertEquals(true, AddictiveGameEngine.evaluateWagerRule("no_cafe", 12_000L, 0L));
        assertEquals(false, AddictiveGameEngine.evaluateWagerRule("no_cafe", 12_000L, 4_500L));
        assertEquals(true, AddictiveGameEngine.evaluateWagerRule("under_15k", 15_000L, 0L));
        assertEquals(false, AddictiveGameEngine.evaluateWagerRule("no_spend", 1_000L, 0L));
        assertEquals(1, AddictiveGameEngine.campTierForOwnedCount(0).level());
        assertEquals(4, AddictiveGameEngine.campTierForOwnedCount(10).level());
        String diary = AddictiveGameEngine.generateDailyDiary(java.time.LocalDate.of(2026, 12, 8), List.of(), "시바견", false);
        assertEquals(true, diary.contains("시바견") && diary.contains("12월 8일"));
    }

    @Test public void speciesHaveDiverseAuthenticMotionProfiles() {
        java.util.Set<AnimalCatalog.MotionKind> used = new java.util.HashSet<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.ALL) {
            used.add(sp.motionKind());
        }
        assertEquals(AnimalCatalog.MotionKind.values().length, used.size());
        assertEquals(AnimalCatalog.MotionKind.FROG_BOING, AnimalCatalog.findById("FROG").motionKind());
        assertEquals(AnimalCatalog.MotionKind.WADDLE_SWAY, AnimalCatalog.findById("PENGUIN").motionKind());
        assertEquals(AnimalCatalog.MotionKind.GALLOP_BOUND, AnimalCatalog.findById("PONY").motionKind());
        assertEquals(AnimalCatalog.MotionKind.HEAVY_STOMP, AnimalCatalog.findById("POLAR_BEAR").motionKind());
        assertEquals(AnimalCatalog.MotionKind.CREEP_SLITHER, AnimalCatalog.findById("SNAIL").motionKind());
        assertEquals(AnimalCatalog.MotionKind.MYSTIC_FLOAT, AnimalCatalog.findById("STAR_DRAGON").motionKind());

        float[] out = new float[4];
        AnimalCatalog.computeMotionTransform(AnimalCatalog.findById("PENGUIN"), 0.25f, 0f, 0f, true, 3f, out);
        assertEquals(true, Math.abs(out[2]) > 5f); // 뒤뚱뒤뚱 좌우 기울기 확인
        AnimalCatalog.computeMotionTransform(AnimalCatalog.findById("FROG"), 0.5f, 20f, 120f, true, 3f, out);
        assertEquals(true, out[1] > 1.1f && out[0] < 0.95f); // 개구리 도약 세로 신장 확인
    }

    @Test public void celestialOrbitFollowsRealTimeEllipseBelowHud() {
        float[] out = new float[8];
        float w = 1000f, h = 1000f;
        // 06:00 -> 해 왼쪽 산등성이 출몰, 달 오른쪽 산등성이 몰입
        AdventurePhysics.computeCelestialOrbit(6.0f, false, w, h, out);
        assertEquals(true, out[0] < 100f && out[2] > 0.4f); // Sun left
        assertEquals(true, out[3] > 900f && out[5] > 0.4f); // Moon right
        // 12:00 정오 -> 해 정중앙, HUD 글자 아래(y >= 400)
        AdventurePhysics.computeCelestialOrbit(12.0f, false, w, h, out);
        assertEquals(500f, out[0], 2f);
        assertEquals(true, out[1] >= 400f && out[1] <= 430f);
        assertEquals(1f, out[2], 0.01f);
        // 18:00 -> 해 오른쪽 몰입, 달 왼쪽 출몰
        AdventurePhysics.computeCelestialOrbit(18.0f, false, w, h, out);
        assertEquals(true, out[0] > 900f && out[3] < 100f);
        // 00:00 자정 -> 달 정중앙, HUD 글자 아래(y >= 400)
        AdventurePhysics.computeCelestialOrbit(0.0f, false, w, h, out);
        assertEquals(500f, out[3], 2f);
        assertEquals(true, out[4] >= 400f && out[4] <= 430f);
        assertEquals(1f, out[5], 0.01f);
    }

    @Test public void dopamineEngineCatalogsAndFormulasAreConsistent() {
        assertEquals(20, DopamineEngine.RECIPES.size());
        assertEquals(7, DopamineEngine.CAT_SKINS.size());
        assertEquals(15, DopamineEngine.TROPHIES.size());
        assertEquals(14, DopamineEngine.STOCKS.size());
        assertEquals("황금 잉어탕", DopamineEngine.matchRecipe("gold_carp", "shroom").name());
        assertEquals("황금 잉어탕", DopamineEngine.matchRecipe("shroom", "gold_carp").name());
        assertEquals("새까맣게 탄 주먹밥", DopamineEngine.matchRecipe("acorn", "acorn").name());
        List<DopamineEngine.StockQuote> h9 = DopamineEngine.loadMarketQuotes(null, java.time.LocalDate.of(2026, 12, 8), 9);
        List<DopamineEngine.StockQuote> h10 = DopamineEngine.loadMarketQuotes(null, java.time.LocalDate.of(2026, 12, 8), 10);
        assertEquals(14, h9.size());
        boolean anyHourlyDiff = false;
        for (int i = 0; i < h9.size(); i++) {
            assertEquals(true, h9.get(i).currentPrice() >= 5);
            if (h9.get(i).currentPrice() != h10.get(i).currentPrice()) anyHourlyDiff = true;
        }
        assertEquals(true, anyHourlyDiff);
        assertEquals(5, DopamineEngine.recentHourlyPrices(DopamineEngine.STOCKS.get(0), 0,
                java.time.LocalDate.of(2026, 12, 8), 14, 5).size());
        // Cohesive Pixel Cat style MonsterArt dimensions & warm espresso outline check
        int[][] mob0 = MonsterArt.mob(0, 0, 0);
        int[][] mid0 = MonsterArt.midBoss(0, 0);
        int[][] boss0 = MonsterArt.boss(0, 0);
        assertEquals(32, mob0.length);
        assertEquals(48, mid0.length);
        assertEquals(64, boss0.length);
    }
}
