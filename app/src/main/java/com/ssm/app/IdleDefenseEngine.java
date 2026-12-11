package com.ssm.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 씀 가계부 횡스크롤 방치형 라인 디펜스 + 104종 동물 전투 클래스/성급 + 포켓몬식 비밀 분기 진화 엔진.
 * - 104종 동물을 4대 전투 클래스(탱커·근딜·원딜·서폿) & 희귀도별 액티브/전설 궁극기로 활용
 * - 중복 발견 시 동물 조각(Shard) 적립 → ★1~★5 성급 승급
 * - 최대 4마리 전투 덱(Squad) 편성 & 자동 최강 편성
 * - 홈 화면 실시간 4대 스탯 강화 (공격력·치명타·공속·부대력, 최대 Lv.999)
 * - 스테이지별 1~10 웨이브 + 10웨이브 보스전 & 무한 루프
 * - 비공개 비밀 분기 진화 (Lv.5 / Lv.15 / Lv.35 도달 시 실루엣 2종 중 선택 진화!)
 */
final class IdleDefenseEngine {
    private static final String PREFS = "idle_defense_state";
    static final int SQUAD_SIZE = 2;
    static final int SECOND_SLOT_UNLOCK_LEVEL = 100;
    static final int MAX_STAT_LEVEL = 999;
    static final int MAX_STAR_RANK = 6;
    static final float BOSS_TIME_LIMIT_SEC = 35.0f;

    /** Lv.1~99: 동행 동물 1마리 / Lv.100 이상: 총 2마리 동행 가능! */
    static int unlockedSquadSlots(int playerLevel) {
        return playerLevel >= SECOND_SLOT_UNLOCK_LEVEL ? SQUAD_SIZE : 1;
    }

    record StageBossDef(int worldIndex, String name, boolean aerial, String subtitle) {}

    /** 👑 10개 스테이지별 고유 보스 10종 (보스 격파 시 다음 스테이지 즉시 해금 & 자동 진입!). */
    static final List<StageBossDef> STAGE_BOSSES = List.of(
            new StageBossDef(0, "굶주린 사슬 오우거", false, "지상 보스 · 가마솥 철퇴와 사슬 갑주"),
            new StageBossDef(1, "천년수 고목왕", false, "지상 보스 · 뿌리 왕관과 숲의 심장"),
            new StageBossDef(2, "구미호 월영", true, "공중 보스 · 아홉 꼬리의 벚꽃 요괴"),
            new StageBossDef(3, "포자 여왕 아라크네", false, "지상 보스 · 독버섯 거미의 모후"),
            new StageBossDef(4, "뇌조 카라스", true, "공중 보스 · 번개 날개의 절벽 지배자"),
            new StageBossDef(5, "움직이는 철의 성채", false, "지상 보스 · 태엽 심장과 황동 포대"),
            new StageBossDef(6, "심해룡 레비아탄", false, "지상 보스 · 심연의 송곳니와 촉수"),
            new StageBossDef(7, "빙하 거수 베헤모스", false, "지상 보스 · 상아와 수정 빙갑"),
            new StageBossDef(8, "성운룡 아스트라", true, "공중 보스 · 별빛 날개와 우주 비늘"),
            new StageBossDef(9, "일식의 군주 에레보스", true, "최종 보스 · 공허 왕관과 여섯 개의 팔")
    );

    static StageBossDef stageBossFor(int worldIndex) {
        int idx = Math.max(0, Math.min(STAGE_BOSSES.size() - 1, worldIndex));
        return STAGE_BOSSES.get(idx);
    }

    /** 공중 전용 유닛 여부: 비행 동물(새/익수)은 오직 공중 적만 공격! */
    static boolean isAirOnlyBird(AnimalCatalog.Species sp) {
        return sp != null && sp.isFlyer();
    }

    /** 종별 현실적 물리 공격 사거리(dp): 탱커 돌진 → 근딜 도약 → 서폿/지상원딜 근접기 → 비행 새 공중 급강하! */
    static float attackRangeDp(AnimalCatalog.Species sp) {
        if (sp == null) return 88f;
        if (sp.isFlyer()) return 168f;
        return switch (roleOf(sp)) {
            case TANK -> 76f;
            case MELEE -> 96f;
            case SUPPORT -> 112f;
            case RANGED -> 126f;
        };
    }

    /**
     * 엄격한 지상/공중 분리 타겟팅 규칙:
     * - 공중 몬스터는 오직 공중(비행) 동물만 공격 가능! (거지 키우기·지상 동물은 공중 공격 불가)
     * - 공중(비행) 동물은 오직 공중 몬스터만 공격 가능!
     */
    static boolean canAttackTarget(AnimalCatalog.Species sp, boolean targetAerial) {
        if (sp == null) return !targetAerial; // 거지 키우기 대장은 지상 동물 -> 지상 몬스터만 공격!
        if (sp.isFlyer()) return targetAerial; // 공중 동물 -> 오직 공중 몬스터만!
        return !targetAerial;                  // 지상 동물 -> 오직 지상 몬스터만!
    }

    static String targetDomainLabel(AnimalCatalog.Species sp) {
        if (sp != null && sp.isFlyer()) return "✈️ 공중 전용";
        return "🐾 지상 전용";
    }

    static final String STAT_ATK = "stat_atk";
    static final String STAT_DEF = "stat_def";
    static final String STAT_CRIT = "stat_crit";
    static final String STAT_SPD = "stat_spd";
    static final String STAT_SQUAD = "stat_squad";

    record EquipmentStats(float atk, float def, float maxHp, float critChance, float spdBonus) {
        boolean isEmpty() { return atk <= 0.001f && def <= 0.001f && maxHp <= 0.001f && critChance <= 0.0001f && spdBonus <= 0.0001f; }
        String badgeText() {
            List<String> parts = new ArrayList<>();
            if (atk > 0.01f) parts.add(String.format(java.util.Locale.US, "공+%.1f", atk));
            if (def > 0.01f) parts.add(String.format(java.util.Locale.US, "방+%.1f", def));
            if (maxHp > 0.01f) parts.add(String.format(java.util.Locale.US, "HP+%.1f", maxHp));
            if (critChance > 0.0005f) parts.add(String.format(java.util.Locale.US, "치+%.1f%%", critChance * 100f));
            if (spdBonus > 0.0005f) parts.add(String.format(java.util.Locale.US, "속+%.1f%%", spdBonus * 100f));
            return parts.isEmpty() ? "장식" : String.join(" · ", parts);
        }
    }

    /** 꾸미기 장비별 실제 RPG 전투 능력치 (0.0 소수점 단위 완만한 밸런스). */
    static EquipmentStats itemStats(String itemId) {
        if (itemId == null || itemId.isEmpty()) return new EquipmentStats(0f, 0f, 0f, 0f, 0f);
        return switch (itemId) {
            case "hat_leaf" -> new EquipmentStats(0.2f, 0.2f, 2.0f, 0.002f, 0f);
            case "hat_ribbon" -> new EquipmentStats(0.2f, 0.1f, 2.5f, 0.003f, 0.003f);
            case "hat_beanie" -> new EquipmentStats(0.4f, 0.3f, 3.5f, 0.003f, 0f);
            case "hat_beret" -> new EquipmentStats(0.5f, 0.2f, 3.5f, 0.004f, 0.003f);
            case "hat_explorer" -> new EquipmentStats(0.7f, 0.5f, 5.5f, 0.005f, 0.004f);
            case "hat_straw" -> new EquipmentStats(0.9f, 0.6f, 7.0f, 0.006f, 0.006f);
            case "hat_shades" -> new EquipmentStats(1.3f, 0.7f, 9.5f, 0.010f, 0.008f);
            case "hat_crown" -> new EquipmentStats(1.8f, 1.2f, 15.0f, 0.014f, 0.010f);
            case "hat_astro" -> new EquipmentStats(2.2f, 1.5f, 18.0f, 0.018f, 0.012f);
            case "scarf_moss" -> new EquipmentStats(0.2f, 0.4f, 3.0f, 0f, 0f);
            case "scarf_flower" -> new EquipmentStats(0.3f, 0.6f, 4.5f, 0.003f, 0.003f);
            case "scarf_cape" -> new EquipmentStats(1.0f, 1.6f, 12.0f, 0.008f, 0.006f);
            case "pack_sky" -> new EquipmentStats(0.4f, 0.2f, 3.0f, 0.002f, 0.006f);
            case "pack_berry" -> new EquipmentStats(0.7f, 0.4f, 4.5f, 0.004f, 0.008f);
            case "pack_wings" -> new EquipmentStats(2.0f, 0.8f, 9.0f, 0.008f, 0.016f);
            default -> new EquipmentStats(0f, 0f, 0f, 0f, 0f);
        };
    }

    static EquipmentStats computeEquipmentStats(SsmGameEngine.PlayerProfile profile) {
        if (profile == null) return new EquipmentStats(0f, 0f, 0f, 0f, 0f);
        EquipmentStats h = itemStats(profile.equippedHat());
        EquipmentStats s = itemStats(profile.equippedScarf());
        EquipmentStats p = itemStats(profile.equippedPack());
        return new EquipmentStats(
                h.atk() + s.atk() + p.atk(),
                h.def() + s.def() + p.def(),
                h.maxHp() + s.maxHp() + p.maxHp(),
                h.critChance() + s.critChance() + p.critChance(),
                h.spdBonus() + s.spdBonus() + p.spdBonus()
        );
    }

    enum CombatRole {
        TANK("🛡️", "탱커", "전위에서 적을 막고 밀쳐냄", 0xff4a88b8),
        MELEE("⚔️", "근딜", "빠른 돌진 근접 치명타 공격", 0xffd9534f),
        RANGED("🏹", "원딜", "원거리·공중 투사체 광역 폭격", 0xff8a5ce0),
        SUPPORT("✨", "서폿", "아군 공속·치명타 버프 & 코인 보너스", 0xff4a9b68);

        final String emoji;
        final String label;
        final String desc;
        final int color;

        CombatRole(String emoji, String label, String desc, int color) {
            this.emoji = emoji;
            this.label = label;
            this.desc = desc;
            this.color = color;
        }
    }

    /** 🐾 6번: 야생 동물 개체값(성격·특성) — 같은 종이라도 성격에 따라 전투 성능·시너지가 달라짐! */
    enum AnimalTrait {
        BRAVE("⚔️", "용감한", "동행 공격력 +4.0%", 1.04f, 0, 0, 0f, 0f, 1.0f, 0xffe05d22),
        STURDY("🛡️", "단단한", "주인공 방어 +1 · HP +6", 1.00f, 1, 6, 0f, 0f, 1.0f, 0xff4a88b8),
        SWIFT("💨", "날렵한", "주인공 공속 +2.0%", 1.01f, 0, 0, 0.02f, 0f, 1.0f, 0xff4a9b68),
        DEADLY("⚡", "치명적인", "치명타 +1.5%", 1.01f, 0, 0, 0f, 0.015f, 1.0f, 0xff9b5ce0),
        LUCKY("🍀", "행운의", "전투 코인 +4.0%", 1.00f, 0, 0, 0f, 0f, 1.04f, 0xffc78518),
        ALPHA("👑", "야생의 제왕", "전 스탯 +6.0% · 극희귀 개체!", 1.06f, 2, 12, 0.03f, 0.025f, 1.06f, 0xfff8cc46);

        final String emoji;
        final String label;
        final String effectDesc;
        final float atkMult;
        final int defBonus;
        final int hpBonus;
        final float spdBonus;
        final float critBonus;
        final float coinMult;
        final int color;

        AnimalTrait(String emoji, String label, String effectDesc,
                    float atkMult, int defBonus, int hpBonus, float spdBonus, float critBonus, float coinMult, int color) {
            this.emoji = emoji;
            this.label = label;
            this.effectDesc = effectDesc;
            this.atkMult = atkMult;
            this.defBonus = defBonus;
            this.hpBonus = hpBonus;
            this.spdBonus = spdBonus;
            this.critBonus = critBonus;
            this.coinMult = coinMult;
            this.color = color;
        }
    }

    static final int MAX_POTIONS = 10;
    static final int POTION_BREW_COST = 120;
    static final long HERB_COOLDOWN_MS = 20L * 60_000L;
    static final long TRAIN_INTERVAL_MS = 30L * 60_000L;
    static final int TRAIN_MAX_SHARDS = 24;

    record DummyTrainingState(
            String speciesId,
            AnimalCatalog.Species species,
            int pendingShards,
            int elapsedMinutes,
            int minutesToNext
    ) {}

    record SquadMember(
            int slotIndex,
            AnimalCatalog.Species species,
            CombatRole role,
            AnimalTrait trait,
            int starRank,
            int shards,
            int nextStarShards,
            int nextStarCoins,
            float attackPower,
            String skillName,
            String skillDesc,
            boolean shiny
    ) {}

    record CombatSnapshot(
            int catLevel,
            int atkLevel,
            int defLevel,
            int critLevel,
            int spdLevel,
            int squadLevel,
            int maxHp,
            int defense,
            float catAttack,
            float critChance,
            float critMult,
            float attacksPerSec,
            float squadMult,
            boolean savingBlessing,
            boolean cookBuffActive,
            boolean triforceSynergy,
            float coinBonusMult,
            String activeEvoSkinId,
            EquipmentStats equipStats,
            float totalDps,
            int unlockedSlots,
            List<SquadMember> squad
    ) {}

    record EvolutionBranch(
            int tier,
            int requiredLevel,
            String skinId,
            String revealedName,
            String silhouetteCodename,
            String archetypeTag,
            String hintDesc,
            String combatBonusLabel,
            int auraColor
    ) {}

    static final List<EvolutionBranch> EVOLUTION_BRANCHES = List.of(
            // 1차 진화 (Lv.5)
            new EvolutionBranch(1, 5, "tuxedo", "턱시도 신사냥", "타입 A · ???",
                    "⚡ 치명타 암살형", "날카로운 눈빛과 번개 같은 일격.\n치명타 확률과 단일 폭딜이 크게 올라갑니다.",
                    "치명타 확률 +10% · 치명타 피해 +35%", 0xff5a6e94),
            new EvolutionBranch(1, 5, "calico", "삼색 복주인공", "타입 B · ???",
                    "🍀 행운 서포트형", "따뜻한 복의 기운이 감도는 실루엣.\n처치 코인 획득량과 동물 부대 공격력이 상승합니다.",
                    "전투 코인 +25% · 부대 공격력 +25%", 0xfff5a8c0),
            // 2차 진화 (Lv.15)
            new EvolutionBranch(2, 15, "russian_blue", "달빛 러시안블루", "타입 A · ???",
                    "🌙 달빛 마도사형", "은빛 달빛이 맴도는 신비로운 실루엣.\n부대 스킬 쿨타임 감소와 광역 마법 탄환을 날립니다.",
                    "스킬 쿨타임 -25% · 공격력 +30%", 0xff70c2f5),
            new EvolutionBranch(2, 15, "white_tiger", "백호 주인공", "타입 B · ???",
                    "⚡ 번개 폭풍형", "거친 야성과 푸른 전류가 휘몰아치는 실루엣.\n공격 속도와 보스전 피해량이 폭발적으로 증가합니다.",
                    "보스 피해 +45% · 공격속도 +25%", 0xff5ce6ff),
            // 3차 초월 진화 (Lv.35)
            new EvolutionBranch(3, 35, "golden_king", "황금 킹주인공 👑", "타입 A · ???",
                    "👑 절대 황금 제왕", "눈부신 황금빛 광륜을 두른 전설의 실루엣.\n모든 공격력과 코인 드롭이 압도적으로 강화됩니다.",
                    "전체 공격력 +65% · 전투 코인 +40%", 0xfff8d55c),
            new EvolutionBranch(3, 35, "cosmic_emperor", "성운 황제냥 🌌", "타입 B · ???",
                    "🌌 은하 초월 지배자", "우주의 별빛이 소용돌이치는 초월 실루엣.\n치명타·부대 궁극기 피해가 극대화됩니다.",
                    "부대 스킬 피해 +80% · 치명타 +15%", 0xffb388ff)
    );

    private IdleDefenseEngine() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // =========================================================================
    // 1. 104종 동물 전투 클래스 & 희귀도별 스킬
    // =========================================================================

    static CombatRole roleOf(AnimalCatalog.Species sp) {
        if (LegendaryHealer.isHealer(sp)) return CombatRole.SUPPORT;
        if (sp == null) return CombatRole.MELEE;
        if ("BLACK_TORTOISE".equals(sp.id())) return CombatRole.TANK;
        if ("WHITE_TIGER_GOD".equals(sp.id())) return CombatRole.MELEE;
        if ("VERMILION_BIRD".equals(sp.id())) return CombatRole.RANGED;
        if ("AZURE_DRAGON".equals(sp.id())) return CombatRole.SUPPORT;
        if (sp.isFlyer()) return CombatRole.RANGED;
        return switch (sp.shape()) {
            case BEAR_HEAVY, ELEPHANT_BIG, SHELL_CREATURE, SEAL_AQUATIC, CALF_BOVINE, PIG_BODY, GIRAFFE_TALL ->
                    CombatRole.TANK;
            case FOX_CANID, BIG_CAT, LONG_DOG, HORSE_EQUINE, DEER_ANTLER, HORNED_GOAT, MONKEY_CLIMB ->
                    CombatRole.MELEE;
            case RAPTOR_WING, SWOOP_BIRD, TINY_BIRD, TALL_WADER, PEACOCK_PHEASANT, WATERFOWL ->
                    CombatRole.RANGED;
            default -> CombatRole.SUPPORT;
        };
    }

    static String skillNameOf(AnimalCatalog.Species sp) {
        if (sp == null) return "기본 공격";
        return switch (sp.id()) {
            case "LUNAR_KIRIN" -> "월광 생명의 샘";
            case "AZURE_DRAGON" -> "청룡 뇌전폭풍";
            case "WHITE_TIGER_GOD" -> "백호 섬광질풍참";
            case "VERMILION_BIRD" -> "주작 홍련불새";
            case "BLACK_TORTOISE" -> "현무 태고절대방벽";
            default -> switch (sp.rarity()) {
                case UNIQUE -> switch (roleOf(sp)) {
                    case TANK -> "대지 분쇄 충격파";
                    case MELEE -> "야수의 폭풍 연격";
                    case RANGED -> "유성 깃털 폭격";
                    case SUPPORT -> "성역 황금 축복";
                };
                case EPIC -> switch (roleOf(sp)) {
                    case TANK -> "철벽 넉백 돌진";
                    case MELEE -> "급소 치명타 강습";
                    case RANGED -> "연속 관통 탄막";
                    case SUPPORT -> "전투 함성 가속";
                };
                case RARE -> switch (roleOf(sp)) {
                    case TANK -> "단단한 몸통박치기";
                    case MELEE -> "민첩한 발톱 베기";
                    case RANGED -> "정밀 원거리 사격";
                    case SUPPORT -> "응원 치명타 오라";
                };
                default -> "꼬마 돌격";
            };
        };
    }

    static String skillDescOf(AnimalCatalog.Species sp) {
        if (sp == null) return "";
        return switch (sp.id()) {
            case "LUNAR_KIRIN" -> "HP 75% 이하 시 8초마다 최대 HP 22~30% 회복 · 적이 없어도 발동";
            case "AZURE_DRAGON" -> "화면 전체 번개 낙하(320% 피해) + 아군 공속 +30%";
            case "WHITE_TIGER_GOD" -> "전방 초고속 참격(400% 피해) + 보스 방어 관통";
            case "VERMILION_BIRD" -> "불꽃 유성우 폭격(360% 광역) + 화상 지속 피해";
            case "BLACK_TORTOISE" -> "적 전체 대넉백 + 아군 보호막 + 280% 충격파";
            default -> switch (sp.rarity()) {
                case UNIQUE -> "광역 궁극기(240% 피해) + 팀 전체 오라 강화";
                case EPIC -> "주기적 액티브 스킬(175% 피해) 발동";
                case RARE -> "고유 패시브(치명타/공격력 +15%)";
                default -> "성실한 기본 자동 공격";
            };
        };
    }

    static float rarityBasePower(AnimalCatalog.Rarity r) {
        if (r == null) return 4.0f;
        return switch (r) {
            case COMMON -> 4.0f;
            case RARE -> 5.2f;
            case EPIC -> 6.8f;
            case UNIQUE -> 9.0f;
            case MYTHIC -> 12.5f;
        };
    }

    /** ★1~3성 미미한 성장 → ★4 1.2배 → ★5 2.0배 → ★6 4.0배 커브! */
    static float starMultiplier(int starRank) {
        return GameData.starPower(Math.max(1, Math.min(MAX_STAR_RANK, starRank)), switch (Math.max(1, Math.min(MAX_STAR_RANK, starRank))) {
            case 2 -> 1.03f;
            case 3 -> 1.08f;
            case 4 -> 1.20f;
            case 5 -> 2.00f;
            case 6 -> 4.00f;
            default -> 1.00f;
        });
    }

    /** 가챠 뽑기 조각 전용 성급 강화 (★1→2: 5개, ★2→3: 10개, ★3→4: 20개, ★4→5: 40개, ★5→6: 80개 배수 증가). */
    static int shardsNeededForNextStar(int currentStar) {
        return GameData.starCost(currentStar, switch (currentStar) {
            case 1 -> 5;
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 40;
            case 5 -> 80;
            default -> 0;
        });
    }

    /** 성급 강화는 돈(코인)이 아닌 가챠 조각 전용! */
    static int coinsNeededForNextStar(int currentStar) {
        return 0;
    }

    static int shards(Context context, String speciesId) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return 0;
        return prefs(context).getInt("shard_" + speciesId, 0);
    }

    static int starRank(Context context, String speciesId) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return 1;
        return Math.max(1, Math.min(MAX_STAR_RANK, prefs(context).getInt("star_" + speciesId, 1)));
    }

    /** 중복 발견 시 동물 조각 +N 지급! */
    static int addShard(Context context, String speciesId, int delta) {
        if (context == null || speciesId == null || speciesId.isEmpty() || delta <= 0) return 0;
        SharedPreferences p = prefs(context);
        int next = Math.min(9999, p.getInt("shard_" + speciesId, 0) + delta);
        p.edit().putInt("shard_" + speciesId, next).apply();
        return next;
    }

    /** 가챠 조각 전용 동물 ★성급 승급 (★1 → ★6). */
    static boolean promoteAnimal(Context context, String speciesId) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return false;
        int curStar = starRank(context, speciesId);
        if (curStar >= MAX_STAR_RANK) return false;
        int needShards = shardsNeededForNextStar(curStar);
        int curShards = shards(context, speciesId);
        if (needShards <= 0 || curShards < needShards) return false;
        int needCoins = coinsNeededForNextStar(curStar);
        if (needCoins > 0 && !SsmGameEngine.spendCoins(context, needCoins)) return false;
        prefs(context).edit()
                .putInt("shard_" + speciesId, curShards - needShards)
                .putInt("star_" + speciesId, curStar + 1)
                .apply();
        return true;
    }

    /** 🐾 6번: 종별 성격(개체값) 조회 (미등록 시 결정적 기본 성격 반환). */
    static AnimalTrait traitOf(Context context, String speciesId) {
        if (speciesId == null || speciesId.isEmpty()) return AnimalTrait.BRAVE;
        if (context != null) {
            String saved = prefs(context).getString("trait_" + speciesId, "");
            if (saved != null && !saved.isEmpty()) {
                try {
                    return AnimalTrait.valueOf(saved);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        AnimalTrait[] normals = {AnimalTrait.BRAVE, AnimalTrait.STURDY, AnimalTrait.SWIFT, AnimalTrait.DEADLY, AnimalTrait.LUCKY};
        return normals[Math.floorMod(speciesId.hashCode(), normals.length)];
    }

    /** 🐾 6번: 야생 조우 또는 간식 투척 영입 시 성격(개체값) 추첨 & 저장 (간식 영입 시 극희귀 '야생의 제왕' 확률 4배!). */
    static AnimalTrait rollAndSaveTrait(Context context, String speciesId, boolean treatTossed) {
        if (context == null || speciesId == null || speciesId.isEmpty()) return AnimalTrait.BRAVE;
        SharedPreferences p = prefs(context);
        String existing = p.getString("trait_" + speciesId, "");
        if ("ALPHA".equals(existing)) return AnimalTrait.ALPHA; // 이미 야생의 제왕이면 절대 하락 금지!
        java.util.Random rng = new java.util.Random(System.nanoTime() ^ speciesId.hashCode());
        float alphaChance = treatTossed ? 0.12f : 0.03f;
        AnimalTrait rolled;
        if (rng.nextFloat() < alphaChance) {
            rolled = AnimalTrait.ALPHA;
        } else if (!existing.isEmpty() && !treatTossed) {
            return traitOf(context, speciesId);
        } else {
            AnimalTrait[] normals = {AnimalTrait.BRAVE, AnimalTrait.STURDY, AnimalTrait.SWIFT, AnimalTrait.DEADLY, AnimalTrait.LUCKY};
            rolled = normals[rng.nextInt(normals.length)];
        }
        if (existing.isEmpty() || rolled == AnimalTrait.ALPHA || treatTossed) {
            p.edit().putString("trait_" + speciesId, rolled.name()).apply();
        }
        return traitOf(context, speciesId);
    }

    static float computeMemberAttack(Context context, AnimalCatalog.Species sp, float squadMult) {
        if (sp == null) return 0f;
        int star = starRank(context, sp.id());
        boolean shiny = context != null && AddictiveGameEngine.isShinyFound(context, sp.id());
        AnimalTrait tr = traitOf(context, sp.id());
        boolean awakened = context != null && EpicRpgEngine.isAnimalAwakened(context, sp.id());
        int effectiveStar = awakened ? Math.max(star, 6) : star;
        float base = rarityBasePower(sp.rarity()) * starMultiplier(effectiveStar) * tr.atkMult
                * (shiny ? 1.05f : 1.0f);
        if (LegendaryHealer.isHealer(sp)) base *= 0.35f; // Healing guardian trades burst damage for sustain.
        float worldBonus = 1.0f + Math.min(10, sp.worldIndex()) * 0.02f;
        return base * worldBonus * Math.max(1f, squadMult);
    }

    // =========================================================================
    // 2. 동행 동물 부대 편성 (Lv.1~99: 1마리 / Lv.100+: 총 2마리 + 전술 프리셋)
    // =========================================================================

    static final int PRESET_GROUND = 0;
    static final int PRESET_AIR = 1;
    static final int PRESET_BALANCED = 2;

    static List<String> squadIds(Context context) {
        List<String> ids = new ArrayList<>(SQUAD_SIZE);
        if (context == null) {
            for (int i = 0; i < SQUAD_SIZE; i++) ids.add("");
            return ids;
        }
        SharedPreferences p = prefs(context);
        for (int i = 0; i < SQUAD_SIZE; i++) {
            ids.add(p.getString("squad_" + i, ""));
        }
        return ids;
    }

    static void setSquadSlot(Context context, int slotIndex, String speciesId) {
        if (context == null || slotIndex < 0 || slotIndex >= SQUAD_SIZE) return;
        SharedPreferences p = prefs(context);
        SharedPreferences.Editor ed = p.edit();
        String safeId = speciesId == null ? "" : speciesId;
        if (!safeId.isEmpty()) {
            for (int i = 0; i < SQUAD_SIZE; i++) {
                if (i != slotIndex && safeId.equals(p.getString("squad_" + i, ""))) {
                    ed.putString("squad_" + i, "");
                }
            }
        }
        ed.putString("squad_" + slotIndex, safeId).apply();
    }

    /** Third-stage miniboss rescue; repeat victories never replace an existing companion or duplicate the discovery. */
    static boolean unlockLegendaryHealer(Context context, int worldIndex) {
        if (worldIndex != 2) return false;
        synchronized (TransactionRepository.SYNC_LOCK) {
            var healer = AnimalCatalog.findById(LegendaryHealer.HEALER_ID);
            if (!AdventureDex.recordDiscovery(context, healer.dexId())) return false;
            AddictiveGameEngine.recordAnimalEncounter(context, healer.id(), false, 1);
            int slots = unlockedSquadSlots(SsmGameEngine.loadProfile(context).level());
            List<String> equipped = squadIds(context);
            boolean joinedSquad = false;
            for (int i = 0; i < slots; i++) if (equipped.get(i).isEmpty()) {
                setSquadSlot(context, i, healer.id());
                joinedSquad = true;
                break;
            }
            if (joinedSquad && WorldAdventureEngine.selectedPartner(context) == null) WorldAdventureEngine.setSelectedPartner(context, healer.id());
            return true;
        }
    }

    /** 발견한 동물 중 전투력이 가장 높은 동물을 해금된 슬롯 수(Lv.1~99: 1마리 / Lv.100+: 2마리)만큼 자동 편성! */
    static List<SquadMember> autoFillBestSquad(Context context) {
        int lv = context != null ? SsmGameEngine.loadProfile(context).level() : 1;
        return autoFillPreset(context, lv, PRESET_BALANCED);
    }

    static List<SquadMember> autoFillBestSquad(Context context, int playerLevel) {
        return autoFillPreset(context, playerLevel, PRESET_BALANCED);
    }

    /** 🧭 1번: 원탭 전술 스위칭 (0: 지상 정예 / 1: 공중 대공 정예 / 2: 균형 완전체 자동 편성). */
    static List<SquadMember> autoFillPreset(Context context, int playerLevel, int presetMode) {
        if (context == null) return Collections.emptyList();
        int cap = unlockedSquadSlots(playerLevel);
        Set<String> disc = AdventureDex.discoveredIds(context);
        List<AnimalCatalog.Species> ground = new ArrayList<>();
        List<AnimalCatalog.Species> air = new ArrayList<>();
        List<AnimalCatalog.Species> all = new ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (!disc.contains(sp.dexId())) continue;
            all.add(sp);
            if (sp.isFlyer()) air.add(sp); else ground.add(sp);
        }
        Comparator<AnimalCatalog.Species> byPower = Comparator.comparingDouble(
                (AnimalCatalog.Species s) -> -computeMemberAttack(context, s, 1f));
        ground.sort(byPower);
        air.sort(byPower);
        all.sort(byPower);

        String s0 = "";
        String s1 = "";
        if (presetMode == PRESET_GROUND) {
            if (!ground.isEmpty()) s0 = ground.get(0).id();
            if (cap >= 2 && ground.size() >= 2) s1 = ground.get(1).id();
        } else if (presetMode == PRESET_AIR) {
            if (!air.isEmpty()) s0 = air.get(0).id();
            if (cap >= 2 && air.size() >= 2) s1 = air.get(1).id();
        } else {
            // 균형: Lv.100+ 2슬롯이면 지상 1 + 공중 1 완전체 시너지 최우선!
            if (cap >= 2 && !ground.isEmpty() && !air.isEmpty()) {
                s0 = ground.get(0).id();
                s1 = air.get(0).id();
            } else {
                if (!all.isEmpty()) s0 = all.get(0).id();
                if (cap >= 2 && all.size() >= 2) s1 = all.get(1).id();
            }
        }
        SharedPreferences.Editor ed = prefs(context).edit();
        ed.putString("squad_0", s0);
        ed.putString("squad_1", cap >= 2 ? s1 : "");
        ed.apply();
        return loadSquad(context, 1.0f, playerLevel);
    }

    static List<SquadMember> loadSquad(Context context, float squadMult) {
        int lv = context != null ? SsmGameEngine.loadProfile(context).level() : 1;
        return loadSquad(context, squadMult, lv);
    }

    static List<SquadMember> loadSquad(Context context, float squadMult, int playerLevel) {
        List<SquadMember> out = new ArrayList<>(SQUAD_SIZE);
        if (context == null) return out;
        int cap = unlockedSquadSlots(playerLevel);
        List<String> ids = squadIds(context);
        Set<String> disc = AdventureDex.discoveredIds(context);
        for (int i = 0; i < cap; i++) {
            String id = i < ids.size() ? ids.get(i) : "";
            if (id == null || id.isEmpty()) continue;
            AnimalCatalog.Species sp = AnimalCatalog.findById(id);
            if (sp == null || !disc.contains(sp.dexId())) continue;
            int star = starRank(context, sp.id());
            int sh = shards(context, sp.id());
            boolean shiny = AddictiveGameEngine.isShinyFound(context, sp.id());
            AnimalTrait tr = traitOf(context, sp.id());
            float atk = computeMemberAttack(context, sp, squadMult);
            out.add(new SquadMember(i, sp, roleOf(sp), tr, star, sh,
                    shardsNeededForNextStar(star), coinsNeededForNextStar(star),
                    atk, skillNameOf(sp), skillDescOf(sp), shiny));
        }
        return out;
    }

    // =========================================================================
    // 3. 실시간 4대 RPG 스탯 강화 (Lv.1 ~ Lv.999 · 묵직한 느린 성장 곡선)
    // =========================================================================

    static int statLevel(Context context, String statKey) {
        if (context == null) return 1;
        return Math.max(1, Math.min(MAX_STAT_LEVEL, prefs(context).getInt(statKey, 1)));
    }

    static int statUpgradeCost(String statKey, int currentLevel) {
        int safe = Math.max(1, Math.min(MAX_STAT_LEVEL, currentLevel));
        long n = safe - 1L;
        long base = STAT_SQUAD.equals(statKey) ? 180L : (STAT_DEF.equals(statKey) ? 120L : 140L);
        long cost = base + 95L * n + 18L * n * n;
        return (int) Math.min(Integer.MAX_VALUE, cost);
    }

    static boolean upgradeStat(Context context, String statKey) {
        if (context == null) return false;
        int cur = statLevel(context, statKey);
        if (cur >= MAX_STAT_LEVEL) return false;
        int cost = statUpgradeCost(statKey, cur);
        if (!SsmGameEngine.spendCoins(context, cost)) return false;
        prefs(context).edit().putInt(statKey, cur + 1).apply();
        return true;
    }

    static CombatSnapshot computeCombatSnapshot(Context context, int catLevel, boolean savingBlessing) {
        int atkLv = statLevel(context, STAT_ATK);
        int defLv = statLevel(context, STAT_DEF);
        int critLv = statLevel(context, STAT_CRIT);
        int spdLv = statLevel(context, STAT_SPD);
        int sqLv = statLevel(context, STAT_SQUAD);
        String skin = context != null ? DopamineEngine.selectedSkinId(context) : "cheese";
        SsmGameEngine.PlayerProfile prof = context != null ? SsmGameEngine.loadProfile(context) : null;
        EquipmentStats eq = computeEquipmentStats(prof);
        RelicCircuitEngine.ResonanceSummary relicRes = context != null
                ? RelicCircuitState.evaluate(context)
                : RelicCircuitEngine.evaluateCircuit(List.of(), java.util.Map.of());

        // 0.0 소수점 단위 완만한 성장 커브 (급격한 파워 인플레이션 방지)
        float catAtk = (10.0f + (atkLv - 1) * 0.4f + eq.atk() + relicRes.totalAtk())
                * (1.0f + (Math.max(1, catLevel) - 1) * 0.005f);
        int maxHp = Math.round(100f + (Math.max(1, catLevel) - 1) * 2.5f + (defLv - 1) * 3.5f + eq.maxHp() + relicRes.totalHp());
        int defense = Math.round(2f + (Math.max(1, catLevel) - 1) * 0.15f + (defLv - 1) * 0.35f + eq.def() + relicRes.totalDef());
        float critChance = Math.min(0.65f, 0.05f + (critLv - 1) * 0.001f + eq.critChance() + relicRes.totalCrit());
        float critMult = 1.50f + (critLv - 1) * 0.005f;
        float aps = Math.min(2.6f, 0.95f + (spdLv - 1) * 0.004f + (critLv - 1) * 0.001f + eq.spdBonus());
        float squadMult = 1.0f + (sqLv - 1) * 0.01f;

        // 진화 스킨 고유 전투 보너스 (소수점 완만 보너스)
        switch (skin) {
            case "tuxedo" -> { critChance = Math.min(0.70f, critChance + 0.015f); critMult += 0.04f; }
            case "calico" -> { squadMult *= 1.04f; maxHp = Math.round(maxHp * 1.04f); }
            case "russian_blue" -> { catAtk *= 1.05f; defense += 1; }
            case "white_tiger" -> aps = Math.min(2.8f, aps * 1.04f);
            case "golden_king" -> { catAtk *= 1.08f; maxHp = Math.round(maxHp * 1.06f); defense += 2; }
            case "cosmic_emperor" -> { critChance = Math.min(0.75f, critChance + 0.025f); squadMult *= 1.08f; }
            default -> { }
        }
        // 가계부 연동 시너지: 무지출 / 예산 여유일 = '절약 축복' 발동!
        catAtk *= FrugalLife.attack(context);
        if (savingBlessing) {
            catAtk *= 1.06f;
            defense = Math.round(defense * 1.05f);
            critChance = Math.min(0.75f, critChance + 0.015f);
        }
        // 🍳 5번: 캠프파이어 요리 RPG 전투 도핑 연동!
        boolean cookBuffActive = context != null
                && DopamineEngine.activeCookBuff(context, System.currentTimeMillis()).isActive(System.currentTimeMillis());
        if (cookBuffActive) {
            catAtk *= 1.04f;
            defense = Math.round(defense * 1.04f) + 1;
            critChance = Math.min(0.78f, critChance + 0.015f);
        }

        int slots = unlockedSquadSlots(catLevel);
        List<SquadMember> squad = loadSquad(context, squadMult, catLevel);
        int supportCount = 0;
        boolean hasGroundMember = false;
        boolean hasAirMember = false;
        float coinBonusMult = 1.0f + relicRes.totalCoinBonus();
        float squadDps = 0f;
        for (SquadMember m : squad) {
            if (m.role() == CombatRole.SUPPORT) supportCount++;
            if (m.species().isFlyer()) hasAirMember = true; else hasGroundMember = true;
            // 🐾 6번: 동행 동물 성격(개체값) 패시브 보너스 반영!
            AnimalTrait tr = m.trait();
            defense += tr.defBonus;
            maxHp += tr.hpBonus;
            aps = Math.min(3.0f, aps * (1f + tr.spdBonus));
            critChance = Math.min(0.80f, critChance + tr.critBonus);
            coinBonusMult *= tr.coinMult;
            squadDps += m.attackPower() * 0.85f;
        }
        // 🧭 1번: Lv.100+ 지상 1 + 공중 1 완전체 트라이포스 시너지!
        boolean triforceSynergy = hasGroundMember && hasAirMember;
        if (triforceSynergy) {
            catAtk *= 1.05f;
            defense = Math.round(defense * 1.04f) + 1;
            critChance = Math.min(0.80f, critChance + 0.015f);
            squadDps *= 1.05f;
        }
        if (supportCount > 0) {
            aps = Math.min(3.0f, aps * (1f + supportCount * 0.02f));
            critChance = Math.min(0.80f, critChance + supportCount * 0.01f);
            defense += supportCount;
        }
        // ④ 냥이 대장간 장착 무기 & 제련 강화 보너스 반영!
        if (context != null) {
            EpicRpgEngine.WeaponDef wpn = EpicRpgEngine.equippedWeapon(context);
            int wEnh = EpicRpgEngine.equippedEnhanceLevel(context);
            catAtk += EpicRpgEngine.computeWeaponAttack(wpn, wEnh);
            critChance = Math.min(0.80f, critChance + EpicRpgEngine.computeWeaponCrit(wpn, wEnh));
        }
        float expectedCrit = 1f + critChance * (critMult - 1f);
        float totalDps = catAtk * aps * expectedCrit + squadDps * expectedCrit;
        return new CombatSnapshot(catLevel, atkLv, defLv, critLv, spdLv, sqLv,
                maxHp, defense, catAtk, critChance, critMult, aps, squadMult,
                savingBlessing, cookBuffActive, triforceSynergy, coinBonusMult, skin, eq, totalDps, slots, squad);
    }

    // =========================================================================
    // 5. 🏕️ 캠핑 쉼터 RPG 거점 (자동 회복 포션 · 허수아비 오프라인 수련장)
    // =========================================================================

    static int potionCount(Context context) {
        if (context == null) return 0;
        return Math.max(0, Math.min(MAX_POTIONS, prefs(context).getInt("rpg_potions", 0)));
    }

    static boolean canHarvestFreeHerb(Context context, long nowMs) {
        if (context == null || potionCount(context) >= MAX_POTIONS) return false;
        long last = prefs(context).getLong("herb_last_ms", 0L);
        return last <= 0L || (nowMs - last) >= HERB_COOLDOWN_MS;
    }

    static int herbCooldownMinutes(Context context, long nowMs) {
        if (context == null) return 0;
        long last = prefs(context).getLong("herb_last_ms", 0L);
        if (last <= 0L) return 0;
        long rem = HERB_COOLDOWN_MS - (nowMs - last);
        return rem <= 0L ? 0 : (int) Math.ceil(rem / 60_000.0);
    }

    static boolean harvestFreeHerbPotion(Context context, long nowMs) {
        if (!canHarvestFreeHerb(context, nowMs)) return false;
        int cur = potionCount(context);
        prefs(context).edit()
                .putInt("rpg_potions", Math.min(MAX_POTIONS, cur + 1))
                .putLong("herb_last_ms", nowMs)
                .apply();
        return true;
    }

    static boolean brewPotionWithCoins(Context context) {
        if (context == null) return false;
        int cur = potionCount(context);
        if (cur >= MAX_POTIONS) return false;
        if (!SsmGameEngine.spendCoins(context, POTION_BREW_COST)) return false;
        prefs(context).edit().putInt("rpg_potions", cur + 1).apply();
        return true;
    }

    static boolean consumePotion(Context context) {
        if (context == null) return false;
        int cur = potionCount(context);
        if (cur <= 0) return false;
        prefs(context).edit().putInt("rpg_potions", cur - 1).apply();
        return true;
    }

    static void assignDummyTrainee(Context context, String speciesId, long nowMs) {
        if (context == null) return;
        String safe = speciesId == null ? "" : speciesId;
        prefs(context).edit()
                .putString("dummy_species_id", safe)
                .putLong("dummy_start_ms", safe.isEmpty() ? 0L : nowMs)
                .apply();
    }

    static DummyTrainingState loadDummyTraining(Context context, long nowMs) {
        if (context == null) return new DummyTrainingState("", null, 0, 0, 30);
        SharedPreferences p = prefs(context);
        String id = p.getString("dummy_species_id", "");
        if (id == null || id.isEmpty()) return new DummyTrainingState("", null, 0, 0, 30);
        AnimalCatalog.Species sp = AnimalCatalog.findById(id);
        if (sp == null) return new DummyTrainingState("", null, 0, 0, 30);
        long start = p.getLong("dummy_start_ms", nowMs);
        long elapsedMs = Math.max(0L, nowMs - start);
        int pending = (int) Math.min(TRAIN_MAX_SHARDS, elapsedMs / TRAIN_INTERVAL_MS);
        int elapsedMin = (int) (elapsedMs / 60_000L);
        long remMs = TRAIN_INTERVAL_MS - (elapsedMs % TRAIN_INTERVAL_MS);
        int minToNext = pending >= TRAIN_MAX_SHARDS ? 0 : Math.max(1, (int) Math.ceil(remMs / 60_000.0));
        return new DummyTrainingState(id, sp, pending, elapsedMin, minToNext);
    }

    static int claimDummyTraining(Context context, long nowMs) {
        DummyTrainingState st = loadDummyTraining(context, nowMs);
        if (context == null || st.species() == null || st.pendingShards() <= 0) return 0;
        // recordAnimalEncounter 내부에서 addShard를 1회 호출하므로 중복 적립 방지
        AddictiveGameEngine.recordAnimalEncounter(context, st.species().id(), false, st.pendingShards());
        prefs(context).edit().putLong("dummy_start_ms", nowMs).apply();
        return st.pendingShards();
    }

    /** 몬스터·보스 반격 공격력 (잡몹도 위협적으로 강화!). */
    static int enemyAttackDamage(int worldIdx, int wave, int loopCount, boolean isBoss) {
        double scale = Math.pow(1.42, Math.max(0, worldIdx)) * (1.0 + loopCount * 0.40);
        double waveScale = 1.0 + (Math.max(1, wave) - 1) * 0.14;
        double base = isBoss ? 24.0 : 12.0;
        return Math.max(4, (int) Math.round(base * scale * waveScale * GameData.number("enemy.attack", 1)));
    }

    // =========================================================================
    // 4. 1~10 웨이브 & 하드 스테이지 보스전 (보스 격파 시 다음 스테이지 해금!)
    // =========================================================================

    static int highestClearedStage(Context context) {
        if (context == null) return 0;
        return Math.max(0, prefs(context).getInt("highest_cleared_stage", 0));
    }

    /** 보스 격파로 해금됐거나 레벨 조건을 만족하면 스테이지 입장 가능! */
    static boolean isStageUnlocked(Context context, int worldIdx, int playerLevel) {
        if (worldIdx <= 0) return true;
        if (worldIdx >= SsmGameEngine.WORLDS.size()) return false;
        if (highestClearedStage(context) >= worldIdx) return true;
        return playerLevel >= SsmGameEngine.WORLDS.get(worldIdx).requiredLevel();
    }

    static int currentWave(Context context, String worldId) {
        if (context == null || worldId == null) return 1;
        return Math.max(1, prefs(context).getInt("wave_" + worldId, 1));
    }

    static int waveClearLoop(Context context, String worldId) {
        if (context == null || worldId == null) return 0;
        return Math.max(0, prefs(context).getInt("loop_" + worldId, 0));
    }

    static boolean isBossRetryReady(Context context, String worldId) {
        if (context == null || worldId == null) return false;
        return prefs(context).getBoolean("boss_retry_" + worldId, false);
    }

    static void markBossFailedRetreat(Context context, String worldId) {
        if (context == null || worldId == null) return;
        prefs(context).edit()
                .putInt("wave_" + worldId, 9)
                .putBoolean("boss_retry_" + worldId, true)
                .apply();
    }

    static void startBossRetry(Context context, String worldId) {
        if (context == null || worldId == null) return;
        prefs(context).edit()
                .putInt("wave_" + worldId, 10)
                .putBoolean("boss_retry_" + worldId, false)
                .apply();
    }

    static int recordWaveClear(Context context, String worldId, boolean bossCleared) {
        if (context == null || worldId == null) return 1;
        SharedPreferences p = prefs(context);
        int cur = currentWave(context, worldId);
        int loop = waveClearLoop(context, worldId);
        int nextWave = cur + 1;
        if (bossCleared) {
            nextWave = 1;
            loop++;
            int wIdx = AnimalCatalog.worldIndexOf(worldId);
            int highest = Math.max(highestClearedStage(context), wIdx + 1);
            p.edit()
                    .putInt("wave_" + worldId, nextWave)
                    .putInt("loop_" + worldId, loop)
                    .putInt("highest_cleared_stage", highest)
                    .putBoolean("boss_retry_" + worldId, false)
                    .apply();
            return nextWave;
        }
        if (nextWave > 10) {
            // 보스 재도전 대기 상태일 때는 9웨이브에서 반복 파밍
            nextWave = isBossRetryReady(context, worldId) ? 9 : 10;
        }
        p.edit().putInt("wave_" + worldId, nextWave).apply();
        return nextWave;
    }

    /** 하드 난이도 밸런스: 잡몹·보스 모두 촘촘하게 스케일링! */
    static int monsterMaxHp(int worldIdx, int wave, int loopCount, boolean isBoss) {
        double stageScale = Math.pow(isBoss ? 2.10 : 1.85, Math.max(0, worldIdx))
                * (1.0 + loopCount * (isBoss ? 0.95 : 0.70));
        double waveScale = 1.0 + (Math.max(1, wave) - 1) * 0.24;
        double base = isBoss ? 720.0 : 95.0;
        return (int) Math.min(Integer.MAX_VALUE / 4, Math.max(70L, Math.round(base * stageScale * waveScale * GameData.number("enemy.hp", 1))));
    }

    static int monsterKillCoins(int worldIdx, int wave, boolean isBoss, String skinId) {
        float base = (isBoss ? 8.0f : 0.55f) * (1f + worldIdx * 0.14f + (wave - 1) * 0.02f);
        if ("calico".equals(skinId)) base *= 1.04f;
        if ("golden_king".equals(skinId)) base *= 1.06f;
        return Math.max(1, (int)Math.round(base * GameData.number("rewards.coins", 1)));
    }

    static int monsterKillXp(int worldIdx, int wave, boolean isBoss) {
        float base = (isBoss ? 28f : 1.75f) * (1f + worldIdx * 0.35f + (wave - 1) * 0.06f);
        return Math.max(1, Math.round(base));
    }

    // =========================================================================
    // 5. 포켓몬식 비공개 분기 진화 (Lv.5 / Lv.15 / Lv.35)
    // =========================================================================

    static int completedEvolutionTier(Context context) {
        if (context == null) return 0;
        return prefs(context).getInt("evo_tier_done", 0);
    }

    /**
     * 현재 레벨에서 발동 대기 중인 진화 단계(1: Lv.5, 2: Lv.15, 3: Lv.35) 반환. 없으면 0.
     */
    static int pendingEvolutionTier(Context context, int playerLevel) {
        int done = completedEvolutionTier(context);
        if (done < 1 && playerLevel >= 5) return 1;
        if (done < 2 && playerLevel >= 15) return 2;
        if (done < 3 && playerLevel >= 35) return 3;
        return 0;
    }

    static List<EvolutionBranch> evolutionChoices(int tier) {
        List<EvolutionBranch> out = new ArrayList<>(2);
        for (EvolutionBranch b : EVOLUTION_BRANCHES) {
            if (b.tier() == tier) out.add(b);
        }
        return out;
    }

    static EvolutionBranch branchBySkinId(String skinId) {
        if (skinId == null) return null;
        for (EvolutionBranch b : EVOLUTION_BRANCHES) {
            if (b.skinId().equals(skinId)) return b;
        }
        return null;
    }

    static Set<String> unlockedEvolutionSkins(Context context) {
        Set<String> out = new LinkedHashSet<>();
        out.add("cheese");
        if (context == null) return out;
        Set<String> saved = prefs(context).getStringSet("evo_unlocked_skins", null);
        if (saved != null) out.addAll(saved);
        return out;
    }

    static boolean isEvolutionRevealed(Context context, String skinId) {
        if ("cheese".equals(skinId)) return true;
        return unlockedEvolutionSkins(context).contains(skinId);
    }

    /** 실루엣 중 하나를 선택해 진화 완료! 선택한 진화 형태만 공개·해금되며 즉시 변신. */
    static EvolutionBranch completeEvolution(Context context, int tier, String chosenSkinId) {
        if (context == null) return null;
        EvolutionBranch chosen = branchBySkinId(chosenSkinId);
        if (chosen == null || chosen.tier() != tier) return null;
        Set<String> unlocked = new LinkedHashSet<>(unlockedEvolutionSkins(context));
        unlocked.add(chosen.skinId());
        prefs(context).edit()
                .putInt("evo_tier_done", Math.max(completedEvolutionTier(context), tier))
                .putStringSet("evo_unlocked_skins", unlocked)
                .apply();
        DopamineEngine.selectSkin(context, chosen.skinId());
        PixelCatSprites.setActiveSkin(chosen.skinId());
        return chosen;
    }

    static String formatDps(float dps) {
        if (dps >= 10_000f) return String.format(Locale.KOREA, "%.1fK", dps / 1000f);
        return String.format(Locale.KOREA, "%d", Math.round(dps));
    }

    static String starsString(int rank) {
        int r = Math.max(1, Math.min(MAX_STAR_RANK, rank));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r; i++) sb.append("★");
        return sb.toString();
    }
}
