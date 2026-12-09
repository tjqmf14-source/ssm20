package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 지출냥이 월드 모험 확장 시스템 엔진:
 * - ② 발견한 100종 동물 중 베스트 파트너 1마리 동행 & 패시브 버프
 * - ③ 주간 소비 보스전 미니 챌린지 (HP 100 · 토벌 시 +50 코인 · +40 XP)
 * - ⑤ 보물지도 조각 3장 수집 -> 30초 황금 보물섬 피버 타임
 * - ⑥ 월간 소비 성격 칭호 배지 자동 분석
 */
final class WorldAdventureEngine {
    private static final String PREFS = "world_adventure_state";
    private static final String KEY_PARTNER_ID = "partner_species_id";
    private static final String KEY_MAP_PIECES = "treasure_map_pieces";
    private static final String KEY_BOSS_WEEK = "boss_week_key";
    private static final String KEY_BOSS_DMG = "boss_week_damage";
    private static final String KEY_BOSS_CLAIMED = "boss_week_claimed";
    private static final String KEY_CAMP_HIDDEN = "camp_hidden_ids";
    private static final String KEY_CHECKIN_DATE = "checkin_last_date";
    private static final String KEY_CHECKIN_STREAK = "checkin_streak";
    private static final String KEY_MILESTONES_CLAIMED = "dex_milestones_claimed";
    static final int BOSS_MAX_HP = 100;
    static final int MAP_PIECES_TARGET = 3;

    record CheckInResult(boolean checkedInNow, int streakDays, boolean weeklyBonus, int xpAwarded, int coinsAwarded) {}

    record DexMilestone(int requiredAnimals, int xpReward, int coinReward, String label) {}

    static final List<DexMilestone> DEX_MILESTONES = List.of(
            new DexMilestone(10, 50, 30, "동물 10종 발견"),
            new DexMilestone(25, 100, 60, "동물 25종 발견"),
            new DexMilestone(50, 180, 120, "동물 50종 발견"),
            new DexMilestone(75, 250, 180, "동물 75종 발견"),
            new DexMilestone(100, 400, 300, "100종 완전 정복!")
    );

    record WeeklyBoss(
            String weekKey,
            String name,
            String category,
            int currentHp,
            int maxHp,
            boolean defeated,
            boolean claimed
    ) {}

    private WorldAdventureEngine() {}

    // ===== ② 베스트 파트너 동물 동행 =====

    static String selectedPartnerId(Context context) {
        if (context == null) return "";
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PARTNER_ID, "");
    }

    static AnimalCatalog.Species selectedPartner(Context context) {
        String id = selectedPartnerId(context);
        if (id.isEmpty()) return null;
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (sp.id().equals(id)) return sp;
        }
        return null;
    }

    static void setSelectedPartner(Context context, String speciesId) {
        if (context == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PARTNER_ID, speciesId == null ? "" : speciesId).apply();
    }

    static String partnerBuffLabel(AnimalCatalog.Species sp) {
        if (sp == null) return "";
        if (sp.isMythic()) return AnimalCatalog.mythicGuardianHint(sp);
        if (sp.worldIndex() <= 2) return "길 위 보물 +1 코인";
        if (sp.worldIndex() <= 5) return "유혹 상인 격퇴 +1 코인";
        if (sp.worldIndex() <= 7) return "돼지저금통 저금 +1 코인";
        return "보물지도 조각 발견율 UP";
    }

    static String partnerBuffLabel(Context context, AnimalCatalog.Species sp) {
        if (sp == null) return "";
        if (sp.isMythic()) return "👑 " + AnimalCatalog.mythicGuardianHint(sp);
        int mult = AddictiveGameEngine.partnerBuffMultiplier(context, sp.id());
        if (mult <= 1) return partnerBuffLabel(sp);
        if (sp.worldIndex() <= 2) return "길 위 보물 +2 코인 (♥3 강화!)";
        if (sp.worldIndex() <= 5) return "유혹 상인 격퇴 +2 코인 (♥3 강화!)";
        if (sp.worldIndex() <= 7) return "돼지저금통 저금 +2 코인 (♥3 강화!)";
        return "보물지도 조각 발견율 2배 (♥3 강화!)";
    }

    /** 캠핑 쉼터에 놀러 올 동물 친구 최대 3마리 선택 (활성 간식 손님 최우선!). */
    static List<AnimalCatalog.Species> pickCampVisitors(Context context) {
        List<AnimalCatalog.Species> found = new ArrayList<>();
        if (context == null) return found;
        AddictiveGameEngine.ActiveTreat activeTreat = AddictiveGameEngine.currentTreat(context, System.currentTimeMillis());
        if (activeTreat.isActive(System.currentTimeMillis()) && !activeTreat.guests().isEmpty()) {
            for (AnimalCatalog.Species g : activeTreat.guests()) {
                if (found.size() >= 3) break;
                found.add(g);
            }
            return found;
        }
        Set<String> ids = AdventureDex.discoveredIds(context);
        AnimalCatalog.Species partner = selectedPartner(context);
        if (partner != null && ids.contains(partner.dexId())) {
            found.add(partner);
        }
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) {
            if (found.size() >= 3) break;
            if (ids.contains(sp.dexId()) && (partner == null || !partner.id().equals(sp.id()))) {
                found.add(sp);
            }
        }
        return found;
    }

    // ===== ③ 주간 소비 보스전 =====

    static String weekKey(LocalDate today) {
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return monday.toString();
    }

    static String bossNameForCategory(String topCategory) {
        if (topCategory == null) return "지출 안개 거인";
        return switch (topCategory) {
            case "식비" -> "야식 치킨 골렘";
            case "카페" -> "에스프레소 마왕";
            case "쇼핑" -> "충동 택배 괴수";
            case "구독" -> "자동결제 문어";
            case "교통" -> "질주 택시 기사";
            default -> "지출 안개 거인";
        };
    }

    static WeeklyBoss loadWeeklyBoss(Context context, String topCategory, LocalDate today) {
        String wk = weekKey(today);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int dmg = wk.equals(prefs.getString(KEY_BOSS_WEEK, "")) ? prefs.getInt(KEY_BOSS_DMG, 0) : 0;
        boolean claimed = wk.equals(prefs.getString(KEY_BOSS_WEEK, "")) && prefs.getBoolean(KEY_BOSS_CLAIMED, false);
        int hp = Math.max(0, BOSS_MAX_HP - dmg);
        String cat = (topCategory == null || topCategory.isBlank()) ? "기타" : topCategory;
        return new WeeklyBoss(wk, bossNameForCategory(cat), cat, hp, BOSS_MAX_HP, hp <= 0, claimed);
    }

    /** 절약 행동(유혹 상인 격퇴·보물 획득·월드 기믹 등)으로 주간 보스에게 데미지! */
    static boolean dealBossDamage(Context context, int damage, LocalDate today) {
        if (context == null || damage <= 0) return false;
        String wk = weekKey(today);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean sameWeek = wk.equals(prefs.getString(KEY_BOSS_WEEK, ""));
        int prev = sameWeek ? prefs.getInt(KEY_BOSS_DMG, 0) : 0;
        boolean claimed = sameWeek && prefs.getBoolean(KEY_BOSS_CLAIMED, false);
        int next = Math.min(BOSS_MAX_HP, prev + damage);
        prefs.edit()
                .putString(KEY_BOSS_WEEK, wk)
                .putInt(KEY_BOSS_DMG, next)
                .putBoolean(KEY_BOSS_CLAIMED, claimed)
                .apply();
        return prev < BOSS_MAX_HP && next >= BOSS_MAX_HP;
    }

    static boolean claimWeeklyBossReward(Context context, LocalDate today) {
        if (context == null) return false;
        String wk = weekKey(today);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!wk.equals(prefs.getString(KEY_BOSS_WEEK, ""))) return false;
        if (prefs.getInt(KEY_BOSS_DMG, 0) < BOSS_MAX_HP) return false;
        if (prefs.getBoolean(KEY_BOSS_CLAIMED, false)) return false;
        prefs.edit().putBoolean(KEY_BOSS_CLAIMED, true).apply();
        SsmGameEngine.GrantResult res = SsmGameEngine.grantReward(
                context, "weekly_boss:" + wk, "weekly_boss", 40, 50, today.toString());
        return res.granted();
    }

    // ===== ⑤ 보물지도 조각 (3/3 -> 황금 보물섬 피버) =====

    static int mapPieces(Context context) {
        if (context == null) return 0;
        return Math.max(0, Math.min(MAP_PIECES_TARGET,
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_MAP_PIECES, 0)));
    }

    /** 지도 조각 1장 추가. 3장에 도달하면 조각을 리셋하고 true(피버 발동!) 반환. */
    static boolean collectMapPiece(Context context) {
        if (context == null) return false;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int next = prefs.getInt(KEY_MAP_PIECES, 0) + 1;
        if (next >= MAP_PIECES_TARGET) {
            prefs.edit().putInt(KEY_MAP_PIECES, 0).apply();
            SsmGameEngine.grantReward(context, "map_fever:" + System.currentTimeMillis() / 10_000L,
                    "map_fever", 15, 12, LocalDate.now().toString());
            return true;
        }
        prefs.edit().putInt(KEY_MAP_PIECES, next).apply();
        return false;
    }

    // ===== ⑥ 월간 소비 성격 칭호 자동 분석 =====

    static String computeMonthlyTitle(List<TransactionDb.CategoryTotal> categories,
                                      long totalExpense, long budget, int txCount, int discoveredAnimals) {
        if (discoveredAnimals >= 50) return "숲속의 친구왕";
        if (budget > 0L && totalExpense > 0L && totalExpense <= budget * 70L / 100L) {
            return "전설의 구두쇠냥";
        }
        if (categories != null && !categories.isEmpty() && totalExpense > 0L) {
            long cafe = 0L, food = 0L, shop = 0L;
            for (TransactionDb.CategoryTotal ct : categories) {
                if ("카페".equals(ct.name())) cafe += Math.max(0L, ct.amount());
                else if ("식비".equals(ct.name())) food += Math.max(0L, ct.amount());
                else if ("쇼핑".equals(ct.name())) shop += Math.max(0L, ct.amount());
            }
            if (cafe * 100L >= totalExpense * 25L) return "카페인 탐험가";
            if (food * 100L >= totalExpense * 40L) return "미식 산행가";
            if (shop * 100L >= totalExpense * 30L) return "택배 수집가";
        }
        if (txCount >= 10 && (budget <= 0L || totalExpense <= budget)) return "계획형 등산가";
        return "초보 산행냥";
    }

    // ===== ④ 캠핑 쉼터 13종 개별 배치 ON/OFF 관리 =====

    /** 보유한 캠핑 아이템 중 사용자가 숨김 처리하지 않은(배치 ON) 아이템 집합 반환. */
    static Set<String> placedCampItems(Context context, Set<String> ownedItems) {
        java.util.LinkedHashSet<String> placed = new java.util.LinkedHashSet<>();
        if (ownedItems == null || ownedItems.isEmpty()) return placed;
        Set<String> hidden = hiddenCampIds(context);
        for (String id : ownedItems) {
            if (id != null && id.startsWith("camp_") && !hidden.contains(id)) {
                placed.add(id);
            }
        }
        return placed;
    }

    static boolean isCampItemPlaced(Context context, Set<String> ownedItems, String itemId) {
        return ownedItems != null && ownedItems.contains(itemId) && !hiddenCampIds(context).contains(itemId);
    }

    static boolean toggleCampItemPlaced(Context context, String itemId) {
        if (context == null || itemId == null || itemId.isEmpty()) return false;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> hidden = hiddenCampIds(context);
        boolean nowPlaced;
        if (hidden.contains(itemId)) {
            hidden.remove(itemId);
            nowPlaced = true;
        } else {
            hidden.add(itemId);
            nowPlaced = false;
        }
        prefs.edit().putStringSet(KEY_CAMP_HIDDEN, hidden).apply();
        return nowPlaced;
    }

    static void setCampItemPlaced(Context context, String itemId, boolean placed) {
        if (context == null || itemId == null || itemId.isEmpty()) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> hidden = hiddenCampIds(context);
        if (placed) hidden.remove(itemId);
        else hidden.add(itemId);
        prefs.edit().putStringSet(KEY_CAMP_HIDDEN, hidden).apply();
    }

    private static Set<String> hiddenCampIds(Context context) {
        if (context == null) return new java.util.LinkedHashSet<>();
        Set<String> saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY_CAMP_HIDDEN, null);
        return saved == null ? new java.util.LinkedHashSet<>() : new java.util.LinkedHashSet<>(saved);
    }

    static android.graphics.Bitmap campItemPreview(String itemId) {
        if (itemId == null) return PixelCatSprites.tent();
        return switch (itemId) {
            case "camp_lantern" -> PixelCatSprites.campLantern(0);
            case "camp_garland" -> PixelCatSprites.campGarlandIcon();
            case "camp_chair" -> PixelCatSprites.campChair();
            case "camp_coffee" -> PixelCatSprites.campCoffeeTable(0);
            case "camp_guitar" -> PixelCatSprites.campGuitar();
            case "camp_hammock" -> PixelCatSprites.campHammock();
            case "camp_pond" -> PixelCatSprites.campPond(0);
            case "camp_picnic" -> PixelCatSprites.campPicnicMat();
            case "camp_telescope" -> PixelCatSprites.campTelescope();
            case "camp_tower" -> PixelCatSprites.campCatTower();
            case "camp_fire" -> PixelCatSprites.campfire(0);
            case "camp_caravan" -> PixelCatSprites.campCaravan();
            case "camp_onsen" -> PixelCatSprites.campOnsen(0);
            case "camp_balloon" -> PixelCatSprites.campBalloon(0);
            case "camp_fountain" -> PixelCatSprites.campFountain(0);
            default -> PixelCatSprites.tent();
        };
    }

    // ===== ⑤ 매일 출석 체크인 & 도감 마일스톤 보상 =====

    static int checkInStreak(Context context) {
        if (context == null) return 0;
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_CHECKIN_STREAK, 0);
    }

    /** 하루 1회 자동 출석 체크인 (+5 XP · +3 코인, 7일 연속마다 +20 XP · +15 코인 추가). */
    static CheckInResult performDailyCheckIn(Context context, LocalDate today) {
        if (context == null || today == null) return new CheckInResult(false, 0, false, 0, 0);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String todayStr = today.toString();
        String lastStr = prefs.getString(KEY_CHECKIN_DATE, "");
        int curStreak = prefs.getInt(KEY_CHECKIN_STREAK, 0);
        if (todayStr.equals(lastStr)) {
            return new CheckInResult(false, curStreak, false, 0, 0);
        }
        int nextStreak = today.minusDays(1).toString().equals(lastStr) ? (curStreak + 1) : 1;
        boolean weeklyBonus = (nextStreak % 7 == 0);
        int xp = 5 + (weeklyBonus ? 20 : 0);
        int coins = 3 + (weeklyBonus ? 15 : 0);
        prefs.edit()
                .putString(KEY_CHECKIN_DATE, todayStr)
                .putInt(KEY_CHECKIN_STREAK, nextStreak)
                .apply();
        SsmGameEngine.grantReward(context, "daily_checkin:" + todayStr, "daily_checkin", xp, coins, todayStr);
        return new CheckInResult(true, nextStreak, weeklyBonus, xp, coins);
    }

    static boolean isMilestoneClaimed(Context context, int requiredAnimals) {
        if (context == null) return false;
        Set<String> claimed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY_MILESTONES_CLAIMED, null);
        return claimed != null && claimed.contains(String.valueOf(requiredAnimals));
    }

    static boolean claimDexMilestone(Context context, DexMilestone m, int discoveredAnimals) {
        if (context == null || m == null || discoveredAnimals < m.requiredAnimals()) return false;
        if (isMilestoneClaimed(context, m.requiredAnimals())) return false;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> prev = prefs.getStringSet(KEY_MILESTONES_CLAIMED, null);
        Set<String> next = prev == null ? new java.util.LinkedHashSet<>() : new java.util.LinkedHashSet<>(prev);
        next.add(String.valueOf(m.requiredAnimals()));
        prefs.edit().putStringSet(KEY_MILESTONES_CLAIMED, next).apply();
        SsmGameEngine.GrantResult res = SsmGameEngine.grantReward(
                context, "dex_milestone:" + m.requiredAnimals(), "dex_milestone",
                m.xpReward(), m.coinReward(), LocalDate.now().toString());
        return res.granted();
    }

    // ===== ① 암호화 백업·복원 직렬화 지원 =====

    static String exportMetaJson(Context context) {
        org.json.JSONObject root = new org.json.JSONObject();
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            root.put("partner", prefs.getString(KEY_PARTNER_ID, ""));
            root.put("mapPieces", prefs.getInt(KEY_MAP_PIECES, 0));
            root.put("bossWeek", prefs.getString(KEY_BOSS_WEEK, ""));
            root.put("bossDmg", prefs.getInt(KEY_BOSS_DMG, 0));
            root.put("bossClaimed", prefs.getBoolean(KEY_BOSS_CLAIMED, false));
            root.put("checkinDate", prefs.getString(KEY_CHECKIN_DATE, ""));
            root.put("checkinStreak", prefs.getInt(KEY_CHECKIN_STREAK, 0));
            root.put("campHidden", new org.json.JSONArray(hiddenCampIds(context)));
            Set<String> ms = prefs.getStringSet(KEY_MILESTONES_CLAIMED, null);
            root.put("milestones", new org.json.JSONArray(ms == null ? java.util.List.of() : ms));
            root.put("dexIds", new org.json.JSONArray(AdventureDex.discoveredIds(context)));
            root.put("recurring", RecurringExpenses.exportRawJson(context));
            root.put("addictive", AddictiveGameEngine.exportJson(context));
            root.put("dopamine", DopamineEngine.exportJson(context));
        } catch (org.json.JSONException ignored) { }
        return root.toString();
    }

    static void importMetaJson(Context context, String rawJson) {
        if (context == null || rawJson == null || rawJson.isBlank()) return;
        try {
            org.json.JSONObject root = new org.json.JSONObject(rawJson);
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = prefs.edit();
            String partner = root.optString("partner", "");
            if (!partner.isEmpty()) ed.putString(KEY_PARTNER_ID, partner);
            ed.putInt(KEY_MAP_PIECES, Math.max(prefs.getInt(KEY_MAP_PIECES, 0), root.optInt("mapPieces", 0)));
            String bw = root.optString("bossWeek", "");
            if (!bw.isEmpty() && bw.equals(weekKey(LocalDate.now()))) {
                ed.putString(KEY_BOSS_WEEK, bw);
                ed.putInt(KEY_BOSS_DMG, Math.max(prefs.getInt(KEY_BOSS_DMG, 0), root.optInt("bossDmg", 0)));
                if (root.optBoolean("bossClaimed", false)) ed.putBoolean(KEY_BOSS_CLAIMED, true);
            }
            int streak = root.optInt("checkinStreak", 0);
            if (streak > prefs.getInt(KEY_CHECKIN_STREAK, 0)) {
                ed.putInt(KEY_CHECKIN_STREAK, streak);
                ed.putString(KEY_CHECKIN_DATE, root.optString("checkinDate", ""));
            }
            org.json.JSONArray campHiddenArr = root.optJSONArray("campHidden");
            if (campHiddenArr != null) {
                Set<String> hidden = new java.util.LinkedHashSet<>();
                for (int i = 0; i < campHiddenArr.length(); i++) {
                    String s = campHiddenArr.optString(i, "");
                    if (!s.isEmpty()) hidden.add(s);
                }
                ed.putStringSet(KEY_CAMP_HIDDEN, hidden);
            }
            org.json.JSONArray msArr = root.optJSONArray("milestones");
            if (msArr != null) {
                Set<String> prev = prefs.getStringSet(KEY_MILESTONES_CLAIMED, null);
                Set<String> merged = prev == null ? new java.util.LinkedHashSet<>() : new java.util.LinkedHashSet<>(prev);
                for (int i = 0; i < msArr.length(); i++) {
                    String s = msArr.optString(i, "");
                    if (!s.isEmpty()) merged.add(s);
                }
                ed.putStringSet(KEY_MILESTONES_CLAIMED, merged);
            }
            ed.apply();

            // 도감 합집합 병합 복원
            org.json.JSONArray dexArr = root.optJSONArray("dexIds");
            if (dexArr != null) {
                Set<String> mergedDex = AdventureDex.discoveredIds(context);
                for (int i = 0; i < dexArr.length(); i++) {
                    String id = dexArr.optString(i, "");
                    if (!id.isEmpty()) mergedDex.add(id);
                }
                context.getSharedPreferences("adventure_dex", Context.MODE_PRIVATE).edit()
                        .putStringSet("discovered_ids", mergedDex).apply();
            }
            // 반복 고정지출 병합 복원
            RecurringExpenses.importRawJson(context, root.optString("recurring", ""));
            // 간식·친밀도·이로치·낚시·콤보 기록 복원
            AddictiveGameEngine.importJson(context, root.optJSONObject("addictive"));
            // 알·가챠·주식·요리·스킨·트로피 복원
            DopamineEngine.importJson(context, root.optJSONObject("dopamine"));
        } catch (org.json.JSONException ignored) { }
    }
}
