package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * 거지 키우기 8대 중독성 루프 코어 엔진:
 * ① 캠핑 쉼터 간식 놓기 & 희귀 동물 초대 + 답례품
 * ② 100종 동물 친밀도(♥1~♥5) & 반짝이(이로치 ✨) 변종 수집
 * ③ 영수증 티켓 8비트 낚시터 티켓·보상 관리
 * ④ 산행 점프 & 콤보 러시 최고 기록·일일 코인 보상
 * ⑤ 오늘의 절약 베팅 도전장 (3배 잭팟)
 * ⑥ 매일 자동 생성되는 거지 키우기 한 줄 픽셀 일기
 * ⑦ 캠핑 쉼터 4단계 업그레이드 & 소품 터치 일일 보너스
 * ⑧ 장비 & 캠핑 쉼터 세트 시너지 효과
 */
final class AddictiveGameEngine {
    private static final String PREFS = "addictive_game_state";
    private static final NumberFormat WON = NumberFormat.getIntegerInstance(Locale.KOREA);

    // ===== ① 캠핑 쉼터 간식 놓기 =====
    record TreatDef(String id, String name, int price, int durationHours, int giftCoins,
                    boolean attractRare, float shinyRate, String desc) {}

    record ActiveTreat(TreatDef treat, long expiresAtMs, List<AnimalCatalog.Species> guests,
                       boolean giftReady, boolean giftClaimed) {
        boolean isActive(long nowMs) { return treat != null && expiresAtMs > nowMs; }
        long remainingMinutes(long nowMs) { return Math.max(0L, (expiresAtMs - nowMs + 59_999L) / 60_000L); }
    }

    static final List<TreatDef> TREATS = List.of(
            new TreatDef("treat_anchovy", "멸치 꼬치", 200, 2, 20, false, 0.08f, "바삭한 멸치! 숲속 친구 2~3마리 초대"),
            new TreatDef("treat_cheese", "치즈 케이크", 450, 3, 45, false, 0.12f, "미발견 동물 우선 방문 + 친밀도 2배"),
            new TreatDef("treat_salmon", "연어 통조림", 800, 4, 80, true, 0.18f, "중·대형 희귀 동물 유인 + 푸짐한 답례품"),
            new TreatDef("treat_gold_churu", "황금 츄르", 1400, 6, 130, true, 0.30f, "전설 동물 출현 & 반짝이(✨) 확률 3배!")
    );

    // ===== ③ 8비트 낚시터 결과 =====
    record FishingCatch(String id, String name, int coins, int xp, int colorArgb, boolean rare, String line) {}

    // ===== ⑤ 오늘의 절약 베팅 =====
    record WagerDef(String id, String title, String ruleDesc, int stakeCoins, int rewardCoins) {}

    enum WagerState { AVAILABLE, ACTIVE_ON_TRACK, ACTIVE_FAILED, CLAIMABLE_WIN, SETTLED_LOST, SETTLED_CLAIMED }

    record WagerStatus(WagerDef def, String wagerDate, WagerState state, long todaySpend, long todayCafeSpend) {}

    static final List<WagerDef> WAGERS = List.of(
            new WagerDef("no_cafe", "오늘 카페 0원 도전", "오늘 '카페' 지출 0원 유지", 30, 90),
            new WagerDef("under_15k", "오늘 15,000원 이하 도전", "오늘 총지출 15,000원 이하 유지", 50, 150),
            new WagerDef("no_spend", "오늘 무지출 챌린지", "오늘 총지출 0원 달성", 100, 300)
    );

    // ===== ⑦ 캠핑 쉼터 4단계 =====
    record CampTier(int level, String name, int requiredItems, String bonusDesc) {}

    static final List<CampTier> CAMP_TIERS = List.of(
            new CampTier(1, "풀밭 야영지", 0, "아늑한 기본 숲속 야영지"),
            new CampTier(2, "통나무 오두막", 3, "따뜻한 지붕 불빛 · 답례품 +10%"),
            new CampTier(3, "별빛 글램핑장", 6, "은하수 야경 · 희귀 동물 방문율 UP"),
            new CampTier(4, "구름 위 캐슬", 10, "황금 왕국 야영지 · 모든 쉼터 보상 +25%")
    );

    // ===== ⑧ 세트 시너지 =====
    record SetSynergy(String id, String name, List<String> requiredItemIds, boolean isCampSet,
                      String effectLabel, float coinMultiplier, float xpMultiplier, float rareBonus) {}

    static final List<SetSynergy> SYNERGIES = List.of(
            new SetSynergy("syn_explorer", "탐험가 풀세트",
                    List.of("hat_explorer", "pack_berry", "scarf_moss"), false,
                    "코인 획득 +5.0% · 황금 발자국 오라", 1.05f, 1.0f, 0f),
            new SetSynergy("syn_picnic", "감성 피크닉 세트",
                    List.of("hat_straw", "pack_sky", "scarf_flower"), false,
                    "경험치 획득 +6.0% · 꽃잎 산들바람", 1.0f, 1.06f, 0f),
            new SetSynergy("syn_fire", "불멍 감성 세트",
                    List.of("camp_fire", "camp_chair", "camp_coffee"), true,
                    "쉼터 희귀 동물 방문 확률 +15.0%", 1.0f, 1.0f, 0.15f),
            new SetSynergy("syn_star", "별빛 힐링 세트",
                    List.of("camp_telescope", "camp_garland", "camp_lantern"), true,
                    "간식 답례품·소품 보너스 +8.0%", 1.08f, 1.0f, 0.05f),
            new SetSynergy("syn_luxury", "럭셔리 캣캠프 세트",
                    List.of("camp_caravan", "camp_tower", "camp_hammock"), true,
                    "모든 캠프 체험 보상 +6.0% · 단짝 친밀도 UP", 1.06f, 1.04f, 0.08f)
    );

    private AddictiveGameEngine() {}

    static TreatDef treatById(String id) {
        if (id == null) return null;
        for (TreatDef t : TREATS) if (t.id().equals(id)) return t;
        return null;
    }

    static WagerDef wagerById(String id) {
        if (id == null) return null;
        for (WagerDef w : WAGERS) if (w.id().equals(id)) return w;
        return null;
    }

    // =========================================================================
    // ① 캠핑 쉼터 간식 놓기 & 희귀 동물 유인
    // =========================================================================

    static ActiveTreat currentTreat(Context context, long nowMs) {
        if (context == null) return new ActiveTreat(null, 0L, List.of(), false, false);
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = p.getString("treat_id", "");
        TreatDef def = treatById(id);
        long placedAt = p.getLong("treat_placed_at", 0L);
        long expiresAt = p.getLong("treat_expires_at", 0L);
        boolean claimed = p.getBoolean("treat_gift_claimed", false);
        if (def == null || expiresAt <= 0L) {
            return new ActiveTreat(null, 0L, List.of(), false, false);
        }
        List<AnimalCatalog.Species> guests = new ArrayList<>();
        String rawGuests = p.getString("treat_guests", "");
        if (!rawGuests.isBlank()) {
            for (String gId : rawGuests.split(",")) {
                if (!gId.isBlank()) guests.add(AnimalCatalog.findById(gId.trim()));
            }
        }
        // 간식 배치 1분 후(또는 만료 시) 답례품 상자 수령 가능! (즉시 즐기는 재미 + 재방문 보상)
        boolean ready = !claimed && (nowMs >= placedAt + 60_000L || nowMs >= expiresAt);
        return new ActiveTreat(def, expiresAt, guests, ready, claimed);
    }

    static ActiveTreat placeTreat(Context context, String treatId, int unlockedWorldMax, boolean hasFireSynergy) {
        TreatDef def = treatById(treatId);
        if (context == null || def == null) return null;
        if (!SsmGameEngine.spendCoins(context, def.price())) return null;

        long now = System.currentTimeMillis();
        long expires = now + def.durationHours() * 3_600_000L;
        Random rng = new Random(now ^ treatId.hashCode());
        Set<String> discovered = AdventureDex.discoveredIds(context);

        int maxWorld = Math.max(0, Math.min(SsmGameEngine.WORLDS.size() - 1, unlockedWorldMax + (def.attractRare() ? 2 : 0)));
        List<AnimalCatalog.Species> candidates = new ArrayList<>();
        List<AnimalCatalog.Species> rarePool = new ArrayList<>();
        List<AnimalCatalog.Species> undiscPool = new ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.ALL) {
            if (sp.worldIndex() <= maxWorld) {
                candidates.add(sp);
                if (!discovered.contains(sp.dexId())) undiscPool.add(sp);
                int idxInWorld = AnimalCatalog.byWorld(sp.worldIndex()).indexOf(sp);
                if (idxInWorld >= 7 || sp.sizeTier() == AnimalCatalog.SizeTier.LARGE
                        || sp.sizeTier() == AnimalCatalog.SizeTier.GIANT) {
                    rarePool.add(sp);
                }
            }
        }

        List<AnimalCatalog.Species> guests = new ArrayList<>();
        Set<String> used = new LinkedHashSet<>();
        int count = 3;
        float rareChance = (def.attractRare() ? 0.65f : 0.25f) + (hasFireSynergy ? 0.25f : 0f);
        for (int i = 0; i < count; i++) {
            AnimalCatalog.Species pick = null;
            // 황금 츄르 배치 시 첫 슬롯에 8% 확률로 👑 4대 전설의 성수 초대! (전설 희귀도 유지)
            if (i == 0 && "treat_gold_churu".equals(def.id()) && rng.nextFloat() < 0.08f) {
                pick = AnimalCatalog.LEGENDARY_FOUR.get(rng.nextInt(AnimalCatalog.LEGENDARY_FOUR.size()));
                AdventureDex.recordDiscovery(context, "wonder_MYTHIC_APPEAR");
            } else if (i == 0 && !undiscPool.isEmpty() && !"treat_anchovy".equals(def.id()) && rng.nextFloat() < 0.50f) {
                pick = undiscPool.get(rng.nextInt(undiscPool.size()));
            } else if (rng.nextFloat() < rareChance * 0.55f && !rarePool.isEmpty()) {
                pick = rarePool.get(rng.nextInt(rarePool.size()));
            }
            if (pick == null && !candidates.isEmpty()) {
                pick = candidates.get(rng.nextInt(candidates.size()));
            }
            if (pick != null && used.add(pick.id())) {
                guests.add(pick);
                AdventureDex.recordDiscovery(context, pick.dexId());
                boolean isShiny = pick.isMythic() || rng.nextFloat() < def.shinyRate();
                recordAnimalEncounter(context, pick.id(), isShiny, "treat_cheese".equals(def.id()) ? 2 : 1);
            }
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < guests.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(guests.get(i).id());
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("treat_id", def.id())
                .putLong("treat_placed_at", now)
                .putLong("treat_expires_at", expires)
                .putString("treat_guests", sb.toString())
                .putBoolean("treat_gift_claimed", false)
                .apply();
        return currentTreat(context, now);
    }

    static int claimTreatGift(Context context, int campTierLevel, float campBonusMult) {
        if (context == null) return 0;
        long now = System.currentTimeMillis();
        ActiveTreat active = currentTreat(context, now);
        if (active.treat() == null || active.giftClaimed() || !active.giftReady()) return 0;
        float tierMult = campTierLevel >= 4 ? 1.25f : (campTierLevel >= 2 ? 1.10f : 1.0f);
        int coins = Math.max(6, Math.round(active.treat().giftCoins() * 0.65f * tierMult * Math.max(1f, campBonusMult)));
        int xp = 10 + active.treat().durationHours() * 2;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("treat_gift_claimed", true).apply();
        SsmGameEngine.grantReward(context, "treat_gift:" + active.expiresAtMs(), "treat_gift",
                xp, coins, LocalDate.now().toString());
        return coins;
    }

    // =========================================================================
    // ② 동물 친밀도 (♥1 ~ ♥5) & 반짝이 (이로치 ✨)
    // =========================================================================

    static int affinityCount(Context context, String speciesId) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return 0;
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("aff_" + speciesId, 0);
    }

    static int affinityLevelFromCount(int count) {
        if (count >= 15) return 5;
        if (count >= 10) return 4;
        if (count >= 6) return 3;
        if (count >= 3) return 2;
        if (count >= 1) return 1;
        return 0;
    }

    static int affinityLevel(Context context, String speciesId) {
        return affinityLevelFromCount(affinityCount(context, speciesId));
    }

    static int partnerBuffMultiplier(Context context, String speciesId) {
        return affinityLevel(context, speciesId) >= 3 ? 2 : 1;
    }

    static boolean isShinyFound(Context context, String speciesId) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return false;
        Set<String> set = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet("shiny_animals", null);
        return set != null && set.contains(speciesId);
    }

    static int shinyCount(Context context) {
        if (context == null) return 0;
        Set<String> set = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet("shiny_animals", null);
        return set == null ? 0 : set.size();
    }

    /** 만남/간식/쓰다듬기 기록 -> 친밀도 상승 + 반짝이 첫 발견 시 보너스 지급. */
    static boolean recordAnimalEncounter(Context context, String speciesId, boolean shiny, int delta) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return false;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int cur = p.getInt("aff_" + speciesId, 0);
        int next = Math.min(999, cur + Math.max(1, delta));
        SharedPreferences.Editor ed = p.edit().putInt("aff_" + speciesId, next);
        boolean firstShiny = false;
        if (shiny) {
            Set<String> set = p.getStringSet("shiny_animals", null);
            Set<String> copy = set == null ? new LinkedHashSet<>() : new LinkedHashSet<>(set);
            if (copy.add(speciesId)) {
                firstShiny = true;
                ed.putStringSet("shiny_animals", copy);
            }
        }
        ed.apply();
        // Wild encounters, snacks and hatching grant affinity only.
        // Star shards are granted exclusively by GachaEngine.
        if (firstShiny) {
            SsmGameEngine.grantReward(context, "shiny_ani:" + speciesId, "shiny_animal",
                    15, 12, LocalDate.now().toString());
        }
        return firstShiny;
    }

    // =========================================================================
    // ③ 영수증 티켓 8비트 낚시터
    // =========================================================================

    static int availableFishingTickets(Context context, LocalDate today) {
        if (context == null || today == null) return 0;
        long start = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        int txCount = 0;
        try (TransactionDb db = new TransactionDb(context)) {
            txCount = db.getTransactions(start, end, null, null, null, 20).size();
        } catch (RuntimeException ignored) { }
        // 기본 무료 출석 티켓 2장 + 오늘 거래 1건당 1장 (하루 최대 6장)
        int earned = Math.min(6, 2 + txCount);
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int used = p.getInt("fish_used_" + today, 0);
        return Math.max(0, earned - used);
    }

    static boolean consumeFishingTicket(Context context, LocalDate today) {
        if (availableFishingTickets(context, today) <= 0) return false;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = "fish_used_" + today;
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply();
        return true;
    }

    static FishingCatch rollFishingCatch(boolean perfectTiming, Random rng) {
        float r = rng.nextFloat();
        if (perfectTiming) {
            if (r < 0.12f) return new FishingCatch("gold_carp", "전설의 황금 잉어", 32, 20, 0xfff8d55c, true, "대박!! 황금 잉어를 낚았다냥!");
            if (r < 0.36f) return new FishingCatch("chest", "가라앉은 보물 상자", 20, 12, 0xffe89643, true, "반짝이는 보물 상자다냥!");
            if (r < 0.72f) return new FishingCatch("trout", "무지개 송어", 14, 8, 0xff5eb3db, false, "싱싱한 무지개 송어를 올렸다냥!");
            return new FishingCatch("silver", "은빛 붕어", 9, 6, 0xffc6d6e2, false, "팔딱팔딱 은붕어다냥!");
        } else {
            if (r < 0.08f) return new FishingCatch("trout", "무지개 송어", 12, 7, 0xff5eb3db, false, "운 좋게 무지개 송어가 걸렸다냥!");
            if (r < 0.44f) return new FishingCatch("silver", "은빛 붕어", 8, 5, 0xffc6d6e2, false, "은붕어를 낚았다냥!");
            if (r < 0.78f) return new FishingCatch("minnow", "꼬마 송사리", 5, 4, 0xff8cd69e, false, "귀여운 송사리다냥!");
            return new FishingCatch("boot", "낡은 고무장화", 3, 2, 0xff8b6c50, false, "장화가 낚였지만 안에서 3●이 나왔다냥!");
        }
    }

    static void grantFishingCatch(Context context, FishingCatch caught, float coinMult) {
        if (context == null || caught == null) return;
        int coins = Math.max(1, Math.round(caught.coins() * Math.max(1f, coinMult)));
        String id = "fish:" + System.currentTimeMillis() + ":" + caught.id();
        SsmGameEngine.grantReward(context, id, "fishing", caught.xp(), coins, LocalDate.now().toString());
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit().putInt("fish_total_catches", p.getInt("fish_total_catches", 0) + 1).apply();
        // 낚시 보상 -> 요리 재료(황금 잉어/은붕어) & 절약 알 부화 +10% & 피버 +10% 자동 연동!
        if ("gold_carp".equals(caught.id())) {
            DopamineEngine.addIngredient(context, "gold_carp", 1);
            DopamineEngine.addEggProgress(context, 20, DopamineEngine.EggTier.SILVER);
            AdventureDex.recordDiscovery(context, "wonder_BIG_CATCH");
        } else {
            DopamineEngine.addIngredient(context, "silver_fish", 1);
            DopamineEngine.addEggProgress(context, 10, null);
        }
        DopamineEngine.addMegaFeverCharge(context, 10);
    }

    static int totalFishingCatches(Context context) {
        return context == null ? 0 : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("fish_total_catches", 0);
    }

    // =========================================================================
    // ④ 산행 점프 & 콤보 러시
    // =========================================================================

    static int bestJumpCombo(Context context) {
        return context == null ? 0 : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("best_jump_combo", 0);
    }

    /** 점프 러시 코인 획득 / 콤보 달성 기록 (하루 최대 18코인 보너스). */
    static int recordJumpRushHit(Context context, int combo, int coinsToGrant) {
        if (context == null) return 0;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int best = p.getInt("best_jump_combo", 0);
        String dayKey = "rush_coins_" + LocalDate.now();
        int todayEarned = p.getInt(dayKey, 0);
        int allowed = Math.max(0, Math.min(coinsToGrant, 18 - todayEarned));
        SharedPreferences.Editor ed = p.edit();
        if (combo > best) ed.putInt("best_jump_combo", combo);
        if (combo >= 5) AdventureDex.recordDiscovery(context, "wonder_JUMP_COMBO_5");
        if (allowed > 0) ed.putInt(dayKey, todayEarned + allowed);
        ed.apply();
        if (allowed > 0) {
            SsmGameEngine.grantReward(context, "rush:" + System.currentTimeMillis() + ":" + combo,
                    "jump_rush", allowed, allowed, LocalDate.now().toString());
        }
        return allowed;
    }

    // =========================================================================
    // ⑤ 오늘의 절약 베팅 도전장 (3배 잭팟)
    // =========================================================================

    static WagerStatus currentWagerStatus(Context context, LocalDate today) {
        if (context == null || today == null) return null;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String id = p.getString("wager_id", "");
        String dateStr = p.getString("wager_date", "");
        boolean claimed = p.getBoolean("wager_claimed", false);
        WagerDef def = wagerById(id);
        if (def == null || dateStr.isBlank()) return null;

        LocalDate wagerDate;
        try { wagerDate = LocalDate.parse(dateStr); } catch (RuntimeException e) { return null; }

        long start = wagerDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = wagerDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long spend = 0L;
        long cafeSpend = 0L;
        try (TransactionDb db = new TransactionDb(context)) {
            List<Transaction> txs = db.getTransactions(start, end, Transaction.TYPE_EXPENSE, null, null, 200);
            for (Transaction tx : txs) {
                if (tx.excluded || tx.deletedAt != 0L) continue;
                spend += tx.amount;
                if ("카페".equals(tx.category)) cafeSpend += tx.amount;
            }
        } catch (RuntimeException ignored) { }

        boolean passed = evaluateWagerRule(def.id(), spend, cafeSpend);
        if (wagerDate.isBefore(today)) {
            if (claimed) return new WagerStatus(def, dateStr, WagerState.SETTLED_CLAIMED, spend, cafeSpend);
            return new WagerStatus(def, dateStr, passed ? WagerState.CLAIMABLE_WIN : WagerState.SETTLED_LOST, spend, cafeSpend);
        } else {
            return new WagerStatus(def, dateStr, passed ? WagerState.ACTIVE_ON_TRACK : WagerState.ACTIVE_FAILED, spend, cafeSpend);
        }
    }

    static boolean evaluateWagerRule(String wagerId, long daySpend, long dayCafeSpend) {
        return switch (wagerId) {
            case "no_cafe" -> dayCafeSpend <= 0L;
            case "under_15k" -> daySpend <= 15_000L;
            case "no_spend" -> daySpend <= 0L;
            default -> false;
        };
    }

    static boolean placeWager(Context context, String wagerId, LocalDate today) {
        WagerDef def = wagerById(wagerId);
        if (context == null || def == null || today == null) return false;
        WagerStatus existing = currentWagerStatus(context, today);
        if (existing != null && (existing.state() == WagerState.ACTIVE_ON_TRACK
                || existing.state() == WagerState.CLAIMABLE_WIN)) {
            return false;
        }
        if (!SsmGameEngine.spendCoins(context, def.stakeCoins())) return false;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("wager_id", def.id())
                .putString("wager_date", today.toString())
                .putBoolean("wager_claimed", false)
                .apply();
        return true;
    }

    static int claimWagerJackpot(Context context, LocalDate today) {
        WagerStatus st = currentWagerStatus(context, today);
        if (st == null || st.state() != WagerState.CLAIMABLE_WIN) return 0;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("wager_claimed", true).apply();
        SsmGameEngine.grantReward(context, "wager_win:" + st.wagerDate() + ":" + st.def().id(),
                "wager_win", 35, st.def().rewardCoins(), st.wagerDate());
        return st.def().rewardCoins();
    }

    static void clearSettledWager(Context context) {
        if (context == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove("wager_id").remove("wager_date").remove("wager_claimed").apply();
    }

    // =========================================================================
    // ⑥ 매일 자동 생성 '거지 키우기 한 줄 픽셀 일기'
    // =========================================================================

    static String generateDailyDiary(LocalDate date, List<Transaction> dayTxs, String partnerName, boolean hideAmounts) {
        if (date == null) return "오늘도 거지 키우기와 함께 평화로운 산행이었다냥!";
        long totalExpense = 0L;
        Transaction topTx = null;
        int expenseCount = 0;
        if (dayTxs != null) {
            for (Transaction tx : dayTxs) {
                if (tx.excluded || tx.deletedAt != 0L) continue;
                if (Transaction.TYPE_EXPENSE.equals(tx.kind)) {
                    totalExpense += tx.amount;
                    expenseCount++;
                    if (topTx == null || tx.amount > topTx.amount) topTx = tx;
                }
            }
        }
        String buddy = (partnerName != null && !partnerName.isBlank()) ? (partnerName + "와(과) ") : "";
        String dateLabel = String.format(Locale.KOREA, "%d월 %d일", date.getMonthValue(), date.getDayOfMonth());
        if (expenseCount == 0 || totalExpense <= 0L) {
            String[] noSpendLines = {
                    "%s · %s완벽한 무지출 달성! 발걸음이 깃털처럼 가벼워서 날아갈 뻔했다냥!",
                    "%s · %s지갑을 꼭 지켜낸 날! 황금 돼지저금통이 반짝반짝 춤을 췄다냥!",
                    "%s · %s0원 산행 성공! 오늘 아낀 돈으로 쉼터 간식 하나 사줄까냥?"
            };
            return String.format(Locale.KOREA, noSpendLines[Math.abs(date.getDayOfYear()) % noSpendLines.length],
                    dateLabel, buddy);
        }
        String merchant = topTx != null && topTx.merchant != null && !topTx.merchant.isBlank()
                ? topTx.merchant : "상점";
        String amtText = hideAmounts ? "소중한 소비" : (WON.format(totalExpense) + "원");
        if (totalExpense <= 15_000L) {
            return String.format(Locale.KOREA,
                    "%s · %s에서 알뜰하게 %s! %s산들바람 맞으며 여유롭게 산책했다냥!",
                    dateLabel, merchant, amtText, buddy);
        } else if (totalExpense <= 45_000L) {
            return String.format(Locale.KOREA,
                    "%s · %s 등 %d건(%s) 기록! %s언덕을 힘차게 넘으며 코인을 챙겼다냥!",
                    dateLabel, merchant, expenseCount, amtText, buddy);
        } else {
            return String.format(Locale.KOREA,
                    "%s · %s에서 큰맘 먹고 %s! 언덕은 조금 가팔랐지만 내일은 더 가볍게 걷자냥!",
                    dateLabel, merchant, amtText);
        }
    }

    // =========================================================================
    // ⑦ 캠핑 쉼터 4단계 업그레이드 & 소품 터치 보너스
    // =========================================================================

    static CampTier campTierForOwnedCount(int ownedCampItems) {
        CampTier best = CAMP_TIERS.get(0);
        for (CampTier t : CAMP_TIERS) {
            if (ownedCampItems >= t.requiredItems()) best = t;
        }
        return best;
    }

    static int ownedCampItemCount(Set<String> ownedItems) {
        if (ownedItems == null) return 0;
        int c = 0;
        for (SsmGameEngine.ShopItem item : SsmGameEngine.SHOP) {
            if (SsmGameEngine.SLOT_CAMP.equals(item.slot()) && ownedItems.contains(item.id())) c++;
        }
        return c;
    }

    /** 소품 터치 시 하루 1회 소소한 보너스 코인 지급 + 감성 대사 반환. */
    static String interactCampProp(Context context, String propId, float bonusMult) {
        String flavor = switch (propId) {
            case "camp_fire" -> "모닥불에 마시멜로를 노릇노릇 구웠다냥!";
            case "camp_telescope" -> "망원경으로 별똥별을 보고 절약 소원을 빌었다냥!";
            case "camp_tower" -> "원목 캣타워 꼭대기로 폴짝 뛰어올랐다냥!";
            case "camp_guitar" -> "통기타로 포근한 8비트 숲속 멜로디를 연주했다냥!";
            case "camp_coffee" -> "따뜻한 드립 커피 향기에 기분이 노곤노곤해졌다냥!";
            case "camp_pond" -> "연못 속에서 금빛 송사리가 폴짝 뛰어올랐다냥!";
            case "camp_caravan" -> "미니 캠핑카 창문 너머로 다음 여행지를 꿈꾼다냥!";
            case "camp_onsen" -> "뜨끈한 노천 온천에서 산행 피로가 사르르 풀렸다냥!";
            case "camp_balloon" -> "무지개 미니 열기구를 타고 하늘 구경을 했다냥!";
            case "camp_fountain" -> "별빛 분수대에 절약 동전을 던져 소원을 빌었다냥!";
            default -> "캠핑 쉼터에서 포근하게 쉬고 있다냥!";
        };
        if (context == null) return flavor;
        String key = "prop_tap_" + LocalDate.now() + "_" + propId;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!p.getBoolean(key, false)) {
            p.edit().putBoolean(key, true).apply();
            int base = ("camp_telescope".equals(propId) || "camp_caravan".equals(propId)) ? 5 : 3;
            int coins = Math.max(1, Math.round(base * Math.max(1f, bonusMult)));
            SsmGameEngine.grantReward(context, key, "camp_prop_tap", 4, coins, LocalDate.now().toString());
            return flavor + " (+" + coins + "●)";
        }
        return flavor;
    }

    // =========================================================================
    // ⑧ 장비 & 쉼터 세트 시너지
    // =========================================================================

    static List<SetSynergy> activeSynergies(SsmGameEngine.PlayerProfile profile, Set<String> placedCamp) {
        List<SetSynergy> out = new ArrayList<>();
        if (profile == null) return out;
        Set<String> equipped = new LinkedHashSet<>();
        if (profile.equippedHat() != null) equipped.add(profile.equippedHat());
        if (profile.equippedScarf() != null) equipped.add(profile.equippedScarf());
        if (profile.equippedPack() != null) equipped.add(profile.equippedPack());
        for (SetSynergy syn : SYNERGIES) {
            Set<String> source = syn.isCampSet() ? placedCamp : equipped;
            if (source != null && source.containsAll(syn.requiredItemIds())) {
                out.add(syn);
            }
        }
        return out;
    }

    static float totalCoinMultiplier(SsmGameEngine.PlayerProfile profile, Set<String> placedCamp) {
        float m = 1.0f;
        for (SetSynergy s : activeSynergies(profile, placedCamp)) {
            if (!s.isCampSet()) m *= s.coinMultiplier();
        }
        return m;
    }

    static float totalCampRewardMultiplier(SsmGameEngine.PlayerProfile profile, Set<String> placedCamp) {
        float m = 1.0f;
        for (SetSynergy s : activeSynergies(profile, placedCamp)) {
            if (s.isCampSet()) m *= s.coinMultiplier();
        }
        return m;
    }

    static boolean hasFireSet(SsmGameEngine.PlayerProfile profile, Set<String> placedCamp) {
        for (SetSynergy s : activeSynergies(profile, placedCamp)) {
            if ("syn_fire".equals(s.id())) return true;
        }
        return false;
    }

    // =========================================================================
    // 암호화 백업 JSON 직렬화 / 복원
    // =========================================================================

    static JSONObject exportJson(Context context) {
        JSONObject obj = new JSONObject();
        if (context == null) return obj;
        try {
            SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            obj.put("best_jump_combo", p.getInt("best_jump_combo", 0));
            obj.put("fish_total_catches", p.getInt("fish_total_catches", 0));
            JSONArray shinies = new JSONArray();
            Set<String> sSet = p.getStringSet("shiny_animals", null);
            if (sSet != null) for (String s : sSet) shinies.put(s);
            obj.put("shiny_animals", shinies);
            JSONObject aff = new JSONObject();
            for (AnimalCatalog.Species sp : AnimalCatalog.ALL) {
                int cnt = p.getInt("aff_" + sp.id(), 0);
                if (cnt > 0) aff.put(sp.id(), cnt);
            }
            obj.put("affinities", aff);
        } catch (Exception ignored) { }
        return obj;
    }

    static void importJson(Context context, JSONObject obj) {
        if (context == null || obj == null) return;
        try {
            SharedPreferences.Editor ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
            if (obj.has("best_jump_combo")) ed.putInt("best_jump_combo", obj.optInt("best_jump_combo", 0));
            if (obj.has("fish_total_catches")) ed.putInt("fish_total_catches", obj.optInt("fish_total_catches", 0));
            JSONArray shinies = obj.optJSONArray("shiny_animals");
            if (shinies != null) {
                Set<String> sSet = new LinkedHashSet<>();
                for (int i = 0; i < shinies.length(); i++) sSet.add(shinies.optString(i));
                ed.putStringSet("shiny_animals", sSet);
            }
            JSONObject aff = obj.optJSONObject("affinities");
            if (aff != null) {
                Iterator<String> it = aff.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    ed.putInt("aff_" + k, aff.optInt(k, 0));
                }
            }
            ed.apply();
        } catch (Exception ignored) { }
    }
}
