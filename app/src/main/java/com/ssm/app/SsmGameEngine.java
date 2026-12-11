package com.ssm.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Persistent game progression, idempotent RewardLedger, 10 adventure worlds,
 * cosmetic shop, missions, and achievements (PRD Sections 11–17, 25).
 * Never mutates financial transaction tables.
 */
final class SsmGameEngine {
    static final String PLAYER_ID = "default";
    static final int MAX_LEVEL = 999;
    static final String SLOT_HAT = "hat";
    static final String SLOT_SCARF = "scarf";
    static final String SLOT_PACK = "pack";
    static final String SLOT_CAMP = "camp";

    record WorldDef(
            String id, String name, String subtitle, int requiredLevel,
            int skyDayTop, int skyDayBottom, int farMountain, int midMountain,
            int forestColor, int grassColor, int earthColor, String particleType
    ) {}

    record ShopItem(String id, String name, String slot, int price, String description) { public int price() { return GameData.price(id, price); } }

    record PlayerProfile(
            int level, int totalXp, int currentLevelXp, int nextLevelXp,
            int coinBalance, String selectedWorld,
            String equippedHat, String equippedScarf, String equippedPack, String equippedCamp,
            Set<String> ownedItems
    ) {}

    record MissionStatus(
            String id, String title, String detail, String rewardEventId,
            int xpReward, int coinReward, boolean completed, boolean claimed, boolean estimated
    ) {}

    record GrantResult(boolean granted, int xpAdded, int coinsAdded, int previousLevel, int newLevel,
                       String unlockedItemId) {}

    static final List<WorldDef> WORLDS = List.of(
            new WorldDef("cheese_village", "거지 키우기 마을", "평화로운 들판과 작은 집", 1,
                    0xff8fc5e0, 0xffeef6e4, 0xff8ea99a, 0xff62876d, 0xff366146, 0xff78a156, 0xff8f6c4b, "butterfly"),
            new WorldDef("green_forest", "초록숲", "깊고 푸른 전나무 숲과 햇살", 2,
                    0xff74b8c9, 0xffd7efd4, 0xff5a8a72, 0xff35634b, 0xff1e4532, 0xff49854a, 0xff6b4f3a, "leaf"),
            new WorldDef("sakura_hill", "벚꽃 언덕", "분홍빛 꽃잎이 흩날리는 언덕", 4,
                    0xffa8c2e8, 0xffffe3ec, 0xffc49bb0, 0xffa67590, 0xffe384a6, 0xff92b878, 0xff946d5b, "petal"),
            new WorldDef("mushroom_valley", "버섯 계곡", "거대 버섯과 반짝 포자의 계곡", 7,
                    0xff699eb3, 0xffe3ebd0, 0xff587d7a, 0xff395e5c, 0xff285247, 0xff539162, 0xff6e4e3d, "spore"),
            new WorldDef("blue_ridge", "푸른 능선", "시원한 바람과 높은 알프스 산맥", 12,
                    0xff5d9fd6, 0xffd6ecfa, 0xff5a85ad, 0xff3b638a, 0xff284d6b, 0xff5a9480, 0xff6b635c, "wind"),
            new WorldDef("autumn_mountain", "단풍산", "붉게 물든 가을 숲과 낙엽", 18,
                    0xff8da6cc, 0xffffdfc0, 0xffb36c4f, 0xff944830, 0xffc94c2c, 0xffd6913a, 0xff7a4a33, "autumn"),
            new WorldDef("moonlight_lake", "달빛 호수", "은빛 호수와 반딧불이의 밤", 26,
                    0xff111c36, 0xff2a486e, 0xff1f3557, 0xff172945, 0xff15303d, 0xff366664, 0xff3c3b47, "firefly"),
            new WorldDef("snow_peak", "눈꽃 설산", "새하얀 눈밭과 겨울 동물 친구들", 36,
                    0xff7eaed4, 0xffedf6fc, 0xff8aa7bf, 0xff6787a3, 0xff4a6f87, 0xfff0f8ff, 0xff728699, "snow"),
            new WorldDef("cloud_summit", "구름 위 정상", "뭉게구름 바다와 황금빛 햇살", 50,
                    0xff63a8e0, 0xfffff1cf, 0xffd9e9f5, 0xffb3cfe3, 0xff6da89c, 0xff96cfa0, 0xff9c8469, "sparkle"),
            new WorldDef("aurora_range", "오로라 산맥", "오로라가 춤추는 극지의 겨울밤", 70,
                    0xff0d1b33, 0xff1c4d57, 0xff19394f, 0xff122b3d, 0xff1c4a4a, 0xffd9f7f0, 0xff455b6b, "aurora")
    );

    static final List<ShopItem> SHOP = List.of(
            new ShopItem("scarf_moss", "작은 스카프", SLOT_SCARF, 500, "포근한 모스 그린 스카프"),
            new ShopItem("hat_beanie", "기본 비니", SLOT_HAT, 1000, "따뜻한 레드 픽셀 비니"),
            new ShopItem("hat_explorer", "등산모", SLOT_HAT, 1500, "숲속 탐험가 전용 등산모"),
            new ShopItem("pack_berry", "컬러 배낭", SLOT_PACK, 2000, "산뜻한 베리 레드 등산 배낭"),
            new ShopItem("hat_straw", "밀짚모자", SLOT_HAT, 3000, "산들바람 어울리는 밀짚모자"),
            new ShopItem("camp_lantern", "캠핑 랜턴", SLOT_CAMP, 900, "따뜻한 노란 불빛의 빈티지 랜턴"),
            new ShopItem("camp_garland", "반짝 전구 가랜드", SLOT_CAMP, 1200, "밤하늘 아래 은은하게 빛나는 알전구 줄"),
            new ShopItem("camp_chair", "접이식 캠핑 의자", SLOT_CAMP, 1400, "모닥불 옆에서 불멍하는 초록 체어"),
            new ShopItem("camp_coffee", "드립 커피 테이블", SLOT_CAMP, 1800, "김이 모락모락 나는 모닝 커피 테이블"),
            new ShopItem("camp_guitar", "통기타 & 통나무", SLOT_CAMP, 2200, "통나무에 기대어 둔 감성 통기타"),
            new ShopItem("camp_hammock", "숲속 해먹", SLOT_CAMP, 2500, "캠핑 쉼터에 흔들리는 포근한 해먹"),
            new ShopItem("camp_pond", "미니 연못 & 연꽃", SLOT_CAMP, 2800, "물결이 반짝이는 분홍 연꽃 아기 연못"),
            new ShopItem("camp_picnic", "피크닉 매트", SLOT_CAMP, 3200, "동물 친구와 간식을 나누는 체크 매트"),
            new ShopItem("camp_telescope", "별빛 천체 망원경", SLOT_CAMP, 3600, "밤하늘 별과 달을 관찰하는 황동 망원경"),
            new ShopItem("camp_tent", "작은 텐트", SLOT_CAMP, 4000, "캠핑 쉼터의 아늑한 픽셀 텐트"),
            new ShopItem("camp_tower", "원목 캣타워", SLOT_CAMP, 4500, "거지 키우기 전용 2단 원목 캣타워"),
            new ShopItem("camp_fire", "모닥불", SLOT_CAMP, 5000, "타닥타닥 타오르는 따뜻한 캠프파이어"),
            new ShopItem("camp_caravan", "미니 캠핑카", SLOT_CAMP, 6000, "쉼터 배경에 세워두는 빈티지 캠핑카"),
            new ShopItem("hat_crown", "정상의 왕관", SLOT_HAT, 8000, "전설의 거지 키우기 황금 왕관")
    );

    /** Special cat dress-up items awarded directly when opening Reward Chests. */
    static final List<ShopItem> REWARD_DROPS = List.of(
            new ShopItem("hat_leaf", "새싹 잎사귀", SLOT_HAT, 0, "리워드 보상 · 머리 위 귀여운 초록 새싹"),
            new ShopItem("hat_ribbon", "핑크 리본", SLOT_HAT, 0, "리워드 보상 · 귀 옆의 사랑스러운 핑크 리본"),
            new ShopItem("scarf_flower", "노란 꽃목걸이", SLOT_SCARF, 0, "리워드 보상 · 들판의 데이지 꽃목걸이"),
            new ShopItem("hat_beret", "화가 베레모", SLOT_HAT, 0, "리워드 보상 · 감성 가득한 밤색 베레모"),
            new ShopItem("pack_sky", "하늘 미니배낭", SLOT_PACK, 0, "리워드 보상 · 구름처럼 가벼운 하늘 미니배낭")
    );

    /** ③ 황금 캡슐 뽑기(갓챠) 전용 한정 전설 코스튬 & 캠핑 랜드마크 (7종). */
    static final List<ShopItem> GACHA_DROPS = List.of(
            new ShopItem("hat_astro", "우주 헬멧", SLOT_HAT, 0, "전설 한정 · 은하수를 걷는 투명 우주 헬멧"),
            new ShopItem("scarf_cape", "마법사 망토", SLOT_SCARF, 0, "전설 한정 · 별빛이 깃든 보랏빛 마법 망토"),
            new ShopItem("pack_wings", "천사 날개", SLOT_PACK, 0, "전설 한정 · 살랑이는 순백의 천사 날개"),
            new ShopItem("hat_shades", "황금 선글라스", SLOT_HAT, 0, "전설 한정 · 쿨한 플렉스 방어 골드 선글라스"),
            new ShopItem("camp_onsen", "노천 온천", SLOT_CAMP, 0, "전설 랜드마크 · 김이 모락모락 피어오르는 숲속 온천"),
            new ShopItem("camp_balloon", "미니 열기구", SLOT_CAMP, 0, "전설 랜드마크 · 하늘로 두둥실 떠오르는 무지개 열기구"),
            new ShopItem("camp_fountain", "별빛 분수대", SLOT_CAMP, 0, "전설 랜드마크 · 은빛 물방울이 반짝이는 석조 분수대")
    );

    private SsmGameEngine() {}

    static void ensureSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS player_profile ("
                + "player_id TEXT PRIMARY KEY NOT NULL,"
                + "level INTEGER NOT NULL DEFAULT 1,"
                + "total_xp INTEGER NOT NULL DEFAULT 0,"
                + "coin_balance INTEGER NOT NULL DEFAULT 0,"
                + "selected_world TEXT NOT NULL DEFAULT 'cheese_village',"
                + "updated_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS reward_ledger ("
                + "reward_event_id TEXT PRIMARY KEY NOT NULL,"
                + "reward_type TEXT NOT NULL,"
                + "xp_amount INTEGER NOT NULL,"
                + "coin_amount INTEGER NOT NULL,"
                + "reward_period TEXT NOT NULL,"
                + "status TEXT NOT NULL DEFAULT 'granted',"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS game_inventory ("
                + "item_id TEXT PRIMARY KEY NOT NULL,"
                + "acquired_at INTEGER NOT NULL,"
                + "source TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS game_equipped ("
                + "slot TEXT PRIMARY KEY NOT NULL,"
                + "item_id TEXT NOT NULL,"
                + "equipped_at INTEGER NOT NULL)");
        ContentValues seed = new ContentValues();
        seed.put("player_id", PLAYER_ID);
        seed.put("level", 1);
        seed.put("total_xp", 0);
        seed.put("coin_balance", 0);
        seed.put("selected_world", WORLDS.get(0).id());
        seed.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("player_profile", null, seed, SQLiteDatabase.CONFLICT_IGNORE);
    }

    /**
     * 장기 RPG 성장용 Lv.1 ~ Lv.999 묵직한 2차 곡선 XP 공식:
     * nextLevelXp(Lv) = 320 + 130*(Lv-1) + 6*(Lv-1)^2
     * (Lv.1→2: 320 XP, Lv.2→3: 456 XP, Lv.3→4: 604 XP, Lv.4→5: 764 XP, Lv.100→101: 71,996 XP)
     */
    static int xpForNextLevel(int level) {
        int safe = Math.max(1, Math.min(MAX_LEVEL, level));
        long n = safe - 1L;
        long xp = 320L + 130L * n + 6L * n * n;
        return (int) Math.min(Integer.MAX_VALUE, xp);
    }

    /** Pure multi-level-up calculation from cumulative total XP (capped at Lv.999). */
    static int[] computeLevelProgress(int totalXp) {
        long remaining = Math.max(0L, totalXp);
        int level = 1;
        while (level < MAX_LEVEL) {
            int needed = xpForNextLevel(level);
            if (remaining < needed) break;
            remaining -= needed;
            level++;
        }
        int nextNeed = xpForNextLevel(level);
        int curXp = level >= MAX_LEVEL ? nextNeed : (int) remaining;
        return new int[]{level, curXp, nextNeed};
    }

    /** Lv.1 ~ Lv.999 장기 성장 등급 칭호. */
    static String levelRankTitle(int level) {
        if (level >= MAX_LEVEL) return "👑 초월 절약신 (MAX)";
        if (level >= 700) return "🌌 은하 성수 제왕";
        if (level >= 500) return "🔥 불멸의 황금 킹";
        if (level >= 300) return "⚡ 전설의 성수 지휘관";
        if (level >= 150) return "🌟 별빛 대모험가";
        if (level >= 80)  return "🏔️ 설산 마스터";
        if (level >= 40)  return "🧭 베테랑 산행가";
        if (level >= 15)  return "🌿 숲속 탐험가";
        if (level >= 5)   return "🐾 초원 산책냥";
        return "🌱 새싹 견습냥";
    }

    /** 레벨 성장 영구 패시브 보너스: 레벨당 방치 생산 효율 +0.5% (Lv.999 시 +499%!). */
    static float levelIdleMultiplier(int level) {
        int safe = Math.max(1, Math.min(MAX_LEVEL, level));
        return 1.0f + (safe - 1) * 0.005f;
    }

    static WorldDef worldById(String id) {
        for (WorldDef world : WORLDS) {
            if (world.id().equals(id)) return world;
        }
        return WORLDS.get(0);
    }

    static ShopItem itemById(String id) {
        for (ShopItem item : SHOP) {
            if (item.id().equals(id)) return item;
        }
        for (ShopItem item : REWARD_DROPS) {
            if (item.id().equals(id)) return item;
        }
        for (ShopItem item : GACHA_DROPS) {
            if (item.id().equals(id)) return item;
        }
        return null;
    }

    static PlayerProfile loadProfile(Context context) {
        try (TransactionDb helper = new TransactionDb(context)) {
            SQLiteDatabase db = helper.getReadableDatabase();
            int totalXp = 0;
            int coins = 0;
            String world = WORLDS.get(0).id();
            try (Cursor c = db.rawQuery(
                    "SELECT total_xp, coin_balance, selected_world FROM player_profile WHERE player_id=?",
                    new String[]{PLAYER_ID})) {
                if (c.moveToFirst()) {
                    totalXp = c.getInt(0);
                    coins = c.getInt(1);
                    world = c.getString(2);
                }
            }
            int[] prog = computeLevelProgress(totalXp);
            Set<String> owned = new LinkedHashSet<>();
            try (Cursor c = db.rawQuery("SELECT item_id FROM game_inventory ORDER BY acquired_at ASC", null)) {
                while (c.moveToNext()) owned.add(c.getString(0));
            }
            Map<String, String> equipped = new LinkedHashMap<>();
            try (Cursor c = db.rawQuery("SELECT slot, item_id FROM game_equipped", null)) {
                while (c.moveToNext()) equipped.put(c.getString(0), c.getString(1));
            }
            WorldDef selected = worldById(world);
            int selIdx = AnimalCatalog.worldIndexOf(selected.id());
            if (!IdleDefenseEngine.isStageUnlocked(context, selIdx, prog[0])) {
                world = WORLDS.get(0).id();
            }
            return new PlayerProfile(
                    prog[0], totalXp, prog[1], prog[2], coins, world,
                    equipped.getOrDefault(SLOT_HAT, ""),
                    equipped.getOrDefault(SLOT_SCARF, ""),
                    equipped.getOrDefault(SLOT_PACK, ""),
                    equipped.getOrDefault(SLOT_CAMP, ""),
                    owned
            );
        }
    }

    /** Idempotent atomic reward grant via reward_ledger PRIMARY KEY (PRD 12.4). */
    static GrantResult grantReward(Context context, String eventId, String rewardType,
                                   int xpAmount, int coinAmount, String period) {
        if (eventId == null || eventId.isBlank() || (xpAmount <= 0 && coinAmount <= 0)) {
            return new GrantResult(false, 0, 0, 1, 1, "");
        }
        coinAmount = FrugalLife.coins(context,rewardType,coinAmount);
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.beginTransaction();
                try {
                    ContentValues row = new ContentValues();
                    row.put("reward_event_id", eventId);
                    row.put("reward_type", rewardType);
                    row.put("xp_amount", Math.max(0, xpAmount));
                    row.put("coin_amount", Math.max(0, coinAmount));
                    row.put("reward_period", period == null ? "" : period);
                    row.put("status", "granted");
                    row.put("created_at", System.currentTimeMillis());
                    long inserted = db.insertWithOnConflict("reward_ledger", null, row, SQLiteDatabase.CONFLICT_IGNORE);
                    if (inserted == -1L) {
                        db.setTransactionSuccessful();
                        return new GrantResult(false, 0, 0, 1, 1, "");
                    }

                    int oldXp = 0;
                    int oldCoins = 0;
                    try (Cursor c = db.rawQuery(
                            "SELECT total_xp, coin_balance FROM player_profile WHERE player_id=?",
                            new String[]{PLAYER_ID})) {
                        if (c.moveToFirst()) {
                            oldXp = c.getInt(0);
                            oldCoins = c.getInt(1);
                        }
                    }
                    int oldLevel = computeLevelProgress(oldXp)[0];
                    int newXp = oldXp + Math.max(0, xpAmount);
                    int newCoins = oldCoins + Math.max(0, coinAmount);
                    int newLevel = computeLevelProgress(newXp)[0];

                    ContentValues update = new ContentValues();
                    update.put("total_xp", newXp);
                    update.put("level", newLevel);
                    update.put("coin_balance", newCoins);
                    update.put("updated_at", System.currentTimeMillis());
                    db.update("player_profile", update, "player_id=?", new String[]{PLAYER_ID});

                    // 실제 미션 보상 상자 수령 시에만 리워드 드롭 아이템 지급! (전투 처치·출석·방치 수확 시 자동 지급 버그 수정)
                    String unlockedId = "";
                    boolean isMissionChest = "daily_review".equals(rewardType)
                            || "daily_budget".equals(rewardType)
                            || "monthly_budget".equals(rewardType)
                            || "weekly_boss".equals(rewardType)
                            || "reward_chest".equals(rewardType)
                            || "mission".equals(rewardType);
                    if (isMissionChest) {
                        Set<String> alreadyOwned = new LinkedHashSet<>();
                        try (Cursor c = db.rawQuery("SELECT item_id FROM game_inventory", null)) {
                            while (c.moveToNext()) alreadyOwned.add(c.getString(0));
                        }
                        for (ShopItem drop : REWARD_DROPS) {
                            if (!alreadyOwned.contains(drop.id())) {
                                ContentValues inv = new ContentValues();
                                inv.put("item_id", drop.id());
                                inv.put("acquired_at", System.currentTimeMillis());
                                inv.put("source", "reward_chest");
                                db.insertWithOnConflict("game_inventory", null, inv, SQLiteDatabase.CONFLICT_IGNORE);
                                unlockedId = drop.id();
                                break;
                            }
                        }
                    }

                    db.setTransactionSuccessful();
                    return new GrantResult(true, xpAmount, coinAmount, oldLevel, newLevel, unlockedId);
                } finally {
                    db.endTransaction();
                }
            }
        }
    }

    static boolean isRewardClaimed(Context context, String eventId) {
        try (TransactionDb helper = new TransactionDb(context)) {
            SQLiteDatabase db = helper.getReadableDatabase();
            try (Cursor c = db.rawQuery("SELECT 1 FROM reward_ledger WHERE reward_event_id=? LIMIT 1",
                    new String[]{eventId})) {
                return c.moveToFirst();
            }
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /** Atomic coin spend for camp treats & daily saving wagers (never goes negative). */
    static boolean spendCoins(Context context, int amount) {
        if (context == null || amount <= 0) return false;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.beginTransaction();
                try {
                    int coins = 0;
                    try (Cursor c = db.rawQuery("SELECT coin_balance FROM player_profile WHERE player_id=?",
                            new String[]{PLAYER_ID})) {
                        if (c.moveToFirst()) coins = c.getInt(0);
                    }
                    if (coins < amount) return false;
                    ContentValues prof = new ContentValues();
                    prof.put("coin_balance", coins - amount);
                    prof.put("updated_at", System.currentTimeMillis());
                    db.update("player_profile", prof, "player_id=?", new String[]{PLAYER_ID});
                    db.setTransactionSuccessful();
                    return true;
                } finally {
                    db.endTransaction();
                }
            }
        }
    }

    /** Atomic duplicate-safe item purchase (PRD 15). */
    static boolean purchaseItem(Context context, String itemId) {
        ShopItem item = itemById(itemId);
        if (item == null) return false;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.beginTransaction();
                try {
                    try (Cursor c = db.rawQuery("SELECT 1 FROM game_inventory WHERE item_id=?", new String[]{itemId})) {
                        if (c.moveToFirst()) return false; // Already owned
                    }
                    int coins = 0;
                    try (Cursor c = db.rawQuery("SELECT coin_balance FROM player_profile WHERE player_id=?",
                            new String[]{PLAYER_ID})) {
                        if (c.moveToFirst()) coins = c.getInt(0);
                    }
                    if (coins < item.price()) return false;

                    long now = System.currentTimeMillis();
                    ContentValues inv = new ContentValues();
                    inv.put("item_id", itemId);
                    inv.put("acquired_at", now);
                    inv.put("source", "shop");
                    db.insertOrThrow("game_inventory", null, inv);

                    ContentValues prof = new ContentValues();
                    prof.put("coin_balance", coins - item.price());
                    prof.put("updated_at", now);
                    db.update("player_profile", prof, "player_id=?", new String[]{PLAYER_ID});

                    ContentValues eq = new ContentValues();
                    eq.put("slot", item.slot());
                    eq.put("item_id", itemId);
                    eq.put("equipped_at", now);
                    db.insertWithOnConflict("game_equipped", null, eq, SQLiteDatabase.CONFLICT_REPLACE);

                    db.setTransactionSuccessful();
                    return true;
                } finally {
                    db.endTransaction();
                }
            }
        }
    }

    /** ③ 황금 캡슐 뽑기로 획득한 한정 아이템을 인벤토리에 지급하고 즉시 장착. */
    static void grantGachaItem(Context context, String itemId, String slot) {
        if (context == null || itemId == null || itemId.isEmpty()) return;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                long now = System.currentTimeMillis();
                ContentValues inv = new ContentValues();
                inv.put("item_id", itemId);
                inv.put("acquired_at", now);
                inv.put("source", "gacha");
                db.insertWithOnConflict("game_inventory", null, inv, SQLiteDatabase.CONFLICT_IGNORE);
                if (slot != null && !SLOT_CAMP.equals(slot)) {
                    ContentValues eq = new ContentValues();
                    eq.put("slot", slot);
                    eq.put("item_id", itemId);
                    eq.put("equipped_at", now);
                    db.insertWithOnConflict("game_equipped", null, eq, SQLiteDatabase.CONFLICT_REPLACE);
                }
            }
        }
    }

    static boolean equipItem(Context context, String itemId) {
        ShopItem item = itemById(itemId);
        if (item == null) return false;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                try (Cursor c = db.rawQuery("SELECT 1 FROM game_inventory WHERE item_id=?", new String[]{itemId})) {
                    if (!c.moveToFirst()) return false;
                }
                ContentValues eq = new ContentValues();
                eq.put("slot", item.slot());
                eq.put("item_id", itemId);
                eq.put("equipped_at", System.currentTimeMillis());
                db.insertWithOnConflict("game_equipped", null, eq, SQLiteDatabase.CONFLICT_REPLACE);
                return true;
            }
        }
    }

    static void unequipSlot(Context context, String slot) {
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.delete("game_equipped", "slot=?", new String[]{slot});
            }
        }
    }

    /** 모자 · 목도리/망토 · 배낭/날개 착용 장비를 한 번에 모두 탈착. */
    static void unequipAllWearables(Context context) {
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.delete("game_equipped", "slot IN (?,?,?)", new String[]{SLOT_HAT, SLOT_SCARF, SLOT_PACK});
            }
        }
    }

    static boolean selectWorld(Context context, String worldId) {
        WorldDef world = worldById(worldId);
        PlayerProfile profile = loadProfile(context);
        int wIdx = AnimalCatalog.worldIndexOf(world.id());
        if (!IdleDefenseEngine.isStageUnlocked(context, wIdx, profile.level())) return false;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                ContentValues v = new ContentValues();
                v.put("selected_world", world.id());
                v.put("updated_at", System.currentTimeMillis());
                db.update("player_profile", v, "player_id=?", new String[]{PLAYER_ID});
                return true;
            }
        }
    }

    /** Evaluates real daily/monthly missions from verified financial state (PRD 12.2 & 17). */
    static List<MissionStatus> evaluateMissions(Context context, LedgerSnapshot snapshot,
                                                TerrainEngine.TerrainProfile terrain, LocalDate today) {
        List<MissionStatus> list = new ArrayList<>();
        String dayKey = today.toString();
        String yesterdayKey = today.minusDays(1).toString();
        YearMonth month = snapshot.month;
        TerrainEngine.BudgetMetrics metrics = terrain.metrics();

        // 1. Daily review mission (claimable once per day when 0 unreviewed items & at least 1 recorded tx)
        String reviewEvent = "daily_review:" + dayKey;
        boolean reviewReady = snapshot.reviewCount == 0 && snapshot.count > 0;
        list.add(new MissionStatus(
                "review", "거래내역 검토 완료",
                snapshot.reviewCount == 0 ? "확인함이 깨끗해요! 오늘 보상 수령 가능"
                        : "확인함에 " + snapshot.reviewCount + "건이 기다리고 있어요",
                reviewEvent, 6, 3, reviewReady, isRewardClaimed(context, reviewEvent), false));

        // 2. Yesterday confirmed daily budget mission (PRD 12.2: confirmed after day ends)
        if (metrics.monthlyBudget() > 0 && today.getDayOfMonth() > 1 && month.equals(YearMonth.from(today))) {
            int yIdx = today.getDayOfMonth() - 2;
            long ySpend = yIdx >= 0 && yIdx < snapshot.days.length ? snapshot.days[yIdx] : 0L;
            boolean yUnder = ySpend <= metrics.dailyBaseline();
            boolean yZero = ySpend == 0L;
            String yEvent = "daily_budget:" + yesterdayKey;
            int xp = yZero ? 20 : 12;
            int coins = yZero ? 8 : 5;
            list.add(new MissionStatus(
                    "yesterday_budget",
                    yZero ? "어제 무지출 산행 달성" : "어제 일일 예산 달성",
                    yUnder ? "어제 소비 목표를 지켰어요! 상자를 열어보세요" : "어제 지출이 일일 기준 예산을 넘었어요",
                    yEvent, xp, coins, yUnder, isRewardClaimed(context, yEvent), false));
        }

        // 3. Today's estimated budget progress (estimated only until day ends!)
        boolean hasBudget = metrics.monthlyBudget() > 0;
        boolean todayOnTrack = hasBudget && metrics.todayExpense() <= metrics.dailyBaseline() && !metrics.monthlyOverBudget();
        list.add(new MissionStatus(
                "today_budget", "오늘의 예산 지키기 (예상)",
                !hasBudget ? "월 예산을 설정하면 오늘의 산행 보상이 열려요"
                        : (todayOnTrack ? "오늘 종료 시 확정 보상 +12 XP · +5 코인 예정"
                        : "일일 기준 예산을 초과했어요"),
                "daily_budget:" + dayKey, 12, 5, false, false, true));

        // 4. Monthly completed budget mission (for past months)
        if (month.isBefore(YearMonth.from(today)) && metrics.monthlyBudget() > 0) {
            boolean monthMet = !metrics.monthlyOverBudget() && snapshot.count > 0;
            String mEvent = "monthly_budget:" + month;
            list.add(new MissionStatus(
                    "month_budget", month.getMonthValue() + "월 예산 산행 완주",
                    monthMet ? "정상 도착! 월간 완주 보상을 받을 수 있어요" : "예산을 초과해 산행을 마쳤어요",
                    mEvent, 240, 100, monthMet, isRewardClaimed(context, mEvent), false));
        }
        return list;
    }

    /**
     * 🔄 거래내역·예산·카테고리·금융알림 설정은 100% 보존하고
     * 생활 레벨·코인·장비·쉼터·도감·전투부대·방치마을 등 모든 게임 데이터를 메모리 캐시까지 완전히 초기화!
     */
    static void resetAllGameDataKeepingLedger(Context context) {
        if (context == null) return;
        synchronized (TransactionRepository.SYNC_LOCK) {
            try (TransactionDb helper = new TransactionDb(context)) {
                SQLiteDatabase db = helper.getWritableDatabase();
                ensureSchema(db);
                db.beginTransaction();
                try {
                    ContentValues resetProf = new ContentValues();
                    resetProf.put("level", 1);
                    resetProf.put("total_xp", 0);
                    resetProf.put("coin_balance", 0);
                    resetProf.put("selected_world", WORLDS.get(0).id());
                    resetProf.put("updated_at", System.currentTimeMillis());
                    db.update("player_profile", resetProf, "player_id=?", new String[]{PLAYER_ID});
                    db.delete("reward_ledger", null, null);
                    db.delete("game_inventory", null, null);
                    db.delete("game_equipped", null, null);
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            }
        }
        String[] gamePrefs = {
                "idle_defense_state",
                "idle_tycoon_state",
                "dopamine_game_state",
                "addictive_game_state",
                "adventure_dex",
                "world_adventure_state"
        };
        for (String name : gamePrefs) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
        }
        context.getSharedPreferences(RelicCircuitState.PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        context.deleteDatabase(AdventureMomentsStore.DATABASE);
        PixelCatSprites.setActiveSkin("cheese");
    }

    static List<String> unlockedAchievements(PlayerProfile profile, LedgerSnapshot snapshot,
                                             TerrainEngine.TerrainProfile terrain) {
        List<String> badges = new ArrayList<>();
        if (snapshot.count > 0) badges.add("첫 발자국");
        if (profile.level() >= 2) badges.add("숲속 탐험가");
        if (!profile.ownedItems().isEmpty()) badges.add("멋쟁이 치즈냥");
        if (profile.ownedItems().contains("camp_tent") || profile.ownedItems().contains("camp_fire")) {
            badges.add("캠핑 마스터");
        }
        if (terrain.metrics().monthlyBudget() > 0 && !terrain.metrics().monthlyOverBudget()) {
            badges.add("알뜰한 생활인");
        }
        if (profile.level() >= 10) badges.add("정상 정복냥");
        if (profile.level() >= 50) badges.add("전설의 치즈냥");
        if (profile.level() >= 100) badges.add("백전노장 Lv.100");
        if (profile.level() >= 500) badges.add("황금 제왕 Lv.500");
        if (profile.level() >= MAX_LEVEL) badges.add("초월 절약신 Lv.999");
        return badges;
    }
}
