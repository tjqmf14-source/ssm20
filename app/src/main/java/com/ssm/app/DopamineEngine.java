package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * 거지 키우기 10대 고도파민 컨텐츠 통합 코어 엔진:
 * ① 신비의 절약 알 부화장 (무지출·모험으로 알 부화 → 희귀/반짝이 동물 획득)
 * ② 돌발 충동소비 레이드 보스 10초 연타 기록 & 보상
 * ③ 8비트 황금 캡슐 뽑기 (갓챠 + 10회 전설 천장 + 한정 코스튬/캠프 랜드마크)
 * ④ 발라트로식 연쇄 배수 잭팟 정산 계산기
 * ⑤ 숲속 도토리 무 주식시장 (오전/오후 실시간 시세 변동 트레이딩)
 * ⑥ 동물 3마리 비밀 보물섬 원정대 파견
 * ⑦ 캠프파이어 보글보글 요리 도감(20종) & 1시간 버프
 * ⑧ 거지 키우기 6종 전설 털색·진화 스킨
 * ⑨ 메가 로켓 피버 30초 동전 폭포 충전/발동
 * ⑩ 히든 업적(???) & 황금 트로피 진열장 15종
 */
final class DopamineEngine {
    private static final String PREFS = "dopamine_game_state";

    // ===== ① 절약 알 부화장 =====
    enum EggTier {
        GREEN("초록 모험 알", 0xff62b858, 0.15f, "숲속 일반~희귀 동물 부화"),
        SILVER("은빛 신비 알", 0xff8ea6ba, 0.35f, "미발견 동물 우선 + 반짝이 확률 UP"),
        GOLD("황금 전설 알", 0xfff8d55c, 0.75f, "미발견 희귀/전설 + 반짝이(✨) 고확률!");

        final String name;
        final int color;
        final float shinyChance;
        final String desc;

        EggTier(String name, int color, float shinyChance, String desc) {
            this.name = name;
            this.color = color;
            this.shinyChance = shinyChance;
            this.desc = desc;
        }
    }

    record EggState(EggTier tier, int progress, int hatchedCount) {
        boolean readyToHatch() { return progress >= 100; }
    }

    record HatchResult(AnimalCatalog.Species species, boolean isNewDex, boolean shiny, int coins, int xp) {}

    // ===== ③ 8비트 황금 캡슐 뽑기 (갓챠) =====
    enum GachaRarity {
        COMMON("일반", 0xff62b858),
        RARE("레어", 0xff499be3),
        EPIC("에픽", 0xff9b6be8),
        LEGENDARY("전설 🌈", 0xfff8c846);

        final String label;
        final int color;
        GachaRarity(String label, int color) { this.label = label; this.color = color; }
    }

    record GachaReward(String id, String name, String slot, GachaRarity rarity, int refundCoins, String desc) {}

    record GachaPullResult(GachaReward reward, boolean duplicate, int coinsGranted, int pityAfter) {}

    static final int GACHA_COST = 600;
    static final int GACHA_PITY_MAX = 10;

    static final List<GachaReward> GACHA_POOL = List.of(
            // 전설 한정 코스튬 & 랜드마크 (7종)
            new GachaReward("hat_astro", "우주 헬멧", SsmGameEngine.SLOT_HAT, GachaRarity.LEGENDARY, 85, "전설 한정 · 은하수를 걷는 투명 우주 헬멧"),
            new GachaReward("scarf_cape", "마법사 망토", SsmGameEngine.SLOT_SCARF, GachaRarity.LEGENDARY, 85, "전설 한정 · 별빛이 깃든 보랏빛 마법 망토"),
            new GachaReward("pack_wings", "천사 날개", SsmGameEngine.SLOT_PACK, GachaRarity.LEGENDARY, 90, "전설 한정 · 살랑이는 순백의 천사 날개"),
            new GachaReward("hat_shades", "황금 선글라스", SsmGameEngine.SLOT_HAT, GachaRarity.LEGENDARY, 80, "전설 한정 · 쿨한 플렉스 방어 골드 선글라스"),
            new GachaReward("camp_onsen", "노천 온천", SsmGameEngine.SLOT_CAMP, GachaRarity.LEGENDARY, 95, "전설 랜드마크 · 김이 모락모락 피어오르는 숲속 온천"),
            new GachaReward("camp_balloon", "미니 열기구", SsmGameEngine.SLOT_CAMP, GachaRarity.LEGENDARY, 95, "전설 랜드마크 · 하늘로 두둥실 떠오르는 무지개 열기구"),
            new GachaReward("camp_fountain", "별빛 분수대", SsmGameEngine.SLOT_CAMP, GachaRarity.LEGENDARY, 90, "전설 랜드마크 · 은빛 물방울이 반짝이는 석조 분수대"),
            // 에픽 보상 (알·재료·코인)
            new GachaReward("drop_gold_egg", "황금 전설 알 승급권", "consumable", GachaRarity.EPIC, 70, "현재 부화기 알을 황금 전설 알로 즉시 승급 +40%!"),
            new GachaReward("drop_coin_jackpot", "황금 동전 주머니", "consumable", GachaRarity.EPIC, 110, "절약 코인 +110● 즉시 획득!"),
            // 레어 보상
            new GachaReward("drop_gourmet_box", "고급 요리 재료 상자", "consumable", GachaRarity.RARE, 40, "황금 잉어 + 야생 꿀 + 숲 버섯 재료 획득!"),
            new GachaReward("drop_egg_boost", "부화 촉진제 (+50%)", "consumable", GachaRarity.RARE, 35, "알 부화 게이지 +50% + 코인 +35●"),
            // 일반 보상
            new GachaReward("drop_berry_bag", "산딸기·도토리 꾸러미", "consumable", GachaRarity.COMMON, 25, "산딸기 2개 + 도토리 2개 + 코인 +25●"),
            new GachaReward("drop_xp_candy", "별사탕 경험치 병", "consumable", GachaRarity.COMMON, 20, "경험치 +45 XP + 코인 +20●")
    );

    // ===== ④ 발라트로식 연쇄 배수 잭팟 =====
    record MultiplierStep(String label, float factor, boolean critical) {}
    record JackpotBreakdown(int baseCoins, List<MultiplierStep> steps, int finalCoins, boolean megaCrit) {}

    // ===== ⑤ 숲속 도토리 무 주식시장 =====
    record StockDef(String id, String name, String emoji, int basePrice) {}
    record StockQuote(StockDef def, int currentPrice, int pctChange, int ownedQty, int avgBuyPrice, String tag) {}

    static final List<StockDef> STOCKS = List.of(
            new StockDef("acorn", "도토리", "🌰", 200),
            new StockDef("honey", "황금 꿀", "🍯", 450),
            new StockDef("shroom", "별빛 버섯", "🍄", 700),
            new StockDef("salmon", "특선 연어캔", "🐟", 1100),
            new StockDef("rice", "든든 쌀상회", "🍚", 180),
            new StockDef("ramen", "골목 라면", "🍜", 260),
            new StockDef("recycle", "재활용 자원", "♻️", 320),
            new StockDef("laundry", "동네 세탁소", "👕", 380),
            new StockDef("market", "알뜰 장터", "🛒", 520),
            new StockDef("repair", "만능 수선집", "🧵", 630),
            new StockDef("bicycle", "튼튼 자전거", "🚲", 800),
            new StockDef("solar", "햇살 발전", "☀️", 950),
            new StockDef("housing", "내집 마련", "🏠", 1400),
            new StockDef("dream", "희망 벤처", "🌱", 1800)
    );

    // ===== ⑥ 비밀 보물섬 원정대 =====
    record ExpeditionTier(int hours, String title, int baseCoins, int baseXp, String lootDesc) {}
    record ActiveExpedition(boolean active, int hours, long endAtMs, List<String> animalIds, int powerBonusPct) {
        boolean ready(long nowMs) { return active && nowMs >= endAtMs; }
        long remainMinutes(long nowMs) { return Math.max(0L, (endAtMs - nowMs + 59_999L) / 60_000L); }
    }

    static final List<ExpeditionTier> EXPEDITIONS = List.of(
            new ExpeditionTier(2, "안개 해변 정찰 (2시간)", 18, 25, "코인 + 재료 2개"),
            new ExpeditionTier(4, "산호 동굴 탐사 (4시간)", 38, 50, "코인 + 재료 3개 + 은빛 알 확률"),
            new ExpeditionTier(8, "전설의 보물섬 원정 (8시간)", 75, 100, "대량 코인 + 황금 알 확률 + 재료 5개")
    );

    // ===== ⑦ 캠프파이어 보글보글 요리 도감 (20종) =====
    record IngredientDef(String id, String name, String emoji) {}
    record RecipeDef(String id, String name, String ingA, String ingB, String buffKey, String buffDesc, boolean funnyFail) {}
    record ActiveCookBuff(String recipeName, String buffKey, String buffDesc, long expiresAtMs) {
        boolean isActive(long nowMs) { return buffKey != null && !buffKey.isEmpty() && expiresAtMs > nowMs; }
        long remainMinutes(long nowMs) { return Math.max(0L, (expiresAtMs - nowMs + 59_999L) / 60_000L); }
    }

    static final List<IngredientDef> INGREDIENTS = List.of(
            new IngredientDef("berry", "산딸기", "🍓"),
            new IngredientDef("acorn", "도토리", "🌰"),
            new IngredientDef("honey", "야생 꿀", "🍯"),
            new IngredientDef("shroom", "숲 버섯", "🍄"),
            new IngredientDef("silver_fish", "은붕어", "🐟"),
            new IngredientDef("gold_carp", "황금 잉어", "🐠")
    );

    static final List<RecipeDef> RECIPES = List.of(
            new RecipeDef("r_gold_stew", "황금 잉어탕", "gold_carp", "shroom", "shiny_5x", "1시간 반짝이(✨) 출현율 5배!", false),
            new RecipeDef("r_gold_honey", "황금 꿀구이", "gold_carp", "honey", "coin_2x", "1시간 모험·낚시 코인 2배!", false),
            new RecipeDef("r_gold_sushi", "황금 특선 초밥", "gold_carp", "berry", "shiny_5x", "1시간 반짝이(✨) 출현율 5배!", false),
            new RecipeDef("r_gold_acorn", "황금 도토리 솥밥", "gold_carp", "acorn", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_gold_double", "전설의 쌍잉어 전골", "gold_carp", "gold_carp", "coin_2x", "1시간 모든 보상 코인 2배!", false),
            new RecipeDef("r_gold_silver", "은빛·황금 모둠회", "gold_carp", "silver_fish", "shiny_5x", "1시간 반짝이(✨) 출현율 5배!", false),
            new RecipeDef("r_honey_pie", "꿀도토리 파이", "honey", "acorn", "coin_2x", "1시간 점프·낚시 코인 2배!", false),
            new RecipeDef("r_berry_jam", "달콤 산딸기 잼", "berry", "honey", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_shroom_soup", "숲 버섯 크림스프", "shroom", "acorn", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_fish_grill", "모닥불 은붕어 구이", "silver_fish", "acorn", "coin_2x", "1시간 모험 코인 2배!", false),
            new RecipeDef("r_fish_soup", "얼큰 은붕어 매운탕", "silver_fish", "shroom", "coin_2x", "1시간 모험 코인 2배!", false),
            new RecipeDef("r_fish_honey", "달짝 은붕어 조림", "silver_fish", "honey", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_fish_berry", "상큼 베리 생선샐러드", "silver_fish", "berry", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_fish_pair", "캠핑 생선 꼬치구이", "silver_fish", "silver_fish", "coin_2x", "1시간 모험 코인 2배!", false),
            new RecipeDef("r_shroom_honey", "꿀글레이즈 버섯꼬치", "shroom", "honey", "shiny_5x", "1시간 반짝이(✨) 출현율 5배!", false),
            new RecipeDef("r_berry_acorn", "산딸기 도토리 타르트", "berry", "acorn", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_berry_shroom", "숲속 마녀 스튜", "berry", "shroom", "shiny_5x", "1시간 반짝이(✨) 출현율 5배!", false),
            new RecipeDef("r_honey_double", "로열 허니 푸딩", "honey", "honey", "coin_2x", "1시간 모험 코인 2배!", false),
            new RecipeDef("r_berry_double", "산딸기 파르페", "berry", "berry", "xp_2x", "1시간 획득 경험치 2배!", false),
            new RecipeDef("r_burnt_ball", "새까맣게 탄 주먹밥", "acorn", "acorn", "xp_2x", "웃기지만 의외로 고소한 경험치 +2배!", true)
    );

    // ===== ⑧ 거지 키우기 비밀 진화체 (6종) + 꾸미기 전용 외형 스킨 (20종) 완전 분리! =====
    record CatSkinDef(String id, String name, String unlockHint, int previewColor, boolean hasAura) {}
    record CosmeticSkinDef(String id, String name, String styleTag, int priceCoins, int previewColor) {}

    static final List<CosmeticSkinDef> COSMETIC_SKINS = List.of(
            new CosmeticSkinDef("cheese", "기운찬 누더기", "기본", 0, 0xffe89643),
            new CosmeticSkinDef("cream_latte", "크림 니트", "귀여움", 350, 0xfff5e3c6),
            new CosmeticSkinDef("pink_sakura", "벚꽃 외투", "귀여움", 450, 0xffffc2d6),
            new CosmeticSkinDef("mint_choco", "민트 후드", "귀여움", 500, 0xff7de0c8),
            new CosmeticSkinDef("lemon_soda", "레몬 우비", "귀여움", 500, 0xfffce46b),
            new CosmeticSkinDef("matcha_mochi", "숲빛 작업복", "귀여움", 550, 0xff84ba6e),
            new CosmeticSkinDef("bee_honey", "꿀벌 줄무늬 셔츠", "귀여움", 600, 0xfff8c838),
            new CosmeticSkinDef("panda_cat", "흑백 멜빵", "귀여움", 650, 0xfffffdf7),
            new CosmeticSkinDef("snow_ragdoll", "눈꽃 패딩", "우아함", 700, 0xfff5f9fc),
            new CosmeticSkinDef("siamese", "신사 정장", "우아함", 750, 0xffefe0c8),
            new CosmeticSkinDef("silver_tabby", "은빛 트레이닝복", "우아함", 750, 0xffbcc6cf),
            new CosmeticSkinDef("lavender_dream", "라벤더 가디건", "우아함", 850, 0xffbfa3f0),
            new CosmeticSkinDef("ocean_marine", "마린 코트", "우아함", 900, 0xff3b88c9),
            new CosmeticSkinDef("sunset_fox", "노을 재킷", "간지", 1000, 0xffe85838),
            new CosmeticSkinDef("black_shadow", "야간 작업복", "간지", 1100, 0xff2c2f38),
            new CosmeticSkinDef("crimson_knight", "진홍 기사복", "간지", 1250, 0xffc72e3d),
            new CosmeticSkinDef("frost_spirit", "서리 방한복", "간지", 1400, 0xff75c8f0),
            new CosmeticSkinDef("cyber_neon", "네온 점퍼", "간지", 1600, 0xff1e2438),
            new CosmeticSkinDef("phoenix_flame", "불꽃 축제복", "전설", 1900, 0xffff6228),
            new CosmeticSkinDef("rainbow_prism", "무지개 우의", "전설", 2200, 0xffffa6c9)
    );

    static final List<CatSkinDef> CAT_SKINS = List.of(
            new CatSkinDef("cheese", "기운찬 누더기", "기본 스킨", 0xffe89643, false),
            new CatSkinDef("tuxedo", "턱시도 신사", "Lv.5 1차 비밀 진화 (분기 A)", 0xff2f3542, false),
            new CatSkinDef("calico", "패치워크 외투", "Lv.5 1차 비밀 진화 (분기 B)", 0xfff5e3c6, false),
            new CatSkinDef("russian_blue", "달빛 정장", "Lv.15 2차 비밀 진화 (분기 A)", 0xff708499, false),
            new CatSkinDef("white_tiger", "백호 무늬 코트", "Lv.15 2차 비밀 진화 (분기 B)", 0xffeef4f8, false),
            new CatSkinDef("golden_king", "황금 왕실 예복", "Lv.35 최종 초월 진화 (분기 A)", 0xfff8d55c, true),
            new CatSkinDef("cosmic_emperor", "성운 황제 예복", "Lv.35 최종 초월 진화 (분기 B)", 0xff7e57e6, true)
    );

    // ===== ⑩ 히든 업적(???) & 황금 트로피 진열장 15종 =====
    record TrophyDef(String id, String title, String hiddenHint, String unlockedDesc, int coinReward) {}

    static final List<TrophyDef> TROPHIES = List.of(
            new TrophyDef("tr_midnight_guard", "야식 참은 심야의 수호자", "밤 11시~새벽 3시에 앱을 열어보세요", "심야에 야식 대신 거지 키우기를 지켰어요!", 35),
            new TrophyDef("tr_raid_slayer", "레이드 슬레이어", "돌발 레이드 보스를 1회 격퇴하세요", "10초 연타로 충동소비 괴수를 물리쳤어요!", 40),
            new TrophyDef("tr_egg_master", "알 부화 마스터", "신비의 절약 알을 1회 부화시키세요", "첫 번째 절약 알을 성공적으로 부화시켰어요!", 35),
            new TrophyDef("tr_gacha_lucky", "황금 캡슐 수집가", "황금 캡슐 뽑기를 1회 이상 도전하세요", "8비트 뽑기 머신에서 행운을 뽑았어요!", 25),
            new TrophyDef("tr_wall_street", "월스트리트 치즈냥", "도토리 주식시장에서 수익 익절하세요", "절약 코인 시세 차익으로 수익을 냈어요!", 45),
            new TrophyDef("tr_chef_cat", "미슐랭 캣셰프", "캠프파이어에서 요리 3종 이상 완성", "모닥불 앞에서 3가지 이상 레시피를 완성했어요!", 40),
            new TrophyDef("tr_island_pioneer", "비밀섬 개척자", "동물 3마리 비밀섬 원정대를 출발시키세요", "숲속 친구들과 보물섬 원정을 떠났어요!", 35),
            new TrophyDef("tr_rocket_pilot", "로켓 파일럿냥", "메가 로켓 피버를 1회 발동하세요", "무지개 오로라 로켓으로 동전 폭포를 쓸었어요!", 35),
            new TrophyDef("tr_shiny_hunter", "황금손 집사", "반짝이(✨) 동물을 1종 이상 발견하세요", "희귀한 황금 반짝이 동물 친구를 만났어요!", 55),
            new TrophyDef("tr_master_angler", "전설의 강태공냥", "달빛 호수에서 물고기 3마리 이상 낚기", "입질 타이밍의 달인이 되었어요!", 30),
            new TrophyDef("tr_combo_machine", "점프 콤보 머신", "산행 점프 러시 3콤보 이상 달성", "공중 별사탕을 연속으로 낚아챘어요!", 30),
            new TrophyDef("tr_camp_architect", "캠핑 건축가", "캠핑 쉼터 소품 3종 이상 보유", "통나무 오두막 이상으로 쉼터를 진화시켰어요!", 35),
            new TrophyDef("tr_animal_family", "숲속의 대가족", "숲속 동물 친구 20종 이상 발견", "20종이 넘는 동물 친구들의 단짝이 되었어요!", 60),
            new TrophyDef("tr_skin_collector", "변신의 귀재", "알뜰 거지 외 다른 스킨으로 변신해보세요", "새로운 털색 스킨으로 산행을 나섰어요!", 25),
            new TrophyDef("tr_coin_tycoon", "절약 코인 거물", "절약 코인 300● 이상 모아보세요", "차곡차곡 절약 코인 300●을 돌파했어요!", 50)
    );

    private DopamineEngine() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // =========================================================================
    // ① 절약 알 부화장
    // =========================================================================

    static EggState loadEggState(Context context) {
        if (context == null) return new EggState(EggTier.GREEN, 0, 0);
        SharedPreferences p = prefs(context);
        String tName = p.getString("egg_tier", EggTier.GREEN.name());
        EggTier tier;
        try { tier = EggTier.valueOf(tName); } catch (Exception e) { tier = EggTier.GREEN; }
        int prog = Math.max(0, Math.min(100, p.getInt("egg_progress", 35))); // 시작 시 35%로 기대감 제공!
        int hatched = p.getInt("egg_hatched_count", 0);
        return new EggState(tier, prog, hatched);
    }

    static EggState addEggProgress(Context context, int delta, EggTier upgradeMinTier) {
        if (context == null) return new EggState(EggTier.GREEN, 0, 0);
        EggState cur = loadEggState(context);
        EggTier nextTier = cur.tier();
        if (upgradeMinTier != null && upgradeMinTier.ordinal() > nextTier.ordinal()) {
            nextTier = upgradeMinTier;
        }
        int nextProg = Math.min(100, cur.progress() + Math.max(0, delta));
        prefs(context).edit()
                .putString("egg_tier", nextTier.name())
                .putInt("egg_progress", nextProg)
                .apply();
        return new EggState(nextTier, nextProg, cur.hatchedCount());
    }

    static HatchResult hatchEgg(Context context, int maxUnlockedWorld) {
        if (context == null) return null;
        EggState st = loadEggState(context);
        if (!st.readyToHatch()) return null;

        Random rng = new Random(System.currentTimeMillis() ^ st.hatchedCount());
        Set<String> discovered = AdventureDex.discoveredIds(context);
        int worldCap = Math.min(SsmGameEngine.WORLDS.size() - 1,
                Math.max(1, maxUnlockedWorld + (st.tier() == EggTier.GOLD ? 3 : 1)));
        List<AnimalCatalog.Species> undisc = new ArrayList<>();
        List<AnimalCatalog.Species> pool = new ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) {
            if (!GameData.enabled(sp.id())) continue;
            if (sp.worldIndex() <= worldCap) {
                pool.add(sp);
                if (!discovered.contains(sp.dexId())) undisc.add(sp);
            }
        }
        AnimalCatalog.Species picked;
        // 황금 전설 알 부화 시 6% 확률로 👑 4대 전설의 성수(청룡·백호·주작·현무) 강림! (진짜 전설급 희귀도)
        if (st.tier() == EggTier.GOLD && rng.nextFloat() < 0.06f) {
            List<AnimalCatalog.Species> undiscMyth = new ArrayList<>();
            for (AnimalCatalog.Species m : AnimalCatalog.LEGENDARY_FOUR) {
                if (!discovered.contains(m.dexId())) undiscMyth.add(m);
            }
            picked = !undiscMyth.isEmpty()
                    ? undiscMyth.get(rng.nextInt(undiscMyth.size()))
                    : AnimalCatalog.LEGENDARY_FOUR.get(rng.nextInt(AnimalCatalog.LEGENDARY_FOUR.size()));
            AdventureDex.recordDiscovery(context, "wonder_MYTHIC_APPEAR");
        } else {
            picked = (!undisc.isEmpty() && (st.tier() != EggTier.GREEN || rng.nextFloat() < 0.55f))
                    ? undisc.get(rng.nextInt(undisc.size()))
                    : pool.get(rng.nextInt(pool.size()));
        }

        boolean isNew = AdventureDex.recordDiscovery(context, picked.dexId());
        boolean shiny = picked.isMythic() || rng.nextFloat() < st.tier().shinyChance;
        AddictiveGameEngine.recordAnimalEncounter(context, picked.id(), shiny, 2);

        int coins = picked.isMythic() ? 45 : (st.tier() == EggTier.GOLD ? 22 : (st.tier() == EggTier.SILVER ? 14 : 10));
        int xp = picked.isMythic() ? 55 : (st.tier() == EggTier.GOLD ? 25 : (st.tier() == EggTier.SILVER ? 15 : 12));
        int nextHatched = st.hatchedCount() + 1;
        EggTier nextEgg = (nextHatched % 3 == 0) ? EggTier.GOLD : ((nextHatched % 2 == 0) ? EggTier.SILVER : EggTier.GREEN);
        prefs(context).edit()
                .putString("egg_tier", nextEgg.name())
                .putInt("egg_progress", 15)
                .putInt("egg_hatched_count", nextHatched)
                .apply();
        SsmGameEngine.grantReward(context, "egg_hatch:" + System.currentTimeMillis(), "egg_hatch",
                xp, coins, LocalDate.now().toString());
        AdventureDex.recordDiscovery(context, "wonder_EGG_HATCH");
        unlockTrophy(context, "tr_egg_master");
        if (shiny) unlockTrophy(context, "tr_shiny_hunter");
        return new HatchResult(picked, isNew, shiny, coins, xp);
    }

    // =========================================================================
    // ② 돌발 레이드 보스
    // =========================================================================

    static int raidWinCount(Context context) {
        return context == null ? 0 : prefs(context).getInt("raid_wins", 0);
    }

    static int recordRaidVictory(Context context, int taps) {
        if (context == null) return 0;
        int wins = raidWinCount(context) + 1;
        int rewardCoins = 15 + Math.min(12, taps / 3);
        AnimalCatalog.Species partner = WorldAdventureEngine.selectedPartner(context);
        if (partner != null && "WHITE_TIGER_GOD".equals(partner.id())) {
            rewardCoins = Math.round(rewardCoins * 1.40f);
        }
        prefs(context).edit().putInt("raid_wins", wins).apply();
        SsmGameEngine.grantReward(context, "raid_win:" + System.currentTimeMillis(), "raid_boss",
                20, rewardCoins, LocalDate.now().toString());
        addEggProgress(context, 25, null);
        addMegaFeverCharge(context, 40);
        addIngredient(context, "gold_carp", 1);
        WorldAdventureEngine.dealBossDamage(context,
                (partner != null && "WHITE_TIGER_GOD".equals(partner.id())) ? 40 : 22, LocalDate.now());
        AdventureDex.recordDiscovery(context, "wonder_RAID_VICTORY");
        unlockTrophy(context, "tr_raid_slayer");
        return rewardCoins;
    }

    // =========================================================================
    // ③ 8비트 황금 캡슐 뽑기 (갓챠 + 10회 천장)
    // =========================================================================

    static int gachaPityCount(Context context) {
        return context == null ? 0 : prefs(context).getInt("gacha_pity", 0);
    }

    static GachaPullResult pullGacha(Context context) {
        if (context == null) return null;
        if (!SsmGameEngine.spendCoins(context, GACHA_COST)) return null;

        int pity = gachaPityCount(context) + 1;
        Random rng = new Random(System.currentTimeMillis() ^ pity * 997L);
        GachaRarity rolled;
        if (pity >= GACHA_PITY_MAX) {
            rolled = GachaRarity.LEGENDARY;
        } else {
            float r = rng.nextFloat();
            if (r < 0.14f) rolled = GachaRarity.LEGENDARY;
            else if (r < 0.36f) rolled = GachaRarity.EPIC;
            else if (r < 0.68f) rolled = GachaRarity.RARE;
            else rolled = GachaRarity.COMMON;
        }

        List<GachaReward> tierList = new ArrayList<>();
        for (GachaReward g : GACHA_POOL) if (g.rarity() == rolled) tierList.add(g);
        SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(context);
        List<GachaReward> unownedTier = new ArrayList<>();
        for (GachaReward g : tierList) {
            if (!"consumable".equals(g.slot()) && !prof.ownedItems().contains(g.id())) {
                unownedTier.add(g);
            }
        }
        GachaReward picked = !unownedTier.isEmpty()
                ? unownedTier.get(rng.nextInt(unownedTier.size()))
                : tierList.get(rng.nextInt(tierList.size()));

        int nextPity = (rolled == GachaRarity.LEGENDARY) ? 0 : pity;
        prefs(context).edit()
                .putInt("gacha_pity", nextPity)
                .putInt("gacha_total_pulls", prefs(context).getInt("gacha_total_pulls", 0) + 1)
                .apply();

        boolean duplicate = false;
        int coinsGranted = 0;
        if (!"consumable".equals(picked.slot())) {
            if (prof.ownedItems().contains(picked.id())) {
                duplicate = true;
                coinsGranted = picked.refundCoins();
                SsmGameEngine.grantReward(context, "gacha_dup:" + System.currentTimeMillis(), "gacha_refund",
                        15, coinsGranted, LocalDate.now().toString());
            } else {
                SsmGameEngine.grantGachaItem(context, picked.id(), picked.slot());
                if (SsmGameEngine.SLOT_CAMP.equals(picked.slot())) {
                    WorldAdventureEngine.setCampItemPlaced(context, picked.id(), true);
                }
            }
        } else {
            switch (picked.id()) {
                case "drop_gold_egg" -> addEggProgress(context, 40, EggTier.GOLD);
                case "drop_coin_jackpot" -> {
                    coinsGranted = 110;
                    SsmGameEngine.grantReward(context, "gacha_jack:" + System.currentTimeMillis(), "gacha",
                            20, coinsGranted, LocalDate.now().toString());
                }
                case "drop_gourmet_box" -> {
                    addIngredient(context, "gold_carp", 1);
                    addIngredient(context, "honey", 1);
                    addIngredient(context, "shroom", 1);
                }
                case "drop_egg_boost" -> {
                    addEggProgress(context, 50, null);
                    coinsGranted = 35;
                    SsmGameEngine.grantReward(context, "gacha_boost:" + System.currentTimeMillis(), "gacha",
                            15, coinsGranted, LocalDate.now().toString());
                }
                case "drop_berry_bag" -> {
                    addIngredient(context, "berry", 2);
                    addIngredient(context, "acorn", 2);
                    coinsGranted = 25;
                    SsmGameEngine.grantReward(context, "gacha_bag:" + System.currentTimeMillis(), "gacha",
                            10, coinsGranted, LocalDate.now().toString());
                }
                default -> {
                    coinsGranted = 20;
                    SsmGameEngine.grantReward(context, "gacha_xp:" + System.currentTimeMillis(), "gacha",
                            45, coinsGranted, LocalDate.now().toString());
                }
            }
        }
        if (rolled == GachaRarity.LEGENDARY) {
            AdventureDex.recordDiscovery(context, "wonder_GACHA_LEGEND");
        }
        unlockTrophy(context, "tr_gacha_lucky");
        return new GachaPullResult(picked, duplicate, coinsGranted, nextPity);
    }

    // =========================================================================
    // ④ 발라트로식 연쇄 배수 잭팟 정산 계산기
    // =========================================================================

    static JackpotBreakdown computeJackpotBreakdown(Context context, int baseCoins,
                                                    SsmGameEngine.PlayerProfile profile,
                                                    Set<String> placedCamp, Random rng) {
        List<MultiplierStep> steps = new ArrayList<>();
        float mult = 1.0f;

        int streak = context != null ? WorldAdventureEngine.checkInStreak(context) : 1;
        if (streak >= 2) {
            float f = Math.min(1.8f, 1.0f + streak * 0.1f);
            steps.add(new MultiplierStep("출석 " + streak + "일 연속", f, false));
            mult *= f;
        }
        AnimalCatalog.Species partner = context != null ? WorldAdventureEngine.selectedPartner(context) : null;
        if (partner != null) {
            int aff = AddictiveGameEngine.affinityLevel(context, partner.id());
            float f = "BLACK_TORTOISE".equals(partner.id()) ? 1.85f : (aff >= 3 ? 1.35f : 1.15f);
            steps.add(new MultiplierStep("단짝 " + partner.name() + " ♥" + Math.max(1, aff), f, partner.isMythic()));
            mult *= f;
        }
        float synMult = AddictiveGameEngine.totalCoinMultiplier(profile, placedCamp);
        if (synMult > 1.01f) {
            steps.add(new MultiplierStep("세트 시너지 발동", synMult, false));
            mult *= synMult;
        }
        ActiveCookBuff cook = activeCookBuff(context, System.currentTimeMillis());
        if (cook.isActive(System.currentTimeMillis()) && "coin_2x".equals(cook.buffKey())) {
            steps.add(new MultiplierStep("요리 버프 (" + cook.recipeName() + ")", 2.0f, true));
            mult *= 2.0f;
        }
        boolean megaCrit = rng.nextFloat() < 0.28f;
        if (megaCrit) {
            steps.add(new MultiplierStep("⚡ 럭키 크리티컬!!", 1.8f, true));
            mult *= 1.8f;
        }
        int finalCoins = Math.max(baseCoins, Math.round(baseCoins * mult));
        return new JackpotBreakdown(baseCoins, steps, finalCoins, megaCrit);
    }

    // =========================================================================
    // ⑤ 숲속 도토리 무 주식시장 (1시간마다 정각 실시간 시세 변동!)
    // =========================================================================

    static int minutesUntilNextMarketRefresh(java.time.LocalTime now) {
        if (now == null) return 10;
        return 10 - now.getMinute() % 10;
    }
    static long millisUntilNextMarketRefresh(java.time.LocalTime time){return (600-time.toSecondOfDay()%600)*1000L-time.getNano()/1_000_000L;}

    static String hourlyMarketHeadline(LocalDate date, int hourOfDay) {
        int slot = Math.max(0, Math.min(23, hourOfDay));
        String[] headlines = {
                "📰 다람쥐 조합, 도토리 대량 매집 소문 확산!",
                "📰 치즈 공방 특급 풍년! 프리미엄 치즈 강세 기대",
                "📰 숲속 야생 꿀 수확량 급감… 꿀단지 변동성 주의",
                "📰 반짝 은어 떼 회귀! 달빛 호수 어업주 관심 집중",
                "📰 산행 주인공 소비 절약 훈풍에 전 종목 활발한 거래",
                "📰 숲속 중앙은행 도토리 금리 동결… 눈치보기 장세",
                "📰 황금 붕어빵 축제 임박! 원재료 수요 급증 조짐",
                "📰 밤하늘 별빛 관측객 증가, 숲속 테마주 순환매"
        };
        int idx = Math.floorMod((int) (date.toEpochDay() * 13L + slot * 7L), headlines.length);
        return headlines[idx];
    }

    record StockRoll(float mult, String tag) {}

    /** 평균 ±1~5% 완만한 변동, 최대 ±50%는 각 방향 1/8,145,060 확률로만 발생하도록 현실화. */
    private static StockRoll rollHourlyStock(StockDef def, int stockIdx, LocalDate date, int hourOfDay) {
        int slot = Math.max(0, Math.min(23, hourOfDay));
        long seedBase = date.toEpochDay() * 97L + slot * 7919L;
        Random rng = new Random(seedBase ^ (def.id().hashCode() * 131L) ^ (stockIdx * 53L));
        return stockRoll(rng);
    }

    static StockRoll stockRoll(Random rng) {
        int jackpot = rng.nextInt(8_145_060);
        if (jackpot == 0) return new StockRoll(1.50f, "로또 폭등");
        if (jackpot == 1) return new StockRoll(0.50f, "로또 급락");
        float change = 0.01f + rng.nextFloat() * 0.04f;
        return rng.nextBoolean() ? new StockRoll(1f + change, "소폭 상승")
                : new StockRoll(1f - change, "소폭 하락");
    }

    private static final java.util.Map<String, List<Integer>> marketHistory = new java.util.HashMap<>();
    private static final java.util.Map<String, List<Integer>> marketTickHistory = new java.util.HashMap<>();

    static final int MARKET_INTERVAL_MINUTES=10;
    private static final LocalDate MARKET_TRANSITION=LocalDate.of(2026,12,11);
    static synchronized int computeMarketPrice(StockDef def,int stockIdx,java.time.LocalDateTime time){
        if(time.toLocalDate().isBefore(MARKET_TRANSITION))return computeHourlyPrice(def,stockIdx,time.toLocalDate(),time.getHour());
        int index=(int)Math.min(1_000_000L,java.time.temporal.ChronoUnit.MINUTES.between(MARKET_TRANSITION.atStartOfDay(),time)/10);
        List<Integer> history=marketTickHistory.computeIfAbsent(def.id()+":10m",k->{List<Integer> a=new ArrayList<>();a.add(computeHourlyPrice(def,stockIdx,MARKET_TRANSITION,0));return a;});
        while(history.size()<=index){
            int tick=history.size();Random rng=new Random(0x731337L^(def.id().hashCode()*131L)^((MARKET_TRANSITION.toEpochDay()*144L+tick)*7919L));
            float mult=stockRoll(rng).mult();int previous=history.get(tick-1);
            if(mult>.9f&&mult<1.1f){if(previous<def.basePrice()*.4f)mult=1+Math.abs(mult-1);if(previous>def.basePrice()*2.5f)mult=1-Math.abs(mult-1);}
            history.add(Math.max(10,Math.min(1_000_000,Math.round(previous*mult))));
        }
        return history.get(index);
    }
    static List<Integer> recentMarketPrices(StockDef def,int idx,LocalDate date,java.time.LocalTime time,int count){
        java.time.LocalDateTime end=date.atTime(time).withMinute(time.getMinute()/10*10).withSecond(0).withNano(0);
        List<Integer> rows=new ArrayList<>();for(int back=count-1;back>=0;back--)rows.add(computeMarketPrice(def,idx,end.minusMinutes(back*10L)));return rows;
    }
    static List<StockQuote> loadMarketQuotes(Context context,LocalDate date,java.time.LocalTime time){
        SharedPreferences p=context==null?null:prefs(context);List<StockQuote> out=new ArrayList<>();
        java.time.LocalDateTime tick=date.atTime(time).withMinute(time.getMinute()/10*10).withSecond(0).withNano(0);
        for(int i=0;i<STOCKS.size();i++){
            StockDef def=STOCKS.get(i);int price=computeMarketPrice(def,i,tick),previous=computeMarketPrice(def,i,tick.minusMinutes(10));
            int pct=Math.round((price/(float)previous-1)*100);
            out.add(new StockQuote(def,price,pct,p==null?0:p.getInt("stk_qty_"+def.id(),0),p==null?def.basePrice():p.getInt("stk_avg_"+def.id(),def.basePrice()),pct>=0?"10분 상승":"10분 하락"));
        }return out;
    }

    static synchronized int computeHourlyPrice(StockDef def, int stockIdx, LocalDate date, int hourOfDay) {
        long hours = (date.toEpochDay() - LocalDate.of(2026, 1, 1).toEpochDay()) * 24L
                + Math.max(0, Math.min(23, hourOfDay)) + 1;
        int index = (int) Math.max(0, Math.min(1_000_000L, hours));
        List<Integer> history = marketHistory.computeIfAbsent(def.id(), k -> {
            List<Integer> values = new ArrayList<>(); values.add(def.basePrice()); return values;
        });
        while (history.size() <= index) {
            int h = history.size() - 1;
            LocalDate d = LocalDate.of(2026, 1, 1).plusDays(h / 24);
            float mult = rollHourlyStock(def, stockIdx, d, h % 24).mult();
            int previous = history.get(history.size() - 1);
            // Mean reversion bounds passive market inflation without rewarding reloads.
            if (mult > 0.9f && mult < 1.1f) {
                if (previous < def.basePrice() * 0.4f) mult = 1f + Math.abs(mult - 1f);
                if (previous > def.basePrice() * 2.5f) mult = 1f - Math.abs(mult - 1f);
            }
            history.add(Math.max(10, Math.min(1_000_000, Math.round(previous * mult))));
        }
        return history.get(index);
    }

    /** 최근 count시간(현재 시각 포함)의 시간별 시세 흐름 반환. */
    static List<Integer> recentHourlyPrices(StockDef def, int stockIdx, LocalDate date, int hourOfDay, int count) {
        List<Integer> hist = new ArrayList<>(count);
        for (int back = count - 1; back >= 0; back--) {
            int rawH = hourOfDay - back;
            LocalDate d = date;
            int h = rawH;
            while (h < 0) {
                h += 24;
                d = d.minusDays(1);
            }
            hist.add(computeHourlyPrice(def, stockIdx, d, h));
        }
        return hist;
    }

    static List<StockQuote> loadMarketQuotes(Context context, LocalDate date, int hourOfDay) {
        SharedPreferences p = context != null ? prefs(context) : null;
        List<StockQuote> out = new ArrayList<>();
        for (int i = 0; i < STOCKS.size(); i++) {
            StockDef def = STOCKS.get(i);
            StockRoll rolled = rollHourlyStock(def, i, date, hourOfDay);
            int price = computeHourlyPrice(def, i, date, hourOfDay);
            int previous = computeHourlyPrice(def, i, hourOfDay == 0 ? date.minusDays(1) : date,
                    hourOfDay == 0 ? 23 : hourOfDay - 1);
            int pct = Math.round((price / (float) previous - 1f) * 100f);
            int owned = p != null ? p.getInt("stk_qty_" + def.id(), 0) : 0;
            int avg = p != null ? p.getInt("stk_avg_" + def.id(), def.basePrice()) : def.basePrice();
            out.add(new StockQuote(def, price, pct, owned, avg, rolled.tag()));
        }
        return out;
    }

    static boolean buyStock(Context context, StockQuote quote, int qty) {
        if (context == null || quote == null || qty <= 0) return false;
        int cost = quote.currentPrice() * qty;
        if (!SsmGameEngine.spendCoins(context, cost)) return false;
        SharedPreferences p = prefs(context);
        String id = quote.def().id();
        int oldQty = p.getInt("stk_qty_" + id, 0);
        int oldAvg = p.getInt("stk_avg_" + id, quote.currentPrice());
        int newQty = oldQty + qty;
        int newAvg = (oldQty * oldAvg + cost) / Math.max(1, newQty);
        p.edit().putInt("stk_qty_" + id, newQty).putInt("stk_avg_" + id, newAvg).apply();
        return true;
    }

    static int sellStock(Context context, StockQuote quote, int qty) {
        if (context == null || quote == null || qty <= 0) return 0;
        SharedPreferences p = prefs(context);
        String id = quote.def().id();
        int owned = p.getInt("stk_qty_" + id, 0);
        int avg = p.getInt("stk_avg_" + id, quote.currentPrice());
        int sellQty = Math.min(owned, qty);
        if (sellQty <= 0) return 0;
        int revenue = quote.currentPrice() * sellQty;
        p.edit().putInt("stk_qty_" + id, owned - sellQty).apply();
        SsmGameEngine.grantReward(context, "stk_sell:" + System.currentTimeMillis() + ":" + id,
                "stock_sell", 8, revenue, LocalDate.now().toString());
        if (quote.currentPrice() > avg) {
            AdventureDex.recordDiscovery(context, "wonder_ACORN_BOOM");
            unlockTrophy(context, "tr_wall_street");
        }
        return revenue;
    }

    // =========================================================================
    // ⑥ 동물 3마리 비밀 보물섬 원정대
    // =========================================================================

    static ActiveExpedition loadExpedition(Context context) {
        if (context == null) return new ActiveExpedition(false, 0, 0L, List.of(), 0);
        SharedPreferences p = prefs(context);
        boolean active = p.getBoolean("exp_active", false);
        int hours = p.getInt("exp_hours", 2);
        long endAt = p.getLong("exp_end_at", 0L);
        String raw = p.getString("exp_animals", "");
        int bonus = p.getInt("exp_bonus_pct", 0);
        List<String> ids = new ArrayList<>();
        if (!raw.isBlank()) {
            for (String s : raw.split(",")) if (!s.isBlank()) ids.add(s.trim());
        }
        return new ActiveExpedition(active, hours, endAt, ids, bonus);
    }

    static boolean startExpedition(Context context, int hours, List<String> animalIds) {
        if (context == null || animalIds == null || animalIds.isEmpty()) return false;
        int bonusPct = 0;
        boolean hasHeavy = false, hasFlyer = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, animalIds.size()); i++) {
            String id = animalIds.get(i);
            if (i > 0) sb.append(",");
            sb.append(id);
            AnimalCatalog.Species sp = AnimalCatalog.findById(id);
            if (sp.sizeTier() == AnimalCatalog.SizeTier.LARGE || sp.sizeTier() == AnimalCatalog.SizeTier.GIANT) hasHeavy = true;
            if (sp.isFlyer()) hasFlyer = true;
            bonusPct += AddictiveGameEngine.affinityLevel(context, id) * 6;
        }
        if (hasHeavy) bonusPct += 15;
        if (hasFlyer) bonusPct += 15;
        long endAt = System.currentTimeMillis() + Math.max(1, hours) * 3_600_000L;
        prefs(context).edit()
                .putBoolean("exp_active", true)
                .putInt("exp_hours", hours)
                .putLong("exp_end_at", endAt)
                .putString("exp_animals", sb.toString())
                .putInt("exp_bonus_pct", bonusPct)
                .apply();
        unlockTrophy(context, "tr_island_pioneer");
        return true;
    }

    static int claimExpedition(Context context) {
        if (context == null) return 0;
        ActiveExpedition exp = loadExpedition(context);
        if (!exp.ready(System.currentTimeMillis())) return 0;
        ExpeditionTier tier = EXPEDITIONS.get(0);
        for (ExpeditionTier t : EXPEDITIONS) if (t.hours() == exp.hours()) tier = t;
        int coins = Math.round(tier.baseCoins() * (1f + exp.powerBonusPct() / 100f));
        int xp = Math.round(tier.baseXp() * (1f + exp.powerBonusPct() / 100f));
        prefs(context).edit().putBoolean("exp_active", false).apply();
        SsmGameEngine.grantReward(context, "exp_claim:" + exp.endAtMs(), "expedition",
                xp, coins, LocalDate.now().toString());
        Random rng = new Random(exp.endAtMs());
        int ingCount = exp.hours() >= 8 ? 5 : (exp.hours() >= 4 ? 3 : 2);
        for (int i = 0; i < ingCount; i++) {
            addIngredient(context, INGREDIENTS.get(rng.nextInt(INGREDIENTS.size())).id(), 1);
        }
        addEggProgress(context, exp.hours() >= 8 ? 45 : 25,
                exp.hours() >= 8 ? EggTier.GOLD : (exp.hours() >= 4 ? EggTier.SILVER : null));
        for (String id : exp.animalIds()) {
            AddictiveGameEngine.recordAnimalEncounter(context, id, false, 1);
        }
        AdventureDex.recordDiscovery(context, "wonder_ISLAND_RETURN");
        return coins;
    }

    // =========================================================================
    // ⑦ 캠프파이어 보글보글 요리 도감 (20종) & 1시간 버프
    // =========================================================================

    static void ensureStarterIngredients(Context context) {
        if (context == null) return;
        SharedPreferences p = prefs(context);
        if (!p.getBoolean("cook_starter_given", false)) {
            p.edit()
                    .putBoolean("cook_starter_given", true)
                    .putInt("ing_berry", p.getInt("ing_berry", 0) + 2)
                    .putInt("ing_acorn", p.getInt("ing_acorn", 0) + 2)
                    .putInt("ing_honey", p.getInt("ing_honey", 0) + 2)
                    .putInt("ing_shroom", p.getInt("ing_shroom", 0) + 1)
                    .putInt("ing_silver_fish", p.getInt("ing_silver_fish", 0) + 1)
                    .apply();
        }
    }

    static int ingredientCount(Context context, String ingId) {
        if (context == null || ingId == null) return 0;
        ensureStarterIngredients(context);
        return prefs(context).getInt("ing_" + ingId, 0);
    }

    static void addIngredient(Context context, String ingId, int delta) {
        if (context == null || ingId == null || delta <= 0) return;
        ensureStarterIngredients(context);
        SharedPreferences p = prefs(context);
        p.edit().putInt("ing_" + ingId, p.getInt("ing_" + ingId, 0) + delta).apply();
    }

    static RecipeDef matchRecipe(String a, String b) {
        if (a == null || b == null) return RECIPES.get(RECIPES.size() - 1);
        for (RecipeDef r : RECIPES) {
            if ((r.ingA().equals(a) && r.ingB().equals(b)) || (r.ingA().equals(b) && r.ingB().equals(a))) {
                return r;
            }
        }
        return RECIPES.get(RECIPES.size() - 1);
    }

    static Set<String> discoveredRecipes(Context context) {
        if (context == null) return new LinkedHashSet<>();
        Set<String> saved = prefs(context).getStringSet("cook_dex", null);
        return saved == null ? new LinkedHashSet<>() : new LinkedHashSet<>(saved);
    }

    static ActiveCookBuff activeCookBuff(Context context, long nowMs) {
        if (context == null) return new ActiveCookBuff("", "", "", 0L);
        SharedPreferences p = prefs(context);
        long exp = p.getLong("cook_buff_exp", 0L);
        if (exp <= nowMs) return new ActiveCookBuff("", "", "", 0L);
        return new ActiveCookBuff(
                p.getString("cook_buff_name", ""),
                p.getString("cook_buff_key", ""),
                p.getString("cook_buff_desc", ""),
                exp);
    }

    static RecipeDef cookIngredients(Context context, String ingA, String ingB) {
        if (context == null || ingA == null || ingB == null) return null;
        ensureStarterIngredients(context);
        SharedPreferences p = prefs(context);
        if (ingA.equals(ingB)) {
            if (p.getInt("ing_" + ingA, 0) < 2) return null;
        } else {
            if (p.getInt("ing_" + ingA, 0) < 1 || p.getInt("ing_" + ingB, 0) < 1) return null;
        }
        RecipeDef dish = matchRecipe(ingA, ingB);
        Set<String> dex = discoveredRecipes(context);
        boolean isNew = dex.add(dish.id());
        SharedPreferences.Editor ed = p.edit();
        if (ingA.equals(ingB)) {
            ed.putInt("ing_" + ingA, p.getInt("ing_" + ingA, 0) - 2);
        } else {
            ed.putInt("ing_" + ingA, p.getInt("ing_" + ingA, 0) - 1);
            ed.putInt("ing_" + ingB, p.getInt("ing_" + ingB, 0) - 1);
        }
        long exp = System.currentTimeMillis() + 3_600_000L; // 1시간 버프
        ed.putStringSet("cook_dex", dex)
                .putString("cook_buff_name", dish.name())
                .putString("cook_buff_key", dish.buffKey())
                .putString("cook_buff_desc", dish.buffDesc())
                .putLong("cook_buff_exp", exp)
                .apply();
        if (isNew) {
            SsmGameEngine.grantReward(context, "cook_new:" + dish.id(), "cooking",
                    20, 15, LocalDate.now().toString());
        }
        AdventureDex.recordDiscovery(context, "wonder_GOURMET_BUFF");
        if (dex.size() >= 3) unlockTrophy(context, "tr_chef_cat");
        return dish;
    }

    // =========================================================================
    // ⑧ 거지 키우기 6종 전설 털색·진화 스킨
    // =========================================================================

    static String selectedSkinId(Context context) {
        return context == null ? "cheese" : prefs(context).getString("cat_skin", "cheese");
    }

    static boolean isSkinUnlocked(Context context, String skinId, SsmGameEngine.PlayerProfile profile, int animalCount) {
        if ("cheese".equals(skinId)) return true;
        if (context == null) return false;
        // 모든 진화 스킨은 특정 레벨 진화 이벤트에서 실루엣을 선택해 진화하기 전까지 비공개!
        return IdleDefenseEngine.isEvolutionRevealed(context, skinId);
    }

    static boolean isCosmeticSkinOwned(Context context, String skinId) {
        if ("cheese".equals(skinId)) return true;
        if (context == null || skinId == null) return false;
        return prefs(context).getBoolean("cos_skin_" + skinId, false);
    }

    static boolean purchaseCosmeticSkin(Context context, CosmeticSkinDef skin) {
        if (context == null || skin == null) return false;
        if (isCosmeticSkinOwned(context, skin.id())) {
            selectSkin(context, skin.id());
            return true;
        }
        if (skin.priceCoins() > 0 && !SsmGameEngine.spendCoins(context, skin.priceCoins())) return false;
        prefs(context).edit().putBoolean("cos_skin_" + skin.id(), true).apply();
        selectSkin(context, skin.id());
        return true;
    }

    static void selectSkin(Context context, String skinId) {
        if (context == null || skinId == null) return;
        prefs(context).edit().putString("cat_skin", skinId).apply();
        if (!"cheese".equals(skinId)) unlockTrophy(context, "tr_skin_collector");
    }

    // =========================================================================
    // ⑨ 메가 로켓 피버 (30초 동전 폭포)
    // =========================================================================

    static int megaFeverCharge(Context context) {
        // 첫 실행 시 100% 충전 상태로 시작해 바로 1회 체험 가능!
        return context == null ? 0 : Math.max(0, Math.min(100, prefs(context).getInt("mega_fever_charge", 100)));
    }

    static void addMegaFeverCharge(Context context, int delta) {
        if (context == null || delta <= 0) return;
        int cur = megaFeverCharge(context);
        prefs(context).edit().putInt("mega_fever_charge", Math.min(100, cur + delta)).apply();
    }

    static boolean consumeMegaFever(Context context) {
        if (context == null || megaFeverCharge(context) < 100) return false;
        prefs(context).edit().putInt("mega_fever_charge", 0).apply();
        AdventureDex.recordDiscovery(context, "wonder_MEGA_ROCKET");
        unlockTrophy(context, "tr_rocket_pilot");
        return true;
    }

    // =========================================================================
    // ⑩ 히든 업적(???) & 황금 트로피 진열장 15종
    // =========================================================================

    static Set<String> unlockedTrophies(Context context) {
        if (context == null) return new LinkedHashSet<>();
        Set<String> s = prefs(context).getStringSet("trophies_unlocked", null);
        return s == null ? new LinkedHashSet<>() : new LinkedHashSet<>(s);
    }

    static Set<String> claimedTrophies(Context context) {
        if (context == null) return new LinkedHashSet<>();
        Set<String> s = prefs(context).getStringSet("trophies_claimed", null);
        return s == null ? new LinkedHashSet<>() : new LinkedHashSet<>(s);
    }

    static boolean unlockTrophy(Context context, String trophyId) {
        if (context == null || trophyId == null) return false;
        Set<String> cur = unlockedTrophies(context);
        if (cur.add(trophyId)) {
            prefs(context).edit().putStringSet("trophies_unlocked", cur).apply();
            return true;
        }
        return false;
    }

    /** 현재 상태 기반으로 자동 달성 가능한 히든 트로피 일괄 체크. */
    static void evaluateAutoTrophies(Context context, SsmGameEngine.PlayerProfile profile, int animalFoundCount) {
        if (context == null) return;
        int hr = LocalTime.now().getHour();
        if (hr >= 23 || hr < 3) unlockTrophy(context, "tr_midnight_guard");
        if (AddictiveGameEngine.shinyCount(context) >= 1) unlockTrophy(context, "tr_shiny_hunter");
        if (AddictiveGameEngine.totalFishingCatches(context) >= 3) unlockTrophy(context, "tr_master_angler");
        if (AddictiveGameEngine.bestJumpCombo(context) >= 3) unlockTrophy(context, "tr_combo_machine");
        if (animalFoundCount >= 20) unlockTrophy(context, "tr_animal_family");
        if (profile != null) {
            if (AddictiveGameEngine.ownedCampItemCount(profile.ownedItems()) >= 3) unlockTrophy(context, "tr_camp_architect");
            if (profile.coinBalance() >= 300) unlockTrophy(context, "tr_coin_tycoon");
        }
    }

    static int claimTrophyReward(Context context, TrophyDef trophy) {
        if (context == null || trophy == null) return 0;
        if (!unlockedTrophies(context).contains(trophy.id())) return 0;
        Set<String> claimed = claimedTrophies(context);
        if (!claimed.add(trophy.id())) return 0;
        prefs(context).edit().putStringSet("trophies_claimed", claimed).apply();
        SsmGameEngine.grantReward(context, "trophy:" + trophy.id(), "trophy",
                35, trophy.coinReward(), LocalDate.now().toString());
        return trophy.coinReward();
    }

    // =========================================================================
    // 암호화 백업 JSON 직렬화 / 복원
    // =========================================================================

    static JSONObject exportJson(Context context) {
        JSONObject obj = new JSONObject();
        if (context == null) return obj;
        try {
            SharedPreferences p = prefs(context);
            obj.put("egg_tier", p.getString("egg_tier", EggTier.GREEN.name()));
            obj.put("egg_progress", p.getInt("egg_progress", 35));
            obj.put("egg_hatched", p.getInt("egg_hatched_count", 0));
            obj.put("raid_wins", p.getInt("raid_wins", 0));
            obj.put("gacha_pity", p.getInt("gacha_pity", 0));
            obj.put("cat_skin", p.getString("cat_skin", "cheese"));
            obj.put("mega_fever", p.getInt("mega_fever_charge", 100));
            obj.put("cook_dex", new JSONArray(discoveredRecipes(context)));
            obj.put("trophies_u", new JSONArray(unlockedTrophies(context)));
            obj.put("trophies_c", new JSONArray(claimedTrophies(context)));
            JSONObject ings = new JSONObject();
            for (IngredientDef ing : INGREDIENTS) {
                int c = p.getInt("ing_" + ing.id(), 0);
                if (c > 0) ings.put(ing.id(), c);
            }
            obj.put("ingredients", ings);
            JSONObject stks = new JSONObject();
            for (StockDef st : STOCKS) {
                int q = p.getInt("stk_qty_" + st.id(), 0);
                if (q > 0) stks.put(st.id(), q);
            }
            obj.put("stocks", stks);
        } catch (Exception ignored) { }
        return obj;
    }

    static void importJson(Context context, JSONObject obj) {
        if (context == null || obj == null) return;
        try {
            SharedPreferences.Editor ed = prefs(context).edit();
            if (obj.has("egg_tier")) ed.putString("egg_tier", obj.optString("egg_tier", EggTier.GREEN.name()));
            if (obj.has("egg_progress")) ed.putInt("egg_progress", obj.optInt("egg_progress", 35));
            if (obj.has("egg_hatched")) ed.putInt("egg_hatched_count", obj.optInt("egg_hatched", 0));
            if (obj.has("raid_wins")) ed.putInt("raid_wins", obj.optInt("raid_wins", 0));
            if (obj.has("gacha_pity")) ed.putInt("gacha_pity", obj.optInt("gacha_pity", 0));
            if (obj.has("cat_skin")) ed.putString("cat_skin", obj.optString("cat_skin", "cheese"));
            if (obj.has("mega_fever")) ed.putInt("mega_fever_charge", obj.optInt("mega_fever", 100));
            importStringSet(ed, "cook_dex", obj.optJSONArray("cook_dex"));
            importStringSet(ed, "trophies_unlocked", obj.optJSONArray("trophies_u"));
            importStringSet(ed, "trophies_claimed", obj.optJSONArray("trophies_c"));
            JSONObject ings = obj.optJSONObject("ingredients");
            if (ings != null) {
                Iterator<String> it = ings.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    ed.putInt("ing_" + k, ings.optInt(k, 0));
                }
            }
            JSONObject stks = obj.optJSONObject("stocks");
            if (stks != null) {
                Iterator<String> it = stks.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    ed.putInt("stk_qty_" + k, stks.optInt(k, 0));
                }
            }
            ed.apply();
        } catch (Exception ignored) { }
    }

    private static void importStringSet(SharedPreferences.Editor ed, String key, JSONArray arr) {
        if (arr == null) return;
        Set<String> set = new LinkedHashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (!s.isEmpty()) set.add(s);
        }
        ed.putStringSet(key, set);
    }
}
