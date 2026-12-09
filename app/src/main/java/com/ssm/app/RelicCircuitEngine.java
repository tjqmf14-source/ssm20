package com.ssm.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 3슬롯 RPG 유물 연쇄 회로 엔진 (9종 유물 · Lv.1~10 강화 · 영구 패시브 스탯 · 2/3단 풀공명 시너지).
 * 유한 회로 규칙: 파생 타격은 새로운 루트 회로를 재점화하지 않아 무한 루프 0%.
 */
final class RelicCircuitEngine {
    enum Event { HIT, CRITICAL, ACORN, LIGHTNING, FLAME, FROST, SHADE, HEAL, STAR }

    enum Role {
        TRIGGER("기동", 0xffe05d22),
        AMPLIFY("증폭", 0xff3b82b6),
        FINISH("피니시", 0xff8a5ce0);

        final String label;
        final int color;
        Role(String label, int color) { this.label = label; this.color = color; }
    }

    enum Tier {
        RARE("희귀", 0xff4a88b8),
        EPIC("에픽", 0xff8a5ce0),
        LEGEND("전설", 0xffe08a1e);

        final String label;
        final int color;
        Tier(String label, int color) { this.label = label; this.color = color; }
    }

    static final int MAX_RELIC_LEVEL = 10;

    record Relic(
            String id, String name, String description, String item, boolean starter,
            Role role, Tier tier,
            float baseAtk, float baseDef, float baseHp, float baseCrit, float baseCoinBonus,
            int forgeCost
    ) {
        float atkAt(int lv) { return Math.round(baseAtk * levelScale(lv) * 10f) / 10f; }
        float defAt(int lv) { return Math.round(baseDef * levelScale(lv) * 10f) / 10f; }
        float hpAt(int lv) { return Math.round(baseHp * levelScale(lv) * 10f) / 10f; }
        float critAt(int lv) { return baseCrit * levelScale(lv); }
        float coinBonusAt(int lv) { return baseCoinBonus * levelScale(lv); }

        String passiveLabel(int lv) {
            List<String> parts = new ArrayList<>();
            float a = atkAt(lv), d = defAt(lv), h = hpAt(lv);
            float cr = critAt(lv) * 100f;
            float cb = coinBonusAt(lv) * 100f;
            if (a > 0.01f) parts.add(String.format(Locale.US, "공+%.1f", a));
            if (d > 0.01f) parts.add(String.format(Locale.US, "방+%.1f", d));
            if (h > 0.01f) parts.add(String.format(Locale.US, "HP+%.1f", h));
            if (cr > 0.01f) parts.add(String.format(Locale.US, "치+%.1f%%", cr));
            if (cb > 0.01f) parts.add(String.format(Locale.US, "코인+%.1f%%", cb));
            return String.join(" · ", parts);
        }
    }

    record Proc(String relicId, Event event, float power, int color, String label) {}

    record ResonanceSummary(
            int linkedSteps,
            float powerMult,
            float cooldownSec,
            String title,
            String hint,
            float totalAtk,
            float totalDef,
            float totalHp,
            float totalCrit,
            float totalCoinBonus
    ) {}

    static final List<Relic> CATALOG = List.of(
            new Relic("acorn_core", "도토리 심장", "치명타 → 단단한 도토리 강타 (공격력 22%+)", "식비", true,
                    Role.TRIGGER, Tier.RARE, 0.4f, 0.0f, 1.5f, 0.002f, 0f, 0),
            new Relic("claw_sigil", "황금 발톱 인장", "모든 타격 → 냥이 발톱 기동 (공격력 18%+)", "생활", true,
                    Role.TRIGGER, Tier.RARE, 0.5f, 0.1f, 1.2f, 0.003f, 0f, 0),
            new Relic("storm_coil", "폭풍 코일", "도토리 → 연쇄 번개 타격 (공격력 32%+)", "구독", true,
                    Role.AMPLIFY, Tier.RARE, 0.3f, 0.2f, 1.8f, 0.001f, 0f, 0),
            new Relic("echo_bell", "메아리 종", "번개 처치 → 냥이 그림자 분신 (공격력 38%+)", "문화", true,
                    Role.FINISH, Tier.EPIC, 0.3f, 0.0f, 1.2f, 0.004f, 0.006f, 0),
            new Relic("ember_charm", "불씨 부적", "도토리 → 화염 폭발 강타 (공격력 30%+)", "주거", false,
                    Role.AMPLIFY, Tier.EPIC, 0.6f, 0.3f, 2.0f, 0.002f, 0f, 1100),
            new Relic("frost_amulet", "서리 수정 목걸이", "도토리 → 빙결 충격파 + 강력 넉백 (공격력 32%+)", "교통", false,
                    Role.AMPLIFY, Tier.EPIC, 0.4f, 0.6f, 4.0f, 0.001f, 0f, 1400),
            new Relic("life_leaf", "생명의 잎", "번개·불꽃·빙결 → 최대 HP 4%+ 즉시 회복", "의료", false,
                    Role.FINISH, Tier.EPIC, 0.1f, 0.4f, 3.8f, 0f, 0f, 1300),
            new Relic("mirror_prism", "거울 프리즘", "도토리·불꽃·빙결 → 거울 분신 소환 (공격력 38%+)", "쇼핑", false,
                    Role.FINISH, Tier.LEGEND, 0.8f, 0.2f, 2.5f, 0.005f, 0f, 2200),
            new Relic("star_compass", "성운 나침반", "번개·불꽃·빙결 → 성운 별빛 낙하 (공격력 48%+)", "카페", false,
                    Role.FINISH, Tier.LEGEND, 1.0f, 0.3f, 3.0f, 0.006f, 0.010f, 2800)
    );

    static final float COOLDOWN_SEC = 1.5f;

    private RelicCircuitEngine() {}

    static float levelScale(int lv) {
        int clamped = Math.max(1, Math.min(MAX_RELIC_LEVEL, lv));
        return 1.0f + (clamped - 1) * 0.04f;
    }

    static float procPowerScale(int lv) {
        int clamped = Math.max(1, Math.min(MAX_RELIC_LEVEL, lv));
        return 1.0f + (clamped - 1) * 0.03f;
    }

    static int upgradeCost(Relic relic, int currentLevel) {
        if (relic == null || currentLevel >= MAX_RELIC_LEVEL) return 0;
        int base = switch (relic.tier()) {
            case LEGEND -> 450;
            case EPIC -> 320;
            case RARE -> 220;
        };
        int n = Math.max(0, currentLevel - 1);
        return base + n * 180 + n * n * 45;
    }

    static Relic find(String id) {
        if (id == null) return null;
        for (Relic relic : CATALOG) if (relic.id().equals(id)) return relic;
        return null;
    }

    /** 장착된 3슬롯의 실시간 연쇄 개수·공명 배수·영구 패시브 스탯 합산 평가! */
    static ResonanceSummary evaluateCircuit(List<String> equipped, Map<String, Integer> levels) {
        float atk = 0f, def = 0f, hp = 0f;
        float crit = 0f, coin = 0f;
        Set<String> seen = new HashSet<>();
        if (equipped != null) {
            for (int i = 0; i < Math.min(3, equipped.size()); i++) {
                Relic r = find(equipped.get(i));
                if (r == null || !seen.add(r.id())) continue;
                int lv = levels != null ? levels.getOrDefault(r.id(), 1) : 1;
                atk += r.atkAt(lv);
                def += r.defAt(lv);
                hp += r.hpAt(lv);
                crit += r.critAt(lv);
                coin += r.coinBonusAt(lv);
            }
        }
        Run sim = new Run(equipped, true, levels, 1.0f);
        int linked = 0;
        while (sim.next(true) != null && linked < 3) linked++;

        float mult;
        float cd;
        String title;
        String hint;
        if (linked >= 3) {
            mult = 1.12f;
            cd = 1.25f;
            title = "🔥 3단 풀공명 활성! (위력 +12% · 쿨 1.25초)";
            hint = "완벽한 [기동 → 증폭 → 피니시] 연쇄가 완성됐어요!";
        } else if (linked == 2) {
            mult = 1.05f;
            cd = 1.38f;
            title = "⚡ 2단 연쇄 공명 (위력 +5% · 쿨 1.38초)";
            hint = "3번 슬롯에 피니시 유물을 맞추면 3단 풀공명이 열려요!";
        } else if (linked == 1) {
            mult = 1.00f;
            cd = COOLDOWN_SEC;
            title = "✨ 1단 단독 발동 (기본 쿨 1.5초)";
            hint = "2번에 증폭(폭풍/불씨/서리), 3번에 피니시 유물을 연결해 보세요!";
        } else {
            mult = 1.00f;
            cd = COOLDOWN_SEC;
            title = "⚠️ 연쇄 연결 끊김";
            hint = "1번 슬롯에 기동 유물(도토리 심장·황금 발톱 인장)을 배치하세요!";
        }
        return new ResonanceSummary(linked, mult, cd, title, hint, atk, def, hp, crit, coin);
    }

    static final class Run {
        private final List<String> slots = new ArrayList<>();
        private final Map<String, Integer> levels;
        private final float resonanceMult;
        private int cursor;
        private Event current;

        Run(List<String> equipped, boolean critical) {
            this(equipped, critical, Collections.emptyMap(), 1.0f);
        }

        Run(List<String> equipped, boolean critical, Map<String, Integer> levels, float resonanceMult) {
            this.levels = levels == null ? Collections.emptyMap() : levels;
            this.resonanceMult = Math.max(1.0f, resonanceMult);
            Set<String> seen = new HashSet<>();
            if (equipped != null) {
                for (int i = 0; i < Math.min(3, equipped.size()); i++) {
                    String id = equipped.get(i);
                    if (find(id) != null && seen.add(id)) slots.add(id);
                }
            }
            current = critical ? Event.CRITICAL : Event.HIT;
        }

        Proc next(boolean previousKilled) {
            while (cursor < slots.size()) {
                String id = slots.get(cursor++);
                int lv = levels.getOrDefault(id, 1);
                float scale = procPowerScale(lv) * resonanceMult;
                Proc effect = switch (id) {
                    case "acorn_core" -> current == Event.CRITICAL
                            ? new Proc(id, Event.ACORN, 0.35f * scale, 0xffe6a84e, "🌰 도토리 강타!") : null;
                    case "claw_sigil" -> (current == Event.HIT || current == Event.CRITICAL)
                            ? new Proc(id, Event.ACORN, 0.28f * scale, 0xfff8cc46, "🐾 황금 발톱!") : null;
                    case "storm_coil" -> current == Event.ACORN
                            ? new Proc(id, Event.LIGHTNING, 0.55f * scale, 0xff8fe3ff, "⚡ 연쇄 번개!") : null;
                    case "echo_bell" -> current == Event.LIGHTNING && previousKilled
                            ? new Proc(id, Event.SHADE, 0.65f * scale, 0xffc9a1ff, "🔔 그림자 분신!") : null;
                    case "ember_charm" -> current == Event.ACORN
                            ? new Proc(id, Event.FLAME, 0.50f * scale, 0xffff9a51, "🔥 화염 폭발!") : null;
                    case "frost_amulet" -> current == Event.ACORN
                            ? new Proc(id, Event.FROST, 0.52f * scale, 0xff7ce6ff, "❄️ 서리 빙결!") : null;
                    case "life_leaf" -> (current == Event.LIGHTNING || current == Event.FLAME || current == Event.FROST)
                            ? new Proc(id, Event.HEAL, Math.min(0.22f, 0.06f * scale), 0xff8cf0a4, "🌿 생명 회복!") : null;
                    case "mirror_prism" -> (current == Event.ACORN || current == Event.FLAME || current == Event.FROST)
                            ? new Proc(id, Event.SHADE, 0.65f * scale, 0xffc9a1ff, "💎 거울 분신!") : null;
                    case "star_compass" -> (current == Event.LIGHTNING || current == Event.FLAME || current == Event.FROST)
                            ? new Proc(id, Event.STAR, 0.85f * scale, 0xffffe26b, "🧭 성운 별빛!") : null;
                    default -> null;
                };
                if (effect != null) {
                    current = effect.event();
                    return effect;
                }
            }
            return null;
        }
    }

    static String formatSlotFlow(List<String> slots) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            if (i > 0) sb.append(" ━━▶ ");
            Relic r = (slots != null && i < slots.size()) ? find(slots.get(i)) : null;
            sb.append(r == null ? String.format(Locale.KOREA, "[%d 빈칸]", i + 1) : ("[" + r.name() + "]"));
        }
        return sb.toString();
    }
}
