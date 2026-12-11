package com.ssm.app;

import android.graphics.Bitmap;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 월드 10단계 × 각 10종 = 총 100종의 서로 다른 실제 동물 친구 카탈로그 및
 * 30가지 고유 해부학적 체형 + 종별 파츠 + 1px 균일 외곽선 8비트 픽셀 생성기.
 * (단순 색깔놀이 없이 귀·꼬리·뿔·부리·날개·등껍질·갈기·목 길이·무늬를 종별로 개별 표현)
 */
final class AnimalCatalog {
    private static final int OUTLINE = 0xff2b1d16;
    private static final int EYE = 0xff1e1410;
    private static final int BLUSH = 0xfff596ae;
    private static final int GOLD = 0xfff8d55c;
    private static final int WHITE = 0xfffffdf7;
    private static final int RED = 0xffe45662;

    enum Shape {
        RABBIT, TINY_BIRD, WATERFOWL, LONG_DOG, FLUFFY_SHEEP,
        HORNED_GOAT, PIG_BODY, RODENT_ROUND, CALF_BOVINE, BUSHY_SQUIRREL,
        FOX_CANID, SPINY_HEDGEHOG, DEER_ANTLER, LONG_WEASEL, SWOOP_BIRD,
        TALL_WADER, PEACOCK_PHEASANT, HORSE_EQUINE, FROG_AMPHIB, SHELL_CREATURE,
        LIZARD_TAIL, RAPTOR_WING, UPRIGHT_HOP, BEAR_HEAVY, MONKEY_CLIMB,
        SEAL_AQUATIC, GIRAFFE_TALL, ELEPHANT_BIG, BIG_CAT, BEETLE_GLOW
    }

    // 종별 고유 해부학적 파츠 비트 플래그
    static final int F_NONE = 0;
    static final int F_HORN_BRANCH = 1;       // 갈라진 사슴뿔
    static final int F_HORN_PALM = 1 << 1;    // 말코손바닥사슴 넓은 뿔
    static final int F_HORN_SPIRAL = 1 << 2;  // 큰뿔양 나선뿔
    static final int F_HORN_SINGLE = 1 << 3;  // 유니콘·일각고래 외뿔
    static final int F_ANTENNA = 1 << 4;      // 달팽이 더듬이 / 아홀로틀 아가미
    static final int F_MASK = 1 << 5;         // 너구리·판다·오소리·나무늘보 얼굴 마스크
    static final int F_CREST = 1 << 6;        // 딱따구리·공작·메추라기·불사조 머리 깃/벼슬
    static final int F_STRIPES = 1 << 7;      // 호랑이·얼룩말·줄다람쥐 줄무늬
    static final int F_SPOTS = 1 << 8;        // 꽃사슴·기린·설표범·젖소·도롱뇽 점박이
    static final int F_MANE = 1 << 9;         // 사자·말·와피티·멧돼지 갈기
    static final int F_TUSKS = 1 << 10;       // 멧돼지 엄니 / 바다코끼리 긴 상아
    static final int F_RING_TAIL = 1 << 11;   // 너구리·레서판다 줄무늬 꼬리
    static final int F_FAN_TAIL = 1 << 12;    // 공작 부채꼬리 / 비버·오리너구리 납작꼬리
    static final int F_LONG_BEAK = 1 << 13;   // 벌새·물총새·큰부리새·펠리컨·왜가리 특화 부리
    static final int F_GLOW = 1 << 14;        // 반딧불·별빛용 발광 포인트
    static final int F_EAR_TUFT = 1 << 15;    // 스라소니 귀 붓털 / 수리부엉이 귀깃
    static final int F_CRESCENT = 1 << 16;    // 반달가슴곰 V무늬
    static final int F_RED_NOSE = 1 << 17;    // 순록 빨간코 / 원숭이 붉은 얼굴
    static final int F_FLOP_EARS = 1 << 18;   // 웰시코기·코알라·코끼리 큰 귀 강조

    enum MoveStyle { STROLL, HOP, FLY, WANDER }

    /** 100종 동물마다 실제 생태에 맞춘 12가지 고유 움직임 모션 프로필. */
    enum MotionKind {
        SPRING_HOP("깡충 점프", 7.5f, 1.08f),
        FROG_BOING("개구리 대도약", 6.0f, 0.95f),
        WADDLE_SWAY("뒤뚱뒤뚱", 5.8f, 0.85f),
        GALLOP_BOUND("경쾌한 질주", 8.2f, 1.35f),
        SCURRY_DART("총총 다다닥", 11.5f, 1.42f),
        HEAVY_STOMP("묵직 쿵쿵", 3.6f, 0.68f),
        CREEP_SLITHER("엉금엉금", 3.2f, 0.52f),
        DIGNIFIED_STRIDE("우아한 걸음", 4.6f, 0.92f),
        TROTTING_BOUNCE("통통 발랄", 6.8f, 1.06f),
        FLUTTER_DART("파닥파닥 비행", 14.0f, 1.18f),
        GLIDE_SOAR("웅장한 활강", 5.5f, 1.05f),
        MYSTIC_FLOAT("신비 부유", 6.2f, 1.00f);

        final String label;
        final float animRate;
        final float speedMult;

        MotionKind(String label, float animRate, float speedMult) {
            this.label = label;
            this.animRate = animRate;
            this.speedMult = speedMult;
        }
    }

    /** 실제 동물 크기를 거지 키우기(24×20, catScale=2.8dp) 기준으로 통일감 있는 5단계 비율로 반영 (외곽선 굵기 편차 최소화!). */
    enum SizeTier {
        TINY(1.00f, 1.95f, "초소형"),
        SMALL(1.00f, 2.25f, "소형"),
        MEDIUM(1.06f, 2.50f, "중형"),
        LARGE(1.20f, 2.65f, "대형"),
        GIANT(1.38f, 2.80f, "초대형");

        final float bodyRatio;
        final float renderDp;
        final String label;

        SizeTier(float bodyRatio, float renderDp, String label) {
            this.bodyRatio = bodyRatio;
            this.renderDp = renderDp;
            this.label = label;
        }
    }

    /** 도감 동물 5단계 희귀도 (방치 일꾼 생산 배수 및 도감 테두리·출현 연출 연동). */
    enum Rarity {
        COMMON("일반", 0xff6e8570, 0xffeef4ea, 1.15f),
        RARE("레어", 0xff3b87d6, 0xffe6f2fc, 1.30f),
        EPIC("에픽", 0xff8b5ce0, 0xfff1eaff, 1.55f),
        UNIQUE("유니크", 0xffd96b27, 0xfffdebd8, 1.85f),
        MYTHIC("전설 성수 👑", 0xffd49412, 0xfffff4cc, 2.50f);

        final String label;
        final int color;
        final int bgColor;
        final float idleMult;

        Rarity(String label, int color, int bgColor, float idleMult) {
            this.label = label;
            this.color = color;
            this.bgColor = bgColor;
            this.idleMult = idleMult;
        }
    }

    record Species(
            String id,
            String name,
            int worldIndex,     // 0..9 (SsmGameEngine.WORLDS 인덱스), 10 = 전설 성수
            Shape shape,
            int features,
            int primary,        // 주 털/몸 색
            int secondary,      // 배/얼굴/하이라이트 색
            int accent,         // 귀/부리/무늬/꼬리 포인트 색
            MoveStyle moveStyle
    ) {
        String dexId() { return "ani_" + id; }
        boolean isFlyer() { return moveStyle == MoveStyle.FLY; }
        boolean isHopper() { return moveStyle == MoveStyle.HOP; }
        boolean isMythic() { return worldIndex >= 10; }
        SizeTier sizeTier() { return resolveSizeTier(this); }
        MotionKind motionKind() { return resolveMotionKind(this); }
        Rarity rarity() { return resolveRarity(this); }
    }

    static Rarity resolveRarity(Species s) {
        if (s == null) return Rarity.COMMON;
        if (s.worldIndex() >= 10) return Rarity.MYTHIC;
        return switch (s.id()) {
            case "UNICORN", "GRIFFIN", "PHOENIX", "STAR_DRAGON", "NARWHAL",
                 "PANDA", "ELEPHANT", "GIRAFFE", "LION_CUB", "TIGER_CUB",
                 "SNOW_LEOPARD", "PEACOCK", "MOOSE", "POLAR_BEAR",
                 "GOLDEN_RETRIEVER", "WHITE_STAG", "SAKURA_FOX", "CRYSTAL_TURTLE",
                 "GOLDEN_EAGLE", "MAPLE_BEAR", "MOON_WHALE", "ICE_DRAGON",
                 "CLOUD_PEGASUS", "AURORA_DEER" -> Rarity.UNIQUE;
            case "RED_PANDA", "FOX", "ARCTIC_FOX", "WOLF", "LYNX", "FLAMINGO",
                 "SWAN", "CRANE", "OWL", "SNOW_OWL", "PENGUIN", "KOALA",
                 "AXOLOTL", "PLATYPUS", "TOUCAN", "ZEBRA", "BEAR", "REINDEER",
                 "ELK", "CAPYBARA", "ALPACA", "EAGLE", "FALCON", "SEAL", "WALRUS",
                 "SAMOYED", "FLYING_SQUIRREL", "PINK_SWAN", "GLOW_FROG", "CONDOR",
                 "RED_DEER", "SEA_OTTER", "BELUGA", "CHEETAH", "COSMIC_OWL" -> Rarity.EPIC;
            case "CORGI", "SHIBA", "HUSKY", "DEER", "FAWN", "RACCOON", "OTTER",
                 "BEAVER", "BADGER", "FERRET", "HEDGEHOG", "CHAMELEON", "KINGFISHER",
                 "PARROT", "HUMMINGBIRD", "PONY", "LLAMA", "MEERKAT", "WALLABY",
                 "QUOKKA", "SLOTH", "PUFFIN", "PELICAN", "HERON", "MACAQUE",
                 "BIGHORN", "MTN_GOAT", "SNOW_HARE", "FIREFLY_BUG", "TURTLE",
                 "BEAGLE", "POMERANIAN", "RED_FOX", "PINE_OWL", "LOVEBIRD",
                 "CHERRY_BUNNY", "MOSS_SNAIL", "TREE_FROG", "IBEX", "KESTREL",
                 "AUTUMN_FOX", "MAPLE_SQUIRREL", "MANDARIN_DUCK", "MOON_SWAN",
                 "ARCTIC_WOLF", "ICE_PENGUIN", "CLOUD_LLAMA", "SUN_PARROT",
                 "STAR_FOX", "AURORA_CAT" -> Rarity.RARE;
            default -> Rarity.COMMON;
        };
    }

    static MotionKind resolveMotionKind(Species s) {
        if (s == null) return MotionKind.TROTTING_BOUNCE;
        return switch (s.id()) {
            // 1. 깡충 탄력 점프
            case "BUNNY", "SNOW_HARE", "WALLABY", "QUOKKA", "FAWN", "LUNAR_KIRIN" -> MotionKind.SPRING_HOP;
            // 2. 개구리 꾹→퍽 대도약
            case "FROG", "TOAD" -> MotionKind.FROG_BOING;
            // 3. 뒤뚱뒤뚱 펭귄·오리·돼지·물범 걸음
            case "PENGUIN", "DUCK", "PLATYPUS", "PIGLET", "BEAVER", "WALRUS", "SEAL" -> MotionKind.WADDLE_SWAY;
            // 4. 경쾌한 질주·구보 (말·사슴·늑대·맹수·백호)
            case "PONY", "ZEBRA", "UNICORN", "DEER", "REINDEER", "ELK", "MOOSE",
                 "WOLF", "LION_CUB", "TIGER_CUB", "SNOW_LEOPARD", "LYNX", "WHITE_TIGER_GOD" -> MotionKind.GALLOP_BOUND;
            // 5. 총총 다다닥 질주 & 경계 멈춤
            case "SQUIRREL", "CHIPMUNK", "HAMSTER", "GUINEA_PIG", "WEASEL", "FERRET",
                 "MARTEN", "MEERKAT", "MOLE", "CHICK", "QUAIL", "PTARMIGAN", "MARMOT" -> MotionKind.SCURRY_DART;
            // 6. 묵직 쿵쿵 거인 걸음 (곰·코끼리·현무)
            case "BEAR", "POLAR_BEAR", "PANDA", "ELEPHANT", "GIRAFFE", "BOAR",
                 "CAPYBARA", "CALF", "BLACK_TORTOISE" -> MotionKind.HEAVY_STOMP;
            // 7. 엉금엉금 파동 기어감
            case "TURTLE", "SNAIL", "SALAMANDER", "CHAMELEON", "GECKO", "AXOLOTL",
                 "SLOTH", "ARMADILLO", "HEDGEHOG", "FIREFLY_BUG" -> MotionKind.CREEP_SLITHER;
            // 8. 우아한 장다리·공작·알파카 걸음
            case "FLAMINGO", "CRANE", "SWAN", "HERON", "PELICAN", "PEACOCK",
                 "PHEASANT", "ALPACA", "LLAMA" -> MotionKind.DIGNIFIED_STRIDE;
            // 9. 파닥파닥 작은 새 급선회 비행
            case "SPARROW", "BIRD", "SWALLOW", "PARROT", "HUMMINGBIRD",
                 "WOODPECKER", "KINGFISHER", "PUFFIN" -> MotionKind.FLUTTER_DART;
            // 10. 웅장한 활강 비행 (맹금류·부엉이·박쥐·그리핀)
            case "EAGLE", "FALCON", "OWL", "SNOW_OWL", "BAT", "TOUCAN", "GRIFFIN" -> MotionKind.GLIDE_SOAR;
            // 11. 신비로운 부유 유영 + 별빛 잔상 (청룡·주작 포함!)
            case "PHOENIX", "STAR_DRAGON", "NARWHAL", "AZURE_DRAGON", "VERMILION_BIRD" -> MotionKind.MYSTIC_FLOAT;
            // 12. 발랄한 통통 트롯 (시바견·코기·여우·너구리·양·염소·원숭이 등)
            default -> MotionKind.TROTTING_BOUNCE;
        };
    }

    /**
     * GC 할당 없이 종별 모션 변형(out[0]=scaleX, out[1]=scaleY, out[2]=rollDeg, out[3]=bobPx)을 계산.
     */
    static void computeMotionTransform(Species s, float phase, float airOffsetY, float vy,
                                       boolean moving, float px, float[] out) {
        MotionKind kind = resolveMotionKind(s);
        float sx = 1f, sy = 1f, roll = 0f, bob = 0f;
        boolean airborne = airOffsetY > px * 0.8f;

        switch (kind) {
            case SPRING_HOP -> {
                if (airborne) {
                    float stretch = Math.max(-0.12f, Math.min(0.20f, vy / Math.max(1f, px * 230f)));
                    sx = 1f - stretch * 0.60f;
                    sy = 1f + stretch;
                    roll = Math.max(-16f, Math.min(14f, -vy / Math.max(1f, px * 18f)));
                } else if (moving) {
                    float cycle = (phase * 3.4f) % 1.0f;
                    if (cycle < 0.22f) { // 도약 직전 웅크림 예비동작!
                        float sq = (float) Math.sin((cycle / 0.22f) * Math.PI);
                        sx = 1f + sq * 0.14f;
                        sy = 1f - sq * 0.14f;
                    } else {
                        float arc = (float) Math.sin(((cycle - 0.22f) / 0.78f) * Math.PI);
                        sx = 1f - arc * 0.08f;
                        sy = 1f + arc * 0.12f;
                        bob = arc * px * 4.2f;
                        roll = (cycle < 0.6f ? -7f : 6f) * arc;
                    }
                }
            }
            case FROG_BOING -> {
                if (airborne) {
                    sx = 0.82f;
                    sy = 1.24f;
                    roll = Math.max(-18f, Math.min(16f, -vy / Math.max(1f, px * 15f)));
                } else {
                    float crouch = 0.5f + 0.5f * (float) Math.sin(phase * 4.5f);
                    sx = 1f + crouch * 0.18f;
                    sy = 1f - crouch * 0.18f;
                    bob = (crouch < 0.2f ? (0.2f - crouch) * px * 10f : 0f);
                }
            }
            case WADDLE_SWAY -> {
                float w = (float) Math.sin(phase * (moving ? 7.2f : 3.4f));
                roll = w * (moving ? 14.0f : 6.5f);
                bob = Math.abs(w) * px * (moving ? 1.8f : 0.5f);
                sx = 1f + Math.abs(w) * 0.06f;
                sy = 1f - Math.abs(w) * 0.05f;
            }
            case GALLOP_BOUND -> {
                float g = (float) Math.sin(phase * (moving ? 8.6f : 3.2f));
                float gc = (float) Math.cos(phase * (moving ? 8.6f : 3.2f));
                if (moving) {
                    roll = gc * 11.5f;
                    bob = Math.max(0f, g) * px * 4.2f;
                    sx = 1f + g * 0.11f;
                    sy = 1f - g * 0.07f;
                } else {
                    sy = 1f + g * 0.04f;
                }
            }
            case SCURRY_DART -> {
                float cycle = phase % 2.4f;
                boolean darting = moving && cycle < 1.65f;
                if (darting) {
                    float f = (float) Math.sin(phase * 15.5f);
                    bob = Math.abs(f) * px * 1.6f;
                    roll = f * 4.8f;
                    sx = 1.06f;
                    sy = 0.94f;
                } else {
                    // 쫑긋 서서 두리번거리는 경계 포즈!
                    sx = 0.93f;
                    sy = 1.09f;
                    roll = (float) Math.sin(phase * 3.5f) * 3.0f;
                }
            }
            case HEAVY_STOMP -> {
                float sWave = (float) Math.sin(phase * (moving ? 3.3f : 1.8f));
                float impact = 1f - Math.abs(sWave);
                roll = sWave * (moving ? 5.2f : 2.2f);
                bob = Math.abs(sWave) * px * (moving ? 1.1f : 0.25f);
                sx = 1f + impact * (moving ? 0.08f : 0.03f);
                sy = 1f - impact * (moving ? 0.08f : 0.03f);
            }
            case CREEP_SLITHER -> {
                // 달팽이·거북·도마뱀 특유의 아코디언 신축 기어가기
                float inch = (float) Math.sin(phase * (moving ? 4.0f : 2.2f));
                sx = 1f + inch * (moving ? 0.12f : 0.05f);
                sy = 1f - inch * (moving ? 0.08f : 0.03f);
            }
            case DIGNIFIED_STRIDE -> {
                float d = (float) Math.sin(phase * (moving ? 4.2f : 2.2f));
                roll = d * (moving ? 4.2f : 2.0f);
                sy = 1f + Math.abs(d) * 0.06f;
                bob = Math.abs(d) * px * (moving ? 1.5f : 0.4f);
            }
            case FLUTTER_DART -> {
                boolean isHum = s != null && "HUMMINGBIRD".equals(s.id());
                float freq = isHum ? 18f : 10f;
                bob = (float) Math.sin(phase * freq) * px * (isHum ? 1.5f : 2.6f);
                roll = (float) Math.cos(phase * 5.2f) * (isHum ? 5f : 11f);
                sy = 1f + (float) Math.sin(phase * freq) * 0.06f;
            }
            case GLIDE_SOAR -> {
                float gl = (float) Math.sin(phase * 2.6f);
                bob = gl * px * 4.5f;
                roll = (float) Math.cos(phase * 2.6f) * 13.5f;
                sx = 1.05f;
            }
            case MYSTIC_FLOAT -> {
                float mf = (float) Math.sin(phase * 3.4f);
                bob = mf * px * 5.2f;
                roll = (float) Math.sin(phase * 2.1f) * 7.5f;
                float pulse = 1f + (float) Math.sin(phase * 4.5f) * 0.045f;
                sx = pulse;
                sy = pulse;
            }
            case TROTTING_BOUNCE -> {
                float t = (float) Math.sin(phase * (moving ? 6.8f : 3.2f));
                bob = Math.abs(t) * px * (moving ? 2.1f : 0.6f);
                roll = t * (moving ? 5.6f : 2.4f);
                sx = 1f - Math.abs(t) * 0.03f;
                sy = 1f + Math.abs(t) * 0.04f;
            }
        }
        out[0] = sx;
        out[1] = sy;
        out[2] = roll;
        out[3] = bob;
    }

    static SizeTier resolveSizeTier(Species s) {
        if (s == null) return SizeTier.SMALL;
        // 종별 실제 크기에 맞춘 정밀 분류 (고양이 = MEDIUM 기준)
        return switch (s.id()) {
            // 초소형 (고양이보다 훨씬 작음)
            case "CHICK", "SPARROW", "HAMSTER", "SQUIRREL", "BIRD", "SWALLOW", "PARROT",
                 "GUINEA_PIG", "HUMMINGBIRD", "FROG", "SNAIL", "SALAMANDER", "MOLE", "GECKO",
                 "TOAD", "CHIPMUNK", "QUAIL", "KINGFISHER", "BAT", "FIREFLY_BUG", "AXOLOTL",
                 "PTARMIGAN" -> SizeTier.TINY;
            // 소형 (고양이보다 살짝 작음)
            case "BUNNY", "DUCK", "HEDGEHOG", "WOODPECKER", "WEASEL", "TURTLE", "CHAMELEON",
                 "FERRET", "ARMADILLO", "MARMOT", "MEERKAT", "MARTEN", "BEAVER", "PLATYPUS",
                 "SNOW_HARE", "TOUCAN", "QUOKKA", "PUFFIN" -> SizeTier.SMALL;
            // 중형 (고양이급 체격: 시바견·웰시코기·공작새·여우·너구리·펭귄·양 등)
            case "CORGI", "SHEEP", "GOAT", "PIGLET", "FOX", "RACCOON", "BADGER", "SHIBA",
                 "PEACOCK", "FALCON", "WALLABY", "PHEASANT", "RED_PANDA", "TANUKI", "MACAQUE",
                 "OTTER", "OWL", "PENGUIN", "ARCTIC_FOX", "SNOW_OWL", "HUSKY", "KOALA",
                 "SLOTH", "LION_CUB", "TIGER_CUB", "LYNX" -> SizeTier.MEDIUM;
            // 대형 (고양이보다 확연히 큼: 꼬마 조랑말·사슴·알파카·늑대·홍학·순록·불사조 등)
            case "CALF", "DEER", "BOAR", "FLAMINGO", "FAWN", "ALPACA", "PONY", "EAGLE",
                 "MTN_GOAT", "LLAMA", "BIGHORN", "CRANE", "CAPYBARA", "SWAN", "PELICAN",
                 "HERON", "SEAL", "REINDEER", "WOLF", "SNOW_LEOPARD", "NARWHAL",
                 "GRIFFIN", "PHOENIX", "LUNAR_KIRIN" -> SizeTier.LARGE;
            // 초대형 (압도적 대형 동물 + 4대 전설 성수!)
            case "BEAR", "ELK", "POLAR_BEAR", "WALRUS", "PANDA", "GIRAFFE", "ELEPHANT",
                 "ZEBRA", "MOOSE", "UNICORN", "STAR_DRAGON",
                 "AZURE_DRAGON", "WHITE_TIGER_GOD", "VERMILION_BIRD", "BLACK_TORTOISE" -> SizeTier.GIANT;
            default -> switch (s.shape()) {
                case TINY_BIRD, FROG_AMPHIB, BEETLE_GLOW -> SizeTier.TINY;
                case RABBIT, RODENT_ROUND, SHELL_CREATURE, LIZARD_TAIL, SPINY_HEDGEHOG,
                     BUSHY_SQUIRREL, LONG_WEASEL, SWOOP_BIRD, WATERFOWL -> SizeTier.SMALL;
                case BEAR_HEAVY, GIRAFFE_TALL, ELEPHANT_BIG -> SizeTier.GIANT;
                case HORSE_EQUINE, DEER_ANTLER, CALF_BOVINE, TALL_WADER, SEAL_AQUATIC -> SizeTier.LARGE;
                default -> SizeTier.MEDIUM;
            };
        };
    }

    /** 거지 키우기(dp*3.0f)와 균형 맞는 동물별 픽셀 렌더 스케일 반환. */
    static int renderScale(Species s, float density) {
        SizeTier tier = resolveSizeTier(s);
        return Math.max(2, Math.round(density * tier.renderDp));
    }

    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(480);

    static final List<Species> ALL = List.of(
            // ===== 월드 1: 거지 키우기 마을 (0) — 20종 =====
            sp("BUNNY", "하얀 토끼", 0, Shape.RABBIT, F_NONE, 0xfffffdf7, 0xfff0e6d2, 0xfff79ab0, MoveStyle.HOP),
            sp("CHICK", "아기 병아리", 0, Shape.TINY_BIRD, F_NONE, 0xfff8d55c, 0xfffff1a8, 0xffe8883a, MoveStyle.HOP),
            sp("DUCK", "들판 오리", 0, Shape.WATERFOWL, F_NONE, 0xfffffdf7, 0xffe6e2d5, 0xfff29a38, MoveStyle.STROLL),
            sp("CORGI", "웰시코기", 0, Shape.LONG_DOG, F_FLOP_EARS, 0xffe89643, 0xfffffdf7, 0xffb86228, MoveStyle.STROLL),
            sp("SHEEP", "몽글 양", 0, Shape.FLUFFY_SHEEP, F_NONE, 0xfffffcf5, 0xff5a463b, 0xffd9cfc0, MoveStyle.STROLL),
            sp("GOAT", "아기 염소", 0, Shape.HORNED_GOAT, F_NONE, 0xfff2ece1, 0xffd9cbb8, 0xff8c7561, MoveStyle.HOP),
            sp("PIGLET", "꽃돼지", 0, Shape.PIG_BODY, F_NONE, 0xfff7b5c4, 0xffffdce4, 0xffe07b94, MoveStyle.STROLL),
            sp("SPARROW", "참새", 0, Shape.TINY_BIRD, F_MASK, 0xffa6764c, 0xfff2e6d5, 0xff5c3e29, MoveStyle.FLY),
            sp("HAMSTER", "볼빵빵 햄스터", 0, Shape.RODENT_ROUND, F_NONE, 0xffe8b068, 0xfffff7e6, 0xffb87838, MoveStyle.WANDER),
            sp("CALF", "얼룩 송아지", 0, Shape.CALF_BOVINE, F_SPOTS, 0xfffffdf7, 0xfff7b8c4, 0xff3b322e, MoveStyle.STROLL),
            sp("ROOSTER", "아침 수탉", 0, Shape.PEACOCK_PHEASANT, F_CREST | F_RED_NOSE, 0xffe05a3a, 0xfff8d55c, 0xff3d7a58, MoveStyle.STROLL),
            sp("HEN", "알품는 암탉", 0, Shape.WATERFOWL, F_CREST, 0xffd98a4a, 0xfff7e3c2, 0xffe04e58, MoveStyle.WANDER),
            sp("GOOSE", "거위", 0, Shape.WATERFOWL, F_LONG_BEAK, 0xfff5f3ed, 0xffd5d1c8, 0xffe8883a, MoveStyle.STROLL),
            sp("BEAGLE", "비글 강아지", 0, Shape.LONG_DOG, F_FLOP_EARS | F_SPOTS, 0xffc97d42, 0xfffffdf7, 0xff4a3324, MoveStyle.HOP),
            sp("POMERANIAN", "포메라니안", 0, Shape.FLUFFY_SHEEP, F_NONE, 0xfff2b866, 0xfffff2d6, 0xffb86b2c, MoveStyle.HOP),
            sp("SAMOYED", "사모예드", 0, Shape.LONG_DOG, F_MANE, 0xfffffdf7, 0xffeef4f8, 0xfff79ab0, MoveStyle.STROLL),
            sp("GOLDEN_RETRIEVER", "골든 리트리버", 0, Shape.LONG_DOG, F_FLOP_EARS, 0xfff2b84b, 0xffffeac2, 0xffb87328, MoveStyle.STROLL),
            sp("DONKEY", "아기 당나귀", 0, Shape.HORSE_EQUINE, F_MANE, 0xff9aa4ad, 0xffe3e8ed, 0xff5a646e, MoveStyle.STROLL),
            sp("BLACK_SHEEP", "까만 몽글양", 0, Shape.FLUFFY_SHEEP, F_NONE, 0xff3d3735, 0xff6e625c, 0xfff5ead6, MoveStyle.STROLL),
            sp("PIGEON", "마을 비둘기", 0, Shape.TINY_BIRD, F_NONE, 0xff9aa4ad, 0xffe6edf2, 0xff5ca364, MoveStyle.FLY),

            // ===== 월드 2: 초록숲 (1) — 20종 =====
            sp("SQUIRREL", "다람쥐", 1, Shape.BUSHY_SQUIRREL, F_NONE, 0xffb8622a, 0xfff5d7ad, 0xff7a3b18, MoveStyle.HOP),
            sp("BIRD", "파랑새", 1, Shape.SWOOP_BIRD, F_NONE, 0xff5eb3db, 0xffc7ebfa, 0xfff4c24e, MoveStyle.FLY),
            sp("FOX", "아기 여우", 1, Shape.FOX_CANID, F_NONE, 0xffe57835, 0xfffffdf7, 0xff8a3b19, MoveStyle.STROLL),
            sp("HEDGEHOG", "고슴도치", 1, Shape.SPINY_HEDGEHOG, F_NONE, 0xff75533c, 0xfff0dec7, 0xff4a3324, MoveStyle.WANDER),
            sp("DEER", "꽃사슴", 1, Shape.DEER_ANTLER, F_HORN_BRANCH | F_SPOTS, 0xffc98549, 0xfff5e3c6, 0xff754a29, MoveStyle.STROLL),
            sp("WOODPECKER", "딱따구리", 1, Shape.SWOOP_BIRD, F_CREST | F_LONG_BEAK, 0xff383a42, 0xfffffdf7, 0xffe34646, MoveStyle.FLY),
            sp("RACCOON", "너구리", 1, Shape.FOX_CANID, F_MASK | F_RING_TAIL, 0xff8c8882, 0xffe6e1d8, 0xff383533, MoveStyle.WANDER),
            sp("BOAR", "아기 멧돼지", 1, Shape.PIG_BODY, F_TUSKS | F_MANE, 0xff6b503e, 0xff9c7c63, 0xff3d2c22, MoveStyle.STROLL),
            sp("BADGER", "오소리", 1, Shape.LONG_WEASEL, F_MASK | F_STRIPES, 0xff54565c, 0xfff5f3ee, 0xff2b2c30, MoveStyle.WANDER),
            sp("WEASEL", "족제비", 1, Shape.LONG_WEASEL, F_NONE, 0xffd18c45, 0xfffaf0d7, 0xff7d4b22, MoveStyle.HOP),
            sp("FLYING_SQUIRREL", "하늘다람쥐", 1, Shape.BUSHY_SQUIRREL, F_FLOP_EARS, 0xffc49c78, 0xfffff7eb, 0xff6e523a, MoveStyle.FLY),
            sp("RED_FOX", "붉은숲 여우", 1, Shape.FOX_CANID, F_RING_TAIL, 0xffd94e32, 0xfffff2e0, 0xff3b241c, MoveStyle.STROLL),
            sp("PINE_OWL", "솔부엉이", 1, Shape.RAPTOR_WING, F_EAR_TUFT, 0xff7a5c43, 0xffd9c2a3, 0xfff8d55c, MoveStyle.FLY),
            sp("BLUE_JAY", "어치새", 1, Shape.SWOOP_BIRD, F_CREST, 0xff4688c9, 0xfffffdf7, 0xff2b3847, MoveStyle.FLY),
            sp("FOREST_HARE", "숲산토끼", 1, Shape.RABBIT, F_NONE, 0xffa67c52, 0xffe8d5b7, 0xff6e482c, MoveStyle.HOP),
            sp("FIELD_MOUSE", "들판 생쥐", 1, Shape.RODENT_ROUND, F_NONE, 0xff9c8c7c, 0xffe6dcd0, 0xfff79ab0, MoveStyle.WANDER),
            sp("ROBIN", "울새", 1, Shape.TINY_BIRD, F_NONE, 0xff8c6e54, 0xffe86b35, 0xfffffdf7, MoveStyle.FLY),
            sp("MAGPIE", "까치", 1, Shape.SWOOP_BIRD, F_FAN_TAIL, 0xff2b323d, 0xfffffdf7, 0xff499be3, MoveStyle.FLY),
            sp("SKUNK", "줄무늬 스컹크", 1, Shape.BUSHY_SQUIRREL, F_STRIPES, 0xff2e2c30, 0xfffffdf7, 0xff5a585e, MoveStyle.WANDER),
            sp("WHITE_STAG", "백록 사슴", 1, Shape.DEER_ANTLER, F_HORN_BRANCH | F_GLOW, 0xfffffdf7, 0xffdff2e6, 0xfff8d55c, MoveStyle.STROLL),

            // ===== 월드 3: 벚꽃 언덕 (2) — 20종 =====
            sp("SHIBA", "시바견", 2, Shape.LONG_DOG, F_NONE, 0xffde8f43, 0xfffff7e6, 0xffa85e25, MoveStyle.STROLL),
            sp("SWALLOW", "제비", 2, Shape.SWOOP_BIRD, F_FAN_TAIL, 0xff2f3b59, 0xfffffdf7, 0xffd65645, MoveStyle.FLY),
            sp("FLAMINGO", "홍학", 2, Shape.TALL_WADER, F_LONG_BEAK, 0xfff58ca8, 0xffffcad8, 0xff382c2e, MoveStyle.STROLL),
            sp("FAWN", "아기 노루", 2, Shape.DEER_ANTLER, F_SPOTS, 0xffd99b62, 0xfffff5e3, 0xff8c5a32, MoveStyle.HOP),
            sp("PARROT", "사랑앵무", 2, Shape.SWOOP_BIRD, F_CREST, 0xff62c472, 0xfff8e15c, 0xff499be3, MoveStyle.FLY),
            sp("ALPACA", "알파카", 2, Shape.FLUFFY_SHEEP, F_MANE, 0xfff7efe1, 0xffd9c3a5, 0xff9e7e5c, MoveStyle.STROLL),
            sp("PEACOCK", "공작새", 2, Shape.PEACOCK_PHEASANT, F_CREST | F_FAN_TAIL, 0xff2e8a8a, 0xff48b878, 0xfff7c948, MoveStyle.STROLL),
            sp("GUINEA_PIG", "기니피그", 2, Shape.RODENT_ROUND, F_SPOTS, 0xfffff7eb, 0xffe38b46, 0xff593d2b, MoveStyle.WANDER),
            sp("HUMMINGBIRD", "벌새", 2, Shape.TINY_BIRD, F_LONG_BEAK, 0xff3ab58b, 0xff7ce3b4, 0xffe85684, MoveStyle.FLY),
            sp("PONY", "꼬마 조랑말", 2, Shape.HORSE_EQUINE, F_MANE, 0xffc77b4a, 0xfff5dec2, 0xff633720, MoveStyle.STROLL),
            sp("SAKURA_FOX", "벚꽃 여우", 2, Shape.FOX_CANID, F_GLOW, 0xffffc2d4, 0xfffffdf7, 0xffe86b8a, MoveStyle.HOP),
            sp("CHERRY_BUNNY", "복숭아 토끼", 2, Shape.RABBIT, F_NONE, 0xffffd6e0, 0xfffff5f8, 0xffe86b8a, MoveStyle.HOP),
            sp("LOVEBIRD", "모란앵무", 2, Shape.TINY_BIRD, F_NONE, 0xff78cf6b, 0xfff57896, 0xfff8d55c, MoveStyle.FLY),
            sp("COCKATIEL", "왕관앵무", 2, Shape.SWOOP_BIRD, F_CREST, 0xfffff5d6, 0xfff8d55c, 0xffe86b35, MoveStyle.FLY),
            sp("PINK_SWAN", "분홍 백조", 2, Shape.TALL_WADER, F_NONE, 0xffffdce6, 0xfffffdf7, 0xffe86b8a, MoveStyle.STROLL),
            sp("CANARY", "노랑 카나리아", 2, Shape.TINY_BIRD, F_NONE, 0xfff8e15c, 0xfffff7b8, 0xffe89643, MoveStyle.FLY),
            sp("AKITA", "아키타견", 2, Shape.LONG_DOG, F_NONE, 0xffe8a65a, 0xfffffdf7, 0xffa65728, MoveStyle.STROLL),
            sp("CHINCHILLA", "친칠라", 2, Shape.RODENT_ROUND, F_FLOP_EARS, 0xffb8c0c8, 0xffeef2f5, 0xff6e757d, MoveStyle.HOP),
            sp("WHITE_DOVE", "하얀 꽃비둘기", 2, Shape.SWOOP_BIRD, F_NONE, 0xfffffdf7, 0xfff2e8ee, 0xfff79ab0, MoveStyle.FLY),
            sp("MINI_HORSE", "조랑 망아지", 2, Shape.HORSE_EQUINE, F_SPOTS, 0xffe8c296, 0xfffff5e6, 0xff8c5228, MoveStyle.HOP),

            // ===== 월드 4: 버섯 계곡 (3) — 20종 =====
            sp("FROG", "청개구리", 3, Shape.FROG_AMPHIB, F_NONE, 0xff62b858, 0xffb8e68c, 0xff347536, MoveStyle.HOP),
            sp("TURTLE", "숲거북", 3, Shape.SHELL_CREATURE, F_SPOTS, 0xff5a8c52, 0xff85b869, 0xff4c3d2e, MoveStyle.WANDER),
            sp("SNAIL", "달팽이", 3, Shape.SHELL_CREATURE, F_ANTENNA, 0xffc98955, 0xffe6cfa8, 0xff85512b, MoveStyle.WANDER),
            sp("SALAMANDER", "도롱뇽", 3, Shape.LIZARD_TAIL, F_SPOTS, 0xff3a3c42, 0xff5a5c63, 0xfff7c948, MoveStyle.WANDER),
            sp("MOLE", "두더지", 3, Shape.RODENT_ROUND, F_RED_NOSE, 0xff544844, 0xff85746e, 0xfff596ae, MoveStyle.WANDER),
            sp("CHAMELEON", "카멜레온", 3, Shape.LIZARD_TAIL, F_CREST | F_STRIPES, 0xff55b86b, 0xff9be07b, 0xff348258, MoveStyle.WANDER),
            sp("GECKO", "도마뱀붙이", 3, Shape.LIZARD_TAIL, F_NONE, 0xffe8b054, 0xfffce3a6, 0xffb36b2c, MoveStyle.STROLL),
            sp("TOAD", "두꺼비", 3, Shape.FROG_AMPHIB, F_SPOTS, 0xff8c7254, 0xffc4ad8d, 0xff574430, MoveStyle.HOP),
            sp("FERRET", "페럿", 3, Shape.LONG_WEASEL, F_MASK, 0xffede3d1, 0xff594336, 0xff382921, MoveStyle.HOP),
            sp("ARMADILLO", "아르마딜로", 3, Shape.SPINY_HEDGEHOG, F_STRIPES, 0xffa68a73, 0xffd9c3ad, 0xff6e5847, MoveStyle.WANDER),
            sp("GLOW_FROG", "반짝 독개구리", 3, Shape.FROG_AMPHIB, F_SPOTS | F_GLOW, 0xff58a8e8, 0xffa8e0f7, 0xfff8d55c, MoveStyle.HOP),
            sp("MOSS_SNAIL", "이끼 달팽이", 3, Shape.SHELL_CREATURE, F_ANTENNA, 0xff5ca364, 0xff92cc78, 0xff6e4028, MoveStyle.WANDER),
            sp("TREE_FROG", "황금 청개구리", 3, Shape.FROG_AMPHIB, F_NONE, 0xfff8c846, 0xfffff2a6, 0xff5ca364, MoveStyle.HOP),
            sp("IGUANA", "초록 이구아나", 3, Shape.LIZARD_TAIL, F_CREST, 0xff4fa85a, 0xff92cc78, 0xff2b5c34, MoveStyle.STROLL),
            sp("BEETLE_STAG", "사슴벌레", 3, Shape.BEETLE_GLOW, F_HORN_BRANCH, 0xff3b2a24, 0xff6e4838, 0xffe8a846, MoveStyle.WANDER),
            sp("RHINO_BEETLE", "장수풍뎅이", 3, Shape.BEETLE_GLOW, F_HORN_SINGLE, 0xff4d3228, 0xff85543e, 0xfff8c846, MoveStyle.WANDER),
            sp("LADYBUG", "무당벌레", 3, Shape.BEETLE_GLOW, F_SPOTS, 0xffe04e58, 0xffff9ab0, 0xff2b1d16, MoveStyle.FLY),
            sp("PANGOLIN", "천산갑", 3, Shape.SPINY_HEDGEHOG, F_STRIPES, 0xff8c6647, 0xffbfa07c, 0xff4d3624, MoveStyle.WANDER),
            sp("NEWT", "붉은배 영원", 3, Shape.LIZARD_TAIL, F_NONE, 0xff3d4047, 0xffe05a46, 0xfff8c846, MoveStyle.WANDER),
            sp("CRYSTAL_TURTLE", "수정 등껍질거북", 3, Shape.SHELL_CREATURE, F_GLOW, 0xff8d6ec4, 0xffc4a8f0, 0xfff8d55c, MoveStyle.WANDER),

            // ===== 월드 5: 푸른 능선 (4) — 20종 =====
            sp("EAGLE", "검독수리", 4, Shape.RAPTOR_WING, F_LONG_BEAK, 0xff593f2e, 0xfffffdf7, 0xfff2ba42, MoveStyle.FLY),
            sp("MTN_GOAT", "산양", 4, Shape.HORNED_GOAT, F_MANE, 0xffe8eef2, 0xffc2cdd4, 0xff4f575e, MoveStyle.HOP),
            sp("MARMOT", "마멋", 4, Shape.RODENT_ROUND, F_NONE, 0xffa67c52, 0xffe3c8a1, 0xff593e28, MoveStyle.WANDER),
            sp("LLAMA", "라마", 4, Shape.HORSE_EQUINE, F_FLOP_EARS, 0xffe8d5b7, 0xfffff7eb, 0xff8f6845, MoveStyle.STROLL),
            sp("FALCON", "송골매", 4, Shape.RAPTOR_WING, F_MASK, 0xff5a6e82, 0xffe8edf2, 0xfff2c24e, MoveStyle.FLY),
            sp("MEERKAT", "미어캣", 4, Shape.UPRIGHT_HOP, F_MASK | F_STRIPES, 0xffd9b07c, 0xfff5e3c2, 0xff5c412b, MoveStyle.WANDER),
            sp("WALLABY", "왈라비", 4, Shape.UPRIGHT_HOP, F_NONE, 0xffb88358, 0xffe8cfb0, 0xff6e482c, MoveStyle.HOP),
            sp("PHEASANT", "꿩", 4, Shape.PEACOCK_PHEASANT, F_RED_NOSE, 0xffa85232, 0xff3d7a58, 0xfff2ba49, MoveStyle.STROLL),
            sp("BIGHORN", "큰뿔양", 4, Shape.HORNED_GOAT, F_HORN_SPIRAL, 0xff9e8368, 0xffe8dcc8, 0xffc7a675, MoveStyle.STROLL),
            sp("CRANE", "두루미", 4, Shape.TALL_WADER, F_CREST | F_LONG_BEAK, 0xfffffdf7, 0xff32363d, 0xffe34646, MoveStyle.STROLL),
            sp("CONDOR", "안데스 콘도르", 4, Shape.RAPTOR_WING, F_MANE | F_LONG_BEAK, 0xff2e323b, 0xfffffdf7, 0xffe05a5a, MoveStyle.FLY),
            sp("GOLDEN_EAGLE", "황금 독수리", 4, Shape.RAPTOR_WING, F_CREST | F_GLOW, 0xffd48f2a, 0xfff8d55c, 0xfffff7e6, MoveStyle.FLY),
            sp("IBEX", "절벽 아이벡스", 4, Shape.HORNED_GOAT, F_HORN_SPIRAL, 0xff8c735c, 0xffd9c8b4, 0xff4a3b2e, MoveStyle.HOP),
            sp("KESTREL", "황조롱이", 4, Shape.SWOOP_BIRD, F_SPOTS, 0xffc96e3b, 0xffe8d5b8, 0xff4a586e, MoveStyle.FLY),
            sp("COYOTE", "고원 코요테", 4, Shape.FOX_CANID, F_NONE, 0xffb89c78, 0xfff2e6d5, 0xff6e5842, MoveStyle.STROLL),
            sp("PRAIRIE_DOG", "프레리독", 4, Shape.RODENT_ROUND, F_NONE, 0xffd4a66e, 0xfff5e3c2, 0xff755336, MoveStyle.WANDER),
            sp("KANGAROO", "캥거루", 4, Shape.UPRIGHT_HOP, F_NONE, 0xffc97a42, 0xfff2d9b8, 0xff754222, MoveStyle.HOP),
            sp("PUMA", "바위산 퓨마", 4, Shape.BIG_CAT, F_NONE, 0xffc99a62, 0xfff2dec2, 0xff7a5736, MoveStyle.STROLL),
            sp("STORK", "황새", 4, Shape.TALL_WADER, F_LONG_BEAK, 0xfffffdf7, 0xff2b3038, 0xffe04e58, MoveStyle.STROLL),
            sp("CHAMOIS", "알프스 산양", 4, Shape.HORNED_GOAT, F_MASK, 0xffa67e58, 0xfff2e6d5, 0xff3b2d24, MoveStyle.HOP),

            // ===== 월드 6: 단풍산 (5) — 20종 =====
            sp("RED_PANDA", "레서판다", 5, Shape.BUSHY_SQUIRREL, F_MASK | F_RING_TAIL, 0xffd45e2e, 0xfffff2e0, 0xff4a271c, MoveStyle.STROLL),
            sp("CHIPMUNK", "줄다람쥐", 5, Shape.BUSHY_SQUIRREL, F_STRIPES, 0xffc97d42, 0xfff7e3c2, 0xff4f2c18, MoveStyle.HOP),
            sp("BEAR", "반달가슴곰", 5, Shape.BEAR_HEAVY, F_CRESCENT, 0xff3a3538, 0xff61585c, 0xfffff7e6, MoveStyle.STROLL),
            sp("TANUKI", "너구리개", 5, Shape.FOX_CANID, F_MASK, 0xff997656, 0xffd9c0a3, 0xff3b2d24, MoveStyle.WANDER),
            sp("MACAQUE", "산원숭이", 5, Shape.MONKEY_CLIMB, F_RED_NOSE, 0xff9c7c63, 0xffe8c2a6, 0xffe06e6e, MoveStyle.HOP),
            sp("MARTEN", "담비", 5, Shape.LONG_WEASEL, F_NONE, 0xff754a2b, 0xfff5cf56, 0xff3d2415, MoveStyle.HOP),
            sp("QUAIL", "메추라기", 5, Shape.TINY_BIRD, F_CREST | F_SPOTS, 0xff8f6e52, 0xffd9bfa3, 0xff4a3626, MoveStyle.WANDER),
            sp("ELK", "와피티 사슴", 5, Shape.DEER_ANTLER, F_HORN_BRANCH | F_MANE, 0xffb37d4c, 0xff5c3b24, 0xffd9c39e, MoveStyle.STROLL),
            sp("BEAVER", "비버", 5, Shape.LONG_WEASEL, F_FAN_TAIL, 0xff7a4d30, 0xffb5835a, 0xff472d1e, MoveStyle.WANDER),
            sp("CAPYBARA", "카피바라", 5, Shape.PIG_BODY, F_NONE, 0xff9e7049, 0xffc4986c, 0xff593c26, MoveStyle.STROLL),
            sp("AUTUMN_FOX", "단풍 꼬리여우", 5, Shape.FOX_CANID, F_RING_TAIL, 0xffe05a28, 0xfff8c846, 0xff752a16, MoveStyle.STROLL),
            sp("MAPLE_SQUIRREL", "단풍 다람쥐", 5, Shape.BUSHY_SQUIRREL, F_NONE, 0xffd94e32, 0xfff8d55c, 0xff852818, MoveStyle.HOP),
            sp("RED_DEER", "붉은 사슴", 5, Shape.DEER_ANTLER, F_HORN_BRANCH, 0xffa64d28, 0xffe8c29e, 0xff5c2816, MoveStyle.STROLL),
            sp("GRIZZLY", "갈색 큰곰", 5, Shape.BEAR_HEAVY, F_NONE, 0xff754e32, 0xffa67854, 0xff422818, MoveStyle.STROLL),
            sp("MAPLE_BEAR", "황금 단풍곰", 5, Shape.BEAR_HEAVY, F_CRESCENT | F_GLOW, 0xffd46a28, 0xfff8d55c, 0xff7a3014, MoveStyle.STROLL),
            sp("PORCUPINE", "호저", 5, Shape.SPINY_HEDGEHOG, F_STRIPES, 0xff59473c, 0xfff5ead6, 0xff2b201a, MoveStyle.WANDER),
            sp("BOBCAT", "붉은 스라소니", 5, Shape.BIG_CAT, F_EAR_TUFT, 0xffb86b42, 0xfff2dec2, 0xff5c301c, MoveStyle.HOP),
            sp("GROUSE", "들꿩", 5, Shape.PEACOCK_PHEASANT, F_SPOTS, 0xff8c5a38, 0xffd9b896, 0xffe04e58, MoveStyle.WANDER),
            sp("BUSH_MONKEY", "황금 원숭이", 5, Shape.MONKEY_CLIMB, F_MANE, 0xffe8a846, 0xffffecc2, 0xff9e5422, MoveStyle.HOP),
            sp("PINE_MARTEN", "황금 담비", 5, Shape.LONG_WEASEL, F_NONE, 0xffc97a32, 0xffffe680, 0xff6e3b18, MoveStyle.HOP),

            // ===== 월드 7: 달빛 호수 (6) — 20종 =====
            sp("OTTER", "수달", 6, Shape.LONG_WEASEL, F_NONE, 0xff73543d, 0xffccb095, 0xff422f22, MoveStyle.STROLL),
            sp("SWAN", "백조", 6, Shape.TALL_WADER, F_NONE, 0xfffffdf7, 0xffe1eaf0, 0xfff28e38, MoveStyle.STROLL),
            sp("KINGFISHER", "물총새", 6, Shape.SWOOP_BIRD, F_LONG_BEAK, 0xff2899b8, 0xffe87a38, 0xff1c5e78, MoveStyle.FLY),
            sp("OWL", "수리부엉이", 6, Shape.RAPTOR_WING, F_EAR_TUFT, 0xff8c6647, 0xffe6d0b3, 0xfff7c948, MoveStyle.FLY),
            sp("BAT", "과일박쥐", 6, Shape.RAPTOR_WING, F_FLOP_EARS, 0xff4b445e, 0xff7a6f91, 0xfff2a2b8, MoveStyle.FLY),
            sp("FIREFLY_BUG", "반딧불 풍뎅이", 6, Shape.BEETLE_GLOW, F_GLOW, 0xff3b475e, 0xff627394, 0xffffeb75, MoveStyle.WANDER),
            sp("AXOLOTL", "아홀로틀", 6, Shape.FROG_AMPHIB, F_ANTENNA, 0xffffc2d4, 0xffffe6ee, 0xffe86b94, MoveStyle.WANDER),
            sp("PLATYPUS", "오리너구리", 6, Shape.WATERFOWL, F_FAN_TAIL | F_LONG_BEAK, 0xff6e503b, 0xff9e7c62, 0xff4d5259, MoveStyle.WANDER),
            sp("PELICAN", "펠리컨", 6, Shape.TALL_WADER, F_LONG_BEAK, 0xfff7f4ed, 0xffd9d4c7, 0xfff2b84b, MoveStyle.STROLL),
            sp("HERON", "왜가리", 6, Shape.TALL_WADER, F_CREST | F_LONG_BEAK, 0xff8ea2b5, 0xfffffdf7, 0xff3d4a59, MoveStyle.STROLL),
            sp("MANDARIN_DUCK", "원앙", 6, Shape.WATERFOWL, F_CREST, 0xffe87a38, 0xff2e8a8a, 0xfff8d55c, MoveStyle.STROLL),
            sp("SEA_OTTER", "해달", 6, Shape.LONG_WEASEL, F_NONE, 0xff8c6e58, 0xffe8d9c8, 0xff4a382b, MoveStyle.STROLL),
            sp("MOON_SWAN", "흑조", 6, Shape.TALL_WADER, F_NONE, 0xff2e323d, 0xff545b6e, 0xffe04e58, MoveStyle.STROLL),
            sp("LOON", "아비새", 6, Shape.WATERFOWL, F_SPOTS, 0xff2b3847, 0xfffffdf7, 0xff66b6de, MoveStyle.STROLL),
            sp("BARN_OWL", "가면올빼미", 6, Shape.RAPTOR_WING, F_MASK, 0xffd9b88c, 0xfffffdf7, 0xff8c6647, MoveStyle.FLY),
            sp("DRAGONFLY", "달빛 잠자리", 6, Shape.BEETLE_GLOW, F_GLOW, 0xff499be3, 0xffa8e0f7, 0xfff8d55c, MoveStyle.FLY),
            sp("WATER_TURTLE", "남생이", 6, Shape.SHELL_CREATURE, F_NONE, 0xff3b6e64, 0xff78b8a8, 0xff2b4742, MoveStyle.WANDER),
            sp("MINK", "물가 밍크", 6, Shape.LONG_WEASEL, F_NONE, 0xff4a362c, 0xff7a5c4d, 0xfffffdf7, MoveStyle.HOP),
            sp("CORMORANT", "가마우지", 6, Shape.TALL_WADER, F_LONG_BEAK, 0xff2b3640, 0xff4f6270, 0xfff8c846, MoveStyle.STROLL),
            sp("MOON_WHALE", "달빛 아기고래", 6, Shape.SEAL_AQUATIC, F_GLOW, 0xff4c78b8, 0xffa8e0f7, 0xfff8e26b, MoveStyle.FLY),

            // ===== 월드 8: 눈꽃 설산 (7) — 20종 =====
            sp("PENGUIN", "황제펭귄", 7, Shape.UPRIGHT_HOP, F_NONE, 0xff2e3440, 0xfffffdf7, 0xfff7ba42, MoveStyle.STROLL),
            sp("POLAR_BEAR", "북극곰", 7, Shape.BEAR_HEAVY, F_NONE, 0xfff2f7fa, 0xffd5e3ed, 0xff5a6975, MoveStyle.STROLL),
            sp("ARCTIC_FOX", "북극여우", 7, Shape.FOX_CANID, F_NONE, 0xfff5f9fc, 0xffd9e8f2, 0xff8ca2b5, MoveStyle.HOP),
            sp("SEAL", "하프물범", 7, Shape.SEAL_AQUATIC, F_NONE, 0xffe8f0f5, 0xfffffdf7, 0xff708291, MoveStyle.WANDER),
            sp("REINDEER", "순록", 7, Shape.DEER_ANTLER, F_HORN_BRANCH | F_RED_NOSE, 0xff9c7656, 0xffe8dcc8, 0xffe34646, MoveStyle.STROLL),
            sp("SNOW_OWL", "흰올빼미", 7, Shape.RAPTOR_WING, F_SPOTS, 0xfff7fafc, 0xffd9e4ed, 0xfff7c948, MoveStyle.FLY),
            sp("WALRUS", "바다코끼리", 7, Shape.SEAL_AQUATIC, F_TUSKS, 0xff8f7463, 0xffbfa38f, 0xfffffdf7, MoveStyle.WANDER),
            sp("HUSKY", "시베리안 허스키", 7, Shape.LONG_DOG, F_MASK, 0xff6e7b8a, 0xfffffdf7, 0xff3d4854, MoveStyle.STROLL),
            sp("PTARMIGAN", "뇌조", 7, Shape.TINY_BIRD, F_RED_NOSE, 0xfff7fafc, 0xffdce6ed, 0xffe34646, MoveStyle.HOP),
            sp("SNOW_HARE", "북극토끼", 7, Shape.RABBIT, F_EAR_TUFT, 0xfff2f7fa, 0xffdce8f0, 0xff3b424a, MoveStyle.HOP),
            sp("BELUGA", "흰돌고래 벨루가", 7, Shape.SEAL_AQUATIC, F_GLOW, 0xfff2f9fc, 0xffc7e8f7, 0xff66b6de, MoveStyle.STROLL),
            sp("ARCTIC_WOLF", "설원 늑대", 7, Shape.FOX_CANID, F_MANE, 0xffeef4f8, 0xffc7d8e6, 0xff5a728a, MoveStyle.STROLL),
            sp("ICE_PENGUIN", "아델리 펭귄", 7, Shape.UPRIGHT_HOP, F_MASK, 0xff384659, 0xfffffdf7, 0xff66b6de, MoveStyle.STROLL),
            sp("ERMINE", "북극 흰담비", 7, Shape.LONG_WEASEL, F_NONE, 0xfffffdf7, 0xffe1ebf2, 0xff2b2e38, MoveStyle.HOP),
            sp("MUSK_OX", "사향소", 7, Shape.CALF_BOVINE, F_HORN_SPIRAL | F_MANE, 0xff4d3b32, 0xff7a6254, 0xffd9cfc0, MoveStyle.STROLL),
            sp("SNOW_MONKEY", "온천 눈원숭이", 7, Shape.MONKEY_CLIMB, F_RED_NOSE, 0xffc7bfb8, 0xfff2ece6, 0xffe06e6e, MoveStyle.HOP),
            sp("MALAMUTE", "말라뮤트", 7, Shape.LONG_DOG, F_MANE, 0xff545e6b, 0xfffffdf7, 0xff2e3440, MoveStyle.STROLL),
            sp("LEMMING", "북극 레밍", 7, Shape.RODENT_ROUND, F_SPOTS, 0xffc7a675, 0xfff5e8d0, 0xff59422e, MoveStyle.WANDER),
            sp("SNOW_BUNTING", "눈멧새", 7, Shape.TINY_BIRD, F_NONE, 0xfffffdf7, 0xffb8d4e8, 0xff5a646e, MoveStyle.FLY),
            sp("ICE_DRAGON", "빙하 아기용", 7, Shape.RAPTOR_WING, F_HORN_SINGLE | F_GLOW, 0xff66b6de, 0xffd9f5ff, 0xfffffdf7, MoveStyle.FLY),

            // ===== 월드 9: 구름 위 정상 (8) — 20종 =====
            sp("PANDA", "자이언트 판다", 8, Shape.BEAR_HEAVY, F_MASK | F_STRIPES, 0xfffffdf7, 0xffe8e8e6, 0xff2b2c30, MoveStyle.STROLL),
            sp("KOALA", "코알라", 8, Shape.BEAR_HEAVY, F_FLOP_EARS, 0xff99a1a8, 0xffe8edf0, 0xff464c52, MoveStyle.WANDER),
            sp("SLOTH", "나무늘보", 8, Shape.BEAR_HEAVY, F_MASK, 0xff9e876e, 0xffe8dbc5, 0xff594838, MoveStyle.WANDER),
            sp("TOUCAN", "큰부리새", 8, Shape.SWOOP_BIRD, F_LONG_BEAK, 0xff2b2e38, 0xfff7d448, 0xffe86b35, MoveStyle.FLY),
            sp("QUOKKA", "쿼카", 8, Shape.RODENT_ROUND, F_NONE, 0xffb3845b, 0xffe3c39f, 0xff6b472b, MoveStyle.HOP),
            sp("GIRAFFE", "아기 기린", 8, Shape.GIRAFFE_TALL, F_SPOTS, 0xfff2c55c, 0xfffff0c2, 0xff9e5b28, MoveStyle.STROLL),
            sp("ELEPHANT", "아기 코끼리", 8, Shape.ELEPHANT_BIG, F_FLOP_EARS, 0xff8ea1b3, 0xffc2d1de, 0xfff5b5c4, MoveStyle.STROLL),
            sp("ZEBRA", "얼룩말", 8, Shape.HORSE_EQUINE, F_STRIPES | F_MANE, 0xfffffdf7, 0xffe6e6e6, 0xff2e3038, MoveStyle.STROLL),
            sp("LION_CUB", "아기 사자", 8, Shape.BIG_CAT, F_MANE, 0xffe8aa4d, 0xfffce0a6, 0xffa65e26, MoveStyle.STROLL),
            sp("TIGER_CUB", "아기 호랑이", 8, Shape.BIG_CAT, F_STRIPES, 0xffe88235, 0xfffff0d4, 0xff2e2522, MoveStyle.HOP),
            sp("CHEETAH", "구름 치타", 8, Shape.BIG_CAT, F_SPOTS, 0xfff2c252, 0xfffff2c7, 0xff3b2c20, MoveStyle.HOP),
            sp("CLOUD_LLAMA", "구름 알파카", 8, Shape.FLUFFY_SHEEP, F_GLOW, 0xfffffdf7, 0xffd9f0ff, 0xfff8d55c, MoveStyle.STROLL),
            sp("SUN_PARROT", "태양 금강앵무", 8, Shape.SWOOP_BIRD, F_CREST | F_FAN_TAIL, 0xffe04e58, 0xfff8d55c, 0xff499be3, MoveStyle.FLY),
            sp("HIPPO", "아기 하마", 8, Shape.PIG_BODY, F_NONE, 0xff8c7d94, 0xffc4b8cc, 0xfff79ab0, MoveStyle.STROLL),
            sp("RHINO", "아기 코뿔소", 8, Shape.ELEPHANT_BIG, F_HORN_SINGLE, 0xff858e96, 0xffbcc4cc, 0xfff5ead6, MoveStyle.STROLL),
            sp("OKAPI", "오카피", 8, Shape.GIRAFFE_TALL, F_STRIPES, 0xff753d28, 0xfffffdf7, 0xff3b2016, MoveStyle.STROLL),
            sp("LEMUR", "여우원숭이", 8, Shape.MONKEY_CLIMB, F_RING_TAIL | F_MASK, 0xff9aa4ad, 0xfffffdf7, 0xff2e3238, MoveStyle.HOP),
            sp("WOMBAT", "웜뱃", 8, Shape.RODENT_ROUND, F_NONE, 0xff8c7258, 0xffbfa68c, 0xff4a3b2c, MoveStyle.WANDER),
            sp("MACAW", "청금강앵무", 8, Shape.SWOOP_BIRD, F_LONG_BEAK, 0xff3b8cc4, 0xfff8d55c, 0xff2b5478, MoveStyle.FLY),
            sp("CLOUD_PEGASUS", "구름 페가수스", 8, Shape.HORSE_EQUINE, F_MANE | F_GLOW, 0xfffffdf7, 0xffa8e0f7, 0xfff8d55c, MoveStyle.FLY),

            // ===== 월드 10: 오로라 산맥 (9) — 20종 =====
            sp("WOLF", "은빛 늑대", 9, Shape.FOX_CANID, F_MANE, 0xff94a3b5, 0xffe3ecf5, 0xff4c5b6e, MoveStyle.STROLL),
            sp("LYNX", "스라소니", 9, Shape.BIG_CAT, F_EAR_TUFT | F_SPOTS, 0xffbfa386, 0xfff2e6d5, 0xff5e4938, MoveStyle.HOP),
            sp("SNOW_LEOPARD", "설표범", 9, Shape.BIG_CAT, F_SPOTS, 0xffdce3eb, 0xfff7fafc, 0xff5a6470, MoveStyle.HOP),
            sp("MOOSE", "말코손바닥사슴", 9, Shape.DEER_ANTLER, F_HORN_PALM, 0xff634736, 0xff8f6e58, 0xffc7ab88, MoveStyle.STROLL),
            sp("PUFFIN", "코뿔바다오리", 9, Shape.SWOOP_BIRD, F_LONG_BEAK, 0xff2c3240, 0xfffffdf7, 0xffe86535, MoveStyle.FLY),
            sp("NARWHAL", "일각고래 요정", 9, Shape.SEAL_AQUATIC, F_HORN_SINGLE | F_GLOW, 0xff7db8db, 0xffd9f2ff, 0xfff8d55c, MoveStyle.FLY),
            sp("UNICORN", "꼬마 유니콘", 9, Shape.HORSE_EQUINE, F_HORN_SINGLE | F_MANE | F_GLOW, 0xfffffdf7, 0xffebd9ff, 0xfff8d55c, MoveStyle.HOP),
            sp("GRIFFIN", "아기 그리핀", 9, Shape.RAPTOR_WING, F_MANE | F_LONG_BEAK, 0xffd99e4e, 0xfffff2d4, 0xff8c5522, MoveStyle.FLY),
            sp("PHOENIX", "불사조", 9, Shape.RAPTOR_WING, F_CREST | F_GLOW, 0xffe85638, 0xfff8c846, 0xfffff2a6, MoveStyle.FLY),
            sp("STAR_DRAGON", "별빛 아기 용", 9, Shape.RAPTOR_WING, F_HORN_SINGLE | F_GLOW, 0xff5c7ee0, 0xffa6d8ff, 0xfff8e26b, MoveStyle.FLY),
            sp("STAR_FOX", "은하 여우", 9, Shape.FOX_CANID, F_GLOW, 0xff7d62c4, 0xffd9c8ff, 0xfff8e26b, MoveStyle.HOP),
            sp("COSMIC_OWL", "성운 올빼미", 9, Shape.RAPTOR_WING, F_EAR_TUFT | F_GLOW, 0xff4c3875, 0xffa8e0f7, 0xfff8d55c, MoveStyle.FLY),
            sp("AURORA_CAT", "오로라 고양이", 9, Shape.BIG_CAT, F_GLOW, 0xff58c4b8, 0xffd4f7f2, 0xffc4a8f0, MoveStyle.HOP),
            sp("NEBULA_BUNNY", "달토끼 요정", 9, Shape.RABBIT, F_GLOW, 0xffe8e0ff, 0xfffffdf7, 0xfff8d55c, MoveStyle.HOP),
            sp("GALAXY_SWAN", "은하 백조", 9, Shape.TALL_WADER, F_GLOW, 0xff6688e0, 0xffd9e8ff, 0xfff8e26b, MoveStyle.FLY),
            sp("MOON_WOLF", "월광 늑대", 9, Shape.FOX_CANID, F_CRESCENT | F_GLOW, 0xff3b4d78, 0xffb8d4f2, 0xfff8e26b, MoveStyle.STROLL),
            sp("COMET_BIRD", "혜성 파랑새", 9, Shape.SWOOP_BIRD, F_FAN_TAIL | F_GLOW, 0xff49b8e3, 0xfffff2a6, 0xff8d6ec4, MoveStyle.FLY),
            sp("VOID_PANDA", "별빛 판다", 9, Shape.BEAR_HEAVY, F_MASK | F_GLOW, 0xff3b3254, 0xffd9d0f2, 0xfff8d55c, MoveStyle.STROLL),
            sp("DREAM_ALPACA", "별구름 알파카", 9, Shape.FLUFFY_SHEEP, F_GLOW, 0xffc4a8f0, 0xfffff2fc, 0xfff8d55c, MoveStyle.STROLL),
            sp("AURORA_DEER", "오로라 성록", 9, Shape.DEER_ANTLER, F_HORN_BRANCH | F_GLOW, 0xff48c4a8, 0xffc8f7ee, 0xfff8e26b, MoveStyle.STROLL)
    );

    /** 👑 4대 전설의 성수 (청룡 · 백호 · 주작 · 현무 — 황금 알·황금 츄르·피버 초희귀 조우!) */
    static final List<Species> LEGENDARY_FOUR = List.of(
            sp("AZURE_DRAGON", "청룡 아오류", 10, Shape.RAPTOR_WING, F_HORN_BRANCH | F_GLOW, 0xff28b89a, 0xff9ef0e6, 0xfff8d55c, MoveStyle.FLY),
            sp("WHITE_TIGER_GOD", "백호 시로가", 10, Shape.BIG_CAT, F_STRIPES | F_MANE | F_GLOW, 0xfff4f8fc, 0xffcde8ff, 0xff3b5878, MoveStyle.STROLL),
            sp("VERMILION_BIRD", "주작 아카네", 10, Shape.RAPTOR_WING, F_CREST | F_GLOW, 0xffe83c38, 0xffffb838, 0xfffff29e, MoveStyle.FLY),
            sp("BLACK_TORTOISE", "현무 겐부", 10, Shape.SHELL_CREATURE, F_GLOW, 0xff2c5c6b, 0xff62d4c8, 0xfff8d55c, MoveStyle.WANDER)
    );

    /** 달빛 치유 성수: 3스테이지 중간보스 격퇴로 만나는 독립 지원 동물. */
    static final List<Species> LEGENDARY_HEALERS = List.of(
            sp("LUNAR_KIRIN", "월광 기린 루미아", 10, Shape.DEER_ANTLER,
                    F_HORN_BRANCH | F_MANE | F_GLOW, 0xfff7fff9, 0xff92e5cc, 0xffc4adef, MoveStyle.HOP)
    );

    static List<Species> legends() {
        List<Species> combined = new ArrayList<>(LEGENDARY_FOUR.size() + LEGENDARY_HEALERS.size());
        combined.addAll(LEGENDARY_FOUR);
        combined.addAll(LEGENDARY_HEALERS);
        return combined;
    }

    static List<Species> allWithLegends() {
        List<Species> combined = new ArrayList<>(ALL.size() + LEGENDARY_FOUR.size() + LEGENDARY_HEALERS.size());
        combined.addAll(ALL);
        combined.addAll(legends());
        return GameData.animals(combined);
    }

    static List<Species> regular() {
        List<Species> out=new ArrayList<>();for(Species s:allWithLegends())if(s.worldIndex()<10)out.add(s);return out;
    }
    static List<Species> configuredLegends() {
        List<Species> out=new ArrayList<>();for(Species s:allWithLegends())if(s.worldIndex()>=10)out.add(s);return out;
    }

    static String mythicGuardianHint(Species s) {
        if (s == null) return "";
        return switch (s.id()) {
            case "AZURE_DRAGON" -> "동방의 하늘 성수 · 방치 수익 +35% · 보물 +3●";
            case "WHITE_TIGER_GOD" -> "서방의 번개 성수 · 레이드·보스 +40% · 격퇴 +3●";
            case "VERMILION_BIRD" -> "남방의 불꽃 성수 · 알 부화·피버 충전 2배!";
            case "BLACK_TORTOISE" -> "북방의 별빛 성수 · 오프라인 창고 +4시간 · 잭팟 +0.5x";
            case "LUNAR_KIRIN" -> "3스테이지 중간보스 격퇴 시 합류 · 적 표적과 관계없이 주인공 HP 75% 이하일 때 8초마다 치유";
            default -> "";
        };
    }

    private AnimalCatalog() {}

    private static Species sp(String id, String name, int worldIndex, Shape shape, int features,
                              int primary, int secondary, int accent, MoveStyle moveStyle) {
        return new Species(id, name, worldIndex, shape, features, primary, secondary, accent, moveStyle);
    }

    static int worldIndexOf(String worldId) {
        if (worldId == null) return 0;
        for (int i = 0; i < SsmGameEngine.WORLDS.size(); i++) {
            if (SsmGameEngine.WORLDS.get(i).id().equals(worldId)) return i;
        }
        return 0;
    }

    static List<Species> byWorld(int worldIndex) {
        List<Species> out = new ArrayList<>(10);
        for (Species s : allWithLegends()) {
            if (GameData.enabled(s.id()) && s.worldIndex() == worldIndex) out.add(s);
        }
        return out;
    }

    static Species findById(String id) {
        for (Species s : allWithLegends()) if (s.id().equals(id)) return s;
        return ALL.get(0);
    }

    /**
     * 현재 스테이지(월드) 테마에 100% 어울리는 고유 동물 10종 중 희귀도 가중치로 선택:
     * - 일반(120) · 레어(50) · 에픽(18) · 유니크(2 — 아주 드물게 등장!)
     * - 최근 만난 4종은 가중치를 크게 낮춰(유니크는 0) 중복을 줄이면서도 유니크가 강제 출현하지 않도록 설계!
     */
    static Species pickForWorld(int currentWorldIndex, String[] recentIds, Random rng) {
        int clamped = Math.max(0, Math.min(SsmGameEngine.WORLDS.size() - 1, currentWorldIndex));
        List<Species> pool = byWorld(clamped);
        if (pool.isEmpty()) for (Species s : allWithLegends()) if (GameData.enabled(s.id())) pool.add(s);
        int totalWeight = 0;
        int[] weights = new int[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            Species sp = pool.get(i);
            int w = spawnWeightForRarity(sp.rarity());
            if (containsRecent(recentIds, sp.id())) {
                w = (sp.rarity() == Rarity.UNIQUE) ? 0 : Math.max(2, w / 5);
            }
            weights[i] = w;
            totalWeight += w;
        }
        if (totalWeight <= 0) {
            return pool.get(rng.nextInt(pool.size()));
        }
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (int i = 0; i < pool.size(); i++) {
            acc += weights[i];
            if (roll < acc) return pool.get(i);
        }
        return pool.get(pool.size() - 1);
    }

    static int spawnWeightForRarity(Rarity rarity) {
        if (rarity == null) return 120;
        return switch (rarity) {
            case COMMON -> 120;
            case RARE -> 50;
            case EPIC -> 18;
            case UNIQUE -> 2;
            case MYTHIC -> 1;
        };
    }

    private static boolean containsRecent(String[] recentIds, String id) {
        if (recentIds == null) return false;
        for (String r : recentIds) {
            if (id.equals(r)) return true;
        }
        return false;
    }

    /** 100종 각 동물의 고유 해부학적 실루엣(24×22 고해상도 픽셀 조형) + 명암 + 자동 1px 외곽선 스프라이트 생성. */
    static Bitmap sprite(Species s, int frame) {
        return sprite(s, frame, false);
    }

    /** 반짝이(이로치 ✨) 변종까지 지원하는 24×22 8비트 픽셀 스프라이트 생성 (2프레임, LruCache 캐싱). */
    static Bitmap sprite(Species s, int frame, boolean shiny) {
        Bitmap custom = VisualGameData.sprite(s.id());
        if (custom != null) return custom;
        int f = frame & 1;
        String key = "ani100v2_" + s.id() + "_" + f + (shiny ? "_sh" : "");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;

        int w = 24;
        int h = 22;
        int[][] px = new int[h][w];
        int p = shiny ? toShinyColor(s.primary(), true) : s.primary();
        int sec = shiny ? toShinyColor(s.secondary(), false) : s.secondary();
        int acc = shiny ? GOLD : s.accent();
        int ft = s.features();

        drawSpeciesSculpted(px, s, f, p, sec, acc, ft);

        // 중형·대형·초대형은 본체 그리드를 비율 확장한 뒤 1px 외곽선을 둘러 선 굵기를 거지 키우기와 통일!
        float ratio = s.sizeTier().bodyRatio;
        int[][] finalGrid = ratio > 1.02f ? upscaleBodyGrid(px, w, h, ratio) : px;
        int fw = finalGrid[0].length;
        int fh = finalGrid.length;
        Bitmap bmp = bakeWith1pxOutline(finalGrid, fw, fh);
        if (shiny || s.isMythic()) {
            int sx = Math.max(1, Math.min(fw - 2, f == 0 ? 3 : fw - 4));
            int sy = Math.max(1, Math.min(fh - 2, f == 0 ? 3 : 4));
            bmp.setPixel(sx, sy, WHITE);
            bmp.setPixel(Math.max(0, sx - 1), sy, GOLD);
            bmp.setPixel(Math.min(fw - 1, sx + 1), sy, GOLD);
            bmp.setPixel(sx, Math.max(0, sy - 1), GOLD);
            bmp.setPixel(sx, Math.min(fh - 1, sy + 1), GOLD);
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    private static int toShinyColor(int argb, boolean primary) {
        int r = (argb >> 16) & 0xff;
        int g = (argb >> 8) & 0xff;
        int b = argb & 0xff;
        int targetR = primary ? 0xfa : 0xff;
        int targetG = primary ? 0xd8 : 0xf4;
        int targetB = primary ? 0x6b : 0xcc;
        float t = primary ? 0.56f : 0.45f;
        int nr = Math.min(255, Math.round(r + (targetR - r) * t));
        int ng = Math.min(255, Math.round(g + (targetG - g) * t));
        int nb = Math.min(255, Math.round(b + (targetB - b) * t));
        return 0xff000000 | (nr << 16) | (ng << 8) | nb;
    }

    private static int shade(int argb, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(((argb >> 16) & 0xff) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((argb >> 8) & 0xff) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((argb & 0xff) * factor)));
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }

    private static int tint(int argb, float amount) {
        int r = (argb >> 16) & 0xff;
        int g = (argb >> 8) & 0xff;
        int b = argb & 0xff;
        int nr = Math.min(255, Math.round(r + (255 - r) * amount));
        int ng = Math.min(255, Math.round(g + (255 - g) * amount));
        int nb = Math.min(255, Math.round(b + (255 - b) * amount));
        return 0xff000000 | (nr << 16) | (ng << 8) | nb;
    }

    private static int[][] upscaleBodyGrid(int[][] src, int sw, int sh, float ratio) {
        int innerW = Math.max(sw, Math.round((sw - 2) * ratio));
        int innerH = Math.max(sh, Math.round((sh - 2) * ratio));
        int dw = innerW + 2;
        int dh = innerH + 2;
        int[][] dst = new int[dh][dw];
        for (int y = 0; y < innerH; y++) {
            int sy = Math.min(sh - 1, 1 + (int) Math.floor(y / ratio));
            for (int x = 0; x < innerW; x++) {
                int sx = Math.min(sw - 1, 1 + (int) Math.floor(x / ratio));
                dst[y + 1][x + 1] = src[sy][sx];
            }
        }
        return dst;
    }

    /** 미발견 도감용 실루엣 아이콘 생성. */
    static Bitmap silhouette(Species s) {
        String key = "ani100v2_sil_" + s.id();
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        Bitmap src = sprite(s, 0);
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int c = src.getPixel(x, y);
                if ((c >>> 24) > 0) {
                    out.setPixel(x, y, 0x5542332a);
                }
            }
        }
        CACHE.put(key, out);
        return out;
    }

    /**
     * 24×22 고해상도 8비트 픽셀 조형기:
     * - 둥근 곡선 실루엣(oval/pill/line) + 명암 음영 + 종별 고유 해부학(코·귀·뿔·부리·날개·꼬리·등껍질·갈기)
     * - 같은 Shape 내에서도 실루엣이 크게 다른 대표 동물(펭귄/미어캣/왈라비, 거북/달팽이, 판다/코알라/곰,
     *   부엉이/박쥐/용/불사조/그리핀, 일각고래/바다코끼리/물범, 카피바라/돼지/멧돼지, 오리/오리너구리,
     *   홍학/백조/펠리컨/두루미, 알파카/양, 아홀로틀/개구리 등)을 개별 조형!
     */
    private static void drawSpeciesSculpted(int[][] g, Species sp, int f, int p, int s, int a, int ft) {
        String id = sp.id();
        int step = f == 0 ? 0 : 1;
        int dark = shade(p, 0.76f);
        int light = tint(p, 0.22f);
        int darkA = shade(a, 0.78f);

        // ===== 👑 전설 성수 & 종별 전용 고유 실루엣 우선 처리 =====
        switch (id) {
            case "LUNAR_KIRIN" -> {
                // 루미아: 가는 사슴 다리, 옥빛 가지뿔, 별 이마와 라일락빛 흐르는 갈기.
                int jadeShade = 0xff58b9a9;
                int lilacShade = 0xff9c83cb;
                // 바람에 흐르는 리본 꼬리와 뒷다리 (몸 뒤쪽)
                line(g, 6, 13, 3, 11 - step, a);
                line(g, 3, 11 - step, 1, 14 - step, a);
                set(g, 2, 14 - step, s);
                line(g, 8, 15, 6 - step, 19, jadeShade);
                line(g, 13, 15, 12 + step, 19, jadeShade);
                // 길고 날렵한 순백 몸통 + 옥빛 배, 진주빛 등
                oval(g, 10.0f, 13.5f, 5.1f, 2.8f, p);
                oval(g, 10.5f, 15f, 3.6f, 1.3f, s);
                line(g, 7, 11, 12, 11, WHITE);
                // 솟은 목 뒤로 길게 흘러내리는 두 갈래 갈기
                line(g, 14, 7, 12, 12, lilacShade);
                line(g, 13, 8, 10, 13 + step, a);
                line(g, 12, 11, 9, 14 + step, a);
                pill(g, 13, 8, 16, 14, p);
                line(g, 15, 10, 15, 13, s);
                // 길쭉한 머리, 뾰족 귀, 보석 같은 눈
                oval(g, 17.1f, 7.9f, 3.0f, 2.1f, p);
                line(g, 14, 7, 12, 5, p); set(g, 13, 6, a);
                line(g, 17, 6, 19, 4, p); set(g, 18, 5, s);
                rect(g, 19, 8, 21, 9, p); set(g, 21, 8, jadeShade);
                eye(g, 18, 8, true); set(g, 19, 9, BLUSH);
                // 서로 다른 높이로 뻗은 옥빛 발광 가지뿔
                line(g, 14, 6, 12, 2, s); line(g, 12, 3, 9, 2, s);
                line(g, 12, 3, 13, 1, s); set(g, 9, 1, WHITE);
                line(g, 16, 5, 16, 1, s); line(g, 16, 3, 19, 1, s);
                set(g, 16, 1, WHITE); set(g, 19, 1, WHITE);
                // 이마의 작은 별과 몸의 별자리 룬
                set(g, 16, 6, GOLD); set(g, 15, 7, GOLD);
                set(g, 16, 7, WHITE); set(g, 17, 7, GOLD); set(g, 16, 8, GOLD);
                set(g, 8, 13, a); set(g, 9, 12, a); set(g, 9, 14, WHITE); set(g, 10, 13, a);
                // 가는 앞다리 + 빛나는 옥색 발굽, 프레임별 가벼운 도약
                line(g, 7, 15, 8 + step, 20, p);
                line(g, 14, 14, 16 - step, 20, p);
                rect(g, 7 + step, 20, 9 + step, 20, s);
                rect(g, 15 - step, 20, 17 - step, 20, s);
                set(g, 7 + step, 19, a); set(g, 16 - step, 19, a);
                set(g, 3, 6 + step, WHITE); set(g, 22, 14 - step, s);
                return;
            }
            case "AZURE_DRAGON" -> {
                // 청룡 아오류: S자 하늘을 가르는 에메랄드 동양 용 + 황금 사슴뿔 + 긴 수염 + 빛나는 여의주!
                line(g, 2, 14 - step, 6, 17, p); line(g, 3, 13 - step, 7, 16, s); // 꼬리 물결
                oval(g, 7.2f, 15.5f, 3.2f, 2.2f, p);
                oval(g, 11.4f, 12.2f, 3.6f, 2.5f, p);
                oval(g, 11.4f, 13.5f, 2.4f, 1.3f, s); // 옥빛 배 비늘
                // 등 황금 갈기 지느러미
                set(g, 5, 13, GOLD); set(g, 8, 12, GOLD); set(g, 10, 9, GOLD); set(g, 12, 8, GOLD);
                // 용 머리 + 황금 갈래 뿔 + 용 수염
                oval(g, 16.5f, 8.2f, 3.6f, 2.6f, p);
                line(g, 14, 6, 12, 2, GOLD); set(g, 11, 3, GOLD);
                line(g, 16, 6, 15, 2, GOLD); set(g, 17, 3, GOLD);
                line(g, 19, 9, 22, 11 + step, s); // 긴 용 수염
                eye(g, 17, 7, true);
                set(g, 20, 8, WHITE);
                // 손에 든 황금 여의주 (반짝!)
                oval(g, 18.8f, 15.0f - step, 1.8f, 1.8f, GOLD);
                set(g, 18, 14 - step, WHITE);
                // 구름 발
                oval(g, 8.5f, 18.8f, 2.2f, 1.1f, WHITE);
                oval(g, 14.5f, 18.5f, 2.2f, 1.1f, WHITE);
                return;
            }
            case "WHITE_TIGER_GOD" -> {
                // 백호 시로가: 거대 순백 신수 호랑이 + 청빛 번개 갈기 + 강렬한 푸른 줄무늬 + 번개 꼬리!
                line(g, 5, 13, 2, 8 - step, p); line(g, 2, 8 - step, 4, 6 - step, s); // 번개 꼬리
                oval(g, 10.2f, 13.4f, 5.6f, 3.8f, p);
                oval(g, 11.2f, 15.0f, 3.8f, 1.8f, WHITE);
                // 청빛 번개 목 갈기
                oval(g, 15.2f, 9.5f, 4.4f, 4.2f, s);
                oval(g, 16.6f, 8.8f, 3.6f, 3.2f, p);
                set(g, 14, 5, p); set(g, 18, 5, p);
                // 선명한 흑청 줄무늬
                for (int sx = 7; sx <= 13; sx += 2) { set(g, sx, 11, a); set(g, sx, 12, a); set(g, sx, 13, a); }
                set(g, 16, 6, a); set(g, 17, 6, a); set(g, 15, 7, a);
                // 청빛 신수 눈
                set(g, 17, 8, 0xff28c8ff); set(g, 18, 8, EYE); set(g, 17, 7, WHITE);
                set(g, 20, 10, BLUSH);
                // 번개 앞발 스파크
                rect(g, 6 + step, 16, 8 + step, 20, p); set(g, 7 + step, 20, s);
                rect(g, 13 - step, 16, 15 - step, 20, p); set(g, 14 - step, 20, s);
                set(g, 17, 17 - step, GOLD); set(g, 18, 16 - step, WHITE);
                return;
            }
            case "VERMILION_BIRD" -> {
                // 주작 아카네: 찬란한 진홍·황금 불새 + 5가닥 화려한 화염 꼬리 + 황금 왕관 벼슬!
                line(g, 9, 12, 1, 8 - step, a);
                line(g, 9, 13, 1, 12, s);
                line(g, 9, 14, 2, 16, p);
                line(g, 9, 15, 4, 19 + step, s);
                set(g, 1, 8 - step, WHITE); set(g, 1, 12, GOLD); set(g, 2, 16, GOLD);
                oval(g, 12.6f, 12.0f - step, 4.4f, 3.2f, p);
                oval(g, 13.4f, 12.8f - step, 2.8f, 2.0f, s);
                // 화려한 대형 불꽃 날개
                int wy = f == 0 ? 5 : 14;
                oval(g, 10.6f, wy, 5.4f, 2.8f, p);
                oval(g, 10.4f, wy, 3.8f, 1.8f, s);
                oval(g, 10.2f, wy, 2.0f, 1.0f, a);
                // 우아한 목 & 머리 + 황금 3갈래 벼슬
                rect(g, 15, 7 - step, 17, 11 - step, p);
                oval(g, 17.6f, 7.0f - step, 2.6f, 2.2f, p);
                line(g, 15, 5 - step, 13, 1 - step, GOLD);
                line(g, 17, 5 - step, 17, 1 - step, a);
                line(g, 18, 5 - step, 20, 2 - step, GOLD);
                rect(g, 20, 7 - step, 22, 8 - step, GOLD);
                eye(g, 18, 7 - step, true);
                return;
            }
            case "BLACK_TORTOISE" -> {
                // 현무 겐부: 수정·별빛 등껍질 거북 신수 + 등 위를 감싸고 솟은 푸른 신수 뱀!
                // 거대 수정 육각 등껍질
                oval(g, 10.5f, 13.0f, 6.6f, 4.8f, p);
                rect(g, 4, 16, 16, 17, a); // 황금 테두리
                oval(g, 10.5f, 12.2f, 4.0f, 2.8f, s);
                set(g, 8, 11, WHITE); set(g, 11, 10, GOLD); set(g, 13, 12, WHITE);
                // 등 뒤로 솟아오른 푸른 신수 뱀! (현무의 상징!)
                line(g, 5, 13, 3, 8, s); line(g, 3, 8, 6, 5 - step, s);
                oval(g, 7.5f, 5.0f - step, 2.2f, 1.6f, s);
                set(g, 8, 5 - step, GOLD); set(g, 10, 5 - step, RED); // 뱀 눈·혀
                // 위풍당당 거북 머리
                rect(g, 16, 12, 18, 15, s);
                oval(g, 19.6f, 11.4f, 2.8f, 2.4f, s);
                set(g, 18, 9, GOLD); // 황금 뿔
                eye(g, 20, 11, true);
                // 튼튼한 신수 다리
                rect(g, 6 + step, 17, 8 + step, 20, p); set(g, 6 + step, 20, GOLD);
                rect(g, 13 - step, 17, 15 - step, 20, p); set(g, 13 - step, 20, GOLD);
                return;
            }
            case "PENGUIN" -> {
                // 황제펭귄: 둥근 턱시도 타원 + 하얀 배 + 황금 귀패치 + 주황 부리·발 + 플리퍼
                oval(g, 11.5f, 13.5f, 5.2f, 5.8f, p);
                oval(g, 12.2f, 6.2f, 3.8f, 3.5f, p);
                oval(g, 13.2f, 14.0f, 3.2f, 4.6f, s); // 하얀 배
                rect(g, 11, 7, 13, 8, a); // 황금 목·귀 패치
                // 뒤쪽/앞쪽 날개 플리퍼
                line(g, 7, 11, 5, 15 + step, dark);
                line(g, 8, 11, 6, 15 + step, p);
                line(g, 14, 12, 16, 15 - step, dark);
                // 주황 부리
                rect(g, 16, 6, 18, 7, a); set(g, 19, 7, a);
                eye(g, 14, 5, true);
                // 주황 물갈퀴 발
                rect(g, 9 + step, 19, 11 + step, 20, a);
                rect(g, 13 - step, 19, 15 - step, 20, a);
                return;
            }
            case "MEERKAT" -> {
                // 미어캣: 꼿꼿이 선 망보기 직립 자세 + 눈 주위 다크 패치 + 접은 앞발 + 균형 꼬리
                oval(g, 12.5f, 5.2f, 3.2f, 2.8f, p);
                set(g, 10, 4, a); set(g, 15, 4, a); // 작은 귀
                rect(g, 13, 4, 15, 6, a); // 다크 아이패치
                eye(g, 14, 5, false);
                set(g, 16, 6, EYE); // 코
                // 길쭉한 직립 몸통
                pill(g, 9, 8, 14, 18, p);
                rect(g, 11, 9, 14, 17, s); // 밝은 배
                // 등 줄무늬
                rect(g, 9, 10, 10, 10, a); rect(g, 9, 12, 10, 12, a); rect(g, 9, 14, 10, 14, a);
                // 가슴에 모은 작은 앞발
                rect(g, 14, 11, 16, 12, dark);
                // 바닥을 짚는 길쭉한 꼬리
                line(g, 9, 16, 4, 19, p); line(g, 9, 17, 5, 19, dark); set(g, 3, 19, a);
                rect(g, 10 + step, 19, 11 + step, 20, dark);
                rect(g, 13 - step, 19, 14 - step, 20, a);
                return;
            }
            case "WALLABY" -> {
                // 왈라비(캥거루과): 큰 굽은 뒷다리 + 긴 캥거루 발 + 쫑긋 귀 + 굵은 긴 꼬리
                // 긴 꼬리
                line(g, 7, 16, 2, 18 - step, dark);
                line(g, 8, 15, 3, 17 - step, p);
                line(g, 8, 16, 4, 18 - step, p);
                // 비스듬히 선 몸통 & 큰 허벅지
                oval(g, 10.5f, 13.5f, 4.2f, 4.6f, p);
                oval(g, 12.2f, 13.8f, 2.2f, 3.6f, s);
                // 긴 목 & 머리 + 큰 캥거루 귀
                rect(g, 12, 6, 14, 10, p);
                oval(g, 14.5f, 6.2f, 3.2f, 2.3f, p);
                rect(g, 12, 2, 13, 5, p); set(g, 13, 3, s);
                rect(g, 14, 2, 15, 5, p); set(g, 15, 3, s);
                set(g, 18, 6, EYE); // 코
                eye(g, 15, 5, true);
                // 작은 앞발
                rect(g, 14, 11, 16, 12, dark);
                // 큰 뒷발
                rect(g, 10, 17, 12, 19, dark);
                rect(g, 10 + step, 19, 15 + step, 20, a);
                return;
            }
            case "SNAIL" -> {
                // 달팽이: 둥근 나선형 껍질 + 길쭉 미끄러지는 몸 + 긴 눈 더듬이 2개!
                // 부드러운 몸체
                pill(g, 4, 16, 19, 19, s);
                rect(g, 6, 18, 18, 19, shade(s, 0.85f));
                // 큰 나선 껍질
                oval(g, 10.5f, 11.5f, 5.8f, 5.4f, p);
                oval(g, 10.5f, 11.5f, 4.0f, 3.7f, a);
                oval(g, 10.5f, 11.5f, 2.4f, 2.2f, p);
                oval(g, 10.5f, 11.5f, 1.0f, 1.0f, a);
                set(g, 8, 8, light); set(g, 9, 8, light);
                // 머리 & 2개의 긴 눈 더듬이
                oval(g, 18.0f, 15.5f, 2.5f, 2.4f, s);
                line(g, 18, 13, 17, 9 - step, s); set(g, 17, 8 - step, EYE);
                line(g, 19, 13, 21, 9 + step, s); set(g, 21, 8 + step, EYE);
                set(g, 20, 16, BLUSH);
                return;
            }
            case "TURTLE" -> {
                // 숲거북: 육각 무늬 돔 등껍질 + 앞으로 뻗은 거북 목·머리 + 튼튼한 다리 4개
                oval(g, 10.5f, 12.2f, 6.4f, 4.8f, p);
                // 등껍질 테두리 & 육각 무늬
                rect(g, 4, 15, 16, 16, a);
                oval(g, 10.5f, 11.5f, 3.6f, 2.6f, shade(p, 0.80f));
                rect(g, 9, 9, 12, 13, p);
                set(g, 8, 9, light); set(g, 10, 8, light);
                // 꼬리
                set(g, 3, 16, s); set(g, 2, 16, s);
                // 앞으로 쭉 내민 거북 머리
                rect(g, 16, 12, 18, 15, s);
                oval(g, 19.5f, 11.5f, 2.6f, 2.4f, s);
                eye(g, 20, 11, true);
                set(g, 21, 13, shade(s, 0.72f)); // 미소 입선
                // 튼튼한 거북 다리
                rect(g, 6 + step, 17, 8 + step, 20, s);
                rect(g, 13 - step, 17, 15 - step, 20, s);
                return;
            }
            case "AXOLOTL" -> {
                // 아홀로틀: 분홍 아가미 3갈래(양옆!) + 넓은 웃는 얼굴 + 지느러미 꼬리
                // 지느러미 꼬리
                oval(g, 5.5f, 14.5f, 4.2f, 2.2f, s);
                line(g, 2, 14, 9, 14, p);
                // 통통 몸통
                oval(g, 11.0f, 14.5f, 4.6f, 3.0f, p);
                oval(g, 11.5f, 15.8f, 3.2f, 1.5f, s);
                // 큰 동글 머리
                oval(g, 16.5f, 11.8f, 4.0f, 3.5f, p);
                // 양옆 3갈래 깃털 아가미 (핵심 식별 포인트!)
                line(g, 13, 10, 10, 7 - step, a);
                line(g, 12, 11, 9, 10, a);
                line(g, 13, 12, 10, 13, a);
                line(g, 19, 9, 21, 7 - step, a);
                line(g, 20, 10, 22, 10, a);
                eye(g, 15, 11, false); eye(g, 19, 11, false);
                set(g, 16, 13, a); set(g, 17, 13, a); set(g, 18, 13, a); // 귀여운 미소
                rect(g, 9 + step, 17, 10 + step, 19, p);
                rect(g, 14 - step, 17, 15 - step, 19, p);
                return;
            }
            case "PLATYPUS" -> {
                // 오리너구리: 납작 유선형 몸 + 넓고 어두운 오리 주둥이 + 넓은 납작 비버 꼬리
                oval(g, 4.0f, 14.8f, 3.0f, 1.8f, a); // 납작 패들 꼬리
                oval(g, 11.0f, 13.8f, 5.8f, 3.4f, p);
                oval(g, 11.2f, 15.2f, 4.2f, 1.6f, s);
                oval(g, 16.2f, 11.6f, 2.8f, 2.6f, p);
                // 넓적 오리 부리
                pill(g, 18, 11, 22, 13, a);
                set(g, 21, 11, tint(a, 0.25f));
                eye(g, 17, 11, false);
                rect(g, 8 + step, 17, 10 + step, 19, a);
                rect(g, 14 - step, 17, 16 - step, 19, a);
                return;
            }
            case "PANDA" -> {
                // 자이언트 판다: 하얀 머리 + 검은 눈 패치 + 검은 둥근 귀 + 검은 어깨띠·다리!
                oval(g, 9.8f, 13.2f, 5.8f, 4.8f, p); // 하얀 둥근 몸
                // 검은 어깨 띠 (판다 핵심!)
                rect(g, 11, 9, 15, 17, a);
                oval(g, 15.8f, 8.8f, 4.2f, 3.8f, p); // 하얀 큰 머리
                // 검은 둥근 귀 2개
                oval(g, 13.0f, 4.6f, 1.6f, 1.6f, a);
                oval(g, 18.2f, 4.6f, 1.6f, 1.6f, a);
                // 검은 눈 패치 + 눈 + 검은 코
                rect(g, 14, 8, 16, 10, a); set(g, 15, 9, WHITE);
                rect(g, 18, 8, 19, 10, a); set(g, 18, 9, WHITE);
                set(g, 17, 11, a);
                // 검은 4다리 + 하얀 몽글 꼬리
                rect(g, 5 + step, 17, 7 + step, 20, a);
                rect(g, 12 - step, 17, 14 - step, 20, a);
                oval(g, 3.8f, 14.2f, 1.3f, 1.3f, p);
                return;
            }
            case "KOALA" -> {
                // 코알라: 거대한 솜털 둥근 귀 + 크고 까만 타원 코 + 통통 회색 몸!
                oval(g, 9.8f, 13.8f, 5.0f, 4.4f, p);
                oval(g, 10.8f, 14.8f, 3.0f, 2.8f, s);
                // 큰 솜털 귀 (뒤귀 & 앞귀)
                oval(g, 12.5f, 7.2f, 2.8f, 2.8f, p); oval(g, 12.5f, 7.4f, 1.6f, 1.6f, s);
                oval(g, 19.0f, 7.2f, 2.5f, 2.5f, p); oval(g, 19.0f, 7.4f, 1.3f, 1.3f, s);
                // 동글 머리
                oval(g, 16.0f, 9.2f, 3.8f, 3.5f, p);
                // 코알라 시그니처 큰 까만 타원 코!
                oval(g, 18.8f, 9.8f, 1.3f, 1.8f, a);
                eye(g, 16, 8, false);
                rect(g, 7 + step, 18, 9 + step, 20, dark);
                rect(g, 12 - step, 18, 14 - step, 20, dark);
                return;
            }
            case "OWL", "SNOW_OWL" -> {
                // 부엉이·흰올빼미: 동그란 올빼미 체형 + 정면 얼굴 원반 + 거대한 황금 눈 2개 + 깃털 날개!
                oval(g, 11.5f, 12.0f, 5.4f, 6.2f, p);
                oval(g, 11.5f, 13.8f, 3.5f, 3.8f, s);
                // 좌우 날개 (비행/펄럭)
                if (f == 0) {
                    oval(g, 5.2f, 10.5f, 3.4f, 2.2f, dark);
                    oval(g, 17.8f, 10.5f, 3.4f, 2.2f, dark);
                } else {
                    oval(g, 5.4f, 13.5f, 3.2f, 2.4f, dark);
                    oval(g, 17.6f, 13.5f, 3.2f, 2.4f, dark);
                }
                // 얼굴 원반 + 거대 황금 눈!
                oval(g, 11.5f, 7.6f, 4.4f, 3.4f, s);
                if ("OWL".equals(id)) {
                    // 수리부엉이 귀깃 2개
                    line(g, 8, 5, 6, 2, dark); line(g, 15, 5, 17, 2, dark);
                } else {
                    // 흰올빼미 배 점박이
                    set(g, 9, 13, dark); set(g, 12, 14, dark); set(g, 14, 13, dark); set(g, 11, 16, dark);
                }
                oval(g, 9.4f, 7.4f, 1.5f, 1.5f, GOLD); set(g, 9, 7, EYE);
                oval(g, 13.6f, 7.4f, 1.5f, 1.5f, GOLD); set(g, 14, 7, EYE);
                set(g, 11, 9, a); set(g, 12, 9, a); set(g, 11, 10, a); // 작은 갈고리 부리
                // 발톱
                rect(g, 9, 18, 10, 19, GOLD); rect(g, 13, 18, 14, 19, GOLD);
                return;
            }
            case "BAT" -> {
                // 과일박쥐: 뾰족 박쥐 귀 + 넓게 펼친 갈퀴형 박쥐 날개!
                oval(g, 11.5f, 11.5f, 3.0f, 3.8f, p);
                oval(g, 11.5f, 12.2f, 1.8f, 2.4f, s);
                // 뾰족 큰 박쥐 귀
                line(g, 9, 8, 8, 4, p); set(g, 9, 6, a);
                line(g, 14, 8, 15, 4, p); set(g, 14, 6, a);
                // 갈퀴 박쥐 날개 (상하 펄럭)
                int wy = f == 0 ? 7 : 12;
                line(g, 8, 10, 2, wy, p); line(g, 2, wy, 3, wy + 4, dark);
                line(g, 3, wy + 4, 6, wy + 2, dark); line(g, 6, wy + 2, 8, 13, dark);
                rect(g, 4, Math.min(wy + 1, 11), 8, Math.max(wy + 2, 12), dark);
                line(g, 15, 10, 21, wy, p); line(g, 21, wy, 20, wy + 4, dark);
                line(g, 20, wy + 4, 17, wy + 2, dark); line(g, 17, wy + 2, 15, 13, dark);
                rect(g, 15, Math.min(wy + 1, 11), 19, Math.max(wy + 2, 12), dark);
                eye(g, 10, 10, false); eye(g, 13, 10, false);
                set(g, 11, 11, a); set(g, 12, 11, a);
                return;
            }
            case "NARWHAL" -> {
                // 일각고래 요정: 하늘빛 고래 몸 + 갈라진 고래 꼬리지느러미 + 황금 긴 나선 외뿔!
                // 고래 꼬리 지느러미
                line(g, 5, 12, 2, 8 - step, p); line(g, 5, 12, 2, 15 + step, p);
                rect(g, 3, 11, 6, 13, p);
                // 둥근 고래 몸체
                oval(g, 11.2f, 12.2f, 5.8f, 4.0f, p);
                oval(g, 11.8f, 14.0f, 4.4f, 1.8f, s);
                // 가슴 지느러미
                oval(g, 11.5f, 16.0f, 2.2f, 1.1f, dark);
                // 황금 긴 나선 외뿔! (핵심 식별)
                line(g, 16, 10, 22, 6, GOLD);
                line(g, 16, 11, 22, 7, WHITE);
                set(g, 18, 9, GOLD); set(g, 20, 7, GOLD);
                eye(g, 14, 11, true);
                set(g, 15, 13, BLUSH);
                return;
            }
            case "WALRUS" -> {
                // 바다코끼리: 육중한 몸 + 수염 콧수염 + 길게 내려온 흰 상아 2개!
                oval(g, 4.0f, 16.5f, 2.6f, 2.0f, dark); // 뒷지느러미
                oval(g, 10.5f, 13.8f, 6.2f, 4.6f, p);
                oval(g, 11.0f, 15.6f, 4.5f, 2.2f, s);
                oval(g, 16.5f, 9.6f, 3.6f, 3.4f, p);
                // 풍성한 콧수염 주둥이
                oval(g, 18.8f, 11.2f, 2.2f, 1.8f, s);
                // 길게 아래로 뻗은 하얀 상아 2개!
                rect(g, 18, 13, 18, 17, WHITE);
                rect(g, 20, 13, 20, 17, WHITE);
                eye(g, 16, 8, false);
                oval(g, 13.0f + step, 18.0f, 2.6f, 1.3f, dark);
                return;
            }
            case "CAPYBARA" -> {
                // 카피바라: 네모나고 평온한 큰 주둥이 + 반쯤 감은 힐링 눈 + 묵직 통통 몸
                oval(g, 9.5f, 13.5f, 6.0f, 4.5f, p);
                oval(g, 10.0f, 15.2f, 4.4f, 2.0f, s);
                // 카피바라 시그니처 각진 네모 머리!
                pill(g, 14, 6, 21, 12, p);
                rect(g, 19, 8, 21, 11, dark); // 네모난 코끝
                set(g, 15, 5, a); set(g, 16, 5, a); // 작은 둥근 귀
                rect(g, 17, 8, 18, 8, EYE); // 평온한 가로 일자 눈!
                rect(g, 6 + step, 17, 8 + step, 20, dark);
                rect(g, 13 - step, 17, 15 - step, 20, dark);
                return;
            }
            case "ALPACA" -> {
                // 알파카: 폭신한 솜털 몸 + 아주 긴 솜털 목 + 쫑긋 바나나 귀!
                oval(g, 9.2f, 13.2f, 5.2f, 3.6f, p);
                oval(g, 7.0f, 11.6f, 2.8f, 2.5f, light);
                oval(g, 11.2f, 11.8f, 2.8f, 2.5f, light);
                // 길고 폭신한 목
                pill(g, 13, 5, 16, 13, p);
                oval(g, 16.2f, 5.2f, 2.8f, 2.4f, p);
                rect(g, 17, 5, 19, 7, s); // 귀여운 주둥이
                // 쫑긋 알파카 귀 2개
                line(g, 14, 3, 13, 1, p); line(g, 16, 3, 16, 1, p);
                eye(g, 16, 5, false);
                // 가늘고 긴 4다리
                rect(g, 6 + step, 16, 7 + step, 20, a);
                rect(g, 12 - step, 16, 13 - step, 20, a);
                oval(g, 3.6f, 13.0f, 1.3f, 1.5f, p); // 꼬리
                return;
            }
            case "BEAVER" -> {
                // 비버: 통통 갈색 몸 + 앞니 + 넓적한 격자무늬 검은 패들 꼬리!
                oval(g, 4.0f, 16.0f, 3.6f, 2.0f, a); // 넓은 패들 꼬리
                set(g, 3, 15, dark); set(g, 5, 16, dark); set(g, 3, 17, dark);
                oval(g, 11.2f, 13.5f, 5.0f, 4.2f, p);
                oval(g, 12.4f, 14.5f, 3.0f, 2.6f, s);
                oval(g, 16.0f, 9.5f, 3.4f, 3.0f, p);
                set(g, 14, 6, a); set(g, 16, 6, a);
                eye(g, 17, 9, true);
                set(g, 19, 10, EYE); // 코
                rect(g, 18, 12, 19, 13, WHITE); // 귀여운 앞니 2개!
                rect(g, 9 + step, 17, 11 + step, 20, a);
                rect(g, 14 - step, 17, 16 - step, 20, a);
                return;
            }
            case "TOUCAN" -> {
                // 큰부리새: 까만 몸 + 노란 가슴 + 머리만큼 거대한 주황·황금 곡선 부리!
                oval(g, 9.8f, 12.2f - step, 4.6f, 3.8f, p);
                oval(g, 12.0f, 10.5f - step, 2.8f, 2.8f, s); // 노란 목·가슴
                oval(g, 12.0f, 7.2f - step, 2.8f, 2.6f, p);
                // 날개
                if (f == 0) oval(g, 7.5f, 8.2f, 3.6f, 2.0f, dark);
                else oval(g, 7.5f, 13.8f, 3.6f, 2.0f, dark);
                // 거대 곡선 투칸 부리!
                pill(g, 14, 5 - step, 21, 8 - step, a);
                rect(g, 15, 6 - step, 20, 7 - step, GOLD);
                set(g, 21, 8 - step, EYE); // 부리 끝 검은 포인트
                eye(g, 13, 7 - step, true);
                rect(g, 3, 12 - step, 6, 14 - step, dark); // 꼬리깃
                return;
            }
            case "CHAMELEON" -> {
                // 카멜레온: 나선형으로 또아리 튼 꼬리 + 뾰족 투구 머리 + 둥근 포탑 눈!
                // 또아리 나선 꼬리
                oval(g, 4.2f, 14.5f, 2.8f, 2.8f, p);
                oval(g, 4.2f, 14.5f, 1.4f, 1.4f, a);
                // 둥글 아치 등 + 줄무늬
                oval(g, 10.8f, 12.2f, 5.2f, 3.6f, p);
                rect(g, 8, 10, 8, 14, a); rect(g, 11, 9, 11, 14, a); rect(g, 14, 10, 14, 14, a);
                // 높은 투구 머리 + 포탑 눈
                oval(g, 17.2f, 10.5f, 3.2f, 2.8f, p);
                line(g, 15, 8, 14, 5, a); line(g, 16, 8, 15, 5, p); // 머리 투구
                oval(g, 17.8f, 10.2f, 1.5f, 1.5f, s); set(g, 18, 10, EYE);
                rect(g, 8 + step, 16, 9 + step, 19, dark);
                rect(g, 14 - step, 16, 15 - step, 19, dark);
                return;
            }
            case "STAR_DRAGON" -> {
                // 별빛 아기 용: 뿔 달린 용 머리 + 등 갈기 + 날개 + 끝이 하트/창 모양인 긴 용 꼬리!
                line(g, 7, 15, 2, 13 - step, p); line(g, 7, 16, 3, 14 - step, dark);
                set(g, 1, 12 - step, GOLD); set(g, 2, 12 - step, GOLD); // 꼬리 스페이드
                oval(g, 10.8f, 13.6f, 4.6f, 3.4f, p);
                oval(g, 11.5f, 15.0f, 3.2f, 1.8f, s);
                // 펼친 용 날개
                if (f == 0) {
                    line(g, 9, 11, 4, 4, a); line(g, 10, 11, 6, 5, s);
                    rect(g, 5, 5, 9, 10, s);
                } else {
                    line(g, 9, 11, 4, 9, a); rect(g, 5, 8, 9, 12, s);
                }
                // 목 & 용 머리 + 황금 뿔
                rect(g, 13, 8, 15, 12, p);
                oval(g, 17.2f, 8.2f, 3.6f, 2.6f, p);
                line(g, 15, 6, 13, 3, GOLD); line(g, 17, 6, 16, 3, GOLD);
                eye(g, 18, 7, true);
                set(g, 20, 8, WHITE);
                rect(g, 8 + step, 17, 10 + step, 20, dark);
                rect(g, 13 - step, 17, 15 - step, 20, dark);
                return;
            }
            case "PHOENIX" -> {
                // 불사조: 타오르는 황금 날개 + 머리 불꽃 벼슬 + 길게 흐르는 3가닥 불꽃 꼬리!
                line(g, 8, 13, 2, 11 - step, a);
                line(g, 8, 14, 1, 15, s);
                line(g, 8, 15, 3, 18 + step, p);
                oval(g, 12.2f, 12.4f - step, 4.4f, 3.2f, p);
                oval(g, 13.0f, 13.2f - step, 2.6f, 1.8f, s);
                // 넓은 불꽃 날개
                int wy = f == 0 ? 5 : 14;
                oval(g, 10.5f, wy, 4.8f, 2.4f, s);
                oval(g, 10.0f, wy, 3.2f, 1.4f, a);
                // 우아한 목·머리 + 3갈래 불꽃 벼슬
                rect(g, 15, 7 - step, 17, 11 - step, p);
                oval(g, 17.5f, 7.2f - step, 2.4f, 2.2f, p);
                line(g, 16, 5 - step, 14, 2 - step, a);
                line(g, 17, 5 - step, 17, 2 - step, s);
                rect(g, 20, 7 - step, 22, 8 - step, GOLD);
                eye(g, 18, 7 - step, true);
                return;
            }
            case "GRIFFIN" -> {
                // 아기 그리핀: 사자 하체·꼬리 + 독수리 머리·부리 + 황금 독수리 날개!
                line(g, 6, 14, 2, 11 - step, p); set(g, 2, 10 - step, a); // 사자 꼬리
                oval(g, 10.5f, 13.8f, 4.8f, 3.4f, p);
                oval(g, 11.2f, 15.2f, 3.4f, 1.6f, s);
                // 황금 독수리 날개
                if (f == 0) oval(g, 9.2f, 7.2f, 4.6f, 2.6f, s);
                else oval(g, 9.2f, 11.2f, 4.4f, 2.2f, s);
                // 독수리 머리 + 깃털 갈기 + 갈고리 부리
                oval(g, 16.5f, 8.2f, 3.2f, 2.8f, s);
                line(g, 15, 5, 14, 3, a); // 귀깃
                rect(g, 19, 8, 22, 9, GOLD); set(g, 22, 10, GOLD); // 갈고리 부리
                eye(g, 17, 7, true);
                rect(g, 7 + step, 17, 9 + step, 20, dark);
                rect(g, 13 - step, 17, 15 - step, 20, a);
                return;
            }
            default -> { /* 아래 30종 해부학 Shape 조형기로 진행 */ }
        }

        switch (sp.shape()) {
            case RABBIT -> {
                // 토끼: 쫑긋 긴 토끼 귀 2개 + 둥글 볼 + 큰 솜방울 꼬리 + 굽은 뒷발
                // 뒷귀 & 앞귀
                pill(g, 11, 2, 13, 8, p); line(g, 12, 3, 12, 7, a);
                pill(g, 15, 1 + step, 17, 8, p); line(g, 16, 2 + step, 16, 7, a);
                if ((ft & F_EAR_TUFT) != 0) {
                    set(g, 11, 2, a); set(g, 12, 2, a); set(g, 15, 1 + step, a); set(g, 16, 1 + step, a);
                }
                // 둥근 엉덩이 몸체 + 솜방울 꼬리
                oval(g, 9.5f, 14.5f, 5.2f, 4.0f, p);
                oval(g, 11.2f, 16.0f, 3.2f, 2.2f, s);
                oval(g, 3.8f, 14.5f, 2.0f, 2.0f, WHITE); // 방울 꼬리
                // 동그란 머리 + 볼터치
                oval(g, 15.5f, 10.2f, 3.8f, 3.3f, p);
                eye(g, 17, 9, true);
                set(g, 19, 11, a); // 분홍 코
                set(g, 16, 11, BLUSH);
                // 토끼 뒷발 & 앞발
                rect(g, 7 + step, 18, 11 + step, 20, s);
                rect(g, 14 - step, 18, 16 - step, 20, p);
            }
            case TINY_BIRD -> {
                if ("HUMMINGBIRD".equals(id)) {
                    // 벌새: 보석빛 작은 몸 + 초고속 날개 + 길고 가느다란 바늘 부리!
                    oval(g, 10.2f, 12.2f - step, 3.8f, 2.8f, p);
                    oval(g, 11.0f, 13.2f - step, 2.4f, 1.6f, s);
                    if (f == 0) oval(g, 8.2f, 7.2f, 3.4f, 2.0f, tint(p, 0.30f));
                    else oval(g, 8.2f, 15.2f, 3.2f, 1.8f, tint(p, 0.30f));
                    oval(g, 14.2f, 9.8f - step, 2.4f, 2.2f, p);
                    set(g, 14, 11 - step, a); set(g, 15, 11 - step, a); // 붉은 목
                    line(g, 17, 9 - step, 22, 9 - step, darkA); // 긴 바늘 부리
                    line(g, 4, 13 - step, 7, 13 - step, dark); // 꼬리
                    eye(g, 15, 9 - step, false);
                } else {
                    // 병아리·참새·메추라기·뇌조: 동글 아기새 + 겹친 날개 + 뾰족 부리 + 앙증 발
                    oval(g, 11.2f, 12.2f - step, 5.2f, 4.6f, p);
                    oval(g, 12.4f, 13.8f - step, 3.6f, 2.8f, s);
                    // 날개 (펄럭)
                    if (f == 0) oval(g, 9.2f, 12.0f, 3.2f, 2.2f, dark);
                    else oval(g, 9.2f, 8.2f, 3.2f, 2.2f, dark);
                    // 꼬리깃
                    line(g, 4, 11 - step, 7, 12 - step, dark);
                    line(g, 4, 13 - step, 7, 13 - step, p);
                    // 뾰족 부리
                    rect(g, 17, 11 - step, 19, 12 - step, a); set(g, 19, 11 - step, tint(a, 0.2f));
                    if ((ft & F_MASK) != 0) rect(g, 13, 10 - step, 15, 12 - step, a); // 참새 볼 점
                    if ((ft & F_CREST) != 0) {
                        // 메추라기 앞으로 말린 머리 깃!
                        line(g, 13, 7 - step, 14, 4 - step, a); set(g, 15, 4 - step, a);
                    }
                    if ((ft & F_RED_NOSE) != 0) rect(g, 13, 8 - step, 15, 8 - step, RED); // 뇌조 붉은 눈썹
                    if ((ft & F_SPOTS) != 0) {
                        set(g, 9, 11 - step, a); set(g, 11, 13 - step, a); set(g, 8, 13 - step, s);
                    }
                    eye(g, 14, 10 - step, true);
                    // 가느다란 새 다리
                    rect(g, 10, 17, 10, 19, a); rect(g, 9 + step, 20, 11 + step, 20, a);
                    rect(g, 13, 17, 13, 19, a); rect(g, 12 - step, 20, 14 - step, 20, a);
                }
            }
            case WATERFOWL -> {
                // 들판 오리: S곡선 오리 머리·목 + 넓적 주황 부리 + 보트형 몸 + 뾰족 꼬리 + 물갈퀴
                oval(g, 10.2f, 13.6f, 5.8f, 3.8f, p);
                oval(g, 10.0f, 13.8f, 3.6f, 2.2f, s); // 접힌 날개
                line(g, 3, 11, 6, 13, p); line(g, 3, 12, 6, 14, light); // 뾰족 꼬리
                rect(g, 13, 8, 15, 12, p); // 오리 목
                oval(g, 15.2f, 7.2f, 3.0f, 2.8f, p);
                pill(g, 18, 7, 22, 9, a); // 넓적 오리 부리
                eye(g, 16, 6, true);
                rect(g, 8 + step, 17, 9 + step, 19, a); rect(g, 8 + step, 20, 11 + step, 20, a);
                rect(g, 12 - step, 17, 13 - step, 19, a); rect(g, 12 - step, 20, 15 - step, 20, a);
            }
            case LONG_DOG -> {
                // 웰시코기·시바견·허스키: 큰 삼각 귀 + 긴 몸/우라지로 + 말린 꼬리
                boolean isCorgi = "CORGI".equals(id);
                // 몸통
                oval(g, 9.8f, isCorgi ? 14.5f : 13.2f, isCorgi ? 6.0f : 5.2f, isCorgi ? 3.2f : 3.4f, p);
                oval(g, 10.8f, isCorgi ? 16.0f : 14.8f, 4.4f, 1.8f, s); // 하얀 배·가슴
                // 꼬리 (코기는 짧고 동글, 시바·허스키는 둥글게 말린 도넛 꼬리!)
                if (isCorgi) {
                    oval(g, 3.6f, 13.8f, 1.5f, 1.4f, s);
                } else {
                    oval(g, 4.5f, 9.8f, 2.6f, 2.6f, p);
                    oval(g, 4.8f, 10.0f, 1.3f, 1.3f, s);
                }
                // 머리 & 볼
                int hy = isCorgi ? 10 : 8;
                oval(g, 16.5f, hy, 3.8f, 3.3f, p);
                oval(g, 18.0f, hy + 1.4f, 2.8f, 1.8f, s); // 밝은 볼·주둥이
                // 큰 삼각 귀 2개
                pill(g, 13, hy - 6, 15, hy - 2, p); set(g, 14, hy - 4, isCorgi ? BLUSH : s);
                pill(g, 17, hy - 6, 19, hy - 2, p); set(g, 18, hy - 4, isCorgi ? BLUSH : s);
                if ((ft & F_MASK) != 0) {
                    // 허스키 이마 마스크
                    rect(g, 15, hy - 3, 19, hy - 1, a);
                    rect(g, 16, hy, 18, hy + 1, s);
                }
                eye(g, 17, hy - 1, true);
                set(g, 20, hy + 1, EYE); // 까만 코
                // 다리 (코기는 짧고 앙증맞은 흰 다리!)
                int legTop = isCorgi ? 17 : 16;
                rect(g, 6 + step, legTop, 8 + step, 20, s);
                rect(g, 13 - step, legTop, 15 - step, 20, s);
            }
            case FLUFFY_SHEEP -> {
                // 몽글 양: 겹친 구름 솜털 실루엣 + 까만 얼굴·귀 + 까만 발굽
                oval(g, 7.0f, 12.2f, 3.6f, 3.6f, p);
                oval(g, 11.2f, 10.5f, 4.0f, 3.8f, p);
                oval(g, 12.5f, 13.6f, 4.0f, 3.4f, p);
                oval(g, 8.2f, 14.2f, 3.4f, 3.0f, p);
                oval(g, 10.0f, 11.0f, 2.2f, 1.8f, light);
                // 까만 양 얼굴 + 양옆 처진 귀 + 머리 위 솜털
                oval(g, 17.4f, 11.2f, 3.0f, 3.2f, s);
                oval(g, 16.4f, 7.8f, 2.4f, 1.5f, p); // 앞머리 양털
                rect(g, 14, 10, 15, 12, s); // 처진 귀
                set(g, 18, 10, WHITE); set(g, 19, 10, EYE);
                // 짧은 까만 다리
                rect(g, 6 + step, 17, 8 + step, 20, s);
                rect(g, 12 - step, 17, 14 - step, 20, s);
            }
            case HORNED_GOAT -> {
                // 염소·산양·큰뿔양: 굽은 뿔 + 턱수염 + 날렵한 체형 + 발굽
                oval(g, 9.8f, 12.8f, 5.2f, 3.4f, p);
                oval(g, 10.4f, 14.2f, 3.8f, 1.6f, s);
                rect(g, 4, 10, 5, 12, p); // 짧은 꼬리
                if ((ft & F_MANE) != 0) oval(g, 14.0f, 11.5f, 2.6f, 3.0f, s); // 산양 목털
                // 목 & 머리 + 턱수염
                rect(g, 13, 7, 15, 11, p);
                oval(g, 17.2f, 7.6f, 3.4f, 2.4f, p);
                line(g, 18, 10, 19, 12, s); set(g, 18, 11, s); // 턱수염!
                // 뿔 (큰뿔양은 굵은 나선 뿔, 일반 염소·산양은 뒤로 휜 뿔!)
                if ((ft & F_HORN_SPIRAL) != 0) {
                    oval(g, 13.8f, 4.6f, 3.0f, 2.4f, a);
                    oval(g, 14.2f, 5.0f, 1.4f, 1.2f, p);
                } else {
                    line(g, 15, 5, 12, 2, a); line(g, 16, 5, 13, 2, darkA);
                    line(g, 17, 5, 15, 2, a);
                }
                eye(g, 18, 7, false);
                set(g, 20, 8, EYE);
                rect(g, 6 + step, 16, 7 + step, 20, dark); set(g, 6 + step, 20, a);
                rect(g, 13 - step, 16, 14 - step, 20, dark); set(g, 13 - step, 20, a);
            }
            case PIG_BODY -> {
                // 꽃돼지·아기 멧돼지: 통통 몸 + 납작 코(콧구멍 2개!) + 말린 꼬리 / 엄니
                oval(g, 10.2f, 13.4f, 6.2f, 4.5f, p);
                oval(g, 10.8f, 15.2f, 4.5f, 2.0f, s);
                oval(g, 16.5f, 10.6f, 3.6f, 3.4f, p);
                // 납작 둥근 돼지코 + 콧구멍
                oval(g, 20.2f, 11.4f, 1.6f, 2.0f, s);
                set(g, 20, 11, a); set(g, 21, 11, a);
                // 귀
                line(g, 14, 7, 13, 5, a); line(g, 15, 7, 15, 5, p);
                // 말린 꼬리
                set(g, 3, 12, a); set(g, 2, 13, a); set(g, 3, 14, a);
                if ((ft & F_MANE) != 0) {
                    // 멧돼지 등 갈기
                    for (int mx = 7; mx <= 15; mx += 2) { set(g, mx, 8, a); set(g, mx + 1, 9, a); }
                }
                if ((ft & F_TUSKS) != 0) {
                    // 멧돼지 위로 휜 하얀 엄니!
                    line(g, 19, 13, 21, 10, WHITE);
                }
                eye(g, 17, 10, true);
                rect(g, 6 + step, 17, 8 + step, 20, a);
                rect(g, 13 - step, 17, 15 - step, 20, a);
            }
            case RODENT_ROUND -> {
                // 햄스터·기니피그·두더지·마멋·쿼카: 볼빵빵 둥근 체형 + 작은 앞발
                oval(g, 11.2f, 13.6f, 5.8f, 4.8f, p);
                oval(g, 12.8f, 15.2f, 4.0f, 2.8f, s);
                // 동그란 귀
                oval(g, 12.2f, 8.2f, 1.4f, 1.4f, p); set(g, 12, 8, a);
                oval(g, 16.2f, 8.2f, 1.4f, 1.4f, p); set(g, 16, 8, a);
                if ("MOLE".equals(id)) {
                    // 두더지 분홍 별코 + 땅파는 큰 앞발!
                    rect(g, 17, 12, 20, 14, a);
                    rect(g, 15, 17, 19, 19, s); // 큰 삽 앞발
                    set(g, 15, 11, EYE);
                } else {
                    if ((ft & F_SPOTS) != 0) {
                        // 기니피그 삼색 얼룩 패치
                        oval(g, 8.5f, 12.2f, 2.8f, 2.6f, s);
                        oval(g, 13.5f, 11.8f, 2.2f, 2.2f, a);
                    }
                    eye(g, 16, 11, true);
                    set(g, 15, 13, BLUSH); set(g, 18, 12, EYE);
                    if ("QUOKKA".equals(id)) {
                        set(g, 16, 14, darkA); set(g, 17, 14, darkA); // 쿼카 미소!
                        line(g, 5, 16, 2, 17, dark); // 짧은 꼬리
                    }
                }
                rect(g, 8 + step, 18, 10 + step, 20, a);
                rect(g, 13 - step, 18, 15 - step, 20, a);
            }
            case CALF_BOVINE -> {
                // 얼룩 송아지: 큰 젖소 머리 + 넓은 분홍 주둥이 + 검은 얼룩 + 꼬리술
                oval(g, 9.6f, 12.8f, 5.4f, 3.8f, p);
                // 젖소 검은 얼룩 패치
                oval(g, 7.6f, 11.5f, 2.4f, 2.0f, a);
                oval(g, 12.2f, 13.5f, 2.0f, 1.8f, a);
                // 긴 꼬리 + 꼬리술
                line(g, 4, 12, 3, 17, p); oval(g, 3.0f, 18.0f, 1.2f, 1.2f, a);
                // 송아지 머리 + 넓은 분홍 주둥이 + 작은 뿔 & 옆 귀
                oval(g, 16.8f, 8.8f, 3.6f, 3.2f, p);
                oval(g, 19.2f, 10.6f, 2.6f, 1.8f, s); // 분홍 주둥이
                set(g, 19, 10, darkA); set(g, 21, 10, darkA);
                set(g, 14, 5, a); set(g, 18, 5, a); // 작은 뿔
                rect(g, 12, 7, 14, 8, a); // 귀
                eye(g, 17, 8, true);
                rect(g, 6 + step, 16, 8 + step, 20, p); set(g, 6 + step, 20, a); set(g, 7 + step, 20, a);
                rect(g, 12 - step, 16, 14 - step, 20, a);
            }
            case BUSHY_SQUIRREL -> {
                if ("RED_PANDA".equals(id)) {
                    // 레서판다: 흰 귀·볼 + 검은 다리 + 굵은 줄무늬 꼬리!
                    pill(g, 2, 12, 8, 15, p);
                    rect(g, 3, 12, 3, 15, a); rect(g, 6, 12, 6, 15, a); // 줄무늬 꼬리
                    oval(g, 11.4f, 13.2f, 4.6f, 3.4f, p);
                    oval(g, 16.8f, 9.2f, 3.6f, 3.2f, p);
                    oval(g, 14.2f, 6.2f, 1.4f, 1.4f, WHITE);
                    oval(g, 18.8f, 6.2f, 1.4f, 1.4f, WHITE);
                    oval(g, 17.8f, 10.6f, 2.4f, 1.6f, s); // 하얀 볼·주둥이
                    set(g, 16, 10, a); set(g, 19, 10, a); // 눈물 무늬
                    eye(g, 17, 9, true); set(g, 19, 10, EYE);
                    rect(g, 8 + step, 16, 10 + step, 20, a);
                    rect(g, 13 - step, 16, 15 - step, 20, a);
                } else {
                    // 다람쥐·줄다람쥐: 몸보다 큰 거대한 S곡선 복슬 꼬리!
                    oval(g, 5.2f, 11.2f, 3.8f, 6.0f, p);
                    oval(g, 6.2f, 6.8f, 3.2f, 3.2f, p);
                    oval(g, 5.6f, 10.8f, 2.0f, 3.8f, s);
                    // 통통 몸 + 작은 앞발
                    oval(g, 12.0f, 14.2f, 4.2f, 3.6f, p);
                    oval(g, 13.4f, 15.2f, 2.6f, 2.4f, s);
                    if ((ft & F_STRIPES) != 0) {
                        // 줄다람쥐 등 줄무늬!
                        line(g, 9, 12, 13, 12, a); line(g, 9, 13, 13, 13, s); line(g, 9, 14, 13, 14, a);
                    }
                    // 귀여운 머리 + 쫑긋 귀
                    oval(g, 16.0f, 9.4f, 3.2f, 2.8f, p);
                    set(g, 14, 6, p); set(g, 15, 6, a); set(g, 17, 6, p);
                    eye(g, 17, 9, true);
                    set(g, 19, 10, EYE); set(g, 17, 11, BLUSH);
                    rect(g, 16, 14, 18, 15, dark); // 모은 앞발
                    rect(g, 10 + step, 18, 12 + step, 20, a);
                    rect(g, 14 - step, 18, 16 - step, 20, a);
                }
            }
            case FOX_CANID -> {
                // 여우·북극여우·너구리·너구리개·늑대: 뾰족 귀 + 날렵 주둥이 + 거대 풍성 꼬리!
                // 풍성한 대각선 꼬리
                oval(g, 4.6f, 12.2f, 3.6f, 2.6f, p);
                if ((ft & F_RING_TAIL) != 0) {
                    rect(g, 3, 10, 3, 14, a); rect(g, 6, 11, 6, 14, a);
                } else {
                    oval(g, 2.8f, 11.2f, 1.8f, 1.6f, s); // 밝은 꼬리 끝!
                }
                // 날렵 몸통
                oval(g, 10.6f, 13.4f, 4.8f, 3.2f, p);
                oval(g, 11.8f, 14.8f, 3.4f, 1.6f, s);
                if ((ft & F_MANE) != 0) oval(g, 14.5f, 11.4f, 2.8f, 2.8f, s); // 늑대 목 갈기
                // 머리 + 날렵한 주둥이 + 뾰족 삼각 귀
                oval(g, 16.0f, 8.8f, 3.4f, 2.8f, p);
                pill(g, 18, 9, 21, 10, s); // 뾰족 주둥이
                set(g, 21, 9, EYE); // 코
                // 뾰족 귀 2개
                line(g, 14, 6, 13, 3, a); line(g, 15, 6, 14, 4, p);
                line(g, 17, 6, 18, 3, a); line(g, 16, 6, 17, 4, p);
                if ((ft & F_MASK) != 0) {
                    // 너구리·너구리개 도둑 마스크!
                    rect(g, 15, 7, 18, 9, a);
                } else {
                    rect(g, 15, 10, 18, 11, s); // 여우 흰 볼
                }
                eye(g, 17, 8, true);
                rect(g, 7 + step, 16, 8 + step, 20, a);
                rect(g, 13 - step, 16, 14 - step, 20, a);
            }
            case SPINY_HEDGEHOG -> {
                if ("ARMADILLO".equals(id)) {
                    // 아르마딜로: 띠 무늬 갑옷 껍질 + 쫑긋 귀 + 긴 꼬리
                    line(g, 5, 16, 1, 17, a); line(g, 5, 17, 2, 18, p);
                    oval(g, 10.5f, 13.5f, 5.8f, 4.0f, p);
                    // 갑옷 밴드 3줄
                    rect(g, 8, 10, 8, 17, a); rect(g, 11, 9, 11, 17, a); rect(g, 14, 10, 14, 17, a);
                    oval(g, 17.5f, 14.0f, 3.0f, 2.2f, s);
                    line(g, 16, 11, 15, 9, a); line(g, 17, 11, 17, 9, a);
                    eye(g, 18, 13, false); set(g, 21, 14, EYE);
                    rect(g, 7 + step, 17, 8 + step, 19, a);
                    rect(g, 13 - step, 17, 14 - step, 19, a);
                } else {
                    // 고슴도치: 부채꼴 뾰족 가시 등 + 앙증맞은 크림 얼굴·까만 코!
                    oval(g, 9.8f, 13.2f, 6.0f, 4.6f, p);
                    // 방사형 뾰족 가시들!
                    for (int gx = 4; gx <= 14; gx += 2) {
                        int gy = gx < 7 ? 9 : (gx > 12 ? 9 : 7);
                        set(g, gx, gy, a); set(g, gx - 1, gy + 1, dark);
                    }
                    set(g, 3, 11, a); set(g, 3, 14, a);
                    // 귀여운 크림 얼굴 & 뾰족 코
                    oval(g, 16.5f, 14.0f, 3.6f, 2.8f, s);
                    set(g, 14, 11, p); // 작은 귀
                    eye(g, 17, 13, true);
                    set(g, 20, 14, EYE); // 까만 뾰족 코
                    set(g, 17, 15, BLUSH);
                    rect(g, 7 + step, 18, 9 + step, 19, a);
                    rect(g, 13 - step, 18, 15 - step, 19, a);
                }
            }
            case DEER_ANTLER -> {
                // 꽃사슴·노루·순록·와피티·말코손바닥사슴: 우아한 긴 목·다리 + 뿔 + 흰 꼬리!
                oval(g, 9.6f, 12.6f, 5.2f, 3.0f, p);
                oval(g, 10.2f, 14.0f, 3.6f, 1.4f, s);
                if ((ft & F_SPOTS) != 0) {
                    set(g, 7, 11, s); set(g, 10, 11, s); set(g, 12, 12, s); set(g, 8, 13, s);
                }
                oval(g, 4.0f, 11.6f, 1.4f, 1.2f, WHITE); // 흰 꼬리
                // 우아한 긴 목
                line(g, 13, 12, 15, 7, p); line(g, 14, 12, 16, 7, p); line(g, 15, 12, 16, 8, p);
                if ((ft & F_MANE) != 0) oval(g, 14.2f, 10.6f, 2.6f, 2.6f, s); // 와피티 갈기
                // 머리 & 큰 귀
                boolean isMoose = "MOOSE".equals(id);
                oval(g, 17.5f, 7.2f, isMoose ? 3.8f : 3.0f, isMoose ? 2.4f : 2.0f, p);
                if (isMoose) {
                    set(g, 17, 10, dark); // 말코사슴 턱수염
                }
                line(g, 14, 6, 13, 4, p); // 큰 사슴 귀
                // 뿔 종류별 정교 조형!
                if ((ft & F_HORN_PALM) != 0) {
                    // 말코손바닥사슴 넓은 손바닥 뿔!
                    oval(g, 15.2f, 2.8f, 3.6f, 1.6f, a);
                    set(g, 13, 1, a); set(g, 15, 1, a); set(g, 17, 1, a);
                    rect(g, 15, 4, 16, 5, a);
                } else if ((ft & F_HORN_BRANCH) != 0) {
                    // 갈라진 사슴뿔
                    line(g, 15, 5, 13, 1, a); set(g, 12, 2, a); set(g, 14, 2, a);
                    line(g, 17, 5, 18, 1, a); set(g, 19, 2, a); set(g, 16, 2, a);
                }
                eye(g, 17, 7, false);
                set(g, isMoose ? 21 : 20, 7, (ft & F_RED_NOSE) != 0 ? RED : EYE);
                if ((ft & F_RED_NOSE) != 0) set(g, 21, 7, RED); // 루돌프 빨간코 강조!
                // 가늘고 긴 4다리
                rect(g, 6 + step, 15, 7 + step, 20, p); set(g, 6 + step, 20, darkA);
                rect(g, 12 - step, 15, 13 - step, 20, p); set(g, 12 - step, 20, darkA);
            }
            case LONG_WEASEL -> {
                // 족제비·수달·담비·페럿·오소리: 길고 유연한 유선형 몸 + 긴 꼬리
                line(g, 5, 15, 1, 13 - step, p); line(g, 5, 16, 2, 14 - step, dark);
                pill(g, 5, 12, 16, 16, p);
                rect(g, 7, 14, 15, 16, s); // 밝은 배
                if ("BADGER".equals(id)) {
                    // 오소리 흰-검 줄무늬 얼굴!
                    oval(g, 18.0f, 12.2f, 3.4f, 2.6f, s);
                    rect(g, 16, 11, 20, 12, a); // 검은 얼굴 줄무늬
                    rect(g, 16, 10, 19, 10, WHITE); // 정수리 흰 줄
                } else {
                    oval(g, 17.8f, 11.2f, 3.2f, 2.6f, p);
                    set(g, 15, 8, a); set(g, 17, 8, a);
                    if ((ft & F_MASK) != 0) rect(g, 17, 10, 19, 12, a); // 페럿 마스크
                }
                eye(g, 18, 11, true);
                set(g, 21, 12, EYE);
                rect(g, 7 + step, 17, 9 + step, 19, a);
                rect(g, 13 - step, 17, 15 - step, 19, a);
            }
            case SWOOP_BIRD -> {
                // 파랑새·딱따구리·제비·사랑앵무·물총새·코뿔바다오리: 비행 새 실루엣!
                oval(g, 11.6f, 12.0f - step, 4.8f, 3.2f, p);
                oval(g, 12.2f, 13.2f - step, 3.2f, 1.8f, s);
                // 겹친 날개 파닥임
                if (f == 0) {
                    oval(g, 9.8f, 6.8f, 4.2f, 2.4f, p);
                    oval(g, 9.8f, 7.6f, 2.8f, 1.4f, light);
                } else {
                    oval(g, 9.8f, 15.2f, 4.0f, 2.2f, dark);
                }
                // 꼬리 (제비는 깊은 V자 갈래 꼬리!)
                if ("SWALLOW".equals(id)) {
                    line(g, 6, 12 - step, 2, 9 - step, p);
                    line(g, 6, 13 - step, 2, 16 - step, p);
                    set(g, 15, 11 - step, a); set(g, 16, 11 - step, a); // 제비 붉은 목
                } else {
                    line(g, 3, 11 - step, 7, 12 - step, a);
                    line(g, 3, 13 - step, 7, 13 - step, p);
                }
                // 머리 & 부리
                oval(g, 15.8f, 9.2f - step, 2.6f, 2.4f, p);
                if ("PUFFIN".equals(id)) {
                    oval(g, 16.0f, 9.2f - step, 1.8f, 1.8f, WHITE); // 흰 얼굴
                    pill(g, 18, 8 - step, 21, 10 - step, a); set(g, 19, 9 - step, GOLD); // 삼색 부리
                } else if ("PARROT".equals(id)) {
                    rect(g, 18, 9 - step, 20, 10 - step, GOLD); set(g, 20, 11 - step, GOLD); // 갈고리 부리
                } else if ((ft & F_LONG_BEAK) != 0) {
                    line(g, 18, 9 - step, 22, 9 - step, a);
                    set(g, 19, 10 - step, a);
                } else {
                    rect(g, 18, 9 - step, 20, 10 - step, a);
                }
                if ((ft & F_CREST) != 0) {
                    line(g, 14, 6 - step, 13, 4 - step, a);
                    line(g, 15, 6 - step, 15, 4 - step, a);
                    line(g, 16, 6 - step, 17, 4 - step, a);
                }
                eye(g, 16, 9 - step, false);
            }
            case TALL_WADER -> {
                // 홍학·두루미·백조·펠리컨·왜가리: 우아한 S자 긴 목 + 긴 다리
                boolean isSwan = "SWAN".equals(id);
                boolean isFlamingo = "FLAMINGO".equals(id);
                boolean isPelican = "PELICAN".equals(id);
                // 몸통
                oval(g, 10.2f, isSwan ? 13.8f : 11.4f, 5.4f, 3.2f, p);
                oval(g, 9.6f, isSwan ? 12.6f : 11.2f, 3.6f, 2.0f, isSwan ? light : s);
                // S자 긴 목
                line(g, 14, isSwan ? 13 : 10, 16, 7, p);
                line(g, 15, isSwan ? 13 : 10, 16, 5, p);
                oval(g, 16.5f, 4.4f, 2.2f, 2.0f, p);
                // 종별 특징 부리!
                if (isFlamingo) {
                    rect(g, 18, 4, 20, 5, s); rect(g, 20, 5, 21, 7, a); // 아래로 꺾인 검은 끝 홍학 부리!
                } else if (isPelican) {
                    line(g, 18, 4, 22, 4, a);
                    oval(g, 20.0f, 6.2f, 2.2f, 1.8f, a); // 펠리컨 거대 목주머니!
                } else if (isSwan) {
                    rect(g, 18, 4, 21, 5, a); set(g, 18, 4, EYE); // 주황 백조 부리
                } else {
                    line(g, 18, 4, 22, 4, a); // 두루미·왜가리 긴 창 부리
                }
                if ((ft & F_CREST) != 0) {
                    set(g, 15, 2, a); set(g, 16, 2, a); // 두루미 붉은 정수리 / 왜가리 깃
                }
                eye(g, 17, 4, false);
                // 다리 (홍학은 한쪽 다리 접은 클래식 포즈!)
                if (!isSwan) {
                    rect(g, 9, 14, 9, 20, isFlamingo ? p : a);
                    if (isFlamingo) {
                        line(g, 11, 14, 13, 17, p); line(g, 13, 17, 10, 18, p);
                    } else {
                        rect(g, 11 + step, 14, 11 + step, 20, a);
                    }
                } else {
                    rect(g, 9 + step, 17, 11 + step, 19, a);
                }
            }
            case PEACOCK_PHEASANT -> {
                // 공작새·꿩: 화려한 대형 부채 꼬리 / 긴 장식 꼬리 + 깃털 왕관
                if ("PEACOCK".equals(id)) {
                    // 거대 부채 공작 꼬리 + 눈알 무늬!
                    oval(g, 7.6f, 10.6f, 6.4f, 6.2f, s);
                    set(g, 4, 8, a); set(g, 7, 6, a); set(g, 10, 7, a);
                    set(g, 3, 12, a); set(g, 6, 11, a); set(g, 9, 10, a);
                    set(g, 4, 9, p); set(g, 7, 7, p); set(g, 6, 12, p);
                } else {
                    // 꿩 길쭉한 줄무늬 꼬리깃
                    line(g, 10, 13, 1, 9 - step, p);
                    line(g, 10, 14, 2, 11 - step, a);
                    line(g, 10, 15, 3, 13 - step, s);
                }
                oval(g, 13.0f, 13.8f, 3.8f, 3.0f, p);
                rect(g, 15, 8, 16, 12, p); // 우아한 목
                oval(g, 17.0f, 7.2f, 2.4f, 2.2f, p);
                if ((ft & F_CREST) != 0) {
                    set(g, 15, 4, a); set(g, 17, 3, a); set(g, 18, 4, a);
                }
                if ((ft & F_RED_NOSE) != 0) set(g, 18, 8, RED);
                eye(g, 17, 7, false);
                rect(g, 19, 7, 21, 8, a);
                rect(g, 11 + step, 17, 11 + step, 20, a);
                rect(g, 14 - step, 17, 14 - step, 20, a);
            }
            case HORSE_EQUINE -> {
                // 조랑말·얼룩말·유니콘·라마: 늘씬 말 체형 + 긴 목·주둥이 + 갈기·꼬리!
                if ("LLAMA".equals(id)) {
                    oval(g, 9.6f, 13.2f, 5.0f, 3.4f, p);
                    pill(g, 13, 5, 16, 13, p);
                    oval(g, 16.8f, 5.5f, 3.0f, 2.0f, p);
                    line(g, 14, 3, 13, 1, a); line(g, 16, 3, 17, 1, a); // 라마 긴 귀
                    eye(g, 16, 5, false); set(g, 19, 6, EYE);
                    rect(g, 6 + step, 16, 7 + step, 20, a);
                    rect(g, 12 - step, 16, 13 - step, 20, a);
                } else {
                    // 말 꼬리
                    line(g, 5, 11, 2, 16 + step, a); line(g, 4, 12, 2, 17 + step, darkA);
                    oval(g, 9.8f, 12.6f, 5.2f, 3.2f, p);
                    // 말 목 + 갈기
                    line(g, 13, 12, 15, 6, p); line(g, 14, 12, 16, 6, p); line(g, 15, 12, 17, 7, p);
                    if ((ft & F_MANE) != 0) {
                        line(g, 12, 10, 14, 5, a); line(g, 13, 9, 14, 4, a);
                    }
                    // 길쭉한 말 머리 & 주둥이
                    oval(g, 17.5f, 6.2f, 3.4f, 2.2f, p);
                    rect(g, 19, 6, 21, 8, s);
                    set(g, 15, 3, p); set(g, 16, 3, p); // 말 귀
                    if ((ft & F_STRIPES) != 0) {
                        // 얼룩말 선명한 줄무늬!
                        for (int sx = 7; sx <= 13; sx += 2) line(g, sx, 10, sx, 14, a);
                        set(g, 15, 7, a); set(g, 15, 9, a);
                    }
                    if ((ft & F_HORN_SINGLE) != 0) {
                        // 유니콘 황금 나선 외뿔 + 반짝임!
                        line(g, 18, 4, 22, 1, GOLD); set(g, 20, 2, WHITE);
                    }
                    eye(g, 17, 6, false);
                    rect(g, 6 + step, 15, 7 + step, 20, p); set(g, 6 + step, 20, a);
                    rect(g, 12 - step, 15, 13 - step, 20, p); set(g, 12 - step, 20, a);
                }
            }
            case FROG_AMPHIB -> {
                // 청개구리·두꺼비: 머리 위 튀어나온 큰 개구리 눈 2개 + 웅크린 뒷다리!
                oval(g, 12.0f, 13.8f, 6.0f, 4.2f, p);
                oval(g, 13.2f, 15.6f, 4.4f, 2.2f, s);
                // 튀어나온 큰 눈 두덩이 + 흰자!
                oval(g, 11.2f, 8.8f, 2.2f, 2.2f, p);
                oval(g, 15.8f, 8.8f, 2.2f, 2.2f, p);
                oval(g, 11.4f, 8.6f, 1.3f, 1.3f, WHITE); set(g, 12, 9, EYE);
                oval(g, 16.0f, 8.6f, 1.3f, 1.3f, WHITE); set(g, 16, 9, EYE);
                // 넓은 웃는 입
                line(g, 14, 13, 18, 13, dark);
                if ((ft & F_SPOTS) != 0) {
                    set(g, 8, 12, a); set(g, 10, 11, a); set(g, 9, 14, a);
                }
                // 접힌 튼튼 개구리 뒷다리
                oval(g, 7.0f, 15.6f, 2.8f, 2.2f, a);
                rect(g, 5 + step, 18, 10 + step, 20, a);
                rect(g, 14 - step, 18, 17 - step, 20, a);
            }
            case LIZARD_TAIL -> {
                // 도롱뇽·도마뱀붙이: 길고 물결치는 꼬리 + 낮은 도마뱀 몸 + 발가락
                line(g, 6, 15, 1, 13 - step, p);
                line(g, 6, 16, 2, 14 - step, dark);
                pill(g, 6, 13, 15, 16, p);
                rect(g, 8, 15, 14, 16, s);
                oval(g, 17.8f, 13.2f, 3.2f, 2.4f, p);
                if ((ft & F_SPOTS) != 0) {
                    set(g, 8, 13, a); set(g, 11, 14, a); set(g, 14, 13, a); set(g, 5, 14, a);
                }
                eye(g, 18, 12, true);
                rect(g, 8 + step, 17, 9 + step, 19, a);
                rect(g, 13 - step, 17, 14 - step, 19, a);
            }
            case RAPTOR_WING -> {
                // 검독수리·송골매: 웅장하게 펼친 양 날개 + 하얀/마스크 머리 + 황금 갈고리 부리·발톱
                oval(g, 11.6f, 12.2f - step, 4.2f, 4.4f, p);
                oval(g, 11.6f, 13.4f - step, 2.4f, 2.6f, s);
                // 웅장한 좌우 활강 날개 + 날개끝 깃털
                int wy = f == 0 ? 7 : 13;
                oval(g, 5.2f, wy, 4.6f, 2.4f, p);
                oval(g, 18.0f, wy, 4.6f, 2.4f, p);
                set(g, 1, wy - 1, dark); set(g, 22, wy - 1, dark);
                // 머리 (검독수리는 하얀 머리 대비, 송골매는 검은 마스크)
                oval(g, 11.8f, 6.8f - step, 3.0f, 2.6f, "EAGLE".equals(id) ? s : p);
                if ((ft & F_MASK) != 0) rect(g, 11, 6 - step, 14, 8 - step, dark);
                eye(g, 13, 6 - step, false);
                rect(g, 14, 7 - step, 17, 8 - step, a); set(g, 17, 9 - step, a); // 갈고리 부리
                rect(g, 10, 17 - step, 11, 19 - step, a); rect(g, 13, 17 - step, 14, 19 - step, a);
            }
            case BEAR_HEAVY -> {
                // 반달가슴곰·북극곰·나무늘보: 묵직한 곰 등 혹 + 둥근 귀 + 듬직한 주둥이!
                oval(g, 9.8f, 13.0f, 6.2f, 5.0f, p);
                oval(g, 11.5f, 10.2f, 4.0f, 3.0f, p); // 곰 어깨 혹
                oval(g, 16.5f, 9.4f, 4.0f, 3.6f, p);
                // 둥근 곰 귀
                oval(g, 14.0f, 5.6f, 1.5f, 1.5f, p); set(g, 14, 6, dark);
                oval(g, 18.2f, 5.6f, 1.5f, 1.5f, p); set(g, 18, 6, dark);
                // 넓은 주둥이
                oval(g, 19.6f, 10.6f, 2.2f, 1.8f, s);
                set(g, 21, 10, EYE);
                if ((ft & F_CRESCENT) != 0) {
                    // 반달가슴곰 선명한 흰색 V 반달!
                    line(g, 13, 13, 15, 15, WHITE); line(g, 15, 15, 17, 13, WHITE);
                }
                if ((ft & F_MASK) != 0) {
                    // 나무늘보 졸린 눈 마스크
                    oval(g, 17.5f, 9.6f, 2.6f, 2.2f, s);
                    rect(g, 16, 9, 19, 10, a);
                }
                eye(g, 17, 9, true);
                oval(g, 3.6f, 13.8f, 1.4f, 1.4f, p); // 몽글 곰 꼬리
                rect(g, 6 + step, 17, 9 + step, 20, dark);
                rect(g, 12 - step, 17, 15 - step, 20, dark);
            }
            case MONKEY_CLIMB -> {
                // 산원숭이: 빨간 얼굴 + 양옆 둥근 귀 + 높이 말린 물음표 꼬리!
                // 긴 물음표 꼬리
                line(g, 7, 15, 3, 12, p); line(g, 3, 12, 3, 7, p); line(g, 3, 7, 6, 6, p);
                oval(g, 10.8f, 14.0f, 4.0f, 3.8f, p);
                oval(g, 11.6f, 14.6f, 2.4f, 2.6f, s);
                // 머리 + 양옆 큰 귀 + 붉은 얼굴
                oval(g, 15.8f, 8.2f, 3.6f, 3.4f, p);
                oval(g, 12.2f, 8.2f, 1.4f, 1.4f, s);
                oval(g, 19.4f, 8.2f, 1.4f, 1.4f, s);
                oval(g, 16.4f, 8.8f, 2.6f, 2.4f, (ft & F_RED_NOSE) != 0 ? a : s);
                eye(g, 15, 8, false); eye(g, 18, 8, false);
                rect(g, 9 + step, 17, 11 + step, 20, s);
                rect(g, 13 - step, 17, 15 - step, 20, s);
            }
            case SEAL_AQUATIC -> {
                // 하프물범: 새하얀 통통 물범 + 갈라진 뒷지느러미 + 수염 + 까만 큰 눈!
                line(g, 5, 16, 2, 13 - step, a); line(g, 5, 16, 2, 18 + step, a); // 뒷지느러미
                oval(g, 11.2f, 14.2f, 6.2f, 4.0f, p);
                oval(g, 12.2f, 15.6f, 4.6f, 2.2f, s);
                oval(g, 16.8f, 10.6f, 3.4f, 3.2f, p);
                oval(g, 13.0f + step, 17.8f, 2.4f, 1.2f, dark); // 앞지느러미
                eye(g, 17, 10, true);
                set(g, 20, 11, EYE); // 까만 코
                set(g, 19, 12, BLUSH);
            }
            case GIRAFFE_TALL -> {
                // 아기 기린: 하늘로 쭉 뻗은 초장신 목 + 뿔 2개 + 기린 얼룩 무늬 + 긴 다리!
                oval(g, 9.5f, 13.0f, 4.6f, 2.8f, p);
                // 초장신 목! (y=12 -> y=3)
                pill(g, 13, 3, 15, 13, p);
                // 기린 머리 & 뿔(오시콘) 2개
                oval(g, 16.6f, 3.8f, 3.0f, 1.8f, p);
                set(g, 14, 1, a); set(g, 14, 2, a);
                set(g, 16, 1, a); set(g, 16, 2, a);
                set(g, 12, 3, p); // 귀
                // 기린 갈색 얼룩 패치 (목 + 몸!)
                rect(g, 7, 12, 8, 13, a); rect(g, 10, 11, 11, 13, a);
                set(g, 14, 6, a); set(g, 14, 9, a); set(g, 13, 11, a);
                line(g, 4, 13, 3, 16, p); set(g, 3, 17, a); // 꼬리술
                eye(g, 17, 3, false); set(g, 19, 4, a);
                // 긴 기린 다리
                rect(g, 6 + step, 15, 7 + step, 20, p); set(g, 6 + step, 20, a);
                rect(g, 12 - step, 15, 13 - step, 20, p); set(g, 12 - step, 20, a);
            }
            case ELEPHANT_BIG -> {
                // 아기 코끼리: 돔 머리 + 거대한 부채 귀 + 앞으로 길게 뻗어 끝이 말린 코 + 상아 + 기둥 다리!
                oval(g, 9.6f, 12.6f, 5.8f, 4.8f, p);
                oval(g, 15.8f, 9.2f, 4.2f, 4.0f, p);
                // 거대 부채 귀!
                oval(g, 12.6f, 9.8f, 3.0f, 3.8f, s);
                oval(g, 12.6f, 10.2f, 1.6f, 2.2f, a); // 귀 안쪽 분홍
                // 길고 끝이 위로 살짝 말린 코끼리 코!
                pill(g, 19, 9, 21, 15, p);
                rect(g, 20, 14, 22, 16, p);
                set(g, 22, 14, light); // 말린 코끝
                set(g, 18, 13, WHITE); set(g, 19, 13, WHITE); // 아기 상아
                eye(g, 17, 8, true);
                line(g, 4, 13, 2, 16, dark); set(g, 2, 17, dark); // 꼬리
                // 굵은 기둥 다리 + 발톱
                rect(g, 6 + step, 17, 8 + step, 20, p); set(g, 8 + step, 20, WHITE);
                rect(g, 12 - step, 17, 14 - step, 20, p); set(g, 14 - step, 20, WHITE);
            }
            case BIG_CAT -> {
                // 아기 사자·아기 호랑이·스라소니·설표범: 날렵 맹수 체형 + 갈기/줄무늬/점박이/귀붓털!
                boolean isSnowLeopard = "SNOW_LEOPARD".equals(id);
                boolean isLynx = "LYNX".equals(id);
                // 긴 꼬리 (스라소니는 짧은 꼬리, 설표범은 초장신 복슬 꼬리!)
                if (isLynx) {
                    oval(g, 4.5f, 12.2f, 1.4f, 1.4f, a);
                } else {
                    line(g, 6, 13, 2, 9 - step, p);
                    line(g, 6, 14, 2, 10 - step, isSnowLeopard ? p : dark);
                    if ((ft & F_MANE) != 0) oval(g, 2.0f, 8.6f - step, 1.4f, 1.4f, a); // 사자 꼬리술
                }
                oval(g, 10.4f, 13.4f, 5.0f, 3.4f, p);
                oval(g, 11.2f, 14.8f, 3.6f, 1.6f, s);
                // 갈기(사자) 먼저 그려 얼굴을 감싸기!
                if ((ft & F_MANE) != 0) {
                    oval(g, 16.2f, 8.8f, 4.8f, 4.6f, a);
                }
                oval(g, 16.8f, 8.8f, 3.4f, 3.0f, p);
                oval(g, 18.2f, 10.2f, 2.0f, 1.5f, s); // 밝은 입가
                set(g, 14, 5, p); set(g, 18, 5, p); // 귀
                if ((ft & F_EAR_TUFT) != 0) {
                    line(g, 14, 4, 13, 2, a); line(g, 18, 4, 19, 2, a); // 스라소니 귀 붓털!
                }
                if ((ft & F_STRIPES) != 0) {
                    // 호랑이 선명한 줄무늬!
                    for (int sx = 7; sx <= 13; sx += 2) { set(g, sx, 11, a); set(g, sx, 12, a); set(g, sx, 13, a); }
                    set(g, 16, 6, a); set(g, 17, 6, a);
                }
                if ((ft & F_SPOTS) != 0) {
                    set(g, 7, 12, a); set(g, 10, 11, a); set(g, 12, 13, a); set(g, 9, 14, a);
                    if (isSnowLeopard) { set(g, 4, 11 - step, a); set(g, 3, 10 - step, a); }
                }
                eye(g, 18, 8, true);
                set(g, 20, 10, BLUSH);
                rect(g, 7 + step, 16, 9 + step, 20, p);
                rect(g, 13 - step, 16, 15 - step, 20, p);
            }
            case BEETLE_GLOW -> {
                // 반딧불 풍뎅이: 매끈한 딱지날개 + 더듬이 + 반짝이는 황금 발광 꽁무니!
                oval(g, 5.5f, 13.8f, 2.6f, 2.2f, f == 0 ? GOLD : WHITE); // 발광 꽁무니
                oval(g, 11.4f, 12.6f, 5.4f, 3.8f, p);
                oval(g, 11.6f, 11.4f, 3.8f, 2.0f, s);
                line(g, 8, 12, 15, 12, dark); // 딱지날개 경계선
                oval(g, 17.2f, 13.0f, 2.2f, 2.0f, dark);
                line(g, 18, 11, 20, 8 - step, a); line(g, 19, 11, 21, 9 + step, a); // 더듬이
                eye(g, 18, 12, false);
                rect(g, 8 + step, 16, 8 + step, 18, dark);
                rect(g, 11, 16, 11, 18, dark);
                rect(g, 14 - step, 16, 14 - step, 18, dark);
            }
            case SHELL_CREATURE, UPRIGHT_HOP -> {
                // 위 개별 switch(id)에서 100% 처리되지만 안전 폴백 유지
                oval(g, 11.5f, 13.0f, 5.0f, 4.5f, p);
                oval(g, 12.5f, 14.0f, 3.0f, 2.6f, s);
                eye(g, 14, 11, true);
            }
        }
    }

    /** 4방향 인접 빈 칸에 정확히 1px 균일 검은 외곽선(OUTLINE)을 자동 생성해 비트맵으로 베이크. */
    private static Bitmap bakeWith1pxOutline(int[][] grid, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = grid[y][x];
                if (c != 0) {
                    bmp.setPixel(x, y, c);
                } else if (hasNeighbor(grid, w, h, x, y)) {
                    bmp.setPixel(x, y, OUTLINE);
                }
            }
        }
        return bmp;
    }

    private static boolean hasNeighbor(int[][] g, int w, int h, int x, int y) {
        if (x > 0 && g[y][x - 1] != 0) return true;
        if (x + 1 < w && g[y][x + 1] != 0) return true;
        if (y > 0 && g[y - 1][x] != 0) return true;
        return y + 1 < h && g[y + 1][x] != 0;
    }

    private static void eye(int[][] g, int x, int y, boolean large) {
        set(g, x, y, EYE);
        if (large) {
            set(g, x, y - 1, WHITE);
            set(g, x + 1, y, EYE);
        }
    }

    private static void oval(int[][] g, float cx, float cy, float rx, float ry, int c) {
        int x0 = Math.max(1, (int) Math.floor(cx - rx));
        int x1 = Math.min(g[0].length - 2, (int) Math.ceil(cx + rx));
        int y0 = Math.max(1, (int) Math.floor(cy - ry));
        int y1 = Math.min(g.length - 2, (int) Math.ceil(cy + ry));
        float invRx = 1f / Math.max(0.5f, rx);
        float invRy = 1f / Math.max(0.5f, ry);
        for (int y = y0; y <= y1; y++) {
            float dy = (y - cy) * invRy;
            for (int x = x0; x <= x1; x++) {
                float dx = (x - cx) * invRx;
                if (dx * dx + dy * dy <= 1.02f) {
                    set(g, x, y, c);
                }
            }
        }
    }

    private static void pill(int[][] g, int x0, int y0, int x1, int y1, int c) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                boolean corner = (x == x0 || x == x1) && (y == y0 || y == y1)
                        && (x1 - x0 >= 2) && (y1 - y0 >= 2);
                if (!corner) set(g, x, y, c);
            }
        }
    }

    private static void line(int[][] g, int x0, int y0, int x1, int y1, int c) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            set(g, x0, y0, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    private static void rect(int[][] g, int x0, int y0, int x1, int y1, int c) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) set(g, x, y, c);
        }
    }

    private static void set(int[][] g, int x, int y, int c) {
        if (y >= 1 && y < g.length - 1 && x >= 1 && x < g[0].length - 1) {
            g[y][x] = c;
        }
    }
}
