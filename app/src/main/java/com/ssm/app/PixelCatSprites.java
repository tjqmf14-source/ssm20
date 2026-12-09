package com.ssm.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.LruCache;

import java.util.EnumMap;

/**
 * Pure 8-bit 2D pixel art sprite sheet for "씀 3.0 — 치즈냥이의 소비 산행":
 * - 24x20 chubby cheese-tabby loaf cat with smooth curved striped tail & 15 poses
 * - Wearable reward/shop dress-up overlays (hats, ribbons, scarves, flower lei, mini packs)
 * - 4 animated little animal friends (bunny, bluebird, squirrel, baby chick)
 * - 4 pixel speech-bubble emotes (heart, music, exclamation, star)
 * - Rich pixel world props (layered pine & leafy trees, bushes, mushrooms, signposts, flowers, clouds)
 */
final class PixelCatSprites {
    static final int WIDTH = 24;
    static final int HEIGHT = 20;
    static final int FOOT_BASELINE_Y = 20;

    // Warm 8-bit indie-game palette
    private static final int K = 0xff2b1d16; // Warm dark espresso 1px outline
    private static final int E = 0xff1e1410; // Crisp dot eyes & :3 mouth
    private static final int O = 0xffe8883a; // Vibrant warm cheese-tangerine fur
    private static final int L = 0xfff8b24c; // Soft honey-gold chest tuft / beak / gold
    private static final int S = 0xffb85d24; // Rich cinnamon-caramel tabby stripes / squirrel
    private static final int D = 0xffd2722d; // Soft lower-belly shading
    private static final int P = 0xfff79ab0; // Soft rosy pink blush / ribbon / sakura
    private static final int G = 0xff467554; // Forest green tree mid / leaf / pack
    private static final int M = 0xff75a167; // Sunlit leaf highlight / moss scarf
    private static final int T = 0xff2a4d38; // Deep pine shadow
    private static final int Y = 0xfff8d55c; // Sunny yellow chick / star / note / flower
    private static final int B = 0xff62b6dc; // Sky bluebird / sky pack / Zzz
    private static final int A = 0xff9bd8f0; // Light sky highlight / sweat drop
    private static final int R = 0xffe85d68; // Berry red heart / mushroom cap / beanie
    private static final int W = 0xfffffdf7; // Warm pixel white (bunny / bubble / spots)
    private static final int C = 0xfff0e6d2; // Soft cream shadow
    private static final int N = 0xff7a5236; // Tree trunk / signpost wood
    private static final int U = 0xffa8774e; // Light wood highlight

    enum Pose {
        IDLE_0, IDLE_1, BLINK,
        WALK_0, WALK_1,
        CLIMB_0, CLIMB_1,
        DESCEND_0, DESCEND_1,
        JUMP_UP, JUMP_DOWN,
        TIRED_0, TIRED_1,
        HAPPY_0, HAPPY_1,
        SLEEP_0, SLEEP_1,
        PET, CELEBRATE,
        ATTACK_WINDUP, ATTACK_SWIPE, ATTACK_SLAM,
        RUN_0, RUN_1, JUMP_APEX, SKILL_UPPER, SKILL_SPIN, PARRY_GUARD
    }

    enum AnimalKind { BUNNY, BIRD, SQUIRREL, CHICK, FOX, HEDGEHOG, FROG, DUCK }

    enum EmoteKind { HEART, MUSIC, EXCL, STAR, BARK, ZZZ }

    private static final EnumMap<Pose, String[]> CAT_GRIDS = new EnumMap<>(Pose.class);
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(200);

    static {
        // Facing LEFT by default; flipped horizontally when marching RIGHT in side-scrolling adventure.
        // Smooth, plump S-curved striped tail flowing seamlessly from upper-right rump (zero gaps!).
        CAT_GRIDS.put(Pose.IDLE_0, new String[]{
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSK......KK...",
                "..KOOOSOSOOOSK....KOOK..",
                "..KOOOOOOOOOOK.....KSSK.",
                ".KOOEOOEOOEOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOKKKOKKKKOKKOK.....",
                "....KK..KK...KK..KK....."
        });
        CAT_GRIDS.put(Pose.IDLE_1, new String[]{
                "........................",
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOK.......KK..",
                "...KOSKKKKOSK......KOOK.",
                "..KOOOSOSOOOSK.....KSSK.",
                "..KOOOOOOOOOOK.....KOOK.",
                ".KOOEOOEOOEOOOKKKK.KSSK.",
                ".KOPOOEOEOOPOOSOSOKKOOK.",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOKKKOKKKKOKKOK.....",
                "....KK..KK...KK..KK....."
        });
        CAT_GRIDS.put(Pose.BLINK, new String[]{
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSK......KK...",
                "..KOOOSOSOOOSK....KOOK..",
                "..KOOOOOOOOOOK.....KSSK.",
                ".KOOSOOEOOSOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOKKKOKKKKOKKOK.....",
                "....KK..KK...KK..KK....."
        });
        CAT_GRIDS.put(Pose.WALK_0, new String[]{
                "........................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSK......KK...",
                "..KOOOSOSOOOSK....KOOK..",
                "..KOOOOOOOOOOK.....KSSK.",
                ".KOOEOOEOOEOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "...KOK..KOKKKOK..KOK....",
                "...KK....KK..KK...KK....",
                "........................"
        });
        CAT_GRIDS.put(Pose.WALK_1, new String[]{
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOK.......KK..",
                "...KOSKKKKOSK......KOOK.",
                "..KOOOSOSOOOSK.....KSSK.",
                "..KOOOOOOOOOOK.....KOOK.",
                ".KOOEOOEOOEOOOKKKK.KSSK.",
                ".KOPOOEOEOOPOOSOSOKKOOK.",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                ".....KOKKOKKKKOKKOK.....",
                ".....KK..KK..KK..KK....."
        });
        CAT_GRIDS.put(Pose.CLIMB_0, new String[]{
                "........................",
                "...K......K.............",
                "..KOK....KOK............",
                "..KOSKKKKOSK............",
                ".KOOOSOSOOOSK...........",
                ".KOOOOOOOOOOK...........",
                "KOOEOOEOOEOOOKKKK.......",
                "KOPOOEOEOOPOOSOSOKK.....",
                "KOOOOOOOOOOOOSOSOOOK....",
                "KOOOOLOLOOOOOOOOOOOKKK..",
                "KOOLLLLLOOOOOOOOOOOOKOK.",
                ".KDOOLLLLOOOOOOOOOOOKSSK",
                ".KDOOOLLOOOOOOOOOOOOKOK.",
                "..KDOOOOOOOOOOOOOOOOKSK.",
                ".KKSDOOOOOOOOOOOOOOSKK..",
                "KOK.KSDDOOOOOOOOOOOSK...",
                "KK...KSDOODDDODDDODSK...",
                ".....KOK..KKKKKKOKKOK...",
                ".....KK.......KOK..KOK..",
                "..............KK....KK.."
        });
        CAT_GRIDS.put(Pose.CLIMB_1, new String[]{
                "........................",
                "........................",
                "...K......K.............",
                "..KOK....KOK............",
                "..KOSKKKKOSK............",
                ".KOOOSOSOOOSK......KK...",
                ".KOOOOOOOOOOK.....KOOK..",
                "KOOEOOEOOEOOOKKKK..KSSK.",
                "KOPOOEOEOOPOOSOSOK.KOOK.",
                "KOOOOOOOOOOOOSOSOKKKSSK.",
                "KOOOOLOLOOOOOOOOOOOKOK..",
                "KOOLLLLLOOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                "..KSDDOOOOOOOOOOOOOSK...",
                "...KSDDOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "...KOK..KOK..KOK.KOK....",
                "...KK....KK..KK...KK...."
        });
        CAT_GRIDS.put(Pose.DESCEND_0, new String[]{
                "...................KK...",
                "..................KOOK..",
                "..................KSSK..",
                "...K......K.......KOOK..",
                "..KOK....KOK......KSSK..",
                "..KOSKKKKOSK......KOOK..",
                ".KOOOSOSOOOSK.....KSSK..",
                ".KOOOOOOOOOOK....KOOK...",
                "KOOEOOEOOEOOOKKKKKSK....",
                "KOPOOEOEOOPOOSOSOKOK....",
                "KOOOOOOOOOOOOSOSOOOK....",
                "KOOOOLOLOOOOOOOOOOOK....",
                "KOOLLLLLOOOOOOOOOOOK....",
                ".KDOOLLLLOOOOOOOOOOK....",
                ".KDOOOLLOOOOOOOOOOOK....",
                "..KDOOOOOOOOOOOOOOSK....",
                "..KSDDOOOOOOOOOOOSK.....",
                "..KSDOODDDODDDODSK.KOK..",
                ".KOK..KOKKKKKKKKK...KK..",
                ".KK....KK..............."
        });
        CAT_GRIDS.put(Pose.DESCEND_1, new String[]{
                "..................KK....",
                ".................KOOK...",
                "..................KSSK..",
                "....K......K......KOOK..",
                "...KOK....KOK.....KSSK..",
                "...KOSKKKKOSK.....KOOK..",
                "..KOOOSOSOOOSK....KSSK..",
                "..KOOOOOOOOOOK...KOOK...",
                ".KOOEOOEOOEOOOKKKKSK....",
                ".KOPOOEOEOOPOOSOSOKOK...",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                "..KDOOLLLLOOOOOOOOOOK...",
                "..KDOOOLLOOOOOOOOOOOK...",
                "..KDOOOOOOOOOOOOOOOSK...",
                "...KSDDOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOK.KOK..KOK.KOK....",
                "....KK...KK..KK...KK...."
        });
        CAT_GRIDS.put(Pose.JUMP_UP, new String[]{
                "...K......K.............",
                "..KOK....KOK............",
                "..KOSKKKKOSK............",
                ".KOOOSOSOOOSK...........",
                ".KOOOOOOOOOOK...........",
                "KOOEOOEOOEOOOKKK........",
                "KOPOOEOEOOPOOSOSKK......",
                "KOOOOOOOOOOOOSOSOKKK....",
                "KOOOOLOLOOOOOOOOOOOKK...",
                "KOOLLLLLOOOOOOOOOOOOKK..",
                ".KDOOLLLLOOOOOOOOOOOKOK.",
                "KKKDOOOLLOOOOOOOOOOOKSSK",
                "KOK.KDOOOOOOOOOOOOOOKOK.",
                ".KK.KSDDOOOOOOOOOOOOKSK.",
                "....KKSDDOOOOOOOOOOSKK..",
                ".....KOKSDOODDDODDDOSK..",
                ".....KK..KKKKKKKKK.KOK..",
                "..................KOKKK.",
                "..................KK....",
                "........................"
        });
        CAT_GRIDS.put(Pose.JUMP_DOWN, new String[]{
                "..................KK....",
                ".................KOOK...",
                "..................KSSK..",
                "....K......K......KOOK..",
                "...KOK....KOK.....KSSK..",
                "...KOSKKKKOSK.....KOOK..",
                "..KOOOSOSOOOSK....KSSK..",
                "..KOOOOOOOOOOK...KOOK...",
                ".KOOEOOEOOEOOOKKKKSK....",
                ".KOPOOEOEOOPOOSOSOKOK...",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                "..KDOOOLLOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "..KSDOODDDODDDODSK......",
                ".KOK..KOKKKKKKKKOK......",
                ".KK....KK.......KK......",
                "........................"
        });
        CAT_GRIDS.put(Pose.TIRED_0, new String[]{
                ".A......................",
                "AAA.....................",
                "AAA.....................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSK...........",
                "..KOOOSOSOOOSK..........",
                "..KOOOOOOOOOOK.....KK...",
                ".KOOSOOEOOSOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KKKKKKKKKKKKKKK.....",
                "........................"
        });
        CAT_GRIDS.put(Pose.TIRED_1, new String[]{
                "........................",
                ".A......................",
                "AAA.....................",
                "AAA.....................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSK...........",
                "..KOOOSOSOOOSK..........",
                "..KOOOOOOOOOOK......KK..",
                ".KOOSOOEOOSOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KKKKKKKKKKKKKKK.....",
                "........................"
        });
        CAT_GRIDS.put(Pose.HAPPY_0, new String[]{
                "..YY....................",
                "..Y.....................",
                ".YY.K......K............",
                ".YYOK....KOK.......KK...",
                "...KOSKKKKOSK.....KOOK..",
                "..KOOOSOSOOOSK.....KSSK.",
                "..KOOOOOOOOOOK.....KOOK.",
                ".KOOEOOEOOEOOOKKKK.KSSK.",
                ".KOPOOEOEOOPOOSOSOKKOOK.",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "...KOK..KOKKKOK..KOK....",
                "...KK....KK..KK...KK...."
        });
        CAT_GRIDS.put(Pose.HAPPY_1, new String[]{
                "........................",
                "..YY....................",
                "..Y.K......K............",
                ".YYOK....KOK......KK....",
                ".YYKOSKKKKOSK....KOOK...",
                "..KOOOSOSOOOSK.....KSSK.",
                "..KOOOOOOOOOOK.....KOOK.",
                ".KOOEOOEOOEOOOKKKK.KSSK.",
                ".KOPOOEOEOOPOOSOSOKKOOK.",
                ".KOOOOOOOOOOOOSOSOOOK...",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOKKKOKKKKOKKOK.....",
                "....KK..KK...KK..KK....."
        });
        CAT_GRIDS.put(Pose.SLEEP_0, new String[]{
                "........................",
                ".................AAA....",
                "...................A....",
                "..................A.....",
                ".................AAA....",
                "........................",
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOK...........",
                "...KOSKKKKOSKKKK........",
                "..KOOOSOSOOOSOSOKKK.....",
                "..KOOOOOOOOOSOSOOOOK....",
                ".KOOSOOEOOSOOOOOOOOOK...",
                ".KOPOOEOEOOPOOOOOOOOOK..",
                ".KOOLLLLOOOOOOOOOOOOOK..",
                ".KSDDOOOOOOOOOOOOOOOSK..",
                "..KSDDOOOOOOOOOOOOOSK...",
                "...KKKKKKKKKKKKKKKKK....",
                "........................"
        });
        CAT_GRIDS.put(Pose.SLEEP_1, new String[]{
                ".................AAA....",
                "...................A....",
                "..................A.....",
                ".................AAA....",
                "........................",
                "........................",
                "........................",
                "........................",
                "........................",
                "....K......K............",
                "...KOK....KOKKKK........",
                "...KOSKKKKOSOSOKKK......",
                "..KOOOSOSOOOSOSOOOOK....",
                ".KOOSOOEOOSOOOOOOOOOK...",
                ".KOPOOEOEOOPOOOOOOOOOK..",
                ".KOOLLLLOOOOOOOOOOOOOK..",
                ".KSDDOOOOOOOOOOOOOOOSK..",
                "..KSDDOOOOOOOOOOOOOSK...",
                "...KKKKKKKKKKKKKKKKK....",
                "........................"
        });
        CAT_GRIDS.put(Pose.PET, new String[]{
                ".....RR.RR..............",
                "....RRRRRRR.............",
                ".....RRRRR..............",
                "......RRR...............",
                "....K..R...K......KK....",
                "...KOK....KOK....KOOK...",
                "...KOSKKKKOSK.....KSSK..",
                "..KOOOSOSOOOSK....KOOK..",
                "..KOOOOOOOOOOK.....KSSK.",
                ".KOOSOOEOOSOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "....KOKKKOKKKKOKKOK.....",
                "....KK..KK...KK..KK....."
        });
        CAT_GRIDS.put(Pose.CELEBRATE, new String[]{
                ".Y...........Y..........",
                "YYY.........YYY.........",
                ".Y..K......K.Y....KK....",
                "...KOK....KOK....KOOK...",
                "...KOSKKKKOSK.....KSSK..",
                "..KOOOSOSOOOSK....KOOK..",
                "..KOOOOOOOOOOK.....KSSK.",
                ".KOOEOOEOOEOOOKKKK.KOOK.",
                ".KOPOOEOEOOPOOSOSOKKSSK.",
                ".KOOOOOOOOOOOOSOSOKKOOK.",
                ".KOOOOLOLOOOOOOOOOOOK...",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOLLOOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSDOODDDODDDODSK.....",
                "...KOK..KOKKKOK..KOK....",
                "...KK....KK..KK...KK...."
        });
        // ⚔️ 냥이 전용 3단 콤보 전투 포즈 (웅크리기 → 앞발 냥냥펀치/할퀴기 → 공중 양발 찍기!)
        CAT_GRIDS.put(Pose.ATTACK_WINDUP, new String[]{
                "........................",
                "........................",
                "........................",
                "........................",
                ".....KK....KK...........",
                "....KOOKKKKOOK..........",
                "...KOOOSOSOOOSK...KK....",
                "..KOOOOOOOOOOOK..KOOK...",
                ".KOOEOOEOOEOOOKKKKSSK...",
                ".KOPOOEOEOOPOOSOSOKOK...",
                ".KOOOOOOOOOOOOSOSOKK....",
                ".KOOLLLLLOOOOOOOOOOOK...",
                ".KDOOLLLLOOOOOOOOOOOK...",
                ".KDOOOOOOOOOOOOOOOOOK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                ".KSDDOOOOOOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                "...KSOODDDODDDODOSK.....",
                "...KOOOKKKOKKKKOOOK.....",
                "...KKKK..KK...KKKK......"
        });
        CAT_GRIDS.put(Pose.ATTACK_SWIPE, new String[]{
                "........................",
                "...KK....KK.............",
                "..KOOKKKKOOK............",
                ".KOOOSOSOOOSK......KK...",
                ".KOOOOOOOOOOK.....KOOK..",
                "KOOEOOEOOEOOOKKKK..KSSK.",
                "KOPOOEOEOOPOOSOSOK.KOOK.",
                "KOOOOOOOOOOOOSOSOKKSSK..",
                "WKOOOOLOLOOOOOOOOOKOK...",
                "WWKKKLLLLLOOOOOOOOOOK...",
                "W.KOOKLLLLOOOOOOOOOOK...",
                "...KK.KDOOOOOOOOOOOOK...",
                "......KDOOOOOOOOOOOOK...",
                "......KSDDOOOOOOOOOSK...",
                ".......KSDDOOOOOOOSK....",
                "........KSDOODDDOSK.....",
                "........KOKK...KKOK.....",
                ".......KOK......KOK.....",
                ".......KK........KK.....",
                "........................"
        });
        CAT_GRIDS.put(Pose.ATTACK_SLAM, new String[]{
                "........................",
                "...KK....KK.............",
                "..KOOKKKKOOK............",
                ".KOOOSOSOOOSK...........",
                ".KOOOOOOOOOOK......KKK..",
                "KOOEOOEOOEOOOKKKK.KOOSK.",
                "KOPOOEOEOOPOOSOSOKKOOK..",
                "KOOOOOOOOOOOOSOSOKKK....",
                ".KOOOOLOLOOOOOOOOOOK....",
                ".KOOLLLLLOOOOOOOOOOK....",
                "WKKOOLLLLOOOOOOOOOOK....",
                "WWKDOOOOOOOOOOOOOOSK....",
                ".WWKSDDOOOOOOOOOOSK.....",
                "..W.KSDDOOOOOOOOSK......",
                "....KK.KSDOODDOSK.......",
                "........KK...KKOK.......",
                "..............KOK.......",
                "...............KK.......",
                "........................",
                "........................"
        });
        // 전력질주 포즈 1: 낮게 엎드려 귀를 젖히고 꼬리를 수평으로 뻗으며 앞발을 힘차게 내딛는 스프린트! (발끝 y=19 지면 밀착)
        CAT_GRIDS.put(Pose.RUN_0, new String[]{
                "........................",
                "........................",
                "........................",
                "........................",
                "........................",
                "....KK....KK............",
                "...KOOKKKKOOK...........",
                "..KOOOSOSOOOSK..........",
                ".KOOOOOOOOOOOOK.........",
                "KOOEOOEOOEOOOKKKK.......",
                "KOPOOEOEOOPOOSOSOKKKKK..",
                "KOOOOOOOOOOOOSOSOOOSOSK.",
                ".KOOOOLOLOOOOOOOOOOOKKK.",
                ".KOOLLLLLOOOOOOOOOOOK...",
                "..KDOOLLLLOOOOOOOOOSK...",
                "..KSDDOOOOOOOOOOOOSK....",
                ".KOKSDDOODDDODDDOSKOK...",
                "KOK..KK......KK...KKOK..",
                "KK..................KK..",
                "........................"
        });
        // 전력질주 포즈 2: 공중 도약 스트라이드(네 발이 모아지며 몸이 쭉 뻗는 질주 중간 프레임!)
        CAT_GRIDS.put(Pose.RUN_1, new String[]{
                "........................",
                "........................",
                "........................",
                "........................",
                "....KK....KK............",
                "...KOOKKKKOOK...........",
                "..KOOOSOSOOOSK..........",
                ".KOOOOOOOOOOOOK.........",
                "KOOEOOEOOEOOOKKKK.......",
                "KOPOOEOEOOPOOSOSOKKKK...",
                "KOOOOOOOOOOOOSOSOOOSOK..",
                ".KOOOOLOLOOOOOOOOOOOKK..",
                ".KOOLLLLLOOOOOOOOOOOK...",
                "..KDOOLLLLOOOOOOOOOSK...",
                "...KSDDOOOOOOOOOOOSK....",
                "....KSDDOODDDODDOSK.....",
                ".....KKOKK....KKOK......",
                ".......KOK...KOK........",
                "........KK...KK.........",
                "........................"
        });
        // 공중 정점 덤블링 포즈: 점프 최고점에서 동그랗게 말린 귀여운 공중 부유!
        CAT_GRIDS.put(Pose.JUMP_APEX, new String[]{
                "........................",
                ".....K......K...........",
                "....KOK....KOK..........",
                "....KOSKKKKOSK..........",
                "...KOOOSOSOOOSK....KK...",
                "...KOOOOOOOOOOK...KOOK..",
                "..KOOEOOEOOEOOOKK.KSSK..",
                "..KOPOOEOEOOPOOSKKOOK...",
                "..KOOOOOOOOOOOOSOSOK....",
                "..KOOOOLOLOOOOOOOOOK....",
                "...KOOLLLLLOOOOOOOSK....",
                "...KDOOLLLLOOOOOOSK.....",
                "....KSDDOOOOOOOOSK......",
                ".....KSDOODDDODSK.......",
                "......KKOK..KKOK........",
                ".......KK....KK.........",
                "........................",
                "........................",
                "........................",
                "........................"
        });
        // 통통 냥펀치 어퍼컷 포즈: 팔이 길어지지 않고 귀여운 통통 앞발을 볼 옆으로 힘껏 치켜올린 도약 펀치!
        CAT_GRIDS.put(Pose.SKILL_UPPER, new String[]{
                "........................",
                "..YY....................",
                ".YWWY..K......K.........",
                "..YY..KOK....KOK........",
                "......KOSKKKKOSK........",
                ".....KOOOSOSOOOSK.......",
                "..KK.KOOOOOOOOOOK....KK.",
                ".KLLKKOOEOOEOOEOOKK.KOOK",
                ".KOOLKOPOOEOEOOPOOK.KSSK",
                "..KKOKOOOOOOOOOOOSKKOOK.",
                "....KOOOOLOLOOOOOOOSOK..",
                "....KOOLLLLLOOOOOOOOK...",
                ".....KDOOLLLLOOOOOOSK...",
                ".....KSDDOOOOOOOOOOSK...",
                "......KSDDOOOOOOOOSK....",
                ".......KSDOODDDODSK.....",
                ".......KOK....KOK.......",
                ".......KK......KK.......",
                "........................",
                "........................"
        });
        // 360도 황금 회오리 냥스핀 스킬 포즈: 양발과 꼬리에 황금 기류를 두르고 회전 베기!
        CAT_GRIDS.put(Pose.SKILL_SPIN, new String[]{
                ".......YYYYYYYY.........",
                "....YYYWWWWWWWWYYY......",
                "...Y.K....K.......Y.....",
                "....KOK..KOK............",
                "...KOSKKKKOSK......YY...",
                "..KOOOSOSOOOSK....YWWY..",
                ".KOOEOOEOOEOOOKK...YY...",
                ".KOPOOEOEOOPOOSOK.......",
                "YYKOOOOOOOOOOOSOSOKKK...",
                "WWKOOOOLOLOOOOOOOOOSOK..",
                "YYKOOLLLLLOOOOOOOOOOSK..",
                "..KDOOLLLLOOOOOOOOOSK...",
                "...KSDDOOOOOOOOOOOSK....",
                "....KSDOODDDODDDOSK.....",
                ".....KOKKK....KKOK......",
                "......KK.......KK.......",
                "....YYYYYYYYYYYYYY......",
                "......YYYYYYYYYY........",
                "........................",
                "........................"
        });
        // 보스 패링 황금 가드 포즈: 앞발을 교차해 방어 자세를 취하고 황금 방패 섬광 발동!
        CAT_GRIDS.put(Pose.PARRY_GUARD, new String[]{
                "........................",
                "..YY....................",
                ".YWWY...K......K........",
                ".YWWY..KOK....KOK.......",
                ".YWWY..KOSKKKKOSK.......",
                ".YWWY.KOOOSOSOOOSK..KK..",
                ".YWWY.KOOOOOOOOOOK.KOOK.",
                ".YWWYKOOEOOEOOEOOOKKSSK.",
                ".YWWYKOPOOEOEOOPOOSKOOK.",
                ".YWWYKOOOOOOOOOOOOSOSK..",
                ".YWWY.KOOOOLOLOOOOOOOK..",
                ".YWWY.KOOLLLLLOOOOOOOK..",
                "..YY..KDOOLLLLOOOOOOOK..",
                "......KSDDOOOOOOOOOOSK..",
                ".......KSDDOOOOOOOOSK...",
                "........KSDOODDDODSK....",
                "........KOKKKOKKKOK.....",
                "........KK..KK..KK......",
                "........................",
                "........................"
        });
    }

    private PixelCatSprites() {}

    static Paint pixelPaint() {
        Paint paint = new Paint();
        paint.setAntiAlias(false);
        paint.setFilterBitmap(false);
        paint.setDither(false);
        return paint;
    }

    private static volatile String activeSkinId = "cheese";

    static void setActiveSkin(String skinId) {
        activeSkinId = (skinId == null || skinId.isEmpty()) ? "cheese" : skinId;
    }

    static Bitmap cat(Pose pose, String hatId, String scarfId, String packId) {
        return cat(pose, hatId, scarfId, packId, activeSkinId);
    }

    static Bitmap cat(Pose pose, String hatId, String scarfId, String packId, String skinId) {
        String skin = (skinId == null || skinId.isEmpty()) ? "cheese" : skinId;
        String key = pose.name() + "|" + safe(hatId) + "|" + safe(scarfId) + "|" + safe(packId) + "|" + skin;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;

        Bitmap bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        String[] grid = CAT_GRIDS.get(pose);
        if (grid == null) grid = CAT_GRIDS.get(Pose.IDLE_0);

        for (int y = 0; y < HEIGHT; y++) {
            String row = grid[y];
            for (int x = 0; x < WIDTH; x++) {
                int color = catSkinColor(row.charAt(x), skin);
                if (color != 0) bmp.setPixel(x, y, color);
            }
        }

        if (pose != Pose.SLEEP_0 && pose != Pose.SLEEP_1) {
            int eyeY = switch (pose) {
                case JUMP_UP, ATTACK_SWIPE, ATTACK_SLAM, JUMP_APEX -> 5;
                case WALK_0, CLIMB_0, SKILL_SPIN, SKILL_UPPER -> 6;
                case IDLE_0, BLINK, WALK_1, CLIMB_1, HAPPY_0, CELEBRATE, PARRY_GUARD -> 7;
                case IDLE_1, DESCEND_0, DESCEND_1, JUMP_DOWN, TIRED_0, HAPPY_1, ATTACK_WINDUP, RUN_0, RUN_1 -> 8;
                case TIRED_1, PET -> 9;
                default -> 7;
            };
            int headX = switch (pose) {
                case CLIMB_0, CLIMB_1, DESCEND_0, JUMP_UP, ATTACK_SWIPE, ATTACK_SLAM, RUN_0, RUN_1 -> -1;
                case SKILL_UPPER, PARRY_GUARD -> 2;
                default -> 0;
            };
            int crownY = eyeY - 3;
            // 스킨별 고유 캐릭터 디테일 (턱시도 붉은 나비넥타이 · 백호 푸른 눈빛 · 황금 킹냥이 반짝 하이라이트)
            applySkinDetails(bmp, skin, headX, eyeY);
            applyPack(bmp, safe(packId), headX, eyeY);
            applyScarf(bmp, safe(scarfId), headX, eyeY);
            applyHat(bmp, safe(hatId), headX, crownY, eyeY);
        }

        CACHE.put(key, bmp);
        return bmp;
    }

    /** 진화 스킨별 캐릭터 자체 디테일 (턱시도 나비넥타이 · 백호 얼음눈 · 황금 킹냥이 왕실 광택). */
    private static void applySkinDetails(Bitmap bmp, String skin, int hx, int eyeY) {
        if ("tuxedo".equals(skin)) {
            int y = eyeY + 3;
            px(bmp, hx + 6, y, R); px(bmp, hx + 7, y, 0xffff7a86); px(bmp, hx + 8, y, R);
            px(bmp, hx + 6, y + 1, K); px(bmp, hx + 7, y + 1, R); px(bmp, hx + 8, y + 1, K);
        } else if ("white_tiger".equals(skin)) {
            px(bmp, hx + 4, eyeY, 0xff28c8ff);
            px(bmp, hx + 10, eyeY, 0xff28c8ff);
            px(bmp, hx + 4, eyeY - 1, W);
            px(bmp, hx + 10, eyeY - 1, W);
        } else if ("golden_king".equals(skin)) {
            px(bmp, hx + 6, eyeY - 2, W);
            px(bmp, hx + 7, eyeY - 2, 0xfffffae0);
            px(bmp, hx + 14, eyeY + 2, W);
        } else if ("cosmic_emperor".equals(skin)) {
            // 성운 황제냥: 빛나는 황금 별빛 눈동자 + 이마 성운 보석 + 은하 별점
            px(bmp, hx + 4, eyeY, 0xffffe66d);
            px(bmp, hx + 10, eyeY, 0xffffe66d);
            px(bmp, hx + 7, eyeY - 2, 0xff7dfae6);
            px(bmp, hx + 14, eyeY + 2, 0xffd2b8ff);
            px(bmp, hx + 16, eyeY + 4, 0xfffff2a6);
        } else if ("black_shadow".equals(skin)) {
            // 흑표범 닌자냥: 빛나는 황금 눈동자 + 붉은 닌자 머리띠!
            px(bmp, hx + 4, eyeY, 0xfff8d55c); px(bmp, hx + 10, eyeY, 0xfff8d55c);
            for (int x = hx + 3; x <= hx + 11; x++) px(bmp, x, eyeY - 2, R);
            px(bmp, hx + 12, eyeY - 2, 0xffff7a86);
        } else if ("panda_cat".equals(skin)) {
            // 팬더 냥이: 귀여운 까만 눈가 패치!
            px(bmp, hx + 3, eyeY, 0xff26282e); px(bmp, hx + 5, eyeY, 0xff26282e);
            px(bmp, hx + 9, eyeY, 0xff26282e); px(bmp, hx + 11, eyeY, 0xff26282e);
            px(bmp, hx + 4, eyeY - 1, 0xff26282e); px(bmp, hx + 10, eyeY - 1, 0xff26282e);
        } else if ("cyber_neon".equals(skin)) {
            // 사이버 네온냥: 형광 시안 고글 바이저!
            for (int x = hx + 3; x <= hx + 11; x++) px(bmp, x, eyeY, 0xff00f0d8);
            px(bmp, hx + 5, eyeY, W); px(bmp, hx + 9, eyeY, W);
        } else if ("crimson_knight".equals(skin)) {
            // 진홍 기사냥: 이마 황금 기사 문장!
            px(bmp, hx + 7, eyeY - 2, Y); px(bmp, hx + 6, eyeY - 1, Y); px(bmp, hx + 8, eyeY - 1, Y);
            px(bmp, hx + 7, eyeY - 1, W);
        } else if ("frost_spirit".equals(skin)) {
            // 빙결 정령냥: 얼음빛 푸른 눈 + 이마 눈꽃 결정!
            px(bmp, hx + 4, eyeY, W); px(bmp, hx + 10, eyeY, W);
            px(bmp, hx + 7, eyeY - 2, W); px(bmp, hx + 14, eyeY + 2, W);
        } else if ("phoenix_flame".equals(skin)) {
            // 불사조 화염냥: 빛나는 황금 눈 + 불꽃 이마 볏!
            px(bmp, hx + 4, eyeY, Y); px(bmp, hx + 10, eyeY, Y);
            px(bmp, hx + 7, eyeY - 2, Y); px(bmp, hx + 7, eyeY - 3, W);
        } else if ("rainbow_prism".equals(skin)) {
            // 프리즘 무지개냥: 별빛 반짝이 + 파스텔 무지개 포인트!
            px(bmp, hx + 6, eyeY - 2, Y); px(bmp, hx + 8, eyeY - 2, 0xff78d8ff);
            px(bmp, hx + 13, eyeY + 2, 0xff92f0a8); px(bmp, hx + 15, eyeY + 4, Y);
        } else if ("siamese".equals(skin)) {
            // 로열 샴냥이: 초콜릿 얼굴 마스크 + 사파이어 블루 눈!
            px(bmp, hx + 4, eyeY, 0xff499be3); px(bmp, hx + 10, eyeY, 0xff499be3);
            px(bmp, hx + 6, eyeY + 1, 0xff4d3426); px(bmp, hx + 8, eyeY + 1, 0xff4d3426);
        } else if ("snow_ragdoll".equals(skin)) {
            // 눈꽃 랙돌냥: 맑은 사파이어 눈동자!
            px(bmp, hx + 4, eyeY, 0xff499be3); px(bmp, hx + 10, eyeY, 0xff499be3);
        }
    }

    /**
     * ⑧ 6종 진화 스킨 전용 실시간 픽셀 임팩트 오라·파티클 렌더링 (MountainSceneView & CampSceneView 공통).
     */
    static void drawSkinAura(Canvas canvas, String skinId, float cx, float cy, float rx, float timeSec, Paint fillPaint) {
        if (canvas == null || fillPaint == null) return;
        String skin = (skinId == null || skinId.isEmpty()) ? "cheese" : skinId;
        float px = Math.max(2f, rx * 0.085f);
        switch (skin) {
            case "cosmic_emperor" -> {
                // 성운 황제냥 🌌: 깊은 보라·시안 은하 소용돌이 + 공전하는 황금·민트 별빛!
                float pulse = 0.88f + 0.12f * (float) Math.sin(timeSec * 4.8f);
                fillPaint.setColor(0x368052f5);
                canvas.drawCircle(cx, cy, rx * 1.24f * pulse, fillPaint);
                fillPaint.setColor(0x3058e6ff);
                canvas.drawCircle(cx, cy, rx * 0.88f * pulse, fillPaint);
                int[] cosCols = {0xffcfa3ff, 0xff7dfae6, 0xffffe675, 0xffffffff};
                for (int i = 0; i < 8; i++) {
                    float ang = timeSec * 2.4f + i * (float) (Math.PI * 2.0 / 8.0);
                    float ox = cx + (float) Math.cos(ang) * rx * 1.12f;
                    float oy = cy + (float) Math.sin(ang) * rx * 0.72f;
                    fillPaint.setColor(cosCols[i % cosCols.length]);
                    canvas.drawRect(ox - px, oy, ox + px * 2, oy + px, fillPaint);
                    canvas.drawRect(ox, oy - px, ox + px, oy + px * 2, fillPaint);
                }
            }
            case "golden_king" -> {
                // 황금 킹냥이 ✨: 회전 황금 광륜 + 무지개 쉬머 + 솟아오르는 황금 별빛 파티클!
                float pulse = 0.88f + 0.12f * (float) Math.sin(timeSec * 5.2f);
                fillPaint.setColor(0x30ffe066);
                canvas.drawCircle(cx, cy, rx * 1.18f * pulse, fillPaint);
                fillPaint.setColor(0x45fff3a8);
                canvas.drawCircle(cx, cy, rx * 0.84f * pulse, fillPaint);
                int[] starCols = {0xfffff4a8, 0xffffcf40, 0xffff9eb5, 0xff9ef0e6};
                for (int i = 0; i < 7; i++) {
                    float ang = timeSec * 2.1f + i * (float) (Math.PI * 2.0 / 7.0);
                    float ox = cx + (float) Math.cos(ang) * rx * 1.08f;
                    float oy = cy + (float) Math.sin(ang) * rx * 0.72f - ((timeSec * 12f + i * 7f) % (px * 5f));
                    fillPaint.setColor(starCols[i % starCols.length]);
                    canvas.drawRect(ox - px, oy, ox + px * 2, oy + px, fillPaint);
                    canvas.drawRect(ox, oy - px, ox + px, oy + px * 2, fillPaint);
                }
            }
            case "white_tiger" -> {
                // 백호 냥이: 강렬한 청백 번개 오라 + 찌릿찌릿 전기 스파크!
                float pulse = 0.85f + 0.15f * (float) Math.sin(timeSec * 8.5f);
                fillPaint.setColor(0x285cd6ff);
                canvas.drawCircle(cx, cy, rx * 1.05f * pulse, fillPaint);
                for (int i = 0; i < 5; i++) {
                    float phase = timeSec * 6.5f + i * 1.35f;
                    if (((int) phase) % 2 == 0) {
                        float ang = i * 1.25f + (float) Math.sin(timeSec * 4f) * 0.3f;
                        float bx = cx + (float) Math.cos(ang) * rx * 0.92f;
                        float by = cy + (float) Math.sin(ang) * rx * 0.65f;
                        fillPaint.setColor(i % 2 == 0 ? 0xff70e4ff : 0xffffffff);
                        canvas.drawRect(bx, by, bx + px * 1.6f, by + px * 1.6f, fillPaint);
                        canvas.drawRect(bx + px, by - px * 1.4f, bx + px * 2.4f, by, fillPaint);
                    }
                }
            }
            case "russian_blue" -> {
                // 달빛 러시안블루: 은은한 달빛 시안 광륜 + 공전하는 별빛 달입자!
                float pulse = 0.90f + 0.10f * (float) Math.sin(timeSec * 3.4f);
                fillPaint.setColor(0x268cd8ff);
                canvas.drawCircle(cx, cy, rx * 1.08f * pulse, fillPaint);
                for (int i = 0; i < 5; i++) {
                    float ang = timeSec * 1.5f + i * 1.26f;
                    float mx = cx + (float) Math.cos(ang) * rx * 1.0f;
                    float my = cy + (float) Math.sin(ang) * rx * 0.62f;
                    fillPaint.setColor(i % 2 == 0 ? 0xffd6f4ff : 0xff8ce0ff);
                    canvas.drawRect(mx, my, mx + px * 1.5f, my + px * 1.5f, fillPaint);
                }
            }
            case "calico" -> {
                // 삼색 복냥이: 살랑이는 벚꽃 꽃잎 & 복 금빛 반짝이!
                for (int i = 0; i < 5; i++) {
                    float t = (timeSec * 0.7f + i * 0.21f) % 1f;
                    float pxX = cx + (float) Math.sin(t * Math.PI * 2 + i) * rx * 0.95f;
                    float pxY = cy + rx * 0.45f - t * rx * 1.35f;
                    fillPaint.setColor(i % 2 == 0 ? 0xffffb6cc : 0xfff8d55c);
                    canvas.drawRect(pxX, pxY, pxX + px * 1.8f, pxY + px * 1.2f, fillPaint);
                }
            }
            case "tuxedo" -> {
                // 턱시도 신사냥: 세련된 은빛 다이아 반짝임!
                fillPaint.setColor(0x1c2b3348);
                canvas.drawCircle(cx, cy, rx * 0.95f, fillPaint);
                for (int i = 0; i < 4; i++) {
                    float ang = timeSec * 1.8f + i * 1.57f;
                    float sx = cx + (float) Math.cos(ang) * rx * 0.96f;
                    float sy = cy + (float) Math.sin(ang) * rx * 0.58f;
                    if (((int) (timeSec * 4f + i)) % 2 == 0) {
                        fillPaint.setColor(i == 0 ? 0xffffd86b : 0xffeef4ff);
                        canvas.drawRect(sx, sy, sx + px * 1.4f, sy + px * 1.4f, fillPaint);
                    }
                }
            }
            default -> {
                // 기본 치즈냥이: 은은한 꿀빛 스파클 2점
                for (int i = 0; i < 2; i++) {
                    float t = (timeSec * 0.55f + i * 0.5f) % 1f;
                    float sx = cx + (i == 0 ? -rx * 0.72f : rx * 0.72f);
                    float sy = cy + rx * 0.2f - t * rx * 0.9f;
                    fillPaint.setColor(0x88ffe082);
                    canvas.drawRect(sx, sy, sx + px * 1.2f, sy + px * 1.2f, fillPaint);
                }
            }
        }
    }

    /** ⑧ 6종 전설 털색·진화 스킨 팔레트 매핑 (모든 포즈 자동 적용). */
    private static int catSkinColor(char ch, String skin) {
        if ("cheese".equals(skin)) return colorFor(ch);
        return switch (skin) {
            case "tuxedo" -> switch (ch) {
                case 'O' -> 0xff343a46; // 턱시도 다크 네이비/블랙
                case 'S' -> 0xff22262e;
                case 'D' -> 0xff1b1e26;
                case 'L' -> 0xfffffdf7; // 하얀 셔츠 가슴털
                default -> colorFor(ch);
            };
            case "calico" -> switch (ch) {
                case 'O' -> 0xfffff8eb; // 삼색냥 크림 흰털
                case 'S' -> 0xffe8853a; // 주황 점박이
                case 'D' -> 0xff4a382c; // 흑갈색 포인트
                case 'L' -> 0xfffffdf7;
                default -> colorFor(ch);
            };
            case "russian_blue" -> switch (ch) {
                case 'O' -> 0xff7b8fa6; // 은빛 청회색
                case 'S' -> 0xff5a6d82;
                case 'D' -> 0xff465669;
                case 'L' -> 0xffc6d6e6;
                default -> colorFor(ch);
            };
            case "white_tiger" -> switch (ch) {
                case 'O' -> 0xfff2f7fa; // 순백 백호 털
                case 'S' -> 0xff3d4754; // 선명한 흑은 줄무늬
                case 'D' -> 0xffcad6e0;
                case 'L' -> 0xffffffff;
                default -> colorFor(ch);
            };
            case "golden_king" -> switch (ch) {
                case 'O' -> 0xfff8d55c; // 전설 황금 털
                case 'S' -> 0xffe09e24;
                case 'D' -> 0xffb87616;
                case 'L' -> 0xfffffae0;
                default -> colorFor(ch);
            };
            case "cosmic_emperor" -> switch (ch) {
                case 'O' -> 0xff46337a; // 깊은 은하 보라 털
                case 'S' -> 0xff7a5ce8; // 빛나는 성운 줄무늬
                case 'D' -> 0xff291c52;
                case 'L' -> 0xff9ef0ff; // 별빛 시안 가슴털
                default -> colorFor(ch);
            };
            // ===== 꾸미기 전용 냥이 외형 스킨 19종 (+ 기본 cheese = 총 20종!) =====
            case "cream_latte" -> switch (ch) {
                case 'O' -> 0xfff5e3c6; case 'S' -> 0xffc99a6b; case 'D' -> 0xffdfc29b; case 'L' -> 0xfffffdf7;
                default -> colorFor(ch);
            };
            case "pink_sakura" -> switch (ch) {
                case 'O' -> 0xffffc2d6; case 'S' -> 0xffe8749c; case 'D' -> 0xfff09ab8; case 'L' -> 0xfffff2f7;
                default -> colorFor(ch);
            };
            case "mint_choco" -> switch (ch) {
                case 'O' -> 0xff7de0c8; case 'S' -> 0xff5a3826; case 'D' -> 0xff58bfa8; case 'L' -> 0xffe6fff8;
                default -> colorFor(ch);
            };
            case "lemon_soda" -> switch (ch) {
                case 'O' -> 0xfffce46b; case 'S' -> 0xffe8b832; case 'D' -> 0xffe8ca48; case 'L' -> 0xfffffdf2;
                default -> colorFor(ch);
            };
            case "matcha_mochi" -> switch (ch) {
                case 'O' -> 0xff84ba6e; case 'S' -> 0xff4c7a3e; case 'D' -> 0xff659652; case 'L' -> 0xfff5ead6;
                default -> colorFor(ch);
            };
            case "bee_honey" -> switch (ch) {
                case 'O' -> 0xfff8c838; case 'S' -> 0xff2b1f16; case 'D' -> 0xffd99e1c; case 'L' -> 0xfffff4b8;
                default -> colorFor(ch);
            };
            case "panda_cat" -> switch (ch) {
                case 'O' -> 0xfffffdf7; case 'S' -> 0xff26282e; case 'D' -> 0xffdfe3e8; case 'L' -> 0xffffffff;
                default -> colorFor(ch);
            };
            case "snow_ragdoll" -> switch (ch) {
                case 'O' -> 0xfff5f9fc; case 'S' -> 0xff8cb2d9; case 'D' -> 0xffcfe0f0; case 'L' -> 0xffffffff;
                default -> colorFor(ch);
            };
            case "siamese" -> switch (ch) {
                case 'O' -> 0xffefe0c8; case 'S' -> 0xff4d3426; case 'D' -> 0xffbfa488; case 'L' -> 0xfffff7eb;
                default -> colorFor(ch);
            };
            case "silver_tabby" -> switch (ch) {
                case 'O' -> 0xffbcc6cf; case 'S' -> 0xff4a545e; case 'D' -> 0xff8f9ba6; case 'L' -> 0xfff0f4f7;
                default -> colorFor(ch);
            };
            case "lavender_dream" -> switch (ch) {
                case 'O' -> 0xffbfa3f0; case 'S' -> 0xff7b5ec4; case 'D' -> 0xff9a7dd6; case 'L' -> 0xfff5edff;
                default -> colorFor(ch);
            };
            case "ocean_marine" -> switch (ch) {
                case 'O' -> 0xff3b88c9; case 'S' -> 0xff21548a; case 'D' -> 0xff2c6ba3; case 'L' -> 0xffc7eeff;
                default -> colorFor(ch);
            };
            case "sunset_fox" -> switch (ch) {
                case 'O' -> 0xffe85838; case 'S' -> 0xff9e2b1c; case 'D' -> 0xffc73e26; case 'L' -> 0xfffff5e6;
                default -> colorFor(ch);
            };
            case "black_shadow" -> switch (ch) {
                case 'O' -> 0xff2c2f38; case 'S' -> 0xff191b22; case 'D' -> 0xff1f222a; case 'L' -> 0xff424754;
                default -> colorFor(ch);
            };
            case "crimson_knight" -> switch (ch) {
                case 'O' -> 0xffc72e3d; case 'S' -> 0xff7a1824; case 'D' -> 0xff961e2b; case 'L' -> 0xfff8d55c;
                default -> colorFor(ch);
            };
            case "frost_spirit" -> switch (ch) {
                case 'O' -> 0xff75c8f0; case 'S' -> 0xff3b82b8; case 'D' -> 0xff52a3d4; case 'L' -> 0xffeefaff;
                default -> colorFor(ch);
            };
            case "cyber_neon" -> switch (ch) {
                case 'O' -> 0xff1e2438; case 'S' -> 0xff00f0d8; case 'D' -> 0xff141828; case 'L' -> 0xffff42b8;
                default -> colorFor(ch);
            };
            case "phoenix_flame" -> switch (ch) {
                case 'O' -> 0xffff6228; case 'S' -> 0xfff8d55c; case 'D' -> 0xffc9281c; case 'L' -> 0xfffff5b8;
                default -> colorFor(ch);
            };
            case "rainbow_prism" -> switch (ch) {
                case 'O' -> 0xffffa6c9; case 'S' -> 0xff78d8ff; case 'D' -> 0xffc4a8f0; case 'L' -> 0xfffff09e;
                default -> colorFor(ch);
            };
            default -> colorFor(ch);
        };
    }

    /** 포켓몬식 비밀 진화 선택용 실루엣 (내부 짙은 남색 + 테두리 발광 오라). */
    static Bitmap catSilhouette(Pose pose, int rimColor) {
        String key = "cat_sil_" + pose.name() + "_" + rimColor;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        Bitmap bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        String[] grid = CAT_GRIDS.get(pose);
        if (grid == null) grid = CAT_GRIDS.get(Pose.IDLE_0);
        for (int y = 0; y < HEIGHT; y++) {
            String row = grid[y];
            for (int x = 0; x < WIDTH; x++) {
                char ch = row.charAt(x);
                if (ch == '.') continue;
                bmp.setPixel(x, y, ch == 'K' ? rimColor : 0xff161224);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 4 adorable 8-bit animal friends encountered during the side-scrolling adventure. */
    static Bitmap animal(AnimalKind kind, int frame) {
        int f = frame % 2;
        return switch (kind) {
            case BUNNY -> f == 0 ? cachedGrid("ani_bunny_0", new String[]{
                    "...KK..KK...",
                    "..KWK..KWK..",
                    "..KPK..KPK..",
                    "..KWKKKKWK..",
                    ".KWWWWWWWWK.",
                    ".KWEWPPWEWK.",
                    ".KWWWWWWWWK.",
                    "KKWWWWWWWWK.",
                    "KWCWWWWWWCK.",
                    ".KKWWCCWWK..",
                    "..KWWKKWWK..",
                    "..KK....KK.."
            }) : cachedGrid("ani_bunny_1", new String[]{
                    "..KK....KK..",
                    ".KWK....KWK.",
                    "..KPK..KPK..",
                    "..KWKKKKWK..",
                    ".KWWWWWWWWK.",
                    ".KWEWPPWEWK.",
                    ".KWWWWWWWWK.",
                    "KKWWWWWWWWK.",
                    "KWCWWWWWWCK.",
                    ".KKWWCCWWK..",
                    ".KWWK..KWWK.",
                    ".KK......KK."
            });
            case BIRD -> f == 0 ? cachedGrid("ani_bird_0", new String[]{
                    "....KKKK....",
                    "...KBBBBK...",
                    "..KBBABBBK..",
                    ".KBEBBBBBBK.",
                    "KLKBBBBBBBK.",
                    ".KKBBWWBBKK.",
                    "..KBBWWBKK..",
                    "...KBBBBK...",
                    "....KLLK....",
                    "...LL..LL..."
            }) : cachedGrid("ani_bird_1", new String[]{
                    "....KKKK....",
                    "...KBBBBK..K",
                    "..KBBABBBKKB",
                    ".KBEBBBBBBBK",
                    "KLKBBBBBBBK.",
                    ".KKBBWWBBKK.",
                    "..KBBWWBKK..",
                    "...KBBBBK...",
                    "....KLLK....",
                    "...LL..LL..."
            });
            case SQUIRREL -> f == 0 ? cachedGrid("ani_sq_0", new String[]{
                    ".......KKKK..",
                    "..KK..KSSSSK.",
                    ".KSK.KSLLSSK.",
                    ".KSSKKSSLLSK.",
                    "KSESSSSSSSK..",
                    "KSPSSSSSSSK..",
                    ".KSOOSSSSSK..",
                    ".KSOOSSSSK...",
                    "..KSSSSSSK...",
                    "..KSSKKSSK...",
                    "..KK....KK...",
                    "............."
            }) : cachedGrid("ani_sq_1", new String[]{
                    "........KKKK.",
                    "..KK...KSSSSK",
                    ".KSK..KSLLSSK",
                    ".KSSKKSSLLSK.",
                    "KSESSSSSSSK..",
                    "KSPSSSSSSSK..",
                    ".KSOOSSSSSK..",
                    ".KSOOSSSSK...",
                    "..KSSSSSSK...",
                    ".KSSK..KSSK..",
                    ".KK......KK..",
                    "............."
            });
            case CHICK -> f == 0 ? cachedGrid("ani_chick_0", new String[]{
                    "....KKK....",
                    "...KYYYK...",
                    "..KYYYYYK..",
                    ".KYEYYYEYK.",
                    ".KYPOLOPYK.",
                    ".KYYYYYYYK.",
                    ".KYYLLLYYK.",
                    "..KYYYYYK..",
                    "...KL.LK...",
                    "..LL...LL.."
            }) : cachedGrid("ani_chick_1", new String[]{
                    "....KKK....",
                    "...KYYYK...",
                    "..KYYYYYK..",
                    ".KYEYYYEYK.",
                    "KKYPOLOPYKK",
                    "KYYYYYYYYYK",
                    ".KYYLLLYYK.",
                    "..KYYYYYK..",
                    "...KL.LK...",
                    "..LL...LL.."
            });
            case FOX -> f == 0 ? cachedGrid("ani_fox_0", new String[]{
                    ".KK....KK.....",
                    ".KSK..KSK...WW",
                    ".KOKKKKOK..KWW",
                    "KOOOOOOOOKKWOK",
                    "KOEOOEOOOKKOOK",
                    "KOPOOKOPOOKSSK",
                    ".KOOOWWOOOKOK.",
                    "..KOWWWOOOOK..",
                    "..KOOOOOOOOK..",
                    "..KSOOKKKOSK..",
                    ".KSK..KK..KSK.",
                    ".KK........KK."
            }) : cachedGrid("ani_fox_1", new String[]{
                    "............WW",
                    ".KK....KK..KWW",
                    ".KSK..KSK.KWOK",
                    ".KOKKKKOK.KOOK",
                    "KOOOOOOOOKKSSK",
                    "KOEOOEOOOKKOK.",
                    "KOPOOKOPOOOK..",
                    ".KOOOWWOOOOK..",
                    "..KOWWWOOOOK..",
                    "..KOOOOOOOOK..",
                    "...KSKK..KSK..",
                    "...KK.....KK.."
            });
            case HEDGEHOG -> f == 0 ? cachedGrid("ani_hedge_0", new String[]{
                    "....K.K.K...",
                    "...KNKNNNK..",
                    "..KNNNNNNNK.",
                    ".KCCNNNSNNNK",
                    "KECCNNNNNNNK",
                    "KCPCNNSNNNNK",
                    ".KCCNNNNNNK.",
                    "..KKNKKNKK..",
                    "..KK....KK.."
            }) : cachedGrid("ani_hedge_1", new String[]{
                    "...K.K.K....",
                    "..KNKNNNK...",
                    "..KNNNNNNNK.",
                    ".KCCNNNSNNNK",
                    "KECCNNNNNNNK",
                    "KCPCNNSNNNNK",
                    ".KCCNNNNNNK.",
                    "...KKNKKNK..",
                    "...KK...KK.."
            });
            case FROG -> f == 0 ? cachedGrid("ani_frog_0", new String[]{
                    "............",
                    "..KK....KK..",
                    ".KWEK..KWEK.",
                    ".KMMKKKKMMK.",
                    "KMMMMMMMMMMK",
                    "KMPMMMMMMPMK",
                    "KMMWWWWWWMMK",
                    ".KGWWWWWWGK.",
                    "KGGKGGGGKGGK",
                    "KK..KKKK..KK"
            }) : cachedGrid("ani_frog_1", new String[]{
                    "..KK....KK..",
                    ".KWEK..KWEK.",
                    ".KMMKKKKMMK.",
                    "KMMMMMMMMMMK",
                    "KMPMMMMMMPMK",
                    ".KMWWWWWWMK.",
                    "..KGGGGGGK..",
                    ".KGGK..KGGK.",
                    "KGGK....KGGK",
                    "KK........KK"
            });
            case DUCK -> f == 0 ? cachedGrid("ani_duck_0", new String[]{
                    "...KKKK.....",
                    "..KWWWWK....",
                    ".KWEWWWWK...",
                    "KLKWWWWWK...",
                    "KLLWWWWWK..K",
                    ".KKWWWWWWKKW",
                    "..KWWCCWWWWK",
                    "..KWWCCCWWK.",
                    "...KWWWWWK..",
                    "...KLKKLK...",
                    "..LL....LL.."
            }) : cachedGrid("ani_duck_1", new String[]{
                    "............",
                    "...KKKK.....",
                    "..KWWWWK....",
                    ".KWEWWWWK..K",
                    "KLKWWWWWWKKW",
                    "KLLWWWWWWWWK",
                    ".KKWWCCWWWWK",
                    "..KWWCCCWWK.",
                    "...KWWWWWK..",
                    "....KLKLK...",
                    "....LL.LL..."
            });
        };
    }

    /** Crisp 8-bit pixel speech-bubble emotes popped when meeting animal friends or petting. */
    static Bitmap emoteBubble(EmoteKind kind) {
        return switch (kind) {
            case HEART -> cachedGrid("emote_heart", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWWRRWRRWWWK",
                    "KWWWRRRRRWWWK",
                    "KWWWWRRRWWWWK",
                    "KWWWWWRWWWWWK",
                    ".KWWWWWWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
            case MUSIC -> cachedGrid("emote_music", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWWWWWLLWWWK",
                    "KWWWWWWLWWWWK",
                    "KWWWWWWLWWWWK",
                    "KWWWWLLLWWWWK",
                    ".KWWWWWWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
            case EXCL -> cachedGrid("emote_excl", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWWWWRWWWWWK",
                    "KWWWWWRWWWWWK",
                    "KWWWWWRWWWWWK",
                    "KWWWWWWWWWWWK",
                    ".KWWWWRWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
            case STAR -> cachedGrid("emote_star", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWWWWYWWWWWK",
                    "KWWYYYYYYYWWK",
                    "KWWWWYYYWWWWK",
                    "KWWWYWWWYWWWK",
                    ".KWWWWWWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
            case BARK -> cachedGrid("emote_bark", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWOOOWRWWWWK",
                    "KWOWWWOWRWWWK",
                    "KWWOOOWRWWWWK",
                    "KWWWWWWWRWWWK",
                    ".KWWWWWWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
            case ZZZ -> cachedGrid("emote_zzz", new String[]{
                    "..KKKKKKKKK..",
                    ".KWWWWWWWWWK.",
                    "KWWBBBWBBWWWK",
                    "KWWWWBWWBWWWK",
                    "KWWWBWWBWWWWK",
                    "KWWBBBWWBBWWK",
                    ".KWWWWWWWWWK.",
                    "..KKKKWKKKK..",
                    ".....KWK.....",
                    "......K......"
            });
        };
    }

    /** 고해상도 4단 전나무 픽셀아트 (30x40, 1px 균일 외곽선). */
    static Bitmap pineTree(String worldId) {
        String key = "prop_pine_" + safe(worldId);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "..............................",
                "..............KK..............",
                ".............KMTK.............",
                ".............KMTK.............",
                "............KMMGTK............",
                "...........KMMGGTTK...........",
                "..........KMMMGGTTTK..........",
                "..........KMMMGGTTTK..........",
                ".........KGGGGGGGTTTK.........",
                "........KTTTTMMGTTTTTK........",
                "........KTTTMMGGTTTTTK........",
                ".........KKMMMGGTTTKK.........",
                ".........KMMMMGGGTTTK.........",
                "........KMMMMMGGGTTTTK........",
                "........KMMMMMGGGTTTTK........",
                ".......KMMMMMGGGGTTTTTK.......",
                "......KGGGGMMMGGTTTTTTTK......",
                "......KTTTMMMMGGGTTTTTTK......",
                ".....KTTTMMMMMGGGTTTTTTTK.....",
                "......KKKMMMMMGGGTTTTKKK......",
                ".......KMMMMMGGGGGTTTTK.......",
                "......KMMMMMMGGGGGTTTTTK......",
                ".....KMMMMMMMGGGGGTTTTTTK.....",
                "....KMMMMMMMMMGGGTTTTTTTTK....",
                "....KGGGGMMMMMGGGTTTTTTTTK....",
                "...KTTTTMMMMMGGGGGTTTTTTTTK...",
                "..KTTTTMMMMMMGGGGGTTTTTTTTTK..",
                "...KKKMMMMMMMGGGGGTTTTTTKKK...",
                "....KMMMMMMMMGGGGGTTTTTTTK....",
                "...KMMMMMMMMMGGGGGGTTTTTTTK...",
                "..KGGGGGGGGGGGGGGGGTTTTTTTTK..",
                ".KTTTTTTTTTTTTTTTTTTTTTTTTTTK.",
                ".KTTTTTTTTTTTUNNNTTTTTTTTTTTK.",
                "..KKKKKKKKKKKUNNNKKKKKKKKKKK..",
                "............KUNNNK............",
                "............KUNNNK............",
                "............KUNNNK............",
                "...........KUUNNNNK...........",
                "...........KUUNNNNK...........",
                "............KKKKKK............"
        };
        int light = M, mid = G, dark = T;
        if ("green_forest".equals(worldId)) {
            light = 0xff62b56c; mid = 0xff2d7348; dark = 0xff19472e;
        } else if ("sakura_hill".equals(worldId)) {
            light = 0xffffdce8; mid = 0xfff094b4; dark = 0xffbd5e80;
        } else if ("mushroom_valley".equals(worldId)) {
            light = 0xff7bd6a8; mid = 0xff3b8768; dark = 0xff215242;
        } else if ("blue_ridge".equals(worldId)) {
            light = 0xff8ec4c9; mid = 0xff468091; dark = 0xff264e61;
        } else if ("autumn_mountain".equals(worldId)) {
            light = 0xfff7bc52; mid = 0xffe06534; dark = 0xff99361f;
        } else if ("moonlight_lake".equals(worldId)) {
            light = 0xff7db4c7; mid = 0xff366078; dark = 0xff1b3347;
        } else if ("snow_peak".equals(worldId)) {
            light = 0xffffffff; mid = 0xffd2e6f5; dark = 0xff5e849e;
        } else if ("cloud_summit".equals(worldId)) {
            light = 0xfffff2b8; mid = 0xff85cca0; dark = 0xff498c72;
        } else if ("aurora_range".equals(worldId)) {
            light = 0xffd9fff5; mid = 0xff7ad4c8; dark = 0xff2a5d69;
        }
        Bitmap bmp = renderTintedTree(grid, light, mid, dark);
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 고해상도 둥근 활엽수/벚나무/단풍나무 픽셀아트 (34x38, 1px 균일 외곽선). */
    static Bitmap oakTree(String worldId) {
        String key = "prop_oak_" + safe(worldId);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "..................................",
                "..................................",
                "............KKKKKKKKKK............",
                "..........KKMMMMMMMMMMKK..........",
                "........KKMMMMMMMMMMMMMMKK........",
                ".......KMMMMMMMMMMMMMMMGGMK.......",
                "......KMMMMMMMMMMMMMMMGGMGGK......",
                "......KMMMMMMMMMMMMGMGGMGGGK......",
                ".....KMMMMMMMMMMMMGMGGMGGGGGK.....",
                "....KMMMMMMMMMMMGGMGGMGGGGGGGK....",
                "...KMMMMMMMMMMMGGMGGMGGGGGGTGTK...",
                "..KMMMMMMMMMMMGGMGGGGGGGGGGGGTTK..",
                "..KMMMMMMMMMMGGMGGGGGGGGTGTGTTTK..",
                ".KMMMMMMMMGMGGMGGGGGGGGGGGTTTTTTK.",
                ".KMMMMMMMGMGGMGGGGGGGTGTGTTTTTTTK.",
                ".KMMMMMGGMGGMGGGGGGGGGGTTTTTTTTTK.",
                ".KMMMMGGMGGGGGGGGGTGTGTTTTTTTTTTK.",
                "..KMMGGMGGGGGGGGGGGGTTTTTTTTTTTK..",
                "..KMGGMGGGGGGGGTGTTTTTTTTTTTTTTK..",
                "...KGMGGGGGGGGGGGTTTTTTTTTTTTTK...",
                "....KGGGGGGGTGTTTTTTTTTTTTTTTK....",
                "....KGGGGGGGGGTTTTTTTTTTTTTTTK....",
                ".....KGGGTGTTTTTTTTTTTTTTTTTK.....",
                "......KGGGGTTTTTTTTTTTTTTTTK......",
                ".......KKTTTTTUUNNNNTTTTTKK.......",
                ".........KKKKKUUNNNNKKKKK.........",
                ".............KUUNNNNK.............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                "..............KUNNNK..............",
                ".............KUUNNNNK.............",
                "............KUUUNNNNNK............",
                "...........KUUUUNNNNNNK...........",
                "............KKKKKKKKKK............"
        };
        int light = 0xff8bbd73, mid = 0xff548559, dark = 0xff2f573d;
        if ("green_forest".equals(worldId)) {
            light = 0xff6ec26b; mid = 0xff357d47; dark = 0xff1d4a2d;
        } else if ("sakura_hill".equals(worldId)) {
            light = 0xffffe3ed; mid = 0xfff598b9; dark = 0xffc76386;
        } else if ("mushroom_valley".equals(worldId)) {
            light = 0xff87d9a6; mid = 0xff458a66; dark = 0xff265441;
        } else if ("blue_ridge".equals(worldId)) {
            light = 0xff93c9cc; mid = 0xff4d8594; dark = 0xff2b5363;
        } else if ("autumn_mountain".equals(worldId)) {
            light = 0xffffcf54; mid = 0xffe87431; dark = 0xffa63f1e;
        } else if ("moonlight_lake".equals(worldId)) {
            light = 0xff8bc4d9; mid = 0xff3f6b85; dark = 0xff1e3a52;
        } else if ("snow_peak".equals(worldId)) {
            light = 0xffffffff; mid = 0xffd6e9f7; dark = 0xff6b8fa6;
        } else if ("cloud_summit".equals(worldId)) {
            light = 0xfffff4c2; mid = 0xff95d6a8; dark = 0xff54947a;
        } else if ("aurora_range".equals(worldId)) {
            light = 0xffe0fff7; mid = 0xff82dfd4; dark = 0xff306370;
        }
        Bitmap bmp = renderTintedTree(grid, light, mid, dark);
        CACHE.put(key, bmp);
        return bmp;
    }

    private static Bitmap renderTintedTree(String[] grid, int light, int mid, int dark) {
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                char ch = row.charAt(x);
                int c = switch (ch) {
                    case 'M' -> light;
                    case 'G' -> mid;
                    case 'T' -> dark;
                    default -> colorFor(ch);
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        return bmp;
    }

    /** Fluffy pixel meadow bush (12x7) with optional berry blossoms. */
    static Bitmap bush(boolean berries) {
        return bushForWorld("cheese_village", berries);
    }

    /** 스테이지 테마별 색감의 덤불/눈더미/구름덤불 (12x7). */
    static Bitmap bushForWorld(String worldId, boolean berries) {
        String key = "prop_bush_" + safe(worldId) + (berries ? "_b" : "_p");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = berries ? new String[]{
                "...KKKKKK...",
                ".KKMMGRMMKK.",
                "KMMMGGGGGGGK",
                "KMGRGGGGGGTK",
                "KGGGGGGGRTTK",
                ".KGGTTTTTTK.",
                "..KKKKKKKK.."
        } : new String[]{
                "...KKKKKK...",
                ".KKMMMMMMKK.",
                "KMMMGGGGGGGK",
                "KMMGGGGGGGTK",
                "KGGGGGGGGTTK",
                ".KGGTTTTTTK.",
                "..KKKKKKKK.."
        };
        int light = M, mid = G, dark = T, berry = R;
        if ("sakura_hill".equals(worldId)) {
            light = 0xffffd9e6; mid = 0xfff09ab8; dark = 0xffbf6787; berry = 0xffffffff;
        } else if ("mushroom_valley".equals(worldId)) {
            light = 0xff7bd6a8; mid = 0xff3b8768; dark = 0xff204f3e; berry = 0xff8ef7ff;
        } else if ("blue_ridge".equals(worldId)) {
            light = 0xff8ec4c9; mid = 0xff468091; dark = 0xff274e61; berry = 0xffffe680;
        } else if ("autumn_mountain".equals(worldId)) {
            light = 0xfff7bc52; mid = 0xffd96932; dark = 0xff94381c; berry = 0xfffff0a6;
        } else if ("moonlight_lake".equals(worldId)) {
            light = 0xff73adc4; mid = 0xff335e78; dark = 0xff193247; berry = 0xffffeb75;
        } else if ("snow_peak".equals(worldId)) {
            light = 0xffffffff; mid = 0xffdcecf7; dark = 0xff8fb0c7; berry = 0xff7ad4f7;
        } else if ("cloud_summit".equals(worldId)) {
            light = 0xffffffff; mid = 0xfffff5d6; dark = 0xffc8dfee; berry = 0xfff8d55c;
        } else if ("aurora_range".equals(worldId)) {
            light = 0xffe0fff8; mid = 0xff9de8de; dark = 0xff407a85; berry = 0xffc99eff;
        }
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'M' -> light;
                    case 'G' -> mid;
                    case 'T' -> dark;
                    case 'R' -> berry;
                    default -> colorFor(row.charAt(x));
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** W4 버섯 계곡 전용 거대 환상 버섯 나무 (20x26, 0: 붉은 점박이 / 1: 형광 민트·보라). */
    static Bitmap giantMushroom(int variant) {
        int v = Math.abs(variant) % 2;
        String key = "prop_giant_mush_" + v;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "......KKKKKKKK......",
                "....KKRRRRRRRRKK....",
                "...KRRWWWRRRRRRRK...",
                "..KRRRWWWRRRWWWRRK..",
                ".KRRRRRRRRRRWWWRRRK.",
                ".KRRWWRRRRRRRRRRRRK.",
                "KRRRWWWRRRRRRRWWWRRK",
                "KRRRRRRRRWWWRRWWWRRK",
                "KRRDDDRRRWWWRRRDDDRK",
                ".KDDDDDRRRRRRRDDDDK.",
                "..KKKKKKKKKKKKKKKK..",
                "....KCCCCCCCCCCK....",
                "......KWWCCCCK......",
                "......KWWWCCCK......",
                "......KWWWCCCK......",
                "......KWWWCCCK......",
                "......KWWCCCCK......",
                ".....KWWWCCCCCK.....",
                ".....KWWWCCCCCK.....",
                ".....KWWCCCCCCK.....",
                ".....KWWCCCCCCK.....",
                "....KWWWCCCCCCCK....",
                "....KWWCCCCCCCCK....",
                "....KCCCCCCCCCCK....",
                "...KKGGGGGGGGGGKK...",
                "....KKKKKKKKKKKK...."
        };
        int cap = v == 0 ? 0xffe84f5c : 0xff7b66e8;
        int capDark = v == 0 ? 0xffa82a38 : 0xff4e3ca8;
        int spot = v == 0 ? 0xfffff8eb : 0xff8ef7e8;
        int stem = v == 0 ? 0xfffff7e6 : 0xffeef7fa;
        int stemSh = v == 0 ? 0xffdecab0 : 0xffbed5e0;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'K' -> K;
                    case 'R' -> cap;
                    case 'D' -> capDark;
                    case 'W' -> y < 11 ? spot : stem;
                    case 'C' -> stemSh;
                    case 'G' -> 0xff468a63;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** W8 눈꽃 설산 & W10 오로라 산맥 전용 귀여운 눈사람 (14x18). */
    static Bitmap snowman() {
        return cachedGrid("prop_snowman", new String[]{
                "....KKKKKK....",
                "....KRRRRK....",
                "...KKKKKKKK...",
                "....KWWWWK....",
                "...KWEWWWEK...",
                "...KWWOOOWK...",
                "...KWWWWCCK...",
                "...KRRRRRRK...",
                "..KWWWWWRWWK..",
                ".KWWWWWWRWWCK.",
                ".KWWWKWWWWWCK.",
                ".KWWWWWWWWCCK.",
                ".KWWWKWWWWCCK.",
                ".KWWWWWWWCCCK.",
                "..KWWWWWCCCK..",
                "..KCCCCCCCCK..",
                "...KKKKKKKK...",
                ".............."
        });
    }

    /** W8 눈꽃 설산 & W10 오로라 산맥 전용 빛나는 수정 얼음 기둥 (12x18). */
    static Bitmap iceCrystal(boolean aurora) {
        String key = aurora ? "prop_crystal_aurora" : "prop_crystal_ice";
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                ".....KK.....",
                "....KWWK....",
                "....KWAK....",
                "...KWWAAK...",
                "...KWAABK...",
                "..KWWAAABK..",
                ".KKWAAAABKK.",
                "KWWKAAAABKAK",
                "KWAKAAAABKBK",
                "KWAKAAAABKBK",
                "KAABAAAABKBK",
                "KAABAAAABBBK",
                "KBBBAAABBBBK",
                ".KBBBBBBBBK.",
                ".KBBBBBBBBK.",
                "..KKKKKKKK..",
                "............",
                "............"
        };
        int hi = aurora ? 0xffe8fffb : 0xffffffff;
        int mid = aurora ? 0xff6df2dc : 0xff94e0ff;
        int deep = aurora ? 0xff8b6ef2 : 0xff4fa6d9;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'K' -> K;
                    case 'W' -> hi;
                    case 'A' -> mid;
                    case 'B' -> deep;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** W8 눈꽃 설산 & W10 오로라 산맥 전용 따뜻한 이글루 (22x15). */
    static Bitmap igloo(boolean nightLit) {
        String key = "prop_igloo_" + (nightLit ? "n" : "d");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "......KKKKKKKKKK......",
                "....KKWWWWWWWWWWKK....",
                "...KWWWWWCCCCWWWWWK...",
                "..KWWWWWWCCCCWWWWWWK..",
                ".KWWCCCCCCCCCCCCCCWWK.",
                ".KWWWCWWWCWWWCWWWCWWK.",
                "KWWWWCWWWCWWWCWWWCWWWK",
                "KCCCCCCCCCCCCCCCCCCCCK",
                "KWWCWWKKKKKKKWWCWWCWWK",
                "KWWCWWKYYYYYKWWCWWCWWK",
                "KCCCCCKYWWWYKCCCCCCCCK",
                "KWWCWWKYWWWYKWWCWWCWWK",
                "KWWCWWKYYYYYKWWCWWCWWK",
                "KCCCCCCCCCCCCCCCCCCCCK",
                "KKKKKKKKKKKKKKKKKKKKKK"
        };
        int door = nightLit ? 0xffffdc6e : 0xff5a7f9c;
        int doorCore = nightLit ? 0xfffff6c4 : 0xff3b5870;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'K' -> K;
                    case 'W' -> y >= 9 && x >= 7 && x <= 11 ? doorCore : 0xfff5fbff;
                    case 'C' -> 0xffc6dfee;
                    case 'Y' -> door;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** Cute red-spotted pixel mushroom (9x9). */
    static Bitmap mushroom() {
        return cachedGrid("prop_mushroom", new String[]{
                "..KKKKK..",
                ".KRRWRRK.",
                "KRWRRRWRK",
                "KRRRRRRRK",
                "KKKKKKKKK",
                "..KWCCK..",
                "..KWWCK..",
                "..KWCCK..",
                "..KKKKK.."
        });
    }

    /** Wooden hiking trail arrow signpost (11x13). */
    static Bitmap signpost() {
        return cachedGrid("prop_signpost", new String[]{
                "...KK......",
                ".KKKKKKKK..",
                "KUUUUUUUUK.",
                "KUUUUSUUUUK",
                "KUUUUUUUUK.",
                ".KKKKKKKK..",
                "...KUK.....",
                "...KNK.....",
                "...KUK.....",
                "...KNK.....",
                "...KNK.....",
                "..KGNK.....",
                "..KKKK....."
        });
    }

    /** Tiny pixel wildflower cluster (8x6). */
    static Bitmap wildflower(int variant) {
        return wildflowerForWorld("cheese_village", variant);
    }

    /** 스테이지 테마별 들꽃/벚꽃/얼음결정/별꽃/단풍 (8x6). */
    static Bitmap wildflowerForWorld(String worldId, int variant) {
        int v = Math.abs(variant) % 2;
        String key = "prop_flw_" + safe(worldId) + "_" + v;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = v == 0 ? new String[]{
                ".Y....W.",
                "YLY..WYW",
                ".Y....W.",
                ".G....G.",
                "MG....GM",
                ".G....G."
        } : new String[]{
                "..P..Y..",
                ".PWP.YL.",
                "..P..Y..",
                "..G..G..",
                ".MG..GM.",
                "..G..G.."
        };
        int cY = Y, cL = L, cW = W, cP = P, cG = G, cM = M;
        if ("sakura_hill".equals(worldId)) {
            cY = 0xffffb5ce; cL = 0xffffffff; cW = 0xffffdce8; cP = 0xfff584ad;
        } else if ("mushroom_valley".equals(worldId)) {
            cY = 0xff7ef7e6; cL = 0xffffffff; cW = 0xffc79eff; cP = 0xffff7a88; cG = 0xff3b8768; cM = 0xff7bd6a8;
        } else if ("blue_ridge".equals(worldId)) {
            cY = 0xff62c4ff; cL = 0xffffffff; cW = 0xffb8e6ff; cP = 0xff8ca8ff; cG = 0xff3c7d78; cM = 0xff7bc4ba;
        } else if ("autumn_mountain".equals(worldId)) {
            cY = 0xffe85a35; cL = 0xffffcf54; cW = 0xfff79838; cP = 0xffd9442e; cG = 0xffa6652c; cM = 0xffe09c46;
        } else if ("moonlight_lake".equals(worldId)) {
            cY = 0xffffeb75; cL = 0xffffffff; cW = 0xff9ee8ff; cP = 0xffc9b8ff; cG = 0xff2d596b; cM = 0xff6da8bd;
        } else if ("snow_peak".equals(worldId)) {
            cY = 0xffffffff; cL = 0xff9be2ff; cW = 0xffe8f6ff; cP = 0xffbfe8ff; cG = 0xff7aa0b8; cM = 0xffd6ecf7;
        } else if ("cloud_summit".equals(worldId)) {
            cY = 0xffffe26b; cL = 0xffffffff; cW = 0xfffff4c2; cP = 0xffa6e8ff; cG = 0xff66b38d; cM = 0xffb8ebd0;
        } else if ("aurora_range".equals(worldId)) {
            cY = 0xff7dfae6; cL = 0xffffffff; cW = 0xffc49eff; cP = 0xff9ee8ff; cG = 0xff356b75; cM = 0xff94e6db;
        }
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'Y' -> cY;
                    case 'L' -> cL;
                    case 'W' -> cW;
                    case 'P' -> cP;
                    case 'G' -> cG;
                    case 'M' -> cM;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** Multi-tone puffy 8-bit pixel cloud (22x9) tinted dynamically for Dawn/Morning/Day/Evening/Night! */
    static Bitmap cloud(int topColor, int midColor, int shadowColor) {
        String key = "prop_cloud_" + topColor + "_" + midColor + "_" + shadowColor;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "........WWWWWW........",
                "......WWWWWWWWWW......",
                "....WWWWWWWWWWWWWW....",
                "...WWWWWWWWWWWWWWWW...",
                ".WWWWWWCCCCCCCCWWWWWW.",
                "WWWWCCCCCCCCCCCCCCWWWW",
                "WWCCCCCCCCCCCCCCCCCCWW",
                ".CCCCCCCCCCCCCCCCCCCC.",
                "..SSSSSSSSSSSSSSSSSS.."
        };
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'W' -> topColor;
                    case 'C' -> midColor;
                    case 'S' -> shadowColor;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    static Bitmap coin() {
        return cachedGrid("prop_coin", new String[]{
                "...KKKK..",
                "..KYYYYK.",
                ".KYWYYYYK",
                ".KYWYKYYK",
                ".KYYYKYYK",
                ".KYYYKYYK",
                ".KYYYYYYK",
                "..KYYYYK.",
                "...KKKK.."
        });
    }

    static Bitmap chest(boolean open) {
        return open ? cachedGrid("prop_chest_open", new String[]{
                "...KKKKKKKKKK...",
                "..KYYYYYYYYYYK..",
                ".KYWWWWWWWWWWYK.",
                ".KKKKKKKKKKKKKK.",
                "..KSSSSSSSSSSK..",
                ".KYYYYKKKKYYYYK.",
                ".KSSSSKYYKSSSSK.",
                ".KSSSSKKKKSSSSK.",
                ".KSSSSSSSSSSSSK.",
                ".KSSSSSSSSSSSSK.",
                "..KKKKKKKKKKKK.."
        }) : cachedGrid("prop_chest_closed", new String[]{
                "................",
                "................",
                "..KKKKKKKKKKKK..",
                ".KSSSSSSSSSSSSK.",
                ".KYYYYKKKKYYYYK.",
                ".KSSSSKYYKSSSSK.",
                ".KSSSSKKKKSSSSK.",
                ".KSSSSSSSSSSSSK.",
                ".KSSSSSSSSSSSSK.",
                ".KYYYYYYYYYYYYK.",
                "..KKKKKKKKKKKK.."
        });
    }

    static Bitmap campfire(int frame) {
        return frame % 2 == 0 ? cachedGrid("prop_fire_0", new String[]{
                "......Y.....",
                ".....YYY....",
                "....YOOOY...",
                "...YOOROOY..",
                "...YORRROY..",
                "....ORRRO...",
                "..KKSSSSSKK.",
                ".KSSSSSSSSSK",
                "..KKKKKKKKK."
        }) : cachedGrid("prop_fire_1", new String[]{
                ".....Y......",
                "....YYY.....",
                "....YOOY....",
                "...YOROOY...",
                "...YORRROY..",
                "....ORRRO...",
                "..KKSSSSSKK.",
                ".KSSSSSSSSSK",
                "..KKKKKKKKK."
        });
    }

    static Bitmap tent() {
        return cachedGrid("prop_tent", new String[]{
                "........KK........",
                ".......KGGK.......",
                "......KGGGGK......",
                ".....KGGYYGGK.....",
                "....KGGYYYYGGK....",
                "...KGGGGKKGGGGK...",
                "..KGGGGKKKKGGGGK..",
                ".KGGGGKKKKKKGGGGK.",
                "KGGGGKKKKKKKKGGGGK",
                "KKKKKKKKKKKKKKKKKK"
        });
    }

    /** 높은 바위 장애물 (14x16) - 월드 테마에 맞춰 이끼/눈/단풍 색상 반영. */
    static Bitmap tallBoulder(String worldId) {
        String key = "prop_boulder_" + safe(worldId);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "....KKKKKK....",
                "...KMMMMMMK...",
                "..KMLLLLLGGK..",
                ".KMLHLLLLLGGK.",
                ".KLLLLLLLLDDK.",
                "KLLHLLLLLLDDDK",
                "KLLLLKLLLLDDDK",
                "KLLLLLKLLLDDDK",
                "KLLLLLLLLDDDDK",
                "KLLKLLLLLDDDDK",
                "KLLLKLLLLDDDDK",
                "KLLLLLLLDDDDDK",
                "KLLLLLLDDDDDDK",
                "KLLLLLDDDDDDDK",
                "KDDDDDDDDDDDDK",
                "KKKKKKKKKKKKKK"
        };
        int moss = M;
        int mossDark = G;
        int rockLight = 0xff9aa4a8;
        int rockMid = 0xff758086;
        int rockDark = 0xff4e5960;
        if ("snow_peak".equals(worldId) || "aurora_range".equals(worldId)) {
            moss = 0xfff7fcff; mossDark = 0xffcde0ec;
            rockLight = 0xffa7b8c4; rockMid = 0xff7c8f9e; rockDark = 0xff4f6170;
        } else if ("autumn_mountain".equals(worldId)) {
            moss = 0xffe08b43; mossDark = 0xffb3552e;
            rockLight = 0xffa69688; rockMid = 0xff827164; rockDark = 0xff594b42;
        } else if ("sakura_hill".equals(worldId)) {
            moss = 0xfff5c0d1; mossDark = 0xff8bbd73;
        }
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'K' -> K;
                    case 'M' -> moss;
                    case 'G' -> mossDark;
                    case 'H' -> rockLight;
                    case 'L' -> rockMid;
                    case 'D' -> rockDark;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 폴짝 뛰어넘는 8비트 나무상자 장애물 (14x14). */
    static Bitmap woodCrate() {
        return cachedGrid("prop_crate", new String[]{
                "KKKKKKKKKKKKKK",
                "KUUUUUUUUUUUUK",
                "KUKNNNNNNNNKUK",
                "KUNKKKKKKKKNUK",
                "KUNKUUNNNUNNUK",
                "KUNKNUUNNUNNUK",
                "KUNKNNUUNNNNUK",
                "KUNKNNNUUNNNUK",
                "KUNKNNNNUUNNUK",
                "KUNKNNNNNUUNUK",
                "KUNKKKKKKKKNUK",
                "KUKNNNNNNNNKUK",
                "KNNNNNNNNNNNNK",
                "KKKKKKKKKKKKKK"
        });
    }

    /** 디테일한 8비트 해 오브젝트 (18x18, 2프레임 미세 빛살 반짝임). */
    static Bitmap sun(boolean warmEvening, int frame) {
        int f = frame & 1;
        String key = "prop_sun_" + (warmEvening ? "eve_" : "day_") + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = f == 0 ? new String[]{
                "........RR........",
                "........RR........",
                "..R.....LL.....R..",
                "...R..LLLLLL..R...",
                ".....LLYYYYLL.....",
                "....LYYWWWWYYL....",
                "...LYYWWWWWWYYL...",
                "...LYWWWWWWWWYL...",
                "RR.LYYWWWWWWYYL.RR",
                "RR.LYYYWWWWYYYL.RR",
                "...LYYYYYYYYYYL...",
                "...LYYYYYYYYYYL...",
                "....LYYYYYYYYL....",
                ".....LLYYYYLL.....",
                "...R..LLLLLL..R...",
                "..R.....LL.....R..",
                "........RR........",
                "........RR........"
        } : new String[]{
                ".........R........",
                "..R.....RR.....R..",
                "...R....LL....R...",
                "....R.LLLLLL.R....",
                ".....LLYYYYLL.....",
                "....LYYWWWWYYL....",
                "...LYYWWWWWWYYL...",
                "...LYWWWWWWWWYL...",
                ".R.LYYWWWWWWYYL.R.",
                ".R.LYYYWWWWYYYL.R.",
                "...LYYYYYYYYYYL...",
                "...LYYYYYYYYYYL...",
                "....LYYYYYYYYL....",
                ".....LLYYYYLL.....",
                "....R.LLLLLL.R....",
                "...R....LL....R...",
                "..R.....RR.....R..",
                "........R........."
        };
        int core = warmEvening ? 0xfffff1d6 : 0xfffffde8;
        int mid = warmEvening ? 0xfffbb362 : 0xfffde178;
        int rim = warmEvening ? 0xffe86e42 : 0xfff2b144;
        int ray = warmEvening ? 0xccf48c55 : 0xdcfbe38d;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'W' -> core;
                    case 'Y' -> mid;
                    case 'L' -> rim;
                    case 'R' -> ray;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 디테일한 8비트 초승달 오브젝트 (18x18, 분화구 음영 + 옆 반짝별 2프레임). */
    static Bitmap moon(int frame) {
        int f = frame & 1;
        String key = "prop_moon_" + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = f == 0 ? new String[]{
                "..................",
                "......WWWWWW......",
                "....WWYYYYYYCC....",
                "...WYYYYYCC.......",
                "..WYYYCCYY........",
                "..WYYCCYY....S....",
                ".WYYYYYY....SSS...",
                ".WYYYYY......S....",
                ".WYYYYC...........",
                ".WYYYYY...........",
                ".WYYCYYY..........",
                ".WYYYYYY..........",
                "..WYYYYYY.........",
                "..WYYYYYYCC...S...",
                "...WYYYYYYYYC.....",
                "....WWYYYYYYCC....",
                "......CCCCCC......",
                ".................."
        } : new String[]{
                "..................",
                "......WWWWWW......",
                "....WWYYYYYYCC....",
                "...WYYYYYCC.......",
                "..WYYYCCYY........",
                "..WYYCCYY.........",
                ".WYYYYYY.....S....",
                ".WYYYYY...........",
                ".WYYYYC...........",
                ".WYYYYY...........",
                ".WYYCYYY..........",
                ".WYYYYYY..........",
                "..WYYYYYY....S....",
                "..WYYYYYYCC.SSS...",
                "...WYYYYYYYYCS....",
                "....WWYYYYYYCC....",
                "......CCCCCC......",
                ".................."
        };
        int hi = 0xfffffae5;
        int body = 0xfff5dc8c;
        int crater = 0xffcfb163;
        int star = 0xfffff6cc;
        int h = grid.length;
        int w = 18;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'W' -> hi;
                    case 'Y' -> body;
                    case 'C' -> crater;
                    case 'S' -> star;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    static Bitmap butterfly(int frame) {
        return butterfly(0, frame);
    }

    /** 낮에 날아다니는 다채로운 8비트 나비 (노랑·분홍·하늘색 3종, 9x6). */
    static Bitmap butterfly(int variant, int frame) {
        int v = Math.abs(variant) % 3;
        int f = frame & 1;
        String key = "prop_bf_" + v + "_" + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = f == 0 ? new String[]{
                ".WW...WW.",
                "WLLW.WLLW",
                "WLLWKWLLW",
                ".WWKKKWW.",
                "..WWKWW..",
                "...W.W..."
        } : new String[]{
                "..W...W..",
                "..WW.WW..",
                ".WLLKLLW.",
                "..WWKWW..",
                "...WKWW..",
                "........."
        };
        int wingOuter = v == 0 ? Y : (v == 1 ? P : B);
        int wingInner = v == 0 ? L : (v == 1 ? R : A);
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'W' -> wingOuter;
                    case 'L' -> wingInner;
                    case 'K' -> K;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 밤에 반딧불이와 함께 날아다니는 작은 달빛 나방·밤곤충 (8x6). */
    static Bitmap nightMoth(int frame) {
        return (frame & 1) == 0 ? cachedGrid("prop_moth_0", new String[]{
                ".CC..CC.",
                "CWWCCWWC",
                "CWCKKCWC",
                ".CCKKCC.",
                "..CKKC..",
                "........"
        }) : cachedGrid("prop_moth_1", new String[]{
                "..C..C..",
                ".CWC.CWC",
                ".CCKKCC.",
                "..CKKC..",
                "........",
                "........"
        });
    }

    /** 아늑한 시골 오두막 (20x16) - 밤에는 창문에 따뜻한 불빛 점등. */
    static Bitmap cottage(boolean nightLit) {
        return cottageForWorld("cheese_village", nightLit);
    }

    /** 스테이지 테마별 지붕/벽 색상의 오두막 (눈 덮인 산장·벚꽃 집·단풍 산장·달빛 오두막 등, 20x16). */
    static Bitmap cottageForWorld(String worldId, boolean nightLit) {
        String key = "prop_cottage_" + safe(worldId) + "_" + (nightLit ? "n" : "d");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "............KK......",
                ".........KKKKNK.....",
                ".......KKRRRRNK.....",
                ".....KKRRRRRRRK.....",
                "...KKRRRRRRRRRRKK...",
                "..KRRRRRRRRRRRRRRK..",
                ".KRRRRRRRRRRRRRRRRK.",
                "KKKKKKKKKKKKKKKKKKKK",
                "..KWWWWWWWWWWWWWWK..",
                "..KWKKKKWWKKWWKKWK..",
                "..KWKYYKWWKNKKYYWK..",
                "..KWKYYKWWKNNKYYWK..",
                "..KWKKKKWWKNNKKKWK..",
                "..KWWWWWWWKNNKWWWK..",
                "..KCCCCCCCKNNKCCCK..",
                "..KKKKKKKKKKKKKKKK.."
        };
        int roof = R;
        int wall = W;
        int base = C;
        if ("snow_peak".equals(worldId) || "aurora_range".equals(worldId)) {
            roof = 0xfff5fbff; wall = 0xffc79e75; base = 0xff8c6647;
        } else if ("sakura_hill".equals(worldId)) {
            roof = 0xffe87ea4; wall = 0xfffff7f9; base = 0xffebd3dc;
        } else if ("autumn_mountain".equals(worldId)) {
            roof = 0xffbf4826; wall = 0xfff7e6cf; base = 0xffd1b38f;
        } else if ("moonlight_lake".equals(worldId)) {
            roof = 0xff3b5c82; wall = 0xffd5e1ed; base = 0xff8ea5ba;
        } else if ("mushroom_valley".equals(worldId)) {
            roof = 0xffd94854; wall = 0xfff5ecd8; base = 0xffb8a78c;
        } else if ("cloud_summit".equals(worldId)) {
            roof = 0xff5fa8db; wall = 0xfffffdf5; base = 0xffdce8f2;
        }
        int win = nightLit ? 0xffffe27a : 0xff7fb6d9;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                char ch = row.charAt(x);
                int c = switch (ch) {
                    case 'Y' -> win;
                    case 'R' -> roof;
                    case 'W' -> wall;
                    case 'C' -> base;
                    default -> colorFor(ch);
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 이끼 낀 고대 돌 아치 유적 (18x16). */
    static Bitmap stoneArch(String worldId) {
        String key = "prop_arch_" + safe(worldId);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "...KKKKKKKKKKKK...",
                "..KMMLLLLLLLLGGK..",
                ".KMLHLLLLLLLLDDGK.",
                ".KLLLLLLLLLLDDDDK.",
                "KLLLLKKKKKKKKDDDDK",
                "KLLLK........KDDDK",
                "KLLK..........KDDK",
                "KLLK..........KDDK",
                "KLLK..........KDDK",
                "KLLK..........KDDK",
                "KMLK..........KGDK",
                "KLLK..........KDDK",
                "KLLK..........KDDK",
                "KDDK..........KDDK",
                "KDDK..........KDDK",
                "KKKK..........KKKK"
        };
        int moss = "snow_peak".equals(worldId) || "aurora_range".equals(worldId) ? 0xfff4fbff : M;
        int mossDark = "snow_peak".equals(worldId) || "aurora_range".equals(worldId) ? 0xffc6dce8 : G;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'K' -> K;
                    case 'M' -> moss;
                    case 'G' -> mossDark;
                    case 'H' -> 0xffbcc6ca;
                    case 'L' -> 0xff8d999e;
                    case 'D' -> 0xff5f6b72;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 숲길·마을 가로등 (8x15) - 밤에는 따뜻한 호박빛 발광. */
    static Bitmap trailLantern(boolean nightLit) {
        String key = "prop_lantern_" + (nightLit ? "night" : "day");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "..KKKK..",
                ".KTTTTK.",
                "KKKKKKKK",
                ".KYYYYK.",
                ".KYWWYK.",
                ".KYYYYK.",
                "..KKKK..",
                "...KK...",
                "...KN...",
                "...KN...",
                "...KN...",
                "...KN...",
                "...KN...",
                "..KNNK..",
                "..KKKK.."
        };
        int lampOuter = nightLit ? 0xfff8cf5b : 0xffb8ccd4;
        int lampCore = nightLit ? 0xfffffce0 : 0xffeef6f8;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'Y' -> lampOuter;
                    case 'W' -> lampCore;
                    default -> colorFor(row.charAt(x));
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 낮 하늘을 유유히 떠다니는 8비트 열기구 (14x18, 3가지 색상). */
    static Bitmap hotAirBalloon(int variant) {
        int v = Math.abs(variant) % 3;
        String key = "prop_balloon_" + v;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                "....KKKKKK....",
                "..KKAAWWAAKK..",
                ".KAAAWWWWAAAK.",
                "KAAAWWWWWWAAAK",
                "KAAAWWWWWWAAAK",
                "KAAAWWWWWWAAAK",
                "KBBBWWWWWWBBBK",
                ".KBBWWWWWWBBK.",
                ".KBBWWWWWWBBK.",
                "..KBBWWWWBBK..",
                "...KBBWWBBK...",
                "....KKKKKK....",
                "....K....K....",
                ".....K..K.....",
                "....KKKKKK....",
                "....KUUUUK....",
                "....KNNNNK....",
                "....KKKKKK...."
        };
        int primary = v == 0 ? R : (v == 1 ? B : O);
        int stripe = v == 0 ? Y : (v == 1 ? W : L);
        int accent = v == 0 ? 0xffc7424d : (v == 1 ? 0xff3f8eb5 : S);
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'A' -> primary;
                    case 'W' -> stripe;
                    case 'B' -> accent;
                    default -> colorFor(row.charAt(x));
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 먼 하늘을 나는 작은 철새 실루엣 (7x4, 2프레임). */
    static Bitmap flockBird(int frame) {
        return (frame & 1) == 0 ? cachedGrid("prop_flock_0", new String[]{
                "K.....K",
                ".KK.KK.",
                "..KKK..",
                "......."
        }) : cachedGrid("prop_flock_1", new String[]{
                ".......",
                ".KK.KK.",
                "K..K..K",
                "......."
        });
    }

    /** 길 위에서 반짝이는 보물/열매 수집 오브젝트 (9x9, 2종: 황금 도토리 / 베리 보석). */
    static Bitmap trailTreasure(int variant, int frame) {
        int v = Math.abs(variant) % 2;
        int f = frame & 1;
        String key = "prop_tr_" + v + "_" + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = v == 0 ? (f == 0 ? new String[]{
                "....W....",
                "..KKKKK..",
                ".KYYYYYK.",
                "KYWWYYYYK",
                "KYWYYYYYK",
                "KYYYYLLYK",
                ".KYYYYYK.",
                "..KKKKK..",
                "........."
        } : new String[]{
                ".W.....W.",
                "..KKKKK..",
                ".KYYYYYK.",
                "KYYWWYYYK",
                "KYYYYYYYK",
                "KYYYYLLYK",
                ".KYYYYYK.",
                "..KKKKK..",
                "....W...."
        }) : (f == 0 ? new String[]{
                "....W....",
                "...KMK...",
                "..KRRRK..",
                ".KRWWRRK.",
                ".KRRRRRK.",
                ".KRRPRRK.",
                "..KRRRK..",
                "...KKK...",
                "........."
        } : new String[]{
                ".W.....W.",
                "...KMK...",
                "..KRRRK..",
                ".KRRWRRK.",
                ".KRRRRRK.",
                ".KRRPRRK.",
                "..KRRRK..",
                "...KKK...",
                "....W...."
        });
        return cachedGrid(key, grid);
    }

    /** 유니크 이벤트: 짖으며 3분간 고양이를 따라다니는 작은 새끼 강아지 (13x11, 왼쪽 방향 기본). */
    static Bitmap puppy(int frame, boolean barking) {
        int f = frame & 1;
        String key = "ani_puppy_" + (barking ? "b_" : "w_") + f;
        if (barking) {
            return cachedGrid(key, f == 0 ? new String[]{
                    "...KK........",
                    "..KCCKK....KK",
                    ".KNCCCK...KCK",
                    "KNECCCKKK.KCK",
                    "KRCCCCCCCWK..",
                    "KPPCCCCCCCCK.",
                    ".KCCCCCCCCCK.",
                    "..KCCWWWWCCK.",
                    "..KCCKKKKCCK.",
                    ".KCK......KCK",
                    ".KK........KK"
            } : new String[]{
                    "...KK.....KK.",
                    "..KCCKK..KCK.",
                    ".KNCCCK..KCK.",
                    "KNECCCKKKCK..",
                    "KRCCCCCCCWK..",
                    "KPPCCCCCCCCK.",
                    ".KCCCCCCCCCK.",
                    "..KCCWWWWCCK.",
                    "...KCKKKKCK..",
                    "...KK....KK..",
                    "............."
            });
        }
        return cachedGrid(key, f == 0 ? new String[]{
                "...KK........",
                "..KCCKK....KK",
                ".KNCCCK...KCK",
                "KNECCCKKK.KCK",
                "KECCCCCCCWK..",
                ".KCCCCCCCCCK.",
                ".KCCCCCCCCCK.",
                "..KCCWWWWCCK.",
                "..KCCKKKKCCK.",
                ".KCK......KCK",
                ".KK........KK"
        } : new String[]{
                "..........KK.",
                "...KK....KCK.",
                "..KCCKK..KCK.",
                ".KNCCCKKKCK..",
                "KNECCCCCCWK..",
                "KECCCCCCCCCK.",
                ".KCCCCCCCCCK.",
                "..KCCWWWWCCK.",
                "...KCKKKKCK..",
                "...KK....KK..",
                "............."
        });
    }

    /** 밤 전용 부엉이 (12x10, 노란 눈 + 조용한 날갯짓 2프레임). */
    static Bitmap owl(int frame) {
        return (frame & 1) == 0 ? cachedGrid("ani_owl_0", new String[]{
                "..KK....KK..",
                ".KNNKKKKNNK.",
                "KNNWYWKWYNNK",
                "KNNWWLWWNNNK",
                "KKNCCCCCCNNK",
                "KNKCCCCCCKNK",
                "KK.KCCCCK.KK",
                "...KNNNNK...",
                "....KLLK....",
                "............"
        }) : cachedGrid("ani_owl_1", new String[]{
                "K.KK....KK.K",
                "KKNNKKKKNNKK",
                "KNNWYWKWYNNK",
                ".KNWWLWWNNK.",
                "..KCCCCCCK..",
                "..KCCCCCCK..",
                "...KCCCCK...",
                "...KNNNNK...",
                "....KLLK....",
                "............"
        });
    }

    /** 고양이가 올라가 10초간 웅크려 잠자는 아늑한 휴식 오브젝트 (18x8, 방석 둥지 / 나무 벤치). */
    static Bitmap restSpot(int variant) {
        return (Math.abs(variant) % 2 == 0) ? cachedGrid("prop_rest_bed", new String[]{
                "...KKKKKKKKKKKK...",
                "..KWWWWWWWWWWWWK..",
                ".KWCCCCCCCCCCCCWK.",
                "KKULLLLLLLLLLLLUKK",
                "KUNNNNNNNNNNNNNNUK",
                "KNUNUNUNUNUNUNUNUK",
                ".KNNNNNNNNNNNNNNK.",
                "..KKKKKKKKKKKKKK.."
        }) : cachedGrid("prop_rest_bench", new String[]{
                ".KKKKKKKKKKKKKKKK.",
                "KUUUUUUUUUUUUUUUUK",
                "KNNNNWWWWWWWWNNNNK",
                "KKKKKKKKKKKKKKKKKK",
                "..KNNK......KNNK..",
                "..KUNK......KUNK..",
                "..KNNK......KNNK..",
                "..KKKK......KKKK.."
        });
    }

    /** 들판·숲길 지면에 촘촘히 배치되는 3종 풀·클로버 오브젝트 (10x6, 월드 색감 반영). */
    static Bitmap grassTuft(int variant, String worldId) {
        int v = Math.abs(variant) % 3;
        String key = "prop_grass_" + v + "_" + safe(worldId);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = switch (v) {
            case 0 -> new String[]{
                    ".M....M...",
                    ".MG..GM.M.",
                    "..MG.GMGM.",
                    ".MGGGGGGM.",
                    "TGGGGGGGGT",
                    ".TTTTTTTT."
            };
            case 1 -> new String[]{
                    "....M.....",
                    "..M.MG..M.",
                    ".MG.GG.GM.",
                    ".GGGGGGGG.",
                    "TGGGGGGGGT",
                    ".TTTTTTTT."
            };
            default -> new String[]{
                    "..M...M...",
                    ".MFM.MFM..",
                    "..M...M...",
                    ".MG.M.GM..",
                    "TGGGGGGGGT",
                    ".TTTTTTTT."
            };
        };
        int light = M, mid = G, dark = T, flower = Y;
        if ("green_forest".equals(worldId)) {
            light = 0xff62b56c; mid = 0xff2d7348; dark = 0xff19472e; flower = 0xfffff2a6;
        } else if ("sakura_hill".equals(worldId)) {
            light = 0xff9ec989; mid = 0xff6b9e62; dark = 0xff447047; flower = 0xffffa8c6;
        } else if ("mushroom_valley".equals(worldId)) {
            light = 0xff72cc9c; mid = 0xff3b8060; dark = 0xff1f4d3b; flower = 0xff8ef7ff;
        } else if ("blue_ridge".equals(worldId)) {
            light = 0xff82bfb8; mid = 0xff468085; dark = 0xff27525c; flower = 0xff8cc8ff;
        } else if ("autumn_mountain".equals(worldId)) {
            light = 0xfff0ad4e; mid = 0xffc96b30; dark = 0xff823e1f; flower = 0xffffdc6e;
        } else if ("moonlight_lake".equals(worldId)) {
            light = 0xff6da8bd; mid = 0xff336073; dark = 0xff1a3647; flower = 0xffffeb75;
        } else if ("snow_peak".equals(worldId)) {
            light = 0xffffffff; mid = 0xffcde3f2; dark = 0xff7094ad; flower = 0xff9be2ff;
        } else if ("cloud_summit".equals(worldId)) {
            light = 0xfffff5cc; mid = 0xff8cd1a8; dark = 0xff4d8f75; flower = 0xffffd859;
        } else if ("aurora_range".equals(worldId)) {
            light = 0xffe0fff8; mid = 0xff7ad4c8; dark = 0xff2f6670; flower = 0xffc49eff;
        }
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'M' -> light;
                    case 'G' -> mid;
                    case 'T' -> dark;
                    case 'F' -> flower;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 낮 꽃밭 주변을 날아다니는 작은 8비트 꿀벌 (6x5). */
    static Bitmap bee(int frame) {
        return (frame & 1) == 0 ? cachedGrid("prop_bee_0", new String[]{
                ".W..W.",
                ".KWWK.",
                "KYKYKK",
                "KYKYKK",
                ".KKKK."
        }) : cachedGrid("prop_bee_1", new String[]{
                "......",
                "..WW..",
                "KYKYKK",
                "KYKYKK",
                ".KKKK."
        });
    }

    /** 시냇가 나무다리 아래에서 폴짝 튀어 오르는 은빛 물고기 (9x6). */
    static Bitmap brookFish(int frame) {
        return (frame & 1) == 0 ? cachedGrid("prop_fish_0", new String[]{
                "...KKK...",
                ".KKAAAK.K",
                "KEAWAAKKB",
                "KAAAAAKKB",
                ".KKBBBK.K",
                "...KKK..."
        }) : cachedGrid("prop_fish_1", new String[]{
                "...KKK..K",
                ".KKAAAKKB",
                "KEAWAAKK.",
                "KAAAAAKKB",
                ".KKBBBK.K",
                "...KKK..."
        });
    }

    /** 밤 마을 위로 천천히 떠오르는 따뜻한 소원 풍등 (9x12). */
    static Bitmap skyLantern(int frame) {
        return (frame & 1) == 0 ? cachedGrid("prop_wish_0", new String[]{
                "..KKKKK..",
                ".KOOOOOK.",
                "KOOYYYOO.",
                "KOYWWWYOK",
                "KOYWWWYOK",
                "KOOYYYOO.",
                ".KOLLOK..",
                "..KKKK...",
                "...YY....",
                "....W....",
                ".........",
                "........."
        }) : cachedGrid("prop_wish_1", new String[]{
                "..KKKKK..",
                ".KOOOOOK.",
                "KOOYYYOOK",
                "KOYWWWYOK",
                "KOYWWWYOK",
                "KOOYYYOOK",
                ".KOOOOOK.",
                "..KKKKK..",
                "...YY....",
                "...WW....",
                "....Y....",
                "........."
        });
    }

    /** 낮 하늘 레어 이벤트: 귀여운 고양이 귀 모양 뭉게구름 (24x12). */
    static Bitmap catCloud(int topColor, int midColor, int shadowColor) {
        String key = "prop_catcloud_" + topColor + "_" + midColor + "_" + shadowColor;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = new String[]{
                ".....WW..........WW.....",
                "....WWWW........WWWW....",
                "...WWWWWW......WWWWWW...",
                "...WWWWWWWWWWWWWWWWWW...",
                "..WWWWWWWWWWWWWWWWWWWW..",
                ".WWWWWWCCCCCCCCCCWWWWWW.",
                "WWWWCCCCCCCCCCCCCCCCWWWW",
                "WWCCCCCCCCCCCCCCCCCCCCWW",
                "WWCCCCCCCCCCCCCCCCCCCCWW",
                ".CCCCCCCCCCCCCCCCCCCCCC.",
                "..SSSSSSSSSSSSSSSSSSSS..",
                "....SSSSSSSSSSSSSSSS...."
        };
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = switch (row.charAt(x)) {
                    case 'W' -> topColor;
                    case 'C' -> midColor;
                    case 'S' -> shadowColor;
                    default -> 0;
                };
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** ① 가계부 지출 오브젝트: 통통 튀는 아이스커피 컵 요정 (12x16, 2프레임). */
    static Bitmap coffeeCup(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                ".......KK...",
                "......KGGK..",
                ".....KGGK...",
                "..KKKKKKKK..",
                ".KWWWWWWWWK.",
                "KKKKKKKKKKKK",
                ".KAWAAAAWAK.",
                ".KNNNNNNNNK.",
                ".KNENNNNENK.",
                ".KNNUPPUNNK.",
                "..KNNNNNNK..",
                "..KNUNNUNK..",
                "..KNNNNNNK..",
                "...KKKKKK...",
                "...K....K...",
                "............"
        } : new String[]{
                "......KK....",
                ".....KGGK...",
                ".....KGGK...",
                "..KKKKKKKK..",
                ".KWWWWWWWWK.",
                "KKKKKKKKKKKK",
                ".KAAWAAWAAK.",
                ".KNNNNNNNNK.",
                ".KNENNNNENK.",
                ".KNNUPPUNNK.",
                "..KNNNNNNK..",
                "..KNNUUNNK..",
                "..KNNNNNNK..",
                "...KKKKKK...",
                "....K..K....",
                "............"
        };
        return cachedGrid("ledger_coffee_" + f, grid);
    }

    /** ① 가계부 지출 오브젝트: 김이 모락모락 나는 식비 밥그릇/치킨 그릇 (14x14, 2프레임). */
    static Bitmap foodBowl(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                "....W....W....",
                "...W....W.....",
                "....W....W....",
                "..............",
                "...KKKKKKKK...",
                "..KWWWWWWWWK..",
                ".KWWWYWWYWWWK.",
                "KKKKKKKKKKKKKK",
                "KRRRRRRRRRRRRK",
                ".KRRYYYYYYRRK.",
                ".KRRRRRRRRRRK.",
                "..KRRRRRRRRK..",
                "...KKKKKKKK...",
                ".............."
        } : new String[]{
                "...W....W.....",
                "....W....W....",
                "...W....W.....",
                "..............",
                "...KKKKKKKK...",
                "..KWWWWWWWWK..",
                ".KWWYWWWWYWWK.",
                "KKKKKKKKKKKKKK",
                "KRRRRRRRRRRRRK",
                ".KRRYYYYYYRRK.",
                ".KRRRRRRRRRRK.",
                "..KRRRRRRRRK..",
                "...KKKKKKKK...",
                ".............."
        };
        return cachedGrid("ledger_food_" + f, grid);
    }

    /** ① 가계부 지출 오브젝트: 높게 쌓인 쇼핑 리본 택배 상자 탑 (14x16). */
    static Bitmap parcelStack() {
        String[] grid = new String[]{
                "....KK..KK....",
                "...KRRKKRRK...",
                "..KKKKKKKKKK..",
                "..KUURRRRUUK..",
                "..KUNNRRNNUK..",
                "..KKKKKKKKKK..",
                ".KUUUURRUUUUK.",
                ".KUUUURRUUUUK.",
                ".KUNNNRRNNNUK.",
                ".KKKKKKKKKKKK.",
                "KUUUUURRUUUUUK",
                "KUUUUURRUUUUUK",
                "KUNNNNRRNNNNUK",
                "KUNNNNRRNNNNUK",
                "KKKKKKKKKKKKKK",
                ".............."
        };
        return cachedGrid("ledger_parcel", grid);
    }

    /** ② 절약·무지출 동행 친구: 황금 코인 슬롯이 빛나는 핑크 돼지저금통 (14x12, 2프레임 걷기). */
    static Bitmap piggyBank(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                ".....KYYK.....",
                "...KKPPPPKK...",
                "..KPPKYYKPPK..",
                ".KPPPPPPPPPPK.",
                "KPPPEPPPPPPPK.",
                "KPPWPPPPPPPPKK",
                "KPPPPPPPPPPPK.",
                ".KPPPPPPPPPPK.",
                "..KPPKKKKPPK..",
                "..KPK....KPK..",
                "..KK......KK..",
                ".............."
        } : new String[]{
                ".....KYYK.....",
                "...KKPPPPKK...",
                "..KPPKYYKPPK..",
                ".KPPPPPPPPPPK.",
                "KPPPEPPPPPPPK.",
                "KPPWPPPPPPPPKK",
                "KPPPPPPPPPPPK.",
                ".KPPPPPPPPPPK.",
                "...KPKKKKPK...",
                "...KPK..KPK...",
                "...KK....KK...",
                ".............."
        };
        return cachedGrid("ledger_piggy_" + f, grid);
    }

    /** ② 지출 과다 시 뒤로 펄럭이며 날리는 미니 영수증 조각 (8x10). */
    static Bitmap receiptPaper() {
        String[] grid = new String[]{
                ".KKKKKK.",
                "KWWWWWWK",
                "KWCCCCWK",
                "KWWWWWWK",
                "KWCCWCWK",
                "KWWWWWWK",
                "KWCCCCWK",
                "KWWWWWWK",
                "KWKWKWKK",
                ".K.K.K.."
        };
        return cachedGrid("ledger_receipt_paper", grid);
    }

    /** ① 이번 달 최고 지출 봉우리 번개 경고 깃발 (12x18). */
    static Bitmap peakWarningFlag() {
        String[] grid = new String[]{
                "..KKKKKKKK..",
                "..KRRRRRRK..",
                "..KRRYYRRK..",
                "..KRYRYRRK..",
                "..KRRYYRRK..",
                "..KRRRYRRK..",
                "..KRRRRRRK..",
                "..KKKKKKKK..",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                "..KNK.......",
                ".KKKKK......",
                "............"
        };
        return cachedGrid("ledger_peak_flag", grid);
    }

    /** ③ 충동구매 유혹 상인: 0=야식 포장마차 너구리, 1=반짝 세일 여우 상인 (16x18, 2프레임). */
    static Bitmap temptationMerchant(int variant, int frame) {
        int v = variant & 1;
        int f = frame & 1;
        String[] grid;
        if (v == 0) {
            // 야식 포장마차 너구리 (붉은 앞치마 + 손짓)
            grid = f == 0 ? new String[]{
                    "....KK....KK....",
                    "...KNNKKKKNNK...",
                    "..KNNNNNNNNNNK..",
                    "..KNKKWNNWKKNK..",
                    "..KNKEWNNWEKNK..",
                    "..KNNNNWWNNNNK..",
                    "...KNNWWWWNNK...",
                    "....KKKKKKKK....",
                    "...KRRRRRRRRK...",
                    "..KWRRRRRRRRWK..",
                    "..KWRRYYYYRRWK..",
                    "..KKRRRRRRRRKK..",
                    "...KRRRRRRRRK...",
                    "...KRRNNNNRRK...",
                    "....KNNKKNNK....",
                    "....KNN..NNK....",
                    "....KKK..KKK....",
                    "................"
            } : new String[]{
                    "....KK....KK....",
                    "...KNNKKKKNNK...",
                    "..KNNNNNNNNNNK..",
                    "..KNKKWNNWKKNK..",
                    "..KNKEWNNWEKNK..",
                    "..KNNNNWWNNNNK..",
                    "...KNNWWWWNNK...",
                    "..KKKKKKKKKK....",
                    ".KWWKRRRRRRRK...",
                    "..KKWRRRRRRRWK..",
                    "...KRRYYYYRRWK..",
                    "...KRRRRRRRRKK..",
                    "...KRRRRRRRRK...",
                    "...KRRNNNNRRK...",
                    "....KNNKKNNK....",
                    "....KNN..NNK....",
                    "....KKK..KKK....",
                    "................"
            };
        } else {
            // 반짝 세일 여우 상인 (황금 뱃지 + 초록 보따리)
            grid = f == 0 ? new String[]{
                    "...KK......KK...",
                    "..KOOK....KOOK..",
                    "..KOOOKKKKOOOK..",
                    "..KOOOOOOOOOOK..",
                    "..KOEOOOOOOEOK..",
                    "..KOWWWOOOWWOK..",
                    "...KWWWWWWWWK...",
                    "....KKKKKKKK....",
                    "...KGGGGGGGGK...",
                    "..KOGGYYYYGGOK..",
                    "..KOGGGGGGGGOK..",
                    "..KKGGGGGGGGKK..",
                    "...KGGGGGGGGK...",
                    "...KGGGOOGGGK...",
                    "....KOOKKOOK....",
                    "....KOO..OOK....",
                    "....KKK..KKK....",
                    "................"
            } : new String[]{
                    "...KK......KK...",
                    "..KOOK....KOOK..",
                    "..KOOOKKKKOOOK..",
                    "..KOOOOOOOOOOK..",
                    "..KOEOOOOOOEOK..",
                    "..KOWWWOOOWWOK..",
                    "...KWWWWWWWWK...",
                    "....KKKKKKKKKK..",
                    "...KGGGGGGGKWWK.",
                    "..KOGGYYYYGKKK..",
                    "..KOGGGGGGGGK...",
                    "..KKGGGGGGGGK...",
                    "...KGGGGGGGGK...",
                    "...KGGGOOGGGK...",
                    "....KOOKKOOK....",
                    "....KOO..OOK....",
                    "....KKK..KKK....",
                    "................"
            };
        }
        return cachedGrid("ledger_merchant_" + v + "_" + f, grid);
    }

    /** ⑤ 소비 TOP 카테고리 소품 (식비): 김 나는 작은 픽셀 포장마차/식당 (20x18). */
    static Bitmap foodStall() {
        String[] grid = new String[]{
                ".....W.......W......",
                "....W.......W.......",
                "..KKKKKKKKKKKKKKKK..",
                ".KRRWWRRWWRRWWRRWWK.",
                "KRRWWRRWWRRWWRRWWRWK",
                "KKKKKKKKKKKKKKKKKKKK",
                ".KNK...KYYK...KYYKNK",
                ".KNK...KYYK...KYYKNK",
                ".KNK....KK.....KKNK.",
                ".KNK..............NK",
                ".KNK..KWWK..KRRK..NK",
                ".KKKKKKKKKKKKKKKKKK.",
                ".KUUUUUUUUUUUUUUUUK.",
                ".KNNNNNNNNNNNNNNNNK.",
                ".KNUKKKKKKKKKKKKUNK.",
                ".KNK............KNK.",
                ".KKK............KKK.",
                "...................."
        };
        return cachedGrid("ledger_top_food", grid);
    }

    /** ⑤ 소비 TOP 카테고리 소품 (카페): 줄무늬 카페 파라솔 & 테이블 (18x18). */
    static Bitmap cafeParasol() {
        String[] grid = new String[]{
                "......KKKKKK......",
                "....KKRRWWRRKK....",
                "..KKRRWWRRWWRRKK..",
                ".KRRWWRRWWRRWWRRK.",
                "KRRWWRRWWRRWWRRWWK",
                "KKKKKKKKKKKKKKKKKK",
                "........KK........",
                "........NK........",
                "........NK........",
                "....KK..NK..KK....",
                "....WW..NK..WW....",
                "...KKKKKKKKKKKK...",
                "...KUUUUUUUUUUK...",
                "....KKKKNKKKKK....",
                "........NK........",
                "........NK........",
                "......KKKKKK......",
                ".................."
        };
        return cachedGrid("ledger_top_cafe", grid);
    }

    /** ⑤ 소비 TOP 카테고리 소품 (쇼핑): 리본 선물 상자 쇼윈도 (16x16). */
    static Bitmap giftDisplay() {
        String[] grid = new String[]{
                "....KK....KK....",
                "...KPPKKKKPPK...",
                "..KKKKKKKKKKKK..",
                ".KWWWWWPPWWWWWK.",
                ".KWWWWPPPPWWWWK.",
                ".KKKKKKKKKKKKKK.",
                ".KAAAWWPPWWAAAK.",
                ".KAAAWWPPWWAAAK.",
                ".KAAAWWPPWWAAAK.",
                ".KYYYYYPPYYYYYK.",
                ".KYYYYYPPYYYYYK.",
                ".KKKKKKKKKKKKKK.",
                ".KNNNNNNNNNNNNK.",
                ".KNNNNNNNNNNNNK.",
                ".KKKKKKKKKKKKKK.",
                "................"
        };
        return cachedGrid("ledger_top_shop", grid);
    }

    /** ⑤ 소비 TOP 카테고리 소품 (의료/생활): 반짝이는 약초 화단 (14x12). */
    static Bitmap herbGarden() {
        String[] grid = new String[]{
                "...Y......Y...",
                "..KMK....KMK..",
                ".KMMMK..KMMMK.",
                "..KGMK..KMGK..",
                "...KGK..KGK...",
                ".KKKKKKKKKKKK.",
                "KUUUUUUUUUUUUK",
                "KNNNNNNNNNNNNK",
                "KUNNNNNNNNNNUK",
                "KNNNNNNNNNNNNK",
                ".KKKKKKKKKKKK.",
                ".............."
        };
        return cachedGrid("ledger_top_med", grid);
    }

    /** ⑥ 실시간 결제/거래 추가 연출: 하늘에서 내려오는 영수증 낙하산 (14x18). */
    static Bitmap receiptParachute() {
        String[] grid = new String[]{
                "....KKKKKK....",
                "..KKRRWWRRKK..",
                ".KRRWWWRRWWWK.",
                "KRRWWWWRRWWWWK",
                "KRRWWWWRRWWWWK",
                "KKKKKKKKKKKKKK",
                ".K....KK....K.",
                "..K...KK...K..",
                "...K..KK..K...",
                "....KKKKKK....",
                "...KWWWWWWK...",
                "...KWCCCCWK...",
                "...KWWWWWWK...",
                "...KWCCWCWK...",
                "...KWWWWWWK...",
                "...KWCCCCWK...",
                "...KWKWKWKK...",
                "....K.K.K....."
        };
        return cachedGrid("ledger_parachute", grid);
    }

    /** ④ 캠핑 가구: 숲속 해먹 (20x12). */
    static Bitmap campHammock() {
        String[] grid = new String[]{
                ".KK..............KK.",
                ".KNK............KNK.",
                ".KNKK..........KKNK.",
                ".KNKCK........KCKNK.",
                ".KNK.KCCKKKKCCK.KNK.",
                ".KNK..KMMMMMMK..KNK.",
                ".KNK...KGGGGK...KNK.",
                ".KNK....KKKK....KNK.",
                ".KNK............KNK.",
                ".KNK............KNK.",
                "KKKKK..........KKKKK",
                "...................."
        };
        return cachedGrid("camp_hammock", grid);
    }

    /** ④ 캠핑 가구: 피크닉 매트 & 바구니 (18x10). */
    static Bitmap campPicnicMat() {
        String[] grid = new String[]{
                "......KKKKKK......",
                ".....KUUUUUUK.....",
                "....KUUUNNNUUK....",
                "...KKKKKKKKKKKK...",
                "..KRRWWRRWWRRWWK..",
                ".KWWRRWWRRWWRRWWK.",
                "KRRWWRRWWRRWWRRWWK",
                "KWWRRWWRRWWRRWWRWK",
                "KKKKKKKKKKKKKKKKKK",
                ".................."
        };
        return cachedGrid("camp_picnic", grid);
    }

    /** ④ 캠핑 가구: 2단 원목 캣타워 (14x20). */
    static Bitmap campCatTower() {
        String[] grid = new String[]{
                "...KKKKKKKK...",
                "..KCCCCCCCCK..",
                "..KKKKKKKKKK..",
                ".....KUNK.....",
                ".....KNNK.....",
                ".....KUNK.....",
                ".KKKKKKKKKKKK.",
                "KCCCCCCCCCCCCK",
                "KKKKKKKKKKKKKK",
                ".....KUNK.....",
                "..KKKKNNK.....",
                ".KUUUUKNK.....",
                ".KUKKKKNK.....",
                ".KUK..KNK.....",
                ".KUUUUUNK.....",
                "KKKKKKKKKKKKKK",
                "KUUUUUUUUUUUUK",
                "KNNNNNNNNNNNNK",
                "KKKKKKKKKKKKKK",
                ".............."
        };
        return cachedGrid("camp_tower", grid);
    }

    /** ① W1 지출냥이 마을 기믹: 편지 우체통 (12x18). */
    static Bitmap mailbox() {
        String[] grid = new String[]{
                "..KKKKKKKK..",
                ".KRRRRRRRRK.",
                "KRRRRRRRRRRK",
                "KRRWWWWWRRRK",
                "KRRWRRWRRRRK",
                "KRRRRRRRRRRK",
                "KRRRRRRYYRRK",
                "KKKKKKKKKKKK",
                ".....KNK....",
                ".....KNK....",
                ".....KNK....",
                ".....KNK....",
                ".....KNK....",
                ".....KNK....",
                ".....KNK....",
                "....KKKKK...",
                "............",
                "............"
        };
        return cachedGrid("gimmick_mailbox", grid);
    }

    /** ① W4 버섯 계곡 기믹: 2배 슈퍼 점프 대형 통통 버섯 (16x14). */
    static Bitmap bounceMushroom() {
        String[] grid = new String[]{
                "....KKKKKKKK....",
                "..KKRRRRRRRRKK..",
                ".KRRWWRRRRWWRRK.",
                "KRRWWWRRRRWWWRRK",
                "KRRRRRRRRRRRRRRK",
                "KRRWWRRRRRRWWRRK",
                "KKKKKKKKKKKKKKKK",
                "....KCCCCCCK....",
                "....KWWWWWWK....",
                "....KWWWWWWK....",
                "....KCCCCCCK....",
                "....KCCCCCCK....",
                "...KKKKKKKKKK...",
                "................"
        };
        return cachedGrid("gimmick_bounce_shroom", grid);
    }

    /** ① W6 단풍산 기믹: 바스락 낙엽 더미 (16x10). */
    static Bitmap leafPile() {
        String[] grid = new String[]{
                ".....KKKKKK.....",
                "...KKOORROOKK...",
                "..KOORROOYYOOK..",
                ".KROOYYOORROORK.",
                "KOOYYRROOYYRROOK",
                "KRROOYYRROOYYRRK",
                "KSSOOSSRRSSOOSSK",
                "KKKKKKKKKKKKKKKK",
                "................",
                "................"
        };
        return cachedGrid("gimmick_leaf_pile", grid);
    }

    /** ① W8 눈꽃 설산 기믹: 내리막 나무 눈썰매 (18x8). */
    static Bitmap woodSled() {
        String[] grid = new String[]{
                "...............KK.",
                ".KKKKKKKKKKKKKKUK.",
                "KUUUUUUUUUUUUUUUK.",
                "KKKKKKKKKKKKKKK...",
                "...KNK....KNK.....",
                ".KKKKKKKKKKKKKKK..",
                "KCCCCCCCCCCCCCCCK.",
                ".KKKKKKKKKKKKKKK.."
        };
        return cachedGrid("gimmick_sled", grid);
    }

    /** ① W5 푸른 능선 기믹: 나뭇잎 패러글라이더 (18x12). */
    static Bitmap leafGlider() {
        String[] grid = new String[]{
                "....KKKKKKKKKK....",
                "..KKMMMMMMMMMMKK..",
                ".KMMMMGGGGGGMMMMK.",
                "KMMMGGGGGGGGGGMMMK",
                "KGGGGTTTTTTTTGGGGK",
                "KKKKKKKKKKKKKKKKKK",
                "..K.....KK.....K..",
                "...K....KK....K...",
                "....K...KK...K....",
                ".....K..KK..K.....",
                "......KKKKKK......",
                ".................."
        };
        return cachedGrid("gimmick_glider", grid);
    }

    /** ⑤ 보물지도 유리병 조각 (10x12). */
    static Bitmap mapBottle() {
        String[] grid = new String[]{
                "...KKKK...",
                "...KNNK...",
                "..KAAAAK..",
                ".KAWWWWAK.",
                ".KAWORKAK.",
                ".KAWWWWAK.",
                ".KAWWWYAK.",
                ".KAWWWWAK.",
                ".KAAAAAAK.",
                "..KKKKKK..",
                "..........",
                ".........."
        };
        return cachedGrid("gimmick_map_bottle", grid);
    }

    /** 캠핑 꾸미기: 빈티지 캠핑 랜턴 (10x14, 2프레임 불빛). */
    static Bitmap campLantern(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                "...KKKK...",
                "..K....K..",
                "..KKKKKK..",
                ".KNNNNNNK.",
                ".KYYYYYYK.",
                ".KYWWWWYK.",
                ".KYWWWWYK.",
                ".KYYYYYYK.",
                ".KNNNNNNK.",
                "KKKKKKKKKK",
                "KNNNNNNNNK",
                ".KKKKKKKK.",
                "..........",
                ".........."
        } : new String[]{
                "...KKKK...",
                "..K....K..",
                "..KKKKKK..",
                ".KNNNNNNK.",
                ".KYWWWWYK.",
                ".KWWWWWWK.",
                ".KYWWWWYK.",
                ".KYYYYYYK.",
                ".KNNNNNNK.",
                "KKKKKKKKKK",
                "KNNNNNNNNK",
                ".KKKKKKKK.",
                "..........",
                ".........."
        };
        return cachedGrid("camp_lantern_" + f, grid);
    }

    /** 캠핑 꾸미기: 접이식 캠핑 의자 (14x14). */
    static Bitmap campChair() {
        String[] grid = new String[]{
                "..KKKKKKKKKK..",
                "..KGGGGGGGGK..",
                "..KGGMMMMGGK..",
                "..KGGGGGGGGK..",
                "..KGGGGGGGGK..",
                "..KKKKKKKKKK..",
                ".KUUUUKKUUUUK.",
                ".KKKKKKKKKKKK.",
                "..KGGGGGGGGK..",
                "..KKKKKKKKKK..",
                "..KNK....KNK..",
                "..KNK....KNK..",
                "..KKK....KKK..",
                ".............."
        };
        return cachedGrid("camp_chair", grid);
    }

    /** 캠핑 꾸미기: 드립 커피 테이블 (16x14, 2프레임 김). */
    static Bitmap campCoffeeTable(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                "....W.....W.....",
                "...W.....W......",
                "...KKKK.........",
                "..KCCCCK..KKKK..",
                ".KKCCCCK.KWWWWKK",
                ".K.KCCCK.KWWWW.K",
                "..KKKKKK..KKKK..",
                ".KKKKKKKKKKKKKK.",
                "KUUUUUUUUUUUUUUK",
                "KNNNNNNNNNNNNNNK",
                "KKKKKKKKKKKKKKKK",
                "..KNK......KNK..",
                "..KNK......KNK..",
                "..KKK......KKK.."
        } : new String[]{
                "...W.....W......",
                "....W.....W.....",
                "...KKKK.........",
                "..KCCCCK..KKKK..",
                ".KKCCCCK.KWWWWKK",
                ".K.KCCCK.KWWWW.K",
                "..KKKKKK..KKKK..",
                ".KKKKKKKKKKKKKK.",
                "KUUUUUUUUUUUUUUK",
                "KNNNNNNNNNNNNNNK",
                "KKKKKKKKKKKKKKKK",
                "..KNK......KNK..",
                "..KNK......KNK..",
                "..KKK......KKK.."
        };
        return cachedGrid("camp_coffee_" + f, grid);
    }

    /** 캠핑 꾸미기: 감성 통기타 & 통나무 (16x16). */
    static Bitmap campGuitar() {
        String[] grid = new String[]{
                "..........KKK...",
                ".........KNNNK..",
                ".........KNNK...",
                "........KNNK....",
                ".......KNNK.....",
                "......KNNK......",
                ".....KUUUK......",
                "....KUUUUUK.....",
                "...KUUOKUUUK....",
                "...KUUUOUUUK....",
                "..KUUUUUUUUUK...",
                "..KUUNNNNNUUK...",
                "..KUUUUUUUUUK...",
                "...KKKKKKKKK....",
                ".KKKKKKKKKKKKKK.",
                ".KNNNNNNNNNNNNK."
        };
        return cachedGrid("camp_guitar", grid);
    }

    /** 캠핑 꾸미기: 미니 연못 & 연꽃 (20x10, 2프레임 물결). */
    static Bitmap campPond(int frame) {
        int f = frame & 1;
        String[] grid = f == 0 ? new String[]{
                "......KK............",
                ".....KPPK...........",
                "....KPPPPK....KKK...",
                "..KKKKKKKKKKKKKKKK..",
                ".KBBBAABBBBBMMMBBBK.",
                "KBBBBBBBBAAAMMMBBBBK",
                "KBBAAABBBBBBBBBBBABK",
                ".KBBBBBBBBBBAAABBBK.",
                "..KKKKKKKKKKKKKKKK..",
                "...................."
        } : new String[]{
                "......KK............",
                ".....KPPK...........",
                "....KPPPPK....KKK...",
                "..KKKKKKKKKKKKKKKK..",
                ".KBBBBAAABBBMMMBBBK.",
                "KBBAAABBBBBAMMMBBBBK",
                "KBBBBBBBBBBBBAAABBBK",
                ".KBBBAAABBBBBBBABBK.",
                "..KKKKKKKKKKKKKKKK..",
                "...................."
        };
        return cachedGrid("camp_pond_" + f, grid);
    }

    /** 캠핑 꾸미기: 별빛 천체 망원경 (16x16). */
    static Bitmap campTelescope() {
        String[] grid = new String[]{
                "..........KKKK..",
                "........KKYYYYK.",
                "......KKYYYYAAK.",
                "....KKYYYYYYAAK.",
                "...KYYYYYYYYKK..",
                "..KYYYYYYYKK....",
                "..KYYYYYKK......",
                "...KKKKKK.......",
                "......KNK.......",
                ".....KNNNK......",
                "....KNKNKNK.....",
                "...KNK.K.KNK....",
                "..KNK..K..KNK...",
                ".KNK...K...KNK..",
                ".KK...KKK...KK..",
                "................"
        };
        return cachedGrid("camp_telescope", grid);
    }

    /** 캠핑 꾸미기: 빈티지 미니 캠핑카 (26x16). */
    static Bitmap campCaravan() {
        String[] grid = new String[]{
                ".....KKKKKKKKKKKKKKKK.....",
                "...KKWWWWWWWWWWWWWWWWKK...",
                "..KWWWWWWWWWWWWWWWWWWWWK..",
                ".KWWWWWWWWWWWWWWWWWWWWWWK.",
                ".KWWKKKKKKWWKKKKKKWWKKKKK.",
                ".KWWKAAAAKWWKAAAAKWWKAAAK.",
                ".KWWKAAAAKWWKAAAAKWWKAAAK.",
                ".KWWKKKKKKWWKKKKKKWWKKKKK.",
                ".KMMMMMMMMMMMMMMMMMMMMMMK.",
                "KGGGGGGGGGGGGGGGGGGGGGGGGK",
                "KGGYGGGGGGGGGGGGGGGGGGYGGK",
                "KKKKKKKKKKKKKKKKKKKKKKKKKK",
                "....KKKKK........KKKKK....",
                "...KKCCCKK......KKCCCKK...",
                "....KKKKK........KKKKK....",
                ".........................."
        };
        return cachedGrid("camp_caravan", grid);
    }

    /** 캠핑 꾸미기: 반짝 전구 가랜드 아이콘 (18x8). */
    static Bitmap campGarlandIcon() {
        String[] grid = new String[]{
                "KK..............KK",
                "..KK..........KK..",
                "....KKKKKKKKKK....",
                "..KYYK..KPPK..KYYK",
                "..KYYK..KPPK..KYYK",
                "...KK....KK....KK.",
                "..................",
                ".................."
        };
        return cachedGrid("camp_garland_icon", grid);
    }

    static void drawPixelBitmap(Canvas canvas, Bitmap bmp, float left, float top, int scale, Paint paint) {
        drawPixelBitmap(canvas, bmp, left, top, scale, false, paint);
    }

    static void drawPixelBitmap(Canvas canvas, Bitmap bmp, float left, float top, int scale, boolean flipX, Paint paint) {
        if (bmp == null || scale <= 0) return;
        int l = Math.round(left);
        int t = Math.round(top);
        int w = bmp.getWidth() * scale;
        int h = bmp.getHeight() * scale;
        if (flipX) {
            canvas.save();
            canvas.scale(-1f, 1f, l + w / 2f, t + h / 2f);
            canvas.drawBitmap(bmp, null, new Rect(l, t, l + w, t + h), paint);
            canvas.restore();
        } else {
            canvas.drawBitmap(bmp, null, new Rect(l, t, l + w, t + h), paint);
        }
    }

    private static Bitmap cachedGrid(String key, String[] grid) {
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        int h = grid.length;
        int w = grid[0].length();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            String row = grid[y];
            for (int x = 0; x < w; x++) {
                int c = colorFor(row.charAt(x));
                if (c != 0) bmp.setPixel(x, y, c);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 고양이 귀·이마·눈 위치에 자연스럽게 밀착되도록 정밀 조형된 모자·머리 장식 9종. */
    private static void applyHat(Bitmap bmp, String hatId, int hx, int crownY, int eyeY) {
        switch (hatId) {
            case "hat_leaf" -> {
                // 초록 새싹: 양쪽 귀 사이 정수리(hx+7)에서 자연스럽게 돋아난 쌍잎 새싹
                int leafBright = 0xff8ce673;
                int leafMid = 0xff4ea358;
                int stem = 0xff2f6b3e;
                px(bmp, hx + 7, crownY, stem);
                px(bmp, hx + 7, crownY - 1, stem);
                // 왼쪽 작은 잎
                px(bmp, hx + 5, crownY - 2, leafBright); px(bmp, hx + 6, crownY - 2, leafMid);
                px(bmp, hx + 6, crownY - 1, leafMid);
                // 오른쪽 큰 잎
                px(bmp, hx + 8, crownY - 2, leafBright); px(bmp, hx + 9, crownY - 2, leafBright);
                px(bmp, hx + 8, crownY - 1, leafMid); px(bmp, hx + 9, crownY - 1, stem);
                px(bmp, hx + 10, crownY - 2, stem);
            }
            case "hat_ribbon" -> {
                // 핑크 리본: 왼쪽 귀 아래쪽(hx+2..6)에 귀 끝을 가리지 않고 살포시 얹은 나비 리본
                int pinkDeep = 0xffd94e7a;
                int pinkHi = 0xffffcfe0;
                px(bmp, hx + 2, crownY, P); px(bmp, hx + 2, crownY + 1, pinkDeep);
                px(bmp, hx + 3, crownY, pinkHi); px(bmp, hx + 3, crownY + 1, P);
                px(bmp, hx + 4, crownY + 1, R); // 리본 중앙 매듭
                px(bmp, hx + 5, crownY, pinkHi); px(bmp, hx + 5, crownY + 1, P);
                px(bmp, hx + 6, crownY, P); px(bmp, hx + 6, crownY + 1, pinkDeep);
                px(bmp, hx + 4, crownY + 2, pinkDeep);
            }
            case "hat_beret" -> {
                // 화가 베레모: 귀 사이 정수리 위에 비스듬히 얹은 둥근 베레모 (양쪽 귀 유지!)
                int beretMain = 0xff994252;
                int beretHi = 0xffcc6b7d;
                int beretDark = 0xff5e2230;
                px(bmp, hx + 8, crownY - 3, beretDark); // 꼭지
                fillRect(bmp, hx + 6, crownY - 2, hx + 10, crownY - 2, beretHi);
                fillRect(bmp, hx + 5, crownY - 1, hx + 11, crownY - 1, beretMain);
                px(bmp, hx + 5, crownY - 1, beretHi);
                fillRect(bmp, hx + 6, crownY, hx + 10, crownY, beretDark);
            }
            case "hat_beanie" -> {
                // 빨간 비니: 양쪽 삼각 귀가 양옆으로 쏙 빠져나오도록 정수리(hx+5..10)에 포근하게 밀착!
                int redHi = 0xffff8278;
                int redDark = 0xff9e2a28;
                px(bmp, hx + 7, crownY - 3, W); px(bmp, hx + 8, crownY - 3, W); // 하얀 방울
                fillRect(bmp, hx + 6, crownY - 2, hx + 9, crownY - 2, redHi);
                fillRect(bmp, hx + 5, crownY - 1, hx + 10, crownY - 1, R);
                // 골지 접힘단 (이마 곡선에 맞춰 자연스럽게!)
                fillRect(bmp, hx + 5, crownY, hx + 10, crownY, redDark);
                px(bmp, hx + 6, crownY, R); px(bmp, hx + 8, crownY, R); px(bmp, hx + 10, crownY, R);
                fillRect(bmp, hx + 5, crownY + 1, hx + 10, crownY + 1, K);
            }
            case "hat_explorer" -> {
                // 숲속 등산모: 정수리에 얹힌 둥근 크라운 + 이마 위 곡선 챙 + 황금 띠 (얼굴 가림 0!)
                int hatHi = 0xff70b872;
                int hatDark = 0xff2b593c;
                fillRect(bmp, hx + 6, crownY - 2, hx + 9, crownY - 2, hatHi);
                fillRect(bmp, hx + 5, crownY - 1, hx + 10, crownY - 1, G);
                fillRect(bmp, hx + 5, crownY, hx + 10, crownY, Y); // 황금 띠
                px(bmp, hx + 7, crownY, R); // 붉은 탐험 배지
                fillRect(bmp, hx + 3, crownY + 1, hx + 12, crownY + 1, hatDark); // 자연스러운 곡선 챙
                fillRect(bmp, hx + 4, crownY + 1, hx + 11, crownY + 1, G);
            }
            case "hat_straw" -> {
                // 밀짚모자: 둥근 밀짚 돔 + 빨간 리본 띠 + 넓은 챙 (귀와 눈을 가리지 않게 균형 배치!)
                int strawHi = 0xfffff2ba;
                int strawDark = 0xffc79534;
                fillRect(bmp, hx + 6, crownY - 2, hx + 9, crownY - 2, strawHi);
                fillRect(bmp, hx + 5, crownY - 1, hx + 10, crownY - 1, Y);
                fillRect(bmp, hx + 5, crownY, hx + 10, crownY, R); // 빨간 리본 띠
                fillRect(bmp, hx + 2, crownY + 1, hx + 13, crownY + 1, strawDark);
                fillRect(bmp, hx + 3, crownY + 1, hx + 12, crownY + 1, Y);
                px(bmp, hx + 5, crownY + 1, strawDark); px(bmp, hx + 9, crownY + 1, strawDark);
            }
            case "hat_crown" -> {
                // 정상의 황금 왕관: 양 귀 사이 정수리(hx+5..10)에 딱 맞게 올린 3봉 황금 왕관!
                int goldDark = 0xffc78418;
                px(bmp, hx + 5, crownY - 2, Y);
                px(bmp, hx + 7, crownY - 2, W); px(bmp, hx + 8, crownY - 2, Y);
                px(bmp, hx + 10, crownY - 2, Y);
                fillRect(bmp, hx + 5, crownY - 1, hx + 10, crownY - 1, Y);
                px(bmp, hx + 6, crownY - 1, G); px(bmp, hx + 7, crownY - 1, R);
                px(bmp, hx + 8, crownY - 1, R); px(bmp, hx + 9, crownY - 1, B);
                fillRect(bmp, hx + 5, crownY, hx + 10, crownY, goldDark);
            }
            case "hat_astro" -> {
                // 전설 우주 헬멧: 얼굴과 양 귀가 투명하게 다 보이는 둥근 유리 돔 + 은빛 목 링!
                int rim = 0xbb7fd4ff;
                int rimSoft = 0x77b8ecff;
                int metal = 0xffd0dce6;
                fillRect(bmp, hx + 4, crownY - 3, hx + 11, crownY - 3, rim);
                px(bmp, hx + 2, crownY - 2, rim); px(bmp, hx + 3, crownY - 2, rimSoft);
                px(bmp, hx + 12, crownY - 2, rimSoft); px(bmp, hx + 13, crownY - 2, rim);
                px(bmp, hx + 1, crownY - 1, rim); px(bmp, hx + 14, crownY - 1, rim);
                fillRect(bmp, hx + 0, crownY, hx + 0, eyeY + 1, rim);
                fillRect(bmp, hx + 15, crownY, hx + 15, eyeY + 1, rim);
                // 둥근 유리 반짝 반사광
                px(bmp, hx + 2, crownY, W); px(bmp, hx + 3, crownY - 1, 0xddffffff);
                // 은빛 우주복 목 칼라
                fillRect(bmp, hx + 2, eyeY + 2, hx + 13, eyeY + 2, K);
                fillRect(bmp, hx + 3, eyeY + 2, hx + 12, eyeY + 2, metal);
                px(bmp, hx + 7, eyeY + 2, R); px(bmp, hx + 8, eyeY + 2, Y);
            }
            case "hat_shades" -> {
                // 황금 선글라스: 두 눈(hx+4, hx+10, eyeY)에만 슬림하게 밀착해 볼터치·입을 살림!
                int lens = 0xff1c222e;
                int goldRim = 0xfff8cf4c;
                fillRect(bmp, hx + 3, eyeY - 1, hx + 11, eyeY - 1, goldRim); // 슬림 상단 브릿지
                fillRect(bmp, hx + 3, eyeY, hx + 5, eyeY + 1, lens);         // 왼쪽 렌즈 (3×2)
                fillRect(bmp, hx + 9, eyeY, hx + 11, eyeY + 1, lens);        // 오른쪽 렌즈 (3×2)
                px(bmp, hx + 3, eyeY, W);                                     // 왼쪽 광택
                px(bmp, hx + 9, eyeY, W);                                     // 오른쪽 광택
                px(bmp, hx + 6, eyeY, goldRim); px(bmp, hx + 8, eyeY, goldRim);
                px(bmp, hx + 7, eyeY - 1, 0xfffff2a6);                        // 브릿지 광택
            }
            default -> { }
        }
    }

    /** 입·볼을 가리지 않고 고양이 목선에 2px 곡선으로 자연스럽게 감기는 목도리 · 꽃목걸이 · 마법사 망토. */
    private static void applyScarf(Bitmap bmp, String scarfId, int hx, int eyeY) {
        if (scarfId.isEmpty()) return;
        int neckY = eyeY + 2; // 턱 아래 목선 (볼터치 y=eyeY+1 아래!)
        if ("scarf_flower".equals(scarfId)) {
            // 노란 꽃목걸이: 목선을 따라 자연스럽게 곡선으로 걸친 데이지 화관
            fillRect(bmp, hx + 3, neckY + 1, hx + 11, neckY + 1, G);
            px(bmp, hx + 2, neckY, G); px(bmp, hx + 12, neckY, G);
            // 3송이 작은 꽃 (볼/입을 침범하지 않는 깔끔한 크기)
            px(bmp, hx + 4, neckY + 1, Y); px(bmp, hx + 3, neckY + 1, W); px(bmp, hx + 5, neckY + 1, W); px(bmp, hx + 4, neckY + 2, W);
            px(bmp, hx + 7, neckY + 1, P); px(bmp, hx + 7, neckY + 2, Y); px(bmp, hx + 8, neckY + 2, W);
            px(bmp, hx + 10, neckY + 1, Y); px(bmp, hx + 11, neckY + 1, W); px(bmp, hx + 10, neckY + 2, W);
            return;
        }
        if ("scarf_cape".equals(scarfId)) {
            // 전설 마법사 망토: 얇은 보랏빛 목깃 + 황금 브로치 + 고양이 등선을 따라 흐르는 유선형 망토!
            int purple = 0xff7a4ed4;
            int purpleHi = 0xffa880f7;
            int darkPurple = 0xff49258a;
            fillRect(bmp, hx + 3, neckY + 1, hx + 12, neckY + 1, purple);
            fillRect(bmp, hx + 4, neckY + 2, hx + 11, neckY + 2, darkPurple);
            px(bmp, hx + 7, neckY + 1, Y); // 황금 브로치
            // 등 곡선을 따라 자연스럽게 흘러내리는 망토 자락 (각진 상자 X!)
            fillRect(bmp, hx + 11, neckY + 1, hx + 16, neckY + 1, purpleHi);
            fillRect(bmp, hx + 12, neckY + 2, hx + 18, neckY + 2, purple);
            fillRect(bmp, hx + 13, neckY + 3, hx + 19, neckY + 3, purple);
            fillRect(bmp, hx + 14, neckY + 4, hx + 19, neckY + 4, darkPurple);
            px(bmp, hx + 15, neckY + 2, Y); // 금별 자수 1
            px(bmp, hx + 17, neckY + 3, Y); // 금별 자수 2
            return;
        }
        // 포근한 니트 스카프 (모스 그린 / 크림슨): 목선에 2px로 쏙 감기고 앞가슴에 살짝 늘어진 끝자락
        int c = "scarf_crimson".equals(scarfId) ? R : M;
        int hi = "scarf_crimson".equals(scarfId) ? 0xffff968e : 0xffa8e096;
        int dark = "scarf_crimson".equals(scarfId) ? 0xff9e2c2a : T;
        fillRect(bmp, hx + 3, neckY + 1, hx + 12, neckY + 1, c);
        fillRect(bmp, hx + 4, neckY + 2, hx + 11, neckY + 2, dark);
        px(bmp, hx + 5, neckY + 1, hi); px(bmp, hx + 8, neckY + 1, hi); px(bmp, hx + 11, neckY + 1, hi);
        // 가슴 옆으로 자연스럽게 내려온 스카프 끝단
        px(bmp, hx + 10, neckY + 3, c); px(bmp, hx + 11, neckY + 3, dark);
        px(bmp, hx + 10, neckY + 4, Y); px(bmp, hx + 11, neckY + 4, Y);
    }

    /** 고양이 등 곡선에 밀착되는 둥근 미니 등산 배낭(어깨끈 포함) 또는 유려한 순백 천사 날개. */
    private static void applyPack(Bitmap bmp, String packId, int hx, int eyeY) {
        if (packId.isEmpty() || "pack_forest".equals(packId)) return;
        int backY = eyeY + 1;
        if ("pack_wings".equals(packId)) {
            // 전설 천사 날개: 어깨에서 위·뒤로 우아하게 뻗은 깃털 실루엣 (꼬리·머리 간섭 최소화!)
            int shade = 0xffc6e4f7;
            px(bmp, hx + 12, backY + 1, Y); // 황금 날개 시작점
            // 상단 긴 깃털
            fillRect(bmp, hx + 13, backY - 2, hx + 17, backY - 2, W);
            px(bmp, hx + 18, backY - 3, W);
            // 중간 풍성한 깃털
            fillRect(bmp, hx + 12, backY - 1, hx + 17, backY - 1, W);
            px(bmp, hx + 18, backY - 1, shade);
            fillRect(bmp, hx + 12, backY, hx + 16, backY, W);
            px(bmp, hx + 17, backY, shade);
            // 하단 잔깃털
            fillRect(bmp, hx + 13, backY + 1, hx + 15, backY + 1, shade);
            return;
        }
        // 콤팩트 둥근 등산 배낭 (베리 레드 / 하늘 미니배낭): 등 곡선에 딱 맞는 크기 + 어깨끈 + 황금 버클!
        int main = "pack_berry".equals(packId) ? R : ("pack_sky".equals(packId) ? B : G);
        int hi = "pack_berry".equals(packId) ? 0xffff8f85 : ("pack_sky".equals(packId) ? 0xffa6e2ff : 0xff8ed682);
        int dark = "pack_berry".equals(packId) ? 0xff9e2c2a : ("pack_sky".equals(packId) ? 0xff3b73a8 : 0xff2f5c3a);
        // 배낭 본체 (둥근 모서리 6×5)
        fillRect(bmp, hx + 13, backY, hx + 17, backY, K);
        fillRect(bmp, hx + 12, backY + 1, hx + 18, backY + 3, K);
        fillRect(bmp, hx + 13, backY + 4, hx + 17, backY + 4, K);
        fillRect(bmp, hx + 13, backY + 1, hx + 17, backY + 1, hi);   // 상단 덮개
        fillRect(bmp, hx + 13, backY + 2, hx + 17, backY + 2, main); // 몸통
        fillRect(bmp, hx + 13, backY + 3, hx + 17, backY + 3, dark); // 하단 주머니
        px(bmp, hx + 15, backY + 2, Y); // 황금 버클
        // 앞어깨로 넘어가는 가방 끈!
        px(bmp, hx + 11, backY + 2, dark);
        px(bmp, hx + 11, backY + 3, dark);
    }

    /** ③ 가챠 전설 랜드마크: 김이 모락모락 피어오르는 노천 온천 (16x12, 1px 외곽선). */
    static Bitmap campOnsen(int frame) {
        int f = frame & 1;
        return cachedGrid("camp_onsen_" + f, f == 0 ? new String[]{
                "....W......W....",
                "...W........W...",
                "....W......W....",
                "..KKKKKKKKKKKK..",
                ".KTTTTTTTTTTTTK.",
                "KTBBBBBBBBBBBBTK",
                "KTBBWBBBBBBWBBTK",
                "KTBBBBBBBBBBBBTK",
                ".KTTTTTTTTTTTTK.",
                ".KDDDDDDDDDDDDK.",
                "..KKKKKKKKKKKK..",
                "................"
        } : new String[]{
                "...W........W...",
                "....W......W....",
                "...W........W...",
                "..KKKKKKKKKKKK..",
                ".KTTTTTTTTTTTTK.",
                "KTBBBBBBBBBBBBTK",
                "KTBBBBWBBBBWBBTK",
                "KTBBBBBBBBBBBBTK",
                ".KTTTTTTTTTTTTK.",
                ".KDDDDDDDDDDDDK.",
                "..KKKKKKKKKKKK..",
                "................"
        });
    }

    /** ③ 가챠 전설 랜드마크: 하늘로 두둥실 미니 열기구 (14x16, 1px 외곽선). */
    static Bitmap campBalloon(int frame) {
        int f = frame & 1;
        return cachedGrid("camp_balloon_" + f, f == 0 ? new String[]{
                "....KKKKKK....",
                "..KKRRYYBBKK..",
                ".KRRRYYYYBBBK.",
                "KRRRRYYYYBBBBK",
                "KRRRRYYYYBBBBK",
                "KRRRRYYYYBBBBK",
                ".KRRRYYYYBBBK.",
                "..KRRYYYYBBK..",
                "...KRRYYBBK...",
                "....KKKKKK....",
                ".....K..K.....",
                "....KYYK......",
                "....KTTTTK....",
                "....KDDDDK....",
                ".....KKKK.....",
                ".............."
        } : new String[]{
                "....KKKKKK....",
                "..KKRRYYBBKK..",
                ".KRRRYYYYBBBK.",
                "KRRRRYYYYBBBBK",
                "KRRRRYYYYBBBBK",
                "KRRRRYYYYBBBBK",
                ".KRRRYYYYBBBK.",
                "..KRRYYYYBBK..",
                "...KRRYYBBK...",
                "....KKKKKK....",
                ".....K..K.....",
                "....KOOK......",
                "....KTTTTK....",
                "....KDDDDK....",
                ".....KKKK.....",
                ".............."
        });
    }

    /** ③ 가챠 전설 랜드마크: 반짝이는 별빛 분수대 (14x14, 1px 외곽선). */
    static Bitmap campFountain(int frame) {
        int f = frame & 1;
        return cachedGrid("camp_fountain_" + f, f == 0 ? new String[]{
                ".....B..B.....",
                "....B.WW.B....",
                "...B..BB..B...",
                ".....KKKK.....",
                "....KCCCCK....",
                ".....KCCK.....",
                "..KKKKKKKKKK..",
                ".KBBBBBBBBBBK.",
                "KCCBBBBBBBBCCK",
                ".KCCCCCCCCCCK.",
                "..KKKKKKKKKK..",
                "...KCCCCCCK...",
                "..KKKKKKKKKK..",
                ".............."
        } : new String[]{
                "....B....B....",
                "...B..WW..B...",
                "....B.BB.B....",
                ".....KKKK.....",
                "....KCCCCK....",
                ".....KCCK.....",
                "..KKKKKKKKKK..",
                ".KBBWBBBBWBBK.",
                "KCCBBBBBBBBCCK",
                ".KCCCCCCCCCCK.",
                "..KKKKKKKKKK..",
                "...KCCCCCCK...",
                "..KKKKKKKKKK..",
                ".............."
        });
    }

    /** ① 캠핑 쉼터 신비의 알 부화기 (12x12, 1px 외곽선). */
    static Bitmap eggIncubator(int eggColor, boolean cracked) {
        String key = "egg_inc_" + eggColor + "_" + (cracked ? 1 : 0);
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] grid = cracked ? new String[]{
                "....KKKK....",
                "...KOOOOO...",
                "..KOOOOOOK..",
                "..KOOOWOOK..",
                ".KOOOOOOOOK.",
                ".KOOKOOOOOK.",
                ".KOOOKKOOOK.",
                "..KOOOOOOK..",
                ".KKTTTTTTKK.",
                "KTTTTTTTTTTK",
                ".KKKKKKKKKK.",
                "............"
        } : new String[]{
                "....KKKK....",
                "...KOOOOO...",
                "..KOOOOOOK..",
                "..KOOOWOOK..",
                ".KOOOOOOOOK.",
                ".KOOOOOOOOK.",
                ".KOOOOOOOOK.",
                "..KOOOOOOK..",
                ".KKTTTTTTKK.",
                "KTTTTTTTTTTK",
                ".KKKKKKKKKK.",
                "............"
        };
        Bitmap bmp = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 12; y++) {
            String row = grid[y];
            for (int x = 0; x < Math.min(12, row.length()); x++) {
                char c = row.charAt(x);
                int col = (c == 'O') ? eggColor : colorFor(c);
                if (col != 0) bmp.setPixel(x, y, col);
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** ⑨ 메가 로켓 피버용 8비트 빨강·황금 로켓 마운트 (20x10, 1px 외곽선). */
    static Bitmap catRocket(int frame) {
        int f = frame & 1;
        return cachedGrid("cat_rocket_" + f, f == 0 ? new String[]{
                "......KKKKKKKKK.....",
                "....KKRRRRRRRRRKK...",
                "..YYKRRWWBBRRRRRRK..",
                "OOYYKRRRRRRRRRRRRRK.",
                "OOYYKYYYYYYYYYYYYYRK",
                "..YYKRRRRRRRRRRRRRK.",
                "....KKRRRRRRRRRKK...",
                ".....KRRK...KRRK....",
                ".....KKK.....KKK....",
                "...................."
        } : new String[]{
                "......KKKKKKKKK.....",
                "....KKRRRRRRRRRKK...",
                ".OOYKRRWWBBRRRRRRK..",
                "YYYYKRRRRRRRRRRRRRK.",
                "YYYYKYYYYYYYYYYYYYRK",
                ".OOYKRRRRRRRRRRRRRK.",
                "....KKRRRRRRRRRKK...",
                ".....KRRK...KRRK....",
                ".....KKK.....KKK....",
                "...................."
        });
    }

    /**
     * 횡스크롤 방치형 라인 디펜스 전용 고디테일 충동소비 몬스터 5종 (22×20, 2프레임, 자동 1px 외곽선):
     * 0: 야식 슬라임 킹젤리 (지상)
     * 1: 아이스 카페 유령 (공중 ✈️)
     * 2: 택배 갑옷 골렘 (지상)
     * 3: 자동결제 문어 (지상)
     * 4: 충동 박쥐 드론 (공중 ✈️)
     */
    static Bitmap spendMonster(int kind, int frame) {
        int k = Math.abs(kind) % 5;
        int f = frame & 1;
        String key = "def_mon22_" + k + "_" + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;

        int w = 22, h = 20;
        int[][] px = new int[h][w];
        switch (k) {
            case 0 -> {
                // 0. 야식 슬라임 킹젤리 (보라 반투명 젤리 + 내부 치킨뼈 + 왕관 + 빛나는 노란 눈!)
                int body = 0xff8c52e8, hi = 0xffcfa8ff, deep = 0xff51269e;
                int dy = f == 0 ? 0 : 1;
                paintEllipse(px, 11, 13 + dy, 8.2f, 5.4f - dy * 0.5f, body);
                paintEllipse(px, 11, 15 + dy, 8.2f, 3.0f, deep);
                paintEllipse(px, 9, 10 + dy, 4.5f, 2.2f, hi);
                // 작은 황금 미니 왕관
                paintRect(px, 8, 5 + dy, 13, 7 + dy, Y);
                setPx(px, 8, 4 + dy, Y); setPx(px, 11, 4 + dy, W); setPx(px, 13, 4 + dy, Y);
                setPx(px, 11, 6 + dy, R);
                // 내부에 떠있는 바삭 치킨다리 실루엣
                paintEllipse(px, 14, 14 + dy, 2.2f, 1.5f, 0xffd98236);
                setPx(px, 16, 15 + dy, W); setPx(px, 17, 15 + dy, W);
                // 매서운 빛나는 노란 눈 & 지그재그 입
                paintRect(px, 6, 11 + dy, 8, 12 + dy, K); setPx(px, 7, 11 + dy, Y);
                paintRect(px, 11, 11 + dy, 13, 12 + dy, K); setPx(px, 12, 11 + dy, Y);
                paintRect(px, 8, 14 + dy, 11, 14 + dy, K);
                setPx(px, 9, 14 + dy, W); setPx(px, 11, 14 + dy, W);
            }
            case 1 -> {
                // 1. 아이스 카페 유령 (공중 ✈️: 휘핑크림 + 초록 빨대 + 아이스라떼 컵 + 유령 꼬리!)
                int cup = 0xffc99663, cupDark = 0xff7d4e29, cream = 0xfffffaf0, mint = 0xff5ee8c4;
                int bob = f == 0 ? 0 : -1;
                // 초록 줄무늬 빨대
                paintRect(px, 12, 1 + bob, 13, 5 + bob, 0xff2f9e66);
                setPx(px, 12, 2 + bob, W); setPx(px, 13, 4 + bob, W);
                // 휘핑크림 돔
                paintEllipse(px, 11, 6 + bob, 5.2f, 2.6f, cream);
                paintRect(px, 5, 7 + bob, 16, 8 + bob, 0xffdce8f2); // 투명 컵 뚜껑
                // 아이스커피 몸통 + 얼음 조각
                paintRect(px, 6, 9 + bob, 15, 15 + bob, cup);
                paintRect(px, 6, 13 + bob, 15, 15 + bob, cupDark);
                paintRect(px, 7, 9 + bob, 9, 10 + bob, 0xffe4f6ff); // 얼음
                paintRect(px, 12, 10 + bob, 14, 11 + bob, 0xffe4f6ff);
                // 유령 꼬리 & 팔랑이는 유령 팔
                for (int tx = 6; tx <= 15; tx += 3) {
                    paintRect(px, tx, 16 + bob, tx + 1, 17 + bob + ((tx + f) % 2), cupDark);
                }
                paintRect(px, 3, 10 + bob + f, 5, 12 + bob + f, cream);
                paintRect(px, 16, 10 + bob - f, 18, 12 + bob - f, cream);
                // 빛나는 민트 유령 눈
                paintRect(px, 7, 11 + bob, 9, 12 + bob, K); setPx(px, 8, 11 + bob, mint);
                paintRect(px, 12, 11 + bob, 14, 12 + bob, K); setPx(px, 13, 11 + bob, mint);
            }
            case 2 -> {
                // 2. 택배 갑옷 골렘 (지상: 중장갑 골판지 상자 거인 + 붉은 테이프 + 붉은 바이저 + 거대 주먹!)
                int box = 0xffcf9456, boxHi = 0xffe8b77d, boxDark = 0xff8a572a, tape = 0xffe04856;
                int step = f == 0 ? 0 : 1;
                // 머리 박스 + 붉은 리본
                paintRect(px, 7, 3, 14, 8, box);
                paintRect(px, 7, 3, 14, 4, boxHi);
                paintRect(px, 10, 3, 11, 8, tape);
                // 붉은 레이저 바이저 눈
                paintRect(px, 7, 5, 13, 6, K);
                setPx(px, 8, 5, R); setPx(px, 9, 5, Y); setPx(px, 12, 5, R);
                // 육중한 몸통 갑옷 + X자 테이프
                paintRect(px, 5, 9, 16, 15, box);
                paintRect(px, 5, 13, 16, 15, boxDark);
                paintRect(px, 10, 9, 11, 15, tape);
                paintRect(px, 5, 11, 16, 12, tape);
                // 거대 양팔 주먹
                paintRect(px, 2, 9 + step, 4, 14 + step, boxDark);
                paintRect(px, 2, 9 + step, 4, 10 + step, boxHi);
                paintRect(px, 17, 10 - step, 19, 15 - step, boxDark);
                paintRect(px, 17, 10 - step, 19, 11 - step, boxHi);
                // 다리
                paintRect(px, 6, 16, 9, 18 - step, boxDark);
                paintRect(px, 12, 16, 15, 18 - (1 - step), boxDark);
            }
            case 3 -> {
                // 3. 자동결제 문어 (지상: 크림슨 돔 머리 + 황금 코인 눈 + 꿈틀거리는 6개 촉수!)
                int oct = 0xffd94265, octHi = 0xffff88a4, octDark = 0xff8a1f3d;
                paintEllipse(px, 11, 8, 6.8f, 5.2f, oct);
                paintEllipse(px, 9, 6, 3.4f, 2.2f, octHi);
                paintRect(px, 5, 11, 16, 13, octDark);
                // 사악한 눈썹 + 황금 코인 눈
                paintRect(px, 6, 7, 9, 9, K); paintRect(px, 7, 8, 8, 9, Y); setPx(px, 7, 8, W);
                paintRect(px, 12, 7, 15, 9, K); paintRect(px, 13, 8, 14, 9, Y); setPx(px, 13, 8, W);
                // 꿈틀거리는 6개 촉수
                int[] tx = {3, 6, 9, 12, 15, 18};
                for (int i = 0; i < tx.length; i++) {
                    int wave = ((i + f) % 2 == 0) ? 1 : -1;
                    paintRect(px, tx[i], 13, tx[i] + 1, 17, i % 2 == 0 ? oct : octDark);
                    setPx(px, tx[i] + wave, 18, octHi);
                }
            }
            default -> {
                // 4. 충동 박쥐 드론 (공중 ✈️: 펼쳐진 붉은 박쥐 날개 + 붉은 눈 + 매달린 SALE 황금 태그!)
                int wing = 0xff3b2c4d, wingNeon = 0xffe8466a, body = 0xff574070;
                int flap = f == 0 ? -2 : 2;
                // 양쪽 큰 날개
                for (int i = 0; i < 6; i++) {
                    int wy = 8 + (flap * i) / 5;
                    paintRect(px, 1 + i, wy, 2 + i, wy + 3, i % 2 == 0 ? wing : wingNeon);
                    paintRect(px, 19 - i, wy, 20 - i, wy + 3, i % 2 == 0 ? wing : wingNeon);
                }
                // 박쥐 머리 & 뾰족 귀
                paintEllipse(px, 11, 9, 4.0f, 3.6f, body);
                paintRect(px, 8, 4, 9, 6, wingNeon);
                paintRect(px, 13, 4, 14, 6, wingNeon);
                setPx(px, 9, 9, Y); setPx(px, 13, 9, Y); // 빛나는 눈
                // 아래 매달린 황금 SALE 가격표!
                setPx(px, 11, 13, K);
                paintRect(px, 8, 14, 14, 17, Y);
                paintRect(px, 9, 15, 13, 16, R);
                setPx(px, 10, 15, W); setPx(px, 12, 15, W);
            }
        }
        Bitmap bmp = finalizeOutlinedPixelGrid(px, w, h, K);
        CACHE.put(key, bmp);
        return bmp;
    }

    /**
     * 👑 10개 스테이지별 고유 초대형 보스 (30×28, 2프레임, 자동 1px 외곽선 + 웅장한 왕관·날개·갑주 디테일!):
     * Stage 1: 치킨킹 / Stage 2: 숲 늑대상인 / Stage 3: 벚꽃 디저트 마녀(✈️) / Stage 4: 맹독 버섯군주 /
     * Stage 5: 폭풍 그리폰(✈️) / Stage 6: 단풍 택배황제 / Stage 7: 심해 크라켄 /
     * Stage 8: 빙하 예티제왕 / Stage 9: 천공 번개드래곤(✈️) / Stage 10: 오로라 공허마왕(✈️)
     */
    static Bitmap stageBoss(int worldIdx, int frame) {
        int idx = Math.max(0, Math.min(9, worldIdx));
        int f = frame & 1;
        String key = "def_boss30_" + idx + "_" + f;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;

        int w = 30, h = 28;
        int[][] px = new int[h][w];
        int bob = f == 0 ? 0 : 1;

        switch (idx) {
            case 0 -> {
                // STAGE 1: 👑 골목 대장 치킨킹 (거대 황금 바삭 괴수 + 붉은 망토 + 루비 왕관!)
                paintEllipse(px, 17, 17 + bob, 9.5f, 7.5f, 0xffb82c3a); // 붉은 망토
                paintEllipse(px, 14, 15 + bob, 8.2f, 8.5f, 0xffe3933b); // 바삭 몸통
                paintEllipse(px, 14, 19 + bob, 8.0f, 4.5f, 0xffb3611d);
                paintEllipse(px, 12, 11 + bob, 5.2f, 3.2f, 0xfff8c663); // 하이라이트
                // 황금 왕관
                paintRect(px, 9, 4 + bob, 18, 7 + bob, Y);
                setPx(px, 9, 2 + bob, Y); setPx(px, 13, 2 + bob, W); setPx(px, 14, 2 + bob, Y); setPx(px, 18, 2 + bob, Y);
                setPx(px, 13, 5 + bob, R); setPx(px, 14, 5 + bob, R);
                // 부리 + 분노 눈
                paintRect(px, 5, 13 + bob, 9, 15 + bob, 0xffffc842);
                paintRect(px, 9, 10 + bob, 12, 12 + bob, K); setPx(px, 10, 11 + bob, R); setPx(px, 11, 11 + bob, Y);
                // 다리
                paintRect(px, 10, 23, 13, 26, 0xffd97c26);
                paintRect(px, 16, 23, 19, 26 - bob, 0xffd97c26);
            }
            case 1 -> {
                // STAGE 2: 👑 심야 숲 늑대 상인 (거대 다크 울프 + 붉은 상인 망토 + 황금 송곳니!)
                paintEllipse(px, 17, 17 + bob, 9.5f, 7.2f, 0xff9e2a36); // 망토
                paintEllipse(px, 14, 14 + bob, 7.8f, 7.2f, 0xff495366); // 늑대 몸통
                paintEllipse(px, 13, 10 + bob, 6.2f, 5.2f, 0xff627087); // 머리
                // 뾰족한 늑대 귀
                paintRect(px, 8, 3 + bob, 10, 7 + bob, 0xff3b4252);
                paintRect(px, 16, 3 + bob, 18, 7 + bob, 0xff3b4252);
                // 황금 어깨 갑주 & 붉은 눈
                paintRect(px, 6, 15 + bob, 10, 18 + bob, Y);
                paintRect(px, 8, 9 + bob, 11, 11 + bob, K); setPx(px, 9, 10 + bob, Y);
                paintRect(px, 13, 9 + bob, 16, 11 + bob, K); setPx(px, 14, 10 + bob, Y);
                // 송곳니
                paintRect(px, 7, 13 + bob, 13, 14 + bob, K);
                setPx(px, 8, 14 + bob, W); setPx(px, 12, 14 + bob, W);
                paintRect(px, 10, 21, 13, 26, 0xff333a47);
                paintRect(px, 16, 21, 19, 26 - bob, 0xff333a47);
            }
            case 2 -> {
                // STAGE 3: 👑 벚꽃 디저트 마녀 (공중 ✈️: 뾰족 벚꽃 마녀모자 + 마카롱 지팡이 + 분홍 망토!)
                int lift = f == 0 ? -1 : 1;
                // 뾰족 벚꽃 마녀 모자
                paintRect(px, 6, 8 + lift, 22, 10 + lift, 0xffc74e7e);
                paintEllipse(px, 14, 6 + lift, 5.5f, 3.2f, 0xffe874a0);
                paintRect(px, 13, 2 + lift, 17, 4 + lift, 0xffffb5d0);
                // 분홍 마법 망토 & 얼굴
                paintEllipse(px, 15, 17 + lift, 8.5f, 6.5f, 0xff8c3663);
                paintEllipse(px, 14, 13 + lift, 5.2f, 4.2f, 0xffffefe6);
                setPx(px, 11, 13 + lift, 0xffb82e66); setPx(px, 16, 13 + lift, 0xffb82e66);
                // 마카롱 마법 지팡이 & 빗자루
                paintRect(px, 3, 20 + lift, 26, 22 + lift, 0xff8a5530);
                paintEllipse(px, 6, 14 + lift, 3.0f, 2.5f, 0xffff9ec2);
                setPx(px, 6, 14 + lift, Y);
            }
            case 3 -> {
                // STAGE 4: 👑 맹독 거대 버섯 군주 (거대 보라-크림슨 점박이 버섯갓 + 형광 눈 + 이끼 팔!)
                paintEllipse(px, 15, 10 + bob, 11.8f, 6.8f, 0xff8a36c9);
                paintEllipse(px, 15, 7 + bob, 9.0f, 3.6f, 0xffb866f5);
                // 형광 포자 점박이
                paintEllipse(px, 9, 8 + bob, 2.0f, 1.5f, 0xff7ef7e6);
                paintEllipse(px, 16, 6 + bob, 2.2f, 1.6f, 0xfffff2a6);
                paintEllipse(px, 21, 9 + bob, 2.0f, 1.5f, 0xff7ef7e6);
                // 단단한 버섯 기둥 몸통
                paintRect(px, 9, 15 + bob, 20, 24, 0xffe8dcc2);
                paintRect(px, 9, 21, 20, 24, 0xff447d58); // 이끼 갑옷
                // 거대 팔
                paintRect(px, 4, 16 + bob, 8, 22, 0xff5a9c6e);
                paintRect(px, 21, 16 - bob, 25, 22, 0xff5a9c6e);
                // 형광 민트 눈
                paintRect(px, 10, 17 + bob, 13, 19 + bob, K); setPx(px, 11, 18 + bob, 0xff7ef7e6);
                paintRect(px, 16, 17 + bob, 19, 19 + bob, K); setPx(px, 17, 18 + bob, 0xff7ef7e6);
            }
            case 4 -> {
                // STAGE 5: 👑 푸른 폭풍 세일 그리폰 (공중 ✈️: 거대 코발트·황금 날개 + 번개 볏 + 독수리 부리!)
                int flap = f == 0 ? -3 : 2;
                // 거대 양날개
                for (int i = 0; i < 8; i++) {
                    int wy = 11 + (flap * i) / 7;
                    paintRect(px, 2 + i, wy, 4 + i, wy + 5, i % 2 == 0 ? 0xff3b78b8 : 0xff7ad0ff);
                    paintRect(px, 25 - i, wy, 27 - i, wy + 5, i % 2 == 0 ? 0xff3b78b8 : 0xff7ad0ff);
                }
                paintEllipse(px, 15, 16, 6.5f, 6.5f, 0xff2b578a);
                paintEllipse(px, 14, 10, 5.2f, 4.6f, 0xffeef7ff);
                // 황금 부리 & 번개 볏
                paintRect(px, 6, 10, 10, 12, Y);
                paintRect(px, 12, 4, 17, 6, 0xff70e8ff);
                setPx(px, 11, 9, Y); setPx(px, 15, 9, Y);
            }
            case 5 -> {
                // STAGE 6: 👑 단풍 택배 황제 골렘 (불타는 단풍 갑주 + 황금 심장 코어 + 거대 건틀릿!)
                paintRect(px, 9, 4 + bob, 20, 10 + bob, 0xffbf3a26);
                paintRect(px, 10, 2 + bob, 19, 4 + bob, Y); // 황제 투구 뿔
                paintRect(px, 9, 6 + bob, 19, 8 + bob, K);
                setPx(px, 11, 7 + bob, Y); setPx(px, 12, 7 + bob, W); setPx(px, 17, 7 + bob, Y);
                // 초대형 갑옷 몸통 + 불타는 단풍 코어
                paintRect(px, 6, 11 + bob, 23, 21 + bob, 0xffa63420);
                paintRect(px, 8, 12 + bob, 21, 14 + bob, 0xffe86b35);
                paintEllipse(px, 15, 16 + bob, 3.0f, 2.5f, Y);
                setPx(px, 15, 16 + bob, W);
                // 거대 팔
                paintRect(px, 2, 12 + bob * 2, 5, 22, 0xff7a2216);
                paintRect(px, 24, 13 - bob, 27, 22, 0xff7a2216);
                paintRect(px, 8, 22, 12, 26, 0xff5e1a10);
                paintRect(px, 17, 22, 21, 26, 0xff5e1a10);
            }
            case 6 -> {
                // STAGE 7: 👑 심해 구독 크라켄 (거대 남보라 심해 문어 + 황금 왕관 + 7개 거대 촉수!)
                paintEllipse(px, 15, 11 + bob, 9.8f, 7.6f, 0xff2b336b);
                paintEllipse(px, 13, 8 + bob, 5.5f, 3.5f, 0xff4e5ca8);
                // 황금 왕관
                paintRect(px, 10, 2 + bob, 19, 4 + bob, Y);
                setPx(px, 10, 1 + bob, Y); setPx(px, 15, 1 + bob, W); setPx(px, 19, 1 + bob, Y);
                // 빛나는 쌍황금 눈
                paintRect(px, 8, 10 + bob, 12, 13 + bob, K); paintRect(px, 9, 11 + bob, 11, 12 + bob, Y);
                paintRect(px, 17, 10 + bob, 21, 13 + bob, K); paintRect(px, 18, 11 + bob, 20, 12 + bob, Y);
                // 거대 촉수 7개
                for (int i = 0; i < 7; i++) {
                    int tx = 3 + i * 4;
                    int sway = ((i + f) % 2 == 0) ? 1 : -1;
                    paintRect(px, tx, 17, tx + 2, 24, i % 2 == 0 ? 0xff2b336b : 0xff455094);
                    paintRect(px, tx + sway, 24, tx + sway + 1, 26, 0xff78e8ff);
                }
            }
            case 7 -> {
                // STAGE 8: 👑 설산 빙하 예티 제왕 (초대형 순백 빙하 괴수 + 얼음 수정 왕관 + 빙결 주먹!)
                paintEllipse(px, 15, 15 + bob, 10.2f, 9.0f, 0xffdceef8);
                paintEllipse(px, 15, 19 + bob, 9.5f, 5.2f, 0xff9ec2db);
                paintEllipse(px, 15, 9 + bob, 6.8f, 5.2f, 0xffffffff);
                // 얼음 수정 왕관 & 뿔
                paintRect(px, 9, 2 + bob, 11, 6 + bob, 0xff62d8ff);
                paintRect(px, 14, 1 + bob, 16, 5 + bob, 0xffa8f0ff);
                paintRect(px, 19, 2 + bob, 21, 6 + bob, 0xff62d8ff);
                // 푸른 얼음 눈 & 포효 입
                paintRect(px, 10, 9 + bob, 13, 11 + bob, K); setPx(px, 11, 10 + bob, 0xff5ce6ff);
                paintRect(px, 17, 9 + bob, 20, 11 + bob, K); setPx(px, 18, 10 + bob, 0xff5ce6ff);
                paintRect(px, 12, 13 + bob, 18, 15 + bob, K); setPx(px, 13, 13 + bob, W); setPx(px, 17, 13 + bob, W);
                // 거대 빙결 주먹
                paintEllipse(px, 5, 19 + bob, 3.5f, 3.8f, 0xff70d8ff);
                paintEllipse(px, 25, 19 - bob, 3.5f, 3.8f, 0xff70d8ff);
                paintRect(px, 9, 23, 13, 26, 0xff759cb8);
                paintRect(px, 17, 23, 21, 26, 0xff759cb8);
            }
            case 8 -> {
                // STAGE 9: 👑 천공 번개 할부 드래곤 (공중 ✈️: 황금·청뢰 거대 날개 + 뿔 + 번개 숨결!)
                int flap = f == 0 ? -3 : 2;
                for (int i = 0; i < 9; i++) {
                    int wy = 9 + (flap * i) / 8;
                    paintRect(px, 1 + i, wy, 3 + i, wy + 6, i % 2 == 0 ? 0xffe8a82e : 0xffffe270);
                    paintRect(px, 26 - i, wy, 28 - i, wy + 6, i % 2 == 0 ? 0xffe8a82e : 0xffffe270);
                }
                paintEllipse(px, 15, 17, 7.2f, 7.2f, 0xff3b7ed6);
                paintEllipse(px, 15, 19, 4.5f, 4.8f, 0xffffe270);
                paintEllipse(px, 14, 9, 5.6f, 4.6f, 0xff58a0f5);
                paintRect(px, 10, 2, 12, 6, Y); paintRect(px, 18, 2, 20, 6, Y);
                setPx(px, 11, 9, W); setPx(px, 12, 9, Y); setPx(px, 17, 9, W);
            }
            default -> {
                // STAGE 10: 👑 오로라 공허 마왕 (공중 ✈️: 최종 보스! 오로라 날개 + 성운 후광 + 4개의 별빛 눈!)
                int flap = f == 0 ? -3 : 3;
                // 오로라 후광
                paintEllipse(px, 15, 6, 8.5f, 2.2f, 0xff64f5d8);
                paintEllipse(px, 15, 6, 5.5f, 1.2f, 0xff18122b);
                // 4중 오로라·보라 마왕 날개
                for (int i = 0; i < 9; i++) {
                    int wy = 10 + (flap * i) / 8;
                    int wc = (i % 3 == 0) ? 0xff64f5d8 : ((i % 3 == 1) ? 0xff9b66f5 : 0xff2b1c54);
                    paintRect(px, 1 + i, wy, 3 + i, wy + 6, wc);
                    paintRect(px, 26 - i, wy, 28 - i, wy + 6, wc);
                }
                paintEllipse(px, 15, 16, 7.5f, 7.8f, 0xff241645);
                paintEllipse(px, 15, 11, 5.8f, 4.8f, 0xff3c2473);
                // 4개의 빛나는 신화 눈 + 코어
                setPx(px, 11, 10, 0xff64f5d8); setPx(px, 18, 10, 0xff64f5d8);
                setPx(px, 12, 12, Y); setPx(px, 17, 12, Y);
                paintEllipse(px, 15, 18, 2.6f, 2.6f, 0xff64f5d8);
                setPx(px, 15, 18, W);
            }
        }
        Bitmap bmp = finalizeOutlinedPixelGrid(px, w, h, K);
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 16×16 레트로 16비트 픽셀 RPG 하단 메뉴 아이콘 5종 (홈 성채 · 양피지 두루마리 · 마법 수정구 · 황금 검 · 황동 톱니). */
    static Bitmap navPixelIcon(LedgerUi.Icon icon, boolean active) {
        String key = "nav_px_" + icon.name() + "_" + (active ? "1" : "0");
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] g = switch (icon) {
            case HOME -> new String[]{
                    ".......KK.......",
                    "......KRRK......",
                    ".....KRRRRK.....",
                    "....KRRWWRRK....",
                    "...KRRRRRRRRK...",
                    "..KRRRRRRRRRRK..",
                    ".KKKKKKKKKKKKKK.",
                    "..KWWCCCCCCWWK..",
                    "..KWKYYKKNNKWK..",
                    "..KWKYYKKNNKWK..",
                    "..KWWKKKKNNKWK..",
                    "..KWWWWKKNNKWK..",
                    "..KCCCCKKNNKCK..",
                    "..KKKKKKKKKKKK..",
                    "................",
                    "................"
            };
            case TRANSACTIONS -> new String[]{
                    "....KKKKKKKK....",
                    "...KYYYYYYYYK...",
                    "..KYWWWWWWWWYK..",
                    "..KKWWWWWWWWKK..",
                    "...KWWKKKKWWK...",
                    "...KWWWWWWWWK...",
                    "...KWWKKKKWWK...",
                    "...KWWWWWWWWK...",
                    "...KWWKKRRWWK...",
                    "...KWWWWWRWWK...",
                    "..KKCCCCCCCCKK..",
                    "..KYYYYYYYYYYK..",
                    "...KKKKKKKKKK...",
                    "................",
                    "................",
                    "................"
            };
            case ANALYSIS -> new String[]{
                    ".....KKKKKK.....",
                    "...KKBBBBBBKK...",
                    "..KBBWWBBBBBBK..",
                    "..KBWAAABBBBBK..",
                    ".KBBAAABBBBBBBK.",
                    ".KBBBBBBBBBBBBK.",
                    ".KBBBBYYBBBBBBK.",
                    "..KBBYYYYBBBBK..",
                    "..KBBBBBBBBBBK..",
                    "...KKBBBBBBKK...",
                    "....KKKKKKKK....",
                    "...KYYYYYYYYK...",
                    "..KNNNNNNNNNNK..",
                    "..KKKKKKKKKKKK..",
                    "................",
                    "................"
            };
            case ADVENTURE -> new String[]{
                    "...........KKKK.",
                    "..........KWWWK.",
                    ".........KWWAAK.",
                    "........KWWAAK..",
                    ".......KWWAAK...",
                    "......KWWAAK....",
                    ".....KWWAAK.....",
                    "..KKKWWAAK......",
                    "..KYYKAAK.......",
                    "...KKYYKK.......",
                    "...KNNYYYK......",
                    "..KNNK.KK.......",
                    ".KYYK...........",
                    ".KKKK...........",
                    "................",
                    "................"
            };
            case SHOP -> new String[]{
                    "................",
                    "..KKKKKKKKKKKK..",
                    ".KRRWWWRRWWWRRK.",
                    "KRRRWWWRRWWWRRRK",
                    "KRRWWWRRWWWRRRRK",
                    ".KKKKKKKKKKKKKK.",
                    "..KYYYYYYYYYYK..",
                    "..KYKYYYYYYKYK..",
                    "..KYKYYWWYYKYK..",
                    "..KYKYWYYWYKYK..",
                    "..KYKYWYYWYKYK..",
                    "..KYKYYWWYYKYK..",
                    "..KYYYYYYYYYYK..",
                    "..KKKKKKKKKKKK..",
                    "................",
                    "................"
            };
            case SETTINGS -> new String[]{
                    "......KKKK......",
                    "......KYYK......",
                    "..KK.KKYYKK.KK..",
                    ".KYYKYYYYYYKYYK.",
                    "..KYYYYKKYYYYK..",
                    "..KYYYK..KYYYK..",
                    "KKYYYYK..KYYYYKK",
                    "KYYYYYK..KYYYYYK",
                    "KKYYYYK..KYYYYKK",
                    "..KYYYK..KYYYK..",
                    "..KYYYYKKYYYYK..",
                    ".KYYKYYYYYYKYYK.",
                    "..KK.KKYYKK.KK..",
                    "......KYYK......",
                    "......KKKK......",
                    "................"
            };
        };
        Bitmap bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 16; y++) {
            String row = g[y];
            for (int x = 0; x < 16; x++) {
                int c = colorFor(row.charAt(x));
                if (c != 0) {
                    if (!active && row.charAt(x) != 'K') {
                        // 비선택 탭은 따뜻한 앤틱 브론즈 톤으로 차분히 정돈
                        int r = ((c >> 16) & 0xff) * 3 / 4 + 35;
                        int gr = ((c >> 8) & 0xff) * 3 / 4 + 28;
                        int bl = (c & 0xff) * 3 / 4 + 22;
                        c = 0xff000000 | (Math.min(255, r) << 16) | (Math.min(255, gr) << 8) | Math.min(255, bl);
                    }
                    bmp.setPixel(x, y, c);
                }
            }
        }
        CACHE.put(key, bmp);
        return bmp;
    }

    /** 14×14 RPG inventory items. Icon inference never changes the stored ledger category. */
    static Bitmap categoryPixelIcon(String category, String merchant) {
        String cat = category == null || category.isBlank() ? "기타" : category.trim();
        cat = switch (cat) {
            case "음식", "음식점", "식사", "외식", "배달", "식비/외식" -> "식비";
            case "약국", "병원", "건강", "의료/건강", "의료·건강" -> "의료";
            case "커피", "카페/간식", "간식" -> "카페";
            case "마트", "편의점", "생활용품", "생필품" -> "생활";
            case "대중교통", "주유", "자동차", "교통/차량" -> "교통";
            case "문화/여가", "여가", "문화생활", "취미" -> "문화";
            case "정기결제", "통신", "통신비", "OTT" -> "구독";
            case "학원", "학습", "도서", "교육비" -> "교육";
            case "월세", "관리비", "공과금", "주거비" -> "주거";
            default -> cat;
        };
        if ("기타".equals(cat)) cat = CategoryClassifier.classify(merchant, "");
        String key = "cat_px_" + cat;
        Bitmap cached = CACHE.get(key);
        if (cached != null) return cached;
        String[] g = switch (cat) {
            case "식비" -> new String[]{
                    "...KKKK.......",
                    "..KLLLOKK.....",
                    ".KLLLOOOOK....",
                    ".KLOOOOOOOK...",
                    ".KOOOOSSOOK...",
                    ".KOOOSSSOOK...",
                    "..KOOSSSOK....",
                    "...KKOOKK.....",
                    ".....KKCWK....",
                    ".......KCWK...",
                    "........KWWKK.",
                    ".......KWWWWK.",
                    "........KKKK..",
                    ".............."
            };
            case "카페" -> new String[]{
                    "....W...W.....",
                    "...W...W......",
                    "..KKKKKKKKK...",
                    "..KWWWWWWWK...",
                    "..KUUUUUUUKKK.",
                    "..KUNNNNNNK.K.",
                    "..KUNNNNNNK.K.",
                    "..KNNNNNNNKKK.",
                    "..KNNNNNNNK...",
                    "...KKKKKKK....",
                    ".KKKKKKKKKKK..",
                    "..KKKKKKKKK...",
                    "..............",
                    ".............."
            };
            case "쇼핑" -> new String[]{
                    "...KK...KK....",
                    "..KRRKKKRRK...",
                    "..KKKKKKKKK...",
                    ".KYYYYRYYYYK..",
                    ".KYYYYRYYYYK..",
                    ".KKKKKKKKKKK..",
                    "..KWWWRWWWK...",
                    "..KWWWRWWWK...",
                    "..KWWWRWWWK...",
                    "..KCCCRCCCK...",
                    "..KKKKKKKKK...",
                    "..............",
                    "..............",
                    ".............."
            };
            case "교통" -> new String[]{
                    "..............",
                    "..KKKKKKKKKK..",
                    ".KBBBBBBBBBBK.",
                    ".KBWWBWWBWWBK.",
                    ".KBBBBBBBBBBK.",
                    ".KBBBBBBBBBBK.",
                    ".KYYBBBBBBYYK.",
                    ".KKKKKKKKKKKK.",
                    "..K.KK..KK.K..",
                    "..KK......KK..",
                    "..............",
                    "..............",
                    "..............",
                    ".............."
            };
            case "의료" -> new String[]{
                    ".....KKKK.....",
                    ".....KWWK.....",
                    "....KKKKKK....",
                    ".....KCCK.....",
                    "...KKRRRRKK...",
                    "..KRRWWWRRRK..",
                    "..KRRWRRRRRK..",
                    "..KRRRRRRRRK..",
                    "..KRRRRRRRRK..",
                    "...KRRRRRRK...",
                    "....KKKKKK....",
                    "..............",
                    "..............",
                    ".............."
            };
            case "생활" -> new String[]{
                    "..............",
                    "..KKKKKKKKKK..",
                    ".KUUUUUUUUUUK.",
                    ".KULLLLLLLUUK.",
                    ".KUKKKKKKKKUK.",
                    ".KKKKYYKKKKKK.",
                    ".KNNKYYKNNNNK.",
                    ".KNNKKKKNNNNK.",
                    ".KUNNNNNNNNUK.",
                    ".KUNNNNNNNNUK.",
                    ".KUUUUUUUUUUK.",
                    "..KKKKKKKKKK..",
                    "..............",
                    ".............."
            };
            case "구독" -> new String[]{
                    "..KKKKKKKK....",
                    ".KUWWWWWWWKK..",
                    ".KUKKKKKKCWK..",
                    "..KCWWWWWCWK..",
                    "..KCWBBBWCWK..",
                    "..KCWBWBWCWK..",
                    "..KCWBBBWCWK..",
                    "..KCWWWWWCWK..",
                    "..KCNNNNWCWK..",
                    "..KCWWWWWCWK..",
                    ".KKKKKKKKCWK..",
                    ".KUCCCCCCUK...",
                    "..KKKKKKKK....",
                    ".............."
            };
            case "교육" -> new String[]{
                    "..KKKKKKKKKK..",
                    ".KNBBBBBBBBK..",
                    ".KNBAAAAABBK..",
                    ".KNBAWAWABBK..",
                    ".KNBAWWWABBK..",
                    ".KNBAWAWABBK..",
                    ".KNBAAAAABBK..",
                    ".KNBBBBBBBBK..",
                    ".KNBBBBBBBBK..",
                    ".KKKKKKKKKKK..",
                    ".KCWWWWWWWWK..",
                    "..KKKKKKKKKK..",
                    "..............",
                    ".............."
            };
            case "주거" -> new String[]{
                    "......KK......",
                    ".....KRRK.....",
                    "....KRRRRK....",
                    "...KRRRRRRK...",
                    "..KRRRRRRRRK..",
                    ".KKKKKKKKKKKK.",
                    "..KCWWWWWWCK..",
                    "..KCBBWWNNCK..",
                    "..KCBBWWNNCK..",
                    "..KCWWWWNYCK..",
                    "..KCWWWWNNCK..",
                    "..KKKKKKKKKK..",
                    "..............",
                    ".............."
            };
            case "문화" -> new String[]{
                    "......KK......",
                    ".....KYYK.....",
                    ".....KYYK.....",
                    ".KKKKYYYYKKKK.",
                    ".KYYYYWWYYYYK.",
                    "..KYYYYYYYYK..",
                    "...KYYYYYYK...",
                    "..KYYYYYYYYK..",
                    "..KYYKKKKYYK..",
                    ".KYYK....KYYK.",
                    ".KKK......KKK.",
                    "..............",
                    "..............",
                    ".............."
            };
            default -> new String[]{
                    "....KKKKKK....",
                    "...KYYYYYYK...",
                    "..KYYWWYYYYK..",
                    ".KYYWYYYYYYYK.",
                    ".KYYYYKKYYYYK.",
                    ".KYYYYKKYYYYK.",
                    ".KYYYYYYLLYYK.",
                    "..KYYYYYYYYK..",
                    "...KYYYYYYK...",
                    "....KKKKKK....",
                    "..............",
                    "..............",
                    "..............",
                    ".............."
            };
        };
        Bitmap bmp = cachedGrid(key, g);
        CACHE.put(key, bmp);
        return bmp;
    }

    /** Distinct RPG relic sprites; category food/medical icons stay ledger-specific. */
    static Bitmap relicPixelIcon(String id) {
        String[] grid = switch (id) {
            case "acorn_core" -> new String[]{
                    "......KK......", "......KNK.....", "....KKKKKK....", "...KGGMMGGK...",
                    "..KGGGGGGGGK..", "..KKKKKKKKKK..", "...KULLLLUK...", "...KULWWLUK...",
                    "...KULLLLUK...", "...KUNNNNUK...", "....KNNNNK....", ".....KNNK.....",
                    "......KK......", ".............."};
            case "storm_coil" -> new String[]{
                    ".......KKKK...", "......KYYYK...", ".....KYYYK....", "....KYYYK.....",
                    "...KYYYK......", "..KYYYYKKKKK..", "..KKKYYYYYYK..", ".....KYYYYK...",
                    "....KYYYK.....", "...KYYYK......", "..KYYK........", ".KYK..........",
                    ".KK...........", ".............."};
            case "echo_bell" -> new String[]{
                    ".....KKKK.....", ".....KYYK.....", "....KKKKKK....", "...KYYYYYYK...",
                    "...KYWYYYYK...", "..KYYWYYYYYK..", "..KYYWYYYYYK..", "..KYYYYYYYYK..",
                    ".KYYYYYYYYYYK.", ".KKKKKKKKKKKK.", ".....KLLK.....", "......KK......",
                    "..............", ".............."};
            case "ember_charm" -> new String[]{
                    ".......K......", "......KRK.....", "......KORK....", ".....KOOOK....",
                    "...K.KOOORK...", "..KRKKOOOORK..", "..KROOOYOOORK.", ".KROOOYYYOORK.",
                    ".KROOYYYYYOOK.", ".KROOYYWYYOOK.", "..KOOYYYYOOK..", "...KOOOOOOK...",
                    "....KKKKKK....", ".............."};
            case "life_leaf" -> new String[]{
                    "..........KK..", ".......KKKMGK.", ".....KKMMMMGK.", "....KMMMMMGGK.",
                    "...KMMMWMGGTK.", "..KMMMWMGGTK..", "..KMMWMGGTK...", "..KMWMGGTK....",
                    "...KMGGTK.....", "...KGGK.......", "..KGKK........", ".KGK..........",
                    ".KK...........", ".............."};
            case "claw_sigil" -> new String[]{
                    "..............", "..KK..KK..KK..", ".KYYKKYYKKYYK.", ".KWWK.KWWK.KWW",
                    "..KYYK.KYYK.KY", "..KOOOKKOOOK..", "...KOOOOOOK...", "...KOOYYOOK...",
                    "....KYYYYK....", "....KYYYYK....", ".....KLLK.....", "......KK......",
                    "..............", ".............."};
            case "frost_amulet" -> new String[]{
                    "......KK......", ".....KWWK.....", "....KBAABK....", "..KKKBAABKKK..",
                    ".KBAWAAAAWABK.", ".KBBAAWWAAABK.", "..KKBAAWWBKK..", "...KBAWWABK...",
                    "..KBBAAAAABBK.", ".KBBAWAAWABBK.", "..KKKBBBBKKK..", ".....KBBK.....",
                    "......KK......", ".............."};
            case "star_compass" -> new String[]{
                    "....KKKKKK....", "...KYYYYYYK...", "..KYKBBBBKYK..", ".KYKBBYYBBKYK.",
                    ".KYKBYWWYBKYK.", ".KYKYYWWYYKYK.", ".KYKBYWWYBKYK.", ".KYKBBYYBBKYK.",
                    "..KYKBBBBKYK..", "...KYYYYYYK...", "....KKKKKK....", "......KK......",
                    "..............", ".............."};
            default -> new String[]{
                    "....KKKKKK....", "...KYYYYYYK...", "..KYKBBBBKYK..", ".KYKBWWWBBKYK.",
                    ".KYKBWWBBBKYK.", ".KYKBWBBBBKYK.", ".KYKBBBBBBKYK.", ".KYKBBBBBBKYK.",
                    "..KYKBBBBKYK..", "...KYYYYYYK...", "....KKYYKK....", ".....KYYK.....",
                    "....KYYYYK....", "....KKKKKK...."};
        };
        return cachedGrid("relic_px_" + id, grid);
    }

    private static void setPx(int[][] px, int x, int y, int col) {
        if (y >= 0 && y < px.length && x >= 0 && x < px[0].length) px[y][x] = col;
    }

    private static void paintRect(int[][] px, int x0, int y0, int x1, int y1, int col) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) setPx(px, x, y, col);
        }
    }

    private static void paintEllipse(int[][] px, float cx, float cy, float rx, float ry, int col) {
        int h = px.length, w = px[0].length;
        for (int y = Math.max(0, (int) (cy - ry - 1)); y <= Math.min(h - 1, (int) (cy + ry + 1)); y++) {
            for (int x = Math.max(0, (int) (cx - rx - 1)); x <= Math.min(w - 1, (int) (cx + rx + 1)); x++) {
                float dx = (x - cx) / Math.max(0.5f, rx);
                float dy = (y - cy) / Math.max(0.5f, ry);
                if (dx * dx + dy * dy <= 1.0f) px[y][x] = col;
            }
        }
    }

    private static Bitmap finalizeOutlinedPixelGrid(int[][] src, int w, int h, int outlineCol) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (src[y][x] != 0) {
                    bmp.setPixel(x, y, src[y][x]);
                } else {
                    boolean adj = (x > 0 && src[y][x - 1] != 0)
                            || (x + 1 < w && src[y][x + 1] != 0)
                            || (y > 0 && src[y - 1][x] != 0)
                            || (y + 1 < h && src[y + 1][x] != 0);
                    if (adj) bmp.setPixel(x, y, outlineCol);
                }
            }
        }
        return bmp;
    }

    /** ② 돌발 10초 레이드 보스: 거대 충동소비 드래곤 (20x16, 1px 외곽선). */
    static Bitmap raidBossDragon(int frame) {
        int f = frame & 1;
        return cachedGrid("raid_dragon_" + f, f == 0 ? new String[]{
                "..K....K......KKK...",
                ".KYK..KYK....KRRRK..",
                ".KRRKKRRK...KRRRRRK.",
                "KRRRRRRRRK.KRRRRRRRK",
                "KRYKRRKYRRKRRRRRRRRK",
                "KRRRRRRRRRRRRRRRRRK.",
                ".KRRRRRYYYYYRRRRRK..",
                "..KKKKRYYYYYRRRRK...",
                "....KRRYYYYYRRRK....",
                "...KRRRRYYYYRRRRK...",
                "..KRRRRRYYYYRRRRRK..",
                "..KRRRRRRRRRRRRRRK..",
                "...KRRK..KRRK..KK...",
                "...KRRK..KRRK.......",
                "..KKKK...KKKK.......",
                "...................."
        } : new String[]{
                ".K....K.......KKKK..",
                "KYK..KYK.....KRRRRK.",
                "KRRKKRRK....KRRRRRRK",
                "KRRRRRRRRK.KRRRRRRRK",
                "KRYKRRKYRRKRRRRRRRRK",
                "KRRRRRRRRRRRRRRRRRK.",
                ".KRRRRRYYYYYRRRRRK..",
                "..KKKKRYYYYYRRRRK...",
                "....KRRYYYYYRRRK....",
                "...KRRRRYYYYRRRRK...",
                "..KRRRRRYYYYRRRRRK..",
                "..KRRRRRRRRRRRRRRK..",
                "....KRRK..KRRK..KK..",
                "...KRRK....KRRK.....",
                "..KKKK.....KKKK.....",
                "...................."
        });
    }

    private static void fillRect(Bitmap bmp, int x0, int y0, int x1, int y1, int color) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) px(bmp, x, y, color);
        }
    }

    private static void px(Bitmap bmp, int x, int y, int color) {
        if (x >= 0 && x < bmp.getWidth() && y >= 0 && y < bmp.getHeight()) bmp.setPixel(x, y, color);
    }

    private static int colorFor(char ch) {
        return switch (ch) {
            case 'K' -> K;
            case 'E' -> E;
            case 'O' -> O;
            case 'L' -> L;
            case 'S' -> S;
            case 'D' -> D;
            case 'P' -> P;
            case 'G' -> G;
            case 'M' -> M;
            case 'T' -> T;
            case 'Y' -> Y;
            case 'B' -> B;
            case 'A' -> A;
            case 'R' -> R;
            case 'W' -> W;
            case 'C' -> C;
            case 'N' -> N;
            case 'U' -> U;
            default -> 0;
        };
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
