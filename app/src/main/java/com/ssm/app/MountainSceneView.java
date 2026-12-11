package com.ssm.app;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.text.NumberFormat;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Full-bleed 2.5D side-scrolling 8-bit pixel adventure world for "씀 3.0 — 알뜰 거지의 소비 산행":
 * - Smooth 5-stage real-time sky & atmosphere (새벽 · 아침 · 낮 · 저녁 · 밤)
 * - Continuous side-scrolling multi-layer parallax terrain shaped by real daily spending
 * - Rich 8-bit pixel props: layered pine/oak/sakura trees, bushes, mushrooms, signposts, flowers, puffy clouds, butterflies
 * - Adorable animal friend encounters (bunny, bluebird, squirrel, chick) popping 8-bit emote speech bubbles (♥ ♪ ! ★)
 * - Preserves touch day-scrubbing, cat petting, gyroscope parallax, and reduced-motion accessibility.
 */
@SuppressLint("ViewConstructor")
final class MountainSceneView extends View implements SensorEventListener {
    interface Listener {
        void onExploreDay(int dayIndex);
        void onCatPetted();
        default void onRewardUpdated() {}
        default void onCatSpeech(String message) {}
        default void onInspectTransaction(Transaction tx) {}
        default void onBattleReward(int xpGained, int coinsGained, boolean waveCleared, boolean leveledUp) {}
        default void onStageBossCleared(int clearedWorldIdx, SsmGameEngine.WorldDef nextWorld) {}
    }

    /** 횡스크롤 라인 디펜스 적(지상/공중 충동소비 몬스터 / 스테이지별 초대형 보스). */
    private static final class DefenseEnemy {
        boolean active;
        int kind; // 0:야식슬라임(지상), 1:카페유령(공중), 2:택배골렘(지상), 3:구독문어(지상), 4:박쥐드론(공중)
        boolean boss;
        boolean aerial;
        boolean midBoss;
        float damageMultiplier = 1f;
        float speedMultiplier = 1f;
        int bossWorldIdx;
        String name = "";
        org.json.JSONObject customMonster;
        int hp;
        int maxHp;
        float worldX;
        float airLiftDp;
        float hitFlash;
        float knockbackPx;
        float animPhase;
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
    }

    /** 종별 현실적 물리 타격 이펙트 (발톱 할퀴기 · 물어뜯기 · 돌진 흙먼지 · 새 발톱/깃털 · 혀 채찍 · 발굽 차기 · 도토리 투척). */
    private static final class PhysicalStrikeFx {
        static final int CLAW_SWIPE = 0;
        static final int BITE_SNAP = 1;
        static final int RAM_STOMP = 2;
        static final int TALON_PECK = 3;
        static final int TONGUE_WHIP = 4;
        static final int HORN_KICK = 5;
        static final int ACORN_TOSS = 6;
        static final int ENEMY_HIT = 7;
        static final int RELIC_LIGHTNING = 8;

        boolean active;
        int style;
        float startWorldX;
        float startLiftY;
        float targetWorldX;
        float targetLiftY;
        float age;
        float life;
        int color;
        int accentColor;
    }

    /** 전투 데미지 숫자 및 스킬 컷인 팝업. */
    private static final class DamagePop {
        boolean active;
        float worldX;
        float liftY;
        float age;
        float life;
        String text = "";
        int color;
        boolean crit;
    }

    private record TimeAtmosphere(
            int skyTop, int skyMid, int skyBottom,
            int cloudTop, int cloudMid, int cloudShadow,
            int tintColor, float tintStrength,
            float starAlpha, float sunProgress, boolean isNightMoon, boolean darkSky
    ) {}

    private static final class DustPuff {
        boolean active;
        float worldX;
        float offsetY;
        float vx;
        float vy;
        float age;
        float life;
        int sizePx;
        int rgb;
    }

    private static final class AnimalEncounter {
        AnimalCatalog.Species species;
        AdventurePhysics.AnimalBehavior behavior;
        float worldX;
        float anchorWorldX;
        float vx;
        float airOffsetY;
        float vy;
        float slopeDeg;
        boolean facingRight;
        int phase; // 0: 접근/탐색, 1: 인사/동행, 2: 떠나기
        float phaseTimer;
        float hopWait;
        float animPhase;
        float speedFactor;
        float scaleBias;
        boolean greeted;
        boolean departAhead;
        boolean shiny;
        long emoteUntilMs;
        PixelCatSprites.EmoteKind emote = PixelCatSprites.EmoteKind.EXCL;
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
    }

    private static final class TrailObstacle {
        AdventurePhysics.TrailObstacleKind kind;
        LedgerAdventureLogic.SpendEncounterKind spendKind; // null이면 일반 바위/상자, non-null이면 실제 소비 지출 오브젝트!
        float worldX;
        float widthDp;
        float heightDp;
        boolean hasPuddle;
        boolean jumped;
    }

    /** ③ 길가에 등장해 충동구매를 유혹하는 노점상 (탭해서 절약 방어 성공 시 +3 코인 · +5 XP) */
    private static final class TemptationMerchant {
        boolean active;
        boolean rejected;
        int variant;
        float worldX;
        String headline = "";
        String rejectReply = "";
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
        float bubbleLeft;
        float bubbleTop;
        float bubbleW;
        float bubbleH;
    }

    /** ④ 내 실제 최근 거래가 길 위 이정표로 등장 (지나가면 1인칭 코멘트, 탭하면 거래 상세 열기) */
    private static final class SpendSignpost {
        boolean active;
        boolean commented;
        float worldX;
        Transaction tx;
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
    }

    /** ⑥ 방금 결제·거래 추가 시 하늘에서 내려오는 영수증 낙하산 */
    private static final class ReceiptDrop {
        boolean active;
        float progress; // 0(하늘 상단) -> 1(거지 키우기 머리 위 착지)
        String label = "";
        String speech = "";
    }

    /** ⑥ 입금·환불 시 하늘에서 쏟아지는 황금 동전 비 */
    private static final class CoinDrop {
        boolean active;
        float screenX;
        float screenY;
        float vy;
    }

    /** ① 월드 10단계 고유 기믹 오브젝트 (우체통·점프버섯·낙엽더미·구름발판 등) */
    private static final class WorldGimmickSpot {
        boolean active;
        boolean triggered;
        String worldId = "";
        float worldX;
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
    }

    /** ④ 점프 콤보 러시용 공중 별사탕/황금 코인 */
    private static final class AirCoin {
        boolean active;
        float worldX;
        float airHeightDp;
        int variant; // 0: 황금 코인, 1: 별사탕
    }

    /** ⑤ 길 위 보물지도 유리병 조각 (3장 모으면 30초 황금 보물섬 피버!) */
    private static final class MapPieceDrop {
        boolean active;
        float worldX;
        float drawLeft;
        float drawTop;
        float drawW;
        float drawH;
    }

    private enum LandmarkKind { COTTAGE, STONE_ARCH, WOODEN_BRIDGE, LANTERN, CAMPFIRE_SPOT, REST_SPOT }

    private static final class TrailLandmark {
        LandmarkKind kind;
        float worldX;
        float widthDp;
        int variant;
        boolean visited;
    }

    private static final class UniquePuppy {
        boolean active;
        float worldX;
        float vx;
        float airOffsetY;
        float vy;
        float slopeDeg;
        boolean facingRight;
        float remainingSec;
        float barkCooldownSec;
        float animPhase;
        long barkUntilMs;
        boolean departing;
    }

    private static final class NightOwl {
        boolean active;
        float screenX;
        float screenY;
        float vx;
        float age;
    }

    private static final class BrookFishJump {
        boolean active;
        float worldX;
        float offsetY;
        float vy;
        float vx;
    }

    private static final class WishLantern {
        boolean active;
        float screenX;
        float screenY;
        float vy;
        float driftPhase;
        float age;
        float life;
    }

    private static final class GuideFirefly {
        boolean active;
        float worldX;
        float offsetY;
        float timer;
    }

    private static final class TrailTreasure {
        float worldX;
        int variant;
        boolean spotted;
        boolean collected;
    }

    private enum SkyEventKind { BALLOON, BIRD_FLOCK, SHOOTING_STAR }

    private static final class SkyEvent {
        boolean active;
        SkyEventKind kind;
        float screenX;
        float screenY;
        float vx;
        float vy;
        float age;
        float life;
        int variant;
    }

    private static final class PlayfulButterfly {
        boolean active;
        float worldX;
        float offsetY;
        float timer;
        int variant;
    }

    private static final NumberFormat WON = NumberFormat.getIntegerInstance(Locale.KOREA);

    private final Paint pixelPaint = PixelCatSprites.pixelPaint();
    private final Paint fillPaint = new Paint();
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tooltipRect = new RectF();
    private final RectF axisBarRect = new RectF();
    private final RectF axisChipRect = new RectF();
    private final RectF zoneBannerRect = new RectF();
    private final RectF ledgerCardRect = new RectF();
    private final int touchSlop;
    private final Random rng = new Random();
    private final List<AnimalEncounter> activeAnimals = new ArrayList<>(3);
    private final List<TrailObstacle> activeObstacles = new ArrayList<>(5);
    private final List<TrailLandmark> activeLandmarks = new ArrayList<>(5);
    private final List<TrailTreasure> activeTreasures = new ArrayList<>(3);
    private final TemptationMerchant activeMerchant = new TemptationMerchant();
    private final SpendSignpost activeSignpost = new SpendSignpost();
    private final ReceiptDrop activeReceiptDrop = new ReceiptDrop();
    private final CoinDrop[] coinRain = new CoinDrop[14];
    private final WorldGimmickSpot activeGimmick = new WorldGimmickSpot();
    private final MapPieceDrop activeMapPiece = new MapPieceDrop();
    private final SkyEvent skyEvent = new SkyEvent();
    private final PlayfulButterfly playfulButterfly = new PlayfulButterfly();
    private final UniquePuppy uniquePuppy = new UniquePuppy();
    private final NightOwl nightOwl = new NightOwl();
    private final BrookFishJump brookFish = new BrookFishJump();
    private final GuideFirefly guideFirefly = new GuideFirefly();
    private final WishLantern[] wishLanterns = new WishLantern[4];
    private final float[] cloudDrawX = new float[4];
    private final float[] cloudDrawY = new float[4];
    private final String[] recentSpeciesHistory = new String[4];
    private final DustPuff[] dustPuffs = new DustPuff[36];

    private TerrainEngine.TerrainProfile terrain;
    private SsmGameEngine.WorldDef world;
    private SsmGameEngine.PlayerProfile profile;
    private boolean hideAmounts;
    private boolean gyroEnabled = true;
    private boolean minimalMode;
    private Listener listener;

    private int exploredDayIndex = -1;
    private float scrollWorldPx = 0f;
    private float lastCycleW = 0f;
    private float lastSpanY = 0f;
    private float smoothedSlopeDeg = 0f;
    private float smoothedSlopeGrade = 0f;
    private AdventurePhysics.SlopeMotion slopeMotion = AdventurePhysics.SlopeMotion.FLAT;
    private float catStridePhase = 0f;
    private int lastCatStepIndex = -1;
    private float catAirOffsetY = 0f;
    private float catAirVy = 0f;
    private float catJumpSpeedPx = 0f;
    private float catLandSquash = 0f;
    private float nextObstacleWorldX = -1f;
    private AdventurePhysics.TrailObstacleKind lastObstacleKind = null;
    private AdventurePhysics.MapZone currentZone = AdventurePhysics.MapZone.FLOWER_MEADOW;
    private AdventurePhysics.MapZone prevZone = AdventurePhysics.MapZone.FLOWER_MEADOW;
    private float zoneBlend = 1f;
    private long zoneBannerUntilMs = 0L;
    private String zoneBannerLabel = "";
    private float zoneEndWorldX = -1f;
    private float nextLandmarkWorldX = -1f;
    private float nextTreasureWorldX = -1f;
    private AdventurePhysics.WeatherKind currentWeather = AdventurePhysics.WeatherKind.CLEAR;
    private float weatherTimerSec = 26f;
    private float weatherIntensity = 0f;
    private float rainbowAlpha = 0f;
    private float nextSkyEventSec = 10f;
    private float nextButterflyPlaySec = 22f;
    private float nextUniquePuppySec = -1f;
    private float nextOwlSec = 28f;
    private float nextGuideFireflySec = 24f;
    private float nextRareSkySec = 55f;
    private float fireflySwarmTimer = 0f;
    private float miniAuroraTimer = 0f;
    private float balloonTapLift = 0f;
    private int cloudBounceIdx = -1;
    private float cloudBounceTimer = 0f;
    private boolean doubleRainbow = false;
    private long restPauseUntilMs = 0L;
    private long catSleepUntilMs = 0L;
    private boolean catSleepingOnRestSpot = false;
    private float nextLateNightYawnSec = 35f;
    private int recentHistoryCursor = 0;
    private AdventurePhysics.AnimalBehavior lastAnimalBehavior = null;
    private float nextEncounterWorldX = -1f;
    private boolean spawnedFirstEncounter = false;
    private boolean nearAnimalThisFrame = false;
    private List<Transaction> recentTransactions = List.of();
    private String topCategory = "";
    private String lastSeenLatestTxId = null;
    private int signpostTxCursor = 0;
    private float nextMerchantSec = 11f;
    private float nextSignpostSec = 4.5f;
    private float piggyCoinTimerSec = 26f;
    private float piggyCoinPopTimer = 0f;
    private float piggyAnimPhase = 0f;
    private float piggyHopTimer = 0f;
    private float piggyDrawLeft = 0f;
    private float piggyDrawTop = 0f;
    private float piggyDrawW = 0f;
    private float piggyDrawH = 0f;
    private AnimalCatalog.Species partnerSpecies = null;
    private float partnerAnimPhase = 0f;
    private float nextGimmickSec = 7.5f;
    private float nextMapPieceSec = 18f;
    private float treasureFeverSec = 0f;
    private float feverCoinSpawnSec = 0f;
    private final AirCoin[] airCoins = new AirCoin[5];
    private float nextAirCoinWorldX = -1f;
    private int jumpComboCount = 0;
    private float jumpComboTimerSec = 0f;
    private String comboPopText = "";
    private float comboPopTimerSec = 0f;
    private final float[] motionOut = new float[4];
    private final float[] celestialOrbit = new float[8];
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix glowMatrix = new Matrix();
    private final RadialGradient moonGlowShader;
    private final RadialGradient sunGlowShader;
    private final RadialGradient warmSunGlowShader;
    // ② 돌발 10초 레이드 보스 & ⑨ 메가 로켓 피버 상태
    private boolean raidActive = false;
    private float raidTimeLeftSec = 0f;
    private int raidHp = 100;
    private int raidMaxHp = 100;
    private int raidTapCount = 0;
    private float raidShakeTimer = 0f;
    private String raidDmgPopText = "";
    private float raidDmgPopTimer = 0f;
    private float nextSurpriseRaidSec = 85f;
    private float megaFeverSec = 0f;
    private float megaFeverCoinTimer = 0f;
    // ⚔️ 횡스크롤 하드코어 RPG 전투 & 동행 동물(Lv.1~99: 1마리 / Lv.100+: 2마리) 상태
    private final DefenseEnemy[] defEnemies = new DefenseEnemy[4];
    private final PhysicalStrikeFx[] strikeFxPool = new PhysicalStrikeFx[12];
    private final DamagePop[] defDmgPops = new DamagePop[14];
    private IdleDefenseEngine.CombatSnapshot combatSnap;
    private int defWave = 1;
    private int defWaveKills = 0;
    private int defWaveTarget = 4;
    private float defSpawnTimer = 0.8f;
    private float catAtkCd = 0.4f;
    private int catCurrentHp = 90;
    private int catMaxHpCached = 90;
    private float catHitFlash = 0f;
    private float catKoTimer = 0f;
    private static float recoverySeconds() { return (float)GameData.number("recovery.seconds",10); }
    private float enemyCounterCd = 1.6f;
    private boolean warnedAerialThisWave = false;
    private final float[] squadAtkCd = new float[2];
    private final float[] squadSkillCd = new float[2];
    private final float[] squadLunge = new float[2];
    private final float[] squadFxTimer = new float[2];
    private final float[] squadTargetWorldX = new float[2];
    private final float[] squadTargetLiftDp = new float[2];
    private float catTargetWorldX = 0f;
    private float bossTimeLeftSec = 0f;
    private float bossTelegraphCd = 7.5f;
    private float bossTelegraphTimer = 0f;
    private float bossGroggyTimer = 0f;
    private float catParryStanceTimer = 0f;
    private final PixelVfxEngine pixelVfx = new PixelVfxEngine();
    private float lastCatScreenX = 0f;
    private float lastCatScreenY = 0f;
    // ① 합체 필살기 컷인 연출 상태
    private int tagBurstCharge = 0;
    private float tagBurstCutinTimer = 0f;
    private String tagBurstTitle = "";
    private AnimalCatalog.Species tagBurstPartner = null;
    // ② 돌발 황금 영수증 고블린 추격전 상태
    private boolean goldGoblinActive = false;
    private float goldGoblinWorldX = 0f;
    private float goldGoblinTimer = 0f;
    private float goldGoblinCooldown = 18f;
    private final RectF goldGoblinRect = new RectF();
    private final RectF bossRetryRect = new RectF();
    private final RectF parryBannerRect = new RectF();
    private boolean bossRetryVisible = false;
    private float catLunge = 0f;
    private int catComboStep = 0;
    // Damage combos may advance faster than the visible attack; keep its pose stable.
    private int catVisualComboStep = 0;
    private float legendaryHealTimer;
    private float legendaryHealAura;
    private java.util.List<String> relicSlots = java.util.List.of();
    private RelicCircuitEngine.Run relicRun;
    private RelicCircuitEngine.Proc relicNext;
    private DefenseEnemy relicTarget;
    private boolean relicAerial;
    private int relicBaseDamage;
    private float relicCooldown;
    private float relicProcWait;
    private float relicShadeTimer;
    private int relicShadeDamage;
    private boolean relicShadeAerial;
    private String relicChainText = "";
    private float relicChainTimer;
    private int hudBottomPx = 0;
    private String ultBannerText = "";
    private float ultBannerTimer = 0f;
    private int ultFlashColor = 0xfff8d55c;
    private float ultFlashTimer = 0f;
    private long battleKillSeq = 0L;
    private float catDrawX;
    private float catDrawY;
    private float catDrawW;
    private float catDrawH;
    private long petUntilMs;
    private long greetUntilMs;
    private PixelCatSprites.EmoteKind activeCatEmote = PixelCatSprites.EmoteKind.HEART;

    private float timeSec;
    private long lastFrameNanos;
    private boolean animating;
    private Choreographer.FrameCallback frameCallback;

    private SensorManager sensorManager;
    private Sensor tiltSensor;
    private float targetTiltX;
    private float targetTiltY;
    private float tiltX;
    private float tiltY;

    private float downX;
    private float downY;
    private boolean scrubbing;

    MountainSceneView(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        fillPaint.setAntiAlias(false);
        textPaint.setColor(0xff29372f);
        textPaint.setTextSize(dp(12.5f));
        textPaint.setTypeface(LedgerUi.pixelTypeface(context, true));
        textPaint.setFakeBoldText(false);
        axisTextPaint.setColor(0xfff5f8f2);
        axisTextPaint.setTextSize(dp(10.5f));
        axisTextPaint.setFakeBoldText(true);
        axisTextPaint.setTextAlign(Paint.Align.CENTER);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.2f));
        glowPaint.setDither(true);
        // 5단계 지수 감쇠 RadialGradient 사전 할당 (원형 경계선 0, GC 할당 0, 은은하게 퍼지는 감성 달빛·햇빛)
        float[] glowStops = new float[]{0f, 0.22f, 0.50f, 0.78f, 1.0f};
        moonGlowShader = new RadialGradient(0f, 0f, 1f,
                new int[]{0xccfff8e0, 0x7acde6ff, 0x36a2cbf5, 0x1080b0e8, 0x0080b0e8},
                glowStops, Shader.TileMode.CLAMP);
        sunGlowShader = new RadialGradient(0f, 0f, 1f,
                new int[]{0xccfffbe2, 0x7affefad, 0x32ffe28a, 0x0effd66e, 0x00ffd66e},
                glowStops, Shader.TileMode.CLAMP);
        warmSunGlowShader = new RadialGradient(0f, 0f, 1f,
                new int[]{0xd4ffe0a6, 0x80ffb46e, 0x38f28f55, 0x10e67a4c, 0x00e67a4c},
                glowStops, Shader.TileMode.CLAMP);
        sensorManager = context.getSystemService(SensorManager.class);
        if (sensorManager != null) {
            tiltSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        for (int i = 0; i < dustPuffs.length; i++) {
            dustPuffs[i] = new DustPuff();
        }
        for (int i = 0; i < wishLanterns.length; i++) {
            wishLanterns[i] = new WishLantern();
        }
        for (int i = 0; i < coinRain.length; i++) {
            coinRain[i] = new CoinDrop();
        }
        for (int i = 0; i < airCoins.length; i++) {
            airCoins[i] = new AirCoin();
        }
        for (int i = 0; i < defEnemies.length; i++) {
            defEnemies[i] = new DefenseEnemy();
        }
        for (int i = 0; i < strikeFxPool.length; i++) {
            strikeFxPool[i] = new PhysicalStrikeFx();
        }
        for (int i = 0; i < defDmgPops.length; i++) {
            defDmgPops[i] = new DamagePop();
        }
    }

    /** 홈 상단 HUD의 실제 하단 픽셀 좌표를 받아 캔버스 웨이브/보스 배지가 절대 겹치지 않게 자동 배치! */
    void setHudBottomPx(int bottomPx) {
        int clamped = Math.max(0, bottomPx);
        if (this.hudBottomPx != clamped) {
            this.hudBottomPx = clamped;
            invalidate();
        }
    }

    /** 홈 스탯 강화 / 덱 편성 직후 전투력 및 부대를 즉시 반영. */
    void refreshCombatState() {
        java.util.List<String> equippedRelics = RelicCircuitState.slots(getContext());
        if (!equippedRelics.equals(relicSlots)) clearRelicEffects();
        relicSlots = equippedRelics;
        boolean blessing = terrain != null
                && LedgerAdventureLogic.resolveSpendAura(terrain.metrics()) == LedgerAdventureLogic.SpendAuraMode.PIGGY_BUDDY;
        int lv = profile != null ? profile.level() : 1;
        this.combatSnap = IdleDefenseEngine.computeCombatSnapshot(getContext(), lv, blessing);
        int newMax = Math.max(50, this.combatSnap.maxHp());
        if (this.catMaxHpCached <= 0 || (catKoTimer <= 0f && newMax > this.catMaxHpCached)) {
            this.catCurrentHp = Math.min(newMax, this.catCurrentHp + Math.max(0, newMax - this.catMaxHpCached));
            if (this.catCurrentHp <= 0) this.catCurrentHp = newMax;
        }
        this.catMaxHpCached = newMax;
        this.catCurrentHp = Math.min(newMax, this.catCurrentHp);
        if (world != null) {
            this.defWave = IdleDefenseEngine.currentWave(getContext(), world.id());
            this.defWaveTarget = StageMonsterCatalog.waveTarget(this.defWave);
            this.bossRetryVisible = IdleDefenseEngine.isBossRetryReady(getContext(), world.id()) && this.defWave < 10;
        }
        invalidate();
    }

    /** 👑 보스 재도전 버튼 클릭 시 즉시 현재 스테이지 보스전 개시! */
    void triggerBossChallengeNow() {
        if (world == null) return;
        clearRelicEffects();
        IdleDefenseEngine.startBossRetry(getContext(), world.id());
        for (DefenseEnemy e : defEnemies) e.active = false;
        for (PhysicalStrikeFx fx : strikeFxPool) fx.active = false;
        defWave = 10;
        defWaveKills = 0;
        defWaveTarget = 1;
        defSpawnTimer = 0.25f;
        bossRetryVisible = false;
        bossTelegraphTimer = 0f;
        bossGroggyTimer = 0f;
        bossTelegraphCd = 6.5f;
        warnedAerialThisWave = false;
        catKoTimer = 0f;
        catCurrentHp = Math.max(50, catMaxHpCached);
        bossTimeLeftSec = IdleDefenseEngine.BOSS_TIME_LIMIT_SEC;
        SsmHaptics.confirm(this);
        AdventureDex.playSfx(getContext(), "bark");
        invalidate();
    }

    /** 탭드래곤(돌발 10초 레이드)은 완전히 삭제되었습니다 (호환용 no-op). */
    void startRaidBossNow() {
        raidActive = false;
    }

    /** ⑨ 메가 로켓 피버 30초 무지개 동전 폭포 즉시 발동! */
    void startMegaRocketFever() {
        megaFeverSec = 30.0f;
        megaFeverCoinTimer = 0.1f;
        catSleepUntilMs = 0L;
        catSleepingOnRestSpot = false;
        exploredDayIndex = -1;
        SsmHaptics.confirm(this);
        AdventureDex.playSfx(getContext(), "treasure");
        if (listener != null) {
            listener.onCatSpeech("🚀 메가 로켓 피버 발동!! 30초간 황금 동전 폭포를 쓸어담자냥!");
        }
        invalidate();
    }

    /** Shared 5-stage sky luminance helper so Home HUD typography always has crisp contrast. */
    static boolean isDarkSkyNow(SsmGameEngine.WorldDef world) {
        return computeAtmosphere(world, LocalTime.now()).darkSky();
    }

    void bind(TerrainEngine.TerrainProfile terrain, SsmGameEngine.WorldDef world,
              SsmGameEngine.PlayerProfile profile, boolean hideAmounts,
              boolean gyroEnabled, boolean minimalMode, Listener listener) {
        bind(terrain, world, profile, List.of(), "", hideAmounts, gyroEnabled, minimalMode, listener);
    }

    void bind(TerrainEngine.TerrainProfile terrain, SsmGameEngine.WorldDef world,
              SsmGameEngine.PlayerProfile profile, List<Transaction> recentTransactions, String topCategory,
              boolean hideAmounts, boolean gyroEnabled, boolean minimalMode, Listener listener) {
        String prevWorldId = this.world != null ? this.world.id() : null;
        String nextWorldId = world != null ? world.id() : null;
        boolean worldChanged = prevWorldId != null && nextWorldId != null && !prevWorldId.equals(nextWorldId);
        this.terrain = terrain;
        this.world = world;
        this.profile = profile;
        this.recentTransactions = recentTransactions == null ? List.of() : recentTransactions;
        this.topCategory = topCategory == null ? "" : topCategory;
        this.hideAmounts = hideAmounts;
        this.gyroEnabled = gyroEnabled;
        this.minimalMode = minimalMode;
        this.listener = listener;
        this.partnerSpecies = WorldAdventureEngine.selectedPartner(getContext());
        PixelCatSprites.setActiveSkin(DopamineEngine.selectedSkinId(getContext()));
        refreshCombatState();
        if (worldChanged) {
            onStageWorldChanged(world);
        }
        if (exploredDayIndex >= 0 && (terrain == null || exploredDayIndex >= terrain.points().size())) {
            exploredDayIndex = -1;
        }
        // ⑥ 방금 새 거래가 추가되거나 카드 결제가 수신됐는지 감지해 영수증 낙하산 / 금화 비 트리거!
        if (!this.recentTransactions.isEmpty()) {
            Transaction newest = this.recentTransactions.get(0);
            if (lastSeenLatestTxId != null && !lastSeenLatestTxId.equals(newest.transactionId)) {
                triggerNewTransactionCelebration(newest);
            }
            lastSeenLatestTxId = newest.transactionId;
        }
        updateSensorRegistration();
        updateAnimationLoop();
        invalidate();
    }

    /** 스테이지(월드) 전환 시 기존 동물·랜드마크를 비우고 새 스테이지 고유 환경과 동물 친구를 즉시 등장시킴. */
    private void onStageWorldChanged(SsmGameEngine.WorldDef newWorld) {
        clearRelicEffects();
        activeAnimals.clear();
        activeLandmarks.clear();
        activeObstacles.clear();
        activeTreasures.clear();
        activeGimmick.active = false;
        playfulButterfly.active = false;
        for (DefenseEnemy e : defEnemies) e.active = false;
        for (PhysicalStrikeFx fx : strikeFxPool) fx.active = false;
        defWave = IdleDefenseEngine.currentWave(getContext(), newWorld.id());
        defWaveKills = 0;
        defWaveTarget = StageMonsterCatalog.waveTarget(defWave);
        defSpawnTimer = 0.7f;
        bossTelegraphTimer = 0f;
        bossGroggyTimer = 0f;
        bossTelegraphCd = 7.0f;
        warnedAerialThisWave = false;
        catKoTimer = 0f;
        catCurrentHp = Math.max(50, catMaxHpCached);
        java.util.Arrays.fill(recentSpeciesHistory, null);
        nextLandmarkWorldX = -1f;
        nextObstacleWorldX = -1f;
        nextEncounterWorldX = scrollWorldPx + dp(160);
        spawnedFirstEncounter = false;
        zoneEndWorldX = scrollWorldPx + dp(AdventurePhysics.nextZoneLengthDp(rng));
        zoneBlend = 1f;
        int idx = AnimalCatalog.worldIndexOf(newWorld.id()) + 1;
        String icon = switch (newWorld.id()) {
            case "cheese_village" -> "🏡";
            case "green_forest" -> "🌲";
            case "sakura_hill" -> "🌸";
            case "mushroom_valley" -> "🍄";
            case "blue_ridge" -> "⛰️";
            case "autumn_mountain" -> "🍁";
            case "moonlight_lake" -> "🌙";
            case "snow_peak" -> "❄️";
            case "cloud_summit" -> "☁️";
            case "aurora_range" -> "🌌";
            default -> "🗺️";
        };
        zoneBannerLabel = icon + " STAGE " + idx + " · " + newWorld.name();
        zoneBannerUntilMs = System.currentTimeMillis() + 3400L;
        if ("aurora_range".equals(newWorld.id())) {
            miniAuroraTimer = Math.max(miniAuroraTimer, 18f);
        }
    }

    private void triggerNewTransactionCelebration(Transaction tx) {
        if (tx == null || minimalMode) return;
        if (Transaction.TYPE_INCOME.equals(tx.type) || Transaction.TYPE_REFUND.equals(tx.type)
                || Transaction.TYPE_REWARD.equals(tx.type)) {
            int vw = getWidth() > 0 ? getWidth() : Math.round(dp(390));
            for (int i = 0; i < coinRain.length; i++) {
                CoinDrop cd = coinRain[i];
                cd.active = true;
                cd.screenX = dp(24) + rng.nextFloat() * Math.max(dp(100), vw - dp(48));
                cd.screenY = -dp(12 + rng.nextFloat() * 140f);
                cd.vy = dp(115 + rng.nextFloat() * 65f);
            }
            activeCatEmote = PixelCatSprites.EmoteKind.STAR;
            greetUntilMs = System.currentTimeMillis() + 2600L;
            AdventureDex.playSfx(getContext(), "treasure");
            if (listener != null) listener.onCatSpeech(LedgerAdventureLogic.commentForTransaction(tx, hideAmounts));
        } else {
            activeReceiptDrop.active = true;
            activeReceiptDrop.progress = 0f;
            activeReceiptDrop.label = "-" + LedgerAdventureLogic.formatBadgeAmount(tx.amount, hideAmounts);
            activeReceiptDrop.speech = LedgerAdventureLogic.commentForTransaction(tx, hideAmounts);
            if (AdventureDex.recordDiscovery(getContext(), "wonder_RECEIPT_DROP") && listener != null) {
                listener.onRewardUpdated();
            }
        }
    }

    void returnToToday() {
        exploredDayIndex = -1;
        if (listener != null) listener.onExploreDay(-1);
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateSensorRegistration();
        updateAnimationLoop();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateSensorRegistration();
        updateAnimationLoop();
    }

    @Override protected void onDetachedFromWindow() {
        stopAnimationLoop();
        unregisterSensor();
        super.onDetachedFromWindow();
    }

    void pauseScene() {
        stopAnimationLoop();
        unregisterSensor();
    }

    void resumeScene() {
        updateSensorRegistration();
        updateAnimationLoop();
    }

    private void updateSensorRegistration() {
        if (!isAttachedToWindow() || getWindowVisibility() != VISIBLE
                || !gyroEnabled || minimalMode || !ValueAnimator.areAnimatorsEnabled()) {
            unregisterSensor();
            targetTiltX = 0f;
            targetTiltY = 0f;
            return;
        }
        if (sensorManager != null && tiltSensor != null) {
            sensorManager.unregisterListener(this);
            sensorManager.registerListener(this, tiltSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    private void unregisterSensor() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null || event.values.length < 2) return;
        float gx = Math.max(-5.5f, Math.min(5.5f, -event.values[0]));
        float gy = Math.max(-4.0f, Math.min(4.0f, event.values[1] - 6.0f));
        targetTiltX = gx / 5.5f;
        targetTiltY = gy / 4.0f;
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void updateAnimationLoop() {
        boolean shouldAnimate = isAttachedToWindow() && getWindowVisibility() == VISIBLE
                && !minimalMode && ValueAnimator.areAnimatorsEnabled();
        if (shouldAnimate && !animating) {
            animating = true;
            lastFrameNanos = 0L;
            frameCallback = nanos -> {
                if (!animating) return;
                float dt = lastFrameNanos == 0L ? (1f / 60f) : Math.min(0.05f, (nanos - lastFrameNanos) / 1_000_000_000f);
                lastFrameNanos = nanos;
                timeSec += dt;
                float alpha = Math.min(1f, dt * 8f);
                tiltX += (targetTiltX - tiltX) * alpha;
                tiltY += (targetTiltY - tiltY) * alpha;
                stepSideScrollAdventure(dt);
                invalidate();
                Choreographer.getInstance().postFrameCallback(frameCallback);
            };
            Choreographer.getInstance().postFrameCallback(frameCallback);
        } else if (!shouldAnimate && animating) {
            stopAnimationLoop();
        }
    }

    private void stepSideScrollAdventure(float dt) {
        if (terrain == null || terrain.points().isEmpty()) return;
        List<TerrainEngine.DayPoint> points = terrain.points();
        float cycleW = lastCycleW > 1f ? lastCycleW : Math.max(getWidth() * 1.45f, dp(520));
        float spanY = lastSpanY > 1f ? lastSpanY : Math.max(dp(120), getHeight() * 0.40f);

        float catWorldX = exploredDayIndex >= 0
                ? points.get(exploredDayIndex).normalizedX() * cycleW
                : scrollWorldPx;

        // 앞발·뒷발 간격으로 현재 지형 경사 각도와 기울기를 부드럽게 추적
        float pawSpan = dp(18);
        float hBack = sampleWorldHeight(points, catWorldX - pawSpan * 0.55f, cycleW);
        float hFront = sampleWorldHeight(points, catWorldX + pawSpan * 0.55f, cycleW);
        float yBack = -hBack * spanY;
        float yFront = -hFront * spanY;
        float targetGrade = AdventurePhysics.computeSlopeGrade(yBack, yFront, pawSpan * 1.10f);
        float targetDeg = AdventurePhysics.computeClampedTiltDeg(yBack, yFront, pawSpan * 1.10f);
        float damp = Math.min(1f, dt * 9.5f);
        smoothedSlopeGrade += (targetGrade - smoothedSlopeGrade) * damp;
        smoothedSlopeDeg += (targetDeg - smoothedSlopeDeg) * damp;
        slopeMotion = AdventurePhysics.classifySlope(smoothedSlopeGrade, slopeMotion);

        stepDustPuffs(dt);

        if (exploredDayIndex >= 0) return; // 날짜 탐색 중에는 위치 유지

        long nowMs = System.currentTimeMillis();
        if (catSleepingOnRestSpot && nowMs >= catSleepUntilMs) {
            catSleepingOnRestSpot = false;
            activeCatEmote = PixelCatSprites.EmoteKind.HEART;
            greetUntilMs = nowMs + 1800L;
        }
        float catSpeedPx = 0f;
        boolean pausedForRest = catKoTimer > 0f || (nowMs < restPauseUntilMs || nowMs < catSleepUntilMs) && catAirOffsetY <= dp(1);
        if (nowMs >= petUntilMs && !pausedForRest) {
            float baseSpeedDp = switch (terrain.metrics().mood()) {
                case VERY_RELAXED -> 42f;
                case COMFORTABLE -> 37f;
                case STRUGGLING -> 21f;
                case TIRED -> 26f;
                default -> 33f;
            };
            float slopeMult = AdventurePhysics.slopeSpeedMultiplier(smoothedSlopeGrade);
            float feverMult = megaFeverSec > 0f ? 2.4f : 1.0f;
            float walkSpeedPx = dp(baseSpeedDp * slopeMult * feverMult);
            catSpeedPx = (catAirOffsetY > dp(1) && catJumpSpeedPx > 0f) ? catJumpSpeedPx : walkSpeedPx;
            scrollWorldPx += catSpeedPx * dt;

            // ⑨ 메가 로켓 피버 업데이트 (탭드래곤 돌발 레이드 완전 삭제)
            raidActive = false;
            if (megaFeverSec > 0f) {
                megaFeverSec = Math.max(0f, megaFeverSec - dt);
                megaFeverCoinTimer -= dt;
                if (megaFeverCoinTimer <= 0f) {
                    megaFeverCoinTimer = 0.42f;
                    int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
                    for (CoinDrop cd : coinRain) {
                        if (!cd.active) {
                            cd.active = true;
                            cd.screenX = dp(20) + rng.nextFloat() * Math.max(dp(100), viewW - dp(40));
                            cd.screenY = -dp(12);
                            cd.vy = dp(140 + rng.nextFloat() * 60f);
                            break;
                        }
                    }
                    // 2.5초마다 자동 동전 폭포 +1● · +1 XP 적립 (밸런스 조정)
                    if (((int) (megaFeverSec * 10f)) % 25 == 0) {
                        SsmGameEngine.grantReward(getContext(),
                                "mega_fever:" + (System.currentTimeMillis() / 2200L),
                                "mega_fever", 1, 1, java.time.LocalDate.now().toString());
                        if (listener != null) listener.onRewardUpdated();
                    }
                }
                if (rng.nextFloat() < dt * 16f) {
                    spawnColoredPuff(scrollWorldPx - dp(24), dp(26), -dp(75), dp(-6 + rng.nextFloat() * 14f),
                            0.42f, 2, rng.nextBoolean() ? 0xfff8d55c : 0xffe45662);
                }
            }
            // ⑧ 황금 킹냥이 상시 황금 오라 스파클
            if ("golden_king".equals(DopamineEngine.selectedSkinId(getContext())) && rng.nextFloat() < dt * 5f) {
                spawnColoredPuff(scrollWorldPx + dp(-12 + rng.nextFloat() * 24f), dp(14 + rng.nextFloat() * 18f),
                        dp(-8 + rng.nextFloat() * 16f), dp(16), 0.55f, 2, 0xfff8d55c);
            }

            boolean excited = nearAnimalThisFrame || nowMs < greetUntilMs || playfulButterfly.active;
            float strideFreq = AdventurePhysics.strideFrequency(slopeMotion, smoothedSlopeGrade, excited);
            catStridePhase += dt * strideFreq;

            // 경사가 뚜렷한 오르막/내리막에서 발걸음마다 작은 픽셀 흙먼지 생성 (공중 점프 중 제외)
            int stepIdx = (int) Math.floor(catStridePhase);
            if (stepIdx != lastCatStepIndex && catAirOffsetY <= dp(1)) {
                lastCatStepIndex = stepIdx;
                if (slopeMotion == AdventurePhysics.SlopeMotion.UPHILL && smoothedSlopeGrade > 0.17f) {
                    spawnDustPuff(scrollWorldPx - dp(12), dp(1), -dp(16 + rng.nextFloat() * 14),
                            dp(14 + rng.nextFloat() * 12), 0.36f, 2);
                } else if (slopeMotion == AdventurePhysics.SlopeMotion.DOWNHILL && smoothedSlopeGrade < -0.17f) {
                    spawnDustPuff(scrollWorldPx + dp(8), dp(1), -dp(10 + rng.nextFloat() * 12),
                            dp(18 + rng.nextFloat() * 14), 0.32f, 2);
                }
            }
        }

        stepObstaclesAndCatJump(dt, catSpeedPx, cycleW, nowMs);
        stepAnimalEncounters(dt, catSpeedPx, cycleW, spanY, nowMs);
        stepUniquePuppy(dt, catSpeedPx, cycleW, spanY, nowMs);
        stepAdventureWorldEvents(dt, cycleW, nowMs);
        stepLedgerAdventureEvents(dt, catSpeedPx, cycleW, nowMs);
        stepDefenseBattle(dt, catSpeedPx);
    }

    /** ⚔️ 횡스크롤 하드코어 RPG 전투 루프 (지상/공중 엄격 분리 + 종별 현실 물리 공격 모션 + RPG HP/방어/반격 + 하드 스테이지 보스전!). */
    private void stepDefenseBattle(float dt, float catSpeedPx) {
        if (world == null || minimalMode || raidActive) { clearRelicEffects(); return; }
        if (combatSnap == null) refreshCombatState();
        if (combatSnap == null) return;

        stepRelicCircuit(dt);

        if (catLunge > 0f) catLunge = CombatMotionTiming.advance(catLunge, dt, false);
        if (catHitFlash > 0f) catHitFlash = Math.max(0f, catHitFlash - dt * 5.5f);
        if (ultBannerTimer > 0f) ultBannerTimer = Math.max(0f, ultBannerTimer - dt);
        if (ultFlashTimer > 0f) ultFlashTimer = Math.max(0f, ultFlashTimer - dt);
        for (int i = 0; i < 2; i++) {
            if (squadLunge[i] > 0f) squadLunge[i] = CombatMotionTiming.advance(squadLunge[i], dt, true);
            if (squadFxTimer[i] > 0f) squadFxTimer[i] = Math.max(0f, squadFxTimer[i] - dt * 2.8f);
        }

        for (PhysicalStrikeFx fx : strikeFxPool) {
            if (!fx.active) continue;
            fx.age += dt;
            if (fx.age >= fx.life) fx.active = false;
        }
        for (DamagePop pop : defDmgPops) {
            if (!pop.active) continue;
            pop.age += dt;
            if (pop.age >= pop.life) pop.active = false;
        }

        // 기절 회복 중이면 3초 후 캠프 회복 완료 후 재출격!
        if (catKoTimer > 0f) {
            catKoTimer = Math.max(0f, catKoTimer - dt);
            catCurrentHp = recoveryHp(combatSnap.maxHp(), catKoTimer);
            if (catKoTimer <= 0f) {
                catKoTimer = 0f;
                catCurrentHp = Math.max(1, Math.round(combatSnap.maxHp() * 0.5f));
                defSpawnTimer = 0.8f;
                if (listener != null) {
                    listener.onCatSpeech("캠프에서 숨을 고르고 다시 일어섰다냥! HP 50% 회복!");
                }
            }
            return;
        }

        int worldIdx = AnimalCatalog.worldIndexOf(world.id());
        int loop = IdleDefenseEngine.waveClearLoop(getContext(), world.id());
        List<IdleDefenseEngine.SquadMember> squad = combatSnap.squad();
        stepLegendaryHealing(dt, squad);
        boolean hasTank = false;
        boolean hasFlyer = false;
        for (IdleDefenseEngine.SquadMember m : squad) {
            if (m.role() == IdleDefenseEngine.CombatRole.TANK) hasTank = true;
            if (m.species().isFlyer()) hasFlyer = true;
        }
        float frontlineX = scrollWorldPx + dp(hasTank ? 72f : 52f);

        // 1. 웨이브 몬스터 & 10웨이브 스테이지 보스 스폰
        int aliveCount = 0;
        boolean bossAlive = false;
        boolean aerialAlive = false;
        for (DefenseEnemy e : defEnemies) {
            if (e.active) {
                aliveCount++;
                if (e.boss) bossAlive = true;
                if (e.aerial) aerialAlive = true;
            }
        }
        if (aerialAlive && !hasFlyer && !warnedAerialThisWave) {
            warnedAerialThisWave = true;
            if (listener != null) {
                listener.onCatSpeech("✈️ 공중 몬스터 출현! 공중 동물(새)을 동행시켜야 공격할 수 있다냥!");
            }
        }
        boolean isBossWave = defWave >= 10;
        boolean isMidBossWave = defWave == 5;
        int maxConcurrent = isBossWave || isMidBossWave ? 1 : 2;
        int remainingToSpawn = Math.max(0, defWaveTarget - defWaveKills - aliveCount);
        if (remainingToSpawn > 0 && aliveCount < maxConcurrent) {
            defSpawnTimer -= dt;
            if (defSpawnTimer <= 0f) {
                spawnDefenseEnemy(worldIdx, defWave, loop, isBossWave);
                defSpawnTimer = isBossWave ? 1.6f : (1.45f + rng.nextFloat() * 0.75f);
            }
        }

        if (catParryStanceTimer > 0f) catParryStanceTimer = Math.max(0f, catParryStanceTimer - dt);
        if (tagBurstCutinTimer > 0f) tagBurstCutinTimer = Math.max(0f, tagBurstCutinTimer - dt);
        // ② 돌발 황금 영수증 고블린 추격전 업데이트!
        if (goldGoblinActive) {
            goldGoblinTimer -= dt;
            goldGoblinWorldX += dp(56f) * dt;
            if (goldGoblinTimer <= 0f || goldGoblinWorldX > scrollWorldPx + dp(290f)) {
                goldGoblinActive = false;
                goldGoblinCooldown = 28f + rng.nextFloat() * 18f;
            }
        } else if (exploredDayIndex < 0 && !minimalMode) {
            goldGoblinCooldown -= dt;
            if (goldGoblinCooldown <= 0f) {
                goldGoblinActive = true;
                goldGoblinWorldX = scrollWorldPx + dp(28f);
                goldGoblinTimer = 6.5f;
                spawnDamagePop(scrollWorldPx + dp(36f), dp(54f), "황금 영수증 도둑 출현! 탭!", 0xfff8d85c, true);
            }
        }
        if (pixelVfx.update(dt)) return; // 크리티컬·패링 히트스톱 찰나 정지!

        // 하드 보스전 35초 제한시간 + 3번: 보스 강공격 전조(Telegraph) & 저스트 패링/그로기 시스템!
        if (bossAlive) {
            bossTimeLeftSec -= dt;
            if (bossGroggyTimer > 0f) {
                bossGroggyTimer = Math.max(0f, bossGroggyTimer - dt);
            } else if (bossTelegraphTimer > 0f) {
                bossTelegraphTimer -= dt;
                if (bossTelegraphTimer <= 0f) {
                    // 패링 미시도 -> 보스 강타 발동! (방어력·HP·포션으로 버틸 수 있음)
                    bossTelegraphTimer = 0f;
                    bossTelegraphCd = 7.5f;
                    int slamRaw = Math.round(IdleDefenseEngine.enemyAttackDamage(worldIdx, defWave, loop, true) * 1.75f);
                    int taken = Math.max(2, slamRaw - combatSnap.defense());
                    applyCatDamage(taken, true, worldIdx, bossAlive);
                    if (catKoTimer > 0f) return;
                }
            } else {
                bossTelegraphCd -= dt;
                if (bossTelegraphCd <= 0f) {
                    bossTelegraphTimer = 1.65f; // 1.65초 저스트 패링 타임!
                    AdventureDex.playSfx(getContext(), "bark");
                }
            }
            if (bossTimeLeftSec <= 0f) {
                for (DefenseEnemy e : defEnemies) {
                    if (e.boss) e.active = false;
                }
                IdleDefenseEngine.markBossFailedRetreat(getContext(), world.id());
                defWave = 9;
                defWaveKills = 0;
                defWaveTarget = 4;
                bossRetryVisible = true;
                bossTelegraphTimer = 0f;
                bossGroggyTimer = 0f;
                warnedAerialThisWave = false;
                defSpawnTimer = 1.0f;
                if (listener != null) {
                    IdleDefenseEngine.StageBossDef bDef = IdleDefenseEngine.stageBossFor(worldIdx);
                    listener.onCatSpeech(bDef.aerial() && !hasFlyer
                            ? "✈️ 공중 보스다냥! 비행 동물(새)을 동행시키고 👑 보스 재도전하자냥!"
                            : "보스가 너무 강하다냥! 스탯·장비를 강화하고 👑 보스 재도전하자냥!");
                }
                return;
            }
        } else {
            bossTelegraphTimer = 0f;
            bossGroggyTimer = 0f;
            bossRetryVisible = IdleDefenseEngine.isBossRetryReady(getContext(), world.id()) && defWave < 10;
        }

        // 2. 몬스터 전진, 지상/공중 전선 유지 & 몬스터 반격 (RPG HP·방어력·포션 전투!)
        boolean anyAtFront = false;
        int frontlineRank = 0;
        DefenseEnemy attackerEnemy = null;
        for (DefenseEnemy e : defEnemies) {
            if (!e.active) continue;
            e.animPhase += dt;
            if (e.hitFlash > 0f) e.hitFlash = Math.max(0f, e.hitFlash - dt * 6f);
            if (e.knockbackPx > 0f) {
                float stepKb = Math.min(e.knockbackPx, dp(155f) * dt);
                e.worldX += stepKb;
                e.knockbackPx -= stepKb;
            }
            float desiredX = frontlineX + dp(e.boss || e.midBoss ? 22f : (e.aerial ? 14f : 8f))
                    + dp(frontlineRank++ * 46f);
            if (e.worldX > desiredX) {
                float marchSpeed = dp(e.boss || e.midBoss ? 30f : (e.aerial ? 48f : 42f)) * e.speedMultiplier;
                e.worldX = Math.max(desiredX, e.worldX - (marchSpeed - catSpeedPx * 0.35f) * dt);
            } else {
                e.worldX = Math.max(desiredX, e.worldX + catSpeedPx * dt);
                anyAtFront = true;
                if (attackerEnemy == null || e.boss) attackerEnemy = e;
            }
        }

        if (anyAtFront && attackerEnemy != null && !(attackerEnemy.boss && (bossGroggyTimer > 0f || bossTelegraphTimer > 0f))) {
            enemyCounterCd -= dt;
            if (enemyCounterCd <= 0f) {
                enemyCounterCd = attackerEnemy.boss ? 1.75f : 2.15f;
                int rawAtk = Math.max(1, Math.round(IdleDefenseEngine.enemyAttackDamage(worldIdx, defWave, loop, attackerEnemy.boss)
                        * attackerEnemy.damageMultiplier));
                int taken = Math.max(1, rawAtk - combatSnap.defense());
                spawnStrikeFx(PhysicalStrikeFx.ENEMY_HIT, attackerEnemy.worldX, dp(attackerEnemy.airLiftDp + 16f),
                        scrollWorldPx, dp(18f), 0xffff4a5a, 0xffffd86b, 0.28f);
                applyCatDamage(taken, attackerEnemy.boss, worldIdx, bossAlive);
                if (catKoTimer > 0f) return;
            }
        } else {
            // 비전투 이동 시 자연 HP 소량 회복
            if (catCurrentHp < combatSnap.maxHp()) {
                catCurrentHp = Math.min(combatSnap.maxHp(), catCurrentHp + Math.round(combatSnap.maxHp() * 0.03f * dt + 0.01f));
            }
        }

        // 3. 거지 키우기 대장 3단 콤보 물리 근접 공격 (1타 냥냥펀치 → 2타 공중 할퀴기 → 3타 360° 회전 찍기!)
        DefenseEnemy catTarget = findNearestEnemyFor(null, scrollWorldPx, dp(IdleDefenseEngine.attackRangeDp(null) + 26f));
        if (catTarget != null) {
            catAtkCd -= dt;
            if (catAtkCd <= 0f) {
                catAtkCd = 1.0f / Math.max(0.55f, combatSnap.attacksPerSec());
                catComboStep = (catComboStep + 1) % 3;
                boolean crit = rng.nextFloat() < combatSnap.critChance() || (catTarget.boss && bossGroggyTimer > 0f);
                if (crit && catComboStep != 2) catComboStep = 2; // 치명타·그로기 시 3타 360° 회전 찍기 연출!
                startCatAttackMotion(catTarget.worldX, crit);
                float comboMult = (catComboStep == 2) ? 1.25f : 1.0f;
                float groggyMult = (catTarget.boss && bossGroggyTimer > 0f) ? 1.50f : 1.0f;
                float raw = combatSnap.catAttack() * comboMult * groggyMult * (crit ? combatSnap.critMult() : 1.0f);
                if (catTarget.boss && "white_tiger".equals(combatSnap.activeEvoSkinId())) {
                    raw *= 1.45f;
                }
                int dmg = Math.max(1, Math.round(raw));
                int clawCol = "cosmic_emperor".equals(combatSnap.activeEvoSkinId()) ? 0xffd1b3ff
                        : ("white_tiger".equals(combatSnap.activeEvoSkinId()) ? 0xff9ef0ff : 0xfffff7d6);
                int fxStyle = (catComboStep == 2) ? PhysicalStrikeFx.RAM_STOMP : PhysicalStrikeFx.CLAW_SWIPE;
                spawnStrikeFx(fxStyle, scrollWorldPx + dp(14), dp(18),
                        catTarget.worldX, dp(18), clawCol, 0xfff8b84e, 0.30f);
                if (catComboStep == 2) {
                    spawnStrikeFx(PhysicalStrikeFx.CLAW_SWIPE, scrollWorldPx + dp(14), dp(22),
                            catTarget.worldX, dp(22), 0xffffe26b, 0xffe05d22, 0.32f);
                }
                applyDamageToEnemy(catTarget, dmg, crit, dp(catComboStep == 2 ? 15f : (hasTank ? 9f : 5f)), worldIdx);
            }
        }

        // 4. 동행 동물(Lv.1~99: 1마리 / Lv.100+: 최대 2마리): 공중=공중 전용, 지상=지상 전용 + 종별 현실 공격 모션!
        float cdReduction = "russian_blue".equals(combatSnap.activeEvoSkinId()) ? 0.75f : 1.0f;
        float ultBonus = "cosmic_emperor".equals(combatSnap.activeEvoSkinId()) ? 1.80f : 1.0f;
        int cap = Math.min(IdleDefenseEngine.SQUAD_SIZE, squad.size());
        for (int i = 0; i < cap; i++) {
            IdleDefenseEngine.SquadMember m = squad.get(i);
            float sx = squadBaseWorldX(m, i);
            float rangePx = dp(IdleDefenseEngine.attackRangeDp(m.species()));
            DefenseEnemy target = findNearestEnemyFor(m.species(), sx, rangePx);
            if (target == null) continue;

            squadAtkCd[i] -= dt;
            if (squadAtkCd[i] <= 0f) {
                float baseCd = m.species().isFlyer() ? 0.92f : switch (m.role()) {
                    case MELEE -> 0.86f;
                    case RANGED -> 1.08f;
                    case TANK -> 1.38f;
                    case SUPPORT -> 1.30f;
                };
                squadAtkCd[i] = baseCd;
                if (CombatMotionTiming.canStart(squadLunge[i])) {
                    squadLunge[i] = 1.0f;
                    squadTargetWorldX[i] = target.worldX;
                    squadTargetLiftDp[i] = target.aerial ? target.airLiftDp : 0f;
                }
                squadFxTimer[i] = 1.0f;

                boolean crit = rng.nextFloat() < combatSnap.critChance();
                float airBonus = (m.species().isFlyer() && target.aerial) ? 1.35f : 1.0f;
                int dmg = Math.max(1, Math.round(m.attackPower() * airBonus * (crit ? combatSnap.critMult() : 1.0f)));
                int strikeStyle = strikeStyleFor(m.species());
                float startLift = m.species().isFlyer() ? dp(92f + i * 14f) : dp(15f);
                spawnStrikeFx(strikeStyle, sx, startLift, target.worldX, dp(target.airLiftDp + 16f),
                        m.species().primary(), m.species().accent(),
                        strikeStyle == PhysicalStrikeFx.ACORN_TOSS ? 0.34f : 0.30f);
                float kb = m.role() == IdleDefenseEngine.CombatRole.TANK ? dp(24f)
                        : (m.species().isFlyer() ? dp(9f) : dp(5f));
                applyDamageToEnemy(target, dmg, crit, kb, worldIdx);
            }

            // The healer's active skill is handled before target lookup, including empty battlefields.
            if (LegendaryHealer.isHealer(m.species())) continue;
            // 에픽 / 유니크 / 전설 성수 액티브 & 필살기 (엄격한 지상/공중 타겟팅 규칙 준수!)
            AnimalCatalog.Rarity r = m.species().rarity();
            if (r == AnimalCatalog.Rarity.EPIC || r == AnimalCatalog.Rarity.UNIQUE || r == AnimalCatalog.Rarity.MYTHIC) {
                squadSkillCd[i] -= dt;
                if (squadSkillCd[i] <= 0f) {
                    float nextCd = (r == AnimalCatalog.Rarity.MYTHIC ? 8.5f : (r == AnimalCatalog.Rarity.UNIQUE ? 7.6f : 6.8f)) * cdReduction;
                    squadSkillCd[i] = nextCd;
                    if (CombatMotionTiming.canStart(squadLunge[i])) {
                        squadLunge[i] = 1.0f;
                        squadTargetWorldX[i] = target.worldX;
                        squadTargetLiftDp[i] = target.aerial ? target.airLiftDp : 0f;
                    }
                    squadFxTimer[i] = 1.0f;
                    float mult = (r == AnimalCatalog.Rarity.MYTHIC ? 3.2f : (r == AnimalCatalog.Rarity.UNIQUE ? 2.2f : 1.65f)) * ultBonus;
                    int skillDmg = Math.max(4, Math.round(m.attackPower() * mult));
                    if (r == AnimalCatalog.Rarity.MYTHIC || r == AnimalCatalog.Rarity.UNIQUE) {
                        ultBannerText = (r == AnimalCatalog.Rarity.MYTHIC ? "👑 " : "✨ ")
                                + m.species().name() + " · " + m.skillName() + "!";
                        ultBannerTimer = 1.75f;
                        ultFlashColor = m.species().primary();
                        ultFlashTimer = 0.28f;
                    }
                    int strikeStyle = strikeStyleFor(m.species());
                    for (DefenseEnemy e : defEnemies) {
                        if (!e.active) continue;
                        if (!IdleDefenseEngine.canAttackTarget(m.species(), e.aerial)) continue;
                        spawnStrikeFx(strikeStyle, sx, m.species().isFlyer() ? dp(92f) : dp(16f),
                                e.worldX, dp(e.airLiftDp + 18f), m.species().accent(), 0xfff8d55c, 0.36f);
                        applyDamageToEnemy(e, skillDmg, true, dp(20f), worldIdx);
                    }
                }
            }
        }
    }

    private void stepLegendaryHealing(float dt, List<IdleDefenseEngine.SquadMember> squad) {
        legendaryHealTimer = Math.max(0f, legendaryHealTimer - dt);
        legendaryHealAura = Math.max(0f, legendaryHealAura - dt);
        if (catKoTimer > 0f || combatSnap == null) return;
        IdleDefenseEngine.SquadMember healer = null;
        for (var member : squad) if (LegendaryHealer.isHealer(member.species())) { healer = member; break; }
        if (healer == null) return; // Equipment changes must not reset the eight-second cooldown.
        if (legendaryHealTimer > 0f || !LegendaryHealer.shouldCast(catCurrentHp, combatSnap.maxHp())) return;
        int heal = LegendaryHealer.healAmount(combatSnap.maxHp(), catCurrentHp, healer.starRank());
        if (heal <= 0) return;
        catCurrentHp += heal;
        legendaryHealTimer = LegendaryHealer.COOLDOWN_SEC;
        legendaryHealAura = 1.2f;
        ultBannerText = "루미아 · 월광 생명의 샘 +" + heal + " HP";
        ultBannerTimer = 1.7f;
        ultFlashColor = 0xff9be4c6;
        ultFlashTimer = 0.18f;
        spawnDamagePop(scrollWorldPx, dp(50), "+" + heal + " HP", 0xff9cf5c3, true);
        for (int i = 0; i < 6; i++) spawnColoredPuff(scrollWorldPx + dp(-16 + i * 6), dp(12 + i % 3 * 6),
                dp(-10 + i * 4), dp(22 + i * 3), .8f, 2, 0xffa8edc4);
    }

    /** 냥이 피격 처리 + ❤️ 5번: HP 35% 이하 시 캠핑 쉼터 회복 포션 자동 복용! */
    private void applyCatDamage(int taken, boolean heavy, int worldIdx, boolean bossAlive) {
        catCurrentHp = Math.max(0, catCurrentHp - taken);
        catHitFlash = 1.0f;
        spawnDamagePop(scrollWorldPx, dp(34f), "-" + taken + " HP", 0xffff5c6c, heavy);
        if (catCurrentHp > 0 && combatSnap != null && catCurrentHp <= combatSnap.maxHp() * 0.35f) {
            if (IdleDefenseEngine.consumePotion(getContext())) {
                int heal = Math.max(25, Math.round(combatSnap.maxHp() * 0.55f));
                catCurrentHp = Math.min(combatSnap.maxHp(), catCurrentHp + heal);
                AdventureDex.playSfx(getContext(), "treasure");
                spawnDamagePop(scrollWorldPx, dp(46f), "🧪 +" + heal + " HP!", 0xff5ef28c, true);
                for (int k = 0; k < 5; k++) {
                    spawnColoredPuff(scrollWorldPx + dp(-10 + k * 5), dp(18), dp(-8 + k * 4), dp(26), 0.55f, 2, 0xff5ef28c);
                }
                if (listener != null) {
                    listener.onCatSpeech("🧪 위기 탈출! 캠핑 쉼터 회복 포션을 자동 복용했다냥!");
                }
                return;
            }
        }
        if (catCurrentHp <= 0) {
            catKoTimer = recoverySeconds();
            clearRelicEffects();
            catLunge = 0f;
            catParryStanceTimer = 0f;
            bossTelegraphTimer = 0f;
            bossGroggyTimer = 0f;
            for (DefenseEnemy e : defEnemies) e.active = false;
            if (bossAlive) {
                IdleDefenseEngine.markBossFailedRetreat(getContext(), world.id());
                defWave = 9;
                defWaveKills = 0;
                defWaveTarget = 4;
                bossRetryVisible = true;
            } else {
                defWaveKills = Math.max(0, defWaveKills - 1);
            }
            warnedAerialThisWave = false;
            if (listener != null) {
                listener.onCatSpeech("😵 체력이 다했다냥! 쉼터에서 🧪 포션을 챙기거나 🛡️ 방어를 올리자냥!");
            }
        }
    }

    /** ⚔️ 3번: 보스 전조 타이밍 저스트 패링 성공 → 3초 그로기 + 360° 치명타 카운터 폭딜! */
    private void executeJustParry() {
        DefenseEnemy boss = null;
        for (DefenseEnemy e : defEnemies) {
            if (e.active && e.boss) { boss = e; break; }
        }
        if (boss == null || combatSnap == null) return;
        bossTelegraphTimer = 0f;
        bossGroggyTimer = 3.0f;
        catParryStanceTimer = 0.55f;
        bossTelegraphCd = 8.0f;
        if (lastCatScreenX > 0f) {
            pixelVfx.spawnParryCounter(lastCatScreenX + dp(28), lastCatScreenY - dp(24), dp(2.4f));
        }
        SsmHaptics.confirm(this);
        AdventureDex.playSfx(getContext(), "treasure");
        ultBannerText = "⚡ JUST PARRY!! 보스 3초 그로기 + 주인공 폭딜 반격!";
        ultBannerTimer = 1.9f;
        ultFlashColor = 0xfff8cc46;
        ultFlashTimer = 0.30f;
        spawnDamagePop(scrollWorldPx, dp(48f), "⚡ JUST PARRY!", 0xffffe26b, true);
        int worldIdx = AnimalCatalog.worldIndexOf(world != null ? world.id() : "");
        if (!boss.aerial) {
            catComboStep = 2;
            catVisualComboStep = 2;
            catLunge = 1.0f;
            catTargetWorldX = boss.worldX;
            int counterDmg = Math.max(5, Math.round(combatSnap.catAttack() * 2.5f * combatSnap.critMult()));
            spawnStrikeFx(PhysicalStrikeFx.CLAW_SWIPE, scrollWorldPx + dp(14), dp(20),
                    boss.worldX, dp(22), 0xffffe26b, 0xffe05d22, 0.36f);
            spawnStrikeFx(PhysicalStrikeFx.RAM_STOMP, scrollWorldPx + dp(14), dp(14),
                    boss.worldX, dp(14), 0xffffd86b, 0xff9c7b56, 0.34f);
            applyDamageToEnemy(boss, counterDmg, true, dp(24f), worldIdx);
        } else {
            // 공중 보스 패링 시: 보스 3초 그로기 + 동행 중인 비행 동물이 있다면 즉시 급강하 폭딜!
            List<IdleDefenseEngine.SquadMember> sq = combatSnap.squad();
            for (int fi = 0; fi < Math.min(IdleDefenseEngine.SQUAD_SIZE, sq.size()); fi++) {
                if (sq.get(fi).species().isFlyer()) {
                    squadLunge[fi] = 1.0f;
                    squadTargetWorldX[fi] = boss.worldX;
                    squadTargetLiftDp[fi] = boss.airLiftDp;
                    int airCounter = Math.max(5, Math.round(sq.get(fi).attackPower() * 2.6f * combatSnap.critMult()));
                    spawnStrikeFx(PhysicalStrikeFx.TALON_PECK, squadBaseWorldX(sq.get(fi), fi), dp(58f),
                            boss.worldX, dp(boss.airLiftDp + 18f), sq.get(fi).species().primary(), 0xffffe26b, 0.36f);
                    applyDamageToEnemy(boss, airCounter, true, dp(18f), worldIdx);
                    break;
                }
            }
        }
        invalidate();
    }

    /** 동물 종별 현실적인 물리 공격 모션 타입 선택 (미사일/광탄 대신 실제 동물 행동 기반!). */
    private static int strikeStyleFor(AnimalCatalog.Species sp) {
        if (sp == null) return PhysicalStrikeFx.CLAW_SWIPE;
        if (sp.isFlyer()) return PhysicalStrikeFx.TALON_PECK;
        return switch (sp.shape()) {
            case BEAR_HEAVY, ELEPHANT_BIG, SHELL_CREATURE, SEAL_AQUATIC, CALF_BOVINE, PIG_BODY, GIRAFFE_TALL ->
                    PhysicalStrikeFx.RAM_STOMP;
            case FOX_CANID, BIG_CAT, LONG_DOG, LONG_WEASEL ->
                    PhysicalStrikeFx.BITE_SNAP;
            case FROG_AMPHIB, LIZARD_TAIL ->
                    PhysicalStrikeFx.TONGUE_WHIP;
            case HORSE_EQUINE, DEER_ANTLER, HORNED_GOAT, RABBIT, UPRIGHT_HOP, FLUFFY_SHEEP, SPINY_HEDGEHOG, MONKEY_CLIMB ->
                    PhysicalStrikeFx.HORN_KICK;
            case BUSHY_SQUIRREL ->
                    PhysicalStrikeFx.ACORN_TOSS;
            default -> PhysicalStrikeFx.CLAW_SWIPE;
        };
    }

    private void spawnDefenseEnemy(int worldIdx, int wave, int loop, boolean boss) {
        for (DefenseEnemy e : defEnemies) {
            if (e.active) continue;
            e.active = true;
            e.boss = boss;
            e.midBoss = !boss && wave == 5;
            e.bossWorldIdx = worldIdx;
            e.damageMultiplier = 1f;
            e.speedMultiplier = 1f;
            e.customMonster = null;
            if (boss) {
                IdleDefenseEngine.StageBossDef bDef = IdleDefenseEngine.stageBossFor(worldIdx);
                e.kind = 4;
                e.aerial = bDef.aerial();
                e.airLiftDp = e.aerial ? 78f : 0f;
                e.name = "👑 " + bDef.name();
                bossTimeLeftSec = IdleDefenseEngine.BOSS_TIME_LIMIT_SEC;
            } else if (e.midBoss) {
                var miniboss = StageMonsterCatalog.midBoss(worldIdx);
                e.kind = 0; e.aerial = miniboss.aerial();
                e.airLiftDp = e.aerial ? 74f : 0f;
                e.name = "중간보스 · " + miniboss.name();
                e.damageMultiplier = 1.65f; e.speedMultiplier = .82f;
            } else {
                var mob = StageMonsterCatalog.choose(worldIdx, wave, rng.nextInt(3));
                e.kind = mob.variant(); e.aerial = mob.aerial();
                e.airLiftDp = e.aerial ? 82f + rng.nextFloat() * 14f : 0f;
                e.name = mob.name(); e.damageMultiplier = mob.damageMultiplier(); e.speedMultiplier = mob.speedMultiplier();
            }
            int hp = IdleDefenseEngine.monsterMaxHp(worldIdx, wave, loop, boss);
            float hpMultiplier = e.midBoss ? 3f : (boss ? 1f : StageMonsterCatalog.mobs(worldIdx).get(e.kind).hpMultiplier());
            if (!boss && !e.midBoss) {
                e.customMonster = WorkshopData.choose(worldIdx, rng);
                if (e.customMonster != null) {
                    var custom = e.customMonster;
                    String[] source = custom.optString("template").split("_");
                    var template = StageMonsterCatalog.mobs(Integer.parseInt(source[1])).get(Integer.parseInt(source[2]));
                    e.aerial = template.aerial(); e.airLiftDp = e.aerial ? 82f : 0f;
                    e.name = custom.optString("name");
                    hpMultiplier = template.hpMultiplier() * (float)custom.optDouble("hp",1);
                    e.damageMultiplier = template.damageMultiplier() * (float)custom.optDouble("damage",1);
                    e.speedMultiplier = template.speedMultiplier() * (float)custom.optDouble("speed",1);
                }
            }
            hp = (int) Math.min(Integer.MAX_VALUE / 4, Math.round(hp * (double) hpMultiplier));
            e.maxHp = hp;
            e.hp = hp;
            e.worldX = scrollWorldPx + dp(205f + rng.nextFloat() * 50f);
            e.hitFlash = 0f;
            e.knockbackPx = 0f;
            e.animPhase = rng.nextFloat() * 3f;
            return;
        }
    }

    /** 엄격한 지상/공중 타겟팅 규칙(공중 적=공중 동물만, 지상 적=거지 키우기·지상 동물만) 안에서 가장 가까운 적 탐색. */
    private DefenseEnemy findNearestEnemyFor(AnimalCatalog.Species sp, float originWorldX, float maxRangePx) {
        DefenseEnemy best = null;
        float bestDist = Float.MAX_VALUE;
        for (DefenseEnemy e : defEnemies) {
            if (!e.active) continue;
            if (!IdleDefenseEngine.canAttackTarget(sp, e.aerial)) continue;
            float dist = Math.abs(e.worldX - originWorldX);
            if (dist <= maxRangePx && dist < bestDist) {
                bestDist = dist;
                best = e;
            }
        }
        return best;
    }

    private void startCatAttackMotion(float targetWorldX, boolean finisher) {
        if (!CombatMotionTiming.canStart(catLunge)) return;
        catLunge = 1.0f;
        catVisualComboStep = finisher ? 3 : (catVisualComboStep + 1) % 4;
        catTargetWorldX = targetWorldX;
        if (lastCatScreenX > 0f) {
            PixelVfxEngine.SlashStyle style = switch (catVisualComboStep) {
                case 1 -> PixelVfxEngine.SlashStyle.UPPERCUT;
                case 2 -> PixelVfxEngine.SlashStyle.SLAM;
                case 3 -> PixelVfxEngine.SlashStyle.WHIRLWIND;
                default -> PixelVfxEngine.SlashStyle.SWIPE;
            };
            EpicRpgEngine.WeaponDef wpn = EpicRpgEngine.equippedWeapon(getContext());
            int wEnh = EpicRpgEngine.equippedEnhanceLevel(getContext());
            EpicRpgEngine.AuraTier aura = EpicRpgEngine.auraTierForLevel(wEnh);
            int trailCol = (wEnh >= 5 && aura.color != 0) ? aura.color : wpn.slashColor();
            float slashRad = dp(catVisualComboStep == 3 ? 34f : 26f) * aura.slashScale;
            pixelVfx.spawnSlash(lastCatScreenX + dp(26), lastCatScreenY - dp(22),
                    slashRad, style, trailCol, catVisualComboStep >= 2);
            pixelVfx.spawnDustPuff(lastCatScreenX, lastCatScreenY, 5, dp(2.4f));
            // ① 합체 필살기 게이지 충전 -> 100% 도달 시 컷인 궁극기 자동 발동!
            tagBurstCharge += 14;
            if (tagBurstCharge >= 100 && combatSnap != null && !combatSnap.squad().isEmpty()) {
                tagBurstCharge = 0;
                AnimalCatalog.Species pSp = combatSnap.squad().get(0).species();
                tagBurstPartner = pSp;
                tagBurstTitle = "합체 필살기!! 거지 키우기 × " + pSp.name() + "!!";
                tagBurstCutinTimer = 0.95f;
                pixelVfx.spawnParryCounter(lastCatScreenX + dp(46), lastCatScreenY - dp(28), dp(2.8f));
                pixelVfx.spawnLightning(lastCatScreenX + dp(75), lastCatScreenY - dp(120),
                        lastCatScreenX + dp(75), lastCatScreenY - dp(14), 0xfff8e26b);
                int wIdx = AnimalCatalog.worldIndexOf(world != null ? world.id() : "");
                int burstDmg = Math.max(12, Math.round(combatSnap.totalDps() * 3.2f));
                for (DefenseEnemy de : defEnemies) {
                    if (de.active) applyDamageToEnemyDirect(de, burstDmg, true, dp(18f), wIdx);
                }
            }
        }
    }

    /** 동행 동물(최대 2마리) 기본 대형 X 위치 (절대 겹치지 않는 여유 간격!). */
    private float squadBaseWorldX(IdleDefenseEngine.SquadMember m, int slotIdx) {
        if (m.species().isFlyer()) {
            return scrollWorldPx + dp(slotIdx == 0 ? 16f : -34f);
        }
        return scrollWorldPx + dp(slotIdx == 0 ? 46f : -50f);
    }

    /** 공격 중 실제 적 위치까지 물리적으로 돌진/급강하/도약하는 보간 좌표 계산! */
    private float squadAnimatedWorldX(IdleDefenseEngine.SquadMember m, int slotIdx) {
        float baseX = squadBaseWorldX(m, slotIdx);
        int idx = Math.max(0, Math.min(1, slotIdx));
        float l = squadLunge[idx];
        if (l <= 0.01f) return baseX;
        float arc = (float) Math.sin(l * Math.PI);
        float targetX = squadTargetWorldX[idx];
        float delta = targetX > 0f ? Math.max(-dp(30f), Math.min(dp(86f), targetX - baseX - dp(16f))) : dp(26f);
        int style = strikeStyleFor(m.species());
        if (style == PhysicalStrikeFx.ACORN_TOSS || style == PhysicalStrikeFx.TONGUE_WHIP) {
            return baseX + arc * dp(8f); // 제자리에서 혀 뻗기 / 도토리 던지기!
        }
        return baseX + arc * delta;
    }

    private void spawnStrikeFx(int style, float startX, float startLift, float targetX, float targetLift,
                               int color, int accentColor, float life) {
        for (PhysicalStrikeFx fx : strikeFxPool) {
            if (!fx.active) {
                fx.active = true;
                fx.style = style;
                fx.startWorldX = startX;
                fx.startLiftY = startLift;
                fx.targetWorldX = targetX;
                fx.targetLiftY = targetLift;
                fx.age = 0f;
                fx.life = VisualGameData.effectDuration(life);
                fx.color = VisualGameData.effectColor(color);
                fx.accentColor = accentColor;
                return;
            }
        }
    }

    private void spawnDamagePop(float worldX, float liftY, String text, int color, boolean crit) {
        for (DamagePop pop : defDmgPops) {
            if (!pop.active) {
                pop.active = true;
                pop.worldX = worldX + (rng.nextFloat() - 0.5f) * dp(16f);
                pop.liftY = liftY;
                pop.age = 0f;
                pop.life = crit ? 0.85f : 0.65f;
                pop.text = text;
                pop.color = color;
                pop.crit = crit;
                return;
            }
        }
    }

    private void applyDamageToEnemy(DefenseEnemy e, int dmg, boolean crit, float knockbackPx, int worldIdx) {
        if (e == null || !e.active) return;
        boolean aerial = e.aerial;
        String hitWorld = world == null ? "" : world.id();
        applyDamageToEnemyDirect(e, dmg, crit, knockbackPx, worldIdx);
        if (relicCooldown > 0f || relicRun != null || world == null || !world.id().equals(hitWorld)) return;
        RelicCircuitEngine.ResonanceSummary res = RelicCircuitState.evaluate(getContext());
        RelicCircuitEngine.Run run = new RelicCircuitEngine.Run(
                relicSlots, crit, RelicCircuitState.allLevels(getContext()), res.powerMult());
        RelicCircuitEngine.Proc first = run.next(false);
        if (first == null) return;
        relicRun = run;
        relicNext = first;
        relicTarget = e;
        relicAerial = aerial;
        // Scale from the original attack stat; critical multipliers cannot amplify themselves.
        relicBaseDamage = Math.max(1, Math.round(combatSnap.catAttack()));
        relicCooldown = res.cooldownSec();
        relicProcWait = 0.16f;
        relicChainText = res.linkedSteps() >= 3 ? "🔥 3단 풀공명 점화!" : "⚡ 유물 회로 점화!";
        relicChainTimer = 1.8f;
    }

    static int recoveryHp(int maxHp, float remainingSeconds) {
        float progress = Math.max(0f, Math.min(1f, 1f - remainingSeconds / recoverySeconds()));
        return Math.round(Math.max(1, maxHp) * 0.5f * progress);
    }

    private void clearRelicEffects() {
        relicRun = null; relicNext = null; relicTarget = null;
        relicShadeTimer = 0f; relicShadeDamage = 0; relicChainTimer = 0f;
    }

    private DefenseEnemy relicEnemy(DefenseEnemy preferred, boolean aerial) {
        if (preferred != null && preferred.active && preferred.aerial == aerial) return preferred;
        DefenseEnemy nearest = null;
        float distance = dp(230f);
        for (DefenseEnemy enemy : defEnemies) {
            if (!enemy.active || enemy.aerial != aerial) continue;
            float d = Math.abs(enemy.worldX - scrollWorldPx);
            if (d < distance) { nearest = enemy; distance = d; }
        }
        return nearest;
    }

    private void stepRelicCircuit(float dt) {
        relicCooldown = Math.max(0f, relicCooldown - dt);
        relicChainTimer = Math.max(0f, relicChainTimer - dt);
        if (catKoTimer > 0f) { clearRelicEffects(); return; }
        if (relicShadeTimer > 0f) {
            relicShadeTimer = Math.max(0f, relicShadeTimer - dt);
            if (relicShadeTimer > 0f && relicShadeDamage > 0) {
                DefenseEnemy target = relicEnemy(null, relicShadeAerial);
                if (target != null) {
                    int damage = relicShadeDamage; relicShadeDamage = 0;
                    spawnStrikeFx(PhysicalStrikeFx.CLAW_SWIPE, scrollWorldPx + dp(25), dp(30),
                            target.worldX, dp(target.airLiftDp + 18), 0xffc9a1ff, 0xfff7edff, 0.45f);
                    applyDamageToEnemyDirect(target, damage, false, dp(8), AnimalCatalog.worldIndexOf(world.id()));
                }
            }
        }
        if (relicRun == null || relicNext == null) return;
        relicProcWait -= dt;
        if (relicProcWait > 0f) return;
        RelicCircuitEngine.Run run = relicRun;
        RelicCircuitEngine.Proc proc = relicNext;
        boolean killed = false;
        if (proc.event() == RelicCircuitEngine.Event.HEAL) {
            int before = catCurrentHp;
            catCurrentHp = Math.min(combatSnap.maxHp(), catCurrentHp + Math.max(1, Math.round(combatSnap.maxHp() * proc.power())));
            spawnDamagePop(scrollWorldPx, dp(46), "+" + (catCurrentHp - before) + " HP", proc.color(), true);
        } else if (proc.event() == RelicCircuitEngine.Event.SHADE) {
            relicShadeTimer = 3f;
            relicShadeDamage = Math.max(1, Math.round(relicBaseDamage * proc.power()));
            relicShadeAerial = relicAerial;
        } else {
            DefenseEnemy target = relicEnemy(relicTarget, relicAerial);
            if (target == null) { relicRun = null; relicNext = null; return; }
            relicTarget = target;
            int style = switch (proc.event()) {
                case ACORN -> PhysicalStrikeFx.ACORN_TOSS;
                case LIGHTNING, STAR -> PhysicalStrikeFx.RELIC_LIGHTNING;
                default -> PhysicalStrikeFx.RAM_STOMP;
            };
            spawnStrikeFx(style, scrollWorldPx + dp(10), dp(30), target.worldX,
                    dp(target.airLiftDp + 18), proc.color(), 0xffffe4a0, 0.48f);
            int damage = Math.max(1, Math.round(relicBaseDamage * proc.power()));
            float kb = proc.event() == RelicCircuitEngine.Event.FROST ? dp(18) : dp(6);
            applyDamageToEnemyDirect(target, damage, proc.event() == RelicCircuitEngine.Event.STAR, kb,
                    AnimalCatalog.worldIndexOf(world.id()));
            killed = !target.active;
        }
        if (relicRun != run) return; // A stage transition can cancel the old circuit.
        relicChainText = proc.label(); relicChainTimer = 1.5f;
        spawnDamagePop(scrollWorldPx, dp(62), proc.label(), proc.color(), true);
        relicNext = run.next(killed);
        if (relicNext == null) relicRun = null;
        relicProcWait = 0.24f;
    }

    private void applyDamageToEnemyDirect(DefenseEnemy e, int dmg, boolean crit, float knockbackPx, int worldIdx) {
        if (e == null || !e.active) return;
        e.hp -= dmg;
        e.hitFlash = 1.0f;
        e.knockbackPx = Math.min(dp(34f), e.knockbackPx + (e.boss || e.midBoss ? knockbackPx * 0.4f : knockbackPx));
        if (lastCatScreenX > 0f) {
            float fxX = lastCatScreenX + Math.max(dp(18f), Math.min(dp(140f), e.worldX - scrollWorldPx));
            float fxY = lastCatScreenY - dp(e.aerial ? 58f : (e.boss ? 36f : 22f));
            if (crit) {
                pixelVfx.spawnCritImpact(fxX, fxY, dp(2.4f));
            } else {
                pixelVfx.spawnHitSparks(fxX, fxY, 7, dp(2.2f), false);
            }
            if (e.hp <= 0) {
                pixelVfx.spawnShockwave(fxX, fxY, dp(6f), dp(e.boss ? 58f : 30f),
                        e.boss ? 0xfff8d85c : 0xffff8899, e.boss ? 0.38f : 0.24f);
                pixelVfx.spawnHitSparks(fxX, fxY, e.boss ? 22 : 10, dp(2.5f), e.boss);
                if (e.boss) pixelVfx.triggerJuice(0.06f, 0.28f, dp(4f), 0xfffff2a6, 0.35f);
            }
        }
        spawnDamagePop(e.worldX, dp(e.boss ? 46f : 32f),
                crit ? ("⚡-" + dmg) : ("-" + dmg),
                crit ? 0xfff8d55c : 0xfffffdf7, crit);
        if (e.hp <= 0) {
            e.active = false;
            boolean wasBoss = e.boss;
            for (int k = 0; k < (wasBoss ? 8 : 5); k++) {
                spawnColoredPuff(e.worldX + dp(-10 + k * 4), dp(14),
                        dp(-26 + k * 9), dp(26 + (k % 3) * 10), 0.55f, 2,
                        k % 2 == 0 ? 0xfff8d55c : 0xffff8899);
            }
            String skin = combatSnap != null ? combatSnap.activeEvoSkinId() : "cheese";
            int rawCoins = IdleDefenseEngine.monsterKillCoins(worldIdx, defWave, wasBoss, skin);
            if (e.midBoss) rawCoins *= 4;
            int coins = Math.max(1, Math.round(rawCoins * (combatSnap != null ? combatSnap.coinBonusMult() : 1.0f)));
            int xp = IdleDefenseEngine.monsterKillXp(worldIdx, defWave, wasBoss);
            if (e.midBoss) xp *= 4;
            String eventId = "def_kill:" + System.currentTimeMillis() + ":" + (++battleKillSeq);
            SsmGameEngine.GrantResult res = SsmGameEngine.grantReward(
                    getContext(), eventId, "defense_wave", xp, coins, java.time.LocalDate.now().toString());
            spawnDamagePop(e.worldX, dp(20f), "+" + coins + "●", 0xffb8f24d, wasBoss);
            if (wasBoss) {
                AdventureDex.playSfx(getContext(), "treasure");
                DopamineEngine.addEggProgress(getContext(), 12, null);
                DopamineEngine.addMegaFeverCharge(getContext(), 18);
                WorldAdventureEngine.dealBossDamage(getContext(), 14, java.time.LocalDate.now());
            }
            if (e.midBoss && IdleDefenseEngine.unlockLegendaryHealer(getContext(), e.bossWorldIdx)) {
                refreshCombatState();
                if (listener != null) listener.onCatSpeech("월광 기린 루미아가 합류했다냥! 도감에서 동행시키면 HP를 회복해 준다냥!");
            }
            defWaveKills++;
            // 처치 시 체력 소량 회복 (+8% Max HP)
            if (combatSnap != null) {
                catCurrentHp = Math.min(combatSnap.maxHp(), catCurrentHp + Math.max(4, Math.round(combatSnap.maxHp() * 0.08f)));
            }
            boolean waveCleared = false;
            if (defWaveKills >= defWaveTarget) {
                waveCleared = true;
                defWave = IdleDefenseEngine.recordWaveClear(getContext(), world.id(), wasBoss);
                defWaveKills = 0;
                defWaveTarget = StageMonsterCatalog.waveTarget(defWave);
                defSpawnTimer = 1.0f;
                warnedAerialThisWave = false;
            }
            boolean leveledUp = res.granted() && res.newLevel() > res.previousLevel();
            if (leveledUp) {
                profile = SsmGameEngine.loadProfile(getContext());
                refreshCombatState();
            }
            if (listener != null) {
                listener.onBattleReward(xp, coins, waveCleared, leveledUp);
                // 👑 스테이지 보스 격파 → 다음 스테이지 즉시 해금 및 자동 이동!
                if (wasBoss) {
                    SsmGameEngine.WorldDef nextW = (worldIdx + 1 < SsmGameEngine.WORLDS.size())
                            ? SsmGameEngine.WORLDS.get(worldIdx + 1) : null;
                    if (nextW != null) {
                        SsmGameEngine.selectWorld(getContext(), nextW.id());
                    }
                    listener.onStageBossCleared(worldIdx, nextW);
                }
            }
        }
    }

    /** 6대 가계부 정체성 모험 이벤트(돼지저금통·영수증 바람·유혹 상인·소비 이정표·영수증 낙하산·금화 비) 물리 업데이트. */
    private void stepLedgerAdventureEvents(float dt, float catSpeedPx, float cycleW, long nowMs) {
        int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
        int viewH = getHeight() > 0 ? getHeight() : Math.round(dp(520));
        TimeAtmosphere atmo = computeAtmosphere(world, LocalTime.now());
        boolean isNight = atmo.isNightMoon || atmo.starAlpha >= 0.35f;

        // ② 황금 돼지저금통 동행 & 영수증 바람
        LedgerAdventureLogic.SpendAuraMode aura = LedgerAdventureLogic.resolveSpendAura(
                terrain != null ? terrain.metrics() : null);
        if (aura == LedgerAdventureLogic.SpendAuraMode.PIGGY_BUDDY) {
            if (catSpeedPx > dp(1)) {
                piggyAnimPhase += dt * 6.2f;
            }
            if (AdventureDex.recordDiscovery(getContext(), "wonder_PIGGY_BUDDY") && listener != null) {
                listener.onRewardUpdated();
            }
            piggyCoinTimerSec -= dt;
            if (piggyCoinTimerSec <= 0f) {
                piggyCoinTimerSec = 32f + rng.nextFloat() * 14f;
                piggyCoinPopTimer = 1.6f;
                if (AdventureDex.claimPiggyBonusCoin(getContext()) && listener != null) {
                    listener.onRewardUpdated();
                }
                AdventureDex.playSfx(getContext(), "treasure");
            }
            if (piggyCoinPopTimer > 0f) piggyCoinPopTimer = Math.max(0f, piggyCoinPopTimer - dt);
            if (piggyHopTimer > 0f) piggyHopTimer = Math.max(0f, piggyHopTimer - dt);
        }

        // ② 베스트 파트너 동물 보폭 업데이트
        if (partnerSpecies != null && (catSpeedPx > dp(1) || partnerSpecies.isFlyer())) {
            partnerAnimPhase += dt * (partnerSpecies.isFlyer() ? 7.5f : 5.6f);
        }

        // ① 월드 10단계 고유 기믹 스폰 및 자동 발동 (W4 점프버섯, W9 구름발판 등)
        String curWorldId = world != null ? world.id() : "cheese_village";
        if (!activeGimmick.active) {
            nextGimmickSec -= dt;
            if (nextGimmickSec <= 0f) {
                boolean hasGroundGimmick = "cheese_village".equals(curWorldId)
                        || "green_forest".equals(curWorldId)
                        || "mushroom_valley".equals(curWorldId)
                        || "autumn_mountain".equals(curWorldId)
                        || "cloud_summit".equals(curWorldId);
                if (hasGroundGimmick) {
                    float gx = findLowHillSpawnX(scrollWorldPx + viewW * 0.80f + dp(30), cycleW, false);
                    if (gx > 0f && !isNearObstacle(gx, dp(55)) && !isNearBridge(gx, dp(65))) {
                        activeGimmick.active = true;
                        activeGimmick.triggered = false;
                        activeGimmick.worldId = curWorldId;
                        activeGimmick.worldX = gx;
                        nextGimmickSec = 18f + rng.nextFloat() * 11f;
                    } else {
                        nextGimmickSec = 2.0f;
                    }
                } else {
                    nextGimmickSec = 12f;
                }
            }
        } else {
            float relG = activeGimmick.worldX - scrollWorldPx;
            if (!activeGimmick.triggered && Math.abs(relG) < dp(20) && catAirOffsetY <= dp(3)) {
                if ("mushroom_valley".equals(activeGimmick.worldId) || "cloud_summit".equals(activeGimmick.worldId)) {
                    // W4 버섯 계곡 대형 버섯 / W9 구름 발판 -> 2배 슈퍼 점프!
                    activeGimmick.triggered = true;
                    catAirVy = dp(305f);
                    catJumpSpeedPx = dp(95f);
                    catAirOffsetY = dp(3f);
                    activeCatEmote = PixelCatSprites.EmoteKind.STAR;
                    greetUntilMs = nowMs + 1800L;
                    AdventureDex.playSfx(getContext(), "jump");
                    for (int k = 0; k < 5; k++) {
                        spawnColoredPuff(activeGimmick.worldX + dp(-10 + k * 5), dp(10),
                                dp(-18 + k * 9), dp(30), 0.55f, 2,
                                "cloud_summit".equals(activeGimmick.worldId) ? 0xffe4f7ff : 0xffff7a88);
                    }
                    if (listener != null) {
                        listener.onCatSpeech("cloud_summit".equals(activeGimmick.worldId)
                                ? "구름 발판 밟고 하늘 끝까지 슈퍼 점프다냥!"
                                : "통통 점프 버섯! 2배 높이로 날아올랐다냥!");
                    }
                } else if ("autumn_mountain".equals(activeGimmick.worldId)) {
                    triggerWorldGimmickTap(nowMs);
                }
            }
            if (relG < -(viewW * 0.55f + dp(80))) {
                activeGimmick.active = false;
            }
        }

        // ⑤ 보물지도 유리병 조각 스폰 & 30초 황금 보물섬 피버 타임!
        if (!activeMapPiece.active && treasureFeverSec <= 0f) {
            nextMapPieceSec -= dt;
            if (nextMapPieceSec <= 0f) {
                float mx = findLowHillSpawnX(scrollWorldPx + viewW * 0.82f + dp(35), cycleW, false);
                if (mx > 0f && !isNearObstacle(mx, dp(45))) {
                    activeMapPiece.active = true;
                    activeMapPiece.worldX = mx;
                    float rateBoost = (partnerSpecies != null && partnerSpecies.worldIndex() >= 8) ? 0.75f : 1.0f;
                    nextMapPieceSec = (28f + rng.nextFloat() * 18f) * rateBoost;
                } else {
                    nextMapPieceSec = 2.5f;
                }
            }
        } else if (activeMapPiece.active) {
            float relM = activeMapPiece.worldX - scrollWorldPx;
            if (Math.abs(relM) < dp(24)) {
                collectActiveMapPiece(nowMs, viewW);
            } else if (relM < -(viewW * 0.55f + dp(70))) {
                activeMapPiece.active = false;
            }
        }

        if (treasureFeverSec > 0f) {
            treasureFeverSec = Math.max(0f, treasureFeverSec - dt);
            feverCoinSpawnSec -= dt;
            if (feverCoinSpawnSec <= 0f) {
                feverCoinSpawnSec = 0.45f;
                for (CoinDrop cd : coinRain) {
                    if (!cd.active) {
                        cd.active = true;
                        cd.screenX = dp(24) + rng.nextFloat() * Math.max(dp(100), viewW - dp(48));
                        cd.screenY = -dp(14);
                        cd.vy = dp(115 + rng.nextFloat() * 55f);
                        break;
                    }
                }
            }
        }

        // ③ 충동구매 유혹 상인 (야식 너구리 / 세일 여우) 스폰 및 이동 정리
        if (!activeMerchant.active) {
            nextMerchantSec -= dt;
            if (nextMerchantSec <= 0f) {
                float spawnX = findLowHillSpawnX(scrollWorldPx + viewW * 0.80f + dp(35), cycleW, false);
                if (spawnX > 0f && !isNearObstacle(spawnX, dp(55)) && !isNearBridge(spawnX, dp(65))) {
                    LedgerAdventureLogic.TemptationOffer offer =
                            LedgerAdventureLogic.pickTemptationOffer(isNight, topCategory, rng);
                    activeMerchant.active = true;
                    activeMerchant.rejected = false;
                    activeMerchant.variant = offer.merchantVariant();
                    activeMerchant.worldX = spawnX;
                    activeMerchant.headline = offer.headline();
                    activeMerchant.rejectReply = offer.rejectReply();
                    nextMerchantSec = 28f + rng.nextFloat() * 22f;
                } else {
                    nextMerchantSec = 2.5f;
                }
            }
        } else {
            if (activeMerchant.worldX - scrollWorldPx < -(viewW * 0.55f + dp(80))) {
                activeMerchant.active = false;
            }
        }

        // ④ 길 위 '내 소비 이정표' 스폰 및 1인칭 코멘트 트리거
        if (!activeSignpost.active) {
            nextSignpostSec -= dt;
            if (nextSignpostSec <= 0f && !recentTransactions.isEmpty()) {
                float spawnX = findLowHillSpawnX(scrollWorldPx + viewW * 0.78f + dp(25), cycleW, false);
                if (spawnX > 0f && !isNearObstacle(spawnX, dp(50))
                        && (!activeMerchant.active || Math.abs(spawnX - activeMerchant.worldX) > dp(105))) {
                    int idx = Math.abs(signpostTxCursor++) % Math.min(recentTransactions.size(), 15);
                    activeSignpost.active = true;
                    activeSignpost.commented = false;
                    activeSignpost.worldX = spawnX;
                    activeSignpost.tx = recentTransactions.get(idx);
                    nextSignpostSec = 15f + rng.nextFloat() * 10f;
                } else {
                    nextSignpostSec = 2.0f;
                }
            }
        } else {
            float rel = activeSignpost.worldX - scrollWorldPx;
            if (!activeSignpost.commented && Math.abs(rel) < dp(24)) {
                activeSignpost.commented = true;
                activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                greetUntilMs = nowMs + 1800L;
                if (listener != null) {
                    listener.onCatSpeech(LedgerAdventureLogic.commentForTransaction(activeSignpost.tx, hideAmounts));
                }
            }
            if (rel < -(viewW * 0.55f + dp(80))) {
                activeSignpost.active = false;
            }
        }

        // ⑥ 실시간 영수증 낙하산 & 입금/환불 황금 동전 비
        if (activeReceiptDrop.active) {
            activeReceiptDrop.progress += dt * 0.42f;
            if (activeReceiptDrop.progress >= 1.0f) {
                activeReceiptDrop.active = false;
                activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                greetUntilMs = nowMs + 2200L;
                AdventureDex.playSfx(getContext(), "pet");
                if (listener != null && !activeReceiptDrop.speech.isEmpty()) {
                    listener.onCatSpeech(activeReceiptDrop.speech);
                }
                for (int k = 0; k < 4; k++) {
                    spawnColoredPuff(scrollWorldPx + dp(-10 + k * 7), dp(26),
                            dp(-18 + k * 12), dp(22), 0.55f, 2, 0xfffdf7);
                }
            }
        }
        for (CoinDrop cd : coinRain) {
            if (!cd.active) continue;
            cd.screenY += cd.vy * dt;
            if (cd.screenY > viewH + dp(20)) {
                cd.active = false;
            }
        }
    }

    private void triggerWorldGimmickTap(long nowMs) {
        if (!activeGimmick.active || activeGimmick.triggered) return;
        activeGimmick.triggered = true;
        activeCatEmote = PixelCatSprites.EmoteKind.STAR;
        greetUntilMs = nowMs + 2200L;
        AdventureDex.playSfx(getContext(), "treasure");
        AdventureDex.claimTrailTreasureCoin(getContext());
        boolean defeatedNow = WorldAdventureEngine.dealBossDamage(getContext(), 8, java.time.LocalDate.now());
        for (int k = 0; k < 6; k++) {
            spawnColoredPuff(activeGimmick.worldX + dp(-12 + k * 5), dp(14),
                    dp(-22 + k * 9), dp(26 + (k % 3) * 8), 0.65f, 2,
                    "autumn_mountain".equals(activeGimmick.worldId) ? 0xffe87a38 : 0xffe066);
        }
        if (listener != null) {
            if (defeatedNow) {
                listener.onCatSpeech("이번 주 소비 보스 토벌 완료! 모험 탭에서 +50● 받자냥!");
            } else if ("cheese_village".equals(activeGimmick.worldId)) {
                listener.onCatSpeech("마을 우체통에서 절약 응원 편지와 코인을 받았다냥!");
            } else if ("green_forest".equals(activeGimmick.worldId)) {
                listener.onCatSpeech("도토리 나무를 흔들어 숨은 코인을 찾았다냥!");
            } else if ("autumn_mountain".equals(activeGimmick.worldId)) {
                listener.onCatSpeech("바스락 낙엽 더미 속에서 반짝 코인을 발견했다냥!");
            }
            listener.onRewardUpdated();
        }
    }

    private void collectActiveMapPiece(long nowMs, int viewW) {
        activeMapPiece.active = false;
        boolean feverNow = WorldAdventureEngine.collectMapPiece(getContext());
        boolean defeatedNow = WorldAdventureEngine.dealBossDamage(getContext(), feverNow ? 25 : 8, java.time.LocalDate.now());
        activeCatEmote = PixelCatSprites.EmoteKind.STAR;
        greetUntilMs = nowMs + 2600L;
        AdventureDex.playSfx(getContext(), "treasure");
        if (feverNow) {
            treasureFeverSec = 30f;
            feverCoinSpawnSec = 0.1f;
            for (int i = 0; i < Math.min(8, coinRain.length); i++) {
                CoinDrop cd = coinRain[i];
                cd.active = true;
                cd.screenX = dp(24) + rng.nextFloat() * Math.max(dp(100), viewW - dp(48));
                cd.screenY = -dp(12 + rng.nextFloat() * 90f);
                cd.vy = dp(115 + rng.nextFloat() * 55f);
            }
        }
        if (listener != null) {
            if (defeatedNow) {
                listener.onCatSpeech("보물섬 공격으로 주간 보스 토벌! 모험 탭에서 +50● 받자냥!");
            } else if (feverNow) {
                listener.onCatSpeech("보물지도 3/3 완성! 30초 황금 보물섬 피버다냥!");
            } else {
                int cur = WorldAdventureEngine.mapPieces(getContext());
                listener.onCatSpeech("보물지도 조각 발견! (" + cur + "/3)");
            }
            listener.onRewardUpdated();
        }
    }

    private void stepObstaclesAndCatJump(float dt, float catSpeedPx, float cycleW, long nowMs) {
        int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
        if (nextObstacleWorldX < 0f) {
            nextObstacleWorldX = scrollWorldPx + dp(AdventurePhysics.nextObstacleGapDp(true, rng));
        }

        // 화면 오른쪽 밖에서 자연스럽게 새 장애물(옴폭한 구덩이 · 높은 바위 · 나무상자) 스폰
        float spawnHorizonX = scrollWorldPx + viewW * 0.82f + dp(40);
        if (spawnHorizonX >= nextObstacleWorldX && activeObstacles.size() < 4) {
            float spawnX = Math.max(nextObstacleWorldX, spawnHorizonX);
            if (isHighHillAt(spawnX, cycleW, false)) {
                nextObstacleWorldX = spawnX + dp(38f);
            } else if (!isNearObstacle(spawnX, dp(190)) && !isNearBridge(spawnX, dp(95))) {
                AdventurePhysics.TrailObstacleKind kind = AdventurePhysics.pickObstacleKind(lastObstacleKind, rng);
                lastObstacleKind = kind;
                TrailObstacle obs = new TrailObstacle();
                obs.kind = kind;
                obs.worldX = spawnX;
                if (kind == AdventurePhysics.TrailObstacleKind.PIT) {
                    obs.widthDp = 48f + rng.nextFloat() * 14f;
                    obs.heightDp = 0f;
                    obs.hasPuddle = true;
                    obs.spendKind = null;
                } else if (kind == AdventurePhysics.TrailObstacleKind.BOULDER) {
                    obs.widthDp = 36f;
                    obs.heightDp = 40f;
                    obs.spendKind = rng.nextFloat() < 0.55f
                            ? LedgerAdventureLogic.pickSpendEncounterKind(recentTransactions, rng) : null;
                } else {
                    obs.widthDp = 34f;
                    obs.heightDp = 35f;
                    obs.spendKind = rng.nextFloat() < 0.55f
                            ? LedgerAdventureLogic.pickSpendEncounterKind(recentTransactions, rng) : null;
                }
                activeObstacles.add(obs);
                float extraPitCooldown = (kind == AdventurePhysics.TrailObstacleKind.PIT) ? dp(260f) : 0f;
                nextObstacleWorldX = spawnX + dp(AdventurePhysics.nextObstacleGapDp(false, rng)) + extraPitCooldown;
            }
        }

        // 다가오는 구덩이·바위·나무상자를 감지하면 장애물 앞쪽 여유 지점에서 길게 포물선 도약!
        if (catAirOffsetY <= dp(1) && catAirVy <= 0f && nowMs >= petUntilMs && catSpeedPx > 0.1f) {
            for (int i = 0; i < activeObstacles.size(); i++) {
                TrailObstacle obs = activeObstacles.get(i);
                if (obs.jumped) continue;
                float triggerDist = dp(AdventurePhysics.jumpTriggerDistanceDp(obs.kind, obs.widthDp));
                float distAhead = obs.worldX - scrollWorldPx;
                if (distAhead > dp(8) && distAhead <= triggerDist) {
                    obs.jumped = true;
                    float speedDp = Math.max(20f, catSpeedPx / Math.max(0.5f, dp(1)));
                    float vyDp = AdventurePhysics.computeJumpTakeoffVelocityDp(obs.kind, obs.widthDp, obs.heightDp);
                    float jumpSpeedDp = AdventurePhysics.computeJumpHorizontalSpeedDp(obs.kind, obs.widthDp, vyDp, speedDp);
                    catAirVy = dp(vyDp);
                    catJumpSpeedPx = dp(jumpSpeedDp);
                    catAirOffsetY = dp(1.5f);
                    AdventureDex.playSfx(getContext(), "jump");
                    // 도약 발구름 먼지
                    spawnDustPuff(scrollWorldPx - dp(12), dp(1), -dp(36), dp(22), 0.38f, 2);
                    spawnDustPuff(scrollWorldPx - dp(5), dp(2), -dp(20), dp(28), 0.32f, 2);
                    break;
                }
            }
        }

        // 고양이 포물선 점프 중력 및 착지 쿠션
        if (catAirOffsetY > 0f || catAirVy > 0f) {
            catAirOffsetY += catAirVy * dt;
            catAirVy -= dp(AdventurePhysics.CAT_JUMP_GRAVITY_DP) * dt;
            if (catAirOffsetY <= 0f) {
                catAirOffsetY = 0f;
                catAirVy = 0f;
                catJumpSpeedPx = 0f;
                catLandSquash = 1.0f;
                spawnDustPuff(scrollWorldPx - dp(8), dp(1), -dp(24), dp(18), 0.34f, 2);
                spawnDustPuff(scrollWorldPx + dp(8), dp(1), dp(22), dp(16), 0.34f, 2);
            }
        } else if (catLandSquash > 0f) {
            catLandSquash = Math.max(0f, catLandSquash - dt * 7.5f);
        }

        // 화면 왼쪽으로 완전히 지나간 장애물 정리
        Iterator<TrailObstacle> obsIt = activeObstacles.iterator();
        while (obsIt.hasNext()) {
            TrailObstacle obs = obsIt.next();
            if (obs.worldX - scrollWorldPx < -(viewW * 0.65f + dp(90))) {
                obsIt.remove();
            }
        }

        // ④ 산행 점프 & 콤보 러시: 공중 황금 코인·별사탕 스폰 & 점프 캐치 판정!
        if (jumpComboTimerSec > 0f) {
            jumpComboTimerSec = Math.max(0f, jumpComboTimerSec - dt);
            if (jumpComboTimerSec <= 0f) jumpComboCount = 0;
        }
        if (comboPopTimerSec > 0f) {
            comboPopTimerSec = Math.max(0f, comboPopTimerSec - dt);
        }
        if (nextAirCoinWorldX < 0f) {
            nextAirCoinWorldX = scrollWorldPx + dp(130f);
        }
        float airHorizon = scrollWorldPx + viewW * 0.78f + dp(30);
        if (airHorizon >= nextAirCoinWorldX) {
            for (AirCoin ac : airCoins) {
                if (!ac.active) {
                    ac.active = true;
                    ac.worldX = Math.max(nextAirCoinWorldX, airHorizon);
                    ac.airHeightDp = 36f + rng.nextFloat() * 24f;
                    ac.variant = rng.nextInt(2);
                    nextAirCoinWorldX = ac.worldX + dp(115f + rng.nextFloat() * 85f);
                    break;
                }
            }
        }
        for (AirCoin ac : airCoins) {
            if (!ac.active) continue;
            float rel = ac.worldX - scrollWorldPx;
            if (Math.abs(rel) < dp(24) && catAirOffsetY > dp(12)
                    && Math.abs(catAirOffsetY - dp(ac.airHeightDp)) < dp(28)) {
                ac.active = false;
                jumpComboCount++;
                jumpComboTimerSec = 5.5f;
                int bonus = jumpComboCount >= 5 ? 2 : 1;
                int granted = AddictiveGameEngine.recordJumpRushHit(getContext(), jumpComboCount, bonus);
                comboPopText = jumpComboCount >= 5
                        ? ("x" + jumpComboCount + " FEVER!" + (granted > 0 ? " +" + granted + "●" : ""))
                        : (jumpComboCount >= 2
                        ? ("x" + jumpComboCount + " COMBO!" + (granted > 0 ? " +" + granted + "●" : ""))
                        : (granted > 0 ? "+" + granted + "● 별사탕!" : "나이스 점프!"));
                comboPopTimerSec = 1.35f;
                SsmHaptics.confirm(this);
                AdventureDex.playSfx(getContext(), "treasure");
                for (int k = 0; k < 5; k++) {
                    spawnColoredPuff(ac.worldX + dp(-8 + k * 4), dp(ac.airHeightDp),
                            dp(-22 + k * 11), dp(26 + (k % 2) * 12), 0.55f, 2, 0xfff8d55c);
                }
                if (granted > 0 && listener != null) {
                    listener.onRewardUpdated();
                }
            } else if (rel < -(viewW * 0.55f + dp(60))) {
                ac.active = false;
            }
        }
    }

    private void triggerManualJump() {
        if (catAirOffsetY > dp(3) || exploredDayIndex >= 0) return;
        catSleepUntilMs = 0L;
        catSleepingOnRestSpot = false;
        catAirVy = dp(248f);
        catJumpSpeedPx = dp(64f);
        catAirOffsetY = dp(2f);
        SsmHaptics.tick(this);
        AdventureDex.playSfx(getContext(), "jump");
        spawnDustPuff(scrollWorldPx - dp(10), dp(1), -dp(28), dp(20), 0.34f, 2);
        spawnDustPuff(scrollWorldPx + dp(6), dp(2), dp(20), dp(22), 0.30f, 2);
    }

    private TrailObstacle findPitAt(float worldX) {
        for (int i = 0; i < activeObstacles.size(); i++) {
            TrailObstacle obs = activeObstacles.get(i);
            if (obs.kind != AdventurePhysics.TrailObstacleKind.PIT) continue;
            float halfW = dp(obs.widthDp * 0.5f);
            if (worldX >= obs.worldX - halfW && worldX <= obs.worldX + halfW) {
                return obs;
            }
        }
        return null;
    }

    private boolean isNearObstacle(float worldX, float minMarginPx) {
        for (int i = 0; i < activeObstacles.size(); i++) {
            TrailObstacle obs = activeObstacles.get(i);
            if (Math.abs(obs.worldX - worldX) < dp(obs.widthDp * 0.5f) + minMarginPx) {
                return true;
            }
        }
        return false;
    }

    private boolean isNearBridge(float worldX, float minMarginPx) {
        for (int i = 0; i < activeLandmarks.size(); i++) {
            TrailLandmark lm = activeLandmarks.get(i);
            if (lm.kind != LandmarkKind.WOODEN_BRIDGE) continue;
            if (Math.abs(lm.worldX - worldX) < dp(lm.widthDp * 0.5f) + minMarginPx) {
                return true;
            }
        }
        return false;
    }

    private TrailLandmark findBridgeAt(float worldX) {
        for (int i = 0; i < activeLandmarks.size(); i++) {
            TrailLandmark lm = activeLandmarks.get(i);
            if (lm.kind != LandmarkKind.WOODEN_BRIDGE) continue;
            float halfW = dp(lm.widthDp * 0.5f);
            if (worldX >= lm.worldX - halfW && worldX <= lm.worldX + halfW) {
                return lm;
            }
        }
        return null;
    }

    private boolean isNearLandmark(float worldX, float minMarginPx) {
        for (int i = 0; i < activeLandmarks.size(); i++) {
            TrailLandmark lm = activeLandmarks.get(i);
            if (Math.abs(lm.worldX - worldX) < dp(lm.widthDp * 0.5f) + minMarginPx) {
                return true;
            }
        }
        return false;
    }

    private void stepUniquePuppy(float dt, float catSpeedPx, float cycleW, float spanY, long nowMs) {
        int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
        if (nextUniquePuppySec < 0f) {
            nextUniquePuppySec = AdventurePhysics.nextUniquePuppyDelaySec(rng);
        }
        if (!uniquePuppy.active) {
            nextUniquePuppySec -= dt;
            if (nextUniquePuppySec <= 0f) {
                uniquePuppy.active = true;
                uniquePuppy.departing = false;
                uniquePuppy.worldX = scrollWorldPx - dp(viewW * 0.42f + 40f);
                uniquePuppy.airOffsetY = 0f;
                uniquePuppy.vy = 0f;
                uniquePuppy.facingRight = true;
                uniquePuppy.remainingSec = AdventurePhysics.UNIQUE_PUPPY_DURATION_SEC; // 정확히 3분(180초)
                uniquePuppy.barkCooldownSec = 1.2f;
                uniquePuppy.animPhase = 0f;
                uniquePuppy.barkUntilMs = nowMs + 1800L;
                activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                greetUntilMs = nowMs + 2200L;
                AdventureDex.playSfx(getContext(), "bark");
                if (AdventureDex.recordDiscovery(getContext(), "ani_PUPPY") && listener != null) {
                    listener.onRewardUpdated();
                }
            }
            return;
        }

        uniquePuppy.animPhase += dt;
        if (!uniquePuppy.departing) {
            uniquePuppy.remainingSec -= dt;
            float followDist = (nowMs < catSleepUntilMs) ? dp(44) : dp(56) + (float) Math.sin(uniquePuppy.animPhase * 1.9f) * dp(12);
            float targetX = scrollWorldPx - followDist;
            float diff = targetX - uniquePuppy.worldX;
            uniquePuppy.vx = catSpeedPx + Math.max(-dp(42), Math.min(dp(86), diff * 3.1f));
            uniquePuppy.worldX += uniquePuppy.vx * dt;
            uniquePuppy.facingRight = true;

            // 주기적으로 "멍!" 짖으며 폴짝 뛰는 귀여운 모션
            uniquePuppy.barkCooldownSec -= dt;
            if (uniquePuppy.barkCooldownSec <= 0f && nowMs >= catSleepUntilMs) {
                uniquePuppy.barkCooldownSec = 4.2f + rng.nextFloat() * 3.8f;
                uniquePuppy.barkUntilMs = nowMs + 1600L;
                if (uniquePuppy.airOffsetY <= dp(1)) {
                    uniquePuppy.vy = dp(95f);
                }
            }

            if (uniquePuppy.remainingSec <= 0f) {
                uniquePuppy.departing = true;
                uniquePuppy.facingRight = false;
                uniquePuppy.barkUntilMs = nowMs + 1500L;
                activeCatEmote = PixelCatSprites.EmoteKind.HEART;
                greetUntilMs = nowMs + 1800L;
            }
        } else {
            uniquePuppy.facingRight = false;
            uniquePuppy.vx = -dp(54f);
            uniquePuppy.worldX += uniquePuppy.vx * dt;
            if (uniquePuppy.worldX - scrollWorldPx < -(viewW * 0.65f + dp(90))) {
                uniquePuppy.active = false;
                nextUniquePuppySec = AdventurePhysics.nextUniquePuppyDelaySec(rng);
                return;
            }
        }

        // 강아지도 장애물(물웅덩이·바위·상자)을 만나면 폴짝 뛰어넘음
        if (uniquePuppy.airOffsetY <= dp(1) && uniquePuppy.vy <= 0f) {
            for (int i = 0; i < activeObstacles.size(); i++) {
                TrailObstacle obs = activeObstacles.get(i);
                if (Math.abs(obs.worldX - uniquePuppy.worldX) < dp(obs.widthDp * 0.5f + 24f)) {
                    uniquePuppy.vy = dp(180f);
                    uniquePuppy.airOffsetY = dp(1f);
                    break;
                }
            }
        }
        if (uniquePuppy.airOffsetY > 0f || uniquePuppy.vy > 0f) {
            uniquePuppy.airOffsetY += uniquePuppy.vy * dt;
            uniquePuppy.vy -= dp(360) * dt;
            if (uniquePuppy.airOffsetY <= 0f) {
                uniquePuppy.airOffsetY = 0f;
                uniquePuppy.vy = 0f;
            }
        }

        List<TerrainEngine.DayPoint> points = terrain.points();
        float span = dp(12);
        float aBack = -sampleWorldHeight(points, uniquePuppy.worldX - span * 0.5f, cycleW) * spanY;
        float aFront = -sampleWorldHeight(points, uniquePuppy.worldX + span * 0.5f, cycleW) * spanY;
        float targetDeg = Math.max(-18f, Math.min(18f, AdventurePhysics.computeClampedTiltDeg(aBack, aFront, span)));
        uniquePuppy.slopeDeg += (targetDeg - uniquePuppy.slopeDeg) * Math.min(1f, dt * 10f);
    }

    private void stepAdventureWorldEvents(float dt, float cycleW, long nowMs) {
        int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
        int viewH = getHeight() > 0 ? getHeight() : Math.round(dp(520));
        LocalTime localNow = LocalTime.now();
        TimeAtmosphere atmo = computeAtmosphere(world, localNow);
        boolean isNight = atmo.isNightMoon || atmo.starAlpha >= 0.35f;
        boolean relaxedBudget = terrain != null && terrain.metrics().mood() == TerrainEngine.Mood.VERY_RELAXED;
        float joyRate = relaxedBudget ? 1.25f : 1.0f;

        if (balloonTapLift > 0f) balloonTapLift = Math.max(0f, balloonTapLift - dt * 1.4f);
        if (cloudBounceTimer > 0f) cloudBounceTimer = Math.max(0f, cloudBounceTimer - dt * 3.5f);

        // 1. 5가지 맵 환경 구역(초원·숲·시냇가·마을·고대유적) 자연 순환 + 부드러운 색감 모핑 + 시그니처 랜드마크
        if (zoneBlend < 1f) {
            zoneBlend = Math.min(1f, zoneBlend + dt * 0.42f);
        }
        if (zoneEndWorldX < 0f) {
            currentZone = AdventurePhysics.MapZone.values()[rng.nextInt(AdventurePhysics.MapZone.values().length)];
            prevZone = currentZone;
            zoneBlend = 1f;
            zoneEndWorldX = scrollWorldPx + dp(AdventurePhysics.nextZoneLengthDp(rng));
            zoneBannerLabel = zoneDisplayName(currentZone);
            zoneBannerUntilMs = nowMs + 3400L;
            AdventureDex.recordDiscovery(getContext(), "zone_" + currentZone.name());
            recordWorldBonusZoneAndWonders(isNight);
            if (!isNight) AdventureDex.recordDiscovery(getContext(), "wonder_CAT_CLOUD");
            spawnZoneSignatureLandmark(currentZone, scrollWorldPx + viewW * 0.62f, cycleW);
        } else if (scrollWorldPx >= zoneEndWorldX) {
            prevZone = currentZone;
            currentZone = AdventurePhysics.pickNextZone(currentZone, rng);
            zoneBlend = 0f;
            zoneEndWorldX = scrollWorldPx + dp(AdventurePhysics.nextZoneLengthDp(rng));
            zoneBannerLabel = zoneDisplayName(currentZone);
            zoneBannerUntilMs = nowMs + 3800L;
            boolean newlyFound = AdventureDex.recordDiscovery(getContext(), "zone_" + currentZone.name())
                    | recordWorldBonusZoneAndWonders(isNight);
            if (newlyFound && listener != null) {
                listener.onRewardUpdated();
            }
            spawnZoneSignatureLandmark(currentZone, scrollWorldPx + viewW * 0.72f, cycleW);
        }

        // 2. 구역별 랜드마크 스폰 (휴식 오브젝트 · 오두막 · 돌아치 · 시냇가 나무다리 · 가로등 · 모닥불)
        if (nextLandmarkWorldX < 0f) {
            nextLandmarkWorldX = scrollWorldPx + dp(140f + rng.nextFloat() * 80f);
        }
        float lmHorizonX = scrollWorldPx + viewW * 0.88f + dp(70);
        if (lmHorizonX >= nextLandmarkWorldX && activeLandmarks.size() < 4) {
            float candidateX = findLowHillSpawnX(Math.max(nextLandmarkWorldX, lmHorizonX), cycleW, true);
            if (candidateX < 0f) {
                nextLandmarkWorldX = Math.max(nextLandmarkWorldX, lmHorizonX) + dp(55f);
            } else if (!isNearObstacle(candidateX, dp(72)) && !isNearLandmark(candidateX, dp(145))) {
                TrailLandmark lm = new TrailLandmark();
                lm.worldX = candidateX;
                lm.kind = pickLandmarkForZone(currentZone);
                lm.variant = rng.nextInt(2);
                lm.widthDp = switch (lm.kind) {
                    case WOODEN_BRIDGE -> 84f;
                    case COTTAGE -> 62f;
                    case STONE_ARCH -> 56f;
                    case CAMPFIRE_SPOT -> 54f;
                    case REST_SPOT -> 48f;
                    case LANTERN -> 24f;
                };
                activeLandmarks.add(lm);
                nextLandmarkWorldX = candidateX + dp(195f + rng.nextFloat() * 145f);
            }
        }

        // 랜드마크 상호작용: 휴식 오브젝트 10초 수면, 다리 아래 물고기 점프, 밤 마을 풍등, 모닥불 휴식
        Iterator<TrailLandmark> lmIt = activeLandmarks.iterator();
        while (lmIt.hasNext()) {
            TrailLandmark lm = lmIt.next();
            float relX = lm.worldX - scrollWorldPx;
            if (lm.kind == LandmarkKind.COTTAGE && rng.nextFloat() < dt * 2.2f) {
                spawnColoredPuff(lm.worldX + dp(11), dp(42), dp(8 + rng.nextFloat() * 8), dp(22), 1.05f, 2, 0xe8ece8);
            }
            if (!lm.visited && Math.abs(relX) < dp(16) && catAirOffsetY <= dp(1) && nowMs >= petUntilMs) {
                lm.visited = true;
                if (lm.kind == LandmarkKind.REST_SPOT && nowMs >= catSleepUntilMs) {
                    // 휴식 오브젝트 도착 -> 정확히 10초간 웅크린 채 잠자는 애니메이션!
                    catSleepUntilMs = nowMs + AdventurePhysics.REST_SLEEP_DURATION_MS;
                    catSleepingOnRestSpot = true;
                    activeCatEmote = PixelCatSprites.EmoteKind.ZZZ;
                    greetUntilMs = catSleepUntilMs;
                    if (AdventureDex.recordDiscovery(getContext(), "wonder_REST_NAP") && listener != null) {
                        listener.onRewardUpdated();
                    }
                } else if (lm.kind == LandmarkKind.WOODEN_BRIDGE && !brookFish.active) {
                    // 시냇가 다리 건널 때 물고기가 폴짝 튀어 올라 고양이 구경 이벤트!
                    brookFish.active = true;
                    brookFish.worldX = lm.worldX + dp(10);
                    brookFish.offsetY = dp(2);
                    brookFish.vy = dp(138);
                    brookFish.vx = dp(-22);
                    activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                    greetUntilMs = nowMs + 1600L;
                    spawnColoredPuff(brookFish.worldX, dp(2), dp(-16), dp(26), 0.35f, 2, 0xc8eefc);
                    spawnColoredPuff(brookFish.worldX, dp(2), dp(16), dp(24), 0.35f, 2, 0xeaf8ff);
                } else if (lm.kind == LandmarkKind.COTTAGE && isNight && rng.nextFloat() < 0.45f * joyRate) {
                    // 밤 마을 구역: 따뜻한 소원 풍등 4개 하늘로 날리기!
                    launchWishLanterns(viewW, viewH);
                } else if ((lm.kind == LandmarkKind.COTTAGE || lm.kind == LandmarkKind.CAMPFIRE_SPOT)
                        && !isNearObstacle(scrollWorldPx, dp(90))
                        && rng.nextFloat() < 0.38f) {
                    restPauseUntilMs = nowMs + 2000L;
                    greetUntilMs = nowMs + 2200L;
                    activeCatEmote = rng.nextBoolean() ? PixelCatSprites.EmoteKind.HEART : PixelCatSprites.EmoteKind.MUSIC;
                }
            }
            if (relX < -(viewW * 0.72f + dp(120))) {
                lmIt.remove();
            }
        }

        // 시냇가 물고기 점프 물리
        if (brookFish.active) {
            brookFish.worldX += brookFish.vx * dt;
            brookFish.offsetY += brookFish.vy * dt;
            brookFish.vy -= dp(360) * dt;
            if (brookFish.offsetY <= -dp(4)) {
                brookFish.active = false;
                spawnColoredPuff(brookFish.worldX, dp(1), dp(-14), dp(22), 0.35f, 2, 0xd8f3ff);
                spawnColoredPuff(brookFish.worldX, dp(1), dp(14), dp(22), 0.35f, 2, 0xd8f3ff);
            }
        }

        // 3. 길 위 반짝이는 보물/열매 발견 & 획득 이벤트
        if (nextTreasureWorldX < 0f) {
            nextTreasureWorldX = scrollWorldPx + dp(280f + rng.nextFloat() * 180f);
        }
        float trHorizonX = scrollWorldPx + viewW * 0.85f + dp(40);
        if (trHorizonX >= nextTreasureWorldX && activeTreasures.size() < 2) {
            float spawnX = Math.max(nextTreasureWorldX, trHorizonX);
            if (isHighHillAt(spawnX, cycleW, false)) {
                nextTreasureWorldX = spawnX + dp(40f);
            } else if (!isNearObstacle(spawnX, dp(60))) {
                TrailTreasure tr = new TrailTreasure();
                tr.worldX = spawnX;
                tr.variant = rng.nextInt(2);
                activeTreasures.add(tr);
                nextTreasureWorldX = spawnX + dp((420f + rng.nextFloat() * 290f) / joyRate);
            }
        }
        Iterator<TrailTreasure> trIt = activeTreasures.iterator();
        while (trIt.hasNext()) {
            TrailTreasure tr = trIt.next();
            float dist = tr.worldX - scrollWorldPx;
            if (!tr.spotted && dist > dp(16) && dist < dp(78)) {
                tr.spotted = true;
                if (nowMs >= greetUntilMs) {
                    activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                    greetUntilMs = nowMs + 1100L;
                }
            }
            if (!tr.collected && Math.abs(dist) < dp(24)) {
                tr.collected = true;
                activeCatEmote = PixelCatSprites.EmoteKind.STAR;
                greetUntilMs = nowMs + 1800L;
                AdventureDex.playSfx(getContext(), "treasure");
                if (AdventureDex.claimTrailTreasureCoin(getContext()) && listener != null) {
                    listener.onRewardUpdated();
                }
                for (int k = 0; k < 6; k++) {
                    float vx = dp(-28f + k * 11f + rng.nextFloat() * 8f);
                    float vy = dp(34f + rng.nextFloat() * 32f);
                    int col = (k % 2 == 0) ? 0xffe46b : 0xfffdf5;
                    spawnColoredPuff(tr.worldX, dp(10), vx, vy, 0.55f + rng.nextFloat() * 0.25f, 2, col);
                }
                trIt.remove();
                continue;
            }
            if (dist < -(viewW * 0.65f + dp(60))) {
                trIt.remove();
            }
        }

        // 4. 낮 전용: 나비가 코앞으로 날아와 머리 위에 살짝 착지하고 날아가는 이벤트 (겨울 설산/오로라 제외)
        boolean isWinterWorld = world != null
                && ("snow_peak".equals(world.id()) || "aurora_range".equals(world.id()));
        if (!isNight && !isWinterWorld && !playfulButterfly.active) {
            nextButterflyPlaySec -= dt * joyRate;
            if (nextButterflyPlaySec <= 0f && activeAnimals.isEmpty() && catAirOffsetY <= dp(1) && nowMs >= catSleepUntilMs) {
                playfulButterfly.active = true;
                playfulButterfly.worldX = scrollWorldPx + dp(75);
                playfulButterfly.offsetY = dp(52);
                playfulButterfly.timer = 4.4f;
                playfulButterfly.variant = rng.nextInt(3);
                activeCatEmote = PixelCatSprites.EmoteKind.MUSIC;
                greetUntilMs = nowMs + 1800L;
                nextButterflyPlaySec = 26f + rng.nextFloat() * 24f;
            }
        } else if (playfulButterfly.active) {
            playfulButterfly.timer -= dt;
            if (playfulButterfly.timer > 2.4f) {
                // 코앞 팔랑팔랑 접근
                float targetX = scrollWorldPx + dp(28) + (float) Math.sin(timeSec * 4.0f) * dp(12);
                float targetY = dp(48) + (float) Math.cos(timeSec * 4.5f) * dp(8);
                playfulButterfly.worldX += (targetX - playfulButterfly.worldX) * Math.min(1f, dt * 4.5f);
                playfulButterfly.offsetY += (targetY - playfulButterfly.offsetY) * Math.min(1f, dt * 4.5f);
            } else if (playfulButterfly.timer > 0.8f) {
                // 고양이 머리(또는 모자) 위에 사뿐히 착지!
                float perchX = scrollWorldPx + dp(8);
                float perchY = dp(66);
                playfulButterfly.worldX += (perchX - playfulButterfly.worldX) * Math.min(1f, dt * 7f);
                playfulButterfly.offsetY += (perchY - playfulButterfly.offsetY) * Math.min(1f, dt * 7f);
                if (nowMs >= greetUntilMs) {
                    activeCatEmote = PixelCatSprites.EmoteKind.EXCL;
                    greetUntilMs = nowMs + 1400L;
                }
            } else {
                playfulButterfly.worldX += dp(48) * dt;
                playfulButterfly.offsetY += dp(62) * dt;
            }
            if (playfulButterfly.timer <= 0f || isNight) {
                playfulButterfly.active = false;
            }
        }

        // 5. 밤 전용 이벤트: 반딧불이 길잡이 + 밤 부엉이 비행 + 반딧불이 군무 / 미니 오로라 + 심야 하품
        if (isNight) {
            if (!guideFirefly.active) {
                nextGuideFireflySec -= dt * joyRate;
                if (nextGuideFireflySec <= 0f && nowMs >= catSleepUntilMs) {
                    guideFirefly.active = true;
                    guideFirefly.worldX = scrollWorldPx + dp(86);
                    guideFirefly.offsetY = dp(38);
                    guideFirefly.timer = 5.4f;
                    activeCatEmote = PixelCatSprites.EmoteKind.MUSIC;
                    greetUntilMs = nowMs + 2000L;
                    nextGuideFireflySec = 28f + rng.nextFloat() * 24f;
                }
            } else {
                guideFirefly.timer -= dt;
                if (guideFirefly.timer > 0.7f) {
                    float gx = scrollWorldPx + dp(42) + (float) Math.sin(timeSec * 3.2f) * dp(10);
                    float gy = dp(34) + (float) Math.cos(timeSec * 4.1f) * dp(8);
                    guideFirefly.worldX += (gx - guideFirefly.worldX) * Math.min(1f, dt * 4.2f);
                    guideFirefly.offsetY += (gy - guideFirefly.offsetY) * Math.min(1f, dt * 4.2f);
                } else {
                    guideFirefly.worldX += dp(38) * dt;
                    guideFirefly.offsetY += dp(50) * dt;
                }
                if (guideFirefly.timer <= 0f) guideFirefly.active = false;
            }

            if (!nightOwl.active) {
                nextOwlSec -= dt;
                if (nextOwlSec <= 0f) {
                    nightOwl.active = true;
                    nightOwl.screenX = viewW + dp(42);
                    nightOwl.screenY = viewH * (0.28f + rng.nextFloat() * 0.14f);
                    nightOwl.vx = -dp(46f + rng.nextFloat() * 16f);
                    nightOwl.age = 0f;
                    nextOwlSec = 32f + rng.nextFloat() * 26f;
                    if (AdventureDex.recordDiscovery(getContext(), "ani_OWL") && listener != null) {
                        listener.onRewardUpdated();
                    }
                }
            } else {
                nightOwl.age += dt;
                nightOwl.screenX += nightOwl.vx * dt;
                if (nightOwl.screenX < -dp(60)) nightOwl.active = false;
            }

            // 레어 밤 이벤트 (반딧불이 황금 군무 / 미니 오로라 커튼 / 소원 풍등)
            nextRareSkySec -= dt * joyRate;
            if (nextRareSkySec <= 0f) {
                int pick = rng.nextInt(3);
                if (pick == 0) {
                    fireflySwarmTimer = 11f;
                    if (AdventureDex.recordDiscovery(getContext(), "wonder_FIREFLY_SWARM") && listener != null) {
                        listener.onRewardUpdated();
                    }
                } else if (pick == 1) {
                    miniAuroraTimer = 15f;
                    if (AdventureDex.recordDiscovery(getContext(), "wonder_MINI_AURORA") && listener != null) {
                        listener.onRewardUpdated();
                    }
                } else {
                    launchWishLanterns(viewW, viewH);
                    if (AdventureDex.recordDiscovery(getContext(), "wonder_WISH_LANTERN") && listener != null) {
                        listener.onRewardUpdated();
                    }
                }
                nextRareSkySec = 55f + rng.nextFloat() * 45f;
            }

            // 심야(23시~04시) 귀여운 하품 Zzz 연출
            int hr = localNow.getHour();
            if (hr >= 23 || hr < 4) {
                nextLateNightYawnSec -= dt;
                if (nextLateNightYawnSec <= 0f && nowMs >= greetUntilMs && nowMs >= catSleepUntilMs) {
                    activeCatEmote = PixelCatSprites.EmoteKind.ZZZ;
                    greetUntilMs = nowMs + 1900L;
                    nextLateNightYawnSec = 32f + rng.nextFloat() * 28f;
                }
            }
        } else {
            guideFirefly.active = false;
            nightOwl.active = false;
        }

        if (fireflySwarmTimer > 0f) fireflySwarmTimer = Math.max(0f, fireflySwarmTimer - dt);
        if (miniAuroraTimer > 0f) miniAuroraTimer = Math.max(0f, miniAuroraTimer - dt);
        for (WishLantern wl : wishLanterns) {
            if (!wl.active) continue;
            wl.age += dt;
            wl.screenY -= wl.vy * dt;
            wl.screenX += (float) Math.sin(timeSec * 1.4f + wl.driftPhase) * dp(8) * dt - dp(6) * dt;
            if (wl.age >= wl.life || wl.screenY < -dp(30)) wl.active = false;
        }

        // 6. 동적 날씨 전환 (맑음 ↔ 산들바람 ↔ 여우비+쌍무지개 ↔ 밤 별똥별)
        weatherTimerSec -= dt;
        if (weatherTimerSec <= 0f) {
            AdventurePhysics.WeatherKind prev = currentWeather;
            currentWeather = AdventurePhysics.pickNextWeather(currentWeather, isNight, rng);
            weatherTimerSec = 32f + rng.nextFloat() * 28f;
            if (prev == AdventurePhysics.WeatherKind.SUNSHOWER && !isNight) {
                rainbowAlpha = 1.0f;
                doubleRainbow = rng.nextFloat() < (relaxedBudget ? 0.55f : 0.35f);
                if (doubleRainbow && AdventureDex.recordDiscovery(getContext(), "wonder_DOUBLE_RAINBOW") && listener != null) {
                    listener.onRewardUpdated();
                }
            }
        }
        float targetIntensity = currentWeather == AdventurePhysics.WeatherKind.CLEAR ? 0f : 1f;
        weatherIntensity += (targetIntensity - weatherIntensity) * Math.min(1f, dt * 0.45f);
        if (rainbowAlpha > 0f) {
            rainbowAlpha = Math.max(0f, rainbowAlpha - dt * 0.055f);
        }

        // 7. 하늘 이벤트 (낮 열기구·철새 떼 / 밤 별똥별 소원 빌기)
        if (!skyEvent.active) {
            nextSkyEventSec -= dt * joyRate;
            if (nextSkyEventSec <= 0f) {
                skyEvent.active = true;
                skyEvent.age = 0f;
                if (isNight) {
                    spawnShootingStarAt(viewW * (0.25f + rng.nextFloat() * 0.65f),
                            viewH * (0.08f + rng.nextFloat() * 0.16f), nowMs);
                } else if (rng.nextFloat() < 0.55f) {
                    skyEvent.kind = SkyEventKind.BALLOON;
                    skyEvent.screenX = viewW + dp(45);
                    skyEvent.screenY = viewH * (0.22f + rng.nextFloat() * 0.12f);
                    skyEvent.vx = -dp(13f + rng.nextFloat() * 6f);
                    skyEvent.vy = 0f;
                    skyEvent.variant = rng.nextInt(3);
                    skyEvent.life = 36f;
                } else {
                    skyEvent.kind = SkyEventKind.BIRD_FLOCK;
                    skyEvent.screenX = viewW + dp(40);
                    skyEvent.screenY = viewH * (0.25f + rng.nextFloat() * 0.14f);
                    skyEvent.vx = -dp(36f + rng.nextFloat() * 14f);
                    skyEvent.vy = -dp(2f);
                    skyEvent.life = 18f;
                }
                nextSkyEventSec = (isNight && currentWeather == AdventurePhysics.WeatherKind.STARFALL)
                        ? (3.5f + rng.nextFloat() * 4.5f)
                        : (20f + rng.nextFloat() * 18f);
            }
        } else {
            skyEvent.age += dt;
            skyEvent.screenX += skyEvent.vx * dt;
            skyEvent.screenY += skyEvent.vy * dt;
            if (skyEvent.age >= skyEvent.life || skyEvent.screenX < -dp(90) || skyEvent.screenY > viewH * 0.55f) {
                skyEvent.active = false;
            }
        }
    }

    private void spawnShootingStarAt(float x, float y, long nowMs) {
        skyEvent.active = true;
        skyEvent.age = 0f;
        skyEvent.kind = SkyEventKind.SHOOTING_STAR;
        skyEvent.screenX = x;
        skyEvent.screenY = y;
        skyEvent.vx = -dp(190f + rng.nextFloat() * 80f);
        skyEvent.vy = dp(85f + rng.nextFloat() * 45f);
        skyEvent.life = 1.15f;
        if (nowMs >= catSleepUntilMs && nowMs >= greetUntilMs) {
            activeCatEmote = PixelCatSprites.EmoteKind.STAR;
            greetUntilMs = nowMs + 1600L;
        }
    }

    private void launchWishLanterns(int viewW, int viewH) {
        for (int i = 0; i < wishLanterns.length; i++) {
            WishLantern wl = wishLanterns[i];
            wl.active = true;
            wl.screenX = viewW * (0.26f + i * 0.16f) + (rng.nextFloat() - 0.5f) * dp(24);
            wl.screenY = viewH * (0.58f + (i % 2) * 0.06f);
            wl.vy = dp(14f + rng.nextFloat() * 7f);
            wl.driftPhase = rng.nextFloat() * 6.28f;
            wl.age = 0f;
            wl.life = 14f + rng.nextFloat() * 5f;
        }
    }

    private LandmarkKind pickLandmarkForZone(AdventurePhysics.MapZone zone) {
        // 휴식 오브젝트는 가끔 반갑게 만나는 희귀 쉼터(7%)로 억제
        if (rng.nextFloat() < 0.07f) return LandmarkKind.REST_SPOT;
        return switch (zone) {
            case COZY_VILLAGE -> rng.nextFloat() < 0.62f ? LandmarkKind.COTTAGE : LandmarkKind.LANTERN;
            case ANCIENT_RUINS -> rng.nextFloat() < 0.68f ? LandmarkKind.STONE_ARCH : LandmarkKind.LANTERN;
            case STREAM_CROSSING -> rng.nextFloat() < 0.72f ? LandmarkKind.WOODEN_BRIDGE : LandmarkKind.LANTERN;
            case DEEP_WOODLAND -> rng.nextFloat() < 0.50f ? LandmarkKind.CAMPFIRE_SPOT : LandmarkKind.LANTERN;
            case FLOWER_MEADOW -> rng.nextFloat() < 0.50f ? LandmarkKind.COTTAGE : LandmarkKind.LANTERN;
        };
    }

    private void spawnDustPuff(float worldX, float offsetY, float vx, float vy, float life, int sizePx) {
        spawnColoredPuff(worldX, offsetY, vx, vy, life, sizePx, 0xefe7d6);
    }

    private void spawnColoredPuff(float worldX, float offsetY, float vx, float vy, float life, int sizePx, int rgb) {
        for (DustPuff p : dustPuffs) {
            if (!p.active) {
                p.active = true;
                p.worldX = worldX;
                p.offsetY = offsetY;
                p.vx = vx;
                p.vy = vy;
                p.age = 0f;
                p.life = life;
                p.sizePx = sizePx;
                p.rgb = rgb;
                return;
            }
        }
    }

    private void stepDustPuffs(float dt) {
        for (DustPuff p : dustPuffs) {
            if (!p.active) continue;
            p.age += dt;
            if (p.age >= p.life) {
                p.active = false;
                continue;
            }
            p.worldX += p.vx * dt;
            p.offsetY += p.vy * dt;
            p.vy -= dp(35) * dt;
        }
    }

    private void stepAnimalEncounters(float dt, float catSpeedPx, float cycleW, float spanY, long nowMs) {
        int viewW = getWidth() > 0 ? getWidth() : Math.round(dp(390));
        if (nextEncounterWorldX < 0f) {
            nextEncounterWorldX = scrollWorldPx + dp(AdventurePhysics.nextEncounterGapDp(!spawnedFirstEncounter, rng));
        }

        // 화면에 활성 동물 친구가 없고 다음 등장 거리에 도달하면 새 친구 생성
        if (activeAnimals.isEmpty() && scrollWorldPx >= nextEncounterWorldX) {
            spawnAnimalEncounter(viewW);
            spawnedFirstEncounter = true;
            nextEncounterWorldX = scrollWorldPx + dp(AdventurePhysics.nextEncounterGapDp(false, rng));
        }

        List<TerrainEngine.DayPoint> points = terrain.points();
        PixelCatSprites.EmoteKind[] emotes = PixelCatSprites.EmoteKind.values();
        nearAnimalThisFrame = false;
        boolean hadAnimals = !activeAnimals.isEmpty();

        Iterator<AnimalEncounter> it = activeAnimals.iterator();
        while (it.hasNext()) {
            AnimalEncounter ani = it.next();
            ani.animPhase += dt;
            float relX = ani.worldX - scrollWorldPx;

            // 고양이와 가까워지면 반갑게 인사 (BARK·ZZZ 제외 4종 기본 이모트 사용)
            if (!ani.greeted && Math.abs(relX) < dp(90)) {
                ani.greeted = true;
                ani.emoteUntilMs = nowMs + 2500L;
                greetUntilMs = nowMs + 2200L;
                activeCatEmote = emotes[rng.nextInt(4)];
                ani.emote = (ani.behavior == AdventurePhysics.AnimalBehavior.FLY_SWOOP)
                        ? PixelCatSprites.EmoteKind.MUSIC
                        : emotes[rng.nextInt(4)];
                if (ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP && ani.airOffsetY <= dp(1)) {
                    ani.vy = dp(78);
                }
                if (ani.species != null) {
                    boolean firstDex = AdventureDex.recordDiscovery(getContext(), ani.species.dexId());
                    IdleDefenseEngine.AnimalTrait tr = IdleDefenseEngine.rollAndSaveTrait(getContext(), ani.species.id(), false);
                    // Wild encounters grant affinity, not star shards.
                    boolean firstShiny = AddictiveGameEngine.recordAnimalEncounter(getContext(), ani.species.id(), ani.shiny, 1);
                    if (listener != null) {
                        if (firstShiny) {
                            listener.onRewardUpdated();
                            listener.onCatSpeech("✨ 반짝이 [" + tr.emoji + tr.label + "] " + ani.species.name() + " 첫 발견!!");
                        } else if (firstDex) {
                            listener.onRewardUpdated();
                            listener.onCatSpeech("새 친구 [" + tr.emoji + tr.label + "] " + ani.species.name() + " 발견! (탭하면 간식 영입!)");
                        } else if (ani.shiny) {
                            listener.onCatSpeech("✨ 황금 반짝이 " + ani.species.name() + "와(과) 인사했다냥!");
                        }
                    }
                }
            }
            if (Math.abs(relX) < dp(105) && ani.phase < 2) {
                nearAnimalThisFrame = true;
            }

            switch (ani.behavior) {
                case STROLL_PASS -> {
                    if (ani.phase == 0) {
                        ani.facingRight = false;
                        ani.vx = -dp(18f * ani.speedFactor);
                        ani.worldX += ani.vx * dt;
                        if (ani.greeted && relX < dp(68)) {
                            ani.phase = 1;
                            ani.phaseTimer = 0.85f + rng.nextFloat() * 0.45f;
                            ani.vx = 0f;
                        }
                    } else if (ani.phase == 1) {
                        ani.facingRight = relX < 0f;
                        ani.phaseTimer -= dt;
                        if (ani.phaseTimer <= 0f) {
                            ani.phase = 2;
                            ani.facingRight = false;
                            ani.vy = dp(64);
                        }
                    } else {
                        ani.facingRight = false;
                        ani.vx = -dp(26f * ani.speedFactor);
                        ani.worldX += ani.vx * dt;
                    }
                    stepGroundGravity(ani, dt, false);
                }
                case COMPANION_WALK -> {
                    if (ani.phase == 0) {
                        // 다가오기 전에도 제자리에 굳어 있지 않고 주변을 살피며 천천히 움직임
                        float patrolOffset = (float) Math.sin(ani.animPhase * 1.4f) * dp(24);
                        float desiredX = ani.anchorWorldX + patrolOffset;
                        float dx = desiredX - ani.worldX;
                        ani.vx = Math.max(-dp(18), Math.min(dp(18), dx * 2.5f));
                        ani.worldX += ani.vx * dt;
                        if (Math.abs(ani.vx) > dp(2)) ani.facingRight = ani.vx > 0f;
                        if (ani.greeted || relX < dp(96)) {
                            ani.phase = 1;
                            ani.phaseTimer = 4.6f + rng.nextFloat() * 2.4f;
                            ani.facingRight = true;
                            ani.emote = PixelCatSprites.EmoteKind.EXCL;
                            ani.emoteUntilMs = nowMs + 1600L;
                        }
                    } else if (ani.phase == 1) {
                        // 고양이와 나란히 언덕을 함께 오르내리며 동행!
                        ani.facingRight = true;
                        float baseLead = ani.scaleBias < 0.95f ? dp(82) : dp(52);
                        float companionLead = baseLead + (float) Math.sin(ani.animPhase * 1.5f) * dp(12);
                        float targetX = scrollWorldPx + companionLead;
                        float diff = targetX - ani.worldX;
                        ani.vx = catSpeedPx + Math.max(-dp(28), Math.min(dp(44), diff * 2.8f));
                        ani.worldX += ani.vx * dt;
                        ani.phaseTimer -= dt;
                        if (ani.phaseTimer < 2.2f && nowMs > ani.emoteUntilMs + 500L) {
                            ani.emote = rng.nextBoolean() ? PixelCatSprites.EmoteKind.MUSIC : PixelCatSprites.EmoteKind.HEART;
                            ani.emoteUntilMs = nowMs + 1800L;
                            if (ani.airOffsetY <= dp(1)) ani.vy = dp(60);
                        }
                        if (ani.phaseTimer <= 0f) {
                            ani.phase = 2;
                            ani.emote = PixelCatSprites.EmoteKind.STAR;
                            ani.emoteUntilMs = nowMs + 1600L;
                            if (ani.airOffsetY <= dp(1)) ani.vy = dp(82);
                        }
                    } else {
                        if (ani.departAhead) {
                            ani.facingRight = true;
                            ani.vx = catSpeedPx + dp(46f * ani.speedFactor);
                            ani.worldX += ani.vx * dt;
                        } else {
                            ani.facingRight = true;
                            ani.vx = dp(8f);
                            ani.worldX += ani.vx * dt;
                        }
                    }
                    stepGroundGravity(ani, dt, false);
                }
                case LEAP_SCAMPER -> {
                    // 깡충깡충 포물선 점프로 활발하게 이동
                    if (ani.phase == 0 && ani.greeted && relX < dp(94)) {
                        if (ani.departAhead) {
                            ani.phase = 1;
                            ani.phaseTimer = 3.4f + rng.nextFloat() * 1.4f;
                            ani.facingRight = true;
                        } else {
                            ani.phase = 2;
                            ani.facingRight = false;
                        }
                    } else if (ani.phase == 1) {
                        ani.phaseTimer -= dt;
                        if (ani.phaseTimer <= 0f) ani.phase = 2;
                    }

                    if (ani.airOffsetY <= 0.5f && ani.vy <= 0f) {
                        ani.hopWait -= dt;
                        if (ani.hopWait <= 0f) {
                            boolean goRight = (ani.phase == 1) || (ani.phase == 2 && ani.departAhead);
                            ani.facingRight = goRight;
                            AnimalCatalog.MotionKind mk = ani.species != null ? ani.species.motionKind() : AnimalCatalog.MotionKind.SPRING_HOP;
                            float jumpPower = (mk == AnimalCatalog.MotionKind.FROG_BOING) ? 164f
                                    : (mk == AnimalCatalog.MotionKind.SPRING_HOP ? 132f : 112f);
                            ani.vy = dp(jumpPower + rng.nextFloat() * 22f);
                            float horiz = goRight ? (catSpeedPx + dp(46f * ani.speedFactor)) : -dp(36f * ani.speedFactor);
                            ani.vx = horiz;
                            ani.hopWait = (mk == AnimalCatalog.MotionKind.FROG_BOING ? 0.50f : 0.22f)
                                    + rng.nextFloat() * 0.18f;
                            spawnDustPuff(ani.worldX, dp(1), -ani.vx * 0.25f, dp(18), 0.30f, 2);
                        } else {
                            ani.vx *= Math.max(0f, 1f - dt * 10f);
                        }
                    }
                    ani.worldX += ani.vx * dt;
                    stepGroundGravity(ani, dt, true);
                }
                case FLY_SWOOP -> {
                    // 종별 비행 궤적 차별화 (파닥파닥 급선회 / 맹금류 웅장한 활강 / 불사조·용 신비 부유)
                    AnimalCatalog.MotionKind fmk = ani.species != null ? ani.species.motionKind() : AnimalCatalog.MotionKind.FLUTTER_DART;
                    float baseAir = fmk == AnimalCatalog.MotionKind.GLIDE_SOAR ? dp(58)
                            : (fmk == AnimalCatalog.MotionKind.MYSTIC_FLOAT ? dp(48) : dp(40));
                    float waveFreq = fmk == AnimalCatalog.MotionKind.FLUTTER_DART ? 6.4f : 2.6f;
                    float waveAmp = fmk == AnimalCatalog.MotionKind.GLIDE_SOAR ? dp(14) : dp(8);
                    if (ani.phase == 0) {
                        ani.facingRight = false;
                        ani.vx = -dp(34f * ani.speedFactor);
                        ani.worldX += ani.vx * dt;
                        float targetAir = baseAir + (float) Math.sin(ani.animPhase * waveFreq) * waveAmp;
                        ani.airOffsetY += (targetAir - ani.airOffsetY) * Math.min(1f, dt * 2.4f);
                        if (relX < dp(86)) {
                            ani.phase = 1;
                            ani.phaseTimer = 2.8f + rng.nextFloat() * 1.5f;
                            ani.facingRight = true;
                            ani.emote = PixelCatSprites.EmoteKind.MUSIC;
                            ani.emoteUntilMs = nowMs + 2400L;
                        }
                    } else if (ani.phase == 1) {
                        ani.facingRight = true;
                        float hoverX = scrollWorldPx + dp(38) + (float) Math.sin(ani.animPhase * (fmk == AnimalCatalog.MotionKind.FLUTTER_DART ? 3.8f : 2.1f)) * dp(20);
                        ani.vx = catSpeedPx + (hoverX - ani.worldX) * 3.0f;
                        ani.worldX += ani.vx * dt;
                        float hoverAir = baseAir + (float) Math.sin(ani.animPhase * waveFreq) * waveAmp;
                        ani.airOffsetY += (hoverAir - ani.airOffsetY) * Math.min(1f, dt * 4.5f);
                        ani.phaseTimer -= dt;
                        if (ani.phaseTimer <= 0f) {
                            ani.phase = 2;
                            ani.emote = PixelCatSprites.EmoteKind.HEART;
                            ani.emoteUntilMs = nowMs + 1500L;
                        }
                    } else {
                        ani.facingRight = ani.departAhead;
                        ani.vx = ani.departAhead ? (catSpeedPx + dp(62)) : -dp(56);
                        ani.worldX += ani.vx * dt;
                        ani.airOffsetY += dp(48) * dt;
                    }
                    if (fmk == AnimalCatalog.MotionKind.MYSTIC_FLOAT && rng.nextFloat() < dt * 7f) {
                        int trailColor = (ani.species != null && "PHOENIX".equals(ani.species.id())) ? 0xfff8c846 : 0xff9ef0ff;
                        spawnColoredPuff(ani.worldX - dp(8), ani.airOffsetY + dp(8),
                                -dp(16), dp(6), 0.65f, 2, trailColor);
                    }
                    ani.slopeDeg = (ani.phase == 2) ? (ani.facingRight ? -16f : 16f)
                            : ((float) Math.cos(ani.animPhase * waveFreq) * (fmk == AnimalCatalog.MotionKind.GLIDE_SOAR ? 11f : 6f));
                }
                case WANDER_EXPLORE -> {
                    if (ani.phase == 0) {
                        // 풀숲을 좌우로 탐색하며 호기심 있게 움직임
                        float sway = (float) Math.sin(ani.animPhase * 1.15f) * dp(32);
                        float targetX = ani.anchorWorldX + sway;
                        float stepV = Math.max(-dp(20), Math.min(dp(20), (targetX - ani.worldX) * 2.2f));
                        ani.vx = stepV;
                        ani.worldX += ani.vx * dt;
                        if (Math.abs(ani.vx) > dp(2.5f)) ani.facingRight = ani.vx > 0f;
                        if (ani.greeted && relX < dp(88)) {
                            ani.phase = 1;
                            ani.phaseTimer = 0.95f + rng.nextFloat() * 0.45f;
                            ani.facingRight = relX < 0f;
                        }
                    } else if (ani.phase == 1) {
                        ani.phaseTimer -= dt;
                        if (ani.phaseTimer <= 0f) {
                            ani.phase = 2;
                            ani.facingRight = ani.departAhead;
                            if (ani.airOffsetY <= dp(1)) ani.vy = dp(68);
                        }
                    } else {
                        ani.facingRight = ani.departAhead;
                        ani.vx = ani.departAhead ? (catSpeedPx + dp(34f * ani.speedFactor)) : -dp(28f * ani.speedFactor);
                        ani.worldX += ani.vx * dt;
                    }
                    stepGroundGravity(ani, dt, false);
                }
            }

            // 종별 특수 걸음 파티클 (묵직 쿵쿵 먼지 / 질주 발굽 먼지 / 총총 경계 멈춤)
            if (ani.species != null && ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP && ani.airOffsetY <= dp(1)) {
                AnimalCatalog.MotionKind spMk = ani.species.motionKind();
                if (spMk == AnimalCatalog.MotionKind.HEAVY_STOMP && Math.abs(ani.vx) > dp(4) && rng.nextFloat() < dt * 2.4f) {
                    spawnDustPuff(ani.worldX - dp(6), dp(1), -dp(16), dp(14), 0.42f, 2);
                    spawnDustPuff(ani.worldX + dp(6), dp(1), dp(14), dp(12), 0.38f, 2);
                } else if (spMk == AnimalCatalog.MotionKind.GALLOP_BOUND && Math.abs(ani.vx) > dp(10) && rng.nextFloat() < dt * 3.8f) {
                    spawnDustPuff(ani.worldX - (ani.facingRight ? dp(10) : -dp(10)), dp(1),
                            ani.facingRight ? -dp(26) : dp(26), dp(16), 0.34f, 2);
                }
            }

            // 지상 동물이 구덩이·바위·상자 근처에 도달하면 자연스럽게 전진하며 폴짝 뛰어넘음
            if (ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP && ani.airOffsetY <= dp(1) && ani.vy <= 0f) {
                for (int oi = 0; oi < activeObstacles.size(); oi++) {
                    TrailObstacle obs = activeObstacles.get(oi);
                    float dist = Math.abs(obs.worldX - ani.worldX);
                    if (dist < dp(obs.widthDp * 0.5f + 26f)) {
                        ani.vy = dp(175f);
                        ani.airOffsetY = dp(1f);
                        float hopDir = ani.facingRight ? 1f : -1f;
                        ani.vx = hopDir * Math.max(Math.abs(ani.vx), dp(82f));
                        break;
                    }
                }
            }

            // 지상 동물의 지형 경사 각도 및 점프 기울기 반영
            if (ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP) {
                float span = dp(12);
                float aBack = -sampleWorldHeight(points, ani.worldX - span * 0.5f, cycleW) * spanY;
                float aFront = -sampleWorldHeight(points, ani.worldX + span * 0.5f, cycleW) * spanY;
                float groundDeg = Math.max(-18f, Math.min(18f,
                        AdventurePhysics.computeClampedTiltDeg(aBack, aFront, span)));
                float targetAniDeg = groundDeg;
                if (ani.airOffsetY > dp(2)) {
                    float leapTilt = Math.max(-15f, Math.min(15f, -ani.vy / Math.max(1f, dp(10))));
                    targetAniDeg = ani.facingRight ? leapTilt : -leapTilt;
                }
                ani.slopeDeg += (targetAniDeg - ani.slopeDeg) * Math.min(1f, dt * 10f);
            }

            // 화면 밖으로 완전히 벗어난 친구 정리
            boolean offLeft = relX < -(viewW * 0.65f + dp(90));
            boolean offRight = ani.phase == 2 && relX > (viewW * 0.92f + dp(110));
            boolean offSky = ani.behavior == AdventurePhysics.AnimalBehavior.FLY_SWOOP
                    && ani.phase == 2 && ani.airOffsetY > dp(220);
            if (offLeft || offRight || offSky) {
                it.remove();
            }
        }

        // 방금 만남이 끝난 직후에만 최소 조용한 산책 간격 보장 (대기 중 무한 연장 방지)
        if (hadAnimals && activeAnimals.isEmpty() && spawnedFirstEncounter) {
            float minCooldownX = scrollWorldPx + dp(AdventurePhysics.NEXT_ENCOUNTER_MIN_DP * 0.75f);
            if (nextEncounterWorldX < minCooldownX) {
                nextEncounterWorldX = scrollWorldPx + dp(AdventurePhysics.nextEncounterGapDp(false, rng));
            }
        }
    }

    private void stepGroundGravity(AnimalEncounter ani, float dt, boolean spawnLandingDust) {
        if (ani.airOffsetY > 0f || ani.vy > 0f) {
            ani.airOffsetY += ani.vy * dt;
            ani.vy -= dp(360) * dt;
            if (ani.airOffsetY <= 0f) {
                if (spawnLandingDust && ani.vy < -dp(60)) {
                    spawnDustPuff(ani.worldX, dp(1), -ani.vx * 0.15f, dp(14), 0.28f, 2);
                }
                ani.airOffsetY = 0f;
                ani.vy = 0f;
            }
        }
    }

    private boolean recordWorldBonusZoneAndWonders(boolean isNight) {
        boolean any = false;
        String wid = world != null ? world.id() : "";
        String bonusZone = switch (wid) {
            case "cheese_village" -> "zone_CAT_SHRINE";
            case "green_forest" -> "zone_ACORN_VAULT";
            case "sakura_hill" -> "zone_SAKURA_TUNNEL";
            case "mushroom_valley" -> "zone_GOLDEN_MUSHROOM";
            case "blue_ridge" -> "zone_RAINBOW_BRIDGE";
            case "autumn_mountain" -> "zone_PIGGY_RUINS";
            case "moonlight_lake" -> "zone_MOON_ONSEN";
            case "snow_peak" -> "zone_CRYSTAL_CAVE";
            case "cloud_summit" -> "zone_CLOUD_DECK";
            case "aurora_range" -> "zone_AURORA_ALTAR";
            default -> "zone_STAR_WATERFALL";
        };
        if (AdventureDex.recordDiscovery(getContext(), bonusZone)) any = true;
        if (isNight && rng.nextFloat() < 0.35f) {
            if (AdventureDex.recordDiscovery(getContext(), rng.nextBoolean() ? "wonder_METEOR_SHOWER" : "wonder_CHEESE_FULLMOON")) {
                any = true;
            }
        } else if (!isNight && rng.nextFloat() < 0.28f) {
            if (AdventureDex.recordDiscovery(getContext(), "wonder_GOLD_BUTTERFLIES")) any = true;
        }
        if (terrain != null && terrain.metrics().todayExpense() == 0L && terrain.metrics().monthlyBudget() > 0L) {
            if (AdventureDex.recordDiscovery(getContext(), "wonder_ZERO_SPEND_MIRACLE")) any = true;
        }
        return any;
    }

    private void spawnAnimalEncounter(int viewW) {
        int wIdx = AnimalCatalog.worldIndexOf(world != null ? world.id() : "");
        // 4대 전설의 성수(신화) 야생 강림 확률: 평시 0.5% · 피버 시 2.5% (진짜 전설급 희귀도!)
        float mythicRate = (megaFeverSec > 0f || treasureFeverSec > 0f) ? 0.025f : 0.005f;
        AnimalCatalog.Species species;
        if (rng.nextFloat() < mythicRate) {
            species = AnimalCatalog.LEGENDARY_FOUR.get(rng.nextInt(AnimalCatalog.LEGENDARY_FOUR.size()));
            AdventureDex.recordDiscovery(getContext(), "wonder_MYTHIC_APPEAR");
        } else {
            species = AnimalCatalog.pickForWorld(wIdx, recentSpeciesHistory, rng);
        }
        pushSpeciesHistory(species.id());

        AdventurePhysics.AnimalBehavior behavior = pickBehaviorForSpecies(species);
        // 소비가 힘든 날(TIRED/STRUGGLING)에는 지상 동물 친구가 응원하러 나란히 함께 걸어주는 위로 이벤트!
        boolean strugglingMood = terrain != null && (terrain.metrics().mood() == TerrainEngine.Mood.TIRED
                || terrain.metrics().mood() == TerrainEngine.Mood.STRUGGLING);
        if (strugglingMood && !species.isFlyer()) {
            behavior = AdventurePhysics.AnimalBehavior.COMPANION_WALK;
        }
        lastAnimalBehavior = behavior;

        float spawnWorldX = scrollWorldPx + viewW * 0.74f + dp(46);
        AnimalEncounter main = createAnimalEntity(species, behavior, spawnWorldX, 1.0f);
        if (strugglingMood) {
            main.emote = PixelCatSprites.EmoteKind.HEART;
        }
        activeAnimals.add(main);

        // 레어 오리 가족 행렬 (어미 오리 + 아기 병아리 3마리 줄지어 산책) 또는 토끼/병아리 짝꿍!
        if ("DUCK".equals(species.id()) && behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP
                && rng.nextFloat() < 0.30f) {
            AnimalCatalog.Species chick = AnimalCatalog.findById("CHICK");
            for (int c = 1; c <= 3; c++) {
                AnimalEncounter duckling = createAnimalEntity(chick, behavior,
                        spawnWorldX + dp(26f * c), 0.78f);
                duckling.departAhead = main.departAhead;
                duckling.speedFactor = main.speedFactor * 0.96f;
                activeAnimals.add(duckling);
            }
        } else if (("BUNNY".equals(species.id()) || "CHICK".equals(species.id()) || "PENGUIN".equals(species.id()))
                && behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP
                && rng.nextFloat() < 0.16f) {
            AnimalEncounter buddy = createAnimalEntity(species, behavior, spawnWorldX + dp(34), 0.84f);
            buddy.departAhead = main.departAhead;
            buddy.speedFactor = main.speedFactor * 0.96f;
            activeAnimals.add(buddy);
        }
    }

    private AdventurePhysics.AnimalBehavior pickBehaviorForSpecies(AnimalCatalog.Species species) {
        return switch (species.motionKind()) {
            case FLUTTER_DART, GLIDE_SOAR, MYSTIC_FLOAT -> AdventurePhysics.AnimalBehavior.FLY_SWOOP;
            case FROG_BOING, SPRING_HOP -> AdventurePhysics.AnimalBehavior.LEAP_SCAMPER;
            case CREEP_SLITHER, SCURRY_DART -> AdventurePhysics.pickBehavior("HEDGEHOG", lastAnimalBehavior, rng);
            case GALLOP_BOUND, TROTTING_BOUNCE -> AdventurePhysics.pickBehavior("FOX", lastAnimalBehavior, rng);
            default -> AdventurePhysics.pickBehavior("FOX", lastAnimalBehavior, rng);
        };
    }

    private AnimalEncounter createAnimalEntity(AnimalCatalog.Species species,
                                               AdventurePhysics.AnimalBehavior behavior,
                                               float spawnWorldX, float scaleBias) {
        AnimalEncounter ani = new AnimalEncounter();
        ani.species = species;
        ani.behavior = behavior;
        ani.worldX = spawnWorldX;
        ani.anchorWorldX = spawnWorldX - dp(24);
        ani.facingRight = false;
        ani.speedFactor = species.motionKind().speedMult * (0.90f + rng.nextFloat() * 0.22f);
        ani.scaleBias = scaleBias;
        ani.shiny = rng.nextFloat() < 0.07f;
        ani.hopWait = 0.15f + rng.nextFloat() * 0.20f;
        ani.departAhead = species.isFlyer() ? (rng.nextFloat() < 0.75f)
                : (species.isHopper() ? (rng.nextFloat() < 0.65f) : (rng.nextFloat() < 0.42f));
        if (behavior == AdventurePhysics.AnimalBehavior.FLY_SWOOP) {
            ani.airOffsetY = dp(104 + rng.nextFloat() * 24f);
        }
        return ani;
    }

    private void pushSpeciesHistory(String speciesId) {
        recentSpeciesHistory[recentHistoryCursor] = speciesId;
        recentHistoryCursor = (recentHistoryCursor + 1) % recentSpeciesHistory.length;
    }

    float sampleWorldHeightForEditor(java.util.List<TerrainEngine.DayPoint> points,float x,float cycle) { return sampleWorldHeight(points,x,cycle); }

    private void stopAnimationLoop() {
        animating = false;
        if (frameCallback != null) {
            Choreographer.getInstance().removeFrameCallback(frameCallback);
            frameCallback = null;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || terrain == null || world == null) return;

        int px = Math.max(2, Math.round(getResources().getDisplayMetrics().density * 2.4f));
        LocalTime nowTime = LocalTime.now();
        TimeAtmosphere atmo = computeAtmosphere(world, nowTime);
        boolean forceNightWorld = "moonlight_lake".equals(world.id()) || "aurora_range".equals(world.id());
        float hour24 = nowTime.getHour() + nowTime.getMinute() / 60f + nowTime.getSecond() / 3600f;
        AdventurePhysics.computeCelestialOrbit(hour24, forceNightWorld, w, h, celestialOrbit);

        float pxTiltX = tiltX * dp(16);
        float pxTiltY = tiltY * dp(7);

        // Layer 1: Smooth 5-stage real-time pixel sky (새벽 · 아침 · 낮 · 저녁 · 밤)
        drawPixelSky(canvas, w, h, px, atmo);

        // Layer 2: Twinkling stars + real-time elliptical Sun & Moon (behind far mountains, below HUD text)
        drawCelestial(canvas, w, h, px, atmo, pxTiltX * 0.08f, pxTiltY * 0.08f);

        // Layer 3: Multi-tone puffy 8-bit pixel clouds drifting in parallax
        drawClouds(canvas, w, h, px, atmo, pxTiltX * 0.14f, pxTiltY * 0.10f);

        // Layer 3.5: Rainbow arc (post-shower) + Sky adventure events (hot-air balloon / bird flock / shooting stars)
        if (!minimalMode && exploredDayIndex < 0) {
            drawRainbowAndSkyEvent(canvas, w, h, px, atmo);
        }

        // Layer 4: Far stage-themed mountain range / cloud sea (0.22x scroll)
        int farColor = blendZoneColor(world.farMountain(), zoneFarColor(prevZone), zoneFarColor(currentZone));
        drawBackgroundRange(canvas, w, h, px * 2, h * 0.62f, h * 0.115f,
                applyTint(farColor, atmo, 0.55f), 1.3f,
                -scrollWorldPx * 0.22f + pxTiltX * 0.20f, pxTiltY * 0.15f, true);

        // Layer 5: Mid rolling ridge / alpine peaks / clouds (0.40x scroll)
        int midColor = blendZoneColor(world.midMountain(), zoneMidColor(prevZone), zoneMidColor(currentZone));
        drawBackgroundRange(canvas, w, h, px * 2, h * 0.70f, h * 0.098f,
                applyTint(midColor, atmo, 0.50f), 2.1f,
                -scrollWorldPx * 0.40f + pxTiltX * 0.38f, pxTiltY * 0.24f, false);

        // Layer 6: Distant stage-themed pixel forest / mushroom grove / sakura / snow pines (0.60x scroll)
        int forestBase = blendZoneColor(world.forestColor(), zoneForestColor(prevZone), zoneForestColor(currentZone));
        drawDistantForest(canvas, w, h, px, applyTint(forestBase, atmo, 0.48f),
                -scrollWorldPx * 0.60f + pxTiltX * 0.55f, pxTiltY * 0.34f);

        // Layer 6.2: 달빛 호수 전용 은빛 호수 수면 반사 띠
        if ("moonlight_lake".equals(world.id())) {
            drawMoonlightLakeSurface(canvas, w, h, px, pxTiltY * 0.36f);
        }

        // Layer 6.5: 원경 산능선 위로 은은하게 내려앉는 해·달빛 대기 광원
        drawCelestialHorizonSpill(canvas, w, h, atmo, pxTiltX * 0.08f, pxTiltY * 0.08f);

        // Layer 7 & 8: Side-scrolling real-spending mountain + rich pixel props + animal friends + marching "씀주인공"
        canvas.save();
        canvas.translate(pixelVfx.shakeOffsetX(), pixelVfx.shakeOffsetY());
        drawAdventureTrailAndCharacters(canvas, w, h, px, atmo, pxTiltX * 0.75f, pxTiltY * 0.44f);
        canvas.restore();

        // Layer 8.5: 16비트 도트 액션 VFX (크레센트 슬래시 · 스파크 · 번개 · 충격파 · 히트 플래시!)
        if (!minimalMode && exploredDayIndex < 0) {
            pixelVfx.draw(canvas, w, h, px);
            drawTagBurstCutin(canvas, w, h);
        }

        // Layer 9: Foreground parallax grass & wildflowers (1.28x scroll)
        drawForegroundFoliage(canvas, w, h, px, atmo, -scrollWorldPx * 1.28f + pxTiltX, pxTiltY * 0.55f);

        // Layer 9.5: 해·달빛이 필드 지형·사물·거지 키우기에 은은하게 비치는 조명 & 능선 림라이트
        drawCelestialFieldLighting(canvas, w, h, px, atmo, pxTiltX * 0.75f, pxTiltY * 0.44f);

        // Layer 10: Atmospheric butterflies / fireflies / biome particles + dynamic weather
        if (!minimalMode) {
            drawParticles(canvas, w, h, px, atmo);
            if (exploredDayIndex < 0) drawDynamicWeather(canvas, w, h, px, atmo);
        }

        // Layer 10.2: ⑥ 실시간 영수증 낙하산 & 입금/환불 황금 동전 비 + ② 돌발 레이드 보스 & ⑨ 메가 피버 HUD
        if (!minimalMode && exploredDayIndex < 0) {
            drawLedgerSkyDrops(canvas, w, h, px);
        }
        if (exploredDayIndex < 0 && (raidActive || megaFeverSec > 0f)) {
            drawRaidAndMegaFeverOverlay(canvas, w, h, px);
        }

        // Layer 10.3: ⚔️ 횡스크롤 방치형 라인 디펜스 웨이브 HUD & 궁극기 컷인 배너
        if (!minimalMode && exploredDayIndex < 0) {
            drawDefenseWaveHud(canvas, w, h);
        }

        // Layer 10.5: 구역 진입 미니 배지 (새 환경 구역 진입 시 3.8초간 부드럽게 표시)
        if (exploredDayIndex < 0 && !zoneBannerLabel.isEmpty()) {
            drawZoneArrivalBanner(canvas, w, h);
        }

        // Day inspection chart overlay with clear month/day numbers when user taps or scrubs
        if (exploredDayIndex >= 0 && exploredDayIndex < terrain.points().size()) {
            drawDayChartOverlay(canvas, w, h, pxTiltY * 0.44f, terrain.points(), exploredDayIndex);
        }
    }

    /** 지정 위치 앞쪽(+220dp 이내)에서 높은 언덕이 아닌 완만한 지점을 탐색. */
    private float findLowHillSpawnX(float startWorldX, float cycleW, boolean tallProp) {
        float step = dp(24f);
        for (int i = 0; i <= 9; i++) {
            float candidate = startWorldX + i * step;
            if (!isHighHillAt(candidate, cycleW, tallProp)) {
                return candidate;
            }
        }
        return -1f;
    }

    /** 새 맵 구역 진입 시 해당 구역을 대표하는 시그니처 랜드마크 1개를 앞쪽에 확정 배치. */
    private void spawnZoneSignatureLandmark(AdventurePhysics.MapZone zone, float targetX, float cycleW) {
        float spawnX = findLowHillSpawnX(targetX, cycleW, true);
        if (spawnX < 0f || isNearLandmark(spawnX, dp(115)) || isNearObstacle(spawnX, dp(60))) return;
        LandmarkKind sig = switch (zone) {
            case COZY_VILLAGE -> LandmarkKind.COTTAGE;
            case STREAM_CROSSING -> LandmarkKind.WOODEN_BRIDGE;
            case ANCIENT_RUINS -> LandmarkKind.STONE_ARCH;
            case DEEP_WOODLAND -> LandmarkKind.CAMPFIRE_SPOT;
            case FLOWER_MEADOW -> LandmarkKind.LANTERN;
        };
        TrailLandmark lm = new TrailLandmark();
        lm.worldX = spawnX;
        lm.kind = sig;
        lm.variant = rng.nextInt(2);
        lm.widthDp = switch (sig) {
            case WOODEN_BRIDGE -> 84f;
            case COTTAGE -> 62f;
            case STONE_ARCH -> 56f;
            case CAMPFIRE_SPOT -> 54f;
            case REST_SPOT -> 48f;
            case LANTERN -> 24f;
        };
        activeLandmarks.add(lm);
        nextLandmarkWorldX = Math.max(nextLandmarkWorldX, spawnX + dp(190f));
    }

    private int blendZoneColor(int worldColor, int prevColor, int curColor) {
        String wid = world != null ? world.id() : "cheese_village";
        // 강한 테마 스테이지(설산·오로라·벚꽃·단풍·달빛호수·버섯계곡·구름정상·푸른능선)는 고유 색감 100% 보존!
        if (!"cheese_village".equals(wid) && !"green_forest".equals(wid)) {
            return worldColor;
        }
        int zoneColor = lerpColor(prevColor, curColor, zoneBlend);
        return lerpColor(worldColor, zoneColor, 0.12f);
    }

    private static int zoneFarColor(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> 0xff97c7b8;
            case DEEP_WOODLAND -> 0xff5f847c;
            case STREAM_CROSSING -> 0xff7fb2cc;
            case COZY_VILLAGE -> 0xffb8a684;
            case ANCIENT_RUINS -> 0xff7888a3;
        };
    }

    private static int zoneMidColor(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> 0xff79b57a;
            case DEEP_WOODLAND -> 0xff416e5a;
            case STREAM_CROSSING -> 0xff5b99a6;
            case COZY_VILLAGE -> 0xff9e9162;
            case ANCIENT_RUINS -> 0xff5a6f82;
        };
    }

    private static int zoneForestColor(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> 0xff579954;
            case DEEP_WOODLAND -> 0xff295439;
            case STREAM_CROSSING -> 0xff3b7f78;
            case COZY_VILLAGE -> 0xff7e863e;
            case ANCIENT_RUINS -> 0xff416069;
        };
    }

    private static int zoneGrassColor(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> 0xff74ba58;
            case DEEP_WOODLAND -> 0xff3d7845;
            case STREAM_CROSSING -> 0xff4ea688;
            case COZY_VILLAGE -> 0xff9ea848;
            case ANCIENT_RUINS -> 0xff58827c;
        };
    }

    private static int zoneEarthColor(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> 0xff966a46;
            case DEEP_WOODLAND -> 0xff5c4534;
            case STREAM_CROSSING -> 0xff8c8270;
            case COZY_VILLAGE -> 0xff9e6642;
            case ANCIENT_RUINS -> 0xff6b6c73;
        };
    }

    private static String zoneTreeTheme(AdventurePhysics.MapZone z, String fallbackWorldId) {
        // 나무 테마는 항상 현재 스테이지(월드) 고유의 계절·환경을 100% 따름!
        return fallbackWorldId;
    }

    private static String zoneDisplayName(AdventurePhysics.MapZone z) {
        return switch (z) {
            case FLOWER_MEADOW -> "초원 꽃밭";
            case DEEP_WOODLAND -> "울창한 숲길";
            case STREAM_CROSSING -> "시냇가 나무다리";
            case COZY_VILLAGE -> "아늑한 마을";
            case ANCIENT_RUINS -> "고대 이끼 유적";
        };
    }

    private void drawZoneArrivalBanner(Canvas canvas, int w, int h) {
        long remain = zoneBannerUntilMs - System.currentTimeMillis();
        if (remain <= 0L) return;
        float alpha = remain > 3200L
                ? Math.min(1f, (3800L - remain) / 500f)
                : Math.min(1f, remain / 700f);
        if (alpha <= 0.02f) return;

        textPaint.setTextSize(dp(11.5f));
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        float tw = textPaint.measureText(zoneBannerLabel);
        float bw = tw + dp(20);
        float bh = dp(24);
        float bx = w - bw - dp(14);
        float by = h - bh - dp(12);
        zoneBannerRect.set(bx, by, bx + bw, by + bh);

        fillPaint.setColor((Math.round(188f * alpha) << 24) | 0x261a14);
        canvas.drawRoundRect(zoneBannerRect, dp(12), dp(12), fillPaint);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1f));
        strokePaint.setColor((Math.round(170f * alpha) << 24) | 0xf7c95c);
        canvas.drawRoundRect(zoneBannerRect, dp(12), dp(12), strokePaint);
        textPaint.setColor((Math.round(255f * alpha) << 24) | 0xfff7e8);
        canvas.drawText(zoneBannerLabel, zoneBannerRect.centerX(), zoneBannerRect.centerY() + dp(4f), textPaint);
    }

    /** ⑥ 실시간 결제 시 영수증 낙하산 & 입금/환불 시 황금 동전 비 렌더링. */
    private void drawLedgerSkyDrops(Canvas canvas, int w, int h, int px) {
        int scale = Math.max(2, Math.round(dp(2.5f)));
        if (activeReceiptDrop.active) {
            float p = Math.max(0f, Math.min(1f, activeReceiptDrop.progress));
            float startY = h * 0.14f;
            float targetY = catDrawY > 0f ? catDrawY - dp(10) : h * 0.56f;
            float curY = startY + (targetY - startY) * p;
            float sway = (float) Math.sin(p * Math.PI * 3.0) * dp(18) * (1f - p * 0.5f);
            float cx = (catDrawW > 0f ? catDrawX + catDrawW * 0.5f : w * 0.34f) + sway;

            Bitmap para = PixelCatSprites.receiptParachute();
            float pw = para.getWidth() * scale;
            float ph = para.getHeight() * scale;
            PixelCatSprites.drawPixelBitmap(canvas, para, cx - pw / 2f, curY - ph, scale, pixelPaint);

            if (!activeReceiptDrop.label.isEmpty()) {
                textPaint.setTextSize(dp(11.5f));
                textPaint.setFakeBoldText(true);
                textPaint.setTextAlign(Paint.Align.CENTER);
                float tw = textPaint.measureText(activeReceiptDrop.label);
                ledgerCardRect.set(cx - tw / 2f - dp(8), curY - ph - dp(22),
                        cx + tw / 2f + dp(8), curY - ph - dp(3));
                fillPaint.setColor(0xeefff9ec);
                canvas.drawRoundRect(ledgerCardRect, dp(8), dp(8), fillPaint);
                strokePaint.setStyle(Paint.Style.STROKE);
                strokePaint.setStrokeWidth(dp(1f));
                strokePaint.setColor(0xffc94c4c);
                canvas.drawRoundRect(ledgerCardRect, dp(8), dp(8), strokePaint);
                textPaint.setColor(0xffb43333);
                canvas.drawText(activeReceiptDrop.label, cx, ledgerCardRect.centerY() + dp(4f), textPaint);
            }
        }

        int frame = ((int) (timeSec * 6f)) & 1;
        Bitmap coin = PixelCatSprites.trailTreasure(0, frame);
        for (CoinDrop cd : coinRain) {
            if (!cd.active) continue;
            fillPaint.setColor(0x38ffe26a);
            canvas.drawCircle(cd.screenX, cd.screenY, dp(10), fillPaint);
            PixelCatSprites.drawPixelBitmap(canvas, coin,
                    cd.screenX - (coin.getWidth() * scale) / 2f,
                    cd.screenY - (coin.getHeight() * scale) / 2f, scale, pixelPaint);
        }

        // ⑤ 황금 보물섬 피버 타임 배지 표시
        if (treasureFeverSec > 0f) {
            String fText = String.format(java.util.Locale.KOREA, "황금 보물섬 피버 · %d초", (int) Math.ceil(treasureFeverSec));
            textPaint.setTextSize(dp(11f));
            textPaint.setFakeBoldText(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(fText);
            ledgerCardRect.set(dp(14), h - dp(36), dp(14) + tw + dp(20), h - dp(12));
            fillPaint.setColor(0xee332012);
            canvas.drawRoundRect(ledgerCardRect, dp(12), dp(12), fillPaint);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(1.2f));
            strokePaint.setColor(0xffffd659);
            canvas.drawRoundRect(ledgerCardRect, dp(12), dp(12), strokePaint);
            textPaint.setColor(0xffffe278);
            canvas.drawText(fText, ledgerCardRect.centerX(), ledgerCardRect.centerY() + dp(4f), textPaint);
        }
    }

    /** 중심과 좌우 주변 지형 고도를 확인해 높은 언덕(봉우리) 구간이면 오브젝트 배치를 금지. */
    private boolean isHighHillAt(float worldX, float cycleW, boolean tallProp) {
        if (terrain == null || terrain.points().isEmpty()) return false;
        List<TerrainEngine.DayPoint> points = terrain.points();
        float margin = dp(tallProp ? 22f : 16f);
        float hMid = sampleWorldHeight(points, worldX, cycleW);
        float hLeft = sampleWorldHeight(points, worldX - margin, cycleW);
        float hRight = sampleWorldHeight(points, worldX + margin, cycleW);
        float maxH = Math.max(hMid, Math.max(hLeft, hRight));
        return !AdventurePhysics.isObjectPlacementAllowed(maxH, tallProp);
    }

    /**
     * Smoothly maps any endless worldX coordinate onto the user's real monthly spending curve
     * using cyclic Gaussian smoothing so high-spend days rise into hikeable scenic hills with zero seams!
     */
    private float sampleWorldHeight(List<TerrainEngine.DayPoint> points, float worldX, float cycleW) {
        if (points == null || points.isEmpty()) return 0.20f;
        float mod = ((worldX % cycleW) + cycleW) % cycleW;
        float normX = mod / cycleW;

        float sum = 0f;
        float weightSum = 0f;
        float sigma2 = 0.085f * 0.085f * 2f;
        for (TerrainEngine.DayPoint pt : points) {
            float rawD = Math.abs(normX - pt.normalizedX());
            float d = Math.min(rawD, 1f - rawD); // Seamless cyclic wrap!
            float w = (float) Math.exp(-(d * d) / sigma2);
            float hVal = pt.future() ? 0.16f : pt.normalizedHeight();
            sum += hVal * w;
            weightSum += w;
        }
        float dataH = weightSum > 0.0001f ? (sum / weightSum) : 0.18f;
        float organicRoll = 0.068f * (float) Math.sin(normX * Math.PI * 4.0 + 0.5)
                + 0.036f * (float) Math.cos(normX * Math.PI * 2.0)
                + 0.018f * (float) Math.sin(normX * Math.PI * 8.0);
        return Math.max(0.12f, Math.min(0.84f, dataH + organicRoll));
    }

    private void drawAdventureTrailAndCharacters(Canvas canvas, int w, int h, int px,
                                                 TimeAtmosphere atmo, float sx, float sy) {
        List<TerrainEngine.DayPoint> points = terrain.points();
        if (points.isEmpty()) return;

        float cycleW = Math.max(w * 1.45f, dp(520));
        float topY = h * 0.44f + sy;
        float bottomY = h * 0.80f + sy;
        float spanY = Math.max(dp(60), bottomY - topY);
        lastCycleW = cycleW;
        lastSpanY = spanY;

        int grassBase = blendZoneColor(world.grassColor(), zoneGrassColor(prevZone), zoneGrassColor(currentZone));
        int earthBase = blendZoneColor(world.earthColor(), zoneEarthColor(prevZone), zoneEarthColor(currentZone));
        grassBase = WorkshopData.themeColor(AnimalCatalog.worldIndexOf(world.id()),"grass",grassBase);
        earthBase = WorkshopData.themeColor(AnimalCatalog.worldIndexOf(world.id()),"earth",earthBase);
        int grassColor = applyTint(grassBase, atmo, 0.50f);
        int grassTop = lighten(grassColor, 0.18f);
        int earthColor = applyTint(earthBase, atmo, 0.54f);
        int rockColor = darken(earthColor, 0.22f);

        float catScreenX = exploredDayIndex >= 0
                ? dp(16) + points.get(exploredDayIndex).normalizedX() * Math.max(dp(120), w - dp(32))
                : w * 0.34f;
        float baseWorldLeft = exploredDayIndex >= 0 ? 0f : (scrollWorldPx - catScreenX);

        // 1. Draw rich 8-bit pixel scenery props anchored on the hills BEHIND 씀냥이!
        float propStride = dp(76);
        int firstChunk = (int) Math.floor((baseWorldLeft - dp(90)) / propStride);
        int lastChunk = (int) Math.ceil((baseWorldLeft + w + dp(90)) / propStride);
        int propScale = Math.max(2, Math.round(dp(2.8f)));

        for (int chunk = firstChunk; chunk <= lastChunk; chunk++) {
            int hash = Math.abs(chunk * 73856093 ^ 19349663);
            float jitter = ((hash % 40) - 20) / 100f * propStride * 0.45f;
            float propWorldX = chunk * propStride + jitter;
            float propScreenX = exploredDayIndex >= 0
                    ? (propWorldX % Math.max(1f, w))
                    : (propWorldX - baseWorldLeft + sx);
            if (propScreenX < -dp(70) || propScreenX > w + dp(70)) continue;
            if (exploredDayIndex < 0 && (isNearObstacle(propWorldX, dp(34)) || isNearLandmark(propWorldX, dp(38)))) continue;

            float normH = sampleWorldHeight(points, propWorldX, cycleW);
            int kind = hash % 6;
            if (exploredDayIndex < 0) {
                switch (currentZone) {
                    case FLOWER_MEADOW -> {
                        if (kind == 0 || kind == 3 || kind == 4) kind = 5; // 꽃밭 구역: 화사한 들꽃 군락
                    }
                    case DEEP_WOODLAND -> {
                        if (kind == 5 || kind == 2) kind = 0; // 울창한 숲길: 웅장한 소나무 밀집
                    }
                    case COZY_VILLAGE -> {
                        if (kind == 0) kind = 1; // 아늑한 마을: 따뜻한 단풍·활엽수 중심
                    }
                    case ANCIENT_RUINS -> {
                        if (kind == 5) kind = 4; // 고대 유적: 석조/표지판 분위기
                    }
                    default -> { }
                }
            }
            boolean isTallTree = (kind == 0 || kind == 1);
            if (!AdventurePhysics.isObjectPlacementAllowed(normH, isTallTree)
                    || isHighHillAt(propWorldX, cycleW, isTallTree)) {
                continue; // 높은 언덕 구간에는 나무·바위·장식 오브젝트 배치 금지
            }
            float groundY = Math.round((bottomY - normH * spanY) / px) * px;
            String wid = world.id();
            boolean winterBiome = "snow_peak".equals(wid) || "aurora_range".equals(wid);
            if (kind == 0 || kind == 1) {
                if ("mushroom_valley".equals(wid) && (kind == 0 || (hash / 3) % 2 == 0)) {
                    Bitmap gm = PixelCatSprites.giantMushroom(hash % 2);
                    PixelCatSprites.drawPixelBitmap(canvas, gm,
                            propScreenX - (gm.getWidth() * propScale) / 2f,
                            groundY - gm.getHeight() * propScale + px * 2, propScale, pixelPaint);
                } else {
                    String treeTheme = zoneTreeTheme(currentZone, wid);
                    Bitmap tree = kind == 0 ? PixelCatSprites.pineTree(treeTheme) : PixelCatSprites.oakTree(treeTheme);
                    PixelCatSprites.drawPixelBitmap(canvas, tree,
                            propScreenX - (tree.getWidth() * propScale) / 2f,
                            groundY - tree.getHeight() * propScale + px * 2, propScale, pixelPaint);
                }
            } else if (kind == 2) {
                // ⑤ 이번 달 소비 TOP 카테고리 소품 자연스럽게 배치 (식당·카페 파라솔·리본 진열대·약초 화단)
                LedgerAdventureLogic.TopCategoryProp topProp = exploredDayIndex < 0
                        ? LedgerAdventureLogic.resolveTopCategoryProp(topCategory)
                        : LedgerAdventureLogic.TopCategoryProp.NONE;
                if (topProp != LedgerAdventureLogic.TopCategoryProp.NONE && (hash / 5) % 4 == 0) {
                    Bitmap catBmp = switch (topProp) {
                        case FOOD -> PixelCatSprites.foodStall();
                        case CAFE -> PixelCatSprites.cafeParasol();
                        case SHOPPING -> PixelCatSprites.giftDisplay();
                        default -> PixelCatSprites.herbGarden();
                    };
                    PixelCatSprites.drawPixelBitmap(canvas, catBmp,
                            propScreenX - (catBmp.getWidth() * propScale) / 2f,
                            groundY - catBmp.getHeight() * propScale + px * 2, propScale, pixelPaint);
                } else {
                    Bitmap bush = PixelCatSprites.bushForWorld(wid, (hash / 7) % 2 == 0);
                    PixelCatSprites.drawPixelBitmap(canvas, bush,
                            propScreenX - (bush.getWidth() * propScale) / 2f,
                            groundY - bush.getHeight() * propScale + px * 2, propScale, pixelPaint);
                }
            } else if (kind == 3) {
                if (winterBiome) {
                    Bitmap snowProp = PixelCatSprites.snowman();
                    PixelCatSprites.drawPixelBitmap(canvas, snowProp,
                            propScreenX - (snowProp.getWidth() * propScale) / 2f,
                            groundY - snowProp.getHeight() * propScale + px * 2, propScale, pixelPaint);
                } else if ("mushroom_valley".equals(wid)) {
                    Bitmap gm = PixelCatSprites.giantMushroom((hash / 7) % 2);
                    PixelCatSprites.drawPixelBitmap(canvas, gm,
                            propScreenX - (gm.getWidth() * propScale) / 2f,
                            groundY - gm.getHeight() * propScale + px * 2, propScale, pixelPaint);
                } else {
                    Bitmap shroom = PixelCatSprites.mushroom();
                    PixelCatSprites.drawPixelBitmap(canvas, shroom,
                            propScreenX - (shroom.getWidth() * propScale) / 2f,
                            groundY - shroom.getHeight() * propScale + px, propScale, pixelPaint);
                }
            } else if (kind == 4) {
                if (winterBiome) {
                    Bitmap crystal = PixelCatSprites.iceCrystal("aurora_range".equals(wid));
                    PixelCatSprites.drawPixelBitmap(canvas, crystal,
                            propScreenX - (crystal.getWidth() * propScale) / 2f,
                            groundY - crystal.getHeight() * propScale + px * 2, propScale, pixelPaint);
                } else {
                    Bitmap sign = PixelCatSprites.signpost();
                    PixelCatSprites.drawPixelBitmap(canvas, sign,
                            propScreenX - (sign.getWidth() * propScale) / 2f,
                            groundY - sign.getHeight() * propScale + px, propScale, pixelPaint);
                }
            } else {
                Bitmap flw = PixelCatSprites.wildflowerForWorld(wid, hash);
                PixelCatSprites.drawPixelBitmap(canvas, flw,
                        propScreenX - (flw.getWidth() * propScale) / 2f,
                        groundY - flw.getHeight() * propScale + px, propScale, pixelPaint);
            }
        }

        // 1.5. Draw diverse Map-Zone landmarks behind the trail (cottages, igloos, stone arches, lanterns, campfires)
        boolean nightLit = atmo.isNightMoon || atmo.starAlpha >= 0.35f;
        if (exploredDayIndex < 0) {
            int lmScale = propScale;
            boolean winterLandmark = "snow_peak".equals(world.id()) || "aurora_range".equals(world.id());
            for (int i = 0; i < activeLandmarks.size(); i++) {
                TrailLandmark lm = activeLandmarks.get(i);
                if (lm.kind == LandmarkKind.WOODEN_BRIDGE) continue;
                float lmScreenX = lm.worldX - baseWorldLeft + sx;
                if (lmScreenX < -dp(90) || lmScreenX > w + dp(90)) continue;
                float normH = sampleWorldHeight(points, lm.worldX, cycleW);
                if (!AdventurePhysics.isObjectPlacementAllowed(normH, true)) continue;
                float lmGroundY = bottomY - normH * spanY;
                switch (lm.kind) {
                    case COTTAGE -> {
                        Bitmap house = (winterLandmark && (lm.variant % 2 == 0))
                                ? PixelCatSprites.igloo(nightLit)
                                : PixelCatSprites.cottageForWorld(world.id(), nightLit);
                        float hw = house.getWidth() * lmScale;
                        float hh = house.getHeight() * lmScale;
                        if (nightLit) {
                            fillPaint.setColor(0x28ffe27a);
                            canvas.drawCircle(lmScreenX, lmGroundY - hh * 0.38f, dp(28), fillPaint);
                        }
                        PixelCatSprites.drawPixelBitmap(canvas, house, lmScreenX - hw / 2f, lmGroundY - hh + px * 2, lmScale, pixelPaint);
                    }
                    case STONE_ARCH -> {
                        Bitmap arch = PixelCatSprites.stoneArch(world.id());
                        float aw = arch.getWidth() * lmScale;
                        float ah = arch.getHeight() * lmScale;
                        PixelCatSprites.drawPixelBitmap(canvas, arch, lmScreenX - aw / 2f, lmGroundY - ah + px * 2, lmScale, pixelPaint);
                    }
                    case LANTERN -> {
                        Bitmap lamp = PixelCatSprites.trailLantern(nightLit);
                        float lw = lamp.getWidth() * lmScale;
                        float lh = lamp.getHeight() * lmScale;
                        if (nightLit) {
                            fillPaint.setColor(0x36ffd970);
                            canvas.drawCircle(lmScreenX, lmGroundY - lh * 0.72f, dp(22), fillPaint);
                        }
                        PixelCatSprites.drawPixelBitmap(canvas, lamp, lmScreenX - lw / 2f, lmGroundY - lh + px * 2, lmScale, pixelPaint);
                    }
                    case CAMPFIRE_SPOT -> {
                        Bitmap tent = PixelCatSprites.tent();
                        Bitmap fire = PixelCatSprites.campfire(((int) (timeSec * 5f)) & 1);
                        float tw = tent.getWidth() * lmScale;
                        float th = tent.getHeight() * lmScale;
                        PixelCatSprites.drawPixelBitmap(canvas, tent, lmScreenX - tw * 0.75f, lmGroundY - th + px * 2, lmScale, pixelPaint);
                        float fx = lmScreenX + tw * 0.25f;
                        fillPaint.setColor(nightLit ? 0x3effa94d : 0x22ffa94d);
                        canvas.drawCircle(fx, lmGroundY - dp(8), dp(22), fillPaint);
                        PixelCatSprites.drawPixelBitmap(canvas, fire, fx - (fire.getWidth() * lmScale) / 2f,
                                lmGroundY - fire.getHeight() * lmScale + px * 2, lmScale, pixelPaint);
                    }
                    case REST_SPOT -> {
                        // 고양이가 올라가 10초간 웅크려 잠자는 아늑한 방석·나무벤치 휴식 오브젝트
                        Bitmap restBmp = PixelCatSprites.restSpot(lm.variant);
                        int rScale = propScale;
                        float rw = restBmp.getWidth() * rScale;
                        float rh = restBmp.getHeight() * rScale;
                        fillPaint.setColor(0x361e1410);
                        canvas.drawRect(lmScreenX - rw * 0.46f, lmGroundY - px * 0.6f,
                                lmScreenX + rw * 0.46f, lmGroundY + px, fillPaint);
                        PixelCatSprites.drawPixelBitmap(canvas, restBmp, lmScreenX - rw / 2f,
                                lmGroundY - rh + px * 2, rScale, pixelPaint);
                    }
                    default -> { }
                }
            }
        }

        // 1.7. 들판·산길 지면을 따라 풍성하게 배치되는 흔들리는 풀 오브젝트!
        float grassStride = dp(26);
        int firstGrass = (int) Math.floor((baseWorldLeft - dp(30)) / grassStride);
        int lastGrass = (int) Math.ceil((baseWorldLeft + w + dp(30)) / grassStride);
        int gScale = propScale;
        for (int gc = firstGrass; gc <= lastGrass; gc++) {
            int gHash = Math.abs(gc * 265443576 ^ 97531);
            if (gHash % 4 == 0) continue; // 약 75% 밀도로 자연스럽게 군집 배치
            float gWorldX = gc * grassStride + ((gHash % 14) - 7) * dp(1);
            if (exploredDayIndex < 0 && (findPitAt(gWorldX) != null || findBridgeAt(gWorldX) != null)) continue;
            float gScreenX = exploredDayIndex >= 0
                    ? (gWorldX % Math.max(1f, w))
                    : (gWorldX - baseWorldLeft + sx);
            if (gScreenX < -dp(25) || gScreenX > w + dp(25)) continue;
            float gNormH = sampleWorldHeight(points, gWorldX, cycleW);
            if (!AdventurePhysics.isObjectPlacementAllowed(gNormH, false)) continue;
            float gGroundY = bottomY - gNormH * spanY;
            float gSway = minimalMode ? 0f : (float) Math.sin(timeSec * 2.4f + gc * 0.7f) * px * 0.6f;
            Bitmap tuft = PixelCatSprites.grassTuft(gHash % 3, world.id());
            PixelCatSprites.drawPixelBitmap(canvas, tuft,
                    gScreenX - (tuft.getWidth() * gScale) / 2f + gSway,
                    gGroundY - tuft.getHeight() * gScale + px * 2, gScale, pixelPaint);
        }

        // 2. Draw crisp stepped 8-bit spending mountain terrain (with shallow concave dips & brooks in adventure mode)
        int colStep = Math.max(px * 2, 4);
        int startCol = Math.round(-dp(24));
        int endCol = Math.round(w + dp(24));
        boolean winterIce = "snow_peak".equals(world.id()) || "aurora_range".equals(world.id());
        int brookColor = applyTint(WorkshopData.themeColor(AnimalCatalog.worldIndexOf(world.id()),"water",winterIce ? 0xff9ad9f5 : 0xff4da2d1), atmo, 0.38f);
        int brookDeep = darken(brookColor, 0.22f);
        int bridgeWood = applyTint(winterIce ? 0xff7c6e68 : 0xff8c5e3c, atmo, 0.42f);
        int bridgeLight = winterIce ? 0xffeef7fc : lighten(bridgeWood, 0.22f);
        int bridgeDark = darken(bridgeWood, 0.35f);

        for (int x = startCol; x < endCol; x += colStep) {
            float worldX = exploredDayIndex >= 0
                    ? ((x - dp(16)) / Math.max(dp(120), w - dp(32))) * cycleW
                    : (baseWorldLeft + x - sx);
            float normH = sampleWorldHeight(points, worldX, cycleW);
            int surfaceY = Math.round((bottomY - normH * spanY) / px) * px;

            // 시냇가 나무다리 구역: 아래로 완만히 흐르는 반짝이는 시냇물 + 위쪽 나무다리 상판
            TrailLandmark bridge = exploredDayIndex < 0 ? findBridgeAt(worldX) : null;
            if (bridge != null) {
                float bHalfW = dp(bridge.widthDp * 0.5f);
                float normD = (worldX - bridge.worldX) / Math.max(1f, bHalfW);
                float bedDip = AdventurePhysics.shallowDipDepthPx(normD, px * 7.5f);
                int bedY = Math.round((bottomY - normH * spanY + bedDip) / px) * px;
                int waterTop = surfaceY + px * 3;
                if (waterTop < bedY) {
                    fillPaint.setColor(brookColor);
                    canvas.drawRect(x, waterTop, x + colStep, bedY, fillPaint);
                    fillPaint.setColor(brookDeep);
                    canvas.drawRect(x, Math.max(waterTop, bedY - px * 2), x + colStep, bedY, fillPaint);
                    int waveKey = Math.abs(Math.round(worldX / colStep) + (int) (timeSec * 5f));
                    if (waveKey % 3 == 0) {
                        fillPaint.setColor(0xbbeaf8ff);
                        canvas.drawRect(x, waterTop, x + colStep, waterTop + px, fillPaint);
                    }
                }
                fillPaint.setColor(darken(earthColor, 0.16f));
                canvas.drawRect(x, bedY, x + colStep, bedY + px * 3, fillPaint);
                fillPaint.setColor(earthColor);
                canvas.drawRect(x, bedY + px * 3, x + colStep, h, fillPaint);

                // 다리 나무 상판 및 난간 기둥
                int archLift = Math.round(AdventurePhysics.shallowDipDepthPx(normD, px * 2.2f));
                int deckY = surfaceY - archLift;
                fillPaint.setColor(bridgeLight);
                canvas.drawRect(x, deckY, x + colStep, deckY + px, fillPaint);
                fillPaint.setColor(bridgeWood);
                canvas.drawRect(x, deckY + px, x + colStep, deckY + px * 3, fillPaint);
                fillPaint.setColor(bridgeDark);
                canvas.drawRect(x, deckY + px * 3, x + colStep, deckY + px * 4, fillPaint);
                // 난간 상단 레일 & 간격 기둥
                fillPaint.setColor(bridgeDark);
                canvas.drawRect(x, deckY - px * 4, x + colStep, deckY - px * 3, fillPaint);
                if (Math.abs(Math.round((worldX - bridge.worldX) / colStep)) % 3 == 0) {
                    fillPaint.setColor(bridgeWood);
                    canvas.drawRect(x + px / 2f, deckY - px * 4, x + px * 1.5f, deckY, fillPaint);
                }
                continue;
            }

            // 좀더 깊게 판 옴폭한 물웅덩이 (곡선형 바닥 유지 + 깊은 2단 물색 + 아래쪽 단단한 흙 지형!)
            TrailObstacle pit = exploredDayIndex < 0 ? findPitAt(worldX) : null;
            if (pit != null) {
                float halfW = dp(pit.widthDp * 0.5f);
                float normD = (worldX - pit.worldX) / Math.max(1f, halfW);
                float dipPx = AdventurePhysics.shallowDipDepthPx(normD, px * 9.5f);
                int dippedY = Math.round((bottomY - normH * spanY + dipPx) / px) * px;

                if (pit.hasPuddle && dipPx > px * 1.8f) {
                    int waterY = surfaceY + px * 2;
                    if (waterY < dippedY) {
                        fillPaint.setColor(brookColor);
                        canvas.drawRect(x, waterY, x + colStep, dippedY, fillPaint);
                        int deepStart = Math.max(waterY + px * 2, dippedY - px * 4);
                        if (deepStart < dippedY) {
                            fillPaint.setColor(brookDeep);
                            canvas.drawRect(x, deepStart, x + colStep, dippedY, fillPaint);
                        }
                        int shimmerKey = Math.abs(Math.round(worldX / colStep) + (int) (timeSec * 3.8f));
                        if (shimmerKey % 3 == 0) {
                            fillPaint.setColor(0xcceaf8ff);
                            canvas.drawRect(x, waterY, x + colStep, waterY + px, fillPaint);
                        }
                    }
                }
                fillPaint.setColor(darken(grassColor, 0.24f));
                canvas.drawRect(x, dippedY, x + colStep, dippedY + px * 2, fillPaint);
                fillPaint.setColor(darken(earthColor, 0.18f));
                canvas.drawRect(x, dippedY + px * 2, x + colStep, dippedY + px * 5, fillPaint);
                fillPaint.setColor(earthColor);
                canvas.drawRect(x, dippedY + px * 5, x + colStep, h, fillPaint);
                continue;
            }

            fillPaint.setColor(grassTop);
            canvas.drawRect(x, surfaceY, x + colStep, surfaceY + px * 2, fillPaint);
            fillPaint.setColor(grassColor);
            canvas.drawRect(x, surfaceY + px * 2, x + colStep, surfaceY + px * 6, fillPaint);
            fillPaint.setColor(earthColor);
            canvas.drawRect(x, surfaceY + px * 6, x + colStep, h, fillPaint);
            int pebbleKey = Math.abs(Math.round(worldX / colStep));
            // 스테이지별 지면 표면 디테일 (벚꽃 잎·가을 낙엽·설산 눈결·구름 테두리)
            if ("sakura_hill".equals(world.id()) && pebbleKey % 4 == 0) {
                fillPaint.setColor(0xffffc2d6);
                canvas.drawRect(x, surfaceY, x + colStep, surfaceY + px, fillPaint);
            } else if ("autumn_mountain".equals(world.id()) && pebbleKey % 3 == 0) {
                fillPaint.setColor(pebbleKey % 2 == 0 ? 0xffe85a35 : 0xffffcf54);
                canvas.drawRect(x, surfaceY, x + colStep, surfaceY + px, fillPaint);
            } else if ("cloud_summit".equals(world.id()) && pebbleKey % 2 == 0) {
                fillPaint.setColor(0xeeffffff);
                canvas.drawRect(x, surfaceY, x + colStep, surfaceY + px * 1.4f, fillPaint);
            } else if (winterIce && pebbleKey % 5 == 0) {
                fillPaint.setColor(0xffffffff);
                canvas.drawRect(x, surfaceY, x + colStep, surfaceY + px * 1.5f, fillPaint);
            }
            if (pebbleKey % 7 == 0 && surfaceY + px * 12 < h) {
                fillPaint.setColor(rockColor);
                canvas.drawRect(x + px, surfaceY + px * 10, x + colStep, surfaceY + px * 12, fillPaint);
            }
        }

        VisualGameData.drawObjects(canvas, AnimalCatalog.worldIndexOf(world.id()), cycleW, baseWorldLeft, sx, bottomY, spanY, points, fillPaint, getResources().getDisplayMetrics().density, this);
        WorkshopRenderer.weather(canvas, AnimalCatalog.worldIndexOf(world.id()), timeSec, getResources().getDisplayMetrics().density);

        // 2.2. Draw jumpable trail obstacles: tall boulders & wooden crates!
        if (exploredDayIndex < 0) {
            int obsScale = propScale;
            for (int i = 0; i < activeObstacles.size(); i++) {
                TrailObstacle obs = activeObstacles.get(i);
                if (obs.kind == AdventurePhysics.TrailObstacleKind.PIT) continue;
                float obsScreenX = obs.worldX - baseWorldLeft + sx;
                if (obsScreenX < -dp(60) || obsScreenX > w + dp(60)) continue;
                float normH = sampleWorldHeight(points, obs.worldX, cycleW);
                float obsGroundY = bottomY - normH * spanY;
                int animF = ((int) (timeSec * 4.2f)) & 1;
                Bitmap obsBmp;
                float extraBounce = 0f;
                if (obs.spendKind != null) {
                    // ① 실제 소비 카테고리 기반 지출 오브젝트 (밥그릇 · 커피 컵 요정 · 택배 상자 탑)
                    obsBmp = switch (obs.spendKind) {
                        case FOOD_BOWL -> PixelCatSprites.foodBowl(animF);
                        case COFFEE_CUP -> {
                            extraBounce = (float) Math.abs(Math.sin(timeSec * 4.5f + i)) * dp(3.5f);
                            yield PixelCatSprites.coffeeCup(animF);
                        }
                        case PARCEL_STACK -> PixelCatSprites.parcelStack();
                    };
                } else {
                    obsBmp = obs.kind == AdventurePhysics.TrailObstacleKind.BOULDER
                            ? PixelCatSprites.tallBoulder(world.id())
                            : PixelCatSprites.woodCrate();
                }
                float drawW = obsBmp.getWidth() * obsScale;
                float drawH = obsBmp.getHeight() * obsScale;
                fillPaint.setColor(0x3a1e1410);
                canvas.drawRect(obsScreenX - drawW * 0.48f, obsGroundY - px * 0.6f,
                        obsScreenX + drawW * 0.48f, obsGroundY + px * 1.1f, fillPaint);
                PixelCatSprites.drawPixelBitmap(canvas, obsBmp,
                        obsScreenX - drawW / 2f,
                        obsGroundY - drawH + px - extraBounce,
                        obsScale, pixelPaint);
            }
        }

        // 2.25. ① 이번 달 최대 지출 봉우리 경고 깃발 + ③ 충동구매 유혹 상인 + ④ 내 소비 이정표
        if (exploredDayIndex < 0) {
            // ① 최대 지출 봉우리 경고 깃발
            if (terrain.maxExpense() > 0L && terrain.peakDayIndex() >= 0 && terrain.peakDayIndex() < points.size()) {
                float peakNormX = points.get(terrain.peakDayIndex()).normalizedX();
                int baseCycle = (int) Math.floor(baseWorldLeft / cycleW);
                for (int cyc = baseCycle; cyc <= baseCycle + 1; cyc++) {
                    float peakWorldX = (cyc + peakNormX) * cycleW;
                    float peakScreenX = peakWorldX - baseWorldLeft + sx;
                    if (peakScreenX < -dp(50) || peakScreenX > w + dp(50)) continue;
                    float peakH = sampleWorldHeight(points, peakWorldX, cycleW);
                    float peakY = bottomY - peakH * spanY;
                    Bitmap flagBmp = PixelCatSprites.peakWarningFlag();
                    float fw = flagBmp.getWidth() * propScale;
                    float fh = flagBmp.getHeight() * propScale;
                    PixelCatSprites.drawPixelBitmap(canvas, flagBmp,
                            peakScreenX - fw * 0.25f, peakY - fh + px, propScale, pixelPaint);
                    String peakLabel = "⚡ " + LedgerAdventureLogic.formatBadgeAmount(terrain.maxExpense(), hideAmounts);
                    textPaint.setTextSize(dp(10f));
                    textPaint.setFakeBoldText(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float tw = textPaint.measureText(peakLabel);
                    ledgerCardRect.set(peakScreenX - tw / 2f - dp(6), peakY - fh - dp(16),
                            peakScreenX + tw / 2f + dp(6), peakY - fh - dp(1));
                    fillPaint.setColor(0xdd3b1c1c);
                    canvas.drawRoundRect(ledgerCardRect, dp(7), dp(7), fillPaint);
                    textPaint.setColor(0xffffde73);
                    canvas.drawText(peakLabel, peakScreenX, ledgerCardRect.centerY() + dp(3.5f), textPaint);
                }
            }

            // ④ 길 위 '내 소비 이정표' (탭하면 해당 거래 상세 열림!)
            if (activeSignpost.active && activeSignpost.tx != null) {
                float spScreenX = activeSignpost.worldX - baseWorldLeft + sx;
                if (spScreenX >= -dp(80) && spScreenX <= w + dp(80)) {
                    float spNormH = sampleWorldHeight(points, activeSignpost.worldX, cycleW);
                    float spGroundY = bottomY - spNormH * spanY;
                    Bitmap signBmp = PixelCatSprites.signpost();
                    float sw = signBmp.getWidth() * propScale;
                    float sh = signBmp.getHeight() * propScale;
                    PixelCatSprites.drawPixelBitmap(canvas, signBmp,
                            spScreenX - sw / 2f, spGroundY - sh + px, propScale, pixelPaint);

                    String mName = activeSignpost.tx.merchant == null ? "거래" : activeSignpost.tx.merchant.trim();
                    if (mName.length() > 7) mName = mName.substring(0, 7) + "…";
                    String signText = hideAmounts
                            ? "최근 기록 보기"
                            : mName + " · " + LedgerAdventureLogic.formatBadgeAmount(activeSignpost.tx.amount, false);
                    textPaint.setTextSize(dp(10.5f));
                    textPaint.setFakeBoldText(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float tw = textPaint.measureText(signText);
                    float cardTop = spGroundY - sh - dp(40);
                    ledgerCardRect.set(spScreenX - tw / 2f - dp(8), cardTop,
                            spScreenX + tw / 2f + dp(8), cardTop + dp(20));
                    fillPaint.setColor(0xeefdf6e5);
                    canvas.drawRoundRect(ledgerCardRect, dp(8), dp(8), fillPaint);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(1f));
                    strokePaint.setColor(0xff9c7148);
                    canvas.drawRoundRect(ledgerCardRect, dp(8), dp(8), strokePaint);
                    textPaint.setColor(0xff382419);
                    canvas.drawText(signText, spScreenX, ledgerCardRect.centerY() + dp(3.5f), textPaint);

                    activeSignpost.drawLeft = Math.min(spScreenX - sw / 2f, ledgerCardRect.left);
                    activeSignpost.drawTop = ledgerCardRect.top;
                    activeSignpost.drawW = Math.max(sw, ledgerCardRect.width());
                    activeSignpost.drawH = spGroundY - ledgerCardRect.top;
                } else {
                    activeSignpost.drawW = 0f;
                }
            } else {
                activeSignpost.drawW = 0f;
            }

            // ③ 충동구매 유혹 상인 (탭해서 참기 성공 -> +3 코인 · +5 XP!)
            if (activeMerchant.active && !activeMerchant.rejected) {
                float mScreenX = activeMerchant.worldX - baseWorldLeft + sx;
                if (mScreenX >= -dp(90) && mScreenX <= w + dp(90)) {
                    float mNormH = sampleWorldHeight(points, activeMerchant.worldX, cycleW);
                    float mGroundY = bottomY - mNormH * spanY;
                    int mFrame = ((int) (timeSec * 3.6f)) & 1;
                    Bitmap mBmp = PixelCatSprites.temptationMerchant(activeMerchant.variant, mFrame);
                    float mw = mBmp.getWidth() * propScale;
                    float mh = mBmp.getHeight() * propScale;
                    fillPaint.setColor(0x381e1410);
                    canvas.drawRect(mScreenX - mw * 0.42f, mGroundY - px * 0.6f,
                            mScreenX + mw * 0.42f, mGroundY + px, fillPaint);
                    PixelCatSprites.drawPixelBitmap(canvas, mBmp,
                            mScreenX - mw / 2f, mGroundY - mh + px, propScale, pixelPaint);

                    String line1 = activeMerchant.headline;
                    String line2 = "탭해서 절약 방어! (+3●)";
                    textPaint.setTextSize(dp(10.5f));
                    textPaint.setFakeBoldText(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    float bw = Math.max(textPaint.measureText(line1), textPaint.measureText(line2)) + dp(16);
                    float bh = dp(33);
                    float bx = Math.max(dp(10), Math.min(w - bw - dp(10), mScreenX - bw / 2f));
                    float bob = (float) Math.sin(timeSec * 4.5f) * dp(2.5f);
                    float by = mGroundY - mh - bh - dp(6) + bob;
                    ledgerCardRect.set(bx, by, bx + bw, by + bh);

                    fillPaint.setColor(0xf22b1b16);
                    canvas.drawRoundRect(ledgerCardRect, dp(10), dp(10), fillPaint);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(1.2f));
                    strokePaint.setColor(0xfff7c95c);
                    canvas.drawRoundRect(ledgerCardRect, dp(10), dp(10), strokePaint);
                    textPaint.setColor(0xfffff7ea);
                    canvas.drawText(line1, ledgerCardRect.centerX(), by + dp(13.5f), textPaint);
                    textPaint.setColor(0xfff7c95c);
                    textPaint.setTextSize(dp(9.8f));
                    canvas.drawText(line2, ledgerCardRect.centerX(), by + dp(26.5f), textPaint);

                    activeMerchant.drawLeft = mScreenX - mw / 2f;
                    activeMerchant.drawTop = mGroundY - mh;
                    activeMerchant.drawW = mw;
                    activeMerchant.drawH = mh;
                    activeMerchant.bubbleLeft = bx;
                    activeMerchant.bubbleTop = by;
                    activeMerchant.bubbleW = bw;
                    activeMerchant.bubbleH = bh;
                } else {
                    activeMerchant.drawW = 0f;
                    activeMerchant.bubbleW = 0f;
                }
            } else {
                activeMerchant.drawW = 0f;
                activeMerchant.bubbleW = 0f;
            }

            // ② 무지출·여유 상태: 거지 키우기 뒤를 쫄랑쫄랑 따라오는 황금 돼지저금통! (탭하면 설명 + 반짝 점프)
            LedgerAdventureLogic.SpendAuraMode aura = LedgerAdventureLogic.resolveSpendAura(terrain.metrics());
            if (aura == LedgerAdventureLogic.SpendAuraMode.PIGGY_BUDDY) {
                boolean hasSquad = combatSnap != null && !combatSnap.squad().isEmpty();
                float piggyWorldX = scrollWorldPx - dp(hasSquad ? 114f : 48f);
                float piggyScreenX = piggyWorldX - baseWorldLeft + sx;
                float pH = sampleWorldHeight(points, piggyWorldX, cycleW);
                float pGroundY = bottomY - pH * spanY;
                float pBack = -sampleWorldHeight(points, piggyWorldX - dp(10), cycleW) * spanY;
                float pFront = -sampleWorldHeight(points, piggyWorldX + dp(10), cycleW) * spanY;
                float pDeg = AdventurePhysics.computeClampedTiltDeg(pBack, pFront, dp(20));
                int pFrame = ((int) Math.floor(piggyAnimPhase)) & 1;
                Bitmap pigBmp = PixelCatSprites.piggyBank(pFrame);
                float pw = pigBmp.getWidth() * propScale;
                float ph = pigBmp.getHeight() * propScale;
                float hopLift = piggyHopTimer > 0f
                        ? (float) Math.sin((piggyHopTimer / 0.45f) * Math.PI) * dp(16) : 0f;
                float pigBob = (float) Math.abs(Math.sin(piggyAnimPhase * Math.PI)) * px * 0.9f + hopLift;

                fillPaint.setColor(0x321e1410);
                canvas.drawRect(piggyScreenX - pw * 0.4f, pGroundY - px * 0.6f,
                        piggyScreenX + pw * 0.4f, pGroundY + px * 0.9f, fillPaint);
                canvas.save();
                canvas.rotate(pDeg, piggyScreenX, pGroundY - pigBob);
                PixelCatSprites.drawPixelBitmap(canvas, pigBmp,
                        piggyScreenX - pw / 2f, pGroundY - ph - pigBob + px, propScale, true, pixelPaint);
                canvas.restore();

                // 등 위 동전 투입구 황금 반짝임 (저금통임을 직관적으로 표현!)
                float glint = 0.5f + 0.5f * (float) Math.sin(timeSec * 5.2f);
                fillPaint.setColor((Math.round(115f + 120f * glint) << 24) | 0xffe066);
                float gx = piggyScreenX;
                float gy = pGroundY - ph - pigBob - dp(3) - glint * dp(2);
                canvas.drawRect(gx - px * 0.7f, gy - px * 0.7f, gx + px * 0.7f, gy + px * 0.7f, fillPaint);

                piggyDrawLeft = piggyScreenX - pw / 2f;
                piggyDrawTop = pGroundY - ph - pigBob;
                piggyDrawW = pw;
                piggyDrawH = ph;

                if (piggyCoinPopTimer > 0f) {
                    float tPop = 1f - (piggyCoinPopTimer / 1.6f);
                    float cy = pGroundY - ph - dp(8) - tPop * dp(18);
                    textPaint.setTextSize(dp(10.5f));
                    textPaint.setFakeBoldText(true);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    textPaint.setColor((Math.round(255f * (1f - tPop)) << 24) | 0xffe066);
                    canvas.drawText("+1● 저금!", piggyScreenX, cy, textPaint);
                }
            } else {
                piggyDrawW = 0f;
            }

            // ② 동행 전투 동물(Lv.1~99: 1마리 / Lv.100+: 최대 2마리) 현실적 물리 공격 모션 렌더링!
            if (combatSnap != null && !combatSnap.squad().isEmpty()) {
                List<IdleDefenseEngine.SquadMember> squad = combatSnap.squad();
                int drawCap = Math.min(IdleDefenseEngine.SQUAD_SIZE, squad.size());
                for (int si = 0; si < drawCap; si++) {
                    IdleDefenseEngine.SquadMember m = squad.get(si);
                    float sWorldX = squadAnimatedWorldX(m, si);
                    float sScreenX = sWorldX - baseWorldLeft + sx;
                    float sH = sampleWorldHeight(points, sWorldX, cycleW);
                    float sGroundY = bottomY - sH * spanY;
                    AnimalCatalog.MotionKind sMk = m.species().motionKind();
                    float sRate = "HUMMINGBIRD".equals(m.species().id()) ? 22f : sMk.animRate;
                    int sFrame = ((int) Math.floor(timeSec * sRate + si)) & 1;
                    Bitmap sBmp = AnimalCatalog.sprite(m.species(), sFrame, m.shiny());
                    int sScale = Math.max(2, Math.round(AnimalCatalog.renderScale(m.species(), getResources().getDisplayMetrics().density) * 0.94f));
                    float sw = sBmp.getWidth() * sScale;
                    float sh = sBmp.getHeight() * sScale;
                    float lungeArc = (float) Math.sin(squadLunge[si] * Math.PI);
                    float attackTiltDeg = 0f;
                    float sLift;
                    if (m.species().isFlyer()) {
                        // 공중 새: 더 높은 하늘 순찰 고도(92/106dp)에서 공중 적의 고도까지 호쾌하게 급강하 다이빙!
                        float patrolLift = dp(92f + si * 14f);
                        float targetLift = dp(Math.max(72f, squadTargetLiftDp[si] + 6f));
                        sLift = patrolLift + (targetLift - patrolLift) * lungeArc;
                        attackTiltDeg = lungeArc * 24f;
                    } else if (m.species().shape() == AnimalCatalog.Shape.SPINY_HEDGEHOG) {
                        // 고슴도치: 구르기 회전 돌진!
                        sLift = lungeArc * dp(10f);
                        attackTiltDeg = squadLunge[si] * 360f;
                    } else if (m.role() == IdleDefenseEngine.CombatRole.MELEE) {
                        // 맹수/발톱/발굽: 포물선 도약 덮치기!
                        sLift = lungeArc * dp(20f);
                        attackTiltDeg = -lungeArc * 16f;
                    } else if (m.role() == IdleDefenseEngine.CombatRole.TANK) {
                        // 대형 탱커: 몸통 숙여 박치기 돌진!
                        sLift = lungeArc * dp(4f);
                        attackTiltDeg = lungeArc * 14f;
                    } else {
                        // 소형/서폿: 힘찬 폴짝 발차기·부리 쪼기!
                        sLift = lungeArc * dp(12f);
                        attackTiltDeg = -lungeArc * 10f;
                    }
                    AnimalCatalog.computeMotionTransform(m.species(), timeSec + si * 0.7f, sLift, 0f, !minimalMode, px, motionOut);
                    float totalLift = sLift + motionOut[3];

                    fillPaint.setColor(0x2e1e1410);
                    canvas.drawRect(sScreenX - sw * 0.34f, sGroundY - px * 0.6f,
                            sScreenX + sw * 0.34f, sGroundY + px * 0.7f, fillPaint);
                    boolean awakened = EpicRpgEngine.isAnimalAwakened(getContext(), m.species().id());
                    drawRarityAuraImpact(canvas, sScreenX, sGroundY - sh * 0.5f - totalLift,
                            Math.max(sw, sh) * 0.54f, m.species().rarity(), awakened, m.shiny(), timeSec + si * 1.1f);
                    canvas.save();
                    canvas.rotate(attackTiltDeg, sScreenX, sGroundY - sh * 0.5f - totalLift);
                    canvas.scale(motionOut[0], motionOut[1], sScreenX, sGroundY - totalLift);
                    PixelCatSprites.drawPixelBitmap(canvas, sBmp,
                            sScreenX - sw / 2f, sGroundY - sh - totalLift + px, sScale, false, pixelPaint);
                    if (awakened) {
                        // ⑥ ★6 신화 각성 동물 머리 위 빛나는 황금 픽셀 왕관 + 등급 보석!
                        float crY = sGroundY - sh - totalLift - dp(6f);
                        boolean isUniq = m.species().rarity() == AnimalCatalog.Rarity.UNIQUE;
                        boolean isMyth = m.species().isMythic();
                        fillPaint.setColor(isUniq ? 0xffd28eff : 0xfff8d55c);
                        canvas.drawRect(sScreenX - dp(6f), crY, sScreenX + dp(6f), crY + dp(4f), fillPaint);
                        canvas.drawRect(sScreenX - dp(6f), crY - dp(3f), sScreenX - dp(3.5f), crY, fillPaint);
                        canvas.drawRect(sScreenX - dp(1.5f), crY - dp(4f), sScreenX + dp(1.5f), crY, fillPaint);
                        canvas.drawRect(sScreenX + dp(3.5f), crY - dp(3f), sScreenX + dp(6f), crY, fillPaint);
                        fillPaint.setColor(isUniq ? 0xff8b2eff : (isMyth ? 0xfffff6a8 : 0xff6ee7ff));
                        canvas.drawRect(sScreenX - dp(1.2f), crY + dp(1f), sScreenX + dp(1.2f), crY + dp(3f), fillPaint);
                    }
                    canvas.restore();
                }
            }

            // ① 월드 10단계 고유 기믹 오브젝트 렌더링 (우체통·도토리표식·점프버섯·낙엽더미·구름발판)
            if (activeGimmick.active && !activeGimmick.triggered) {
                float gScreenX = activeGimmick.worldX - baseWorldLeft + sx;
                if (gScreenX >= -dp(70) && gScreenX <= w + dp(70)) {
                    float gNormH = sampleWorldHeight(points, activeGimmick.worldX, cycleW);
                    float gGroundY = bottomY - gNormH * spanY;
                    Bitmap gBmp = switch (activeGimmick.worldId) {
                        case "cheese_village" -> PixelCatSprites.mailbox();
                        case "mushroom_valley" -> PixelCatSprites.bounceMushroom();
                        case "autumn_mountain" -> PixelCatSprites.leafPile();
                        case "cloud_summit" -> PixelCatSprites.cloud(0xffffffff, 0xffeef6fc, 0xffc6daea);
                        default -> PixelCatSprites.trailTreasure(1, ((int) (timeSec * 4f)) & 1);
                    };
                    float gw = gBmp.getWidth() * propScale;
                    float gh = gBmp.getHeight() * propScale;
                    fillPaint.setColor(0x36ffe680);
                    canvas.drawCircle(gScreenX, gGroundY - gh * 0.45f, dp(16), fillPaint);
                    PixelCatSprites.drawPixelBitmap(canvas, gBmp,
                            gScreenX - gw / 2f, gGroundY - gh + px, propScale, pixelPaint);
                    activeGimmick.drawLeft = gScreenX - gw / 2f;
                    activeGimmick.drawTop = gGroundY - gh;
                    activeGimmick.drawW = gw;
                    activeGimmick.drawH = gh;
                } else {
                    activeGimmick.drawW = 0f;
                }
            } else {
                activeGimmick.drawW = 0f;
            }

            // ⑤ 길 위 보물지도 유리병 조각 렌더링 (탭하거나 지나가면 획득!)
            if (activeMapPiece.active) {
                float mpScreenX = activeMapPiece.worldX - baseWorldLeft + sx;
                if (mpScreenX >= -dp(40) && mpScreenX <= w + dp(40)) {
                    float mpNormH = sampleWorldHeight(points, activeMapPiece.worldX, cycleW);
                    float mpGroundY = bottomY - mpNormH * spanY;
                    float hover = (float) Math.sin(timeSec * 4.5f) * dp(4);
                    Bitmap mb = PixelCatSprites.mapBottle();
                    float mw = mb.getWidth() * propScale;
                    float mh = mb.getHeight() * propScale;
                    fillPaint.setColor(0x448ce8ff);
                    canvas.drawCircle(mpScreenX, mpGroundY - mh * 0.5f - dp(4) + hover, dp(15), fillPaint);
                    PixelCatSprites.drawPixelBitmap(canvas, mb,
                            mpScreenX - mw / 2f, mpGroundY - mh - dp(4) + hover, propScale, pixelPaint);
                    activeMapPiece.drawLeft = mpScreenX - mw / 2f;
                    activeMapPiece.drawTop = mpGroundY - mh - dp(4) + hover;
                    activeMapPiece.drawW = mw;
                    activeMapPiece.drawH = mh;
                } else {
                    activeMapPiece.drawW = 0f;
                }
            } else {
                activeMapPiece.drawW = 0f;
            }
        }

        // 2.3. Draw sparkling collectible trail treasures (golden coin / ruby berry)
        if (exploredDayIndex < 0) {
            int trScale = propScale;
            int trFrame = ((int) (timeSec * 4.5f)) & 1;
            for (int i = 0; i < activeTreasures.size(); i++) {
                TrailTreasure tr = activeTreasures.get(i);
                if (tr.collected) continue;
                float trScreenX = tr.worldX - baseWorldLeft + sx;
                if (trScreenX < -dp(30) || trScreenX > w + dp(30)) continue;
                float normH = sampleWorldHeight(points, tr.worldX, cycleW);
                float trGroundY = bottomY - normH * spanY;
                float hover = (float) Math.sin(timeSec * 4.2f + i) * dp(3.5f);
                Bitmap trBmp = PixelCatSprites.trailTreasure(tr.variant, trFrame);
                float tw = trBmp.getWidth() * trScale;
                float th = trBmp.getHeight() * trScale;
                fillPaint.setColor(0x36ffe675);
                canvas.drawCircle(trScreenX, trGroundY - th * 0.5f - dp(4) + hover, dp(14), fillPaint);
                PixelCatSprites.drawPixelBitmap(canvas, trBmp,
                        trScreenX - tw / 2f, trGroundY - th - dp(4) + hover, trScale, pixelPaint);
            }
            // ④ 점프 콤보 러시용 공중 황금 코인·별사탕 렌더링 (화면 탭 점프로 캐치!)
            for (int i = 0; i < airCoins.length; i++) {
                AirCoin ac = airCoins[i];
                if (!ac.active) continue;
                float acX = ac.worldX - baseWorldLeft + sx;
                if (acX < -dp(30) || acX > w + dp(30)) continue;
                float acNormH = sampleWorldHeight(points, ac.worldX, cycleW);
                float acY = (bottomY - acNormH * spanY) - dp(ac.airHeightDp)
                        + (float) Math.sin(timeSec * 5.0f + i) * dp(3.5f);
                Bitmap acBmp = PixelCatSprites.trailTreasure(ac.variant, trFrame);
                float aw = acBmp.getWidth() * trScale;
                float ah = acBmp.getHeight() * trScale;
                fillPaint.setColor(ac.variant == 0 ? 0x44f8d55c : 0x44a6e3ff);
                canvas.drawCircle(acX, acY, dp(13), fillPaint);
                PixelCatSprites.drawPixelBitmap(canvas, acBmp, acX - aw / 2f, acY - ah / 2f, trScale, pixelPaint);
            }
        }

        // 2.4. 시냇가 다리 아래에서 폴짝 튀어 오르는 은빛 물고기 렌더링
        if (exploredDayIndex < 0 && brookFish.active && !minimalMode) {
            float fx = brookFish.worldX - baseWorldLeft + sx;
            float fNormH = sampleWorldHeight(points, brookFish.worldX, cycleW);
            float fy = (bottomY - fNormH * spanY) - brookFish.offsetY;
            int fScale = propScale;
            Bitmap fishBmp = PixelCatSprites.brookFish(((int) (timeSec * 8f)) & 1);
            float fishDeg = Math.max(-35f, Math.min(35f, -brookFish.vy / Math.max(1f, dp(6))));
            canvas.save();
            canvas.rotate(fishDeg, fx, fy);
            PixelCatSprites.drawPixelBitmap(canvas, fishBmp,
                    fx - (fishBmp.getWidth() * fScale) / 2f,
                    fy - (fishBmp.getHeight() * fScale) / 2f, fScale, pixelPaint);
            canvas.restore();
        }

        // 2.5. Draw tiny footstep dust, chimney smoke & golden treasure sparkles along the slope
        if (!minimalMode && exploredDayIndex < 0) {
            for (DustPuff p : dustPuffs) {
                if (!p.active) continue;
                float pScreenX = p.worldX - baseWorldLeft + sx;
                if (pScreenX < -dp(20) || pScreenX > w + dp(20)) continue;
                float pNormH = sampleWorldHeight(points, p.worldX, cycleW);
                float pGroundY = bottomY - pNormH * spanY;
                float t = Math.max(0f, Math.min(1f, p.age / Math.max(0.05f, p.life)));
                int alpha = Math.round((1f - t) * 185f);
                fillPaint.setColor((alpha << 24) | (p.rgb & 0xffffff));
                float sz = Math.max(px * 0.8f, p.sizePx * px * (0.65f + 0.45f * t));
                float py = pGroundY - p.offsetY - sz * 0.5f;
                canvas.drawRect(pScreenX - sz * 0.5f, py, pScreenX + sz * 0.5f, py + sz, fillPaint);
            }
        }

        // 3. Draw lively Animal Friends with varied movement behaviors & slope alignment!
        long nowMs = System.currentTimeMillis();
        boolean nearAnimalNow = nearAnimalThisFrame;
        if (exploredDayIndex < 0) {
            int emoteScale = propScale;
            boolean motionOn = !minimalMode && ValueAnimator.areAnimatorsEnabled();

            for (int i = 0; i < activeAnimals.size(); i++) {
                AnimalEncounter ani = activeAnimals.get(i);
                float aniScreenX = ani.worldX - baseWorldLeft + sx;
                if (aniScreenX < -dp(80) || aniScreenX > w + dp(80)) {
                    ani.drawW = 0f;
                    ani.drawH = 0f;
                    continue;
                }

                float normH = sampleWorldHeight(points, ani.worldX, cycleW);
                float aniGroundY = bottomY - normH * spanY;
                AnimalCatalog.Species drawSpecies = ani.species != null ? ani.species : AnimalCatalog.ALL.get(0);
                AnimalCatalog.MotionKind drawMk = drawSpecies.motionKind();
                int baseAniScale = AnimalCatalog.renderScale(drawSpecies, getResources().getDisplayMetrics().density);
                int aniScale = Math.max(2, Math.round(baseAniScale * Math.max(0.75f, Math.min(1.0f, ani.scaleBias))));

                int aniFrame;
                if (ani.behavior == AdventurePhysics.AnimalBehavior.FLY_SWOOP) {
                    float fRate = "HUMMINGBIRD".equals(drawSpecies.id()) ? 22f : drawMk.animRate;
                    aniFrame = ((int) (ani.animPhase * fRate)) % 2;
                } else if (ani.behavior == AdventurePhysics.AnimalBehavior.LEAP_SCAMPER) {
                    aniFrame = ani.airOffsetY > dp(3) ? 1 : 0;
                } else {
                    float rate = Math.abs(ani.vx) > dp(2) ? drawMk.animRate : Math.max(2.2f, drawMk.animRate * 0.45f);
                    aniFrame = ((int) (ani.animPhase * rate)) % 2;
                }

                Bitmap aniBmp = AnimalCatalog.sprite(drawSpecies, aniFrame, ani.shiny);
                boolean aniMoving = motionOn && (Math.abs(ani.vx) > dp(2) || ani.behavior == AdventurePhysics.AnimalBehavior.FLY_SWOOP);
                AnimalCatalog.computeMotionTransform(drawSpecies, ani.animPhase, ani.airOffsetY, ani.vy,
                        aniMoving, px, motionOut);
                float totalLift = ani.airOffsetY + (motionOn ? motionOut[3] : 0f);

                float drawW = aniBmp.getWidth() * aniScale;
                float drawH = aniBmp.getHeight() * aniScale;
                float aLeft = aniScreenX - drawW / 2f;
                float aTop = aniGroundY - drawH - totalLift;

                // Ground shadow shrinks & softens naturally as the animal jumps or flies
                float shadowScale = Math.max(0.32f, 1f - totalLift / Math.max(1f, dp(130)));
                int shadowAlpha = Math.round(52f * shadowScale);
                fillPaint.setColor((shadowAlpha << 24) | 0x1e1410);
                float shadowHalfW = drawW * 0.34f * shadowScale;
                canvas.save();
                if (ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP) {
                    canvas.rotate(ani.slopeDeg * 0.7f, aniScreenX, aniGroundY);
                }
                canvas.drawRect(aniScreenX - shadowHalfW, aniGroundY - px * 0.8f,
                        aniScreenX + shadowHalfW, aniGroundY + px * 0.9f, fillPaint);
                canvas.restore();

                boolean wildAwakened = EpicRpgEngine.isAnimalAwakened(getContext(), drawSpecies.id());
                drawRarityAuraImpact(canvas, aniScreenX, aTop + drawH * 0.5f,
                        Math.max(drawW, drawH) * 0.54f, drawSpecies.rarity(), wildAwakened, ani.shiny, timeSec + i * 1.3f);

                // Draw animal sprite with species-specific squash/stretch & roll motion along slope!
                canvas.save();
                float pivotY = aniGroundY - totalLift;
                canvas.rotate(ani.slopeDeg + (motionOn ? motionOut[2] : 0f), aniScreenX, pivotY);
                if (motionOn) {
                    canvas.scale(motionOut[0], motionOut[1], aniScreenX, pivotY);
                }
                PixelCatSprites.drawPixelBitmap(canvas, aniBmp, aLeft, aTop, aniScale, !ani.facingRight, pixelPaint);
                canvas.restore();

                ani.drawLeft = aLeft;
                ani.drawTop = aTop;
                ani.drawW = drawW;
                ani.drawH = drawH;

                if (nowMs < ani.emoteUntilMs) {
                    Bitmap bubble = PixelCatSprites.emoteBubble(ani.emote);
                    float floatY = (float) Math.sin(timeSec * 6f + i) * px;
                    PixelCatSprites.drawPixelBitmap(canvas, bubble,
                            aniScreenX - (bubble.getWidth() * emoteScale) / 2f,
                            aTop - bubble.getHeight() * emoteScale - px * 2 + floatY,
                            emoteScale, pixelPaint);
                }
            }
        }

        // 3.5. 유니크 이벤트: 3분간 짖으며 고양이를 따라다니는 작은 새끼 강아지 렌더링!
        if (exploredDayIndex < 0 && uniquePuppy.active) {
            float pxScreen = uniquePuppy.worldX - baseWorldLeft + sx;
            if (pxScreen >= -dp(70) && pxScreen <= w + dp(70)) {
                float pNormH = sampleWorldHeight(points, uniquePuppy.worldX, cycleW);
                float pGroundY = bottomY - pNormH * spanY;
                boolean barkingNow = nowMs < uniquePuppy.barkUntilMs;
                int pScale = propScale;
                int pFrame = ((int) (uniquePuppy.animPhase * (barkingNow ? 8.5f : 6.5f))) & 1;
                Bitmap pupBmp = PixelCatSprites.puppy(pFrame, barkingNow);
                float pupBob = (uniquePuppy.airOffsetY <= dp(1) && Math.abs(uniquePuppy.vx) > dp(2))
                        ? (float) Math.abs(Math.sin(uniquePuppy.animPhase * 9.0f)) * px * 1.1f : 0f;
                float pupLift = uniquePuppy.airOffsetY + pupBob;
                float pw = pupBmp.getWidth() * pScale;
                float ph = pupBmp.getHeight() * pScale;

                fillPaint.setColor(0x341e1410);
                canvas.drawRect(pxScreen - pScale * 4f, pGroundY - px * 0.7f,
                        pxScreen + pScale * 4f, pGroundY + px * 0.9f, fillPaint);

                canvas.save();
                canvas.rotate(uniquePuppy.slopeDeg, pxScreen, pGroundY - pupLift);
                PixelCatSprites.drawPixelBitmap(canvas, pupBmp, pxScreen - pw / 2f,
                        pGroundY - ph - pupLift, pScale, uniquePuppy.facingRight, pixelPaint);
                canvas.restore();

                if (barkingNow) {
                    int bScale = Math.max(2, Math.round(dp(2.1f)));
                    Bitmap barkBubble = PixelCatSprites.emoteBubble(PixelCatSprites.EmoteKind.BARK);
                    float bFloat = (float) Math.sin(timeSec * 8f) * px;
                    PixelCatSprites.drawPixelBitmap(canvas, barkBubble,
                            pxScreen - (barkBubble.getWidth() * bScale) / 2f,
                            pGroundY - ph - pupLift - barkBubble.getHeight() * bScale - px + bFloat,
                            bScale, pixelPaint);
                }
            }
        }

        // 4. Draw marching / hiking "씀주인공" with smooth slope pitch, climb & descend gait!
        float catWorldX = exploredDayIndex >= 0
                ? points.get(exploredDayIndex).normalizedX() * cycleW
                : scrollWorldPx;
        float hHere = sampleWorldHeight(points, catWorldX, cycleW);
        float catGroundY = bottomY - hHere * spanY;

        float displaySlopeDeg = smoothedSlopeDeg;
        if (exploredDayIndex >= 0 || minimalMode || !ValueAnimator.areAnimatorsEnabled()) {
            float pawSpan = dp(18);
            float yBack = -sampleWorldHeight(points, catWorldX - pawSpan * 0.55f, cycleW) * spanY;
            float yFront = -sampleWorldHeight(points, catWorldX + pawSpan * 0.55f, cycleW) * spanY;
            displaySlopeDeg = AdventurePhysics.computeClampedTiltDeg(yBack, yFront, pawSpan * 1.10f);
        }

        int catScale = Math.max(2, Math.round(dp(2.8f)));
        boolean sleepingNow = exploredDayIndex < 0 && nowMs < catSleepUntilMs;
        boolean isMoving = !minimalMode && ValueAnimator.areAnimatorsEnabled()
                && exploredDayIndex < 0 && nowMs >= petUntilMs && !sleepingNow
                && (nowMs >= restPauseUntilMs || catAirOffsetY > dp(1));
        boolean catExcited = nearAnimalNow || nowMs < greetUntilMs || playfulButterfly.active;
        PixelCatSprites.Pose pose = resolveCatPose(isMoving, catExcited);
        String hat = profile != null ? profile.equippedHat() : "";
        String scarf = profile != null ? profile.equippedScarf() : "";
        String pack = profile != null ? profile.equippedPack() : "";
        Bitmap sprite = PixelCatSprites.cat(pose, hat, scarf, pack);

        float hopOffset = 0f;
        float surgeOffsetX = 0f;
        float gaitRockDeg = 0f;
        boolean airborne = exploredDayIndex < 0 && catAirOffsetY > dp(1.5f);
        if (airborne) {
            hopOffset = catAirOffsetY;
            gaitRockDeg = Math.max(-18f, Math.min(14f, -catAirVy / Math.max(1f, dp(14))));
        } else if (isMoving && pose != PixelCatSprites.Pose.TIRED_0 && pose != PixelCatSprites.Pose.TIRED_1) {
            float phaseRad = (float) (catStridePhase * Math.PI);
            float bounce = Math.abs((float) Math.sin(phaseRad));
            if (slopeMotion == AdventurePhysics.SlopeMotion.UPHILL) {
                // 오르막: 앞발로 끌어올리며 묵직하게 딛는 리듬 + 살짝 앞으로 기울임
                hopOffset = bounce * px * 1.35f;
                surgeOffsetX = (float) Math.sin(phaseRad) * px * 0.55f;
                gaitRockDeg = -(float) Math.sin(phaseRad) * 2.4f;
            } else if (slopeMotion == AdventurePhysics.SlopeMotion.DOWNHILL) {
                // 내리막: 경쾌하고 탄력 있는 총총 걸음 + 부드러운 앞뒤 반동
                hopOffset = bounce * px * 2.15f;
                surgeOffsetX = (float) Math.cos(phaseRad) * px * 0.35f;
                gaitRockDeg = (float) Math.cos(phaseRad) * 2.1f;
            } else {
                float amp = (catExcited || pose == PixelCatSprites.Pose.HAPPY_0 || pose == PixelCatSprites.Pose.HAPPY_1)
                        ? 1.9f : 1.35f;
                hopOffset = bounce * px * amp;
                gaitRockDeg = (float) Math.sin(phaseRad) * 1.1f;
            }
        }
        float landDrop = airborne ? 0f : (catLandSquash * px * 0.9f);

        float drawCenterX = catScreenX + sx + surgeOffsetX;
        lastCatScreenX = drawCenterX;
        lastCatScreenY = catGroundY;
        float renderSlopeDeg = airborne ? gaitRockDeg : (displaySlopeDeg + gaitRockDeg);
        // 기울어질 때 발끝이 지면에 자연스럽게 밀착되도록 미세 보정
        float slopeSeatOffset = airborne ? 0f : (Math.abs(displaySlopeDeg) * 0.045f * px + landDrop);

        // Soft pixel shadow aligned to hillside slope (smoothly follows deeper concave dip too!)
        float shadowDip = 0f;
        TrailObstacle pitUnderCat = exploredDayIndex < 0 ? findPitAt(catWorldX) : null;
        if (pitUnderCat != null) {
            float halfW = dp(pitUnderCat.widthDp * 0.5f);
            float normD = (catWorldX - pitUnderCat.worldX) / Math.max(1f, halfW);
            shadowDip = AdventurePhysics.shallowDipDepthPx(normD, px * 9.5f);
        }
        float sleepSeatLift = sleepingNow ? dp(5.5f) : 0f;
        float catShadowScale = Math.max(0.35f, 1f - (hopOffset + shadowDip) / Math.max(1f, dp(115)));
        int shadowAlpha = Math.round(58f * catShadowScale);
        fillPaint.setColor((shadowAlpha << 24) | 0x1e1410);
        canvas.save();
        canvas.rotate(displaySlopeDeg, drawCenterX, catGroundY + shadowDip);
        canvas.drawRect(drawCenterX - catScale * 7f * catShadowScale, catGroundY + shadowDip - px,
                drawCenterX + catScale * 7f * catShadowScale, catGroundY + shadowDip + px, fillPaint);
        canvas.restore();

        // ⑨ 메가 로켓 피버 시 8비트 빨강·황금 로켓에 탑승해 공중 고속 질주!
        boolean onRocket = exploredDayIndex < 0 && megaFeverSec > 0f;
        float rocketLift = onRocket ? dp(26f) + (float) Math.sin(timeSec * 8f) * dp(4f) : 0f;
        // ⚔️ 거지 키우기 3단 콤보 물리 공격 모션 (1타 냥냥펀치 · 2타 공중 크로스 할퀴기 · 3타 360° 공중 회전 내려찍기!)
        float catDashArc = 0f;
        float catDashX = 0f;
        float catDashLift = 0f;
        float catAtkTilt = 0f;
        if (exploredDayIndex < 0 && catLunge > 0.01f && !onRocket && catKoTimer <= 0f) {
            float prog = 1f - catLunge; // 0(웅크림) -> 1(착지)
            float maxReach = catTargetWorldX > scrollWorldPx
                    ? Math.min(dp(50f), Math.max(dp(22f), catTargetWorldX - scrollWorldPx - dp(16f)))
                    : dp(26f);
            if (prog < 0.22f) {
                // 1단계: 웅크리며 뒤로 살짝 탄력 모으기!
                catDashX = -dp(5f) * (prog / 0.22f);
                catDashLift = 0f;
                catAtkTilt = 8f * (prog / 0.22f);
            } else {
                float strikeT = (prog - 0.22f) / 0.78f;
                catDashArc = (float) Math.sin(strikeT * Math.PI);
                catDashX = catDashArc * maxReach;
                if (catVisualComboStep == 2) {
                    // 3타 피니시: 높이 뛰어올라 공중에서 앞으로 360° 회전 내려찍기!
                    catDashLift = catDashArc * dp(28f);
                    catAtkTilt = strikeT * 360f;
                } else if (catVisualComboStep == 1) {
                    // 2타: 경쾌한 공중 대각선 크로스 할퀴기!
                    catDashLift = catDashArc * dp(16f);
                    catAtkTilt = -18f * catDashArc;
                } else {
                    // 1타: 낮고 빠른 냥냥 앞발 훅 펀치!
                    catDashLift = catDashArc * dp(7f);
                    catAtkTilt = -10f * catDashArc;
                }
            }
        }
        float left = drawCenterX + catDashX - (PixelCatSprites.WIDTH * catScale) / 2f;
        float top = catGroundY - (PixelCatSprites.FOOT_BASELINE_Y * catScale) - hopOffset - catDashLift - rocketLift - sleepSeatLift + slopeSeatOffset;
        // Rotate around foot baseline pivot so paws hug uphill & downhill slopes naturally!
        canvas.save();
        float pivotY = (catVisualComboStep == 2 && catDashArc > 0.05f)
                ? (top + (PixelCatSprites.HEIGHT * catScale) * 0.5f)
                : (catGroundY - hopOffset - catDashLift - rocketLift);
        canvas.rotate((onRocket ? -4f : (sleepingNow ? displaySlopeDeg * 0.4f : renderSlopeDeg)) + catAtkTilt,
                drawCenterX + catDashX, pivotY);
        if (catHitFlash > 0.08f) {
            fillPaint.setColor((Math.round(135f * catHitFlash) << 24) | 0xff3d4d);
            canvas.drawCircle(drawCenterX + catDashX, top + (PixelCatSprites.HEIGHT * catScale) * 0.5f, dp(24f), fillPaint);
        }
        if (onRocket) {
            Bitmap rkt = PixelCatSprites.catRocket(((int) (timeSec * 14f)) & 1);
            PixelCatSprites.drawPixelBitmap(canvas, rkt,
                    drawCenterX - (rkt.getWidth() * propScale) / 2f - dp(4),
                    top + (PixelCatSprites.FOOT_BASELINE_Y * catScale) - rkt.getHeight() * propScale + dp(6),
                    propScale, pixelPaint);
        }
        // ① W8 눈꽃 설산 기믹: 내리막길에서 나무 눈썰매 자동 장착 활강!
        if (exploredDayIndex < 0 && !sleepingNow && "snow_peak".equals(world.id())
                && slopeMotion == AdventurePhysics.SlopeMotion.DOWNHILL && catAirOffsetY <= dp(3)) {
            Bitmap sled = PixelCatSprites.woodSled();
            PixelCatSprites.drawPixelBitmap(canvas, sled,
                    drawCenterX - (sled.getWidth() * propScale) / 2f,
                    catGroundY - sled.getHeight() * propScale + px * 2, propScale, pixelPaint);
        }
        // 진화 스킨별 실시간 임팩트 오라·파티클 (치즈·턱시도·삼색·러시안블루·백호·황금 킹냥이!)
        if (!minimalMode) {
            String skinId = DopamineEngine.selectedSkinId(getContext());
            PixelCatSprites.drawSkinAura(canvas, skinId,
                    drawCenterX, top + (PixelCatSprites.HEIGHT * catScale) * 0.50f,
                    (PixelCatSprites.WIDTH * catScale) * 0.56f, timeSec, fillPaint);
        }
        // Always face RIGHT (flipX = true) while marching forward on the side-scrolling adventure!
        PixelCatSprites.drawPixelBitmap(canvas, sprite, left, top, catScale, true, pixelPaint);
        // ① W5 푸른 능선 기믹: 내리막·점프 시 나뭇잎 패러글라이더 활강!
        if (exploredDayIndex < 0 && !sleepingNow && "blue_ridge".equals(world.id())
                && (slopeMotion == AdventurePhysics.SlopeMotion.DOWNHILL || catAirOffsetY > dp(6))) {
            Bitmap glider = PixelCatSprites.leafGlider();
            PixelCatSprites.drawPixelBitmap(canvas, glider,
                    drawCenterX - (glider.getWidth() * propScale) / 2f,
                    top - glider.getHeight() * propScale + px * 2, propScale, pixelPaint);
        }
        canvas.restore();

        // 코앞에서 장난치고 머리 위에 착지하는 낮 나비 이벤트 렌더링
        if (exploredDayIndex < 0 && playfulButterfly.active && !minimalMode) {
            float pbx = playfulButterfly.worldX - baseWorldLeft + sx;
            float pbNormH = sampleWorldHeight(points, playfulButterfly.worldX, cycleW);
            float pby = (bottomY - pbNormH * spanY) - playfulButterfly.offsetY;
            int bfScale = Math.max(2, Math.round(dp(2.2f)));
            int bfFrame = (playfulButterfly.timer <= 2.4f && playfulButterfly.timer > 0.8f)
                    ? (((int) (timeSec * 3.5f)) & 1) : (((int) (timeSec * 11f)) & 1);
            Bitmap pbf = PixelCatSprites.butterfly(playfulButterfly.variant, bfFrame);
            PixelCatSprites.drawPixelBitmap(canvas, pbf, pbx - (pbf.getWidth() * bfScale) / 2f,
                    pby - (pbf.getHeight() * bfScale) / 2f, bfScale, false, pixelPaint);
        }

        // 밤길 앞을 밝혀주는 황금 반딧불이 길잡이 렌더링
        if (exploredDayIndex < 0 && guideFirefly.active && !minimalMode) {
            float gfx = guideFirefly.worldX - baseWorldLeft + sx;
            float gfNormH = sampleWorldHeight(points, guideFirefly.worldX, cycleW);
            float gfy = (bottomY - gfNormH * spanY) - guideFirefly.offsetY;
            float pulse = 0.7f + 0.3f * (float) Math.sin(timeSec * 5.5f);
            fillPaint.setColor((Math.round(62f * pulse) << 24) | 0xffe878);
            canvas.drawCircle(gfx, gfy, dp(16) * pulse, fillPaint);
            fillPaint.setColor((Math.round(150f * pulse) << 24) | 0xfff5a8);
            canvas.drawCircle(gfx, gfy, dp(7) * pulse, fillPaint);
            fillPaint.setColor(0xfffffce8);
            canvas.drawRect(gfx - px, gfy - px, gfx + px, gfy + px, fillPaint);
        }

        // Pop crisp 8-bit emote bubble above 씀냥이 when greeting a friend or being petted!
        if (nowMs < petUntilMs || nowMs < greetUntilMs || nearAnimalNow) {
            PixelCatSprites.EmoteKind catEmote = nowMs < petUntilMs ? PixelCatSprites.EmoteKind.HEART : activeCatEmote;
            Bitmap bubble = PixelCatSprites.emoteBubble(catEmote);
            int bScale = Math.max(2, Math.round(dp(2.4f)));
            float bob = (float) Math.sin(timeSec * 6.5f) * px;
            PixelCatSprites.drawPixelBitmap(canvas, bubble,
                    drawCenterX - (bubble.getWidth() * bScale) / 2f,
                    top - bubble.getHeight() * bScale - px + bob,
                    bScale, pixelPaint);
        }

        // ④ 점프 콤보 러시 팝업 배지!
        if (comboPopTimerSec > 0f && !comboPopText.isEmpty()) {
            float tPop = 1f - (comboPopTimerSec / 1.35f);
            float cy = top - dp(16) - tPop * dp(20);
            textPaint.setTextSize(dp(12.5f));
            textPaint.setFakeBoldText(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor((Math.round(255f * (1f - tPop * 0.7f)) << 24) | 0x2b1d16);
            canvas.drawText(comboPopText, drawCenterX + dp(1), cy + dp(1), textPaint);
            textPaint.setColor((Math.round(255f * (1f - tPop * 0.7f)) << 24) | (jumpComboCount >= 5 ? 0xffe066 : 0xb8f24d));
            canvas.drawText(comboPopText, drawCenterX, cy, textPaint);
        }

        catDrawX = left;
        catDrawY = top;
        catDrawW = PixelCatSprites.WIDTH * catScale;
        catDrawH = PixelCatSprites.HEIGHT * catScale;

        // ⚔️ 거지 키우기 RPG 픽셀 체력바 (HP Bar) 렌더링!
        if (!minimalMode && exploredDayIndex < 0 && combatSnap != null) {
            float hpBarW = dp(44);
            float hpBarH = dp(5.5f);
            float hpL = drawCenterX - hpBarW / 2f;
            float hpT = catGroundY + dp(4f);
            tooltipRect.set(hpL, hpT, hpL + hpBarW, hpT + hpBarH);
            fillPaint.setColor(0xee1c120e);
            canvas.drawRect(tooltipRect, fillPaint);
            float hpFrac = Math.max(0f, Math.min(1f, catCurrentHp / (float) Math.max(1, combatSnap.maxHp())));
            tooltipRect.set(hpL + dp(1.2f), hpT + dp(1.2f),
                    hpL + dp(1.2f) + (hpBarW - dp(2.4f)) * hpFrac, hpT + hpBarH - dp(1.2f));
            fillPaint.setColor(hpFrac > 0.5f ? 0xff4ad97a : (hpFrac > 0.25f ? 0xfff8cc46 : 0xffff4757));
            canvas.drawRect(tooltipRect, fillPaint);
            if (catKoTimer > 0f) {
                textPaint.setTextSize(dp(10f));
                textPaint.setFakeBoldText(true);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xffffd86b);
                canvas.drawText("Zzz 회복 " + Math.round(50f * (1f - catKoTimer / recoverySeconds())) + "% / 50%", drawCenterX, top - dp(8), textPaint);
            }
        }

        // 5. ⚔️ 횡스크롤 디펜스 충동소비 몬스터 · 현실 물리 타격 이펙트 · 데미지 숫자 렌더링!
        if (!minimalMode && exploredDayIndex < 0) {
            drawDefenseEntitiesOnTrail(canvas, w, h, px, points, cycleW, bottomY, spanY, baseWorldLeft, sx, propScale);
        }
    }

    private void drawDefenseEntitiesOnTrail(Canvas canvas, int w, int h, int px,
                                            List<TerrainEngine.DayPoint> points, float cycleW,
                                            float bottomY, float spanY, float baseWorldLeft, float sx, int propScale) {
        if (raidActive) return; // Keep paused stage enemies behind the dedicated raid encounter.
        // 1. 고디테일 충동소비 몬스터(지상/공중) & 스테이지별 초대형 30×28 보스!
        for (DefenseEnemy e : defEnemies) {
            if (!e.active) { e.drawW = 0f; continue; }
            float ex = e.worldX - baseWorldLeft + sx;
            if (ex < -dp(95) || ex > w + dp(95)) { e.drawW = 0f; continue; }
            float normH = sampleWorldHeight(points, e.worldX, cycleW);
            float eGroundY = bottomY - normH * spanY;
            // 고양이·소품·동물·잡몹·중간보스·최종보스 전체 1도트=2.8dp(MonsterArt 2x 정수 기준 1.40dp) 100% 통일! (믹셀 0%!)
            int eScale = Math.max(1, Math.round(dp(1.40f) * VisualGameData.monsterScale(e.boss ? "boss_"+e.bossWorldIdx : e.midBoss ? "mid_"+e.bossWorldIdx : "mob_"+e.bossWorldIdx+"_"+e.kind)));
            int eFrame = ((int) (e.animPhase * 5f)) & 3;
            if(e.customMonster != null) eScale = Math.max(1,Math.round(dp(1.40f)*(float)e.customMonster.optDouble("scale",1)));
            Bitmap eBmp = e.boss
                    ? MonsterSprites.boss(e.bossWorldIdx, eFrame)
                    : (e.midBoss ? MonsterSprites.midBoss(e.bossWorldIdx, eFrame) : MonsterSprites.mob(e.bossWorldIdx, e.kind, eFrame));
            if(e.customMonster != null) eBmp = WorkshopData.sprite(e.customMonster,eFrame);
            float ew = eBmp.getWidth() * eScale;
            float eh = eBmp.getHeight() * eScale;
            float hoverLift = dp(e.airLiftDp) + (e.aerial
                    ? (float) Math.sin(e.animPhase * 3.8f) * dp(6f)
                    : (float) Math.abs(Math.sin(e.animPhase * 5.2f)) * dp(2.5f));
            float eLeft = ex - ew / 2f;
            float eTop = eGroundY - eh - hoverLift + px;

            float shadowRatio = e.aerial ? 0.28f : 0.44f;
            fillPaint.setColor(e.aerial ? 0x241e1410 : 0x3e1e1410);
            canvas.drawRect(ex - ew * shadowRatio, eGroundY - px * 0.6f, ex + ew * shadowRatio, eGroundY + px, fillPaint);
            if (e.boss || e.midBoss) {
                // 초대형 보스 위압감 다크 크림슨 오라 + 전조 패링 링 / 그로기 별빛 연출!
                float bp = 0.90f + 0.10f * (float) Math.sin(timeSec * 5.5f);
                fillPaint.setColor(e.midBoss ? 0x36ffc85a : (bossTelegraphTimer > 0f ? 0x55ff2a3c : 0x34e03444));
                canvas.drawCircle(ex, eTop + eh * 0.52f, Math.max(ew, eh) * 0.58f * bp, fillPaint);
                if (bossTelegraphTimer > 0f) {
                    float ringFrac = Math.max(0.15f, bossTelegraphTimer / 1.65f);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(3.0f));
                    strokePaint.setColor(0xffffe26b);
                    canvas.drawCircle(ex, eTop + eh * 0.50f, Math.max(ew, eh) * (0.45f + 0.55f * ringFrac), strokePaint);
                } else if (bossGroggyTimer > 0f) {
                    for (int st = 0; st < 3; st++) {
                        float ang = timeSec * 6f + st * 2.09f;
                        float stX = ex + (float) Math.cos(ang) * dp(18f);
                        float stY = eTop - dp(18f) + (float) Math.sin(ang) * dp(5f);
                        fillPaint.setColor(0xffffe26b);
                        canvas.drawRect(stX - dp(2.5f), stY - dp(2.5f), stX + dp(2.5f), stY + dp(2.5f), fillPaint);
                    }
                }
            }
            // 종별·보스별 디테일 모션 변형 (호흡 스쿼시 · 전조 반동 · 그로기 비틀거림 · 공중 선회 · 피격 반동!)
            float eScaleX = 1f, eScaleY = 1f, eTiltDeg = 0f;
            if (e.boss || e.midBoss) {
                if (bossGroggyTimer > 0f && e.boss) {
                    eTiltDeg = (float) Math.sin(timeSec * 14f) * 11f;
                    eScaleX = 1.06f; eScaleY = 0.92f;
                } else if (bossTelegraphTimer > 0f && e.boss) {
                    float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 18f);
                    eTiltDeg = 10f * pulse; // 강공격 직전 뒤로 힘 모으기!
                    eScaleX = 1.08f + 0.06f * pulse;
                    eScaleY = 0.94f + 0.08f * pulse;
                } else {
                    float breath = (float) Math.sin(e.animPhase * 4.2f);
                    eScaleX = 1f + breath * 0.05f;
                    eScaleY = 1f - breath * 0.05f;
                    eTiltDeg = (float) Math.cos(e.animPhase * 2.8f) * 3.5f;
                }
            } else if (e.aerial) {
                eTiltDeg = (float) Math.sin(e.animPhase * 4.6f) * 12f;
                float flap = (float) Math.sin(e.animPhase * 9.5f);
                eScaleY = 1f + flap * 0.07f;
            } else {
                float hop = Math.abs((float) Math.sin(e.animPhase * (e.kind == 1 ? 6.5f : 5.0f)));
                eScaleX = 1f + (1f - hop) * 0.09f;
                eScaleY = 1f - (1f - hop) * 0.08f;
                eTiltDeg = (float) Math.sin(e.animPhase * 5.0f) * 6.5f;
            }
            if (e.hitFlash > 0.05f) {
                eTiltDeg += 15f * e.hitFlash;
                eScaleX *= (1f - 0.10f * e.hitFlash);
                eScaleY *= (1f + 0.12f * e.hitFlash);
                fillPaint.setColor((Math.round(165f * e.hitFlash) << 24) | 0xffffff);
                canvas.drawCircle(ex, eTop + eh * 0.5f, Math.max(ew, eh) * 0.54f, fillPaint);
            }
            canvas.save();
            canvas.rotate(eTiltDeg, ex, eTop + eh * 0.65f);
            canvas.scale(eScaleX, eScaleY, ex, eTop + eh);
            PixelCatSprites.drawPixelBitmap(canvas, eBmp, eLeft, eTop, eScale, pixelPaint);
            canvas.restore();

            // 몬스터·초대형 보스 머리 위 픽셀 HP 바 + 보스 제한시간!
            float barW = e.boss ? dp(94) : (e.midBoss ? dp(76) : dp(42));
            float barH = e.boss || e.midBoss ? dp(9) : dp(5.5f);
            float barL = ex - barW / 2f;
            float barT = eTop - dp(12);
            tooltipRect.set(barL, barT, barL + barW, barT + barH);
            fillPaint.setColor(0xee1c120e);
            canvas.drawRect(tooltipRect, fillPaint);
            float hpRatio = Math.max(0f, Math.min(1f, e.hp / (float) Math.max(1, e.maxHp)));
            tooltipRect.set(barL + dp(1.5f), barT + dp(1.5f), barL + dp(1.5f) + (barW - dp(3f)) * hpRatio, barT + barH - dp(1.5f));
            fillPaint.setColor(e.boss ? 0xffff3d4d : (e.midBoss ? 0xffffc85a : (e.aerial ? 0xff4ad4ff : 0xffe86b42)));
            canvas.drawRect(tooltipRect, fillPaint);
            if (e.boss || e.midBoss) {
                textPaint.setTextSize(dp(10.5f));
                textPaint.setFakeBoldText(true);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xff1e120b);
                String bossHdr = e.midBoss ? e.name : String.format(Locale.KOREA, "%s · %d초", e.name, Math.max(0, (int) Math.ceil(bossTimeLeftSec)));
                canvas.drawText(bossHdr, ex + dp(1), barT - dp(3), textPaint);
                textPaint.setColor(0xffffe26b);
                canvas.drawText(bossHdr, ex, barT - dp(4), textPaint);
            }

            e.drawLeft = eLeft;
            e.drawTop = eTop;
            e.drawW = ew;
            e.drawH = eh;
        }

        // 2. 종별 현실적 물리 타격 이펙트 렌더링 (미사일/광탄 0% · 발톱·이빨·흙먼지·깃털·혀채찍·도토리!)
        for (PhysicalStrikeFx fx : strikeFxPool) {
            if (!fx.active) continue;
            float t = Math.max(0f, Math.min(1f, fx.age / Math.max(0.05f, fx.life)));
            float fade = 1f - t;
            int alpha = Math.round(240f * fade);
            float txP = fx.targetWorldX - baseWorldLeft + sx;
            float tNormH = sampleWorldHeight(points, fx.targetWorldX, cycleW);
            float tyP = (bottomY - tNormH * spanY) - fx.targetLiftY;

            if (WorkshopRenderer.strike(canvas,txP,tyP,t,fx.color,getResources().getDisplayMetrics().density)) continue;

            switch (fx.style) {
                case PhysicalStrikeFx.RELIC_LIGHTNING -> {
                    float previousX = txP - dp(9f);
                    float previousY = tyP - dp(64f);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(3f));
                    strokePaint.setColor((alpha << 24) | (fx.color & 0xffffff));
                    for (int bolt = 1; bolt <= 6; bolt++) {
                        float nextX = txP + dp(bolt % 2 == 0 ? 7f : -7f);
                        float nextY = tyP - dp(64f) + dp(64f) * bolt / 6f;
                        canvas.drawLine(previousX, previousY, nextX, nextY, strokePaint);
                        previousX = nextX; previousY = nextY;
                    }
                }
                case PhysicalStrikeFx.CLAW_SWIPE, PhysicalStrikeFx.ENEMY_HIT -> {
                    // 선명한 3줄 사선 발톱 할퀴기 자국!
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(2.3f));
                    strokePaint.setColor((alpha << 24) | (fx.color & 0xffffff));
                    float span = dp(14f) * (0.4f + 0.6f * Math.min(1f, t * 2.2f));
                    for (int k = -1; k <= 1; k++) {
                        float ox = k * dp(5f);
                        float oy = k * dp(2.5f);
                        canvas.drawLine(txP - span + ox, tyP - span * 0.7f + oy,
                                txP + span + ox, tyP + span * 0.7f + oy, strokePaint);
                    }
                }
                case PhysicalStrikeFx.BITE_SNAP -> {
                    // 맹수 위·아래 송곳니 물어뜯기(V/^) 이펙트!
                    float gap = dp(10f) * Math.max(0.1f, 1f - t * 1.6f);
                    fillPaint.setColor((alpha << 24) | 0xffffff);
                    for (int k = -1; k <= 1; k++) {
                        float fxTooth = txP + k * dp(6f);
                        canvas.drawRect(fxTooth - dp(1.5f), tyP - gap - dp(5f), fxTooth + dp(1.5f), tyP - gap, fillPaint);
                        canvas.drawRect(fxTooth - dp(1.5f), tyP + gap, fxTooth + dp(1.5f), tyP + gap + dp(5f), fillPaint);
                    }
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(1.8f));
                    strokePaint.setColor((alpha << 24) | (fx.accentColor & 0xffffff));
                    canvas.drawLine(txP - dp(12f), tyP, txP + dp(12f), tyP, strokePaint);
                }
                case PhysicalStrikeFx.RAM_STOMP -> {
                    // 대형 탱커 몸통박치기 & 발구르기 흙먼지 + 지면 균열!
                    float spread = dp(6f + t * 24f);
                    fillPaint.setColor((alpha << 24) | 0x9c7b56);
                    canvas.drawRect(txP - spread, tyP + dp(6f) - dp(4f) * fade, txP - spread + dp(6f), tyP + dp(11f), fillPaint);
                    canvas.drawRect(txP + spread - dp(6f), tyP + dp(6f) - dp(4f) * fade, txP + spread, tyP + dp(11f), fillPaint);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(2f));
                    strokePaint.setColor((alpha << 24) | 0x523b26);
                    canvas.drawLine(txP - spread * 0.9f, tyP + dp(11f), txP + spread * 0.9f, tyP + dp(11f), strokePaint);
                    canvas.drawLine(txP, tyP + dp(11f), txP - dp(6f), tyP + dp(16f), strokePaint);
                }
                case PhysicalStrikeFx.TALON_PECK -> {
                    // 공중 새 급강하 발톱 채기 + 새 고유의 픽셀 깃털 4장 흩날림!
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(2.2f));
                    strokePaint.setColor((alpha << 24) | 0xfff5d6);
                    canvas.drawLine(txP - dp(12f), tyP - dp(12f), txP + dp(10f), tyP + dp(8f), strokePaint);
                    canvas.drawLine(txP - dp(5f), tyP - dp(14f), txP + dp(14f), tyP + dp(4f), strokePaint);
                    for (int f = 0; f < 4; f++) {
                        float ang = f * 1.57f + t * 2.4f;
                        float fxP = txP + (float) Math.cos(ang) * dp(6f + t * 18f);
                        float fyP = tyP + (float) Math.sin(ang) * dp(5f + t * 12f) + t * dp(8f);
                        fillPaint.setColor((alpha << 24) | ((f % 2 == 0 ? fx.color : fx.accentColor) & 0xffffff));
                        canvas.drawRect(fxP - dp(2.5f), fyP - dp(1.2f), fxP + dp(2.5f), fyP + dp(1.2f), fillPaint);
                    }
                }
                case PhysicalStrikeFx.TONGUE_WHIP -> {
                    // 개구리·도마뱀 핑크 혀/꼬리 채찍 직선 타격 후 수축!
                    float sxP = fx.startWorldX - baseWorldLeft + sx;
                    float sNormH = sampleWorldHeight(points, fx.startWorldX, cycleW);
                    float syP = (bottomY - sNormH * spanY) - fx.startLiftY;
                    float reach = (float) Math.sin(t * Math.PI);
                    float tipX = sxP + (txP - sxP) * reach;
                    float tipY = syP + (tyP - syP) * reach;
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(3.0f));
                    strokePaint.setColor((alpha << 24) | 0xf27a96);
                    canvas.drawLine(sxP, syP, tipX, tipY, strokePaint);
                    fillPaint.setColor((alpha << 24) | 0xff9eb5);
                    canvas.drawCircle(tipX, tipY, dp(3.5f), fillPaint);
                }
                case PhysicalStrikeFx.ACORN_TOSS -> {
                    // 다람쥐 현실적인 갈색 픽셀 도토리 포물선 투척 (빛나는 미사일 X!)
                    float sxP = fx.startWorldX - baseWorldLeft + sx;
                    float wx = fx.startWorldX + (fx.targetWorldX - fx.startWorldX) * t;
                    float axP = wx - baseWorldLeft + sx;
                    float aNormH = sampleWorldHeight(points, wx, cycleW);
                    float arc = (float) Math.sin(t * Math.PI) * dp(22f);
                    float ayP = (bottomY - aNormH * spanY) - (fx.startLiftY + (fx.targetLiftY - fx.startLiftY) * t) - arc;
                    fillPaint.setColor(0xff7a4d28);
                    canvas.drawRect(axP - dp(3f), ayP - dp(3f), axP + dp(3f), ayP + dp(3f), fillPaint);
                    fillPaint.setColor(0xff4a2d16);
                    canvas.drawRect(axP - dp(3.5f), ayP - dp(4.5f), axP + dp(3.5f), ayP - dp(1.5f), fillPaint);
                }
                default -> {
                    // 발굽 차기 / 뿔 받기 / 폴짝 킥 충격선 + 흙먼지!
                    float r = dp(5f + t * 14f);
                    strokePaint.setStyle(Paint.Style.STROKE);
                    strokePaint.setStrokeWidth(dp(2f));
                    strokePaint.setColor((alpha << 24) | 0xfff5e0);
                    for (int k = 0; k < 4; k++) {
                        float a = k * 1.57f + 0.4f;
                        canvas.drawLine(txP + (float) Math.cos(a) * r * 0.4f, tyP + (float) Math.sin(a) * r * 0.4f,
                                txP + (float) Math.cos(a) * r, tyP + (float) Math.sin(a) * r, strokePaint);
                    }
                    fillPaint.setColor((alpha << 24) | 0xb89668);
                    canvas.drawRect(txP - dp(4f) - r * 0.5f, tyP + dp(4f), txP - r * 0.5f, tyP + dp(8f), fillPaint);
                }
            }
        }

        // 3. 떠오르는 픽셀 데미지 숫자 & +코인 팝업
        for (DamagePop pop : defDmgPops) {
            if (!pop.active) continue;
            float t = Math.max(0f, Math.min(1f, pop.age / Math.max(0.1f, pop.life)));
            float pxPop = pop.worldX - baseWorldLeft + sx;
            float normH = sampleWorldHeight(points, pop.worldX, cycleW);
            float pyPop = (bottomY - normH * spanY) - pop.liftY - t * dp(26f);
            int alpha = Math.round(255f * (1f - t * t));
            textPaint.setTextSize(dp(pop.crit ? 14f : 11.5f));
            textPaint.setFakeBoldText(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor((alpha << 24) | 0x241612);
            canvas.drawText(pop.text, pxPop + dp(1), pyPop + dp(1), textPaint);
            textPaint.setColor((alpha << 24) | (pop.color & 0xffffff));
            canvas.drawText(pop.text, pxPop, pyPop, textPaint);
        }
        // ② 돌발 황금 영수증 고블린 렌더링 (전력질주 + 황금 코인 반짝이!)
        if (goldGoblinActive) {
            float gx = goldGoblinWorldX - baseWorldLeft + sx;
            if (gx >= -dp(40) && gx <= w + dp(40)) {
                float gn = sampleWorldHeight(points, goldGoblinWorldX, cycleW);
                float gy = bottomY - gn * spanY;
                int gScale = Math.max(2, Math.round(dp(1.45f)));
                Bitmap gBmp = MonsterSprites.goldGoblin(((int) (timeSec * 10f)) & 3);
                float gw = gBmp.getWidth() * gScale;
                float gh = gBmp.getHeight() * gScale;
                float gLeft = gx - gw * 0.5f;
                float gTop = gy - gh - Math.abs((float) Math.sin(timeSec * 12f)) * dp(4f) + px;
                fillPaint.setColor(0x44f8d85c);
                canvas.drawCircle(gx, gTop + gh * 0.5f, gw * 0.62f, fillPaint);
                PixelCatSprites.drawPixelBitmap(canvas, gBmp, gLeft, gTop, gScale, pixelPaint);
                goldGoblinRect.set(gLeft - dp(16), gTop - dp(16), gLeft + gw + dp(16), gTop + gh + dp(16));
                textPaint.setTextSize(dp(10.5f));
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setColor(0xffffe26b);
                canvas.drawText("영수증 도둑! 탭!", gx, gTop - dp(6), textPaint);
            } else {
                goldGoblinRect.setEmpty();
            }
        } else {
            goldGoblinRect.setEmpty();
        }
    }

    /** ⑥ 희귀도별 전용 오라 임팩트: 유니크 = 보라색 오라, 전설(MYTHIC) = 노란색(황금) 오라! */
    private void drawRarityAuraImpact(Canvas canvas, float cx, float cy, float baseRadius,
                                      AnimalCatalog.Rarity rarity, boolean awakened, boolean shiny, float phase) {
        boolean isUnique = rarity == AnimalCatalog.Rarity.UNIQUE;
        boolean isMythic = rarity == AnimalCatalog.Rarity.MYTHIC;
        if (!isUnique && !isMythic && !awakened && !shiny) return;

        float pulse = 0.92f + 0.14f * (float) Math.sin(phase * 5.2f);
        float rOuter = baseRadius * (awakened ? 1.24f : 1.08f) * pulse;
        float rInner = baseRadius * (awakened ? 0.86f : 0.74f) * (1.04f - 0.06f * (float) Math.sin(phase * 5.2f));

        if (isMythic) {
            // 전설(MYTHIC): 눈부신 노란색(황금) 2중 오라 + 황금 링 + 상승 도트 불꽃!
            fillPaint.setColor(awakened ? 0x58ffdf3b : 0x42ffd838);
            canvas.drawCircle(cx, cy, rOuter, fillPaint);
            fillPaint.setColor(awakened ? 0x6cfff38a : 0x52ffec70);
            canvas.drawCircle(cx, cy, rInner, fillPaint);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(awakened ? 2.1f : 1.5f));
            strokePaint.setColor(awakened ? 0xddffe84d : 0x99ffd530);
            canvas.drawCircle(cx, cy, rOuter * 0.94f, strokePaint);

            int motes = awakened ? 6 : 4;
            float pxSz = dp(awakened ? 3.2f : 2.5f);
            for (int k = 0; k < motes; k++) {
                float a = phase * 2.6f + k * ((float) (Math.PI * 2.0) / motes);
                float lift = ((phase * 1.4f + k * 0.37f) % 1.0f) * rOuter * 0.65f;
                float mx = cx + (float) Math.cos(a) * rOuter * 0.88f;
                float my = cy + (float) Math.sin(a) * rOuter * 0.48f - lift * 0.45f;
                fillPaint.setColor((k & 1) == 0 ? 0xfffff49e : 0xffffc81c);
                canvas.drawRect(mx - pxSz * 0.5f, my - pxSz * 0.5f, mx + pxSz * 0.5f, my + pxSz * 0.5f, fillPaint);
            }
        } else if (isUnique) {
            // 유니크(UNIQUE): 강렬한 보라색 2중 오라 + 바이올렛 링 + 상승 도트 불꽃!
            fillPaint.setColor(awakened ? 0x58a84dff : 0x42983dff);
            canvas.drawCircle(cx, cy, rOuter, fillPaint);
            fillPaint.setColor(awakened ? 0x6cd896ff : 0x52c87eff);
            canvas.drawCircle(cx, cy, rInner, fillPaint);

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(awakened ? 2.1f : 1.5f));
            strokePaint.setColor(awakened ? 0xddcf7dff : 0x99b35cff);
            canvas.drawCircle(cx, cy, rOuter * 0.94f, strokePaint);

            int motes = awakened ? 6 : 4;
            float pxSz = dp(awakened ? 3.2f : 2.5f);
            for (int k = 0; k < motes; k++) {
                float a = phase * 2.8f + k * ((float) (Math.PI * 2.0) / motes);
                float lift = ((phase * 1.5f + k * 0.41f) % 1.0f) * rOuter * 0.65f;
                float mx = cx + (float) Math.cos(a) * rOuter * 0.88f;
                float my = cy + (float) Math.sin(a) * rOuter * 0.48f - lift * 0.45f;
                fillPaint.setColor((k & 1) == 0 ? 0xffebbdff : 0xff9b38ff);
                canvas.drawRect(mx - pxSz * 0.5f, my - pxSz * 0.5f, mx + pxSz * 0.5f, my + pxSz * 0.5f, fillPaint);
            }
        } else {
            // 일반·희귀·에픽 각성 또는 이로치: 은은한 보조 오라
            fillPaint.setColor(awakened ? 0x3a7de3ff : 0x2ef8d55c);
            canvas.drawCircle(cx, cy, rOuter * 0.92f, fillPaint);
            if (awakened) {
                strokePaint.setStyle(Paint.Style.STROKE);
                strokePaint.setStrokeWidth(dp(1.4f));
                strokePaint.setColor(0x8899ecff);
                canvas.drawCircle(cx, cy, rOuter * 0.88f, strokePaint);
            }
        }
    }

    /** ① 합체 필살기 0.95초 다크 시네마 대각선 픽셀 컷인 배너! */
    private void drawTagBurstCutin(Canvas canvas, int w, int h) {
        if (tagBurstCutinTimer <= 0f) return;
        float t = Math.min(1f, tagBurstCutinTimer / 0.95f);
        int bgA = Math.min(170, Math.round(t * 170f));
        fillPaint.setColor(bgA << 24);
        canvas.drawRect(0, 0, w, h, fillPaint);

        float cy = h * 0.44f;
        float bandH = dp(56f);
        fillPaint.setColor(0xee24140e);
        canvas.drawRect(0, cy - bandH * 0.5f, w, cy + bandH * 0.5f, fillPaint);
        fillPaint.setColor(0xfff8d85c);
        canvas.drawRect(0, cy - bandH * 0.5f, w, cy - bandH * 0.5f + dp(3f), fillPaint);
        canvas.drawRect(0, cy + bandH * 0.5f - dp(3f), w, cy + bandH * 0.5f, fillPaint);

        int cs = Math.max(2, Math.round(dp(1.9f)));
        Bitmap cBmp = PixelCatSprites.cat(PixelCatSprites.Pose.SKILL_SPIN, "", "", "",
                DopamineEngine.selectedSkinId(getContext()));
        PixelCatSprites.drawPixelBitmap(canvas, cBmp, dp(14), cy - (cBmp.getHeight() * cs) * 0.5f, cs, pixelPaint);
        if (tagBurstPartner != null) {
            Bitmap pBmp = AnimalCatalog.sprite(tagBurstPartner, 0, false);
            PixelCatSprites.drawPixelBitmap(canvas, pBmp, w - dp(14) - pBmp.getWidth() * cs,
                    cy - (pBmp.getHeight() * cs) * 0.5f, cs, pixelPaint);
        }
        textPaint.setTextSize(dp(13.5f));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xffffe26b);
        canvas.drawText(tagBurstTitle, w * 0.5f, cy + dp(5f), textPaint);
    }

    /** ⑤ 날씨·시간대 연동 히든 보스 번개 강림 연출! */
    void summonHiddenBossNow() {
        EpicRpgEngine.HiddenBossDef hb = EpicRpgEngine.activeHiddenBoss(
                LocalTime.now(), WorldAdventureEngine.checkInStreak(getContext()));
        pixelVfx.spawnLightning(getWidth() * 0.65f, 0f, getWidth() * 0.65f, getHeight() * 0.65f, 0xffffe26b);
        pixelVfx.spawnLightning(getWidth() * 0.45f, 0f, getWidth() * 0.50f, getHeight() * 0.60f, 0xffc478ff);
        pixelVfx.spawnParryCounter(getWidth() * 0.58f, getHeight() * 0.52f, dp(3.0f));
        ultBannerText = hb.triggerLabel() + " · " + hb.name() + " 강림!!";
        ultBannerTimer = 2.6f;
        ultFlashColor = 0xffff4268;
        ultFlashTimer = 0.45f;
        SsmGameEngine.grantReward(getContext(), "hidden_boss:" + System.currentTimeMillis(),
                "hidden_boss", hb.rewardXp(), hb.rewardCoins(), java.time.LocalDate.now().toString());
        spawnDamagePop(scrollWorldPx + dp(40), dp(64), "히든 보스 처치! +" + hb.rewardCoins() + "●", 0xfff8d85c, true);
        triggerBossChallengeNow();
    }

    /** ⚔️ 웨이브 진행 배지 · 보스 패링 경고 · 4대 전설 성수 컷인 (상단 HUD 하단 실측 좌표 기반 0% 겹침 배치!). */
    private void drawDefenseWaveHud(Canvas canvas, int w, int h) {
        if (raidActive) return;
        if (legendaryHealAura > 0f && catDrawW > 0f) {
            float fade = legendaryHealAura / 1.2f;
            float cx = catDrawX + catDrawW * .5f, cy = catDrawY + catDrawH * .5f;
            strokePaint.setStyle(Paint.Style.STROKE); strokePaint.setStrokeWidth(dp(2));
            strokePaint.setColor((Math.round(fade * 190) << 24) | 0x9cf5c3);
            canvas.drawCircle(cx, cy, catDrawW * (.55f + (1f - fade) * .4f), strokePaint);
            fillPaint.setColor((Math.round(fade * 230) << 24) | 0xc8ffdc);
            for (int i = 0; i < 3; i++) {
                float x = cx + dp((i - 1) * 21), y = catDrawY - dp(6 + (1f - fade) * 25 + i % 2 * 9);
                canvas.drawRect(x - dp(4), y - dp(1), x + dp(4), y + dp(1), fillPaint);
                canvas.drawRect(x - dp(1), y - dp(4), x + dp(1), y + dp(4), fillPaint);
            }
        }
        if (relicShadeTimer > 0f && catKoTimer <= 0f && !raidActive) {
            Bitmap shade = PixelCatSprites.cat(PixelCatSprites.Pose.ATTACK_SWIPE, "", "", "");
            int previousAlpha = pixelPaint.getAlpha();
            pixelPaint.setAlpha(125);
            PixelCatSprites.drawPixelBitmap(canvas, shade, w * 0.32f, h * 0.60f,
                    Math.max(1, Math.round(dp(2f))), true, pixelPaint);
            pixelPaint.setAlpha(previousAlpha);
        }
        if (relicChainTimer > 0f) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(dp(13)); textPaint.setColor(0xffffdf84);
            canvas.drawText(relicChainText, w * .5f, h * .70f, textPaint);
        }
        if (ultFlashTimer > 0f) {
            int a = Math.round(68f * (ultFlashTimer / 0.32f));
            fillPaint.setColor((a << 24) | (ultFlashColor & 0xffffff));
            canvas.drawRect(0, 0, w, h, fillPaint);
        }
        float baseHudY = hudBottomPx > 0 ? Math.max(hudBottomPx + dp(6f), h * 0.34f) : h * 0.40f;
        if (world == null || combatSnap == null) {
            parryBannerRect.setEmpty();
            bossRetryRect.setEmpty();
            return;
        }
        int stageNum = AnimalCatalog.worldIndexOf(world.id()) + 1;
        int potions = IdleDefenseEngine.potionCount(getContext());
        String waveText = defWave >= 10
                ? String.format(Locale.KOREA, "👑 STAGE %d BOSS · HP %d/%d · 방%d",
                stageNum, catCurrentHp, combatSnap.maxHp(), combatSnap.defense())
                : (defWave == 5 ? String.format(Locale.KOREA, "⚔️ STAGE %d 중간보스 · HP %d/%d", stageNum, catCurrentHp, combatSnap.maxHp())
                : String.format(Locale.KOREA, "⚔️ W%d-%d (%d/%d) · HP %d/%d · DPS %s",
                stageNum, defWave, defWaveKills, defWaveTarget, catCurrentHp, combatSnap.maxHp(),
                IdleDefenseEngine.formatDps(combatSnap.totalDps())));
        if (potions > 0) waveText += " · 🧪" + potions;
        if (combatSnap.triforceSynergy()) waveText += " · 🔥완전체";
        else if (combatSnap.cookBuffActive()) waveText += " · 🍳도핑";
        else if (combatSnap.savingBlessing()) waveText += " · ✨절약";

        textPaint.setTextSize(dp(10f));
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        float bw = Math.min(w - dp(16), textPaint.measureText(waveText) + dp(18));
        float bx = w * 0.5f - bw / 2f;
        float by = baseHudY;
        tooltipRect.set(bx, by, bx + bw, by + dp(22));
        fillPaint.setColor(0xee21150e);
        canvas.drawRoundRect(tooltipRect, dp(5), dp(5), fillPaint);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.5f));
        strokePaint.setColor(defWave >= 10 ? 0xffff4a5a : 0xffefd07a);
        canvas.drawRoundRect(tooltipRect, dp(5), dp(5), strokePaint);
        textPaint.setColor(defWave >= 10 ? 0xffffd86b : 0xfffff7e6);
        canvas.drawText(waveText, w * 0.5f, tooltipRect.centerY() + dp(3.6f), textPaint);

        float nextY = by + dp(27);

        // ⚔️ 3번: 보스 강공격 전조! 탭해서 저스트 패링 버튼 표시!
        if (bossTelegraphTimer > 0f) {
            String parryLabel = String.format(Locale.KOREA, "⚠️ 보스 강공격! 지금 탭해서 저스트 패링!! (%.1f초)", bossTelegraphTimer);
            float pw = Math.min(w - dp(20), textPaint.measureText(parryLabel) + dp(22));
            float pxL = w * 0.5f - pw / 2f;
            parryBannerRect.set(pxL, nextY, pxL + pw, nextY + dp(26));
            boolean blink = ((int) (timeSec * 14f)) % 2 == 0;
            fillPaint.setColor(blink ? 0xf2d92638 : 0xf2f07c18);
            canvas.drawRoundRect(parryBannerRect, dp(6), dp(6), fillPaint);
            strokePaint.setColor(0xffffe26b);
            canvas.drawRoundRect(parryBannerRect, dp(6), dp(6), strokePaint);
            textPaint.setColor(0xffffffff);
            canvas.drawText(parryLabel, parryBannerRect.centerX(), parryBannerRect.centerY() + dp(4f), textPaint);
            nextY += dp(31);
        } else {
            parryBannerRect.setEmpty();
        }

        // 보스 실패 후 재도전 버튼 (9웨이브 파밍 중 언제든 탭해서 보스전 재개!)
        if (bossRetryVisible) {
            String retryLabel = "👑 STAGE " + stageNum + " 보스 재도전!";
            float rw = textPaint.measureText(retryLabel) + dp(24);
            float rx = w * 0.5f - rw / 2f;
            bossRetryRect.set(rx, nextY, rx + rw, nextY + dp(24));
            fillPaint.setColor(0xeecc2e3d);
            canvas.drawRoundRect(bossRetryRect, dp(6), dp(6), fillPaint);
            strokePaint.setColor(0xffffe26b);
            canvas.drawRoundRect(bossRetryRect, dp(6), dp(6), strokePaint);
            textPaint.setColor(0xfffff8dc);
            canvas.drawText(retryLabel, bossRetryRect.centerX(), bossRetryRect.centerY() + dp(4f), textPaint);
            nextY += dp(29);
        } else {
            bossRetryRect.setEmpty();
        }

        if (ultBannerTimer > 0f && !ultBannerText.isEmpty()) {
            float fade = Math.min(1f, ultBannerTimer * 2.0f);
            textPaint.setTextSize(dp(11.5f));
            textPaint.setFakeBoldText(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float ubw = Math.min(w - dp(20), textPaint.measureText(ultBannerText) + dp(22));
            tooltipRect.set(w * 0.5f - ubw / 2f, nextY, w * 0.5f + ubw / 2f, nextY + dp(25));
            fillPaint.setColor((Math.round(230f * fade) << 24) | 0x261830);
            canvas.drawRoundRect(tooltipRect, dp(6), dp(6), fillPaint);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(1.5f));
            strokePaint.setColor((Math.round(235f * fade) << 24) | (ultFlashColor & 0xffffff));
            canvas.drawRoundRect(tooltipRect, dp(6), dp(6), strokePaint);
            textPaint.setColor((Math.round(255f * fade) << 24) | 0xfff8e0);
            canvas.drawText(ultBannerText, w * 0.5f, tooltipRect.centerY() + dp(4f), textPaint);
        }
    }

    private PixelCatSprites.Pose resolveCatPose(boolean isMoving, boolean excited) {
        long now = System.currentTimeMillis();
        if (catKoTimer > 0f) return (((int) (timeSec * 1.8f)) & 1) == 0
                ? PixelCatSprites.Pose.SLEEP_0 : PixelCatSprites.Pose.SLEEP_1;
        if (now < petUntilMs) return PixelCatSprites.Pose.PET;
        if (exploredDayIndex < 0 && now < catSleepUntilMs) {
            return (((int) (timeSec * 1.8f)) & 1) == 0
                    ? PixelCatSprites.Pose.SLEEP_0 : PixelCatSprites.Pose.SLEEP_1;
        }
        // ⚔️ 냥이 전용 패링 가드 & 4단 액션 콤보 포즈 (할퀴기 → 어퍼컷 → 양발 찍기 → 360도 황금 회오리!)
        if (exploredDayIndex < 0 && catParryStanceTimer > 0f && catKoTimer <= 0f) {
            return PixelCatSprites.Pose.PARRY_GUARD;
        }
        if (exploredDayIndex < 0 && catLunge > 0.04f && catKoTimer <= 0f) {
            if (catLunge > 0.78f) return PixelCatSprites.Pose.ATTACK_WINDUP;
            return switch (catVisualComboStep) {
                case 1 -> PixelCatSprites.Pose.SKILL_UPPER;
                case 2 -> PixelCatSprites.Pose.ATTACK_SLAM;
                case 3 -> PixelCatSprites.Pose.SKILL_SPIN;
                default -> PixelCatSprites.Pose.ATTACK_SWIPE;
            };
        }
        // 3단계 공중 점프 모션 (상승 → 공중 정점 덤블링 → 착지 준비!)
        if (exploredDayIndex < 0 && catAirOffsetY > dp(2)) {
            if (catAirVy > dp(42)) return PixelCatSprites.Pose.JUMP_UP;
            if (catAirVy < -dp(42)) return PixelCatSprites.Pose.JUMP_DOWN;
            return PixelCatSprites.Pose.JUMP_APEX;
        }
        int frame = isMoving ? (((int) Math.floor(catStridePhase)) & 1) : (((int) (timeSec * 3.2f)) & 1);
        TerrainEngine.Mood mood = terrain.metrics().mood();
        if (mood == TerrainEngine.Mood.STRUGGLING) {
            return frame == 0 ? PixelCatSprites.Pose.TIRED_0 : PixelCatSprites.Pose.TIRED_1;
        }
        if (!isMoving) {
            if (((int) timeSec) % 4 == 0) return PixelCatSprites.Pose.BLINK;
            return frame == 0 ? PixelCatSprites.Pose.IDLE_0 : PixelCatSprites.Pose.IDLE_1;
        }
        // 피버 / 흥분 / 빠른 대시 이동 시 전력질주 스프린트 포즈!
        if (megaFeverSec > 0f || excited) {
            return frame == 0 ? PixelCatSprites.Pose.RUN_0 : PixelCatSprites.Pose.RUN_1;
        }
        // 경사가 뚜렷한 오르막/내리막에서는 경사 전용 모션을 우선 표현
        if (slopeMotion == AdventurePhysics.SlopeMotion.UPHILL) {
            return frame == 0 ? PixelCatSprites.Pose.CLIMB_0 : PixelCatSprites.Pose.CLIMB_1;
        }
        if (slopeMotion == AdventurePhysics.SlopeMotion.DOWNHILL) {
            return frame == 0 ? PixelCatSprites.Pose.DESCEND_0 : PixelCatSprites.Pose.DESCEND_1;
        }
        if (excited || mood == TerrainEngine.Mood.VERY_RELAXED) {
            return frame == 0 ? PixelCatSprites.Pose.HAPPY_0 : PixelCatSprites.Pose.HAPPY_1;
        }
        if (mood == TerrainEngine.Mood.TIRED) {
            return frame == 0 ? PixelCatSprites.Pose.CLIMB_0 : PixelCatSprites.Pose.CLIMB_1;
        }
        return frame == 0 ? PixelCatSprites.Pose.WALK_0 : PixelCatSprites.Pose.WALK_1;
    }

    /** Smoothly interpolates across 5 real-time stages while preserving each Stage's unmistakable sky character. */
    private static TimeAtmosphere computeAtmosphere(SsmGameEngine.WorldDef world, LocalTime now) {
        String wid = world != null ? world.id() : "cheese_village";
        boolean forceNightWorld = "moonlight_lake".equals(wid) || "aurora_range".equals(wid);
        float hr = forceNightWorld ? 22.5f : (now.getHour() + now.getMinute() / 60f);

        int dayTop = world != null ? world.skyDayTop() : 0xff7fb9db;
        int dayBottom = world != null ? world.skyDayBottom() : 0xffeef4e6;
        dayTop = VisualGameData.sky(world == null ? 0 : AnimalCatalog.worldIndexOf(world.id()), "top", dayTop);
        dayBottom = VisualGameData.sky(world == null ? 0 : AnimalCatalog.worldIndexOf(world.id()), "bottom", dayBottom);
        int dayMid = lerpColor(dayTop, dayBottom, 0.45f);

        int nightTop = "aurora_range".equals(wid) ? 0xff0c1a30
                : ("moonlight_lake".equals(wid) ? 0xff101c38 : 0xff141d33);
        int nightMid = "aurora_range".equals(wid) ? 0xff16334a
                : ("moonlight_lake".equals(wid) ? 0xff1d3559 : 0xff223252);
        int nightBottom = "aurora_range".equals(wid) ? 0xff20545e
                : ("moonlight_lake".equals(wid) ? 0xff2f5278 : 0xff344e70);
        int nightTint = "aurora_range".equals(wid) ? 0xff18384a : 0xff18253d;
        float nightTintWeight = forceNightWorld ? 0.30f : 0.52f;

        // 5 keyframe stages across 24 hours (스테이지 고유 하늘색을 아침·저녁에도 자연스럽게 유지)
        TimeAtmosphere night = new TimeAtmosphere(
                nightTop, nightMid, nightBottom,
                0xff465c7d, 0xff354866, 0xff25354c,
                nightTint, nightTintWeight, 1.0f, 0.78f, true, true);
        TimeAtmosphere dawn = new TimeAtmosphere(
                lerpColor(0xff29325c, dayTop, 0.25f),
                lerpColor(0xff6e5e87, dayMid, 0.25f),
                lerpColor(0xffed9f84, dayBottom, 0.30f),
                0xfffce1df, 0xffe8c5cc, 0xffb392ab,
                0xff69527a, 0.30f, 0.55f, 0.14f, false, true);
        TimeAtmosphere morning = new TimeAtmosphere(
                lerpColor(0xff6aa9d4, dayTop, 0.65f),
                lerpColor(0xffa7d6ec, dayMid, 0.65f),
                lerpColor(0xfffceac2, dayBottom, 0.65f),
                0xfffffdf7, 0xfff5efe2, 0xffcadbe6,
                0xfff5d49a, 0.06f, 0f, 0.30f, false, false);
        TimeAtmosphere day = new TimeAtmosphere(
                dayTop, dayMid, dayBottom,
                0xffffffff, 0xfff2f6f8, 0xffc6d6e2,
                0x00000000, 0f, 0f, 0.54f, false, false);
        TimeAtmosphere evening = new TimeAtmosphere(
                lerpColor(0xff3f4e7a, dayTop, 0.32f),
                lerpColor(0xff926780, dayMid, 0.32f),
                lerpColor(0xfff09a59, dayBottom, 0.32f),
                0xffffe7cf, 0xffedb994, 0xffa16c7d,
                0xffc46a45, 0.24f, 0.22f, 0.84f, false, true);

        if (hr < 4.5f) return night;
        if (hr < 6.5f) return lerpAtmo(night, dawn, (hr - 4.5f) / 2.0f);
        if (hr < 8.5f) return lerpAtmo(dawn, morning, (hr - 6.5f) / 2.0f);
        if (hr < 11.0f) return lerpAtmo(morning, day, (hr - 8.5f) / 2.5f);
        if (hr < 16.0f) return day;
        if (hr < 18.25f) return lerpAtmo(day, evening, (hr - 16.0f) / 2.25f);
        if (hr < 20.25f) return lerpAtmo(evening, night, (hr - 18.25f) / 2.0f);
        return night;
    }

    private static TimeAtmosphere lerpAtmo(TimeAtmosphere a, TimeAtmosphere b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        return new TimeAtmosphere(
                lerpColor(a.skyTop, b.skyTop, c),
                lerpColor(a.skyMid, b.skyMid, c),
                lerpColor(a.skyBottom, b.skyBottom, c),
                lerpColor(a.cloudTop, b.cloudTop, c),
                lerpColor(a.cloudMid, b.cloudMid, c),
                lerpColor(a.cloudShadow, b.cloudShadow, c),
                lerpColor(a.tintColor, b.tintColor, c),
                a.tintStrength + (b.tintStrength - a.tintStrength) * c,
                a.starAlpha + (b.starAlpha - a.starAlpha) * c,
                a.sunProgress + (b.sunProgress - a.sunProgress) * c,
                c > 0.5f ? b.isNightMoon : a.isNightMoon,
                c > 0.5f ? b.darkSky : a.darkSky
        );
    }

    private void drawPixelSky(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo) {
        int bands = 10;
        int bandH = Math.max(px, (h + bands - 1) / bands);
        for (int i = 0; i < bands; i++) {
            float t = i / (float) (bands - 1);
            int c = t < 0.5f
                    ? lerpColor(atmo.skyTop, atmo.skyMid, t * 2f)
                    : lerpColor(atmo.skyMid, atmo.skyBottom, (t - 0.5f) * 2f);
            fillPaint.setColor(c);
            canvas.drawRect(0, i * bandH, w, Math.min(h, (i + 1) * bandH), fillPaint);
        }
        String wid = world.id();
        if ("aurora_range".equals(wid)) {
            // W10 오로라 산맥: 3중 에메랄드·시안·바이올렛 춤추는 오로라 커튼!
            int band1 = Math.round(h * 0.23f);
            int band2 = Math.round(h * 0.31f);
            for (int x = 0; x < w; x += px * 3) {
                float w1 = (float) Math.sin(x * 0.014f + timeSec * 1.25f);
                float w2 = (float) Math.cos(x * 0.019f - timeSec * 0.95f);
                int y1 = band1 + Math.round(w1 * px * 5f);
                int y2 = band2 + Math.round(w2 * px * 4f);
                int rayH = px * (8 + Math.round((w1 + 1f) * 4f));
                fillPaint.setColor(0x3a64f5d8);
                canvas.drawRect(x, y1 - rayH, x + px * 3, y1 + px * 4, fillPaint);
                fillPaint.setColor(0x524be8c4);
                canvas.drawRect(x, y1, x + px * 3, y1 + px * 5, fillPaint);
                fillPaint.setColor(0x3cb388ff);
                canvas.drawRect(x, y2 - px * 4, x + px * 3, y2 + px * 4, fillPaint);
            }
        } else if ("cloud_summit".equals(wid) && !atmo.isNightMoon) {
            // W9 구름 위 정상: 하늘에서 쏟아지는 황금빛 햇살 기둥
            for (int r = 0; r < 4; r++) {
                float rx = w * (0.14f + r * 0.24f) + (float) Math.sin(timeSec * 0.6f + r) * dp(12);
                fillPaint.setColor(0x22fff5bf);
                for (int stepY = 0; stepY < h * 0.56f; stepY += px * 3) {
                    float driftX = stepY * 0.22f;
                    canvas.drawRect(rx + driftX, stepY, rx + driftX + dp(26), stepY + px * 3, fillPaint);
                }
            }
        } else if ("green_forest".equals(wid) && !atmo.isNightMoon) {
            // W2 초록숲: 나뭇잎 사이로 스며드는 부드러운 숲 햇살
            for (int r = 0; r < 3; r++) {
                float rx = w * (0.18f + r * 0.30f);
                fillPaint.setColor(0x18eaffd4);
                for (int stepY = 0; stepY < h * 0.55f; stepY += px * 4) {
                    canvas.drawRect(rx + stepY * 0.18f, stepY, rx + stepY * 0.18f + dp(20), stepY + px * 4, fillPaint);
                }
            }
        }
    }

    private void drawCelestial(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo, float sx, float sy) {
        if (atmo.starAlpha > 0.05f) {
            int baseAlpha = Math.round(255 * Math.min(1f, atmo.starAlpha));
            for (int i = 0; i < 24; i++) {
                int x = Math.round(((i * 73 + 29) % 94 + 3) / 100f * w + sx * 0.6f);
                int y = Math.round(((i * 37 + 11) % 44 + 6) / 100f * h + sy * 0.6f);
                float twinkle = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(timeSec * (1.8f + (i % 5) * 0.45f) + i * 1.7f));
                int a = Math.round(baseAlpha * twinkle);
                fillPaint.setColor((a << 24) | (i % 5 == 0 ? 0xfffae8 : 0xf5f0df));
                if (i % 6 == 0) {
                    // 4방향 십자 반짝별
                    canvas.drawRect(x - px, y, x + px * 2, y + px, fillPaint);
                    canvas.drawRect(x, y - px, x + px, y + px * 2, fillPaint);
                } else {
                    int sz = (i % 3 == 0) ? Math.round(px * 1.3f) : px;
                    canvas.drawRect(x, y, x + sz, y + sz, fillPaint);
                }
            }
        }
        int celScale = Math.max(2, Math.round(dp(2.5f)));
        int celFrame = minimalMode ? 0 : (((int) (timeSec * 1.6f)) & 1);
        float pulse = minimalMode ? 1f : (0.94f + 0.08f * (float) Math.sin(timeSec * 2.0f));

        // 1. 실시간 타원 궤도 달 렌더링 (18:00 왼쪽 산등성이 출몰 → 00:00 중앙(0.41h) → 06:00 오른쪽 산등성이 몰입)
        float moonAlpha = celestialOrbit[5];
        if (moonAlpha > 0.02f) {
            float mx = celestialOrbit[3] + sx;
            float my = celestialOrbit[4] + sy;
            // 경계선 없이 밤하늘로 은은하게 번지는 부드러운 달빛 그라데이션 후광
            drawSoftRadialGlow(canvas, w, h, moonGlowShader, mx, my,
                    dp(98) * pulse, dp(98) * pulse, Math.round(135f * moonAlpha));

            Bitmap moonBmp = PixelCatSprites.moon(celFrame);
            pixelPaint.setAlpha(Math.round(255f * moonAlpha));
            PixelCatSprites.drawPixelBitmap(canvas, moonBmp,
                    mx - (moonBmp.getWidth() * celScale) / 2f,
                    my - (moonBmp.getHeight() * celScale) / 2f,
                    celScale, pixelPaint);
            pixelPaint.setAlpha(255);
        }

        // 2. 실시간 타원 궤도 해 렌더링 (06:00 왼쪽 산등성이 출몰 → 12:00 정오 중앙(0.41h) → 18:00 오른쪽 산등성이 몰입)
        float sunAlpha = celestialOrbit[2];
        if (sunAlpha > 0.02f) {
            float ux = celestialOrbit[0] + sx;
            float uy = celestialOrbit[1] + sy;
            boolean warmEdge = atmo.darkSky || uy > h * 0.50f;
            drawSoftRadialGlow(canvas, w, h, warmEdge ? warmSunGlowShader : sunGlowShader, ux, uy,
                    dp(112) * pulse, dp(112) * pulse, Math.round(150f * sunAlpha));

            Bitmap sunBmp = PixelCatSprites.sun(warmEdge, celFrame);
            pixelPaint.setAlpha(Math.round(255f * sunAlpha));
            PixelCatSprites.drawPixelBitmap(canvas, sunBmp,
                    ux - (sunBmp.getWidth() * celScale) / 2f,
                    uy - (sunBmp.getHeight() * celScale) / 2f,
                    celScale, pixelPaint);
            pixelPaint.setAlpha(255);
        }
    }

    /** 사전 할당된 RadialGradient를 Matrix 변환으로 배치해 원형 테두리 없이 부드럽게 퍼지는 빛 그라데이션 렌더링. */
    private void drawSoftRadialGlow(Canvas canvas, int w, int h, RadialGradient shader,
                                    float cx, float cy, float rx, float ry, int alpha) {
        if (alpha <= 2 || rx <= 1f || ry <= 1f) return;
        glowMatrix.reset();
        glowMatrix.postScale(rx, ry);
        glowMatrix.postTranslate(cx, cy);
        shader.setLocalMatrix(glowMatrix);
        glowPaint.setShader(shader);
        glowPaint.setAlpha(Math.min(255, alpha));
        canvas.drawRect(0, 0, w, h, glowPaint);
    }

    /** 원경 산맥과 하늘 경계로 은은하게 스며드는 해·달빛 대기 그라데이션 (GC 할당 0). */
    private void drawCelestialHorizonSpill(Canvas canvas, int w, int h, TimeAtmosphere atmo, float sx, float sy) {
        float lx = celestialOrbit[6] + sx;
        float ly = celestialOrbit[7] + sy;
        float strength = Math.max(celestialOrbit[2], celestialOrbit[5]);
        if (strength <= 0.05f) return;

        boolean moonLit = celestialOrbit[5] >= celestialOrbit[2] && celestialOrbit[5] > 0.05f;
        boolean warmSun = !moonLit && (atmo.darkSky || ly > h * 0.50f);
        RadialGradient shader = moonLit ? moonGlowShader : (warmSun ? warmSunGlowShader : sunGlowShader);
        float pulse = minimalMode ? 1f : (0.96f + 0.04f * (float) Math.sin(timeSec * 1.4f));

        // 천체 위치에서 아래 산등성이로 자연스럽게 번져 내리는 넓은 대기광 그라데이션
        drawSoftRadialGlow(canvas, w, h, shader, lx, ly + h * 0.14f,
                w * 0.78f * pulse, h * 0.44f * pulse,
                Math.round((moonLit ? 72f : (warmSun ? 84f : 58f)) * strength));
    }

    /**
     * 해·달빛이 실제 필드 지형·풀밭·나무·거지 키우기 위로 경계선 없이 은은하게 비치는 감성 그라데이션 조명:
     * 1) 천체 중심에서 아래 필드 전체로 부드럽게 퍼지는 RadialGradient 광원 베일 (원형 테두리 0)
     * 2) 언덕 능선 윗면을 따라 천체 방향에 맞춰 은은하게 빛나는 얇은 달빛/햇빛 림라이트
     * 3) 밤 달빛 아래 풀밭에 미세하게 맺히는 은빛 이슬 반짝임
     */
    private void drawCelestialFieldLighting(Canvas canvas, int w, int h, int px,
                                            TimeAtmosphere atmo, float sx, float sy) {
        List<TerrainEngine.DayPoint> points = terrain.points();
        if (points.isEmpty()) return;

        float strength = Math.max(celestialOrbit[2], celestialOrbit[5]);
        if (strength <= 0.05f) return;

        float lx = celestialOrbit[6];
        float ly = celestialOrbit[7];
        boolean moonLit = celestialOrbit[5] >= celestialOrbit[2] && celestialOrbit[5] > 0.05f;
        boolean warmSun = !moonLit && (atmo.darkSky || ly > h * 0.50f);
        float altitude = Math.max(0.20f, Math.min(1f, (h * 0.66f - ly) / Math.max(1f, h * 0.25f)));
        float pulse = minimalMode ? 1f : (0.96f + 0.04f * (float) Math.sin(timeSec * 1.6f));
        RadialGradient shader = moonLit ? moonGlowShader : (warmSun ? warmSunGlowShader : sunGlowShader);

        // 1. 천체에서 필드·나무·동물·거지 키우기 전체로 은은하게 쏟아져 퍼지는 감성 그라데이션 빛
        int veilAlpha = Math.round((moonLit ? 68f : (warmSun ? 74f : 48f)) * strength * (0.68f + 0.32f * altitude));
        drawSoftRadialGlow(canvas, w, h, shader, lx, ly + h * 0.22f,
                w * 0.95f * pulse, h * 0.62f * pulse, veilAlpha);

        // 지면 바로 위를 부드럽게 감싸는 2차 잔광 (경계선 없이 자연스럽게 사그라짐)
        int groundAlpha = Math.round((moonLit ? 54f : (warmSun ? 52f : 34f)) * strength * (0.65f + 0.35f * altitude));
        drawSoftRadialGlow(canvas, w, h, shader, lx, h * 0.72f + sy * 0.4f,
                w * 0.82f * pulse, h * 0.28f * pulse, groundAlpha);

        // 2. 언덕 능선 윗면을 따라 은은하게 반사되는 방향성 달빛/햇빛 림라이트
        int washRgb = moonLit ? 0xcce8ff : (warmSun ? 0xffc07a : 0xfff7d4);
        int rimRgb = moonLit ? 0xeef8ff : (warmSun ? 0xffe6ad : 0xffffe8);
        float cycleW = lastCycleW > 0f ? lastCycleW : Math.max(w * 1.45f, dp(520));
        float topY = h * 0.44f + sy;
        float bottomY = h * 0.80f + sy;
        float spanY = Math.max(dp(60), bottomY - topY);
        float catScreenX = exploredDayIndex >= 0
                ? dp(16) + points.get(exploredDayIndex).normalizedX() * Math.max(dp(120), w - dp(32))
                : w * 0.34f;
        float baseWorldLeft = exploredDayIndex >= 0 ? 0f : (scrollWorldPx - catScreenX);

        int step = Math.max(px * 2, 4);
        float spread = Math.max(dp(140), w * 0.62f);
        float maxRimAlpha = (moonLit ? 102f : (warmSun ? 96f : 68f)) * strength * (0.55f + 0.45f * altitude);
        for (int x = 0; x < w; x += step) {
            float prox = 1f - Math.abs((x + step * 0.5f) - lx) / spread;
            if (prox <= 0.04f) continue;
            float falloff = prox * prox;
            float worldX = exploredDayIndex >= 0 ? (x / Math.max(1f, (float) w)) * cycleW : (baseWorldLeft + x - sx);
            float normH = sampleWorldHeight(points, worldX, cycleW);
            float gy = Math.round((bottomY - normH * spanY) / px) * px;

            int a = Math.round(maxRimAlpha * falloff);
            if (a > 5) {
                fillPaint.setColor((a << 24) | rimRgb);
                canvas.drawRect(x, gy - px * 0.4f, x + step, gy + px * 0.5f, fillPaint);
                int softA = Math.round(a * 0.28f);
                if (softA > 3) {
                    fillPaint.setColor((softA << 24) | washRgb);
                    canvas.drawRect(x, gy + px * 0.5f, x + step, gy + px * 2.4f, fillPaint);
                }
            }
        }

        // 4. 밤 달빛 아래 풀밭에 은은하게 맺히는 은빛 이슬 반짝임
        if (moonLit && !minimalMode) {
            for (int i = 0; i < 8; i++) {
                float offsetX = ((i * 53 + 17) % 100 - 50) / 50f * (w * 0.38f);
                float dx = lx + offsetX;
                if (dx < dp(12) || dx > w - dp(12)) continue;
                float twinkle = 0.5f + 0.5f * (float) Math.sin(timeSec * (2.2f + (i % 3) * 0.7f) + i * 1.9f);
                if (twinkle < 0.45f) continue;
                float worldX = exploredDayIndex >= 0 ? (dx / Math.max(1f, (float) w)) * cycleW : (baseWorldLeft + dx - sx);
                float normH = sampleWorldHeight(points, worldX, cycleW);
                float dy = (bottomY - normH * spanY) + px * (2 + (i % 4) * 3);
                int da = Math.round(135f * (twinkle - 0.35f) * strength);
                fillPaint.setColor((da << 24) | 0xf0f8ff);
                canvas.drawRect(dx, dy, dx + px, dy + px, fillPaint);
            }
        }
    }

    /** ⑨ 메가 로켓 피버 무지개 오로라 HUD 오버레이 (탭드래곤 완전 삭제). */
    private void drawRaidAndMegaFeverOverlay(Canvas canvas, int w, int h, int px) {
        if (megaFeverSec > 0f) {
            // 무지개 오로라 상단 웨이브
            int[] rainbow = {0x44ff7a88, 0x44f8c846, 0x4462e89b, 0x445eb3ff, 0x44b892f7};
            for (int r = 0; r < rainbow.length; r++) {
                fillPaint.setColor(rainbow[r]);
                int yBase = Math.round(h * (0.28f + r * 0.025f));
                for (int x = 0; x < w; x += px * 5) {
                    int wv = Math.round((float) Math.sin(x * 0.02f + timeSec * 4.5f + r) * px * 3);
                    canvas.drawRect(x, yBase + wv, x + px * 5, yBase + wv + px * 2, fillPaint);
                }
            }
            String fText = String.format(Locale.KOREA, "🚀 메가 로켓 피버! %d초 · 동전 폭포!", (int) Math.ceil(megaFeverSec));
            textPaint.setTextSize(dp(12f));
            textPaint.setFakeBoldText(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float tw = textPaint.measureText(fText) + dp(24);
            float fy = hudBottomPx > 0 ? Math.max(hudBottomPx + dp(34f), h * 0.36f) : h * 0.36f;
            tooltipRect.set(w * 0.5f - tw / 2f, fy, w * 0.5f + tw / 2f, fy + dp(26));
            fillPaint.setColor(0xee2b1d16);
            canvas.drawRoundRect(tooltipRect, dp(13), dp(13), fillPaint);
            textPaint.setColor(0xfff8d55c);
            canvas.drawText(fText, w * 0.5f, tooltipRect.centerY() + dp(4f), textPaint);
        }
    }

    private void drawClouds(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo, float sx, float sy) {
        Bitmap cloudBmp = PixelCatSprites.cloud(atmo.cloudTop, atmo.cloudMid, atmo.cloudShadow);
        Bitmap catCloudBmp = PixelCatSprites.catCloud(atmo.cloudTop, atmo.cloudMid, atmo.cloudShadow);
        int cScale = Math.max(2, Math.round(dp(2.5f)));
        float span = w + cloudBmp.getWidth() * cScale + dp(90);
        float drift = scrollWorldPx * 0.14f + (minimalMode ? 0f : timeSec * dp(4));
        for (int i = 0; i < 4; i++) {
            float rawX = (i * span * 0.27f) - drift;
            float x = ((rawX % span) + span) % span - dp(70) + sx;
            float bounceY = (i == cloudBounceIdx && cloudBounceTimer > 0f)
                    ? -(float) Math.sin(cloudBounceTimer * Math.PI) * dp(9) : 0f;
            float y = h * (0.29f + (i % 3) * 0.065f) + sy + bounceY;
            int sc = (i % 2 == 0) ? cScale : Math.max(2, cScale - 1);
            // 낮 하늘에 귀여운 고양이 귀 모양 뭉게구름 1개 섞어 배치
            Bitmap bmp = (!atmo.isNightMoon && i == 2) ? catCloudBmp : cloudBmp;
            PixelCatSprites.drawPixelBitmap(canvas, bmp, x, y, sc, pixelPaint);
            cloudDrawX[i] = x;
            cloudDrawY[i] = y;
        }
    }

    /** 여우비 뒤 무지개/쌍무지개 + 밤 미니 오로라/풍등/부엉이 + 낮 열기구/철새 떼 + 별똥별 렌더링. */
    private void drawRainbowAndSkyEvent(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo) {
        // 1. 밤 레어 미니 오로라 커튼
        if (miniAuroraTimer > 0f && (atmo.isNightMoon || atmo.starAlpha >= 0.35f)) {
            float fade = Math.min(1f, Math.min(miniAuroraTimer * 0.4f, (15f - miniAuroraTimer) * 0.4f + 0.1f));
            int a1 = Math.round(62f * fade);
            int a2 = Math.round(44f * fade);
            int bandY = Math.round(h * 0.24f);
            for (int x = 0; x < w; x += px * 4) {
                int wave = Math.round((float) Math.sin(x * 0.014f + timeSec * 1.5f) * px * 4);
                fillPaint.setColor((a1 << 24) | 0x5eead4);
                canvas.drawRect(x, bandY + wave, x + px * 4, bandY + wave + px * 5, fillPaint);
                fillPaint.setColor((a2 << 24) | 0xb892f7);
                canvas.drawRect(x, bandY + wave - px * 3, x + px * 4, bandY + wave + px, fillPaint);
            }
        }

        // 2. 여우비 뒤 무지개 / 레어 쌍무지개 아치
        if (rainbowAlpha > 0.02f && !atmo.isNightMoon) {
            int[] bands = new int[]{0xf47a7a, 0xf8b16a, 0xf7e379, 0x86d68f, 0x76b9e8, 0xb196e6};
            float baseR = Math.min(w * 0.56f, h * 0.42f);
            float cx = w * 0.54f;
            float cy = h * 0.62f;
            float prevStroke = strokePaint.getStrokeWidth();
            float bandW = Math.max(px * 1.4f, dp(3.5f));
            strokePaint.setStrokeWidth(bandW);
            int alpha = Math.round(92f * Math.min(1f, rainbowAlpha));
            for (int i = 0; i < bands.length; i++) {
                float r = baseR - i * bandW;
                if (r <= dp(20)) break;
                tooltipRect.set(cx - r, cy - r, cx + r, cy + r);
                strokePaint.setColor((alpha << 24) | bands[i]);
                canvas.drawArc(tooltipRect, 195f, 150f, false, strokePaint);
            }
            if (doubleRainbow) {
                int outerAlpha = Math.round(52f * Math.min(1f, rainbowAlpha));
                float outerBase = baseR + dp(22);
                for (int i = 0; i < bands.length; i++) {
                    float r = outerBase - i * (bandW * 0.85f);
                    tooltipRect.set(cx - r, cy - r, cx + r, cy + r);
                    strokePaint.setColor((outerAlpha << 24) | bands[bands.length - 1 - i]);
                    canvas.drawArc(tooltipRect, 198f, 144f, false, strokePaint);
                }
            }
            strokePaint.setStrokeWidth(prevStroke);
        }

        // 3. 밤 소원 풍등 날리기
        int wlScale = Math.max(2, Math.round(dp(2.5f)));
        for (int i = 0; i < wishLanterns.length; i++) {
            WishLantern wl = wishLanterns[i];
            if (!wl.active) continue;
            float fade = Math.min(1f, Math.min(wl.age * 0.8f, (wl.life - wl.age) * 0.5f));
            fillPaint.setColor((Math.round(56f * fade) << 24) | 0xffc864);
            canvas.drawCircle(wl.screenX + dp(9), wl.screenY + dp(10), dp(16), fillPaint);
            Bitmap lb = PixelCatSprites.skyLantern(((int) (timeSec * 4f + i)) & 1);
            PixelCatSprites.drawPixelBitmap(canvas, lb, wl.screenX, wl.screenY, wlScale, pixelPaint);
        }

        // 4. 밤 전용 부엉이 비행
        if (nightOwl.active) {
            int oScale = Math.max(2, Math.round(dp(2.5f)));
            float oy = nightOwl.screenY + (float) Math.sin(nightOwl.age * 3.0f) * dp(10);
            Bitmap owlBmp = PixelCatSprites.owl(((int) (nightOwl.age * 5.2f)) & 1);
            PixelCatSprites.drawPixelBitmap(canvas, owlBmp, nightOwl.screenX, oy, oScale, pixelPaint);
        }

        // 5. 열기구 / 철새 떼 / 별똥별
        if (!skyEvent.active) return;
        switch (skyEvent.kind) {
            case BALLOON -> {
                int bScale = Math.max(2, Math.round(dp(2.5f)));
                Bitmap balloon = PixelCatSprites.hotAirBalloon(skyEvent.variant);
                float bob = (float) Math.sin(timeSec * 1.8f) * dp(6) - balloonTapLift * dp(18);
                if (balloonTapLift > 0.1f) {
                    fillPaint.setColor(0x88ffd25a);
                    canvas.drawCircle(skyEvent.screenX + (balloon.getWidth() * bScale) / 2f,
                            skyEvent.screenY + bob + balloon.getHeight() * bScale * 0.72f, dp(10), fillPaint);
                }
                PixelCatSprites.drawPixelBitmap(canvas, balloon, skyEvent.screenX, skyEvent.screenY + bob, bScale, pixelPaint);
            }
            case BIRD_FLOCK -> {
                int fScale = Math.max(2, Math.round(dp(1.6f)));
                for (int i = 0; i < 5; i++) {
                    int row = (i + 1) / 2;
                    int side = (i % 2 == 0) ? 1 : -1;
                    float bx = skyEvent.screenX + row * dp(16);
                    float by = skyEvent.screenY + (i == 0 ? 0f : side * row * dp(7))
                            + (float) Math.sin(timeSec * 5f + i) * dp(2.5f);
                    Bitmap bird = PixelCatSprites.flockBird(((int) (timeSec * 6f + i * 2)) & 1);
                    PixelCatSprites.drawPixelBitmap(canvas, bird, bx, by, fScale, pixelPaint);
                }
            }
            case SHOOTING_STAR -> {
                float t = Math.max(0f, Math.min(1f, skyEvent.age / Math.max(0.1f, skyEvent.life)));
                float fade = (t < 0.2f) ? (t / 0.2f) : (1f - (t - 0.2f) / 0.8f);
                int headA = Math.round(255f * fade);
                fillPaint.setColor((headA << 24) | 0xfffce4);
                canvas.drawRect(skyEvent.screenX - px, skyEvent.screenY - px,
                        skyEvent.screenX + px * 1.4f, skyEvent.screenY + px * 1.4f, fillPaint);
                for (int s = 1; s <= 6; s++) {
                    int tailA = Math.round(210f * fade * (1f - s / 7f));
                    fillPaint.setColor((tailA << 24) | 0xf8e596);
                    float tx = skyEvent.screenX + s * dp(6.5f);
                    float ty = skyEvent.screenY - s * dp(3.0f);
                    float sz = Math.max(px * 0.6f, px * (1.25f - s * 0.14f));
                    canvas.drawRect(tx, ty, tx + sz, ty + sz, fillPaint);
                }
            }
        }
    }

    /** 동적 날씨(여우비 소나기·산들바람 꽃잎/민들레 홀씨·새벽 물안개) 효과 렌더링. */
    private void drawDynamicWeather(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo) {
        // 새벽(05~07시) 낮은 물안개 띠 연출
        int hr = LocalTime.now().getHour();
        if (hr >= 5 && hr <= 6) {
            fillPaint.setColor(0x28ffffff);
            for (int i = 0; i < 3; i++) {
                float mx = (((w * (0.2f + i * 0.36f) - scrollWorldPx * 0.25f - timeSec * dp(8)) % (w + dp(140)))
                        + (w + dp(140))) % (w + dp(140)) - dp(70);
                float my = h * (0.72f + i * 0.045f);
                canvas.drawRect(mx, my, mx + dp(110), my + px * 3, fillPaint);
            }
        }

        if (weatherIntensity <= 0.04f || currentWeather == AdventurePhysics.WeatherKind.CLEAR
                || currentWeather == AdventurePhysics.WeatherKind.STARFALL) return;

        if (currentWeather == AdventurePhysics.WeatherKind.SUNSHOWER) {
            boolean winterFlurry = "snow_peak".equals(world.id()) || "aurora_range".equals(world.id());
            if (winterFlurry) {
                int snowA = Math.round(210f * weatherIntensity);
                fillPaint.setColor((snowA << 24) | 0xffffff);
                for (int i = 0; i < 26; i++) {
                    float speed = dp(48 + (i % 5) * 14);
                    float ry = ((i * 57f + timeSec * speed) % (h * 0.92f));
                    float rx = (((i * 83f - timeSec * dp(32) + (float) Math.sin(timeSec * 2f + i) * dp(12)) % w) + w) % w;
                    canvas.drawRect(rx, ry, rx + px * 1.6f, ry + px * 1.6f, fillPaint);
                }
            } else {
                int dropAlpha = Math.round(135f * weatherIntensity);
                int dropColor = atmo.isNightMoon ? 0x99b8d8f0 : 0xcceaf6ff;
                fillPaint.setColor((dropAlpha << 24) | (dropColor & 0xffffff));
                for (int i = 0; i < 24; i++) {
                    float speed = dp(240 + (i % 5) * 32);
                    float ry = ((i * 71f + timeSec * speed) % (h * 0.92f));
                    float rx = (((i * 89f - timeSec * dp(68) - ry * 0.24f) % w) + w) % w;
                    canvas.drawRect(rx, ry, rx + Math.max(1.5f, px * 0.55f), ry + dp(9), fillPaint);
                }
            }
        } else if (currentWeather == AdventurePhysics.WeatherKind.BREEZE) {
            int leafAlpha = Math.round(215f * weatherIntensity);
            String wid = world.id();
            int c1 = switch (wid) {
                case "sakura_hill" -> 0xf7b8cc;
                case "autumn_mountain" -> 0xe06834;
                case "snow_peak", "aurora_range" -> 0xffffff;
                case "mushroom_valley" -> 0x7ef7e6;
                case "cloud_summit" -> 0xfff0a6;
                default -> 0x9bc97b;
            };
            int c2 = switch (wid) {
                case "sakura_hill" -> 0xffe4ed;
                case "autumn_mountain" -> 0xffcf54;
                case "snow_peak" -> 0xcceeff;
                case "aurora_range" -> 0x9ef7ea;
                default -> 0xfffdf5;
            };
            for (int i = 0; i < 14; i++) {
                fillPaint.setColor((leafAlpha << 24) | ((i % 2 == 0) ? c1 : c2));
                float speedX = dp(74 + (i % 4) * 18);
                float lx = (((w - (timeSec * speedX + i * 97f)) % (w + dp(40))) + (w + dp(40))) % (w + dp(40)) - dp(20);
                float ly = h * (0.36f + (i % 6) * 0.085f) + (float) Math.sin(timeSec * 3.1f + i * 1.4f) * dp(16);
                canvas.drawRect(lx, ly, lx + px * 1.6f, ly + px * 1.2f, fillPaint);
            }
        }
    }

    private void drawBackgroundRange(Canvas canvas, int w, int h, int step, float baseY, float amp,
                                     int color, float freq, float offsetX, float sy, boolean farLayer) {
        String wid = world.id();
        boolean cloudSea = "cloud_summit".equals(wid);
        boolean sharpAlpine = "snow_peak".equals(wid) || "aurora_range".equals(wid) || "blue_ridge".equals(wid);
        boolean snowCap = "snow_peak".equals(wid) || "aurora_range".equals(wid)
                || ("blue_ridge".equals(wid) && farLayer);
        int capColor = "aurora_range".equals(wid) ? 0xffd2f7f0 : 0xfff5fbff;

        for (int x = -step * 4; x < w + step * 4; x += step) {
            float nx = (x - offsetX) / Math.max(1f, w);
            float ridge;
            if (cloudSea) {
                // W9 구름 위 정상: 몽글몽글 부풀어 오른 구름 바다 실루엣!
                ridge = Math.abs((float) Math.sin(nx * Math.PI * (freq * 1.8f))) * 0.72f
                        + Math.abs((float) Math.cos(nx * Math.PI * (freq * 3.2f) + 0.8f)) * 0.28f;
            } else if (sharpAlpine) {
                // 설산·오로라·푸른 능선: 웅장하고 날렵한 알프스 봉우리!
                float tri1 = 1f - Math.abs(((nx * freq * 1.3f) % 2f + 2f) % 2f - 1f);
                float tri2 = 1f - Math.abs(((nx * freq * 2.4f + 0.55f) % 2f + 2f) % 2f - 1f);
                ridge = (tri1 * 0.72f + tri2 * 0.42f) * 1.25f - 0.18f;
            } else {
                ridge = (float) (Math.sin(nx * Math.PI * freq + 0.6) * 0.55
                        + Math.cos(nx * Math.PI * freq * 2.1) * 0.35);
            }
            int y = Math.round((baseY - ridge * amp + sy) / step) * step;
            fillPaint.setColor(color);
            canvas.drawRect(x, y, x + step, h, fillPaint);

            if (cloudSea) {
                fillPaint.setColor(farLayer ? 0xffffffff : 0xffeef7fc);
                canvas.drawRect(x, y, x + step, y + step * 2, fillPaint);
            } else if (snowCap && ridge > 0.42f) {
                int capH = Math.max(step, Math.round((ridge - 0.38f) * amp * 0.42f / step) * step);
                fillPaint.setColor(capColor);
                canvas.drawRect(x, y, x + step, y + capH, fillPaint);
            }
        }
    }

    /** W7 달빛 호수 전용: 원경 숲과 산길 사이에 잔잔히 빛나는 은빛 호수 수면 반사 띠. */
    private void drawMoonlightLakeSurface(Canvas canvas, int w, int h, int px, float sy) {
        int lakeTop = Math.round(h * 0.67f + sy);
        int lakeBottom = Math.round(h * 0.80f + sy);
        fillPaint.setColor(0xff1b3a59);
        canvas.drawRect(0, lakeTop, w, lakeBottom, fillPaint);
        fillPaint.setColor(0xff254d73);
        canvas.drawRect(0, lakeTop, w, lakeTop + px * 4, fillPaint);
        float moonX = celestialOrbit[3] > 0f ? celestialOrbit[3] : w * 0.52f;
        for (int row = 0; row < 6; row++) {
            int ry = lakeTop + px * (2 + row * 2);
            if (ry >= lakeBottom) break;
            float shimmerW = dp(38 - row * 4) + (float) Math.sin(timeSec * 2.8f + row * 1.3f) * dp(6);
            int alpha = Math.max(45, 165 - row * 20);
            fillPaint.setColor((alpha << 24) | 0xdcf4ff);
            canvas.drawRect(moonX - shimmerW * 0.5f, ry, moonX + shimmerW * 0.5f, ry + px, fillPaint);
        }
        // 호수 전체 잔잔한 별빛 물결
        for (int i = 0; i < 10; i++) {
            float wx = (((i * 67f - scrollWorldPx * 0.35f) % w) + w) % w;
            int wy = lakeTop + px * (2 + (i % 5) * 2);
            float pulse = 0.4f + 0.6f * (0.5f + 0.5f * (float) Math.sin(timeSec * 3.2f + i * 1.7f));
            fillPaint.setColor((Math.round(120f * pulse) << 24) | 0xfff5c0);
            canvas.drawRect(wx, wy, wx + px * 3, wy + px, fillPaint);
        }
    }

    private void drawDistantForest(Canvas canvas, int w, int h, int px, int treeColor, float offsetX, float sy) {
        String wid = world.id();
        int spacing = px * 11;
        int baseY = Math.round(h * 0.80f + sy);
        int first = (int) Math.floor((-offsetX - spacing * 2) / spacing);
        int last = (int) Math.ceil((w - offsetX + spacing * 2) / spacing);
        boolean winterSnow = "snow_peak".equals(wid) || "aurora_range".equals(wid);
        boolean mushroomForest = "mushroom_valley".equals(wid);
        boolean roundedCrown = "sakura_hill".equals(wid) || "autumn_mountain".equals(wid)
                || "cheese_village".equals(wid) || "cloud_summit".equals(wid);

        for (int idx = first; idx <= last; idx++) {
            int tx = Math.round(idx * spacing + offsetX);
            int treeH = px * (6 + (Math.abs(idx * 17) % 5));
            if (mushroomForest) {
                // W4 버섯 계곡: 원경 거대 갓버섯 실루엣!
                fillPaint.setColor(darken(treeColor, 0.25f));
                canvas.drawRect(tx + px * 2, baseY - treeH + px * 3, tx + px * 4, baseY, fillPaint);
                fillPaint.setColor(idx % 2 == 0 ? treeColor : lighten(treeColor, 0.14f));
                canvas.drawRect(tx, baseY - treeH + px, tx + px * 6, baseY - treeH + px * 4, fillPaint);
                canvas.drawRect(tx + px, baseY - treeH, tx + px * 5, baseY - treeH + px, fillPaint);
                fillPaint.setColor(0x668ef7e8);
                canvas.drawRect(tx + px * 2, baseY - treeH + px * 2, tx + px * 3, baseY - treeH + px * 3, fillPaint);
            } else if (roundedCrown) {
                // 벚꽃 언덕 · 단풍산 · 구름 정상 · 치즈 마을: 둥근 수관 + 마을 원경 지붕
                int c = ("autumn_mountain".equals(wid) && Math.abs(idx) % 2 == 0)
                        ? lighten(treeColor, 0.20f) : treeColor;
                fillPaint.setColor(c);
                canvas.drawRect(tx + px, baseY - treeH, tx + px * 6, baseY - treeH + px * 2, fillPaint);
                canvas.drawRect(tx, baseY - treeH + px * 2, tx + px * 7, baseY - px * 2, fillPaint);
                fillPaint.setColor(darken(c, 0.25f));
                canvas.drawRect(tx + px * 2, baseY - px * 3, tx + px * 4, baseY, fillPaint);
                if ("cheese_village".equals(wid) && Math.abs(idx) % 5 == 0) {
                    fillPaint.setColor(0xffb8594c);
                    canvas.drawRect(tx + px * 5, baseY - px * 7, tx + px * 9, baseY - px * 5, fillPaint);
                    fillPaint.setColor(0xffe8dfc8);
                    canvas.drawRect(tx + px * 5, baseY - px * 5, tx + px * 9, baseY, fillPaint);
                }
            } else {
                // 전나무/침엽수 숲 (눈꽃 설산·오로라 산맥은 꼭대기에 하얀 눈 모자!)
                fillPaint.setColor(treeColor);
                canvas.drawRect(tx + px * 2, baseY - treeH, tx + px * 4, baseY - treeH + px * 2, fillPaint);
                canvas.drawRect(tx + px, baseY - treeH + px * 2, tx + px * 5, baseY - treeH + px * 5, fillPaint);
                canvas.drawRect(tx, baseY - treeH + px * 5, tx + px * 6, baseY, fillPaint);
                if (winterSnow) {
                    fillPaint.setColor("aurora_range".equals(wid) ? 0xffd2faf0 : 0xfff5fbff);
                    canvas.drawRect(tx + px * 2, baseY - treeH, tx + px * 4, baseY - treeH + px * 2, fillPaint);
                    canvas.drawRect(tx + px, baseY - treeH + px * 2, tx + px * 5, baseY - treeH + px * 3, fillPaint);
                }
            }
        }
    }

    private void drawForegroundFoliage(Canvas canvas, int w, int h, int px,
                                       TimeAtmosphere atmo, float offsetX, float sy) {
        int fgBase = blendZoneColor(world.grassColor(), zoneGrassColor(prevZone), zoneGrassColor(currentZone));
        int fgGreen = applyTint(darken(fgBase, 0.24f), atmo, 0.45f);
        int fgLight = applyTint(lighten(fgBase, 0.12f), atmo, 0.42f);
        int flowerColor = switch (world.id()) {
            case "sakura_hill" -> 0xffffb3cf;
            case "mushroom_valley" -> 0xff7ef7e6;
            case "blue_ridge" -> 0xff80c8ff;
            case "autumn_mountain" -> 0xffe85a35;
            case "moonlight_lake" -> 0xffffeb75;
            case "snow_peak" -> 0xffffffff;
            case "cloud_summit" -> 0xffffe26b;
            case "aurora_range" -> 0xff85fae6;
            default -> 0xfff7e28b;
        };
        int spacing = Math.round(dp(64));
        int baseY = h + Math.round(sy * 0.25f);
        int first = (int) Math.floor((-offsetX - spacing) / spacing);
        int last = (int) Math.ceil((w - offsetX + spacing) / spacing);
        for (int idx = first; idx <= last; idx++) {
            int x = Math.round(idx * spacing + offsetX);
            int sway = minimalMode ? 0 : Math.round((float) Math.sin(timeSec * 2.2f + idx) * px * 0.5f);
            fillPaint.setColor(fgGreen);
            canvas.drawRect(x - px * 2, baseY - px * 2, x + px * 4, h, fillPaint);
            fillPaint.setColor(fgLight);
            canvas.drawRect(x - px + sway, baseY - px * 3, x + px * 2 + sway, baseY - px, fillPaint);
            if (Math.abs(idx) % 2 == 0) {
                fillPaint.setColor(flowerColor);
                canvas.drawRect(x + sway, baseY - px * 4, x + px * 2 + sway, baseY - px * 2, fillPaint);
            }
        }
    }

    private void drawParticles(Canvas canvas, int w, int h, int px, TimeAtmosphere atmo) {
        boolean isNightTime = atmo.isNightMoon || atmo.starAlpha >= 0.35f;
        float spanW = w + dp(56);
        String wid = world.id();

        // 1. 겨울 스테이지(눈꽃 설산 · 오로라 산맥): 낮/밤 상관없이 30개 눈송이·얼음결정! (여름 나비/벌 절대 미표시)
        if ("snow_peak".equals(wid) || "aurora_range".equals(wid)) {
            boolean aurora = "aurora_range".equals(wid);
            int count = aurora ? 28 : 34;
            for (int i = 0; i < count; i++) {
                float speedY = dp(26f + (i % 5) * 9f);
                float driftX = dp(10f + (i % 4) * 5f);
                float sy = ((i * 53f + timeSec * speedY) % (h * 0.94f));
                float sx = (((i * 97f - timeSec * driftX + (float) Math.sin(timeSec * 1.8f + i * 1.1f) * dp(16)) % w) + w) % w;
                float sz = (i % 4 == 0) ? px * 1.9f : ((i % 2 == 0) ? px * 1.35f : px * 0.95f);
                int snowCol = aurora && (i % 5 == 0) ? 0xd985fae6 : (aurora && (i % 7 == 0) ? 0xd9cfa8ff : 0xeeffffff);
                fillPaint.setColor(snowCol);
                canvas.drawRect(sx, sy, sx + sz, sy + sz, fillPaint);
                if (i % 6 == 0) {
                    fillPaint.setColor(0x88ffffff);
                    canvas.drawRect(sx - px * 0.6f, sy + sz * 0.3f, sx + sz + px * 0.6f, sy + sz * 0.7f, fillPaint);
                }
            }
            return;
        }

        // 2. 밤 시간대 또는 달빛 호수: 영롱한 반딧불이 + 달빛 나방
        if (isNightTime) {
            int fireflyCount = (fireflySwarmTimer > 0f || "moonlight_lake".equals(wid)) ? 24 : 11;
            for (int i = 0; i < fireflyCount; i++) {
                float drift = scrollWorldPx * (0.28f + (i % 3) * 0.08f) + timeSec * dp(5f + (i % 4) * 2.5f);
                float baseX = (w * (0.05f + (i * 0.095f)) - drift);
                float fx = ((baseX % spanW) + spanW) % spanW - dp(24)
                        + (float) Math.sin(timeSec * (1.2f + (i % 3) * 0.4f) + i * 1.9f) * dp(16);
                float swarmRise = fireflySwarmTimer > 0f ? (float) Math.sin(timeSec * 1.6f + i * 0.6f) * dp(26) : 0f;
                float fy = h * (0.46f + (i % 5) * 0.075f) - swarmRise
                        + (float) Math.cos(timeSec * (1.5f + (i % 4) * 0.3f) + i * 2.3f) * dp(18);
                float glow = 0.22f + 0.78f * (0.5f + 0.5f * (float) Math.sin(timeSec * (2.1f + (i % 4) * 0.55f) + i * 2.4f));

                int outerA = Math.round(54f * glow);
                fillPaint.setColor((outerA << 24) | 0xe9e57d);
                canvas.drawCircle(fx, fy, px * 3.4f, fillPaint);
                int midA = Math.round(135f * glow);
                fillPaint.setColor((midA << 24) | 0xf7f29c);
                canvas.drawCircle(fx, fy, px * 1.8f, fillPaint);
                int coreA = Math.round(255f * Math.min(1f, glow + 0.18f));
                fillPaint.setColor((coreA << 24) | 0xfffce0);
                canvas.drawRect(fx - px * 0.6f, fy - px * 0.6f, fx + px * 0.9f, fy + px * 0.9f, fillPaint);
            }

            int mothScale = Math.max(2, Math.round(dp(1.8f)));
            for (int i = 0; i < 3; i++) {
                int mFrame = ((int) (timeSec * 9f + i * 3)) & 1;
                Bitmap moth = PixelCatSprites.nightMoth(mFrame);
                float rawX = w * (0.20f + i * 0.33f) - scrollWorldPx * 0.42f - timeSec * dp(10 + i * 3);
                float mx = ((rawX % spanW) + spanW) % spanW - dp(24);
                float my = h * (0.54f + i * 0.08f) + (float) Math.sin(timeSec * (2.6f + i * 0.5f) + i * 2.1f) * dp(14);
                PixelCatSprites.drawPixelBitmap(canvas, moth, mx, my, mothScale, (i % 2 == 1), pixelPaint);
            }
            return;
        }

        // 3. 낮 스테이지별 고유 환경 입자!
        switch (wid) {
            case "sakura_hill" -> {
                // W3 벚꽃 언덕: 흩날리는 분홍·흰 벚꽃잎 24장 + 분홍 나비 3마리
                for (int i = 0; i < 24; i++) {
                    float pxX = (((i * 89f - timeSec * dp(26f + (i % 4) * 8f)
                            + (float) Math.sin(timeSec * 2.4f + i) * dp(14)) % w) + w) % w;
                    float pxY = ((i * 59f + timeSec * dp(24f + (i % 5) * 6f)) % (h * 0.90f));
                    fillPaint.setColor(i % 3 == 0 ? 0xeeffe6ef : (i % 2 == 0 ? 0xeef7a3c0 : 0xeeffbfd4));
                    canvas.drawRect(pxX, pxY, pxX + px * 1.8f, pxY + px * 1.2f, fillPaint);
                }
                int bfScale = Math.max(2, Math.round(dp(1.9f)));
                for (int i = 0; i < 3; i++) {
                    int bfFrame = ((int) (timeSec * 8f + i * 3)) & 1;
                    Bitmap bf = PixelCatSprites.butterfly(1, bfFrame);
                    float rawX = w * (0.16f + i * 0.30f) - scrollWorldPx * 0.36f - timeSec * dp(10);
                    float bx = ((rawX % spanW) + spanW) % spanW - dp(24);
                    float by = h * (0.48f + i * 0.08f) + (float) Math.cos(timeSec * 2.4f + i * 2f) * dp(14);
                    PixelCatSprites.drawPixelBitmap(canvas, bf, bx, by, bfScale, false, pixelPaint);
                }
            }
            case "autumn_mountain" -> {
                // W6 단풍산: 팔랑팔랑 떨어지는 빨강·주황·노랑 단풍잎 24장
                int[] leafColors = {0xeee85234, 0xeeff9d3b, 0xeeffd04d, 0xeec93d2b};
                for (int i = 0; i < 24; i++) {
                    float lx = (((i * 93f - timeSec * dp(30f + (i % 4) * 9f)
                            + (float) Math.sin(timeSec * 2.8f + i * 1.3f) * dp(18)) % w) + w) % w;
                    float ly = ((i * 61f + timeSec * dp(28f + (i % 5) * 7f)) % (h * 0.90f));
                    fillPaint.setColor(leafColors[i % leafColors.length]);
                    canvas.drawRect(lx, ly, lx + px * 2.0f, ly + px * 1.4f, fillPaint);
                }
            }
            case "mushroom_valley" -> {
                // W4 버섯 계곡: 지면에서 은은히 피어오르는 형광 민트·금빛 포자 22개!
                for (int i = 0; i < 22; i++) {
                    float sx = (((i * 79f - scrollWorldPx * 0.28f + (float) Math.sin(timeSec * 1.7f + i) * dp(14)) % w) + w) % w;
                    float sy = h * 0.92f - ((i * 51f + timeSec * dp(16f + (i % 4) * 5f)) % (h * 0.56f));
                    float pulse = 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(timeSec * 3.0f + i * 1.5f));
                    int rgb = (i % 3 == 0) ? 0x7ef7e6 : ((i % 3 == 1) ? 0xffe478 : 0xcfa3ff);
                    fillPaint.setColor((Math.round(90f * pulse) << 24) | rgb);
                    canvas.drawCircle(sx, sy, px * 2.4f, fillPaint);
                    fillPaint.setColor((Math.round(230f * pulse) << 24) | 0xffffff);
                    canvas.drawRect(sx - px * 0.5f, sy - px * 0.5f, sx + px * 0.8f, sy + px * 0.8f, fillPaint);
                }
            }
            case "blue_ridge" -> {
                // W5 푸른 능선: 시원하게 스쳐 지나가는 하얀 산바람 줄기 + 민들레 홀씨
                for (int i = 0; i < 7; i++) {
                    float wx = (((w - (timeSec * dp(130f + (i % 3) * 35f) + i * 145f)) % (w + dp(120)))
                            + (w + dp(120))) % (w + dp(120)) - dp(60);
                    float wy = h * (0.34f + (i % 5) * 0.09f) + (float) Math.sin(timeSec * 2.5f + i) * dp(6);
                    fillPaint.setColor(0x55ffffff);
                    canvas.drawRect(wx, wy, wx + dp(34 + (i % 3) * 14), wy + px * 0.9f, fillPaint);
                }
                for (int i = 0; i < 12; i++) {
                    float dx = (((w - (timeSec * dp(48f + (i % 4) * 12f) + i * 87f)) % w) + w) % w;
                    float dy = h * (0.42f + (i % 5) * 0.08f) + (float) Math.sin(timeSec * 2.2f + i) * dp(14);
                    fillPaint.setColor(0xccffffff);
                    canvas.drawRect(dx, dy, dx + px * 1.3f, dy + px * 1.3f, fillPaint);
                }
            }
            case "cloud_summit" -> {
                // W9 구름 위 정상: 반짝이는 황금 별가루 24개 + 떠다니는 작은 구름 조각
                for (int i = 0; i < 24; i++) {
                    float sx = (((i * 83f - scrollWorldPx * 0.25f - timeSec * dp(14f)) % w) + w) % w;
                    float sy = h * (0.30f + (i % 6) * 0.095f) + (float) Math.sin(timeSec * 2.0f + i * 1.4f) * dp(12);
                    float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(timeSec * 3.8f + i * 2.1f));
                    int col = (i % 2 == 0) ? 0xffe875 : 0xffffff;
                    fillPaint.setColor((Math.round(235f * tw) << 24) | col);
                    canvas.drawRect(sx - px, sy, sx + px * 2, sy + px, fillPaint);
                    canvas.drawRect(sx, sy - px, sx + px, sy + px * 2, fillPaint);
                }
            }
            case "green_forest" -> {
                // W2 초록숲: 흩날리는 초록 나뭇잎 14장 + 숲 나비 4마리
                for (int i = 0; i < 14; i++) {
                    float lx = (((i * 101f - timeSec * dp(22f + (i % 4) * 6f)) % w) + w) % w;
                    float ly = ((i * 67f + timeSec * dp(20f + (i % 3) * 6f)) % (h * 0.88f));
                    fillPaint.setColor(i % 2 == 0 ? 0xcc74cf7a : 0xcc4ba862);
                    canvas.drawRect(lx, ly, lx + px * 1.6f, ly + px * 1.1f, fillPaint);
                }
                int bfScale = Math.max(2, Math.round(dp(1.9f)));
                for (int i = 0; i < 4; i++) {
                    int bfFrame = ((int) (timeSec * (7.5f + (i % 3) * 1.4f) + i * 3)) & 1;
                    Bitmap bf = PixelCatSprites.butterfly(i % 3, bfFrame);
                    float vxDir = (i % 2 == 0) ? -1f : 0.45f;
                    float rawX = w * (0.12f + i * 0.24f) - scrollWorldPx * 0.36f + timeSec * dp(12f * vxDir);
                    float bx = ((rawX % spanW) + spanW) % spanW - dp(24);
                    float by = h * (0.48f + (i % 4) * 0.075f) + (float) Math.cos(timeSec * 2.3f + i * 1.8f) * dp(16);
                    PixelCatSprites.drawPixelBitmap(canvas, bf, bx, by, bfScale, vxDir > 0f, pixelPaint);
                }
            }
            default -> {
                // W1 거지 키우기 마을: 평화로운 나비 5마리 + 꽃밭 꿀벌 3마리
                int bfScale = Math.max(2, Math.round(dp(1.9f)));
                for (int i = 0; i < 5; i++) {
                    int bfFrame = ((int) (timeSec * (7.5f + (i % 3) * 1.4f) + i * 3)) & 1;
                    Bitmap bf = PixelCatSprites.butterfly(i % 3, bfFrame);
                    float vxDir = (i % 2 == 0) ? -1f : 0.45f;
                    float rawX = w * (0.12f + i * 0.21f) - scrollWorldPx * (0.34f + (i % 3) * 0.07f)
                            + timeSec * dp(12f * vxDir);
                    float bx = ((rawX % spanW) + spanW) % spanW - dp(24)
                            + (float) Math.sin(timeSec * (1.7f + i * 0.3f) + i) * dp(12);
                    float by = h * (0.46f + (i % 4) * 0.075f)
                            + (float) Math.cos(timeSec * (2.2f + (i % 3) * 0.4f) + i * 1.8f) * dp(16);
                    PixelCatSprites.drawPixelBitmap(canvas, bf, bx, by, bfScale, vxDir > 0f, pixelPaint);
                }
                int beeScale = Math.max(2, Math.round(dp(1.6f)));
                for (int i = 0; i < 3; i++) {
                    Bitmap beeBmp = PixelCatSprites.bee(((int) (timeSec * 14f + i * 2)) & 1);
                    float rawX = w * (0.18f + i * 0.31f) - scrollWorldPx * 0.55f;
                    float bex = ((rawX % spanW) + spanW) % spanW - dp(16)
                            + (float) Math.sin(timeSec * 4.5f + i * 2f) * dp(8);
                    float bey = h * (0.64f + (i % 2) * 0.09f) + (float) Math.cos(timeSec * 5.2f + i) * dp(8);
                    PixelCatSprites.drawPixelBitmap(canvas, beeBmp, bex, bey, beeScale, false, pixelPaint);
                }
            }
        }
    }

    /**
     * 대시보드 터치 시 표시되는 월별 소비 지형 차트 오버레이:
     * - 상단 월·일·금액 콜아웃 배지 + 지형 표면 하이라이트 핀
     * - 하단 고대비 X축 날짜 숫자 눈금(1일 · 5일 · 10일 · 15일 · 20일 · 25일 · 말일 + 선택일 강조 배지)
     */
    private void drawDayChartOverlay(Canvas canvas, int w, int h, float sy,
                                     List<TerrainEngine.DayPoint> points, int selectedIdx) {
        TerrainEngine.DayPoint point = points.get(selectedIdx);
        float padX = dp(16);
        float usableW = Math.max(dp(120), w - padX * 2f);
        float cycleW = Math.max(w * 1.45f, dp(520));
        float topY = h * 0.44f + sy;
        float bottomY = h * 0.80f + sy;
        float spanY = Math.max(dp(60), bottomY - topY);

        int daysInMonth = points.size();
        int[] landmarks = AdventurePhysics.chartLandmarkDays(daysInMonth);

        float axisBarTop = h - dp(122);
        float axisBarBottom = h - dp(94);
        float selX = padX + point.normalizedX() * usableW;
        float selNormH = sampleWorldHeight(points, point.normalizedX() * cycleW, cycleW);
        float selGroundY = bottomY - selNormH * spanY;

        // 1. 기준 날짜(1, 5, 10, 15, 20, 25, 말일) 은은한 세로 보조선
        fillPaint.setColor(0x28ffffff);
        for (int day : landmarks) {
            int idx = Math.max(0, Math.min(daysInMonth - 1, day - 1));
            float lx = padX + points.get(idx).normalizedX() * usableW;
            canvas.drawRect(lx - dp(0.5f), h * 0.50f, lx + dp(0.5f), axisBarTop, fillPaint);
        }

        // 2. 선택 날짜 세로 가이드 핀 + 지형 위 강조 마커
        float pillCy = h * 0.43f;
        fillPaint.setColor(0xccfffbf0);
        canvas.drawRect(selX - dp(1f), pillCy + dp(15), selX + dp(1f), axisBarTop, fillPaint);

        fillPaint.setColor(0xfffffdf7);
        canvas.drawCircle(selX, selGroundY, dp(5.5f), fillPaint);
        fillPaint.setColor(0xffd9703c);
        canvas.drawCircle(selX, selGroundY, dp(3.2f), fillPaint);

        // 3. 상단 월·일·금액 콜아웃 배지 (고대비 외곽선 포함)
        String amount = hideAmounts ? "숨김" : (WON.format(point.expense()) + "원");
        String monthPrefix = terrain.month() != null ? (terrain.month().getMonthValue() + "월 ") : "";
        String label = monthPrefix + point.dayOfMonth() + "일 · " + amount;
        float textW = textPaint.measureText(label);
        float pillW = textW + dp(26);
        float pillH = dp(32);
        float cx = Math.max(pillW / 2f + dp(10), Math.min(w - pillW / 2f - dp(10), selX));
        tooltipRect.set(cx - pillW / 2f, pillCy - pillH / 2f, cx + pillW / 2f, pillCy + pillH / 2f);

        fillPaint.setColor(0xf5fffbf0);
        canvas.drawRoundRect(tooltipRect, dp(16), dp(16), fillPaint);
        strokePaint.setColor(0x48203028);
        canvas.drawRoundRect(tooltipRect, dp(16), dp(16), strokePaint);
        textPaint.setColor(0xff1b2b23);
        canvas.drawText(label, tooltipRect.left + dp(13), tooltipRect.centerY() + dp(4.5f), textPaint);

        // 4. 하단 고대비 월별 날짜 X축 눈금 바
        axisBarRect.set(dp(8), axisBarTop, w - dp(8), axisBarBottom);
        fillPaint.setColor(0xdc16231d);
        canvas.drawRoundRect(axisBarRect, dp(14), dp(14), fillPaint);
        strokePaint.setColor(0x40ffffff);
        canvas.drawRoundRect(axisBarRect, dp(14), dp(14), strokePaint);

        float textBaselineY = axisBarRect.centerY() + dp(4f);
        for (int day : landmarks) {
            int idx = Math.max(0, Math.min(daysInMonth - 1, day - 1));
            float lx = padX + points.get(idx).normalizedX() * usableW;
            // 작은 눈금선 표시
            fillPaint.setColor(0x88e6f0ea);
            canvas.drawRect(lx - dp(0.7f), axisBarTop + dp(2), lx + dp(0.7f), axisBarTop + dp(5.5f), fillPaint);
            // 선택 날짜 배지와 너무 가까우면 숫자 겹침 방지
            if (Math.abs(lx - selX) < dp(24)) continue;
            float clampedX = Math.max(axisBarRect.left + dp(16), Math.min(axisBarRect.right - dp(16), lx));
            axisTextPaint.setColor(0xffeaf2ec);
            canvas.drawText(day + "일", clampedX, textBaselineY, axisTextPaint);
        }

        // 선택된 날짜를 X축 위 밝은 라임·골드 배지로 강조 표시
        String selDayText = point.dayOfMonth() + "일";
        float chipW = Math.max(dp(34), axisTextPaint.measureText(selDayText) + dp(14));
        float chipCx = Math.max(axisBarRect.left + chipW / 2f + dp(4),
                Math.min(axisBarRect.right - chipW / 2f - dp(4), selX));
        axisChipRect.set(chipCx - chipW / 2f, axisBarTop + dp(3), chipCx + chipW / 2f, axisBarBottom - dp(3));
        fillPaint.setColor(0xffb8f24d);
        canvas.drawRoundRect(axisChipRect, dp(11), dp(11), fillPaint);
        axisTextPaint.setColor(0xff14241b);
        canvas.drawText(selDayText, chipCx, textBaselineY, axisTextPaint);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (terrain == null || terrain.points().isEmpty()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = event.getX();
                downY = event.getY();
                scrubbing = false;
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (!scrubbing && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                    scrubbing = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (scrubbing) {
                    selectDayAtX(event.getX());
                    return true;
                }
                return true;
            }
            case MotionEvent.ACTION_UP -> {
                if (scrubbing) {
                    scrubbing = false;
                    return true;
                }
                // Check if user tapped 거지 키우기 directly! (잠자는 중 터치하면 반갑게 깨어남)
                float pad = dp(18);
                if (event.getX() >= catDrawX - pad && event.getX() <= catDrawX + catDrawW + pad
                        && event.getY() >= catDrawY - pad && event.getY() <= catDrawY + catDrawH + pad) {
                    catSleepUntilMs = 0L;
                    catSleepingOnRestSpot = false;
                    petUntilMs = System.currentTimeMillis() + 1800L;
                    SsmHaptics.confirm(this);
                    AdventureDex.playSfx(getContext(), "pet");
                    if (listener != null) listener.onCatPetted();
                    invalidate();
                    return true;
                }
                // 뒤따라오는 황금 돼지저금통 탭 -> 통통 점프 + 정체 안내!
                if (exploredDayIndex < 0 && piggyDrawW > 0f) {
                    float pPad = dp(14);
                    if (event.getX() >= piggyDrawLeft - pPad && event.getX() <= piggyDrawLeft + piggyDrawW + pPad
                            && event.getY() >= piggyDrawTop - pPad && event.getY() <= piggyDrawTop + piggyDrawH + pPad) {
                        piggyHopTimer = 0.45f;
                        SsmHaptics.confirm(this);
                        AdventureDex.playSfx(getContext(), "treasure");
                        for (int k = 0; k < 4; k++) {
                            spawnColoredPuff(scrollWorldPx - dp(44) + dp(-8 + k * 5), dp(18),
                                    dp(-14 + k * 9), dp(24), 0.5f, 2, 0xffe066);
                        }
                        if (listener != null) {
                            listener.onCatSpeech("🐷 황금 돼지저금통! 무지출·예산 여유 상태라 뒤따라오며 보너스 코인(+1●)을 모아준다냥!");
                        }
                        invalidate();
                        return true;
                    }
                }
                // ③ 충동구매 유혹 상인(또는 말풍선) 탭 -> 유혹 격퇴 + 절약 코인(+3● · +5XP) 즉시 적립!
                if (exploredDayIndex < 0 && activeMerchant.active && !activeMerchant.rejected) {
                    float mPad = dp(14);
                    boolean hitBody = activeMerchant.drawW > 0f
                            && event.getX() >= activeMerchant.drawLeft - mPad
                            && event.getX() <= activeMerchant.drawLeft + activeMerchant.drawW + mPad
                            && event.getY() >= activeMerchant.drawTop - mPad
                            && event.getY() <= activeMerchant.drawTop + activeMerchant.drawH + mPad;
                    boolean hitBubble = activeMerchant.bubbleW > 0f
                            && event.getX() >= activeMerchant.bubbleLeft - mPad
                            && event.getX() <= activeMerchant.bubbleLeft + activeMerchant.bubbleW + mPad
                            && event.getY() >= activeMerchant.bubbleTop - mPad
                            && event.getY() <= activeMerchant.bubbleTop + activeMerchant.bubbleH + mPad;
                    if (hitBody || hitBubble) {
                        activeMerchant.rejected = true;
                        activeMerchant.active = false;
                        activeCatEmote = PixelCatSprites.EmoteKind.STAR;
                        greetUntilMs = System.currentTimeMillis() + 2400L;
                        for (int k = 0; k < 6; k++) {
                            spawnColoredPuff(activeMerchant.worldX + dp(-12 + k * 5), dp(18),
                                    dp(-24 + k * 10), dp(28 + (k % 3) * 10), 0.65f, 2, 0xffe066);
                        }
                        AdventureDex.recordDiscovery(getContext(), "wonder_TEMPTATION_DEFEND");
                        AdventureDex.claimTemptationDefense(getContext());
                        int bossDmg = (partnerSpecies != null && partnerSpecies.worldIndex() >= 3 && partnerSpecies.worldIndex() <= 5) ? 18 : 14;
                        boolean bossDefeated = WorldAdventureEngine.dealBossDamage(getContext(), bossDmg, java.time.LocalDate.now());
                        SsmHaptics.confirm(this);
                        AdventureDex.playSfx(getContext(), "treasure");
                        if (listener != null) {
                            listener.onCatSpeech(bossDefeated
                                    ? "유혹 격퇴로 주간 소비 보스 토벌! 모험 탭에서 +50● 받자냥!"
                                    : activeMerchant.rejectReply);
                            listener.onRewardUpdated();
                        }
                        invalidate();
                        return true;
                    }
                }
                // ⑤ 길 위 보물지도 유리병 조각 탭 -> 즉시 획득!
                if (exploredDayIndex < 0 && activeMapPiece.active && activeMapPiece.drawW > 0f) {
                    float mpPad = dp(16);
                    if (event.getX() >= activeMapPiece.drawLeft - mpPad
                            && event.getX() <= activeMapPiece.drawLeft + activeMapPiece.drawW + mpPad
                            && event.getY() >= activeMapPiece.drawTop - mpPad
                            && event.getY() <= activeMapPiece.drawTop + activeMapPiece.drawH + mpPad) {
                        SsmHaptics.confirm(this);
                        collectActiveMapPiece(System.currentTimeMillis(), getWidth());
                        invalidate();
                        return true;
                    }
                }
                // ① 월드 10단계 고유 기믹 오브젝트 탭 (우체통·도토리·낙엽더미 등)
                if (exploredDayIndex < 0 && activeGimmick.active && !activeGimmick.triggered && activeGimmick.drawW > 0f) {
                    float gPad = dp(16);
                    if (event.getX() >= activeGimmick.drawLeft - gPad
                            && event.getX() <= activeGimmick.drawLeft + activeGimmick.drawW + gPad
                            && event.getY() >= activeGimmick.drawTop - gPad
                            && event.getY() <= activeGimmick.drawTop + activeGimmick.drawH + gPad) {
                        SsmHaptics.confirm(this);
                        triggerWorldGimmickTap(System.currentTimeMillis());
                        invalidate();
                        return true;
                    }
                }
                // ④ 길 위 '내 소비 이정표' 탭 -> 해당 거래 상세 바로 열기!
                if (exploredDayIndex < 0 && activeSignpost.active && activeSignpost.tx != null
                        && activeSignpost.drawW > 0f) {
                    float sPad = dp(12);
                    if (event.getX() >= activeSignpost.drawLeft - sPad
                            && event.getX() <= activeSignpost.drawLeft + activeSignpost.drawW + sPad
                            && event.getY() >= activeSignpost.drawTop - sPad
                            && event.getY() <= activeSignpost.drawTop + activeSignpost.drawH + sPad) {
                        SsmHaptics.tick(this);
                        if (listener != null) listener.onInspectTransaction(activeSignpost.tx);
                        return true;
                    }
                }
                // 낮 하늘 열기구 터치 -> 불꽃 점화 + 위로 살짝 떠오름!
                if (exploredDayIndex < 0 && skyEvent.active && skyEvent.kind == SkyEventKind.BALLOON
                        && Math.abs(event.getX() - (skyEvent.screenX + dp(15))) < dp(32)
                        && Math.abs(event.getY() - (skyEvent.screenY + dp(18))) < dp(36)) {
                    balloonTapLift = 1.0f;
                    activeCatEmote = PixelCatSprites.EmoteKind.HEART;
                    greetUntilMs = System.currentTimeMillis() + 1500L;
                    SsmHaptics.tick(this);
                    invalidate();
                    return true;
                }
                // 낮 구름 터치 -> 통통 튀며 꽃잎/빗방울 떨어짐!
                if (exploredDayIndex < 0 && event.getY() <= getHeight() * 0.44f) {
                    TimeAtmosphere tapAtmo = computeAtmosphere(world, LocalTime.now());
                    if (tapAtmo.isNightMoon || tapAtmo.starAlpha >= 0.35f) {
                        // 밤하늘 빈 곳 터치 -> 별똥별 즉시 소환 (+ W10 오로라 산맥은 오로라 소원 파동!)
                        spawnShootingStarAt(event.getX(), event.getY(), System.currentTimeMillis());
                        if ("aurora_range".equals(world.id())) {
                            miniAuroraTimer = Math.max(miniAuroraTimer, 14f);
                            if (listener != null) listener.onCatSpeech("오로라에 절약 소원을 빌었다냥!");
                        }
                        SsmHaptics.tick(this);
                        invalidate();
                        return true;
                    }
                    // W3 벚꽃 언덕 하늘 탭 -> 벚꽃잎 회오리!
                    if ("sakura_hill".equals(world.id())) {
                        for (int k = 0; k < 12; k++) {
                            spawnColoredPuff(scrollWorldPx + dp(-60 + k * 14), dp(68 + (k % 3) * 18),
                                    dp(-14 + (k % 4) * 9), dp(-18 - (k % 3) * 6), 1.1f, 2, 0xffb8d2);
                        }
                        activeCatEmote = PixelCatSprites.EmoteKind.HEART;
                        greetUntilMs = System.currentTimeMillis() + 1800L;
                        SsmHaptics.tick(this);
                        invalidate();
                        return true;
                    }
                    for (int ci = 0; ci < 4; ci++) {
                        if (Math.abs(event.getX() - (cloudDrawX[ci] + dp(28))) < dp(38)
                                && Math.abs(event.getY() - (cloudDrawY[ci] + dp(12))) < dp(24)) {
                            cloudBounceIdx = ci;
                            cloudBounceTimer = 1.0f;
                            for (int k = 0; k < 4; k++) {
                                spawnColoredPuff(scrollWorldPx - dp(30) + k * dp(22), dp(80),
                                        dp(-8 + k * 5), dp(-24), 0.75f, 2, 0xf7c6d4);
                            }
                            SsmHaptics.tick(this);
                            invalidate();
                            return true;
                        }
                    }
                }
                // ② 돌발 황금 영수증 고블린 탭 -> 보따리 폭발! 코인 분수 + 유물 조각 보상!!
                if (exploredDayIndex < 0 && goldGoblinActive && !goldGoblinRect.isEmpty()
                        && goldGoblinRect.contains(event.getX(), event.getY())) {
                    goldGoblinActive = false;
                    goldGoblinCooldown = 34f + rng.nextFloat() * 18f;
                    int loot = 38 + rng.nextInt(28);
                    SsmGameEngine.grantReward(getContext(), "goblin:" + System.currentTimeMillis(),
                            "gold_goblin", 35, loot, java.time.LocalDate.now().toString());
                    SsmHaptics.confirm(this);
                    AdventureDex.playSfx(getContext(), "treasure");
                    pixelVfx.spawnParryCounter(event.getX(), event.getY(), dp(2.8f));
                    spawnDamagePop(goldGoblinWorldX, dp(48f), "황금 보따리! +" + loot + "●!", 0xfff8d85c, true);
                    if (listener != null) listener.onCatSpeech("황금 영수증 도둑을 잡았다냥! +" + loot + "● 대박이다냥!");
                    return true;
                }
                // ⚔️ 3번: 보스 강공격 전조 중 화면/배너 탭 -> 즉시 저스트 패링 성공!!
                if (exploredDayIndex < 0 && bossTelegraphTimer > 0f && catKoTimer <= 0f
                        && (parryBannerRect.contains(event.getX(), event.getY()) || event.getY() > hudBottomPx)) {
                    executeJustParry();
                    return true;
                }
                // 👑 보스 재도전 버튼 탭 -> 즉시 보스전 돌입!
                if (exploredDayIndex < 0 && bossRetryVisible && !bossRetryRect.isEmpty()
                        && bossRetryRect.contains(event.getX(), event.getY())) {
                    triggerBossChallengeNow();
                    return true;
                }
                // ⚔️ 충동소비 몬스터 직접 탭 -> 엄격한 지상/공중 규칙 준수 + 현실 물리 타격!
                if (exploredDayIndex < 0 && !minimalMode && combatSnap != null && catKoTimer <= 0f) {
                    float ePad = dp(18);
                    for (DefenseEnemy e : defEnemies) {
                        if (!e.active || e.drawW <= 0f) continue;
                        if (event.getX() >= e.drawLeft - ePad && event.getX() <= e.drawLeft + e.drawW + ePad
                                && event.getY() >= e.drawTop - ePad && event.getY() <= e.drawTop + e.drawH + ePad) {
                            if (e.aerial) {
                                // 공중 몬스터는 오직 동행 중인 공중(비행) 동물만 공격 가능!
                                IdleDefenseEngine.SquadMember flyer = null;
                                int flyerSlot = -1;
                                List<IdleDefenseEngine.SquadMember> sq = combatSnap.squad();
                                for (int fi = 0; fi < Math.min(IdleDefenseEngine.SQUAD_SIZE, sq.size()); fi++) {
                                    if (sq.get(fi).species().isFlyer()) {
                                        flyer = sq.get(fi);
                                        flyerSlot = fi;
                                        break;
                                    }
                                }
                                if (flyer == null) {
                                    SsmHaptics.tick(this);
                                    spawnDamagePop(e.worldX, dp(e.airLiftDp + 34f), "✈️ 공중 동물만 공격 가능!", 0xffffa65c, false);
                                    if (listener != null) {
                                        listener.onCatSpeech("✈️ 공중 몬스터는 비행 동물(새)을 동행시켜야 공격할 수 있다냥!");
                                    }
                                    invalidate();
                                    return true;
                                }
                                boolean crit = rng.nextFloat() < combatSnap.critChance() + 0.12f;
                                int tapDmg = Math.max(2, Math.round(flyer.attackPower() * 0.90f * (crit ? combatSnap.critMult() : 1.0f)));
                                if (CombatMotionTiming.canStart(squadLunge[flyerSlot])) {
                                    squadLunge[flyerSlot] = 1.0f;
                                    squadTargetWorldX[flyerSlot] = e.worldX;
                                    squadTargetLiftDp[flyerSlot] = e.airLiftDp;
                                }
                                SsmHaptics.tick(this);
                                spawnStrikeFx(PhysicalStrikeFx.TALON_PECK, squadBaseWorldX(flyer, flyerSlot), dp(58f),
                                        e.worldX, dp(e.airLiftDp + 16f), flyer.species().primary(), flyer.species().accent(), 0.30f);
                                applyDamageToEnemy(e, tapDmg, crit, dp(10f),
                                        AnimalCatalog.worldIndexOf(world != null ? world.id() : ""));
                                invalidate();
                                return true;
                            }
                            boolean crit = rng.nextFloat() < combatSnap.critChance() + 0.12f;
                            int tapDmg = Math.max(2, Math.round(combatSnap.catAttack() * 0.75f * (crit ? combatSnap.critMult() : 1.0f)));
                            catComboStep = (catComboStep + 1) % 3;
                            if (crit) catComboStep = 2;
                            startCatAttackMotion(e.worldX, crit);
                            SsmHaptics.tick(this);
                            spawnStrikeFx(catComboStep == 2 ? PhysicalStrikeFx.RAM_STOMP : PhysicalStrikeFx.CLAW_SWIPE,
                                    scrollWorldPx + dp(14), dp(18),
                                    e.worldX, dp(18), 0xfffff7d6, 0xfff8b84e, 0.28f);
                            applyDamageToEnemy(e, tapDmg, crit, dp(10f),
                                    AnimalCatalog.worldIndexOf(world != null ? world.id() : ""));
                            invalidate();
                            return true;
                        }
                    }
                }
                // 🐾 6번: 야생 동물 직접 탭 -> 간식 투척 영입(포획) & 희귀 성격(개체값) 추첨 + 조각 보너스!
                if (exploredDayIndex < 0) {
                    float aniPad = dp(18);
                    for (int i = 0; i < activeAnimals.size(); i++) {
                        AnimalEncounter ani = activeAnimals.get(i);
                        if (ani.drawW <= 0f) continue;
                        if (event.getX() >= ani.drawLeft - aniPad && event.getX() <= ani.drawLeft + ani.drawW + aniPad
                                && event.getY() >= ani.drawTop - aniPad && event.getY() <= ani.drawTop + ani.drawH + aniPad) {
                            ani.emote = rng.nextBoolean() ? PixelCatSprites.EmoteKind.HEART : PixelCatSprites.EmoteKind.STAR;
                            ani.emoteUntilMs = System.currentTimeMillis() + 2200L;
                            if (ani.behavior != AdventurePhysics.AnimalBehavior.FLY_SWOOP) {
                                ani.vy = dp(115);
                            } else {
                                ani.airOffsetY = Math.max(dp(24), ani.airOffsetY - dp(10));
                            }
                            SsmHaptics.confirm(this);
                            AdventureDex.playSfx(getContext(), "treasure");
                            if (ani.species != null) {
                                boolean firstFind = AdventureDex.recordDiscovery(getContext(), ani.species.dexId());
                                IdleDefenseEngine.AnimalTrait rolled = IdleDefenseEngine.rollAndSaveTrait(
                                        getContext(), ani.species.id(), true);
                                // Star shards are exclusive to gacha.
                                AddictiveGameEngine.recordAnimalEncounter(getContext(), ani.species.id(), ani.shiny, 1);
                                spawnDamagePop(ani.worldX, dp(ani.species.isFlyer() ? 72f : 32f),
                                        "🍖 " + rolled.emoji + rolled.label + " 친밀도+1", rolled.color, rolled == IdleDefenseEngine.AnimalTrait.ALPHA);
                                if (listener != null) {
                                    listener.onCatSpeech((firstFind ? "🍖 간식 영입 성공! " : "🍖 유대 강화! ")
                                            + "[" + rolled.emoji + rolled.label + "] "
                                            + (ani.shiny ? "✨ " : "") + ani.species.name() + " (친밀도+1)");
                                }
                            }
                            invalidate();
                            return true;
                        }
                    }
                }
                // ④ 지면 탭 -> 점프 콤보 러시 도약! (좌우 드래그 시에는 월별 소비 지형 차트 탐색 유지)
                if (exploredDayIndex < 0 && event.getY() > getHeight() * 0.44f) {
                    triggerManualJump();
                    invalidate();
                } else if (exploredDayIndex >= 0 && event.getY() > getHeight() * 0.44f) {
                    selectDayAtX(event.getX());
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL -> {
                scrubbing = false;
                return true;
            }
            default -> {
                return super.onTouchEvent(event);
            }
        }
    }

    private void selectDayAtX(float x) {
        List<TerrainEngine.DayPoint> points = terrain.points();
        float padX = dp(16);
        float usableW = Math.max(dp(120), getWidth() - padX * 2f);
        float norm = Math.max(0f, Math.min(1f, (x - padX) / usableW));
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            float d = Math.abs(points.get(i).normalizedX() - norm);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        if (best != exploredDayIndex) {
            exploredDayIndex = best;
            SsmHaptics.tick(this);
            if (listener != null) listener.onExploreDay(best);
            invalidate();
        }
    }

    private static int applyTint(int color, TimeAtmosphere atmo, float weight) {
        if (atmo.tintStrength <= 0.01f) return color;
        return lerpColor(color, atmo.tintColor, Math.min(0.75f, atmo.tintStrength * weight));
    }

    private static int lighten(int color, float amount) {
        return lerpColor(color, 0xffffffff, amount);
    }

    private static int darken(int color, float amount) {
        return lerpColor(color, 0xff000000, amount);
    }

    private static int lerpColor(int a, int b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xff, ar = (a >>> 16) & 0xff, ag = (a >>> 8) & 0xff, ab = a & 0xff;
        int ba = (b >>> 24) & 0xff, br = (b >>> 16) & 0xff, bg = (b >>> 8) & 0xff, bb = b & 0xff;
        return (Math.round(aa + (ba - aa) * c) << 24)
                | (Math.round(ar + (br - ar) * c) << 16)
                | (Math.round(ag + (bg - ag) * c) << 8)
                | Math.round(ab + (bb - ab) * c);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
