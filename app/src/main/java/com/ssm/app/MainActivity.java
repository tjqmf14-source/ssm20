package com.ssm.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.Switch;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ssm.app.LedgerUi.*;

public final class MainActivity extends Activity {
    static final String ACTION_WIDGET_OPEN = "com.ssm.app.WIDGET_OPEN";
    static final String ACTION_WIDGET_QUICK_ADD = "com.ssm.app.WIDGET_QUICK_ADD";
    static final String EXTRA_QUICK_ADD = "com.ssm.app.QUICK_ADD";
    static final String EXTRA_OPEN_PAGE = "com.ssm.app.OPEN_PAGE";
    private static final int REQ_CALENDAR = 1001;
    private static final int REQ_NOTIFICATIONS = 1002;
    private static final int PAGE_SIZE = 40;
    private static final String[] CATEGORIES = {
            "식비", "카페", "쇼핑", "교통", "생활", "구독", "의료", "문화", "기타"};
    private static final String[] METHODS = {
            "삼성페이", "네이버페이", "네이버쇼핑", "페이코", "토스페이", "카카오페이",
            "페이백", "페이북", "카드", "계좌이체", "현금", "기타"};
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREA);
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("M월 d일 · EEEE", Locale.KOREA);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy. M. d. HH:mm", Locale.KOREA);
    private static final DateTimeFormatter ROW_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.KOREA);

    private enum Page {
        HOME("홈", Icon.HOME), TRANSACTIONS("거래", Icon.TRANSACTIONS),
        ANALYSIS("분석", Icon.ANALYSIS), ADVENTURE("모험", Icon.ADVENTURE),
        SHOP("상점", Icon.SHOP), SETTINGS("설정", Icon.SETTINGS);

        final String label;
        final Icon icon;

        Page(String label, Icon icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    private enum ShopTab {
        ALL("전체"), GEAR("패션 소품"), SKINS("의상"), GACHA("가챠"), FORGE("무기·유물"), SUPPLIES("마을·소모품");

        final String label;

        ShopTab(String label) {
            this.label = label;
        }
    }

    private enum AdventureTab {
        CAMP("쉼터"), PLAY("도전"), MINIGAME("미니게임"), WARDROBE("옷장"), DEX("도감");

        final String label;

        AdventureTab(String label) {
            this.label = label;
        }
    }

    private enum WardrobeFilter {
        OWNED("보유 장비"), HAT("모자"), SCARF("목도리"), PACK("배낭"), SKIN("의상"), CAMP("쉼터 소품");

        final String label;

        WardrobeFilter(String label) {
            this.label = label;
        }
    }

    private enum Filter {
        ALL("전체", null), EXPENSE("지출", Transaction.TYPE_EXPENSE), INCOME("입금", Transaction.TYPE_INCOME);

        final String label;
        final String type;

        Filter(String label, String type) {
            this.label = label;
            this.type = type;
        }
    }

    private final NumberFormat won = NumberFormat.getIntegerInstance(Locale.KOREA);
    private final int[] scrollPositions = new int[Page.values().length];
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refresh(); }
    };
    private LedgerUi ui;
    private SwipePagerLayout pager;
    private PhysicsScrollView scroll;
    private LinearLayout content;
    private LinearLayout navDock;
    private LinearLayout navigation;
    private LinearLayout results;
    private boolean pendingQuickAdd;
    private boolean pendingStartMegaFever;
    private final java.util.List<SpringAnimator> pageSprings = new java.util.ArrayList<>();
    private Page page = Page.HOME;
    private ShopTab shopTab = ShopTab.SKINS;
    private Filter filter = Filter.ALL;
    private YearMonth month = YearMonth.now();
    private String query = "";
    private int visibleRows = PAGE_SIZE;
    private int analysisWeek = -1;
    private int transactionWeek = -1;
    private String transactionCategory;
    private boolean consumptionOnly;
    private boolean ledgerVisible;
    private boolean welcomeVisible;
    private FrameLayout ledgerShell;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private long welcomeRemaining = 3_000L;
    private long welcomeStarted;
    private final Runnable enterLedger = () -> showLedger(ledgerShell);
    private boolean showingReview;
    private LedgerTools fileTools;
    private PrivateDialogs privateDialogs;
    private LedgerSnapshot snapshot;
    private int renderGeneration;
    private int searchGeneration;
    private boolean sessionUnlocked;
    private boolean authenticating;
    private android.os.CancellationSignal unlockSignal;
    private final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();
    private OnBackInvokedCallback backToHome;
    private MountainSceneView persistentScene;
    private LinearLayout homeHud;
    private int topBarInsetPx;
    private int shellLeftInsetPx;
    private int shellRightInsetPx;
    private int shellBottomInsetPx;
    private int dexFilterMode = 0; // 0: 전체(#001~#200), 1: 발견만, 2: 반짝이
    private AdventureTab adventureTab = AdventureTab.CAMP;
    private WardrobeFilter wardrobeFilter = WardrobeFilter.OWNED;
    private boolean calendarViewMode;
    private int selectedCalendarDay = -1;
    private boolean checkedInThisSession;
    private boolean evolutionDialogShowing;
    private boolean activityResumed;
    private String promptedMomentId = "";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        GameData.load(this);
        EditorNativeAssets.exportAsync(this);
        if (saved != null) {
            page = Page.valueOf(saved.getString("page", Page.HOME.name()));
            String savedAdvTab = saved.getString("adventureTab", AdventureTab.CAMP.name());
            if ("ITEMS".equals(savedAdvTab)) savedAdvTab = AdventureTab.WARDROBE.name();
            try { adventureTab = AdventureTab.valueOf(savedAdvTab); }
            catch (IllegalArgumentException ignored) { adventureTab = AdventureTab.CAMP; }
            try { wardrobeFilter = WardrobeFilter.valueOf(saved.getString("wardrobeFilter", WardrobeFilter.OWNED.name())); }
            catch (IllegalArgumentException ignored) { wardrobeFilter = WardrobeFilter.OWNED; }
            filter = Filter.valueOf(saved.getString("filter", Filter.ALL.name()));
            month = YearMonth.parse(saved.getString("month", YearMonth.now().toString()));
            query = saved.getString("query", "");
            visibleRows = saved.getInt("visibleRows", PAGE_SIZE);
            analysisWeek = saved.getInt("analysisWeek", -1);
            transactionWeek = saved.getInt("transactionWeek", -1);
            transactionCategory = saved.getString("transactionCategory");
            consumptionOnly = saved.getBoolean("consumptionOnly", false);
            int[] positions = saved.getIntArray("scroll");
            if (positions != null) System.arraycopy(positions, 0, scrollPositions, 0, Math.min(positions.length, scrollPositions.length));
        }
        ui = new LedgerUi(this);
        PixelCatSprites.setActiveSkin(DopamineEngine.selectedSkinId(this));
        privateDialogs = new PrivateDialogs(this);
        fileTools = new LedgerTools(this, ui, this::refresh, privateDialogs, this::canShowSensitive);
        FrameLayout shell = new FrameLayout(this);
        ledgerShell = shell;
        shell.setBackgroundColor(PAPER);
        shell.setOnApplyWindowInsetsListener(this::applyInsets);

        pager = new SwipePagerLayout(this);
        scroll = new PhysicsScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        content = ui.column();
        content.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(18));
        content.setFocusableInTouchMode(true);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        pager.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pager.setListener(new SwipePagerLayout.Listener() {
            @Override public boolean isSwipeEnabled() { return ledgerVisible && !showingReview; }
            @Override public boolean canSwipePrevious() { return GameData.navigation().indexOf(page.name()) > 0; }
            @Override public boolean canSwipeNext() { return GameData.navigation().indexOf(page.name()) < GameData.navigation().size() - 1; }
            @Override public void onSwipeProgress(float progress) { applyDockSwipeFeedback(progress); }
            @Override public void onCommitSwipe(int direction, float velocityPxPerSec) {
                Page[] pages = GameData.navigation().stream().map(Page::valueOf).toArray(Page[]::new);
                int targetIndex = GameData.navigation().indexOf(page.name()) + direction;
                if (targetIndex >= 0 && targetIndex < pages.length) {
                    open(pages[targetIndex], direction, velocityPxPerSec, false);
                }
            }
        });
        shell.addView(pager, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        navDock = ui.column();
        navDock.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(8));
        navDock.setBackgroundColor(0x00000000);
        navigation = ui.row();
        navigation.setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(8));
        navigation.setBackground(ui.shape(0xee241711, 18, 0xff5a3a26));
        navigation.setElevation(ui.dp(10));
        navDock.addView(navigation, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        shell.addView(navDock, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        if (Build.VERSION.SDK_INT >= 33) backToHome = () -> open(Page.HOME);
        pendingQuickAdd = getIntent() != null && getIntent().getBooleanExtra(EXTRA_QUICK_ADD, false);
        String requestedPage = getIntent() != null ? getIntent().getStringExtra(EXTRA_OPEN_PAGE) : null;
        if ("ADVENTURE".equals(requestedPage)) page = Page.ADVENTURE;
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        if ((saved != null && saved.getBoolean("ledger_visible", false)) || pendingQuickAdd || requestedPage != null) {
            showLedger(shell);
        } else {
            welcomeVisible = true;
            welcomeRemaining = saved == null ? 3_000L : saved.getLong("welcome_remaining", 3_000L);
            FrameLayout welcome = SsmWelcome.create(this, ui, () -> showLedger(shell));
            setContentView(welcome);
            setLightSystemBars(false);
            welcome.requestApplyInsets();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent == null) return;
        if (getPackageName().equals("com.ssm.app.momentsqa") && intent.getBooleanExtra("editor_reload", false)) {
            GameData.load(this);
            if (!ledgerVisible) showLedger(ledgerShell); else renderPage();
            return;
        }
        String requestedPage = intent.getStringExtra(EXTRA_OPEN_PAGE);
        if ("ADVENTURE".equals(requestedPage)) {
            if (ledgerVisible) open(Page.ADVENTURE);
            else {
                page = Page.ADVENTURE;
                showLedger(ledgerShell);
            }
            return;
        }
        if (intent.getBooleanExtra(EXTRA_QUICK_ADD, false)) {
            pendingQuickAdd = true;
            if (ledgerVisible && canShowSensitive()) {
                pendingQuickAdd = false;
                showTransactionForm(null);
            } else {
                showLedger(ledgerShell);
            }
        }
    }

    private void showLedger(FrameLayout shell) {
        if (!sessionUnlocked && getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false)) {
            timer.removeCallbacks(enterLedger);
            showLockScreen(shell);
            return;
        }
        if (ledgerVisible) return;
        timer.removeCallbacks(enterLedger);
        welcomeVisible = false;
        ledgerVisible = true;
        setContentView(shell);
        setLightSystemBars(true);
        shell.requestApplyInsets();
        renderPage();
        updateBackCallback();
        fileTools.onUnlocked();
        if (pendingQuickAdd) {
            pendingQuickAdd = false;
            shell.post(() -> {
                if (!isDestroyed() && canShowSensitive()) showTransactionForm(null);
            });
        }
    }

    private AlertDialog.Builder dialogBuilder() { return privateDialogs.builder(); }

    private boolean canShowSensitive() {
        return !getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false) || sessionUnlocked;
    }

    @SuppressWarnings("deprecation")
    private void setLightSystemBars(boolean light) {
        setSystemBarAppearance(light, light);
    }

    @SuppressWarnings("deprecation")
    private void setSystemBarAppearance(boolean lightStatus, boolean lightNav) {
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
            getWindow().setNavigationBarColor(lightNav ? PAPER : android.graphics.Color.TRANSPARENT);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            int value = (lightStatus ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0)
                    | (lightNav ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0);
            if (controller != null) controller.setSystemBarsAppearance(value, mask);
        } else {
            int flags = (lightStatus ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0)
                    | (lightNav ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    @SuppressWarnings("deprecation")
    private WindowInsets applyInsets(View view, WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
            topBarInsetPx = bars.top;
            shellLeftInsetPx = bars.left;
            shellRightInsetPx = bars.right;
            shellBottomInsetPx = Math.max(bars.bottom, keyboard.bottom);
            applyShellInsets();
            navDock.setVisibility(insets.isVisible(WindowInsets.Type.ime()) ? View.GONE : View.VISIBLE);
            return WindowInsets.CONSUMED;
        }
        topBarInsetPx = insets.getSystemWindowInsetTop();
        shellLeftInsetPx = insets.getSystemWindowInsetLeft();
        shellRightInsetPx = insets.getSystemWindowInsetRight();
        shellBottomInsetPx = insets.getSystemWindowInsetBottom();
        applyShellInsets();
        return insets.consumeSystemWindowInsets();
    }

    private void applyShellInsets() {
        if (ledgerShell != null) {
            ledgerShell.setPadding(
                    shellLeftInsetPx,
                    page == Page.HOME ? 0 : topBarInsetPx,
                    shellRightInsetPx,
                    0);
        }
        if (navDock != null) {
            navDock.setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(10) + shellBottomInsetPx);
        }
        if (content != null && page != Page.HOME) {
            content.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(98) + shellBottomInsetPx);
        }
        if (homeHud != null && page == Page.HOME) {
            homeHud.setPadding(ui.dp(16), topBarInsetPx + ui.dp(12), ui.dp(16), ui.dp(10));
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("ledger_visible", ledgerVisible);
        out.putLong("welcome_remaining", ledgerVisible ? 0 : Math.max(0,
                welcomeRemaining - (welcomeStarted == 0 ? 0 : SystemClock.elapsedRealtime() - welcomeStarted)));
        scrollPositions[page.ordinal()] = scroll.getScrollY();
        out.putString("page", page.name());
        out.putString("adventureTab", adventureTab.name());
        out.putString("wardrobeFilter", wardrobeFilter.name());
        out.putString("filter", filter.name());
        out.putString("month", month.toString());
        out.putString("query", query);
        out.putInt("visibleRows", visibleRows);
        out.putInt("analysisWeek", analysisWeek);
        out.putInt("transactionWeek", transactionWeek);
        out.putString("transactionCategory", transactionCategory);
        out.putBoolean("consumptionOnly", consumptionOnly);
        out.putIntArray("scroll", scrollPositions);
        super.onSaveInstanceState(out);
    }

    @Override @SuppressLint("UnspecifiedRegisterReceiverFlag") protected void onStart() {
        super.onStart();
        IntentFilter intentFilter = new IntentFilter(PaymentNotificationListener.ACTION_TRANSACTION_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, intentFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, intentFilter);
    }

    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            try (AdventureMomentsStore store = new AdventureMomentsStore(this)) {
                store.markAway(System.currentTimeMillis());
            }
        }
        unregisterReceiver(receiver);
        if (!isChangingConfigurations()) {
            sessionUnlocked = false;
            if (ledgerVisible && getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false)) {
                ledgerShell.setVisibility(View.INVISIBLE);
                privateDialogs.dismissAll();
            }
        }
    }

    private final Runnable marketPulse=new Runnable(){public void run(){if(!activityResumed)return;if(page==Page.ADVENTURE)refresh();timer.postDelayed(this,DopamineEngine.millisUntilNextMarketRefresh(java.time.LocalTime.now()));}};
    @Override protected void onResume() {
        super.onResume();
        timer.removeCallbacks(marketPulse);timer.postDelayed(marketPulse,DopamineEngine.millisUntilNextMarketRefresh(java.time.LocalTime.now()));
        activityResumed = true;
        AnimalCatalog.Species storyPartner = WorldAdventureEngine.selectedPartner(this);
        SsmGameEngine.PlayerProfile storyProfile = SsmGameEngine.loadProfile(this);
        SsmGameEngine.WorldDef storyWorld = SsmGameEngine.worldById(storyProfile.selectedWorld());
        try (AdventureMomentsStore store = new AdventureMomentsStore(this)) {
            store.onReturn(System.currentTimeMillis(), IdleTycoonEngine.maxStorageHours(this) * 60,
                    storyPartner == null ? "알뜰 거지" : storyPartner.name(), storyWorld.name());
        }
        if (!ledgerVisible && welcomeVisible) {
            welcomeStarted = SystemClock.elapsedRealtime();
            timer.postDelayed(enterLedger, welcomeRemaining);
        }
        if (ledgerVisible && !sessionUnlocked
                && getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false)) {
            showLockScreen(ledgerShell);
        }
        if (ledgerVisible && !getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false)) {
            ledgerShell.setVisibility(View.VISIBLE);
            applySecureWindow(false);
            fileTools.onUnlocked();
        }
        SyncCoordinator.schedule(this);
        if (persistentScene != null && page == Page.HOME && ledgerVisible) {
            persistentScene.resumeScene();
        }
        refresh();
    }

    @Override protected void onPause() {
        activityResumed = false;
        timer.removeCallbacks(marketPulse);
        if (!ledgerVisible && welcomeVisible && welcomeStarted != 0) {
            welcomeRemaining = Math.max(0, welcomeRemaining - (SystemClock.elapsedRealtime() - welcomeStarted));
            welcomeStarted = 0;
        }
        timer.removeCallbacks(enterLedger);
        if (persistentScene != null) persistentScene.pauseScene();
        super.onPause();
    }

    @Override protected void onDestroy() {
        timer.removeCallbacks(enterLedger);
        cancelPageSprings();
        if (pager != null) pager.cancelMotion();
        if (unlockSignal != null) unlockSignal.cancel();
        if (persistentScene != null) {
            persistentScene.pauseScene();
            persistentScene = null;
        }
        privateDialogs.dismissAll();
        fileTools.close();
        io.shutdown();
        super.onDestroy();
    }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (fileTools != null) fileTools.onActivityResult(request, result, data);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_CALENDAR) {
            SyncCoordinator.schedule(this);
            refresh();
        } else if (requestCode == REQ_NOTIFICATIONS) {
            if (BudgetAlertHelper.hasNotificationPermission(this)) {
                BudgetAlertHelper.scheduleDailyDigest(this, BudgetAlertHelper.isDailyDigestEnabled(this));
                Toast.makeText(this, "절약 알림 권한이 허용됐어요!", Toast.LENGTH_SHORT).show();
            }
            refresh();
        }
    }

    // Android 13 and later use the registered predictive-back callback.
    @Override @SuppressLint("GestureBackNavigation") @SuppressWarnings("deprecation") public void onBackPressed() {
        if (page == Page.HOME) super.onBackPressed();
        else open(Page.HOME);
    }

    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backToHome);
            if (page != Page.HOME) {
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, backToHome);
            }
        }
    }

    private void open(Page next) {
        int direction = Integer.compare(next.ordinal(), page.ordinal());
        open(next, direction, 0f, true);
    }

    private void open(Page next, int direction, float velocityPxPerSec, boolean hapticTick) {
        if (page == next) {
            scroll.smoothScrollTo(0, 0);
            return;
        }
        if (hapticTick) SsmHaptics.tick(navigation);
        scrollPositions[page.ordinal()] = scroll.getScrollY();
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(content.getWindowToken(), 0);
        scroll.resetOverscroll();
        page = next;
        showingReview = false;
        renderPage();
        if (pager != null && direction != 0) pager.animatePageEntrance(direction, velocityPxPerSec);
        updateBackCallback();
    }

    private void applyDockSwipeFeedback(float progress) {
        if (navigation == null || navigation.getChildCount() != Page.values().length) return;
        View active = navigation.getChildAt(page.ordinal());
        if (active == null) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            active.setTranslationX(0f);
            return;
        }
        float step = active.getWidth() * 0.24f;
        active.setTranslationX(-progress * step);
    }

    private void cancelPageSprings() {
        for (SpringAnimator animator : pageSprings) animator.cancel();
        pageSprings.clear();
    }

    private void refresh() {
        snapshot = null;
        if (!ledgerVisible) return;
        if (page == Page.TRANSACTIONS && results != null && !showingReview) {
            renderResults();
        } else {
            scrollPositions[page.ordinal()] = scroll.getScrollY();
            renderPage();
        }
    }

    private void renderPage() {
        cancelPageSprings();
        homeHud = null;
        if (persistentScene != null && page != Page.HOME) {
            persistentScene.pauseScene();
        }
        content.removeAllViews();
        results = null;
        applyShellInsets();
        if (page == Page.HOME) {
            content.setPadding(0, 0, 0, 0);
        } else {
            setLightSystemBars(true);
            content.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(98) + shellBottomInsetPx);
            content.addView(header());
        }
        int generation = ++renderGeneration;
        if ((page == Page.HOME || page == Page.ANALYSIS || page == Page.ADVENTURE || page == Page.SHOP)
                && (snapshot == null || !snapshot.month.equals(month))) {
            renderNavigation();
            TextView loading = ui.text("소비 기록을 불러오고 있어요", 14, MUTED, false);
            loading.setGravity(Gravity.CENTER);
            ui.add(content, loading, 48);
            YearMonth selectedMonth = month;
            io.execute(() -> {
                try {
                    RecurringExpenses.applyDueForCurrentMonth(this, LocalDate.now());
                    WorldAdventureEngine.CheckInResult checkIn = !checkedInThisSession
                            ? WorldAdventureEngine.performDailyCheckIn(this, LocalDate.now())
                            : null;
                    checkedInThisSession = true;
                    LedgerSnapshot loaded = LedgerSnapshot.load(this, selectedMonth);
                    runOnUiThread(() -> {
                        if (checkIn != null && checkIn.checkedInNow() && !isDestroyed()) {
                            String msg = checkIn.weeklyBonus()
                                    ? String.format(Locale.KOREA, "7일 연속 출석 달성! +%d XP · +%d 코인 보너스!",
                                    checkIn.xpAwarded(), checkIn.coinsAwarded())
                                    : String.format(Locale.KOREA, "출석 완료! 연속 %d일 · +%d XP · +%d 코인",
                                    checkIn.streakDays(), checkIn.xpAwarded(), checkIn.coinsAwarded());
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                        }
                        if (!isDestroyed() && generation == renderGeneration && selectedMonth.equals(month)) {
                            snapshot = loaded;
                            renderPage();
                        }
                    });
                } catch (Exception error) {
                    runOnUiThread(() -> {
                        if (!isDestroyed() && generation == renderGeneration) {
                            ui.add(content, ui.button("기록 다시 불러오기", false, v -> renderPage()), 15);
                        }
                    });
                }
            });
            return;
        }
        if(snapshot!=null&&snapshot.month.equals(YearMonth.now())){
            long budget=LedgerPreferences.readBudget(this,snapshot.month.toString());
            FrugalLife.update(this,snapshot,TerrainEngine.build(snapshot.month,snapshot.days,budget,readFixedBudget(),LocalDate.now()).metrics(),LocalDate.now());
        }
        switch (page) {
            case HOME -> renderHome();
            case TRANSACTIONS -> { if (showingReview) renderReview(); else renderTransactions(); }
            case ANALYSIS -> renderAnalysis();
            case ADVENTURE -> renderAdventure();
            case SHOP -> renderShop();
            case SETTINGS -> renderSettings();
        }
        renderNavigation();
        int savedPosition = scrollPositions[page.ordinal()];
        scroll.post(() -> scroll.scrollTo(0, savedPosition));
        content.post(this::maybeShowOfflineStory);
        content.postDelayed(() -> { if (generation == renderGeneration && !isDestroyed()) EditorLayout.applyAndExport(this, page.name(), ledgerShell); }, 700);
    }

    private void maybeShowOfflineStory() {
        if (!activityResumed || !ledgerVisible || !canShowSensitive() || isDestroyed() || isFinishing()
                || evolutionDialogShowing || pendingQuickAdd || privateDialogs.hasOpenDialogs()) return;
        try (AdventureMomentsStore store = new AdventureMomentsStore(this)) {
            OfflineStoryEngine.Story story = store.pending();
            if (story == null || promptedMomentId.equals(story.id())) return;
            promptedMomentId = story.id();
            AdventureMomentsDialogs.showReplay(this, ui, privateDialogs, story, false, false, this::refresh);
        }
    }

    private void refreshRelicCircuit() {
        if (persistentScene != null) persistentScene.refreshCombatState();
    }

    private LinearLayout header() {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(60));
        LinearLayout title = ui.row();
        if (page == Page.HOME) {
            ImageView mark = new ImageView(this);
            mark.setImageResource(R.drawable.ic_ssm_app);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            title.addView(mark, new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)));
            TextView brand = ui.heading("거지 키우기", 25);
            LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(-2, -2);
            brandParams.setMarginStart(ui.dp(10));
            title.addView(brand, brandParams);
        } else {
            String badgeEmoji = switch (page) {
                case TRANSACTIONS -> showingReview ? "📬" : "📒";
                case ANALYSIS -> "⛰️";
                case ADVENTURE -> switch (adventureTab) {
                    case CAMP -> "🏕️";
                    case PLAY -> "⚔️";
                    case MINIGAME -> "🎮";
                    case WARDROBE -> "🎒";
                    case DEX -> "📖";
                };
                case SHOP -> "🛒";
                case SETTINGS -> "⚙️";
                default -> "🐾";
            };
            TextView emblem = ui.text(badgeEmoji, 18, INK, false);
            emblem.setGravity(Gravity.CENTER);
            emblem.setBackground(ui.bevelShape(LIME_SOFT, 14, LIME_LINE, 0xffe4cfa9));
            emblem.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            title.addView(emblem, new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)));

            String label = switch (page) {
                case TRANSACTIONS -> showingReview ? "확인함" : "거래 내역";
                case ANALYSIS -> "산행 리포트";
                case ADVENTURE -> "모험 · " + adventureTab.label;
                case SHOP -> "거지 키우기 상점";
                case SETTINGS -> "가계부 설정";
                default -> page.label;
            };
            TextView heading = ui.heading(label, 24);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-2, -2);
            hlp.setMarginStart(ui.dp(10));
            title.addView(heading, hlp);
        }
        ui.weight(row, title, 0);
        if (page != Page.HOME && page != Page.TRANSACTIONS && snapshot != null && snapshot.profile != null) {
            LinearLayout hudPill = ui.row();
            hudPill.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(7));
            hudPill.setBackground(ui.bevelRipple(LIME_SOFT, 99, LIME_LINE, 0xffe4cfa9));
            hudPill.setOnClickListener(v -> {
                if (page != Page.SHOP) {
                    open(Page.SHOP);
                }
            });
            hudPill.addView(ui.pixelLabel("Lv." + snapshot.profile.level(), 11, BRAND));
            hudPill.addView(ui.pixelLabel(" · ● " + snapshot.profile.coinBalance(), 11, 0xffb36c1e));
            row.addView(hudPill);
        }
        if (page == Page.HOME) {
            if (snapshot != null && snapshot.profile != null) {
                TextView lv = ui.pixelLabel("Lv." + snapshot.profile.level(), 11, SURFACE);
                lv.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
                lv.setBackground(ui.shape(BRAND, 99, 0));
                row.addView(lv);

                TextView coins = ui.pixelLabel("● " + snapshot.profile.coinBalance(), 11, BRAND_DARK);
                coins.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
                coins.setBackground(ui.shape(GOLD, 99, 0));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
                clp.setMarginStart(ui.dp(6));
                row.addView(coins, clp);
            }
            Button visibility = ui.button(isAmountHidden() ? "금액 보기" : "금액 숨김", false, v -> {
                getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                        .putBoolean("hide_amounts", !isAmountHidden()).apply();
                SsmWidgetHelper.updateAll(this);
                renderPage();
            });
            visibility.setTextSize(11);
            visibility.setMinHeight(ui.dp(38));
            visibility.setMinimumHeight(ui.dp(38));
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
            vlp.setMarginStart(ui.dp(6));
            row.addView(visibility, vlp);
        }
        if (page == Page.TRANSACTIONS && !showingReview) {
            int reviews = snapshot != null ? snapshot.reviewCount : 0;
            if (reviews > 0) {
                Button revBtn = ui.button("확인함 · " + reviews, false, v -> showReview());
                revBtn.setTextSize(12);
                revBtn.setMinHeight(ui.dp(40));
                revBtn.setMinimumHeight(ui.dp(40));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
                rlp.setMarginEnd(ui.dp(6));
                row.addView(revBtn, rlp);
            }
            row.addView(ui.button("+ 거래 추가", true, v -> showTransactionForm(null)));
        }
        return row;
    }

    private void renderNavigation() {
        navigation.removeAllViews();
        int idx = 0;
        for (String pageName : GameData.navigation()) {
            Page entry = Page.valueOf(pageName);
            boolean selected = page == entry;
            LinearLayout item = ui.column();
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(ui.dp(66));
            item.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4));
            // 아이콘 뒷 네모 박스 완전 제거! (선택 시 밝은 골드 아이콘 + 큰 14sp 글씨 + 골드 밑줄만 표시)
            item.setBackground(null);
            item.setAlpha(selected ? 1.0f : 0.65f);
            item.setSelected(selected);
            item.setFocusable(true);
            item.setContentDescription(entry.label);
            item.setOnClickListener(v -> open(entry));
            SsmHaptics.attachSpringPress(item, 0.90f);

            item.addView(ui.icon(entry.icon, selected ? GOLD : 0xffccb8a8),
                    new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)));
            TextView label = ui.text(entry.label, 11f, selected ? GOLD : HERO_MUTED, true);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = ui.dp(2);
            item.addView(label, lp);

            View indicator = new View(this);
            indicator.setBackground(ui.shape(selected ? GOLD : 0x00000000, 99, 0));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(3.5f));
            ilp.topMargin = ui.dp(2);
            item.addView(indicator, ilp);

            ui.weight(navigation, item, idx == 0 ? 0 : 2);
            idx++;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private LinearLayout monthPicker() {
        LinearLayout picker = ui.row();
        picker.setBackground(ui.shape(SURFACE, 16, LINE));
        Button previous = ui.button("‹", false, v -> selectMonth(month.minusMonths(1), -1));
        Button next = ui.button("›", false, v -> selectMonth(month.plusMonths(1), 1));
        previous.setTextSize(22);
        next.setTextSize(22);
        previous.setContentDescription("이전 달");
        next.setContentDescription("다음 달");
        previous.setBackground(ui.ripple(SURFACE, 16, 0));
        next.setBackground(ui.ripple(SURFACE, 16, 0));
        picker.addView(previous, new LinearLayout.LayoutParams(ui.dp(52), -2));
        TextView label = ui.text(month.format(MONTH_FORMAT), 15, INK, true);
        label.setGravity(Gravity.CENTER);
        ui.weight(picker, label, 0);
        picker.addView(next, new LinearLayout.LayoutParams(ui.dp(52), -2));

        // Direct horizontal gesture on month bar switches months with iOS spring snap.
        int slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        SpringAnimator labelSpring = new SpringAnimator(SpringPhysics.SNAPPY_SNAP, label::setTranslationX);
        pageSprings.add(labelSpring);
        final float[] startX = new float[1];
        final boolean[] dragging = new boolean[1];
        final android.view.VelocityTracker[] tracker = new android.view.VelocityTracker[1];
        label.setOnTouchListener((v, event) -> {
            if (tracker[0] == null) tracker[0] = android.view.VelocityTracker.obtain();
            tracker[0].addMovement(event);
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN -> {
                    startX[0] = event.getRawX();
                    dragging[0] = false;
                    labelSpring.interrupt();
                    return true;
                }
                case android.view.MotionEvent.ACTION_MOVE -> {
                    float dx = event.getRawX() - startX[0];
                    if (!dragging[0] && Math.abs(dx) > slop) {
                        dragging[0] = true;
                        if (picker.getParent() != null) picker.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging[0]) {
                        labelSpring.setImmediate(SpringPhysics.rubberBand(dx, ui.dp(72)));
                        return true;
                    }
                    return false;
                }
                case android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    float vx = 0f;
                    if (tracker[0] != null) {
                        tracker[0].computeCurrentVelocity(1000, 4000f);
                        vx = tracker[0].getXVelocity();
                        tracker[0].recycle();
                        tracker[0] = null;
                    }
                    if (dragging[0]) {
                        dragging[0] = false;
                        float dx = event.getRawX() - startX[0];
                        boolean goPrev = event.getActionMasked() == android.view.MotionEvent.ACTION_UP
                                && (dx > ui.dp(38) || vx > 650f);
                        boolean goNext = event.getActionMasked() == android.view.MotionEvent.ACTION_UP
                                && (dx < -ui.dp(38) || vx < -650f);
                        if (goPrev) selectMonth(month.minusMonths(1), -1);
                        else if (goNext) selectMonth(month.plusMonths(1), 1);
                        else labelSpring.animateTo(0f, vx * 0.25f);
                        return true;
                    }
                    return false;
                }
                default -> { return false; }
            }
        });
        return picker;
    }

    private void selectMonth(YearMonth value, int direction) {
        SsmHaptics.tick(pager);
        month = value;
        visibleRows = PAGE_SIZE;
        analysisWeek = -1;
        transactionWeek = -1;
        Arrays.fill(scrollPositions, 0);
        renderPage();
        if (pager != null && direction != 0) pager.animatePageEntrance(direction, 0f);
    }

    private void renderHome() {
        long expense = snapshot.expense;
        List<Transaction> recent = snapshot.recent;
        long budget = LedgerPreferences.readBudget(this, month.toString());
        long fixedBudget = readFixedBudget();
        TerrainEngine.TerrainProfile terrain = TerrainEngine.build(month, snapshot.days, budget, fixedBudget, LocalDate.now());
        FrugalLife.Mood lifeMood=FrugalLife.update(this,snapshot,terrain.metrics(),LocalDate.now());
        SsmGameEngine.PlayerProfile profile = snapshot.profile != null ? snapshot.profile : SsmGameEngine.loadProfile(this);
        SsmGameEngine.WorldDef world = SsmGameEngine.worldById(profile.selectedWorld());

        // 1. True Edge-to-Edge Fullscreen 2.5D Pixel Game World Stage (extends seamlessly behind bottom dock!)
        FrameLayout stage = new FrameLayout(this);
        stage.setContentDescription("거지 키우기 · "+lifeMood.title());
        TextView lifeStatus=ui.text(lifeMood.title(),10f,BRAND_DARK,true);
        lifeStatus.setPadding(ui.dp(8),ui.dp(4),ui.dp(8),ui.dp(4));
        lifeStatus.setBackgroundColor(0xddeee7cf);
        FrameLayout.LayoutParams lifeLp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);lifeLp.bottomMargin=ui.dp(108);
        stage.post(()->{if(lifeStatus.getParent()==null)stage.addView(lifeStatus,lifeLp);});
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int stageHeight = Math.max(ui.dp(680), screenH);

        if (persistentScene == null) persistentScene = new MountainSceneView(this);
        if (persistentScene.getParent() instanceof ViewGroup oldParent) {
            oldParent.removeView(persistentScene);
        }
        MountainSceneView scene = persistentScene;
        boolean gyro = getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("gyro_enabled", true);
        boolean minimal = getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("game_minimal", false);
        stage.addView(scene, new FrameLayout.LayoutParams(-1, -1));

        boolean darkSky = MountainSceneView.isDarkSkyNow(world);
        setSystemBarAppearance(!darkSky, true);
        int skyPrimaryText = darkSky ? PAPER : INK;
        int skySubText = darkSky ? HERO_MUTED : 0xff3b5246;

        // Airy floating HUD directly over open sky
        LinearLayout hud = ui.column();
        hud.setPadding(ui.dp(16), topBarInsetPx + ui.dp(12), ui.dp(16), ui.dp(10));
        homeHud = hud;

        // Top floating game HUD pill bar: Level/Coins/World + inline Month + Hide + Quick-Add '+'
        LinearLayout topBar = ui.row();

        LinearLayout worldPill = ui.row();
        worldPill.setPadding(ui.dp(11), ui.dp(6), ui.dp(11), ui.dp(8));
        worldPill.setBackground(ui.bevelRipple(0xedf7f1e1, 99, 0xffd7c4a0, 0xffc6ae84));
        worldPill.setOnClickListener(v -> open(Page.ADVENTURE));
        TextView lvText = ui.pixelLabel("Lv." + profile.level(), 11, BRAND);
        worldPill.addView(lvText);
        TextView coinText = ui.pixelLabel(" · ● " + profile.coinBalance(), 11, 0xffb36c1e);
        worldPill.addView(coinText);
        SsmHaptics.attachSpringPress(worldPill, 0.95f);
        topBar.addView(worldPill);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // Compact inline month switcher pill (‹ 12월 ›)
        LinearLayout monthPill = ui.row();
        monthPill.setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(4));
        monthPill.setBackground(ui.bevelShape(0xedf7f1e1, 99, 0xffd7c4a0, 0xffc6ae84));
        TextView prevM = ui.text("‹", 17, INK, true);
        prevM.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        prevM.setContentDescription("이전 달");
        prevM.setOnClickListener(v -> selectMonth(month.minusMonths(1), -1));
        TextView curM = ui.text(month.getMonthValue() + "월", 12, INK, true);
        TextView nextM = ui.text("›", 17, INK, true);
        nextM.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        nextM.setContentDescription("다음 달");
        nextM.setOnClickListener(v -> selectMonth(month.plusMonths(1), 1));
        monthPill.addView(prevM);
        monthPill.addView(curM);
        monthPill.addView(nextM);
        topBar.addView(monthPill);

        TextView hideBtn = ui.text(isAmountHidden() ? "보기" : "숨김", 11, INK, true);
        hideBtn.setPadding(ui.dp(10), ui.dp(7), ui.dp(10), ui.dp(9));
        hideBtn.setBackground(ui.bevelRipple(0xedf7f1e1, 99, 0xffd7c4a0, 0xffc6ae84));
        hideBtn.setOnClickListener(v -> {
            getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                    .putBoolean("hide_amounts", !isAmountHidden()).apply();
            SsmWidgetHelper.updateAll(this);
            renderPage();
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-2, -2);
        hlp.setMarginStart(ui.dp(6));
        topBar.addView(hideBtn, hlp);

        TextView quickAdd = ui.text("+", 20, BRAND_DARK, true);
        quickAdd.setGravity(Gravity.CENTER);
        quickAdd.setContentDescription("거래 추가");
        quickAdd.setBackground(ui.bevelRipple(LIME, 99, 0xffd2891e, 0xffb36c1e));
        quickAdd.setOnClickListener(v -> showTransactionForm(null));
        SsmHaptics.attachSpringPress(quickAdd, 0.92f);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36));
        qlp.setMarginStart(ui.dp(6));
        topBar.addView(quickAdd, qlp);
        hud.addView(topBar);

        // 방치형 RPG 스타일 인라인 스테이지 이동 바 (◀ STAGE X · <월드> ▶) + 방치 수익률 표시!
        int curWorldIdx = AnimalCatalog.worldIndexOf(world.id());
        LinearLayout stageNavRow = ui.row();
        stageNavRow.setGravity(Gravity.CENTER);
        LinearLayout stageNavPill = ui.row();
        stageNavPill.setPadding(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(5));
        stageNavPill.setBackground(ui.bevelShape(0xe83b261b, 99, 0xff7a563d, 0xff1e120b));

        TextView prevStage = ui.text("◀", 12, curWorldIdx > 0 ? GOLD : 0xff7d6859, true);
        prevStage.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4));
        prevStage.setContentDescription("이전 스테이지");
        prevStage.setOnClickListener(v -> {
            if (curWorldIdx <= 0) return;
            SsmGameEngine.WorldDef prevW = SsmGameEngine.WORLDS.get(curWorldIdx - 1);
            SsmHaptics.confirm(v);
            runOperation(() -> SsmGameEngine.selectWorld(this, prevW.id()),
                    String.format(Locale.KOREA, "STAGE %d · %s(으)로 이동!", curWorldIdx, prevW.name()));
        });
        stageNavPill.addView(prevStage);

        View stageGem = new View(this);
        stageGem.setBackground(ui.shape(world.grassColor(), 99, GOLD));
        stageNavPill.addView(stageGem, new LinearLayout.LayoutParams(ui.dp(10), ui.dp(10)));

        TextView stageLabel = ui.pixelLabel(String.format(Locale.KOREA, " STAGE %d · %s ▾ ", curWorldIdx + 1, world.name()),
                11, SURFACE);
        stageLabel.setPadding(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(3));
        stageLabel.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            showWorldMapDialog(profile);
        });
        stageNavPill.addView(stageLabel);

        boolean hasNextStage = curWorldIdx + 1 < SsmGameEngine.WORLDS.size();
        boolean nextStageUnlocked = hasNextStage
                && IdleDefenseEngine.isStageUnlocked(this, curWorldIdx + 1, profile.level());
        TextView nextStage = ui.text("▶", 12, nextStageUnlocked ? GOLD : 0xff7d6859, true);
        nextStage.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4));
        nextStage.setContentDescription("다음 스테이지");
        nextStage.setOnClickListener(v -> {
            if (!hasNextStage) return;
            SsmGameEngine.WorldDef nextW = SsmGameEngine.WORLDS.get(curWorldIdx + 1);
            if (!IdleDefenseEngine.isStageUnlocked(this, curWorldIdx + 1, profile.level())) {
                IdleDefenseEngine.StageBossDef curBoss = IdleDefenseEngine.stageBossFor(curWorldIdx);
                Toast.makeText(this, String.format(Locale.KOREA,
                        "STAGE %d 보스 [%s] 격파 또는 Lv.%d 달성 시 해금돼요!",
                        curWorldIdx + 1, curBoss.name(), nextW.requiredLevel()), Toast.LENGTH_LONG).show();
                return;
            }
            SsmHaptics.confirm(v);
            runOperation(() -> SsmGameEngine.selectWorld(this, nextW.id()),
                    String.format(Locale.KOREA, "STAGE %d · %s(으)로 출발!", curWorldIdx + 2, nextW.name()));
        });
        stageNavPill.addView(nextStage);
        stageNavRow.addView(stageNavPill);
        ui.add(hud, stageNavRow, 8);

        // Open-Sky Hero Spend Typography (clean, airy, zero boxed borders!)
        LinearLayout centerReadout = ui.column();
        centerReadout.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView monthSpendLabel = ui.text("이번 달 순소비", 13, skySubText, true);
        monthSpendLabel.setGravity(Gravity.CENTER);
        centerReadout.addView(monthSpendLabel);

        TextView bigAmount = ui.text(money(expense), 42, skyPrimaryText, true);
        bigAmount.setLetterSpacing(-0.045f);
        bigAmount.setGravity(Gravity.CENTER);
        ui.add(centerReadout, bigAmount, 2);

        int foundAnimalsHome = 0;
        java.util.Set<String> discHome = AdventureDex.discoveredIds(this);
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) {
            if (discHome.contains(sp.dexId())) foundAnimalsHome++;
        }
        String monthlyTitle = WorldAdventureEngine.computeMonthlyTitle(
                snapshot.categories, expense, budget, snapshot.count, foundAnimalsHome);
        String subLine = budget > 0
                ? String.format(Locale.KOREA, "%s · 오늘 %s · 남은 %s",
                        monthlyTitle,
                        money(terrain.metrics().todayExpense()),
                        money(Math.max(0L, terrain.metrics().remainingBudget())))
                : String.format(Locale.KOREA, "%s · 오늘 %s · %s",
                        monthlyTitle,
                        money(terrain.metrics().todayExpense()), world.name());
        TextView subPill = ui.text(subLine, 11.5f, BRAND_DARK, true);
        subPill.setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5));
        subPill.setBackground(ui.shape(0xeef7edd7, 6, LedgerUi.PIXEL_OUTLINE));
        LinearLayout.LayoutParams splp = new LinearLayout.LayoutParams(-2, -2);
        splp.topMargin = ui.dp(6);
        centerReadout.addView(subPill, splp);

        // Floating cute 씀냥이 speech bubble + optional Return-to-Today pill
        LinearLayout speechRow = ui.row();
        speechRow.setGravity(Gravity.CENTER);
        TextView quote = ui.text(String.format(Locale.KOREA, "“%s”", terrain.metrics().statusMessage()), 11.5f, BRAND_DARK, true);
        quote.setPadding(ui.dp(11), ui.dp(4), ui.dp(11), ui.dp(4));
        quote.setBackground(ui.shape(0xf2fff8e8, 6, LedgerUi.PIXEL_OUTLINE));
        speechRow.addView(quote);

        TextView returnToday = ui.text("오늘로", 11, SURFACE, true);
        returnToday.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5));
        returnToday.setBackground(ui.ripple(BRAND, 99, 0));
        returnToday.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
        rlp.setMarginStart(ui.dp(6));
        speechRow.addView(returnToday, rlp);

        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(-2, -2);
        srlp.topMargin = ui.dp(8);
        centerReadout.addView(speechRow, srlp);
        ui.add(hud, centerReadout, 18);

        String topCategory = (snapshot.categories != null && !snapshot.categories.isEmpty())
                ? snapshot.categories.get(0).name() : "";
        scene.bind(terrain, world, profile, recent, topCategory, isAmountHidden(), gyro, minimal, new MountainSceneView.Listener() {
            @Override public void onExploreDay(int dayIndex) {
                returnToday.setVisibility(dayIndex >= 0 ? View.VISIBLE : View.GONE);
            }

            @Override public void onCatPetted() {
                quote.setText("“골골골… 쓰다듬어 줘서 고맙다냥!”");
            }

            @Override public void onCatSpeech(String message) {
                if (isDestroyed() || message == null || message.isBlank()) return;
                quote.setText(String.format(Locale.KOREA, "“%s”", message));
            }

            @Override public void onInspectTransaction(Transaction tx) {
                if (isDestroyed() || tx == null || !canShowSensitive()) return;
                showTransactionForm(tx);
            }

            @Override public void onRewardUpdated() {
                if (isDestroyed()) return;
                SsmGameEngine.PlayerProfile fresh = SsmGameEngine.loadProfile(MainActivity.this);
                lvText.setText(String.format(Locale.KOREA, "Lv.%d", fresh.level()));
                coinText.setText(String.format(Locale.KOREA, " · ● %d", fresh.coinBalance()));
            }

            @Override public void onBattleReward(int xpGained, int coinsGained, boolean waveCleared, boolean leveledUp) {
                if (isDestroyed()) return;
                SsmGameEngine.PlayerProfile fresh = SsmGameEngine.loadProfile(MainActivity.this);
                lvText.setText(String.format(Locale.KOREA, "Lv.%d", fresh.level()));
                coinText.setText(String.format(Locale.KOREA, " · ● %d", fresh.coinBalance()));
                if (leveledUp) {
                    int pendingTier = IdleDefenseEngine.pendingEvolutionTier(MainActivity.this, fresh.level());
                    if (pendingTier > 0 && !evolutionDialogShowing) {
                        scene.post(() -> showEvolutionCeremonyDialog(pendingTier));
                    }
                }
            }

            @Override public void onStageBossCleared(int clearedWorldIdx, SsmGameEngine.WorldDef nextWorld) {
                if (isDestroyed()) return;
                SsmWidgetHelper.updateAll(MainActivity.this);
                if (nextWorld != null) {
                    Toast.makeText(MainActivity.this, String.format(Locale.KOREA,
                            "👑 STAGE %d 보스 격파!! STAGE %d · %s(으)로 자동 진입!",
                            clearedWorldIdx + 1, clearedWorldIdx + 2, nextWorld.name()), Toast.LENGTH_LONG).show();
                    scene.post(MainActivity.this::refresh);
                } else {
                    Toast.makeText(MainActivity.this,
                            "🏆 최종 STAGE 10 보스 격파!! 진정한 절약의 마왕 정복자!", Toast.LENGTH_LONG).show();
                }
            }
        });
        scene.resumeScene();
        if (pendingStartMegaFever) {
            pendingStartMegaFever = false;
            scene.post(scene::startMegaRocketFever);
        }
        returnToday.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            scene.returnToToday();
            String msg = String.format(Locale.KOREA, "“%s”", terrain.metrics().statusMessage());
            quote.setText(msg);
        });

        // Floating claimable reward chest pill directly inside HUD when a mission is ready
        List<SsmGameEngine.MissionStatus> missions = SsmGameEngine.evaluateMissions(this, snapshot, terrain, LocalDate.now());
        SsmGameEngine.MissionStatus readyMission = null;
        for (SsmGameEngine.MissionStatus m : missions) {
            if (m.completed() && !m.claimed()) {
                readyMission = m;
                break;
            }
        }
        if (readyMission != null) {
            final SsmGameEngine.MissionStatus claimTarget = readyMission;
            TextView chestPill = ui.pixelLabel("🎁 " + claimTarget.title() + " · 상자 열기 ›", 11, BRAND_DARK);
            chestPill.setPadding(ui.dp(14), ui.dp(6), ui.dp(14), ui.dp(8));
            chestPill.setBackground(ui.bevelRipple(GOLD, 99, 0xffd2891e, 0xffb36c1e));
            chestPill.setOnClickListener(v -> {
                SsmHaptics.confirm(v);
                RewardChestDialog.show(this, ui, privateDialogs, claimTarget, this::refresh);
            });
            SsmHaptics.attachSpringPress(chestPill, 0.94f);
            LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(-2, -2);
            cpLp.topMargin = ui.dp(8);
            centerReadout.addView(chestPill, cpLp);
        }

        // 방치형 수확 + 방치 마을 + 동행 설정 컴팩트 액션 바 (가로 넘침·겹침 방지!)
        long homeNowMs = System.currentTimeMillis();
        IdleTycoonEngine.HarvestPreview idlePrev = IdleTycoonEngine.pendingHarvest(
                this, homeNowMs, terrain.metrics().todayExpense(), expense, budget);
        LinearLayout idleBarRow = ui.row();
        idleBarRow.setGravity(Gravity.CENTER);
        String harvestLabel = idlePrev.readyToClaim()
                ? String.format(Locale.KOREA, "🧺 수확 +%d● (×%.1f)", idlePrev.coins(), idlePrev.savingMult())
                : String.format(Locale.KOREA, "⚡ 방치 %s", IdleTycoonEngine.formatRate(idlePrev.coinsPerMin()));
        TextView idleHarvestPill = ui.pixelLabel(harvestLabel, 10.5f, BRAND_DARK);
        idleHarvestPill.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(8));
        idleHarvestPill.setBackground(ui.bevelRipple(
                idlePrev.readyToClaim() ? GOLD : 0xf2fff8e8, 7,
                idlePrev.readyToClaim() ? LedgerUi.PIXEL_OUTLINE : 0xff7a563d,
                idlePrev.readyToClaim() ? 0xffb36c1e : 0xffbfa47e));
        idleHarvestPill.setOnClickListener(v -> {
            if (idlePrev.readyToClaim()) {
                SsmHaptics.confirm(v);
                IdleTycoonEngine.HarvestResult hr = IdleTycoonEngine.claimHarvest(
                        this, System.currentTimeMillis(), terrain.metrics().todayExpense(), expense, budget);
                if (hr != null) {
                    AdventureDex.playSfx(this, "treasure");
                    String boom = hr.criticalBoom() ? "🔥 대풍년 1.5배! " : "🧺 방치 수확! ";
                    String extra = (hr.eggProgress() > 0 ? (" · 알 +" + hr.eggProgress() + "%") : "")
                            + (hr.feverCharge() > 0 ? (" · 피버 +" + hr.feverCharge() + "%") : "");
                    Toast.makeText(this, String.format(Locale.KOREA, "%s+%d● · +%d XP%s",
                            boom, hr.coins(), hr.xp(), extra), Toast.LENGTH_LONG).show();
                    SsmWidgetHelper.updateAll(this);
                    refresh();
                }
            } else {
                SsmHaptics.tick(v);
                showIdleVillageDialog(profile, terrain.metrics().todayExpense(), expense, budget);
            }
        });
        SsmHaptics.attachSpringPress(idleHarvestPill, 0.94f);
        idleBarRow.addView(idleHarvestPill);

        TextView idleManageBtn = ui.pixelLabel("⚙️", 11, BRAND_DARK);
        idleManageBtn.setPadding(ui.dp(8), ui.dp(5), ui.dp(8), ui.dp(8));
        idleManageBtn.setBackground(ui.bevelRipple(0xf2fff8e8, 7, 0xff7a563d, 0xffbfa47e));
        idleManageBtn.setContentDescription("방치 마을 관리");
        idleManageBtn.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            showIdleVillageDialog(profile, terrain.metrics().todayExpense(), expense, budget);
        });
        LinearLayout.LayoutParams imLp = new LinearLayout.LayoutParams(-2, -2);
        imLp.setMarginStart(ui.dp(5));
        idleBarRow.addView(idleManageBtn, imLp);

        // 🐾 동행 동물 전투 편성 (Lv.1~99: 1마리 / Lv.100+: 총 2마리) 빠른 버튼
        int maxSlots = IdleDefenseEngine.unlockedSquadSlots(profile.level());
        int squadCount = IdleDefenseEngine.loadSquad(this, 1f, profile.level()).size();
        TextView squadQuickBtn = ui.pixelLabel("🐾 동행 " + squadCount + "/" + maxSlots, 10.5f, SURFACE);
        squadQuickBtn.setPadding(ui.dp(9), ui.dp(5), ui.dp(9), ui.dp(8));
        squadQuickBtn.setBackground(ui.bevelRipple(0xf0261914, 7, GOLD, 0xff120a07));
        squadQuickBtn.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            showCombatSquadDialog(scene);
        });
        LinearLayout.LayoutParams sqLp = new LinearLayout.LayoutParams(-2, -2);
        sqLp.setMarginStart(ui.dp(5));
        idleBarRow.addView(squadQuickBtn, sqLp);

        LinearLayout.LayoutParams ibrLp = new LinearLayout.LayoutParams(-2, -2);
        ibrLp.topMargin = ui.dp(6);
        centerReadout.addView(idleBarRow, ibrLp);

        // ✨ 비밀 분기 진화 가능 배지 (Lv.5 / Lv.15 / Lv.35 도달 시 포켓몬식 실루엣 선택 진화!)
        int pendingEvoTier = IdleDefenseEngine.pendingEvolutionTier(this, profile.level());
        if (pendingEvoTier > 0) {
            TextView evoPill = ui.pixelLabel("✨ 진화 가능!! (실루엣 선택하기 ›)", 11, SURFACE);
            evoPill.setPadding(ui.dp(15), ui.dp(7), ui.dp(15), ui.dp(9));
            evoPill.setBackground(ui.bevelRipple(0xff6b4ce6, 99, 0xffc7a6ff, 0xff3b2285));
            evoPill.setOnClickListener(v -> {
                SsmHaptics.confirm(v);
                showEvolutionCeremonyDialog(pendingEvoTier);
            });
            SsmHaptics.attachSpringPress(evoPill, 0.93f);
            LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(-2, -2);
            epLp.topMargin = ui.dp(8);
            centerReadout.addView(evoPill, epLp);
        }

        stage.addView(hud, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        // 겹침 버그 원천 차단: HUD 실제 높이가 바뀔 때마다 캔버스 웨이브/보스 배지 위치를 HUD 아래로 자동 동기화!
        hud.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> scene.setHudBottomPx(b));
        hud.post(() -> scene.setHudBottomPx(hud.getBottom()));

        // ⚔️ 홈 하단 실시간 4대 스탯 강화 바 (공격력·치명타·공속·부대력 Lv.1~999 · 원탭 즉시 반영!)
        LinearLayout statDock = buildHomeStatUpgradeBar(scene, lvText, coinText);
        FrameLayout.LayoutParams sdLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        sdLp.setMargins(ui.dp(10), 0, ui.dp(10), ui.dp(90) + shellBottomInsetPx);
        stage.addView(statDock, sdLp);

        content.addView(stage, new LinearLayout.LayoutParams(-1, stageHeight));

        // 2. Minimal Lower Area (only shown when budget unset or notification permission needed; clears floating dock!)
        boolean needBudget = budget <= 0L;
        boolean needNotif = !isNotificationAccessEnabled();
        if (needBudget || needNotif) {
            LinearLayout lower = ui.column();
            lower.setPadding(ui.dp(18), ui.dp(12), ui.dp(18), ui.dp(104) + shellBottomInsetPx);

            if (needBudget) {
                LinearLayout budgetCard = ui.row();
                budgetCard.setPadding(ui.dp(16), ui.dp(12), ui.dp(14), ui.dp(14));
                budgetCard.setBackground(ui.bevelShape(SURFACE, 20, LINE, 0xffdfd2c0));
                LinearLayout bCopy = ui.column();
                bCopy.addView(ui.pixelLabel("예산 퀘스트 미설정", 11, BRAND));
                ui.add(bCopy, ui.text("월 예산 10초 만에 정하기", 14, INK, true), 2);
                ui.add(bCopy, ui.text("예산을 정하면 거지 키우기 산행 높이가 딱 맞게 조절돼요", 11, MUTED, false), 2);
                ui.weight(budgetCard, bCopy, 0);
                Button setBudget = ui.button("예산 설정", true, v -> showBudgetDialog());
                setBudget.setTextSize(12);
                setBudget.setMinHeight(ui.dp(38));
                setBudget.setMinimumHeight(ui.dp(38));
                budgetCard.addView(setBudget);
                ui.add(lower, budgetCard, 0);
            }

            if (needNotif) {
                LinearLayout hint = ui.card(16);
                hint.addView(ui.heading("결제 알림으로 자동 기록", 15));
                ui.add(hint, ui.text("알림 접근을 연결하면 결제와 입금이 자동으로 산맥이 돼요.", 12, MUTED, false), 3);
                ui.add(hint, ui.button("알림 접근 설정", false, v -> showNotificationAccessDisclosure()), 10);
                ui.add(lower, hint, needBudget ? 12 : 0);
            }
            content.addView(lower, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private LinearLayout leaderboard(List<TransactionDb.CategoryTotal> categories, long expense) {
        LinearLayout panel = ui.card(20);
        LinearLayout title = ui.row();
        LinearLayout titleGroup = ui.row();
        titleGroup.addView(new SsmGraphics.BentoCharm(this, SsmGraphics.Charm.SPARK_CROWN, false),
                new LinearLayout.LayoutParams(ui.dp(22), ui.dp(22)));
        TextView heading = ui.heading("소비 리더보드", 19);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-2, -2);
        hlp.setMarginStart(ui.dp(6));
        titleGroup.addView(heading, hlp);
        ui.weight(title, titleGroup, 0);
        Button more = ui.button("전체 분석", false, v -> {
            analysisWeek = -1;
            scrollPositions[Page.ANALYSIS.ordinal()] = 0;
            open(Page.ANALYSIS);
        });
        more.setTextSize(12);
        more.setBackground(ui.ripple(MIST, 14, 0));
        more.setMinHeight(ui.dp(38));
        more.setMinimumHeight(ui.dp(38));
        title.addView(more);
        panel.addView(title);
        if (categories.isEmpty()) {
            LinearLayout emptyRow = ui.row();
            emptyRow.addView(new SsmGraphics.SsmBuddy(this, SsmGraphics.Mood.SLEEP),
                    new LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)));
            ui.weight(emptyRow, ui.text("기록한 지출의 분류가 이곳에 보여요", 14, MUTED, false), 10);
            ui.add(panel, emptyRow, 14);
            return panel;
        }
        long positive = categories.stream().mapToLong(c -> Math.max(0L, c.amount())).sum();
        LinearLayout visualization = ui.row();
        FrameLayout ring = new FrameLayout(this);
        LedgerCharts.Ring graphic = new LedgerCharts.Ring(this, categories,
                i -> openCategory(categories.get(i).name(), -1));
        ring.addView(graphic, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout center = ui.column();
        center.setGravity(Gravity.CENTER);
        TextView ringLabel = ui.text("지출 분류", 11, MUTED, false);
        ringLabel.setGravity(Gravity.CENTER);
        TextView ringCount = ui.text(categories.size() + "개", 22, INK, true);
        ringCount.setGravity(Gravity.CENTER);
        center.addView(ringLabel);
        center.addView(ringCount);
        ring.addView(center, new FrameLayout.LayoutParams(-1, -1));
        visualization.addView(ring, new LinearLayout.LayoutParams(ui.dp(122), ui.dp(122)));

        LinearLayout legend = ui.column();
        for (int i = 0; i < Math.min(3, categories.size()); i++) {
            var item = categories.get(i);
            LinearLayout line = ui.row();
            View dot = new View(this);
            dot.setBackground(ui.shape(LedgerCharts.color(i), 99, 0));
            line.addView(dot, new LinearLayout.LayoutParams(ui.dp(8), ui.dp(8)));
            TextView name = ui.text(item.name(), 13, INK, true);
            ui.weight(line, name, 8);
            int percent = positive > 0 ? (int) Math.round(Math.max(0L, item.amount()) * 100d / positive) : 0;
            String share = item.amount() < 0 ? "환불 초과" : percent + "%";
            TextView badge = ui.text(isAmountHidden() ? "••" : share, 11, i == 0 ? BRAND_DARK : MUTED, true);
            badge.setPadding(ui.dp(8), ui.dp(3), ui.dp(8), ui.dp(3));
            badge.setBackground(ui.shape(i == 0 ? LIME : MIST, 99, 0));
            line.addView(badge);
            ui.add(legend, line, i == 0 ? 0 : 10);
        }
        if (categories.size() > 3) {
            ui.add(legend, ui.text("그 외 " + (categories.size() - 3) + "개 분류", 11, MUTED, false), 10);
        }
        ui.weight(visualization, legend, 18);
        ui.add(panel, visualization, 16);
        ui.add(panel, ui.text("환불 차감 후 · 상위 분류 순위", 11, MUTED, false), 10);

        View sep = ui.divider();
        ui.add(panel, sep, 12);

        for (int i = 0; i < Math.min(3, categories.size()); i++) {
            var category = categories.get(i);
            LinearLayout row = ui.row();
            row.setMinimumHeight(ui.dp(58));
            row.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8));
            row.setBackground(ui.ripple(SURFACE, 14, 0));
            row.setOnClickListener(v -> openCategory(category.name(), -1));
            row.setFocusable(true);

            int rankBg = i == 0 ? BRAND_DARK : (i == 1 ? BRAND : SOFT);
            int rankFg = i == 0 ? LIME : (i == 1 ? SURFACE : BRAND_DARK);
            TextView rank = ui.text(String.valueOf(i + 1), 12, rankFg, true);
            rank.setGravity(Gravity.CENTER);
            rank.setBackground(ui.shape(rankBg, 10, 0));
            row.addView(rank, new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)));

            LinearLayout mid = ui.column();
            LinearLayout topLine = ui.row();
            ui.weight(topLine, ui.text(category.name(), 14, INK, true), 0);
            topLine.addView(ui.text(money(category.amount()), 14, INK, true));
            mid.addView(topLine);

            LinearLayout barTrack = ui.row();
            barTrack.setBackground(ui.shape(MIST, 99, 0));
            double ratio = positive > 0 ? Math.max(0.04d, Math.min(1d, category.amount() / (double) positive)) : 0.04d;
            View barFill = new View(this);
            barFill.setBackground(ui.shape(LedgerCharts.color(i), 99, 0));
            barTrack.addView(barFill, new LinearLayout.LayoutParams(0, ui.dp(5), (float) ratio));
            barTrack.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(5), (float) (1d - ratio)));
            ui.add(mid, barTrack, 6);

            ui.weight(row, mid, 12);
            ui.add(panel, row, i == 0 ? 6 : 2);
        }
        return panel;
    }

    private void openCategory(String category, int week) {
        consumptionOnly = true;
        transactionCategory = category;
        transactionWeek = week;
        filter = Filter.EXPENSE;
        query = "";
        visibleRows = PAGE_SIZE;
        scrollPositions[Page.TRANSACTIONS.ordinal()] = 0;
        open(Page.TRANSACTIONS);
    }

    private void showReview() {
        if (page != Page.TRANSACTIONS) open(Page.TRANSACTIONS);
        showingReview = true;
        scrollPositions[Page.TRANSACTIONS.ordinal()] = 0;
        renderPage();
    }

    private void renderBudget(LinearLayout parent, long expense) {
        long budget = LedgerPreferences.readBudget(this, month.toString());
        LinearLayout card = ui.bentoCard(LIME_SOFT, LIME_LINE, 18);
        LinearLayout row = ui.row();
        LinearLayout leftTitle = ui.row();
        leftTitle.addView(new SsmGraphics.BentoCharm(this, SsmGraphics.Charm.PIGGY_JAR, false),
                new LinearLayout.LayoutParams(ui.dp(34), ui.dp(34)));
        TextView title = ui.heading("이번 달 예산", 17);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.setMarginStart(ui.dp(8));
        leftTitle.addView(title, tlp);
        ui.weight(row, leftTitle, 0);
        Button action = ui.button(budget > 0 ? "예산 변경" : "예산 설정", false, v -> showBudgetDialog());
        action.setTextSize(12);
        action.setMinHeight(ui.dp(40));
        action.setMinimumHeight(ui.dp(40));
        action.setBackground(ui.ripple(SURFACE, 14, LIME_LINE));
        row.addView(action);
        card.addView(row);
        if (budget == 0) {
            ui.add(card, ui.text("예산을 정하면 남은 금액과 하루 사용 가능액을 볼 수 있어요.", 13, MUTED, false), 8);
        } else {
            long left = budget - expense;
            LinearLayout values = ui.row();
            ui.weight(values, ui.text(left >= 0 ? "남은 예산" : "초과 금액", 13, MUTED, true), 0);
            values.addView(ui.text(money(Math.abs(left)), 21, left >= 0 ? BRAND_DARK : DANGER, true));
            ui.add(card, values, 10);
            LinearLayout track = ui.row();
            track.setBackground(ui.shape(0xfff4e3cc, 99, 0));
            float used = (float) Math.max(0.02, Math.min(.999, (double) expense / budget));
            View bar = new View(this);
            bar.setBackground(ui.shape(left >= 0 ? BRAND_DARK : DANGER, 99, 0));
            track.addView(bar, new LinearLayout.LayoutParams(0, ui.dp(8), used));
            track.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(8), 1f - used));
            ui.add(card, track, 10);
            int remainingDays = month.equals(YearMonth.now())
                    ? month.lengthOfMonth() - LocalDate.now().getDayOfMonth() + 1 : month.lengthOfMonth();
            ui.add(card, ui.text("하루 사용 가능 " + money(Math.max(0, left) / remainingDays), 12, BRAND_DARK, true), 9);
        }
        ui.add(parent, card, 12);
    }

    private void showBudgetDialog() {
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(22), 0, ui.dp(22), ui.dp(12));
        EditText amount = input("월 예산 (원)", InputType.TYPE_CLASS_NUMBER);
        long previous = LedgerPreferences.readBudget(this, month.toString());
        if (previous > 0) amount.setText(String.valueOf(previous));
        form.addView(amount);
        AlertDialog dialog = dialogBuilder().setTitle(month.format(MONTH_FORMAT) + " 예산")
                .setView(form).setPositiveButton("저장", null)
                .setNeutralButton("예산 해제", (d, w) -> {
                    LedgerPreferences.saveBudget(this, month.toString(), 0L);
                    SsmWidgetHelper.updateAll(this);
                    refresh();
                }).setNegativeButton("취소", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(v -> {
            long value = parseAmount(amount.getText().toString());
            if (value <= 0) { amount.setError("0원보다 큰 예산을 입력해 주세요"); return; }
            LedgerPreferences.saveBudget(this, month.toString(), value);
            SsmWidgetHelper.updateAll(this);
            dialog.dismiss();
            refresh();
        }));
        dialog.show();
    }

    private void renderTransactions() {
        ui.add(content, monthPicker(), 12);

        // ② 거래 탭 상단 [ 리스트 | 달력 ] 게임 스타일 전환 바
        LinearLayout viewSwitch = ui.row();
        viewSwitch.setPadding(ui.dp(5), ui.dp(5), ui.dp(5), ui.dp(7));
        viewSwitch.setBackground(ui.bevelShape(SOFT, 18, LINE, 0xffdfd2c0));
        TextView listTab = ui.text("📋 리스트", 13, !calendarViewMode ? SURFACE : INK, true);
        listTab.setGravity(Gravity.CENTER);
        listTab.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(10));
        listTab.setBackground(!calendarViewMode
                ? ui.bevelRipple(BRAND, 13, 0xffb35116, 0xff9a4310)
                : ui.ripple(SOFT, 13, 0));
        listTab.setOnClickListener(v -> {
            if (!calendarViewMode) return;
            SsmHaptics.tick(v);
            calendarViewMode = false;
            renderPage();
        });
        TextView calTab = ui.text("🗓️ 월간 달력", 13, calendarViewMode ? SURFACE : INK, true);
        calTab.setGravity(Gravity.CENTER);
        calTab.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(10));
        calTab.setBackground(calendarViewMode
                ? ui.bevelRipple(BRAND, 13, 0xffb35116, 0xff9a4310)
                : ui.ripple(SOFT, 13, 0));
        calTab.setOnClickListener(v -> {
            if (calendarViewMode) return;
            SsmHaptics.tick(v);
            calendarViewMode = true;
            LocalDate today = LocalDate.now();
            if (selectedCalendarDay < 1 || selectedCalendarDay > month.lengthOfMonth()) {
                selectedCalendarDay = month.equals(YearMonth.from(today)) ? today.getDayOfMonth() : 1;
            }
            renderPage();
        });
        ui.weight(viewSwitch, listTab, 0);
        ui.weight(viewSwitch, calTab, 4);
        ui.add(content, viewSwitch, 10);

        if (calendarViewMode) {
            renderCalendarTransactions();
            return;
        }

        EditText search = input("가맹점, 분류, 결제수단 검색", InputType.TYPE_CLASS_TEXT);
        search.setText(query);
        search.setSingleLine(true);
        search.setSelectAllOnFocus(false);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        ui.add(content, search, 12);
        if (transactionCategory != null) {
            LinearLayout selected = ui.row();
            String label = transactionCategory + (transactionWeek >= 0 ? " · " + weekLabel(transactionWeek) : "");
            ui.weight(selected, ui.text(label, 14, BRAND_DARK, true), 0);
            selected.addView(ui.button("필터 지우기", false, v -> {
                transactionCategory = null;
                consumptionOnly = false;
                transactionWeek = -1;
                renderPage();
            }));
            ui.add(content, selected, 8);
        }

        LinearLayout filters = ui.row();
        addFilters(filters);
        ui.add(content, filters, 8);
        int reviewCount;
        try (TransactionDb db = new TransactionDb(this)) { reviewCount = db.reviewCount(); }
        if (reviewCount > 0) ui.add(content, ui.button("확인할 거래 " + reviewCount + "건", false,
                v -> showReview()), 9);
        results = ui.column();
        ui.add(content, results, 12);
        renderResults();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                query = text.toString();
                visibleRows = PAGE_SIZE;
                renderResults();
            }
            @Override public void afterTextChanged(Editable editable) {}
        });
    }

    /** ② 월간 달력 지출 뷰 + 무지출일 고양이 발바닥 도장 + 선택한 날짜 거래 내역. */
    private void renderCalendarTransactions() {
        int daysInMonth = month.lengthOfMonth();
        if (selectedCalendarDay < 1 || selectedCalendarDay > daysInMonth) {
            LocalDate today = LocalDate.now();
            selectedCalendarDay = month.equals(YearMonth.from(today)) ? today.getDayOfMonth() : 1;
        }
        long[] dailyExpense = new long[daysInMonth];
        List<Transaction> monthTxs;
        try (TransactionDb db = new TransactionDb(this)) {
            monthTxs = db.getTransactions(monthStart(), monthEnd(), null, null, null, 2000);
        }
        int noSpendCount = 0;
        LocalDate today = LocalDate.now();
        for (Transaction tx : monthTxs) {
            if (tx.excluded || tx.deletedAt != 0L || !Transaction.STATUS_CONFIRMED.equals(tx.status)) continue;
            int dayIdx = Instant.ofEpochMilli(tx.occurredAt).atZone(ZoneId.systemDefault()).getDayOfMonth() - 1;
            if (dayIdx >= 0 && dayIdx < daysInMonth) {
                if (Transaction.TYPE_EXPENSE.equals(tx.kind)) dailyExpense[dayIdx] += tx.amount;
                else if (Transaction.TYPE_REFUND.equals(tx.kind)) dailyExpense[dayIdx] -= tx.amount;
            }
        }

        LinearLayout calCard = ui.card(14);
        LinearLayout dowRow = ui.row();
        String[] dows = {"일", "월", "화", "수", "목", "금", "토"};
        for (int i = 0; i < 7; i++) {
            TextView d = ui.text(dows[i], 11, i == 0 ? DANGER : (i == 6 ? BRAND : MUTED), true);
            d.setGravity(Gravity.CENTER);
            ui.weight(dowRow, d, 0);
        }
        calCard.addView(dowRow);

        int firstDow = month.atDay(1).getDayOfWeek().getValue() % 7; // Sunday = 0
        int totalCells = ((firstDow + daysInMonth + 6) / 7) * 7;
        LinearLayout weekRow = null;
        for (int cellIdx = 0; cellIdx < totalCells; cellIdx++) {
            if (cellIdx % 7 == 0) {
                weekRow = ui.row();
                ui.add(calCard, weekRow, 5);
            }
            int day = cellIdx - firstDow + 1;
            if (day < 1 || day > daysInMonth) {
                ui.weight(weekRow, new View(this), cellIdx % 7 == 0 ? 0 : 2);
                continue;
            }
            LocalDate date = month.atDay(day);
            boolean isFuture = date.isAfter(today);
            boolean isSelected = (day == selectedCalendarDay);
            long dayAmt = dailyExpense[day - 1];
            boolean isNoSpend = !isFuture && dayAmt <= 0L;
            if (isNoSpend) noSpendCount++;

            LinearLayout cell = ui.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(ui.dp(2), ui.dp(5), ui.dp(2), ui.dp(5));
            cell.setMinimumHeight(ui.dp(50));
            int bg = isSelected ? BRAND : (isNoSpend ? LIME_SOFT : SURFACE);
            int stroke = isSelected ? 0 : (isNoSpend ? LIME_LINE : LINE);
            cell.setBackground(ui.ripple(bg, 10, stroke));
            final int targetDay = day;
            cell.setOnClickListener(v -> {
                SsmHaptics.tick(v);
                selectedCalendarDay = targetDay;
                renderPage();
            });

            TextView num = ui.text(String.valueOf(day), 12,
                    isSelected ? SURFACE : (isFuture ? MUTED : INK), isSelected || date.equals(today));
            num.setGravity(Gravity.CENTER);
            cell.addView(num);

            String sub;
            int subColor;
            if (isFuture) {
                sub = "";
                subColor = MUTED;
            } else if (isNoSpend) {
                sub = "🐾";
                subColor = isSelected ? GOLD : BRAND;
            } else {
                sub = isAmountHidden() ? "••" : SsmWidgetHelper.formatCompactWon(dayAmt).replace("원", "");
                subColor = isSelected ? GOLD : (dayAmt >= 50_000L ? DANGER : INK);
            }
            TextView amtView = ui.text(sub, 10, subColor, true);
            amtView.setGravity(Gravity.CENTER);
            amtView.setMaxLines(1);
            ui.add(cell, amtView, 2);

            ui.weight(weekRow, cell, cellIdx % 7 == 0 ? 0 : 2);
        }

        ui.add(calCard, ui.text(String.format(Locale.KOREA, "🐾 무지출 발바닥 도장 %d일 · 날짜를 탭하면 그날 거래가 보여요",
                noSpendCount), 11, MUTED, false), 10);
        ui.add(content, calCard, 12);

        // 선택한 날짜의 거래 내역 리스트
        LocalDate pickedDate = month.atDay(selectedCalendarDay);
        List<Transaction> dayRows = new java.util.ArrayList<>();
        for (Transaction tx : monthTxs) {
            LocalDate txDate = Instant.ofEpochMilli(tx.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            if (txDate.equals(pickedDate)) dayRows.add(tx);
        }
        LinearLayout dayHead = ui.row();
        ui.weight(dayHead, ui.heading(pickedDate.format(DAY_FORMAT), 16), 0);
        long pickedExpense = dailyExpense[selectedCalendarDay - 1];
        dayHead.addView(ui.text(pickedExpense <= 0L ? "무지출 🐾" : money(pickedExpense), 13,
                pickedExpense <= 0L ? BRAND : INK, true));
        ui.add(content, dayHead, 14);
        // ⑥ 거지 키우기 한 줄 픽셀 일기 카드
        AnimalCatalog.Species calPartner = WorldAdventureEngine.selectedPartner(this);
        String diaryLine = AddictiveGameEngine.generateDailyDiary(pickedDate, dayRows,
                calPartner != null ? calPartner.name() : "", isAmountHidden());
        LinearLayout diaryCard = ui.bentoCard(LIME_SOFT, LIME_LINE, 12);
        diaryCard.addView(ui.text("📜 거지 키우기 한 줄 일기", 11, BRAND, true));
        ui.add(diaryCard, ui.text(diaryLine, 12, BRAND_DARK, false), 4);
        ui.add(content, diaryCard, 8);

        LinearLayout dayBox = ui.column();
        addGroupedRows(dayBox, dayRows, dayRows.size(), "이 날은 지출 기록이 없어요 🐾");
        ui.add(content, dayBox, 8);
    }

    private void addFilters(LinearLayout bar) {
        bar.removeAllViews();
        boolean first = true;
        for (Filter choice : Filter.values()) {
            Button button = ui.button(choice.label, filter == choice, v -> {
                filter = choice;
                consumptionOnly = false;
                visibleRows = PAGE_SIZE;
                addFilters(bar);
                renderResults();
            });
            button.setSelected(filter == choice);
            ui.weight(bar, button, first ? 0 : 7);
            first = false;
        }
    }

    private void renderResults() {
        int generation = ++searchGeneration;
        LinearLayout destination = results;
        long start = transactionWeek < 0 ? monthStart() : weekStart(transactionWeek);
        long end = transactionWeek < 0 ? monthEnd() : weekEnd(transactionWeek);
        String selectedType = filter.type;
        String search = query.strip();
        String category = transactionCategory;
        boolean consumption = consumptionOnly;
        int limit = visibleRows;
        io.execute(() -> {
            List<Transaction> transactions;
            try (TransactionDb db = new TransactionDb(this)) {
                transactions = consumption
                        ? db.getConsumptionTransactions(start, end, search, category, limit + 1)
                        : db.getTransactions(start, end, selectedType, search, category, limit + 1);
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isDestroyed() && generation == searchGeneration && results == destination) {
                        destination.removeAllViews();
                        ui.add(destination, ui.button("거래 다시 불러오기", false, v -> renderResults()), 10);
                    }
                });
                return;
            }
            runOnUiThread(() -> {
                if (isDestroyed() || generation != searchGeneration || results != destination || showingReview) return;
                destination.removeAllViews();
                addGroupedRows(destination, transactions, Math.min(limit, transactions.size()),
                        search.isBlank() && selectedType == null && category == null
                                ? "이 달에 기록된 거래가 없어요" : "검색 조건에 맞는 거래가 없어요");
                if (transactions.size() > limit) {
                    ui.add(destination, ui.button("거래 더 보기", false, v -> {
                        visibleRows += PAGE_SIZE;
                        renderResults();
                    }), 12);
                }
            });
        });
    }

    private void addGroupedRows(LinearLayout parent, List<Transaction> rows, int limit, String emptyMessage) {
        if (rows.isEmpty()) {
            LinearLayout empty = ui.card(18);
            LinearLayout emptyRow = ui.row();
            emptyRow.addView(new SsmGraphics.SsmBuddy(this, SsmGraphics.Mood.SLEEP),
                    new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
            ui.weight(emptyRow, ui.text(emptyMessage, 14, MUTED, true), 12);
            empty.addView(emptyRow);
            ui.add(parent, empty, 6);
            return;
        }
        LocalDate shown = null;
        LinearLayout group = null;
        for (int i = 0; i < limit; i++) {
            Transaction tx = rows.get(i);
            LocalDate date = Instant.ofEpochMilli(tx.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            if (!date.equals(shown)) {
                shown = date;
                TextView heading = ui.text(date.format(DAY_FORMAT), 12, MUTED, true);
                heading.setAccessibilityHeading(true);
                ui.add(parent, heading, i == 0 ? 7 : 14);
                group = ui.card(0);
                group.setClipToOutline(true);
                ui.add(parent, group, 6);
            } else {
                group.addView(ui.divider(), new LinearLayout.LayoutParams(-1, ui.dp(1)));
            }
            group.addView(transactionRow(tx));
        }
    }

    private LinearLayout transactionRow(Transaction tx) {
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(12), ui.dp(10), ui.dp(14), ui.dp(10));
        row.setMinimumHeight(ui.dp(66));
        row.setBackground(ui.ripple(SURFACE, 0, 0));
        row.setFocusable(true);
        row.setOnClickListener(v -> showTransactionDetails(tx));
        String category = tx.category.isBlank() ? "기타" : tx.category;
        String merchant = tx.merchant.isBlank() ? "거래" : tx.merchant;
        row.addView(ui.categoryIcon(category, merchant), new LinearLayout.LayoutParams(ui.dp(43), ui.dp(43)));

        LinearLayout names = ui.column();
        TextView name = ui.text(merchant, 15, INK, true);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(name);
        TextView tag = ui.text(category + " · " + tx.paymentMethod, 12, MUTED, false);
        tag.setMaxLines(2);
        tag.setEllipsize(TextUtils.TruncateAt.END);
        ui.add(names, tag, 1);
        ui.weight(row, names, 10);

        LinearLayout amounts = ui.column();
        amounts.setGravity(Gravity.END);
        TextView amount = ui.text(signedAmount(tx), 15, tx.isExpense() ? INK : BRAND_DARK, true);
        amount.setGravity(Gravity.END);
        amount.setMaxWidth(ui.dp(152));
        amounts.addView(amount);
        String time = ROW_TIME.format(Instant.ofEpochMilli(tx.occurredAt).atZone(ZoneId.systemDefault()));
        TextView timestamp = ui.text(time, 11, MUTED, false);
        timestamp.setGravity(Gravity.END);
        ui.add(amounts, timestamp, 1);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginStart(ui.dp(8));
        row.addView(amounts, params);
        return row;
    }

    private void renderAnalysis() {
        ui.add(content, monthPicker(), 12);
        long[] amounts = snapshot.weeks;
        if (analysisWeek >= amounts.length) analysisWeek = -1;
        LinearLayout chart = ui.card(16);
        LinearLayout breakdown = ui.card(16);
        ui.add(content, chart, 12);
        renderBudget(content, snapshot.expense);
        ui.add(content, leaderboard(snapshot.categories, snapshot.expense), 12);
        ui.add(content, breakdown, 12);
        updateAnalysis(chart, breakdown, amounts, true);
    }

    private void updateAnalysis(LinearLayout chart, LinearLayout breakdown, long[] amounts, boolean animate) {
        chart.removeAllViews();
        breakdown.removeAllViews();

        LinearLayout heading = ui.row();
        ui.weight(heading, ui.heading("주간 지출", 20), 0);
        Button reset = ui.button("월 전체", false, view -> {
            analysisWeek = -1;
            updateAnalysis(chart, breakdown, amounts, false);
        });
        reset.setSelected(analysisWeek < 0);
        if (analysisWeek < 0) reset.setBackground(ui.ripple(BRAND_TINT, 14, 0));
        heading.addView(reset);
        chart.addView(heading);

        long total = analysisWeek < 0 ? Arrays.stream(amounts).sum() : amounts[analysisWeek];
        String label = analysisWeek < 0 ? "월간 지출" : weekLabel(analysisWeek) + " 지출";
        ui.add(chart, ui.text(label, 14, MUTED, true), 7);
        TextView spend = ui.text(money(total), 34, BRAND_DARK, true);
        spend.setLetterSpacing(-0.035f);
        spend.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(chart, spend, 1);
        addInteractiveChart(chart, amounts, animate, week -> {
            analysisWeek = week;
            updateAnalysis(chart, breakdown, amounts, false);
        });

        breakdown.addView(ui.heading("분류별 지출", 19));
        ui.add(breakdown, ui.text("환불을 차감한 기록 기준", 12, MUTED, false), 4);
        List<TransactionDb.CategoryTotal> categories = analysisWeek < 0
                ? snapshot.categories : snapshot.weekCategories.get(analysisWeek);
        if (categories.isEmpty()) {
            ui.add(breakdown, ui.text("선택한 기간의 지출이 없어요", 14, MUTED, false), 8);
        } else {
            long positiveSum = categories.stream().mapToLong(c -> Math.max(0L, c.amount())).sum();
            for (int i = 0; i < categories.size(); i++) {
                addCategory(breakdown, categories.get(i), positiveSum, analysisWeek, i);
            }
        }
    }

    private void addInteractiveChart(LinearLayout panel, long[] amounts, boolean animate,
                                     java.util.function.IntConsumer onSelect) {
        long max = Math.max(1L, Arrays.stream(amounts).max().orElse(0L));
        LinearLayout bars = ui.row();
        bars.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < amounts.length; i++) {
            int week = i;
            int day = 1 + i * 7;
            boolean selected = analysisWeek == i;
            LinearLayout column = ui.column();
            column.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            column.setMinimumHeight(ui.dp(132));
            column.setPadding(0, ui.dp(5), 0, ui.dp(7));
            column.setBackground(ui.ripple(selected ? SOFT : SURFACE, 12, 0));
            column.setContentDescription(day + "일부터 " + lastDay(i) + "일까지 지출 " + money(amounts[i]));
            column.setFocusable(true);
            column.setSelected(selected);
            column.setOnClickListener(view -> {
                SsmHaptics.tick(view);
                onSelect.accept(week);
            });
            SsmHaptics.attachSpringPress(column, 0.95f);
            TextView value = ui.text(isAmountHidden() ? "••" : won.format(amounts[i]), 11, selected ? BRAND_DARK : MUTED, selected);
            value.setGravity(Gravity.CENTER);
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            column.addView(value);

            View bar = new View(this);
            int color = selected ? BRAND
                    : (analysisWeek < 0 && amounts[i] == max && max > 0) ? BRAND_DARK
                    : amounts[i] == 0 ? LINE : 0xffebd0b5;
            bar.setBackground(ui.shape(color, 11, 0));
            int height = 6 + (int) Math.round(72d * Math.max(0L, amounts[i]) / max);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(height));
            params.topMargin = ui.dp(4);
            column.addView(bar, params);
            if (animate && amounts[i] > 0 && ValueAnimator.areAnimatorsEnabled()) {
                bar.setScaleY(0f);
                bar.post(() -> {
                    bar.setPivotY(bar.getHeight());
                    SpringAnimator.runOnce(0f, 1f, 2.2f, SpringPhysics.BAR_SCALE,
                            bar::setScaleY, pageSprings::add);
                });
            }

            TextView dayLabel = ui.text(day + "일", 11, selected ? BRAND_DARK : MUTED, selected);
            dayLabel.setGravity(Gravity.CENTER);
            dayLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ui.add(column, dayLabel, 4);
            ui.weight(bars, column, 0);
        }
        ui.add(panel, bars, 9);
    }

    private void addCategory(LinearLayout parent, TransactionDb.CategoryTotal category, long total, int week, int rank) {
        LinearLayout item = ui.column();
        item.setMinimumHeight(ui.dp(48));
        item.setPadding(ui.dp(2), ui.dp(7), ui.dp(2), ui.dp(7));
        item.setBackground(ui.ripple(SURFACE, 12, 0));
        item.setFocusable(true);
        item.setOnClickListener(v -> openCategory(category.name(), week));
        LinearLayout line = ui.row();
        ui.weight(line, ui.text(category.name() + " · " + category.count() + "건", 13, INK, true), 0);
        line.addView(ui.text(money(category.amount()), 13, INK, true));
        item.addView(line);

        LinearLayout track = ui.row();
        track.setBackground(ui.shape(MIST, 99, 0));
        double denominator = total;
        double fraction = denominator > 0 ? Math.max(0d, Math.min(1d, category.amount() / denominator)) : 0d;
        View filled = new View(this);
        filled.setBackground(ui.shape(LedgerCharts.color(rank), 99, 0));
        track.addView(filled, new LinearLayout.LayoutParams(0, ui.dp(6), (float) fraction));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(6), (float) (1d - fraction)));
        int share = (int) Math.round(100d * fraction);
        track.setContentDescription("기간 지출의 " + share + "%");
        ui.add(item, track, 6);
        ui.add(parent, item, 4);
    }

    private int lastDay(int week) { return Math.min((week + 1) * 7, month.lengthOfMonth()); }

    private String weekLabel(int week) { return (week * 7 + 1) + "–" + lastDay(week) + "일"; }

    private long weekStart(int week) { return millis(month.atDay(week * 7 + 1)); }

    private long weekEnd(int week) { return millis(month.atDay(lastDay(week)).plusDays(1)); }

    private void renderAdventure() {
        SsmGameEngine.PlayerProfile profile = snapshot.profile != null ? snapshot.profile : SsmGameEngine.loadProfile(this);
        long budget = LedgerPreferences.readBudget(this, month.toString());
        TerrainEngine.TerrainProfile terrain = TerrainEngine.build(month, snapshot.days, budget, readFixedBudget(), LocalDate.now());
        SsmGameEngine.WorldDef currentWorld = SsmGameEngine.worldById(profile.selectedWorld());

        // 모험 내부 5개 개방형 픽셀아트 탭 바 (네모 박스 0% · 34dp 커스텀 픽셀 아이콘 + 13sp 큰 글씨 + 선택 밑줄!)
        LinearLayout subTabBar = ui.row();
        subTabBar.setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(4));
        for (AdventureTab tab : AdventureTab.values()) {
            boolean selected = adventureTab == tab;
            PixelMenuIcons.Id iconId = switch (tab) {
                case CAMP -> PixelMenuIcons.Id.CAMP;
                case PLAY -> PixelMenuIcons.Id.SWORD;
                case MINIGAME -> PixelMenuIcons.Id.ARCADE;
                case WARDROBE -> PixelMenuIcons.Id.WARDROBE;
                case DEX -> PixelMenuIcons.Id.BOOK;
            };
            String shortLabel = tab == AdventureTab.MINIGAME ? "미니" : tab.label;
            LinearLayout tabCell = ui.column();
            tabCell.setGravity(Gravity.CENTER);
            tabCell.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4));
            tabCell.setAlpha(selected ? 1.0f : 0.65f);

            ImageView iv = new ImageView(this);
            iv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(
                    PixelMenuIcons.get(iconId), ui.dp(34), ui.dp(34), false));
            iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            tabCell.addView(iv, new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)));

            TextView lbl = ui.text(shortLabel, 13f, selected ? BRAND : BRAND_DARK, true);
            lbl.setMaxLines(1);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-2, -2);
            llp.topMargin = ui.dp(2);
            tabCell.addView(lbl, llp);

            // 선택된 탭 아래만 굵은 픽셀 골드 언더라인 표시 (네모 박스 없음!)
            View bar = new View(this);
            bar.setBackground(ui.shape(selected ? BRAND : 0x00000000, 99, 0));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ui.dp(32), ui.dp(4));
            blp.topMargin = ui.dp(3);
            tabCell.addView(bar, blp);

            tabCell.setOnClickListener(v -> {
                if (adventureTab == tab) return;
                SsmHaptics.tick(v);
                adventureTab = tab;
                scrollPositions[Page.ADVENTURE.ordinal()] = 0;
                renderPage();
            });
            SsmHaptics.attachSpringPress(tabCell, 0.90f);
            ui.weight(subTabBar, tabCell, 0);
        }
        ui.add(content, subTabBar, 4);
        ui.add(content, ui.woodShelfPlank(), 0);

        switch (adventureTab) {
            case CAMP -> renderAdventureCamp(profile, budget, terrain, currentWorld);
            case PLAY -> renderAdventurePlay(profile, terrain);
            case MINIGAME -> renderAdventureMinigames(profile, terrain);
            case WARDROBE -> renderAdventureWardrobe(profile);
            case DEX -> renderAdventureDex(profile);
        }
    }

    /** 🏕️ 모험 > 쉼터 탭: 개방형 게임 HUD (박스 없는 320dp 캠프 + 플로팅 16비트 픽셀 아이콘 6종 + 큰 글씨!) */
    private void renderAdventureCamp(SsmGameEngine.PlayerProfile profile, long budget,
                                     TerrainEngine.TerrainProfile terrain, SsmGameEngine.WorldDef currentWorld) {
        long nowMs = System.currentTimeMillis();
        int unlockedWorlds = 0;
        int maxUnlockedWorldIdx = 0;
        for (int wi = 0; wi < SsmGameEngine.WORLDS.size(); wi++) {
            if (IdleDefenseEngine.isStageUnlocked(this, wi, profile.level())) {
                unlockedWorlds++;
                maxUnlockedWorldIdx = wi;
            }
        }
        final int maxWorldSnap = maxUnlockedWorldIdx;
        IdleDefenseEngine.CombatSnapshot rpgSnap = IdleDefenseEngine.computeCombatSnapshot(this, profile.level(), false);

        // 1. 개방형 상단 RPG 스테이터스 스트립 (네모 박스 없이 깔끔한 캐릭터 + 큰 레벨/코인 + 플로팅 부대/지도 픽셀 아이콘!)
        LinearLayout heroStrip = ui.row();
        heroStrip.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));

        ImageView catAvatar = new ImageView(this);
        android.graphics.Bitmap catBmp = PixelCatSprites.cat(
                PixelCatSprites.Pose.IDLE_0, profile.equippedHat(), profile.equippedScarf(),
                profile.equippedPack(), DopamineEngine.selectedSkinId(this));
        catAvatar.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(catBmp, ui.dp(62), ui.dp(52), false));
        catAvatar.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        catAvatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        catAvatar.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            adventureTab = AdventureTab.WARDROBE;
            wardrobeFilter = WardrobeFilter.OWNED;
            scrollPositions[Page.ADVENTURE.ordinal()] = 0;
            renderPage();
        });
        heroStrip.addView(catAvatar, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(54)));

        LinearLayout infoCol = ui.column();
        LinearLayout topStats = ui.row();
        topStats.addView(ui.text("Lv." + profile.level(), 16f, BRAND_DARK, true));
        TextView coinPill = ui.gamePill("● " + profile.coinBalance(), GOLD, BRAND_DARK);
        LinearLayout.LayoutParams cplp = new LinearLayout.LayoutParams(-2, -2);
        cplp.setMarginStart(ui.dp(8));
        topStats.addView(coinPill, cplp);
        infoCol.addView(topStats);

        ui.add(infoCol, ui.text(String.format(Locale.KOREA, "공 %d · 방 %d · HP %d",
                Math.round(rpgSnap.catAttack()), rpgSnap.defense(), rpgSnap.maxHp()), 12.5f, MUTED, true), 2);

        LinearLayout xpTrack = ui.row();
        xpTrack.setBackground(ui.shape(0x282b1d16, 99, 0));
        float xpFrac = Math.max(0.05f, Math.min(1f, profile.currentLevelXp() / (float) Math.max(1, profile.nextLevelXp())));
        View xpFill = new View(this);
        xpFill.setBackground(ui.shape(BRAND, 99, 0));
        xpTrack.addView(xpFill, new LinearLayout.LayoutParams(0, ui.dp(7), xpFrac));
        xpTrack.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(7), Math.max(0f, 1f - xpFrac)));
        ui.add(infoCol, xpTrack, 4);
        ui.weight(heroStrip, infoCol, 8);

        // 우측 개방형 픽셀 아이콘 2개 (동행 · 지도 — 네모 박스 없음!)
        LinearLayout squadIcon = ui.floatingPixelAction(PixelMenuIcons.Id.SQUAD, "동행",
                rpgSnap.squad().size() + "/" + rpgSnap.unlockedSlots(), BRAND, SURFACE, false,
                v -> showCombatSquadDialog(persistentScene));
        heroStrip.addView(squadIcon, new LinearLayout.LayoutParams(ui.dp(68), -2));

        LinearLayout mapIcon = ui.floatingPixelAction(PixelMenuIcons.Id.MAP, "지도",
                unlockedWorlds + "/10", GOLD, BRAND_DARK, false,
                v -> showWorldMapDialog(profile));
        heroStrip.addView(mapIcon, new LinearLayout.LayoutParams(ui.dp(68), -2));
        ui.add(content, heroStrip, 6);

        // 2. 풀-와이드 320dp 캠핑 쉼터 디오라마
        List<AnimalCatalog.Species> campVisitors = WorldAdventureEngine.pickCampVisitors(this);
        java.util.Set<String> placedCamp = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
        int ownedCampCount = AddictiveGameEngine.ownedCampItemCount(profile.ownedItems());
        AddictiveGameEngine.CampTier campTier = AddictiveGameEngine.campTierForOwnedCount(ownedCampCount);
        float campBonusMult = AddictiveGameEngine.totalCampRewardMultiplier(profile, placedCamp);

        android.widget.FrameLayout campStage = new android.widget.FrameLayout(this);
        campStage.setBackground(ui.shape(BRAND_DARK, 18, 0));
        campStage.setClipToOutline(true);
        CampSceneView camp = new CampSceneView(this);
        boolean minimal = getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("game_minimal", false);
        camp.bind(profile, campVisitors, placedCamp, minimal);
        camp.setInteractionListener((msg, rewarded) -> {
            if (rewarded) refresh();
        });
        campStage.addView(camp, new android.widget.FrameLayout.LayoutParams(-1, ui.dp(320)));

        // 디오라마 상단 좌/우 오버레이 게임 필 (네모 헤더 바 없이 게임 화면 위에 자연스럽게 오버레이!)
        TextView tierOverlay = ui.gamePill("Lv." + campTier.level() + " " + campTier.name(), 0xcc261914, GOLD);
        android.widget.FrameLayout.LayoutParams tolp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        tolp.setMargins(ui.dp(10), ui.dp(10), 0, 0);
        campStage.addView(tierOverlay, tolp);

        TextView decorOverlay = ui.gamePill("쉼터 꾸미기 ›", 0xeef8cc46, BRAND_DARK);
        decorOverlay.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            adventureTab = AdventureTab.WARDROBE;
            wardrobeFilter = WardrobeFilter.CAMP;
            scrollPositions[Page.ADVENTURE.ordinal()] = 0;
            renderPage();
        });
        android.widget.FrameLayout.LayoutParams dolp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        dolp.setMargins(0, ui.dp(10), ui.dp(10), 0);
        campStage.addView(decorOverlay, dolp);
        ui.add(content, campStage, 4);

        // 3. 네모 박스 0%! 3×2 개방형 플로팅 픽셀아트 오브젝트 액션 (큰 54dp 픽셀 아이콘 + 14sp 굵은 라벨!)
        long campTodayExpense = terrain.metrics().todayExpense();
        long campMonthExpense = snapshot.expense;
        IdleTycoonEngine.HarvestPreview campIdle = IdleTycoonEngine.pendingHarvest(
                this, nowMs, campTodayExpense, campMonthExpense, budget);

        int curPotions = IdleDefenseEngine.potionCount(this);
        boolean herbReady = IdleDefenseEngine.canHarvestFreeHerb(this, nowMs);
        IdleDefenseEngine.DummyTrainingState dummySt = IdleDefenseEngine.loadDummyTraining(this, nowMs);
        boolean baseAlert = herbReady || (dummySt.species() != null && dummySt.pendingShards() > 0);
        String baseBadge = dummySt.pendingShards() > 0
                ? ("+" + dummySt.pendingShards())
                : (herbReady ? "채집!" : (curPotions + "/10"));

        AddictiveGameEngine.ActiveTreat activeTreat = AddictiveGameEngine.currentTreat(this, nowMs);
        boolean treatGiftReady = activeTreat.treat() != null && activeTreat.giftReady() && !activeTreat.giftClaimed();
        String treatBadge = treatGiftReady ? "답례!"
                : (activeTreat.isActive(nowMs) ? (activeTreat.remainingMinutes(nowMs) + "분") : "");

        DopamineEngine.EggState egg = DopamineEngine.loadEggState(this);
        String eggBadge = egg.readyToHatch() ? "부화!" : (egg.progress() + "%");

        DopamineEngine.ActiveCookBuff cookBuff = DopamineEngine.activeCookBuff(this, nowMs);
        int cookCnt = DopamineEngine.discoveredRecipes(this).size();
        String cookBadge = cookBuff.isActive(nowMs) ? (cookBuff.remainMinutes(nowMs) + "분") : (cookCnt + "/20");

        // 3. 네모 박스 0%! 가로 4열 × 2줄 개방형 플로팅 픽셀아트 오브젝트 (여백 없이 꽉 찬 게임 로비!)
        LinearLayout grid1 = ui.row();
        ui.weight(grid1, ui.floatingPixelAction(PixelMenuIcons.Id.HARVEST, "방치 수확",
                campIdle.readyToClaim() ? ("+" + campIdle.coins() + "●") : (campIdle.fillPercent() + "%"),
                campIdle.readyToClaim() ? GOLD : SOFT, BRAND_DARK, campIdle.readyToClaim(),
                v -> {
                    if (campIdle.readyToClaim()) {
                        SsmHaptics.confirm(v);
                        IdleTycoonEngine.HarvestResult hr = IdleTycoonEngine.claimHarvest(
                                this, System.currentTimeMillis(), campTodayExpense, campMonthExpense, budget);
                        if (hr != null) {
                            AdventureDex.playSfx(this, "treasure");
                            Toast.makeText(this, String.format(Locale.KOREA, "%s+%d● · +%d XP 수확!",
                                    hr.criticalBoom() ? "대풍년! " : "", hr.coins(), hr.xp()), Toast.LENGTH_LONG).show();
                            SsmWidgetHelper.updateAll(this);
                            refresh();
                            return;
                        }
                    }
                    showIdleVillageDialog(profile, campTodayExpense, campMonthExpense, budget);
                }), 0);
        ui.weight(grid1, ui.floatingPixelAction(PixelMenuIcons.Id.POTION, "포션·수련", baseBadge,
                baseAlert ? BRAND : SOFT, baseAlert ? SURFACE : BRAND_DARK, baseAlert,
                v -> showRpgBaseDialog(profile)), 2);
        ui.weight(grid1, ui.floatingPixelAction(PixelMenuIcons.Id.TREAT, "간식 놓기", treatBadge,
                treatGiftReady ? GOLD : LIME_SOFT, BRAND_DARK, treatGiftReady,
                v -> showTreatDialog(profile, campTier, campBonusMult, placedCamp, maxWorldSnap)), 2);
        ui.weight(grid1, ui.floatingPixelAction(PixelMenuIcons.Id.EGG, "절약 알", eggBadge,
                egg.readyToHatch() ? GOLD : SOFT, BRAND_DARK, egg.readyToHatch(),
                v -> showEggAndFeverDialog(profile, maxWorldSnap)), 2);
        ui.add(content, grid1, 12);
        ui.add(content, ui.woodShelfPlank(), 0);

        RelicCircuitEngine.ResonanceSummary campRelic = RelicCircuitState.evaluate(this);
        LinearLayout grid2 = ui.row();
        ui.weight(grid2, ui.floatingPixelAction(PixelMenuIcons.Id.COOK, "모닥불 요리", cookBadge,
                cookBuff.isActive(nowMs) ? BRAND : SOFT, cookBuff.isActive(nowMs) ? SURFACE : BRAND_DARK,
                cookBuff.isActive(nowMs),
                v -> DopamineDialogs.showCooking(this, ui, this::refresh)), 0);
        ui.weight(grid2, ui.floatingPixelAction(PixelMenuIcons.Id.DIARY, "일기·사건", "열기",
                LIME_SOFT, BRAND_DARK, false,
                v -> showDiaryAndEventsDialog(profile, campTodayExpense, campMonthExpense, budget)), 2);
        ui.weight(grid2, ui.floatingPixelAction(PixelMenuIcons.Id.RELIC, "유물 회로",
                campRelic.linkedSteps() > 0 ? (campRelic.linkedSteps() + "연쇄") : "장착",
                BRAND, SURFACE, campRelic.linkedSteps() > 0,
                v -> AdventureMomentsDialogs.showCircuit(this, ui, privateDialogs, this::refreshRelicCircuit)), 2);
        ui.weight(grid2, ui.floatingPixelAction(PixelMenuIcons.Id.CAMP_PROP, "마을 시설", "강화",
                GOLD, BRAND_DARK, false,
                v -> showIdleVillageDialog(profile, campTodayExpense, campMonthExpense, budget)), 2);
        ui.add(content, grid2, 10);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 미션 보상 상자 알림 (수령 가능할 때만)
        LocalDate today = LocalDate.now();
        List<SsmGameEngine.MissionStatus> campMissions = SsmGameEngine.evaluateMissions(this, snapshot, terrain, today);
        int claimableCount = 0;
        for (SsmGameEngine.MissionStatus m : campMissions) {
            if (m.completed() && !m.claimed()) claimableCount++;
        }
        if (claimableCount > 0) {
            LinearLayout goPlay = ui.row();
            goPlay.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
            goPlay.setBackground(ui.softGameRipple(GOLD, 0xffc7851c, 16));
            ImageView chIco = new ImageView(this);
            chIco.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(
                    PixelMenuIcons.get(PixelMenuIcons.Id.CHEST), ui.dp(32), ui.dp(32), false));
            goPlay.addView(chIco, new LinearLayout.LayoutParams(ui.dp(34), ui.dp(34)));
            ui.weight(goPlay, ui.text("보상 상자 " + claimableCount + "개 도착!", 14.5f, BRAND_DARK, true), 10);
            goPlay.addView(ui.gamePill("열러 가기 ›", BRAND, SURFACE));
            goPlay.setOnClickListener(v -> {
                SsmHaptics.tick(v);
                adventureTab = AdventureTab.PLAY;
                scrollPositions[Page.ADVENTURE.ordinal()] = 0;
                renderPage();
            });
            ui.add(content, goPlay, 12);
        }
    }

    /** 🧪 포션 약초밭 & 🥊 허수아비 오프라인 수련장 전용 팝업 */
    private void showRpgBaseDialog(SsmGameEngine.PlayerProfile profile) {
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(12));
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            long nowMs = System.currentTimeMillis();
            int curPotions = IdleDefenseEngine.potionCount(this);
            boolean herbReady = IdleDefenseEngine.canHarvestFreeHerb(this, nowMs);
            int herbWaitMin = IdleDefenseEngine.herbCooldownMinutes(this, nowMs);
            IdleDefenseEngine.DummyTrainingState dummySt = IdleDefenseEngine.loadDummyTraining(this, nowMs);

            LinearLayout potBox = ui.column();
            potBox.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
            potBox.setBackground(ui.softGameSurface(LIME_SOFT, 0xffd5c4a8, 16));
            LinearLayout pHead = ui.row();
            ui.weight(pHead, ui.heading("회복 포션 약초밭", 16), 0);
            pHead.addView(ui.gamePill(curPotions + "/" + IdleDefenseEngine.MAX_POTIONS, BRAND_DARK, GOLD));
            potBox.addView(pHead);
            ui.add(potBox, ui.text("전투 중 HP 35% 이하 시 자동 복용 (+55% HP)", 12.5f, MUTED, false), 4);

            LinearLayout pRow = ui.row();
            Button herbBtn = ui.button(herbReady ? "무료 채집 (+1)"
                    : (curPotions >= IdleDefenseEngine.MAX_POTIONS ? "포션 가득" : (herbWaitMin + "분 남음")),
                    herbReady, v -> {
                if (!IdleDefenseEngine.harvestFreeHerbPotion(this, System.currentTimeMillis())) {
                    Toast.makeText(this, "아직 채집할 수 없어요!", Toast.LENGTH_SHORT).show();
                    return;
                }
                SsmHaptics.confirm(v);
                AdventureDex.playSfx(this, "treasure");
                Toast.makeText(this, "야생 약초로 회복 포션 +1 조제!", Toast.LENGTH_SHORT).show();
                rebuild[0].run();
                renderPage();
            });
            herbBtn.setTextSize(13f);
            ui.weight(pRow, herbBtn, 0);

            Button brewBtn = ui.button("구매 (" + IdleDefenseEngine.POTION_BREW_COST + "●)", false, v -> {
                if (!IdleDefenseEngine.brewPotionWithCoins(this)) {
                    Toast.makeText(this, curPotions >= IdleDefenseEngine.MAX_POTIONS ? "포션 가득(10개)" : "코인이 부족해요", Toast.LENGTH_SHORT).show();
                    return;
                }
                SsmHaptics.confirm(v);
                Toast.makeText(this, "회복 포션 +1 구매 완료!", Toast.LENGTH_SHORT).show();
                rebuild[0].run();
                renderPage();
            });
            brewBtn.setTextSize(13f);
            ui.weight(pRow, brewBtn, 6);
            ui.add(potBox, pRow, 8);
            root.addView(potBox);

            LinearLayout dumBox = ui.column();
            dumBox.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
            dumBox.setBackground(ui.softGameSurface(SURFACE, 0xffd5c4a8, 16));
            dumBox.addView(ui.heading("허수아비 오프라인 수련장", 16));
            if (dummySt.species() == null) {
                ui.add(dumBox, ui.text("동물을 배치하면 30분마다 조각 +1 · 친밀도 +1 자동 수련!", 12.5f, MUTED, false), 4);
            } else {
                ui.add(dumBox, ui.text("수련 중 · " + dummySt.species().name()
                        + (dummySt.pendingShards() > 0 ? (" (+" + dummySt.pendingShards() + " 조각 대기!)") : ""), 13.5f, BRAND_DARK, true), 4);
                ui.add(dumBox, ui.text(dummySt.pendingShards() > 0
                        ? ("누적 " + dummySt.elapsedMinutes() + "분 수련 완료!")
                        : ("다음 조각까지 " + dummySt.minutesToNext() + "분 남음"), 12.5f, MUTED, false), 2);
            }
            LinearLayout dRow = ui.row();
            if (dummySt.species() != null && dummySt.pendingShards() > 0) {
                Button claimDum = ui.button("조각 +" + dummySt.pendingShards() + " 수확!", true, v -> {
                    int got = IdleDefenseEngine.claimDummyTraining(this, System.currentTimeMillis());
                    if (got > 0) {
                        SsmHaptics.confirm(v);
                        AdventureDex.playSfx(this, "treasure");
                        Toast.makeText(this, dummySt.species().name() + " 조각 +" + got + " 획득!", Toast.LENGTH_LONG).show();
                        rebuild[0].run();
                        renderPage();
                    }
                });
                claimDum.setBackground(ui.bevelRipple(GOLD, 8, LedgerUi.PIXEL_OUTLINE, 0xffb36c1e));
                claimDum.setTextColor(BRAND_DARK);
                claimDum.setTextSize(13f);
                ui.weight(dRow, claimDum, 0);
            }
            Button pickDum = ui.button(dummySt.species() == null ? "동물 배치하기" : "수련 동물 교체", false, v -> {
                showDummyTraineePickerDialog();
            });
            pickDum.setTextSize(13f);
            ui.weight(dRow, pickDum, dummySt.pendingShards() > 0 ? 6 : 0);
            ui.add(dumBox, dRow, 8);
            ui.add(root, dumBox, 10);
        };
        rebuild[0].run();
        privateDialogs.builder()
                .setTitle("포션 · 수련장 거점")
                .setView(root)
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 📜 오늘의 거지 키우기 일기 + 캠프 오프라인 사건 리플레이 & 방치 마을 시설 바로가기 팝업 */
    private void showDiaryAndEventsDialog(SsmGameEngine.PlayerProfile profile,
                                          long todayExpense, long monthExpense, long budget) {
        LocalDate today = LocalDate.now();
        List<Transaction> todayTxs = List.of();
        try (TransactionDb db = new TransactionDb(this)) {
            long tStart = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            long tEnd = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            todayTxs = db.getTransactions(tStart, tEnd, null, null, null, 50);
        } catch (RuntimeException ignored) { }
        AnimalCatalog.Species campPartner = WorldAdventureEngine.selectedPartner(this);

        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(12));

        LinearLayout diaryBox = ui.column();
        diaryBox.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14));
        diaryBox.setBackground(ui.softGameSurface(LIME_SOFT, 0xffd19d47, 16));
        diaryBox.addView(ui.text("오늘의 거지 키우기 한 줄 일기", 13.5f, BRAND, true));
        ui.add(diaryBox, ui.text(AddictiveGameEngine.generateDailyDiary(
                today, todayTxs, campPartner != null ? campPartner.name() : "", isAmountHidden()),
                13.5f, BRAND_DARK, false), 6);
        root.addView(diaryBox);

        LinearLayout actRow = ui.row();
        ui.weight(actRow, ui.floatingPixelAction(PixelMenuIcons.Id.DIARY, "사건 리플레이", "오프라인",
                LIME_SOFT, BRAND_DARK, false,
                v -> AdventureMomentsDialogs.showHub(this, ui, privateDialogs, this::refresh)), 0);
        ui.weight(actRow, ui.floatingPixelAction(PixelMenuIcons.Id.HARVEST, "마을 시설", "업그레이드",
                GOLD, BRAND_DARK, false,
                v -> showIdleVillageDialog(profile, todayExpense, monthExpense, budget)), 8);
        ui.add(root, actRow, 12);

        privateDialogs.builder()
                .setTitle("일기 · 캠프 사건")
                .setView(root)
                .setNegativeButton("닫기", null)
                .show();
    }

    /** ⚔️ 모험 > 도전 탭: 네모 박스 0%! 플로팅 픽셀 보스·유물·베팅·사건 오브젝트 + 원목 보물상자 선반! */
    private void renderAdventurePlay(SsmGameEngine.PlayerProfile profile, TerrainEngine.TerrainProfile terrain) {
        LocalDate today = LocalDate.now();
        java.util.Set<String> placedCamp = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
        int currentWorldIdx = AnimalCatalog.worldIndexOf(profile.selectedWorld());

        // 1. 개방형 메가 피버 게이지 바 (픽셀 로켓 + 굵은 게이지 + 큰 버튼!)
        int feverCharge = DopamineEngine.megaFeverCharge(this);
        LinearLayout feverBar = ui.row();
        feverBar.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
        feverBar.setBackground(ui.softGameSurface(BRAND_DARK, 0xff140c08, 18));

        ImageView rocketIv = new ImageView(this);
        rocketIv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(
                PixelMenuIcons.get(PixelMenuIcons.Id.FEVER), ui.dp(42), ui.dp(42), false));
        rocketIv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        rocketIv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        feverBar.addView(rocketIv, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));

        LinearLayout fCol = ui.column();
        fCol.addView(ui.text("메가 로켓 피버  " + feverCharge + "%", 14.5f, GOLD, true));
        LinearLayout fTrack = ui.row();
        fTrack.setBackground(ui.shape(0x33ffffff, 99, 0));
        float fFrac = Math.max(0.05f, Math.min(1f, feverCharge / 100f));
        View fFill = new View(this);
        fFill.setBackground(ui.shape(feverCharge >= 100 ? GOLD : LIME, 99, 0));
        fTrack.addView(fFill, new LinearLayout.LayoutParams(0, ui.dp(9), fFrac));
        fTrack.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(9), Math.max(0f, 1f - fFrac)));
        ui.add(fCol, fTrack, 6);
        ui.weight(feverBar, fCol, 10);

        TextView launchPill = ui.text(feverCharge >= 100 ? "발동!" : "충전중", 13.5f,
                feverCharge >= 100 ? BRAND_DARK : HERO_MUTED, true);
        launchPill.setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(11));
        launchPill.setBackground(feverCharge >= 100
                ? ui.softGameRipple(GOLD, 0xffb36c1e, 14)
                : ui.softGameSurface(0xff3e2c22, 0xff221610, 14));
        launchPill.setOnClickListener(v -> {
            if (!DopamineEngine.consumeMegaFever(this)) {
                Toast.makeText(this, "낚시·보스 격파·무지출로 피버를 100% 채워보세요!", Toast.LENGTH_SHORT).show();
                return;
            }
            SsmHaptics.confirm(v);
            pendingStartMegaFever = true;
            open(Page.HOME);
        });
        LinearLayout.LayoutParams lplp = new LinearLayout.LayoutParams(-2, -2);
        lplp.setMarginStart(ui.dp(8));
        feverBar.addView(launchPill, lplp);
        ui.add(content, feverBar, 12);

        // 2. 네모 박스 0%! 2×2 개방형 플로팅 픽셀 챌린지 오브젝트 (실제 픽셀 보스·유물·과녁·일기!)
        RelicCircuitEngine.ResonanceSummary relicRes = RelicCircuitState.evaluate(this);
        String topCat = (snapshot.categories != null && !snapshot.categories.isEmpty())
                ? snapshot.categories.get(0).name() : "기타";
        WorldAdventureEngine.WeeklyBoss boss = WorldAdventureEngine.loadWeeklyBoss(this, topCat, today);
        boolean bossClaimable = boss.defeated() && !boss.claimed();

        LinearLayout bossAction = ui.floatingSpriteAction(MonsterSprites.boss(currentWorldIdx, 0), 66, 66,
                boss.name(),
                boss.defeated() ? (boss.claimed() ? "토벌 완료" : "잭팟!") : ("HP " + boss.currentHp()),
                boss.defeated() ? GOLD : DANGER, boss.defeated() ? BRAND_DARK : SURFACE, bossClaimable,
                v -> {
                    if (bossClaimable) {
                        SsmHaptics.confirm(v);
                        DopamineEngine.JackpotBreakdown bd = DopamineEngine.computeJackpotBreakdown(
                                this, 50, profile, placedCamp, new java.util.Random());
                        WorldAdventureEngine.claimWeeklyBossReward(this, today);
                        int extra = Math.max(0, bd.finalCoins() - 50);
                        if (extra > 0) {
                            SsmGameEngine.grantReward(this, "boss_jkp:" + System.currentTimeMillis(),
                                    "boss_jackpot", 15, extra, today.toString());
                        }
                        DopamineDialogs.showBalatroJackpot(this, ui, boss.name() + " 토벌 잭팟!", bd, this::refresh);
                    } else {
                        Toast.makeText(this, String.format(Locale.KOREA, "%s (%s 1위) · 홈 보스전으로 HP를 깎아보세요!",
                                boss.name(), boss.category()), Toast.LENGTH_SHORT).show();
                    }
                });

        LinearLayout playRow1 = ui.row();
        ui.weight(playRow1, ui.floatingPixelAction(PixelMenuIcons.Id.RELIC, "유물 회로",
                relicRes.linkedSteps() > 0 ? (relicRes.linkedSteps() + "연쇄") : "장착",
                BRAND, SURFACE, relicRes.linkedSteps() > 0,
                v -> AdventureMomentsDialogs.showCircuit(this, ui, privateDialogs, this::refreshRelicCircuit)), 0);
        ui.weight(playRow1, bossAction, 8);
        ui.add(content, playRow1, 16);
        ui.add(content, ui.woodShelfPlank(), 0);

        AddictiveGameEngine.WagerStatus wagerStatus = AddictiveGameEngine.currentWagerStatus(this, today);
        boolean wagerWin = wagerStatus != null && wagerStatus.state() == AddictiveGameEngine.WagerState.CLAIMABLE_WIN;
        boolean wagerActive = wagerStatus != null && wagerStatus.state() == AddictiveGameEngine.WagerState.ACTIVE_ON_TRACK;
        String wagerBadge = wagerWin ? "3배 수령!" : (wagerActive ? "진행중" : "3배 도전");

        LinearLayout playRow2 = ui.row();
        ui.weight(playRow2, ui.floatingPixelAction(PixelMenuIcons.Id.TARGET, "절약 베팅", wagerBadge,
                wagerWin ? GOLD : LIME_SOFT, BRAND_DARK, wagerWin,
                v -> showWagerDialog(profile, today)), 0);
        ui.weight(playRow2, ui.floatingPixelAction(PixelMenuIcons.Id.DIARY, "캠프 사건", "리플레이",
                SOFT, BRAND_DARK, false,
                v -> AdventureMomentsDialogs.showHub(this, ui, privateDialogs, this::refresh)), 8);
        ui.add(content, playRow2, 12);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 2.5. 🔥 7대 엔드게임 허브 (가로 4열 플로팅 픽셀 아이콘: 대장간 · 무한의 탑 · 보스 러시 · ★6 각성소!)
        EpicRpgEngine.WeaponDef curWpn = EpicRpgEngine.equippedWeapon(this);
        int curEnh = EpicRpgEngine.equippedEnhanceLevel(this);
        int curTower = EpicRpgEngine.towerCurrentFloor(this);
        int bestRush = EpicRpgEngine.bossRushBestKills(this);
        int awkCnt = EpicRpgEngine.awakenedCount(this);
        ui.add(content, ui.sectionRibbon("엔드게임 도전 · 제련 · 각성",
                curWpn.name() + " +" + curEnh, BRAND_DARK, GOLD), 12);

        LinearLayout endgameRow = ui.row();
        ui.weight(endgameRow, ui.floatingPixelAction(PixelMenuIcons.Id.ANVIL, "대장간",
                "+" + curEnh, curEnh >= 8 ? GOLD : BRAND, curEnh >= 8 ? BRAND_DARK : SURFACE, curEnh >= 5,
                v -> openShopCategory(ShopTab.FORGE)), 0);
        ui.weight(endgameRow, ui.floatingPixelAction(PixelMenuIcons.Id.TOWER, "무한의 탑",
                curTower + "층", 0xff7b5ec4, SURFACE, false,
                v -> EpicRpgDialogs.showInfiniteTower(this, ui, privateDialogs, this::refresh)), 2);
        ui.weight(endgameRow, ui.floatingPixelAction(PixelMenuIcons.Id.RUSH, "보스 러시",
                bestRush > 0 ? (bestRush + "처치") : "60초", DANGER, SURFACE, true,
                v -> EpicRpgDialogs.showBossRush(this, ui, privateDialogs, this::refresh)), 2);
        ui.weight(endgameRow, ui.floatingPixelAction(PixelMenuIcons.Id.AWAKEN, "★6 각성",
                awkCnt + "마리", GOLD, BRAND_DARK, awkCnt > 0,
                v -> openShopCategory(ShopTab.FORGE)), 2);
        ui.add(content, endgameRow, 10);

        // 🌈 풀스크린 신화 가챠 소환 배너 (미묘한 전설 전조 + 역전 승급 10연차!)
        int gachaLv = GachaEngine.summonLevel(this);
        int gachaPity = GachaEngine.pityCounter(this);
        LinearLayout gachaBar = ui.row();
        gachaBar.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
        gachaBar.setBackground(ui.softGameRipple(0xff1b1738, 0xff0d0b1f, 16));
        ui.weight(gachaBar, ui.text("★ 신화 가챠 소환 · Lv." + gachaLv + " (천장 " + gachaPity + "/" + GachaEngine.PITY_LIMIT + ")",
                12.5f, 0xffffe56b, true), 0);
        gachaBar.addView(ui.gamePill("풀스크린 뽑기 ›", 0xff7b42d6, SURFACE));
        gachaBar.setOnClickListener(v -> openShopCategory(ShopTab.GACHA));
        ui.add(content, gachaBar, 8);

        // ⑤ 실시간 날씨·시간대 연동 히든 보스 즉시 소환 배너!
        EpicRpgEngine.HiddenBossDef hiddenBoss = EpicRpgEngine.activeHiddenBoss(
                java.time.LocalTime.now(), WorldAdventureEngine.checkInStreak(this));
        LinearLayout hbBar = ui.row();
        hbBar.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12));
        hbBar.setBackground(ui.softGameRipple(0xff2b1420, 0xff14090e, 16));
        ui.weight(hbBar, ui.text(hiddenBoss.triggerLabel() + " · " + hiddenBoss.name(), 12.5f, GOLD, true), 0);
        hbBar.addView(ui.gamePill("강림 소환 ›", DANGER, SURFACE));
        hbBar.setOnClickListener(v -> {
            SsmHaptics.confirm(v);
            open(Page.HOME);
            if (persistentScene != null) persistentScene.post(() -> persistentScene.summonHiddenBossNow());
        });
        ui.add(content, hbBar, 8);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 3. 개방형 픽셀 보물 상자 진열 선반!
        ui.add(content, ui.sectionRibbon("미션 보상 상자", "", 0, 0), 14);
        List<SsmGameEngine.MissionStatus> missions = SsmGameEngine.evaluateMissions(this, snapshot, terrain, today);
        LinearLayout chestRow = null;
        for (int mi = 0; mi < missions.size(); mi++) {
            if (mi % 2 == 0) {
                chestRow = ui.row();
                ui.add(content, chestRow, 10);
            }
            SsmGameEngine.MissionStatus m = missions.get(mi);
            boolean ready = m.completed() && !m.claimed();
            PixelMenuIcons.Id cid = m.claimed() ? PixelMenuIcons.Id.CHEST_OPEN
                    : (ready ? PixelMenuIcons.Id.CHEST : PixelMenuIcons.Id.CHEST_LOCK);
            String badge = m.claimed() ? "완료" : (ready ? ("+" + m.coinReward() + "● 열기") : ("+" + m.coinReward() + "●"));
            LinearLayout cAction = ui.floatingPixelAction(cid, m.title(), badge,
                    ready ? GOLD : (m.claimed() ? LIME_SOFT : SOFT),
                    BRAND_DARK, ready,
                    v -> {
                        if (ready) {
                            RewardChestDialog.show(this, ui, privateDialogs, m, this::refresh);
                        } else {
                            Toast.makeText(this, m.detail(), Toast.LENGTH_SHORT).show();
                        }
                    });
            ui.weight(chestRow, cAction, mi % 2 == 0 ? 0 : 8);
            if (mi % 2 == 1 || mi == missions.size() - 1) {
                if (mi == missions.size() - 1 && missions.size() % 2 == 1) {
                    ui.weight(chestRow, new View(this), 8);
                }
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }
    }

    /** 🎮 모험 > 미니게임 탭: 실시간 12시간 주식 그래프 터미널 + 네모 박스 없는 대형 픽셀 아케이드 머신 3종! */
    private void renderAdventureMinigames(SsmGameEngine.PlayerProfile profile, TerrainEngine.TerrainProfile terrain) {
        long nowMs = System.currentTimeMillis();
        LocalDate today = LocalDate.now();
        java.time.LocalTime nowT = java.time.LocalTime.now();
        int curHr = nowT.getHour();
        int remMin = DopamineEngine.minutesUntilNextMarketRefresh(nowT);
        java.util.Set<String> placedCamp = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
        float coinMult = AddictiveGameEngine.totalCoinMultiplier(profile, placedCamp);

        // 1. 실시간 라이브 12시간 주식 그래프 터미널 (탭하면 바로 거래!)
        List<DopamineEngine.StockQuote> quotes = DopamineEngine.loadMarketQuotes(this, today, nowT);
        int hotIdx = 0;
        int bestAbs = -1;
        for (int i = 0; i < quotes.size(); i++) {
            int abs = Math.abs(quotes.get(i).pctChange());
            if (abs > bestAbs) { bestAbs = abs; hotIdx = i; }
        }
        DopamineEngine.StockQuote hotQ = quotes.get(hotIdx);

        LinearLayout stockHeader = ui.sectionRibbon("알뜰 주식시장 · 10분 갱신",
                String.format(Locale.KOREA, "%02d시 · %d분 후", curHr, remMin), BRAND_DARK, GOLD);
        ui.add(content, stockHeader, 10);

        StockChartView liveChart = new StockChartView(this, false);
        String hotHeader = String.format(Locale.KOREA, "%s  %d● (%s%d%%) · 탭해서 거래 ›",
                hotQ.def().name(), hotQ.currentPrice(),
                hotQ.pctChange() >= 0 ? "+" : "", hotQ.pctChange());
        liveChart.setMarketData(DopamineEngine.recentMarketPrices(hotQ.def(), hotIdx, today, nowT, 73),
                hotQ.def().basePrice(), hotQ.ownedQty() > 0 ? hotQ.avgBuyPrice() : 0, nowT.getHour()*60+nowT.getMinute()/10*10, hotHeader);
        liveChart.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            DopamineDialogs.showStockMarket(this, ui, this::refresh);
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, ui.dp(146));
        clp.topMargin = ui.dp(6);
        content.addView(liveChart, clp);

        // 4개 종목 실시간 시세 한눈에 보기 (큰 12sp!)
        LinearLayout tickerRow = ui.row();
        for (int i = 0; i < quotes.size(); i++) {
            if(i>0&&i%4==0){ui.add(content,tickerRow,4);tickerRow=ui.row();}
            DopamineEngine.StockQuote q = quotes.get(i);
            boolean up = q.pctChange() >= 0;
            TextView pill = ui.text(q.def().name().substring(0, Math.min(2, q.def().name().length()))
                    + " " + q.currentPrice() + "●", 12f, up ? 0xffd93848 : 0xff2574c4, true);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));
            pill.setOnClickListener(v -> DopamineDialogs.showStockMarket(this, ui, this::refresh));
            ui.weight(tickerRow, pill, i % 4 == 0 ? 0 : 4);
        }
        ui.add(content, tickerRow, 4);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 2. 네모 박스 0%! 3대 픽셀 아케이드 머신 (60dp 초대형 픽셀 스프라이트 + 14.5sp 굵은 이름!)
        int pity = DopamineEngine.gachaPityCount(this);
        int fishTickets = AddictiveGameEngine.availableFishingTickets(this, today);
        DopamineEngine.ActiveExpedition curExp = DopamineEngine.loadExpedition(this);
        boolean expReady = curExp.ready(nowMs);
        String expBadge = curExp.active()
                ? (expReady ? "보상!" : (curExp.remainMinutes(nowMs) + "분"))
                : "3마리";

        int gLv = GachaEngine.summonLevel(this);
        int gPity = GachaEngine.pityCounter(this);
        LinearLayout arcadeRow = ui.row();
        ui.weight(arcadeRow, ui.floatingPixelAction(PixelMenuIcons.Id.GACHA, "신화 가챠",
                "Lv." + gLv + " " + gPity + "/50", GOLD, BRAND_DARK, gPity >= 40,
                v -> GachaDialog.show(this, ui, () -> {
                    if (persistentScene != null) persistentScene.refreshCombatState();
                    refresh();
                })), 0);
        ui.weight(arcadeRow, ui.floatingPixelAction(PixelMenuIcons.Id.FISHING, "달빛 낚시",
                fishTickets + "장", fishTickets > 0 ? 0xff3b8cc4 : SOFT,
                fishTickets > 0 ? SURFACE : BRAND_DARK, fishTickets > 0,
                v -> showFishingDialog(profile, coinMult)), 4);
        ui.weight(arcadeRow, ui.floatingPixelAction(PixelMenuIcons.Id.ISLAND, "보물섬 원정",
                expBadge, expReady ? GOLD : LIME_SOFT, BRAND_DARK, expReady,
                v -> DopamineDialogs.showExpedition(this, ui, profile, placedCamp, this::refresh)), 4);
        ui.add(content, arcadeRow, 18);
        ui.add(content, ui.woodShelfPlank(), 0);
    }

    /** 2×2 게임 오브젝트 타일 공통 빌더 */
    private LinearLayout buildGameLauncherTile(String emoji, String title, String badgeText, String desc,
                                               int fill, int stroke, int shadow, View.OnClickListener onClick) {
        LinearLayout tile = ui.gameTile(fill, stroke, shadow, 13);
        LinearLayout top = ui.row();
        TextView ico = ui.text(emoji, 20, INK, false);
        ico.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        top.addView(ico);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(ui.gameBadge(badgeText, SURFACE, BRAND_DARK, LINE));
        tile.addView(top);
        ui.add(tile, ui.text(title, 14, BRAND_DARK, true), 8);
        ui.add(tile, ui.text(desc, 11, MUTED, false), 2);
        tile.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            onClick.onClick(v);
        });
        return tile;
    }

    /** 📖 모험 > 도감 탭: 네모 박스 0%! 플로팅 몬스터/트로피 픽셀 아이콘 · 원목 진열 선반 위 동물 갤러리 + 큰 글씨! */
    private void renderAdventureDex(SsmGameEngine.PlayerProfile profile) {
        java.util.Set<String> discovered = AdventureDex.discoveredIds(this);
        int animalFoundTotal = 0;
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) {
            if (discovered.contains(sp.dexId())) animalFoundTotal++;
        }
        int foundCount = 0;
        int worldFeatureTotal = 0;
        for (AdventureDex.Entry e : AdventureDex.CATALOG) {
            if ("동물".equals(e.group())) continue;
            worldFeatureTotal++;
            if (discovered.contains(e.id())) foundCount++;
        }
        int shinyTotal = AddictiveGameEngine.shinyCount(this);
        DopamineEngine.evaluateAutoTrophies(this, profile, animalFoundTotal);
        java.util.Set<String> uTrophies = DopamineEngine.unlockedTrophies(this);
        java.util.Set<String> cTrophies = DopamineEngine.claimedTrophies(this);
        int unclaimedTrophies = Math.max(0, uTrophies.size() - cTrophies.size());
        final int trophyAniCount = animalFoundTotal;

        // 1. 상단 2열 개방형 빅 픽셀 쇼케이스: [천년수 고목왕 몬스터 도감] + [황금 트로피] (네모 박스 없음!)
        LinearLayout topHeroRow = ui.row();
        ui.weight(topHeroRow, ui.floatingSpriteAction(MonsterSprites.boss(1, 0), 66, 66,
                "몬스터 도감", "50종", BRAND_DARK, GOLD, false,
                v -> MonsterBestiaryDialog.show(this, ui, privateDialogs)), 0);
        ui.weight(topHeroRow, ui.floatingPixelAction(PixelMenuIcons.Id.TROPHY, "황금 트로피",
                unclaimedTrophies > 0 ? ("+" + unclaimedTrophies) : (uTrophies.size() + "/" + DopamineEngine.TROPHIES.size()),
                unclaimedTrophies > 0 ? BRAND : GOLD, unclaimedTrophies > 0 ? SURFACE : BRAND_DARK, unclaimedTrophies > 0,
                v -> DopamineDialogs.showTrophies(this, ui, profile, trophyAniCount, this::refresh)), 8);
        ui.add(content, topHeroRow, 12);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 2. 전설의 성수 원목 선반 (네모 박스 없이 빛나는 성수 스프라이트 직접 진열!)
        int mythicFound = 0;
        for (AnimalCatalog.Species ms : AnimalCatalog.configuredLegends()) {
            if (discovered.contains(ms.dexId())) mythicFound++;
        }
        AnimalCatalog.Species activePartner = WorldAdventureEngine.selectedPartner(this);
        ui.add(content, ui.sectionRibbon("전설의 성수 · 치유 기린",
                mythicFound + "/" + AnimalCatalog.configuredLegends().size(), BRAND_DARK, GOLD), 14);

        LinearLayout mythRow = null;
        for (int mi = 0; mi < AnimalCatalog.configuredLegends().size(); mi++) {
            if (mi % 4 == 0) {
                mythRow = ui.row();
                ui.add(content, mythRow, 10);
            }
            AnimalCatalog.Species ms = AnimalCatalog.configuredLegends().get(mi);
            boolean mFound = discovered.contains(ms.dexId());
            boolean mPartner = activePartner != null && activePartner.id().equals(ms.id());
            android.graphics.Bitmap mRaw = mFound ? AnimalCatalog.sprite(ms, 0, false) : AnimalCatalog.silhouette(ms);
            LinearLayout mItem = ui.floatingSpriteAction(mRaw, 64, 56,
                    mFound ? ms.name() : "???",
                    mPartner ? "★동행" : (mFound ? "전설" : ""),
                    mPartner ? BRAND : GOLD, mPartner ? SURFACE : BRAND_DARK, mPartner || mFound,
                    v -> {
                        if (!mFound) {
                            Toast.makeText(this, LegendaryHealer.isHealer(ms)
                                    ? "첫 5웨이브 중간보스 격파 시 합류해요!" : "황금 알·황금 츄르·피버에서 강림해요!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (mPartner) {
                            WorldAdventureEngine.setSelectedPartner(this, "");
                            IdleDefenseEngine.setSquadSlot(this, 0, "");
                            if (persistentScene != null) persistentScene.refreshCombatState();
                            Toast.makeText(this, ms.name() + " 전투 동행 해제", Toast.LENGTH_SHORT).show();
                        } else {
                            WorldAdventureEngine.setSelectedPartner(this, ms.id());
                            IdleDefenseEngine.setSquadSlot(this, 0, ms.id());
                            if (persistentScene != null) persistentScene.refreshCombatState();
                            Toast.makeText(this, ms.name() + " 전투 동행 배치!", Toast.LENGTH_SHORT).show();
                        }
                        renderPage();
                    });
            ui.weight(mythRow, mItem, mi % 4 == 0 ? 0 : 2);
            if (mi % 4 == 3 || mi == AnimalCatalog.configuredLegends().size() - 1) {
                int rem = (4 - ((mi + 1) % 4)) % 4;
                for (int r = 0; r < rem; r++) ui.weight(mythRow, new View(this), 2);
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }

        // 3. 포켓몬 도감 스타일 연속 동물 도감 (#001 ~ #200, W1~W10 구분 제거 · 가로 4열 대형 스프라이트!)
        ui.add(content, ui.sectionRibbon("숲속 동물 도감",
                String.format(Locale.KOREA, "%d/%d · ✨%d", animalFoundTotal, AnimalCatalog.regular().size(), shinyTotal),
                GOLD, BRAND_DARK), 16);

        // 포켓몬 도감식 심플 필터 탭 (전체 200 / 발견만 / 반짝이)
        String[] dexTabs = {"전체 " + AnimalCatalog.regular().size(), "발견 " + animalFoundTotal, "✨ 반짝이 " + shinyTotal};
        LinearLayout filterBar = ui.row();
        for (int fi = 0; fi < dexTabs.length; fi++) {
            final int mode = fi;
            boolean sel = dexFilterMode == fi;
            LinearLayout tab = ui.column();
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(4));
            tab.addView(ui.text(dexTabs[fi], 12.5f, sel ? BRAND : BRAND_DARK, true));
            View ul = new View(this);
            ul.setBackground(ui.shape(sel ? BRAND : 0x00000000, 99, 0));
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ui.dp(40), ui.dp(3));
            ulp.topMargin = ui.dp(3);
            tab.addView(ul, ulp);
            tab.setOnClickListener(v -> {
                if (dexFilterMode == mode) return;
                SsmHaptics.tick(v);
                dexFilterMode = mode;
                renderPage();
            });
            ui.weight(filterBar, tab, 0);
        }
        ui.add(content, filterBar, 6);

        if (activePartner != null) {
            ui.add(content, ui.text("★ 현재 동행 중: " + activePartner.name(), 13f, BRAND, true), 4);
        }

        List<Integer> displayIndices = new java.util.ArrayList<>();
        for (int i = 0; i < AnimalCatalog.regular().size(); i++) {
            AnimalCatalog.Species sp = AnimalCatalog.regular().get(i);
            boolean found = discovered.contains(sp.dexId());
            boolean shinyFound = AddictiveGameEngine.isShinyFound(this, sp.id());
            if (dexFilterMode == 1 && !found) continue;
            if (dexFilterMode == 2 && !shinyFound) continue;
            displayIndices.add(i);
        }

        if (displayIndices.isEmpty()) {
            TextView emptyDex = ui.text(dexFilterMode == 2
                    ? "아직 발견한 반짝이 동물이 없어요. 모험과 절약 알에서 만나보세요!"
                    : "아직 발견한 동물이 없어요. 홈 산행에서 숲속 친구들을 만나보세요!", 13f, MUTED, false);
            emptyDex.setGravity(Gravity.CENTER);
            emptyDex.setPadding(ui.dp(12), ui.dp(24), ui.dp(12), ui.dp(24));
            ui.add(content, emptyDex, 8);
        } else {
            LinearLayout aniRow = null;
            for (int pos = 0; pos < displayIndices.size(); pos++) {
                if (pos % 4 == 0) {
                    aniRow = ui.row();
                    ui.add(content, aniRow, 8);
                }
                int dexIdx = displayIndices.get(pos);
                AnimalCatalog.Species sp = AnimalCatalog.regular().get(dexIdx);
                boolean found = discovered.contains(sp.dexId());
                boolean shinyFound = AddictiveGameEngine.isShinyFound(this, sp.id());
                boolean isPartner = IdleDefenseEngine.squadIds(this).contains(sp.id());
                AnimalCatalog.Rarity rar = sp.rarity();
                String dexNo = String.format(Locale.KOREA, "#%03d", dexIdx + 1);

                android.graphics.Bitmap rawBmp = found ? AnimalCatalog.sprite(sp, 0, shinyFound) : AnimalCatalog.silhouette(sp);
                LinearLayout item = ui.floatingSpriteAction(rawBmp, 68, 60,
                        found ? sp.name() : dexNo,
                        isPartner ? "★동행" : (found ? dexNo : ""),
                        isPartner ? BRAND : (found ? rar.color : SOFT),
                        SURFACE, isPartner || shinyFound,
                        v -> {
                            if (!found) {
                                Toast.makeText(this, dexNo + " 미발견 동물 · 모험을 탐험해 만나보세요!", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            if (isPartner) {
                                WorldAdventureEngine.setSelectedPartner(this, "");
                                IdleDefenseEngine.setSquadSlot(this, 0, "");
                                if (persistentScene != null) persistentScene.refreshCombatState();
                                Toast.makeText(this, sp.name() + " 전투 동행 해제", Toast.LENGTH_SHORT).show();
                            } else {
                                WorldAdventureEngine.setSelectedPartner(this, sp.id());
                                IdleDefenseEngine.setSquadSlot(this, 0, sp.id());
                                if (persistentScene != null) persistentScene.refreshCombatState();
                                IdleDefenseEngine.AnimalTrait tr = IdleDefenseEngine.traitOf(this, sp.id());
                                Toast.makeText(this, dexNo + " [" + tr.label + "] " + sp.name() + " 전투 동행 배치!", Toast.LENGTH_SHORT).show();
                            }
                            renderPage();
                        });
                ui.weight(aniRow, item, pos % 4 == 0 ? 0 : 2);
                if (pos % 4 == 3 || pos == displayIndices.size() - 1) {
                    int rem = (4 - ((pos + 1) % 4)) % 4;
                    for (int r = 0; r < rem; r++) ui.weight(aniRow, new View(this), 2);
                    ui.add(content, ui.woodShelfPlank(), 0);
                }
            }
        }

        // 4. 마일스톤 픽셀 보물상자 선반
        ui.add(content, ui.sectionRibbon("도감 마일스톤 보상", "", 0, 0), 16);
        LinearLayout msRow = ui.row();
        for (int mi = 0; mi < WorldAdventureEngine.DEX_MILESTONES.size(); mi++) {
            WorldAdventureEngine.DexMilestone ms = WorldAdventureEngine.DEX_MILESTONES.get(mi);
            boolean reached = animalFoundTotal >= ms.requiredAnimals();
            boolean claimed = WorldAdventureEngine.isMilestoneClaimed(this, ms.requiredAnimals());
            final int foundSnap = animalFoundTotal;
            PixelMenuIcons.Id cid = claimed ? PixelMenuIcons.Id.CHEST_OPEN
                    : (reached ? PixelMenuIcons.Id.CHEST : PixelMenuIcons.Id.CHEST_LOCK);
            LinearLayout mCell = ui.floatingSpriteAction(PixelMenuIcons.get(cid), 38, 38,
                    ms.requiredAnimals() + "종", "", 0, 0, reached && !claimed,
                    v -> {
                        if (claimed) {
                            Toast.makeText(this, ms.label() + " 수령 완료!", Toast.LENGTH_SHORT).show();
                        } else if (reached) {
                            runOperation(() -> WorldAdventureEngine.claimDexMilestone(this, ms, foundSnap),
                                    ms.label() + " 보상 수령!");
                        } else {
                            Toast.makeText(this, ms.requiredAnimals() + "종 달성 시 +" + ms.coinReward() + "●", Toast.LENGTH_SHORT).show();
                        }
                    });
            ui.weight(msRow, mCell, 0);
        }
        ui.add(content, msRow, 8);
        ui.add(content, ui.woodShelfPlank(), 0);

        // 5. 탐험 구역 · 희귀 현상 칩 (큰 12.5sp!)
        ui.add(content, ui.sectionRibbon("탐험 구역 · 희귀 현상",
                foundCount + "/" + worldFeatureTotal, LIME_SOFT, BRAND_DARK), 16);
        LinearLayout areaRow = null;
        int col = 0;
        for (AdventureDex.Entry entry : AdventureDex.CATALOG) {
            if ("동물".equals(entry.group())) continue;
            if (col % 3 == 0) {
                areaRow = ui.row();
                ui.add(content, areaRow, 6);
            }
            boolean found = discovered.contains(entry.id());
            TextView chip = ui.text(found ? "✓ " + entry.label() : "???", 12.5f, found ? BRAND_DARK : MUTED, found);
            chip.setGravity(Gravity.CENTER);
            chip.setMaxLines(1);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chip.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));
            ui.weight(areaRow, chip, col % 3 == 0 ? 0 : 4);
            col++;
        }
        while (areaRow != null && col % 3 != 0) {
            ui.weight(areaRow, new View(this), 4);
            col++;
        }
    }

    /** 🛒 하단 상점 탭: 모든 구매 가능 물건(가챠·무기·유물·마을·포션·간식·꾸미기·스킨)을 한곳에 통합! */
    private void openShopCategory(ShopTab category) {
        shopTab = category;
        open(Page.SHOP);
    }

    private void renderShop() {
        SsmGameEngine.PlayerProfile profile = snapshot != null && snapshot.profile != null
                ? snapshot.profile : SsmGameEngine.loadProfile(this);
        String activeSkinId = DopamineEngine.selectedSkinId(this);

        // 1. 상단 코인 잔액 & 상점 배너
        LinearLayout top = ui.row();
        top.addView(ui.gamePill("● " + profile.coinBalance() + " 코인", GOLD, BRAND_DARK));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(ui.gamePill("포션 " + IdleDefenseEngine.potionCount(this) + "/" + IdleDefenseEngine.MAX_POTIONS,
                LIME_SOFT, BRAND_DARK));
        ui.add(content, top, 8);

        // 2. 카테고리 필터 칩 (가로 스크롤)
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = ui.row();
        for (ShopTab t : ShopTab.values()) {
            boolean sel = (shopTab == t);
            TextView chip = ui.pixelLabel(t.label, 11f, sel ? SURFACE : BRAND_DARK);
            chip.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(7));
            chip.setBackground(sel
                    ? ui.bevelRipple(BRAND, 99, BRAND_DARK, 0xff8a300d)
                    : ui.bevelRipple(SOFT, 99, LINE, 0xffd7c7ad));
            chip.setOnClickListener(v -> {
                SsmHaptics.tick(v);
                shopTab = t;
                renderPage();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.setMarginEnd(ui.dp(6));
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        ui.add(content, chipScroll, 10);

        // 3. 가챠 · 뽑기 섹션
        if (shopTab == ShopTab.ALL || shopTab == ShopTab.GACHA) {
            ui.add(content, ui.sectionRibbon("소환 · 뽑기 (성급 조각)", "가챠 전용", GOLD, BRAND_DARK), 12);
            LinearLayout gRow = ui.row();
            ui.weight(gRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.GACHA), 52, 52,
                    "신화 동물 소환", "●" + GachaEngine.SINGLE_COST + " / 10연 ●" + GachaEngine.TEN_COST,
                    GOLD, BRAND_DARK, true, v -> {
                        SsmHaptics.confirm(v);
                        GachaDialog.show(this, ui, () -> {
                            refreshRelicCircuit();
                            refresh();
                        });
                    }), 0);
            ui.weight(gRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.EGG), 52, 52,
                    "황금 캡슐 뽑기", "●" + DopamineEngine.GACHA_COST,
                    BRAND, SURFACE, false, v -> {
                        SsmHaptics.confirm(v);
                        DopamineDialogs.showGacha(this, ui, this::refresh);
                    }), 6);
            ui.add(content, gRow, 8);
        }

        // 4. 대장간 무기 · 유물 · 각성 섹션
        if (shopTab == ShopTab.ALL || shopTab == ShopTab.FORGE) {
            ui.add(content, ui.sectionRibbon("대장간 무기 · 유물 · 성급", "장비 강화", LIME_SOFT, BRAND_DARK), 14);
            LinearLayout fRow = ui.row();
            ui.weight(fRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.SWORD), 48, 48,
                    "주인공 대장간", "무기 8종·제련", BRAND, SURFACE, false, v -> {
                        SsmHaptics.tick(v);
                        EpicRpgDialogs.showBlacksmith(this, ui, privateDialogs, () -> {
                            refreshRelicCircuit();
                            refresh();
                        });
                    }), 0);
            ui.weight(fRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.RELIC), 48, 48,
                    "유물 제작·강화", "3슬롯 공명", GOLD, BRAND_DARK, false, v -> {
                        SsmHaptics.tick(v);
                        AdventureMomentsDialogs.showCircuit(this, ui, privateDialogs, () -> {
                            refreshRelicCircuit();
                            refresh();
                        });
                    }), 4);
            ui.weight(fRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.AWAKEN), 48, 48,
                    "★6 성급 각성소", "가챠 조각 전용", LIME_SOFT, BRAND_DARK, false, v -> {
                        SsmHaptics.tick(v);
                        EpicRpgDialogs.showAwakening(this, ui, privateDialogs, () -> {
                            refreshRelicCircuit();
                            refresh();
                        });
                    }), 4);
            ui.add(content, fRow, 8);
        }

        // 5. 마을 시설 · 소모품 섹션
        if (shopTab == ShopTab.ALL || shopTab == ShopTab.SUPPLIES) {
            ui.add(content, ui.sectionRibbon("마을 시설 · 전투 소모품", "생활·보급", SOFT, BRAND_DARK), 14);
            LinearLayout sRow = ui.row();
            ui.weight(sRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.POTION), 46, 46,
                    "회복 포션 +1", "●" + IdleDefenseEngine.POTION_BREW_COST,
                    profile.coinBalance() >= IdleDefenseEngine.POTION_BREW_COST ? BRAND : SOFT,
                    profile.coinBalance() >= IdleDefenseEngine.POTION_BREW_COST ? SURFACE : BRAND_DARK,
                    false, v -> {
                        if (IdleDefenseEngine.potionCount(this) >= IdleDefenseEngine.MAX_POTIONS) {
                            Toast.makeText(this, "포션이 이미 최대치(" + IdleDefenseEngine.MAX_POTIONS + "개)예요!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (IdleDefenseEngine.brewPotionWithCoins(this)) {
                            SsmHaptics.confirm(v);
                            AdventureDex.playSfx(this, "treasure");
                            Toast.makeText(this, "회복 포션 +1 구매 완료!", Toast.LENGTH_SHORT).show();
                            refresh();
                        } else {
                            Toast.makeText(this, "코인이 부족해요 (●" + IdleDefenseEngine.POTION_BREW_COST + " 필요)", Toast.LENGTH_SHORT).show();
                        }
                    }), 0);
            java.util.Set<String> shopPlaced = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
            AddictiveGameEngine.CampTier shopCampTier = AddictiveGameEngine.campTierForOwnedCount(
                    AddictiveGameEngine.ownedCampItemCount(profile.ownedItems()));
            float shopCampBonus = AddictiveGameEngine.totalCampRewardMultiplier(profile, shopPlaced);
            int shopMaxWorld = 0;
            for (int wi = 0; wi < SsmGameEngine.WORLDS.size(); wi++) {
                if (IdleDefenseEngine.isStageUnlocked(this, wi, profile.level())) shopMaxWorld = wi;
            }
            final int shopMaxWorldSnap = shopMaxWorld;
            long shopBudget = LedgerPreferences.readBudget(this, month.toString());
            long shopMonthExpense = snapshot != null ? snapshot.expense : 0L;
            long shopTodayExpense = snapshot != null
                    ? TerrainEngine.build(month, snapshot.days, shopBudget, readFixedBudget(), LocalDate.now()).metrics().todayExpense()
                    : 0L;
            ui.weight(sRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.TREAT), 46, 46,
                    "쉼터 간식 4종", "●200~1400", GOLD, BRAND_DARK, false, v -> {
                        SsmHaptics.tick(v);
                        showTreatDialog(profile, shopCampTier, shopCampBonus, shopPlaced, shopMaxWorldSnap);
                    }), 4);
            ui.weight(sRow, ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.HARVEST), 46, 46,
                    "방치 마을 시설", "시설·자동화", LIME_SOFT, BRAND_DARK, false, v -> {
                        SsmHaptics.tick(v);
                        showIdleVillageDialog(profile, shopTodayExpense, shopMonthExpense, shopBudget);
                    }), 4);
            ui.add(content, sRow, 8);
        }

        // 6. 꾸미기 장비 & 캠핑 소품 섹션 (19종)
        if (shopTab == ShopTab.ALL || shopTab == ShopTab.GEAR) {
            ui.add(content, ui.sectionRibbon("꾸미기 장비 · 캠핑 소품", "19종", LIME_SOFT, BRAND_DARK), 14);
            List<SsmGameEngine.ShopItem> wearables = new java.util.ArrayList<>();
            for (SsmGameEngine.ShopItem item : SsmGameEngine.SHOP) {
                if (!SsmGameEngine.SLOT_CAMP.equals(item.slot())) wearables.add(item);
            }
            LinearLayout gRow = null;
            for (int i = 0; i < wearables.size(); i++) {
                if (i % 3 == 0) {
                    gRow = ui.row();
                    ui.add(content, gRow, 10);
                }
                SsmGameEngine.ShopItem item = wearables.get(i);
                boolean owned = profile.ownedItems().contains(item.id());
                boolean equipped = isWearableEquipped(profile, item);
                boolean canAfford = profile.coinBalance() >= item.price();
                android.graphics.Bitmap preBmp = PixelCatSprites.cat(
                        PixelCatSprites.Pose.IDLE_0,
                        SsmGameEngine.SLOT_HAT.equals(item.slot()) ? item.id() : "",
                        SsmGameEngine.SLOT_SCARF.equals(item.slot()) ? item.id() : "",
                        SsmGameEngine.SLOT_PACK.equals(item.slot()) ? item.id() : "",
                        activeSkinId);
                String badge = equipped ? "착용중" : (owned ? "보유·착용" : ("●" + item.price()));
                int bFill = equipped ? DANGER : (owned ? BRAND : (canAfford ? GOLD : SOFT));
                int bCol = (equipped || owned) ? SURFACE : BRAND_DARK;
                ui.weight(gRow, ui.floatingSpriteAction(preBmp, 64, 54, item.name(), badge, bFill, bCol, equipped, v -> {
                    if (equipped) {
                        runOperation(() -> SsmGameEngine.unequipSlot(this, item.slot()), item.name() + " 탈착!");
                    } else if (owned) {
                        SsmHaptics.confirm(v);
                        runOperation(() -> SsmGameEngine.equipItem(this, item.id()), item.name() + " 착용!");
                    } else {
                        if (!canAfford) {
                            Toast.makeText(this, "코인이 부족해요 (●" + item.price() + " 필요)", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        SsmHaptics.confirm(v);
                        runOperation(() -> {
                            if (!SsmGameEngine.purchaseItem(this, item.id())) {
                                throw new IllegalStateException("구매할 수 없거나 이미 보유 중입니다.");
                            }
                        }, item.name() + " 구매 & 착용!");
                    }
                }), i % 3 == 0 ? 0 : 4);
                if (i % 3 == 2 || i == wearables.size() - 1) {
                    int rem = (3 - ((i + 1) % 3)) % 3;
                    for (int r = 0; r < rem; r++) ui.weight(gRow, new View(this), 4);
                }
            }
            java.util.Set<String> placedCamp = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
            renderWardrobeCampSection(profile, WorldAdventureEngine.pickCampVisitors(this), placedCamp);
        }

        // 7. 외형 스킨 20종 섹션
        if (shopTab == ShopTab.ALL || shopTab == ShopTab.SKINS) {
            ui.add(content, ui.sectionRibbon("외형 스킨 컬렉션", "20종", GOLD, BRAND_DARK), 14);
            renderWardrobeSkinsSection(profile);
        }
    }

    /** 🎒 모험 > 꾸미기 탭: 개방형 RPG 페이퍼돌 스테이지 + 커스텀 픽셀 필터 + 원목 장비 진열 선반 (네모 박스 0%!) */
    private void renderAdventureWardrobe(SsmGameEngine.PlayerProfile profile) {
        List<AnimalCatalog.Species> campVisitors = WorldAdventureEngine.pickCampVisitors(this);
        java.util.Set<String> placedCamp = WorldAdventureEngine.placedCampItems(this, profile.ownedItems());
        String activeSkinId = DopamineEngine.selectedSkinId(this);
        List<AddictiveGameEngine.SetSynergy> activeSyns = AddictiveGameEngine.activeSynergies(profile, placedCamp);
        IdleDefenseEngine.EquipmentStats totalEqStats = IdleDefenseEngine.computeEquipmentStats(profile);

        // 1. 상단 코인 / 시너지 / 전체 탈착 플로팅 바
        LinearLayout frTop = ui.row();
        frTop.addView(ui.gamePill("● " + profile.coinBalance() + " 코인", GOLD, BRAND_DARK));
        frTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView synPill = ui.gamePill("시너지 " + activeSyns.size() + "/" + AddictiveGameEngine.SYNERGIES.size(),
                activeSyns.isEmpty() ? SOFT : LIME_SOFT, BRAND_DARK);
        synPill.setOnClickListener(v -> { SsmHaptics.tick(v); showSynergyDialog(profile, placedCamp); });
        frTop.addView(synPill);

        boolean anyGearEquipped = (profile.equippedHat() != null && !profile.equippedHat().isEmpty())
                || (profile.equippedScarf() != null && !profile.equippedScarf().isEmpty())
                || (profile.equippedPack() != null && !profile.equippedPack().isEmpty());
        if (anyGearEquipped) {
            TextView unequipAll = ui.gamePill("전체 탈착", DANGER, SURFACE);
            unequipAll.setOnClickListener(v -> {
                SsmHaptics.tick(v);
                runOperation(() -> SsmGameEngine.unequipAllWearables(this), "장비를 모두 탈착했어요");
            });
            LinearLayout.LayoutParams ualp = new LinearLayout.LayoutParams(-2, -2);
            ualp.setMarginStart(ui.dp(6));
            frTop.addView(unequipAll, ualp);
        }
        ui.add(content, frTop, 10);

        SsmGameEngine.ShopItem hatItem = SsmGameEngine.itemById(profile.equippedHat());
        SsmGameEngine.ShopItem scarfItem = SsmGameEngine.itemById(profile.equippedScarf());
        SsmGameEngine.ShopItem packItem = SsmGameEngine.itemById(profile.equippedPack());
        boolean customSkin = !"cheese".equals(activeSkinId);

        // 2. 네모 박스 없는 개방형 RPG 페이퍼돌 피팅 스테이지! (좌: 모자/목도리 — 중앙: 초대형 냥이 — 우: 배낭/스킨)
        LinearLayout dollRow = ui.row();
        dollRow.setGravity(Gravity.CENTER);

        LinearLayout leftSlots = ui.column();
        leftSlots.addView(ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.HAT), 40, 40,
                hatItem != null ? "× 탈착" : "모자", hatItem != null ? "장착" : "", BRAND, SURFACE, hatItem != null,
                hatItem != null
                        ? v -> runOperation(() -> SsmGameEngine.unequipSlot(this, SsmGameEngine.SLOT_HAT), "모자 탈착!")
                        : v -> { wardrobeFilter = WardrobeFilter.HAT; renderPage(); }));
        leftSlots.addView(ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.SCARF), 40, 40,
                scarfItem != null ? "× 탈착" : "목도리", scarfItem != null ? "장착" : "", BRAND, SURFACE, scarfItem != null,
                scarfItem != null
                        ? v -> runOperation(() -> SsmGameEngine.unequipSlot(this, SsmGameEngine.SLOT_SCARF), "목도리 탈착!")
                        : v -> { wardrobeFilter = WardrobeFilter.SCARF; renderPage(); }));
        dollRow.addView(leftSlots, new LinearLayout.LayoutParams(ui.dp(84), -2));

        // 중앙 빛나는 원형 단상 위 초대형 치즈냥이!
        android.widget.FrameLayout catPedestal = new android.widget.FrameLayout(this);
        View glowOval = new View(this);
        android.graphics.drawable.GradientDrawable ov = new android.graphics.drawable.GradientDrawable();
        ov.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ov.setColor(0x44f8cc46);
        glowOval.setBackground(ov);
        catPedestal.addView(glowOval, new android.widget.FrameLayout.LayoutParams(
                ui.dp(132), ui.dp(34), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        ImageView catStageImg = new ImageView(this);
        android.graphics.Bitmap fullCat = PixelCatSprites.cat(
                PixelCatSprites.Pose.HAPPY_0, profile.equippedHat(), profile.equippedScarf(),
                profile.equippedPack(), activeSkinId);
        catStageImg.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(fullCat, ui.dp(124), ui.dp(104), false));
        catStageImg.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        catStageImg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        catPedestal.addView(catStageImg, new android.widget.FrameLayout.LayoutParams(
                ui.dp(128), ui.dp(108), Gravity.CENTER));
        ui.weight(dollRow, catPedestal, 0);

        LinearLayout rightSlots = ui.column();
        rightSlots.addView(ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.PACK), 40, 40,
                packItem != null ? "× 탈착" : "배낭", packItem != null ? "장착" : "", BRAND, SURFACE, packItem != null,
                packItem != null
                        ? v -> runOperation(() -> SsmGameEngine.unequipSlot(this, SsmGameEngine.SLOT_PACK), "배낭 탈착!")
                        : v -> { wardrobeFilter = WardrobeFilter.PACK; renderPage(); }));
        rightSlots.addView(ui.floatingSpriteAction(PixelMenuIcons.get(PixelMenuIcons.Id.SKIN), 40, 40,
                customSkin ? "기본으로" : "의상", customSkin ? "변신" : "", GOLD, BRAND_DARK, customSkin,
                customSkin
                        ? v -> {
                            DopamineEngine.selectSkin(this, "cheese");
                            PixelCatSprites.setActiveSkin("cheese");
                            Toast.makeText(this, "기본 알뜰 거지로 돌아왔어요", Toast.LENGTH_SHORT).show();
                            renderPage();
                        }
                        : v -> { wardrobeFilter = WardrobeFilter.SKIN; renderPage(); }));
        dollRow.addView(rightSlots, new LinearLayout.LayoutParams(ui.dp(84), -2));
        ui.add(content, dollRow, 8);

        TextView eqStatLine = ui.text(totalEqStats.isEmpty()
                ? "장비를 착용하면 공·방·HP 스탯이 올라가요!"
                : "장비 보너스 · " + totalEqStats.badgeText(), 13f, BRAND, true);
        eqStatLine.setGravity(Gravity.CENTER);
        ui.add(content, eqStatLine, 4);
        ui.add(content, ui.woodShelfPlank(), 6);

        // 3. 개방형 픽셀 아이콘 카테고리 필터 6종 (네모 박스 없이 픽셀 아이콘 + 큰 12sp 글씨 + 밑줄!)
        WardrobeFilter[] filters = WardrobeFilter.values();
        LinearLayout fRow = ui.row();
        for (WardrobeFilter wf : filters) {
            boolean sel = wardrobeFilter == wf;
            PixelMenuIcons.Id fid = switch (wf) {
                case OWNED -> PixelMenuIcons.Id.OWNED;
                case HAT -> PixelMenuIcons.Id.HAT;
                case SCARF -> PixelMenuIcons.Id.SCARF;
                case PACK -> PixelMenuIcons.Id.PACK;
                case SKIN -> PixelMenuIcons.Id.SKIN;
                case CAMP -> PixelMenuIcons.Id.CAMP_PROP;
            };
            String lbl = switch (wf) {
                case OWNED -> "보유";
                case HAT -> "모자";
                case SCARF -> "목도리";
                case PACK -> "배낭";
                case SKIN -> "의상";
                case CAMP -> "쉼터";
            };
            LinearLayout fCell = ui.column();
            fCell.setGravity(Gravity.CENTER);
            fCell.setAlpha(sel ? 1.0f : 0.60f);
            ImageView fiv = new ImageView(this);
            fiv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(PixelMenuIcons.get(fid), ui.dp(28), ui.dp(28), false));
            fCell.addView(fiv, new LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)));
            fCell.addView(ui.text(lbl, 12f, sel ? BRAND : BRAND_DARK, true));
            View bar = new View(this);
            bar.setBackground(ui.shape(sel ? BRAND : 0x00000000, 99, 0));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(3));
            blp.topMargin = ui.dp(2);
            fCell.addView(bar, blp);
            fCell.setOnClickListener(v -> {
                if (wardrobeFilter == wf) return;
                SsmHaptics.tick(v);
                wardrobeFilter = wf;
                renderPage();
            });
            ui.weight(fRow, fCell, 0);
        }
        ui.add(content, fRow, 10);

        if (wardrobeFilter == WardrobeFilter.SKIN) {
            renderWardrobeSkinsSection(profile);
            return;
        }
        if (wardrobeFilter == WardrobeFilter.CAMP) {
            renderWardrobeCampSection(profile, campVisitors, placedCamp);
            return;
        }

        java.util.List<SsmGameEngine.ShopItem> allWearables = new java.util.ArrayList<>();
        java.util.Set<String> seenIds = new java.util.LinkedHashSet<>();
        for (SsmGameEngine.ShopItem item : SsmGameEngine.REWARD_DROPS) if (seenIds.add(item.id())) allWearables.add(item);
        for (SsmGameEngine.ShopItem item : SsmGameEngine.GACHA_DROPS) if (!SsmGameEngine.SLOT_CAMP.equals(item.slot()) && seenIds.add(item.id())) allWearables.add(item);
        for (SsmGameEngine.ShopItem item : SsmGameEngine.SHOP) if (!SsmGameEngine.SLOT_CAMP.equals(item.slot()) && seenIds.add(item.id())) allWearables.add(item);

        java.util.List<SsmGameEngine.ShopItem> filtered = new java.util.ArrayList<>();
        for (SsmGameEngine.ShopItem item : allWearables) {
            boolean owned = profile.ownedItems().contains(item.id());
            boolean match = switch (wardrobeFilter) {
                case OWNED -> owned;
                case HAT -> SsmGameEngine.SLOT_HAT.equals(item.slot());
                case SCARF -> SsmGameEngine.SLOT_SCARF.equals(item.slot());
                case PACK -> SsmGameEngine.SLOT_PACK.equals(item.slot());
                default -> false;
            };
            if (match && owned) filtered.add(item);
        }
        filtered.sort((a, b) -> {
            boolean aEq = isWearableEquipped(profile, a);
            boolean bEq = isWearableEquipped(profile, b);
            if (aEq != bEq) return aEq ? -1 : 1;
            boolean aOwn = profile.ownedItems().contains(a.id());
            boolean bOwn = profile.ownedItems().contains(b.id());
            if (aOwn != bOwn) return aOwn ? -1 : 1;
            return Integer.compare(a.price(), b.price());
        });

        if (filtered.isEmpty()) {
            ui.add(content, ui.floatingPixelAction(PixelMenuIcons.Id.HAT, "모자 구경하기", "비어있음",
                    LIME_SOFT, BRAND_DARK, false, v -> { wardrobeFilter = WardrobeFilter.HAT; renderPage(); }), 16);
            return;
        }

        // 4. 네모 박스 0%! 가로 3열 장비 픽셀 프리뷰!
        LinearLayout gridRow = null;
        for (int ii = 0; ii < filtered.size(); ii++) {
            if (ii % 3 == 0) {
                gridRow = ui.row();
                ui.add(content, gridRow, 10);
            }
            SsmGameEngine.ShopItem item = filtered.get(ii);
            boolean owned = profile.ownedItems().contains(item.id());
            boolean equipped = isWearableEquipped(profile, item);
            boolean canAfford = profile.coinBalance() >= item.price();

            android.graphics.Bitmap preBmp = PixelCatSprites.cat(
                    PixelCatSprites.Pose.IDLE_0,
                    SsmGameEngine.SLOT_HAT.equals(item.slot()) ? item.id() : "",
                    SsmGameEngine.SLOT_SCARF.equals(item.slot()) ? item.id() : "",
                    SsmGameEngine.SLOT_PACK.equals(item.slot()) ? item.id() : "",
                    activeSkinId);
            String badge = equipped ? "착용중"
                    : (owned ? "착용" : (item.price() > 0 ? ("●" + item.price()) : "한정"));
            int bFill = equipped ? DANGER : (owned ? BRAND : (item.price() > 0 && canAfford ? GOLD : SOFT));
            int bCol = (equipped || owned) ? SURFACE : BRAND_DARK;

            LinearLayout shelfItem = ui.floatingSpriteAction(preBmp, 66, 56, item.name(), badge, bFill, bCol, equipped, v -> {
                if (equipped) {
                    runOperation(() -> SsmGameEngine.unequipSlot(this, item.slot()), item.name() + " 탈착!");
                } else if (owned) {
                    SsmHaptics.confirm(v);
                    runOperation(() -> SsmGameEngine.equipItem(this, item.id()), item.name() + " 착용!");
                } else if (item.price() > 0) {
                    if (!canAfford) {
                        Toast.makeText(this, "절약 코인이 부족해요", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SsmHaptics.confirm(v);
                    runOperation(() -> {
                        if (!SsmGameEngine.purchaseItem(this, item.id())) {
                            throw new IllegalStateException("구매할 수 없거나 이미 보유 중입니다.");
                        }
                    }, item.name() + " 구매 & 착용!");
                } else {
                    Toast.makeText(this, item.description(), Toast.LENGTH_SHORT).show();
                }
            });
            ui.weight(gridRow, shelfItem, ii % 3 == 0 ? 0 : 4);
            if (ii % 3 == 2 || ii == filtered.size() - 1) {
                int rem = (3 - ((ii + 1) % 3)) % 3;
                for (int r = 0; r < rem; r++) ui.weight(gridRow, new View(this), 4);
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }
    }

    private boolean isWearableEquipped(SsmGameEngine.PlayerProfile profile, SsmGameEngine.ShopItem item) {
        if (profile == null || item == null) return false;
        return item.id().equals(profile.equippedHat())
                || item.id().equals(profile.equippedScarf())
                || item.id().equals(profile.equippedPack());
    }

    /** 꾸미기 > 스킨 섹션: [1. 비밀 진화체 (6종)] + [2. 꾸미기 냥이 외형 스킨 (20종)] 완전 분리 3열 그리드! */
    private void renderWardrobeSkinsSection(SsmGameEngine.PlayerProfile profile) {
        java.util.Set<String> dexIdsForSkin = AdventureDex.discoveredIds(this);
        int foundAniCount = 0;
        for (AnimalCatalog.Species sp : AnimalCatalog.regular()) if (dexIdsForSkin.contains(sp.dexId())) foundAniCount++;
        String activeSkin = DopamineEngine.selectedSkinId(this);
        int pendingEvo = IdleDefenseEngine.pendingEvolutionTier(this, profile.level());

        if (pendingEvo > 0) {
            LinearLayout evoBar = ui.row();
            evoBar.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14));
            evoBar.setBackground(ui.softGameRipple(0xff6b4ce6, 0xff3b2396, 16));
            ui.weight(evoBar, ui.text("비밀 분기 진화가 가능해요!", 14.5f, SURFACE, true), 0);
            evoBar.addView(ui.gamePill("진화 시작 ›", GOLD, BRAND_DARK));
            evoBar.setOnClickListener(v -> showEvolutionCeremonyDialog(pendingEvo));
            ui.add(content, evoBar, 10);
        }

        // 1. 꾸미기 전용 냥이 외형 스킨 20종 (진화체와 별개로 코인으로 자유롭게 구매·착용!)
        int ownedCosCount = 0;
        for (DopamineEngine.CosmeticSkinDef cs : DopamineEngine.COSMETIC_SKINS) {
            if (DopamineEngine.isCosmeticSkinOwned(this, cs.id())) ownedCosCount++;
        }
        ui.add(content, ui.sectionRibbon("알뜰 의상 상점",
                ownedCosCount + "/" + DopamineEngine.COSMETIC_SKINS.size(), GOLD, BRAND_DARK), 12);

        LinearLayout cosRow = null;
        for (int ci = 0; ci < DopamineEngine.COSMETIC_SKINS.size(); ci++) {
            if (ci % 3 == 0) {
                cosRow = ui.row();
                ui.add(content, cosRow, 10);
            }
            DopamineEngine.CosmeticSkinDef cs = DopamineEngine.COSMETIC_SKINS.get(ci);
            boolean owned = DopamineEngine.isCosmeticSkinOwned(this, cs.id());
            boolean chosen = cs.id().equals(activeSkin);
            boolean canAfford = profile.coinBalance() >= cs.priceCoins();

            android.graphics.Bitmap csBmp = PixelCatSprites.cat(PixelCatSprites.Pose.IDLE_0, "", "", "", cs.id());
            String badge = chosen ? "착용중" : (owned ? cs.styleTag() : ("●" + cs.priceCoins()));
            int bFill = chosen ? BRAND : (owned ? LIME_SOFT : (canAfford ? GOLD : SOFT));
            int bCol = chosen ? SURFACE : BRAND_DARK;

            LinearLayout item = ui.floatingSpriteAction(csBmp, 66, 56, cs.name(), badge, bFill, bCol, chosen, v -> {
                if (owned) {
                    SsmHaptics.confirm(v);
                    DopamineEngine.selectSkin(this, cs.id());
                    PixelCatSprites.setActiveSkin(cs.id());
                    Toast.makeText(this, cs.name() + " 외형 적용!", Toast.LENGTH_SHORT).show();
                    renderPage();
                } else if (page != Page.SHOP) {
                    shopTab = ShopTab.SKINS;
                    open(Page.SHOP);
                } else if (canAfford) {
                    SsmHaptics.confirm(v);
                    if (DopamineEngine.purchaseCosmeticSkin(this, cs)) {
                        PixelCatSprites.setActiveSkin(cs.id());
                        AdventureDex.playSfx(this, "treasure");
                        Toast.makeText(this, cs.name() + " 구매 & 적용 완료!", Toast.LENGTH_SHORT).show();
                        refresh();
                    }
                } else {
                    Toast.makeText(this, "코인이 부족해요 (" + cs.priceCoins() + "● 필요)", Toast.LENGTH_SHORT).show();
                }
            });
            ui.weight(cosRow, item, ci % 3 == 0 ? 0 : 4);
            if (ci % 3 == 2 || ci == DopamineEngine.COSMETIC_SKINS.size() - 1) {
                int rem = (3 - ((ci + 1) % 3)) % 3;
                for (int r = 0; r < rem; r++) ui.weight(cosRow, new View(this), 4);
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }

        // 2. 비밀 진화체 (Lv.5 / Lv.15 / Lv.35 진화 전용 — 꾸미기 스킨과 완전 분리!)
        ui.add(content, ui.sectionRibbon("비밀 진화체 (Lv.5 · 15 · 35)", "진화 전용", BRAND_DARK, GOLD), 16);
        java.util.List<DopamineEngine.CatSkinDef> evoOnly = new java.util.ArrayList<>();
        for (DopamineEngine.CatSkinDef sk : DopamineEngine.CAT_SKINS) {
            if (!"cheese".equals(sk.id())) evoOnly.add(sk);
        }
        LinearLayout skinGridRow = null;
        for (int si = 0; si < evoOnly.size(); si++) {
            if (si % 3 == 0) {
                skinGridRow = ui.row();
                ui.add(content, skinGridRow, 10);
            }
            DopamineEngine.CatSkinDef sk = evoOnly.get(si);
            boolean unlocked = DopamineEngine.isSkinUnlocked(this, sk.id(), profile, foundAniCount);
            boolean chosen = sk.id().equals(activeSkin);
            IdleDefenseEngine.EvolutionBranch branch = IdleDefenseEngine.branchBySkinId(sk.id());

            android.graphics.Bitmap skBmp = unlocked
                    ? PixelCatSprites.cat(PixelCatSprites.Pose.IDLE_0, "", "", "", sk.id())
                    : PixelCatSprites.catSilhouette(PixelCatSprites.Pose.IDLE_0, branch != null ? branch.auraColor() : 0xff7b6ef2);
            String badge = chosen ? "적용중" : (unlocked ? "진화체" : (branch != null ? "Lv." + branch.requiredLevel() : "비밀"));
            LinearLayout item = ui.floatingSpriteAction(skBmp, 66, 56,
                    unlocked ? sk.name() : "??? 미공개", badge,
                    chosen ? BRAND : (unlocked ? GOLD : SOFT),
                    chosen ? SURFACE : BRAND_DARK, chosen,
                    v -> {
                        if (!unlocked) {
                            Toast.makeText(this, "Lv.5 · Lv.15 · Lv.35 비밀 진화 이벤트에서 해금돼요!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        SsmHaptics.confirm(v);
                        DopamineEngine.selectSkin(this, sk.id());
                        PixelCatSprites.setActiveSkin(sk.id());
                        Toast.makeText(this, sk.name() + " 진화체 변신!", Toast.LENGTH_SHORT).show();
                        renderPage();
                    });
            ui.weight(skinGridRow, item, si % 3 == 0 ? 0 : 4);
            if (si % 3 == 2 || si == evoOnly.size() - 1) {
                int rem = (3 - ((si + 1) % 3)) % 3;
                for (int r = 0; r < rem; r++) ui.weight(skinGridRow, new View(this), 4);
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }
    }

    /** ⚔️ 홈 하단 실시간 4대 스탯 강화 바 (네모 박스 완전 제거 · 36dp 대형 커스텀 픽셀 아이콘 + 큰 도트 글씨!) */
    private LinearLayout buildHomeStatUpgradeBar(MountainSceneView scene, TextView lvText, TextView coinText) {
        LinearLayout bar = ui.row();
        bar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        bar.setBackground(null);

        String[] keys = {
                IdleDefenseEngine.STAT_ATK,
                IdleDefenseEngine.STAT_DEF,
                IdleDefenseEngine.STAT_CRIT,
                IdleDefenseEngine.STAT_SQUAD
        };
        String[] labels = {"공격", "방어", "치명", "동행"};
        PixelMenuIcons.Id[] icons = {
                PixelMenuIcons.Id.SWORD,
                PixelMenuIcons.Id.SHIELD,
                PixelMenuIcons.Id.TARGET,
                PixelMenuIcons.Id.SQUAD
        };
        TextView[] lvViews = new TextView[4];
        TextView[] costViews = new TextView[4];
        LinearLayout[] tiles = new LinearLayout[4];

        Runnable refreshBar = () -> {
            int coins = SsmGameEngine.loadProfile(this).coinBalance();
            coinText.setText(String.format(Locale.KOREA, " · ● %d", coins));
            for (int i = 0; i < 4; i++) {
                int curLv = IdleDefenseEngine.statLevel(this, keys[i]);
                int cost = IdleDefenseEngine.statUpgradeCost(keys[i], curLv);
                boolean max = curLv >= IdleDefenseEngine.MAX_STAT_LEVEL;
                boolean afford = !max && coins >= cost;
                lvViews[i].setText(labels[i] + " " + curLv);
                lvViews[i].setTextColor(afford ? GOLD : SURFACE);
                costViews[i].setText(max ? "MAX" : ("● " + cost));
                costViews[i].setTextColor(afford ? 0xfffff2a6 : 0xffccb8a8);
                tiles[i].setAlpha(afford ? 1.0f : 0.72f);
            }
        };

        for (int i = 0; i < 4; i++) {
            final String statKey = keys[i];
            LinearLayout tile = ui.column();
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2));
            tile.setBackground(null);

            PixelSpriteView ico = new PixelSpriteView(this, PixelMenuIcons.get(icons[i]));
            tile.addView(ico, new LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)));

            TextView tLv = ui.text(labels[i], 12.5f, GOLD, true);
            tLv.setGravity(Gravity.CENTER);
            tLv.setShadowLayer(4f, 0f, 2f, 0xff1a0f09);
            tile.addView(tLv);

            TextView tCost = ui.pixelLabel("● 10", 11.5f, 0xfffff2a6);
            tCost.setGravity(Gravity.CENTER);
            tCost.setShadowLayer(4f, 0f, 2f, 0xff1a0f09);
            tile.addView(tCost);

            lvViews[i] = tLv;
            costViews[i] = tCost;
            tiles[i] = tile;
            tile.setOnClickListener(v -> {
                if (!IdleDefenseEngine.upgradeStat(this, statKey)) {
                    Toast.makeText(this, "절약 코인이 부족해요! 웨이브 처치나 방치 수확으로 모아보세요.", Toast.LENGTH_SHORT).show();
                    return;
                }
                SsmHaptics.confirm(v);
                AdventureDex.playSfx(this, "jump");
                if (scene != null) scene.refreshCombatState();
                refreshBar.run();
            });
            SsmHaptics.attachSpringPress(tile, 0.90f);
            ui.weight(bar, tile, i == 0 ? 0 : 2);
        }
        refreshBar.run();
        return bar;
    }

    /** 🐾 4마리 동물 전투 부대 편성 & 중복 조각 ★1~★5 성급 승급 다이얼로그! */
    private void showCombatSquadDialog(MountainSceneView liveScene) {
        SsmGameEngine.PlayerProfile prof = SsmGameEngine.loadProfile(this);
        IdleDefenseEngine.CombatSnapshot snap = IdleDefenseEngine.computeCombatSnapshot(this, prof.level(), false);
        List<String> slotIds = IdleDefenseEngine.squadIds(this);

        ScrollView scrollV = new ScrollView(this);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(18), ui.dp(14), ui.dp(18), ui.dp(14));

        LinearLayout hero = ui.gamePanel(BRAND_DARK, 0xff7a563d, 0xff1e120b, 10, 12);
        hero.addView(ui.pixelLabel(String.format(Locale.KOREA, "⚔️ DPS %s · ❤️HP%d · 🛡️방%d · 🧪%d",
                IdleDefenseEngine.formatDps(snap.totalDps()), snap.maxHp(), snap.defense(),
                IdleDefenseEngine.potionCount(this)), 11.5f, GOLD));
        String synergyNote = snap.triforceSynergy()
                ? "🔥 지상+공중 완전체 시너지 발동! (공+25% · 방+15% · 치+6%)"
                : "보유 ● " + prof.coinBalance() + " · Lv.1~99: 1마리 / Lv.100+: 2마리 동행\n✈️ 공중 몬스터는 오직 공중(비행) 동물만 공격 가능!";
        ui.add(hero, ui.text(synergyNote, 10.5f, snap.triforceSynergy() ? GOLD : HERO_MUTED, snap.triforceSynergy()), 3);

        // 🧭 1번: 원탭 전술 스위칭 프리셋 버튼 (지상 정예 / 공중 대공 / 균형 자동!)
        final android.app.AlertDialog[] dialogRef = new android.app.AlertDialog[1];
        LinearLayout presetRow = ui.row();
        String[][] presets = {
                {"🐾 지상 정예", String.valueOf(IdleDefenseEngine.PRESET_GROUND)},
                {"✈️ 공중 대공", String.valueOf(IdleDefenseEngine.PRESET_AIR)},
                {"⚡ 균형 자동", String.valueOf(IdleDefenseEngine.PRESET_BALANCED)}
        };
        for (int pi = 0; pi < presets.length; pi++) {
            final int pMode = Integer.parseInt(presets[pi][1]);
            final String pLabel = presets[pi][0];
            TextView pBtn = ui.pixelLabel(pLabel, 9.5f, pMode == IdleDefenseEngine.PRESET_BALANCED ? BRAND_DARK : SURFACE);
            pBtn.setGravity(Gravity.CENTER);
            pBtn.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(8));
            pBtn.setBackground(pMode == IdleDefenseEngine.PRESET_BALANCED
                    ? ui.bevelRipple(GOLD, 6, LedgerUi.PIXEL_OUTLINE, 0xffb36c1e)
                    : ui.bevelRipple(0xff473022, 6, 0xff8c6344, 0xff160d08));
            pBtn.setOnClickListener(v -> {
                SsmHaptics.confirm(v);
                List<IdleDefenseEngine.SquadMember> res = IdleDefenseEngine.autoFillPreset(this, prof.level(), pMode);
                if (liveScene != null) liveScene.refreshCombatState();
                Toast.makeText(this, res.isEmpty()
                        ? "해당 유형의 발견한 동물이 아직 없어요!"
                        : (pLabel + " 전술로 즉시 전환했어요!"), Toast.LENGTH_SHORT).show();
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                showCombatSquadDialog(liveScene);
            });
            ui.weight(presetRow, pBtn, pi == 0 ? 0 : 5);
        }
        ui.add(hero, presetRow, 8);
        body.addView(hero);

        for (int s = 0; s < IdleDefenseEngine.SQUAD_SIZE; s++) {
            final int slotIdx = s;
            boolean slotUnlocked = s < snap.unlockedSlots();
            String spId = (slotUnlocked && s < slotIds.size()) ? slotIds.get(s) : "";
            AnimalCatalog.Species sp = (spId != null && !spId.isEmpty()) ? AnimalCatalog.findById(spId) : null;

            LinearLayout card = ui.row();
            card.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));
            card.setBackground(ui.bevelRipple(sp != null ? SURFACE : (slotUnlocked ? SOFT : MIST), 16,
                    sp != null ? sp.rarity().color : LINE, 0xffdfd2c0));

            if (!slotUnlocked) {
                LinearLayout lockCol = ui.column();
                lockCol.addView(ui.pixelLabel("🔒 슬롯 " + (s + 1) + " · Lv." + IdleDefenseEngine.SECOND_SLOT_UNLOCK_LEVEL + " 해금", 12, MUTED));
                ui.add(lockCol, ui.text("레벨 100에 도달하면 두 번째 동행 동물(총 2마리)을 함께 데리고 다닐 수 있어요!", 10.5f, MUTED, false), 2);
                ui.weight(card, lockCol, 0);
                card.addView(ui.gameBadge("Lv.100", SURFACE, MUTED, LINE));
                card.setOnClickListener(v -> Toast.makeText(this,
                        "현재 Lv." + prof.level() + " · Lv.100 달성 시 두 번째 동행 슬롯이 해금돼요!", Toast.LENGTH_SHORT).show());
                ui.add(body, card, 8);
                continue;
            }
            if (sp == null) {
                LinearLayout emptyCol = ui.column();
                emptyCol.addView(ui.text("슬롯 " + (s + 1) + " · 비어 있음", 13, MUTED, true));
                ui.add(emptyCol, ui.text("탭해서 발견한 동물 친구를 전투 부대에 배치하세요!", 11, MUTED, false), 2);
                ui.weight(card, emptyCol, 0);
                card.addView(ui.gameBadge("+ 배치", LIME_SOFT, BRAND_DARK, LIME_LINE));
            } else {
                IdleDefenseEngine.CombatRole role = IdleDefenseEngine.roleOf(sp);
                IdleDefenseEngine.AnimalTrait trait = IdleDefenseEngine.traitOf(this, sp.id());
                int star = IdleDefenseEngine.starRank(this, sp.id());
                int sh = IdleDefenseEngine.shards(this, sp.id());
                int needSh = IdleDefenseEngine.shardsNeededForNextStar(star);
                int needCoins = IdleDefenseEngine.coinsNeededForNextStar(star);
                boolean shiny = AddictiveGameEngine.isShinyFound(this, sp.id());
                float atk = IdleDefenseEngine.computeMemberAttack(this, sp, snap.squadMult());

                ImageView iv = new ImageView(this);
                android.graphics.Bitmap bmp = AnimalCatalog.sprite(sp, 0, shiny);
                iv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, ui.dp(46), ui.dp(42), false));
                iv.setBackground(ui.shape(sp.rarity().bgColor, 12, sp.rarity().color));
                iv.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
                card.addView(iv, new LinearLayout.LayoutParams(ui.dp(50), ui.dp(46)));

                LinearLayout info = ui.column();
                info.addView(ui.text(String.format(Locale.KOREA, "%s %s %s",
                        role.emoji, sp.name(), IdleDefenseEngine.starsString(star)), 13, INK, true));
                ui.add(info, ui.text(String.format(Locale.KOREA, "[%s %s] %s · %s",
                        trait.emoji, trait.label, trait.effectDesc, IdleDefenseEngine.targetDomainLabel(sp)),
                        10, trait.color, true), 2);
                ui.add(info, ui.text(String.format(Locale.KOREA, "%s · %s · ATK %d · 사거리 %d",
                        sp.rarity().label, role.label, Math.round(atk),
                        Math.round(IdleDefenseEngine.attackRangeDp(sp))),
                        10, MUTED, false), 2);
                if (star < IdleDefenseEngine.MAX_STAR_RANK) {
                    ui.add(info, ui.text(String.format(Locale.KOREA, "가챠 조각 %d/%d (★%d→★%d · %.2fx)",
                                    sh, needSh, star, star + 1, IdleDefenseEngine.starMultiplier(star + 1)),
                            10, sh >= needSh ? BRAND : MUTED, sh >= needSh), 2);
                } else {
                    ui.add(info, ui.text("★6 최고 성급 달성! (능력치 4.00x)", 10, BRAND, true), 2);
                }
                ui.weight(card, info, 8);

                LinearLayout actCol = ui.column();
                actCol.setGravity(Gravity.END);
                if (star < IdleDefenseEngine.MAX_STAR_RANK && sh >= needSh) {
                    TextView promBtn = ui.pixelLabel("⭐ 승급", 10, BRAND_DARK);
                    promBtn.setPadding(ui.dp(9), ui.dp(5), ui.dp(9), ui.dp(5));
                    promBtn.setBackground(ui.bevelRipple(GOLD, 10, 0xffd2891e, 0xffb36c1e));
                    promBtn.setOnClickListener(v -> {
                        if (!IdleDefenseEngine.promoteAnimal(this, sp.id())) {
                            Toast.makeText(this, "가챠 조각(" + needSh + "개)이 부족해요", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (star + 1 >= 6) {
                            getSharedPreferences("ssm_epic_rpg_v1", MODE_PRIVATE)
                                    .edit().putBoolean("awk_" + sp.id(), true).apply();
                        }
                        SsmHaptics.confirm(v);
                        AdventureDex.playSfx(this, "treasure");
                        if (liveScene != null) liveScene.refreshCombatState();
                        Toast.makeText(this, String.format(Locale.KOREA, "%s %s 승급 성공! (%.2fx)",
                                sp.name(), IdleDefenseEngine.starsString(star + 1),
                                IdleDefenseEngine.starMultiplier(star + 1)), Toast.LENGTH_SHORT).show();
                        if (dialogRef[0] != null) dialogRef[0].dismiss();
                        showCombatSquadDialog(liveScene);
                    });
                    actCol.addView(promBtn);
                }
                TextView swapTxt = ui.pixelLabel("교체", 10, INK);
                swapTxt.setPadding(ui.dp(9), ui.dp(4), ui.dp(9), ui.dp(4));
                swapTxt.setBackground(ui.shape(SOFT, 10, LINE));
                ui.add(actCol, swapTxt, 4);
                card.addView(actCol);
            }
            card.setOnClickListener(v -> {
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                showSquadPickerDialog(slotIdx, liveScene);
            });
            ui.add(body, card, 8);
        }

        scrollV.addView(body);
        android.app.AlertDialog dlg = dialogBuilder()
                .setTitle("⚔️ 동행 동물 편성 (" + snap.squad().size() + "/" + snap.unlockedSlots() + ")")
                .setView(scrollV)
                .setPositiveButton("전투 복귀", (d, w) -> {
                    if (liveScene != null) liveScene.refreshCombatState();
                    renderPage();
                })
                .create();
        dialogRef[0] = dlg;
        privateDialogs.track(dlg);
        dlg.show();
    }

    private void showSquadPickerDialog(int slotIdx, MountainSceneView liveScene) {
        java.util.Set<String> disc = AdventureDex.discoveredIds(this);
        java.util.List<AnimalCatalog.Species> owned = new java.util.ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (disc.contains(sp.dexId())) owned.add(sp);
        }
        owned.sort((a, b) -> Float.compare(
                IdleDefenseEngine.computeMemberAttack(this, b, 1f),
                IdleDefenseEngine.computeMemberAttack(this, a, 1f)));

        ScrollView scrollV = new ScrollView(this);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        final android.app.AlertDialog[] ref = new android.app.AlertDialog[1];

        TextView clearBtn = ui.text("슬롯 비우기", 12, DANGER, true);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
        clearBtn.setBackground(ui.ripple(SURFACE, 12, DANGER));
        clearBtn.setOnClickListener(v -> {
            IdleDefenseEngine.setSquadSlot(this, slotIdx, "");
            if (liveScene != null) liveScene.refreshCombatState();
            if (ref[0] != null) ref[0].dismiss();
            showCombatSquadDialog(liveScene);
        });
        body.addView(clearBtn);

        if (owned.isEmpty()) {
            ui.add(body, ui.text("아직 발견한 동물 친구가 없어요! 산행에서 동물을 만나거나 알을 부화시켜 보세요.", 12, MUTED, false), 10);
        } else {
            for (AnimalCatalog.Species sp : owned) {
                IdleDefenseEngine.CombatRole role = IdleDefenseEngine.roleOf(sp);
                IdleDefenseEngine.AnimalTrait trait = IdleDefenseEngine.traitOf(this, sp.id());
                int star = IdleDefenseEngine.starRank(this, sp.id());
                int sh = IdleDefenseEngine.shards(this, sp.id());
                boolean shiny = AddictiveGameEngine.isShinyFound(this, sp.id());
                float atk = IdleDefenseEngine.computeMemberAttack(this, sp, 1f);

                LinearLayout row = ui.row();
                row.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
                row.setBackground(ui.bevelRipple(SURFACE, 14, sp.rarity().color, 0xffdfd2c0));
                ImageView iv = new ImageView(this);
                android.graphics.Bitmap bmp = AnimalCatalog.sprite(sp, 0, shiny);
                iv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, ui.dp(40), ui.dp(36), false));
                row.addView(iv, new LinearLayout.LayoutParams(ui.dp(42), ui.dp(38)));
                LinearLayout info = ui.column();
                info.addView(ui.text(role.emoji + " " + sp.name() + " " + IdleDefenseEngine.starsString(star)
                        + (shiny ? " ✨" : ""), 13, INK, true));
                ui.add(info, ui.text(String.format(Locale.KOREA, "[%s %s] %s · %s",
                        trait.emoji, trait.label, IdleDefenseEngine.targetDomainLabel(sp), role.label),
                        10, trait.color, true), 2);
                ui.add(info, ui.text(String.format(Locale.KOREA, "ATK %d · 조각 %d · %s",
                        Math.round(atk), sh, trait.effectDesc), 10, MUTED, false), 2);
                ui.weight(row, info, 8);
                row.addView(ui.gameBadge("배치", GOLD, BRAND_DARK, 0));
                row.setOnClickListener(v -> {
                    SsmHaptics.confirm(v);
                    IdleDefenseEngine.setSquadSlot(this, slotIdx, sp.id());
                    if (liveScene != null) liveScene.refreshCombatState();
                    if (ref[0] != null) ref[0].dismiss();
                    showCombatSquadDialog(liveScene);
                });
                ui.add(body, row, 7);
            }
        }
        scrollV.addView(body);
        android.app.AlertDialog dlg = dialogBuilder()
                .setTitle("슬롯 " + (slotIdx + 1) + " 동물 선택")
                .setView(scrollV)
                .setNegativeButton("뒤로", (d, w) -> showCombatSquadDialog(liveScene))
                .create();
        ref[0] = dlg;
        privateDialogs.track(dlg);
        dlg.show();
    }

    /** 🥊 5번: 캠핑 쉼터 허수아비 오프라인 수련장 동물 선택 다이얼로그! */
    private void showDummyTraineePickerDialog() {
        java.util.Set<String> disc = AdventureDex.discoveredIds(this);
        java.util.List<AnimalCatalog.Species> owned = new java.util.ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (disc.contains(sp.dexId())) owned.add(sp);
        }
        ScrollView scrollV = new ScrollView(this);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        final android.app.AlertDialog[] ref = new android.app.AlertDialog[1];

        if (owned.isEmpty()) {
            body.addView(ui.text("아직 발견한 동물 친구가 없어요! 산행에서 야생 동물을 만나 간식으로 영입해 보세요.", 12, MUTED, false));
        } else {
            body.addView(ui.text("선택한 동물이 허수아비를 때리며 30분마다 조각 +1 · 친밀도 +1을 자동으로 수련해요!", 11.5f, MUTED, false));
            for (AnimalCatalog.Species sp : owned) {
                IdleDefenseEngine.AnimalTrait tr = IdleDefenseEngine.traitOf(this, sp.id());
                int star = IdleDefenseEngine.starRank(this, sp.id());
                int sh = IdleDefenseEngine.shards(this, sp.id());
                LinearLayout row = ui.row();
                row.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
                row.setBackground(ui.bevelRipple(SURFACE, 8, sp.rarity().color, 0xffbba07c));
                ImageView iv = new ImageView(this);
                android.graphics.Bitmap bmp = AnimalCatalog.sprite(sp, 0, AddictiveGameEngine.isShinyFound(this, sp.id()));
                iv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, ui.dp(38), ui.dp(34), false));
                row.addView(iv, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(36)));
                LinearLayout info = ui.column();
                info.addView(ui.text(sp.name() + " " + IdleDefenseEngine.starsString(star), 12.5f, INK, true));
                ui.add(info, ui.text(tr.emoji + tr.label + " · 보유 조각 " + sh, 10, tr.color, true), 2);
                ui.weight(row, info, 8);
                row.addView(ui.gameBadge("수련 배치", GOLD, BRAND_DARK, 0));
                row.setOnClickListener(v -> {
                    SsmHaptics.confirm(v);
                    IdleDefenseEngine.assignDummyTrainee(this, sp.id(), System.currentTimeMillis());
                    if (ref[0] != null) ref[0].dismiss();
                    Toast.makeText(this, "🥊 " + sp.name() + "의 허수아비 수련을 시작했어요! (30분마다 조각+1)", Toast.LENGTH_LONG).show();
                    renderPage();
                });
                ui.add(body, row, 7);
            }
        }
        scrollV.addView(body);
        android.app.AlertDialog dlg = dialogBuilder()
                .setTitle("🥊 허수아비 수련장 배치")
                .setView(scrollV)
                .setNegativeButton("닫기", null)
                .create();
        ref[0] = dlg;
        privateDialogs.track(dlg);
        dlg.show();
    }

    /**
     * ✨ 포켓몬식 비밀 분기 진화 세레머니 다이얼로그!
     * - Phase 1: 현재 거지 키우기가 빛나며 흔들리는 진화 애니메이션 ("오잉?! 거지 키우기의 상태가...!")
     * - Phase 2: 비공개 실루엣 2종(타입 A ??? vs 타입 B ???) 중 원하는 성장 방향 선택
     * - Phase 3: 순백 플래시 연출 후 선택된 진화체 최초 공개!
     */
    private void showEvolutionCeremonyDialog(int tier) {
        if (evolutionDialogShowing || isDestroyed()) return;
        List<IdleDefenseEngine.EvolutionBranch> choices = IdleDefenseEngine.evolutionChoices(tier);
        if (choices.size() < 2) return;
        evolutionDialogShowing = true;

        String curSkin = DopamineEngine.selectedSkinId(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff141126);

        LinearLayout stageCol = ui.column();
        stageCol.setGravity(Gravity.CENTER_HORIZONTAL);
        stageCol.setPadding(ui.dp(18), ui.dp(20), ui.dp(18), ui.dp(20));

        TextView tierBadge = ui.pixelLabel("✨ " + tier + "차 비밀 진화 이벤트 ✨", 11, GOLD);
        tierBadge.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4));
        tierBadge.setBackground(ui.shape(0x30f8d55c, 99, GOLD));
        stageCol.addView(tierBadge);

        TextView headline = ui.text("오잉?! 거지 키우기의 상태가…!", 17, SURFACE, true);
        headline.setGravity(Gravity.CENTER);
        ui.add(stageCol, headline, 12);

        TextView subline = ui.text("신비한 진화의 빛이 감돌고 있어요!", 12, 0xffc7b8e8, false);
        subline.setGravity(Gravity.CENTER);
        ui.add(stageCol, subline, 4);

        // Phase 1 / Phase 3 중앙 고양이 스테이지
        FrameLayout catStage = new FrameLayout(this);
        View glowRing = new View(this);
        glowRing.setBackground(ui.shape(0x45f8d55c, 999, GOLD));
        catStage.addView(glowRing, new FrameLayout.LayoutParams(ui.dp(136), ui.dp(136), Gravity.CENTER));

        ImageView heroCat = new ImageView(this);
        android.graphics.Bitmap curBmp = PixelCatSprites.cat(PixelCatSprites.Pose.CELEBRATE, "", "", "", curSkin);
        heroCat.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(curBmp, ui.dp(116), ui.dp(98), false));
        heroCat.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        catStage.addView(heroCat, new FrameLayout.LayoutParams(ui.dp(120), ui.dp(104), Gravity.CENTER));
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(ui.dp(150), ui.dp(150));
        csLp.topMargin = ui.dp(14);
        stageCol.addView(catStage, csLp);

        // Phase 2: 2종 실루엣 분기 선택 컨테이너 (처음엔 숨김)
        LinearLayout choiceRow = ui.row();
        choiceRow.setVisibility(View.GONE);
        ui.add(stageCol, choiceRow, 12);

        // Phase 3: 완료 버튼 (처음엔 숨김)
        Button finishBtn = ui.button("🎉 새 모습으로 모험 계속하기!", true, null);
        finishBtn.setVisibility(View.GONE);
        ui.add(stageCol, finishBtn, 14);

        root.addView(stageCol, new FrameLayout.LayoutParams(-1, -2));

        // 순백 플래시 오버레이
        View flashOverlay = new View(this);
        flashOverlay.setBackgroundColor(0xffffffff);
        flashOverlay.setAlpha(0f);
        root.addView(flashOverlay, new FrameLayout.LayoutParams(-1, -1));

        android.app.AlertDialog dlg = dialogBuilder()
                .setView(root)
                .setCancelable(false)
                .create();
        dlg.setOnDismissListener(d -> evolutionDialogShowing = false);

        finishBtn.setOnClickListener(v -> {
            SsmHaptics.confirm(v);
            dlg.dismiss();
            if (persistentScene != null) persistentScene.refreshCombatState();
            SsmWidgetHelper.updateAll(this);
            refresh();
        });

        // 2종 비밀 실루엣 선택 카드 구성
        for (int ci = 0; ci < 2; ci++) {
            IdleDefenseEngine.EvolutionBranch br = choices.get(ci);
            LinearLayout card = ui.column();
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(ui.dp(10), ui.dp(12), ui.dp(10), ui.dp(12));
            card.setBackground(ui.bevelRipple(0xff201b38, 16, br.auraColor(), 0xff0d0a1a));

            ImageView silImg = new ImageView(this);
            android.graphics.Bitmap silBmp = PixelCatSprites.catSilhouette(PixelCatSprites.Pose.CELEBRATE, br.auraColor());
            silImg.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(silBmp, ui.dp(86), ui.dp(72), false));
            silImg.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            card.addView(silImg, new LinearLayout.LayoutParams(ui.dp(90), ui.dp(76)));

            TextView codeName = ui.pixelLabel(br.silhouetteCodename(), 12, GOLD);
            codeName.setGravity(Gravity.CENTER);
            ui.add(card, codeName, 6);

            TextView arch = ui.text(br.archetypeTag(), 11, SURFACE, true);
            arch.setGravity(Gravity.CENTER);
            ui.add(card, arch, 4);

            TextView hint = ui.text(br.hintDesc(), 10, 0xffc7b8e8, false);
            hint.setGravity(Gravity.CENTER);
            ui.add(card, hint, 4);

            TextView bonus = ui.text(br.combatBonusLabel(), 10, 0xff9ef0d8, true);
            bonus.setGravity(Gravity.CENTER);
            ui.add(card, bonus, 6);

            TextView pickBtn = ui.pixelLabel("이 타입으로 진화 ›", 10, BRAND_DARK);
            pickBtn.setGravity(Gravity.CENTER);
            pickBtn.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
            pickBtn.setBackground(ui.bevelRipple(GOLD, 99, 0xffd2891e, 0xffb36c1e));
            ui.add(card, pickBtn, 8);

            card.setOnClickListener(v -> {
                choiceRow.setEnabled(false);
                SsmHaptics.confirm(v);
                AdventureDex.playSfx(this, "treasure");
                IdleDefenseEngine.EvolutionBranch evolved = IdleDefenseEngine.completeEvolution(this, tier, br.skinId());
                if (evolved == null) return;

                // Phase 3: 순백 플래시 폭발 → 진화체 최초 공개!
                choiceRow.setVisibility(View.GONE);
                catStage.setVisibility(View.VISIBLE);
                android.graphics.Bitmap newBmp = PixelCatSprites.cat(PixelCatSprites.Pose.CELEBRATE, "", "", "", evolved.skinId());
                heroCat.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(newBmp, ui.dp(120), ui.dp(102), false));
                glowRing.setBackground(ui.shape((0x55 << 24) | (evolved.auraColor() & 0xffffff), 999, evolved.auraColor()));
                headline.setText("🎉 " + evolved.revealedName() + "(으)로 진화!");
                subline.setText(evolved.archetypeTag() + " · " + evolved.combatBonusLabel());
                finishBtn.setVisibility(View.VISIBLE);

                flashOverlay.setAlpha(1.0f);
                flashOverlay.animate().alpha(0f).setDuration(850L).start();
                heroCat.setScaleX(0.4f);
                heroCat.setScaleY(0.4f);
                heroCat.animate().scaleX(1.08f).scaleY(1.08f).setDuration(420L)
                        .withEndAction(() -> heroCat.animate().scaleX(1f).scaleY(1f).setDuration(220L).start())
                        .start();
            });
            ui.weight(choiceRow, card, ci == 0 ? 0 : 10);
        }

        privateDialogs.track(dlg);
        dlg.setOnDismissListener(d -> evolutionDialogShowing = false);
        dlg.show();

        // Phase 1 진화 애니메이션 (1.8초 맥동 + 흔들림 + 빛 폭발 후 2종 실루엣 공개!)
        android.animation.ValueAnimator pulseAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(1850L);
        pulseAnim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float freq = 10f + t * 26f;
            float wave = (float) Math.sin(t * Math.PI * freq);
            heroCat.setTranslationX(wave * ui.dp(6) * (0.4f + t));
            float sc = 1.0f + 0.14f * Math.abs(wave) * t;
            glowRing.setScaleX(sc + t * 0.25f);
            glowRing.setScaleY(sc + t * 0.25f);
            flashOverlay.setAlpha(t > 0.72f ? ((t - 0.72f) / 0.28f) : (Math.abs(wave) * 0.18f));
        });
        pulseAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (isDestroyed() || !dlg.isShowing()) return;
                SsmHaptics.confirm(root);
                catStage.setVisibility(View.GONE);
                choiceRow.setVisibility(View.VISIBLE);
                headline.setText("두 가지 진화 실루엣이 나타났어요!");
                subline.setText("원하는 성장 방향의 실루엣을 선택해 진화를 완료하세요");
                flashOverlay.animate().alpha(0f).setDuration(550L).start();
            }
        });
        pulseAnim.start();
    }

    /** 꾸미기 > 쉼터 소품 섹션 (프레임리스 240dp 디오라마 미리보기 + 2열 대형 아이콘 배치 타일!) */
    private void renderWardrobeCampSection(SsmGameEngine.PlayerProfile profile,
                                           List<AnimalCatalog.Species> campVisitors,
                                           java.util.Set<String> placedCamp) {
        android.widget.FrameLayout previewFrame = new android.widget.FrameLayout(this);
        previewFrame.setBackground(ui.shape(BRAND_DARK, 18, 0));
        previewFrame.setClipToOutline(true);
        CampSceneView previewCamp = new CampSceneView(this);
        boolean minimal = getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("game_minimal", false);
        previewCamp.bind(profile, campVisitors, placedCamp, minimal);
        previewFrame.addView(previewCamp, new android.widget.FrameLayout.LayoutParams(-1, ui.dp(230)));
        ui.add(content, previewFrame, 10);

        java.util.List<SsmGameEngine.ShopItem> campItems = new java.util.ArrayList<>();
        for (SsmGameEngine.ShopItem item : SsmGameEngine.SHOP) {
            if (SsmGameEngine.SLOT_CAMP.equals(item.slot())) campItems.add(item);
        }
        for (SsmGameEngine.ShopItem gItem : SsmGameEngine.GACHA_DROPS) {
            if (SsmGameEngine.SLOT_CAMP.equals(gItem.slot()) && profile.ownedItems().contains(gItem.id())) {
                campItems.add(gItem);
            }
        }

        LinearLayout campGridRow = null;
        for (int ci = 0; ci < campItems.size(); ci++) {
            if (ci % 3 == 0) {
                campGridRow = ui.row();
                ui.add(content, campGridRow, 10);
            }
            SsmGameEngine.ShopItem item = campItems.get(ci);
            boolean owned = profile.ownedItems().contains(item.id());
            boolean placed = WorldAdventureEngine.isCampItemPlaced(this, profile.ownedItems(), item.id());
            boolean canAfford = profile.coinBalance() >= item.price();

            android.graphics.Bitmap rawPreview = WorldAdventureEngine.campItemPreview(item.id());
            String badge = owned ? (placed ? "배치중" : "보관함") : ("●" + item.price());
            LinearLayout shelfItem = ui.floatingSpriteAction(rawPreview, 62, 50, item.name(), badge,
                    placed ? BRAND : (owned ? SOFT : (canAfford ? GOLD : SOFT)),
                    placed ? SURFACE : BRAND_DARK, placed,
                    v -> {
                        if (owned) {
                            boolean nowPlaced = WorldAdventureEngine.toggleCampItemPlaced(this, item.id());
                            Toast.makeText(this, item.name() + (nowPlaced ? " 배치!" : " 보관함으로 이동"), Toast.LENGTH_SHORT).show();
                            renderPage();
                        } else if (page != Page.SHOP) {
                            openShopCategory(ShopTab.GEAR);
                        } else if (canAfford) {
                            SsmHaptics.confirm(v);
                            runOperation(() -> {
                                if (!SsmGameEngine.purchaseItem(this, item.id())) {
                                    throw new IllegalStateException("구매할 수 없거나 이미 보유 중입니다.");
                                }
                                WorldAdventureEngine.setCampItemPlaced(this, item.id(), true);
                            }, item.name() + " 구매 & 배치!");
                        } else {
                            Toast.makeText(this, "절약 코인이 부족해요", Toast.LENGTH_SHORT).show();
                        }
                    });
            ui.weight(campGridRow, shelfItem, ci % 3 == 0 ? 0 : 4);
            if (ci % 3 == 2 || ci == campItems.size() - 1) {
                int rem = (3 - ((ci + 1) % 3)) % 3;
                for (int r = 0; r < rem; r++) ui.weight(campGridRow, new View(this), 4);
                ui.add(content, ui.woodShelfPlank(), 0);
            }
        }
    }

    /** 🏘️ 방치형 마을 타이쿤 관리 팝업: 5종 자동 생산 시설 업그레이드 · 동물 일꾼 배치 · 3종 자동화 업그레이드 */
    private void showIdleVillageDialog(SsmGameEngine.PlayerProfile profile, long todayExpense, long monthExpense, long budget) {
        LinearLayout root = ui.column();
        root.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(14));

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAllViews();
            SsmGameEngine.PlayerProfile fresh = SsmGameEngine.loadProfile(this);
            long nowMs = System.currentTimeMillis();
            IdleTycoonEngine.HarvestPreview pv = IdleTycoonEngine.pendingHarvest(
                    this, nowMs, todayExpense, monthExpense, budget);

            LinearLayout hero = ui.gamePanel(BRAND_DARK, GOLD, 0xff1e120b, 18, 14);
            hero.addView(ui.pixelLabel(String.format(Locale.KOREA, "보유 ● %d 코인 · 누적 수확 %d●",
                    fresh.coinBalance(), IdleTycoonEngine.totalHarvestedCoins(this)), 11, GOLD));
            ui.add(hero, ui.text(String.format(Locale.KOREA, "생산 속도 %s (%s)",
                    IdleTycoonEngine.formatRate(pv.coinsPerMin()), pv.savingLabel()), 13, SURFACE, true), 4);
            ui.add(hero, ui.text(String.format(Locale.KOREA, "창고 %d분 / %d분 (%d%%) · 대기 +%d● · +%d XP",
                    pv.elapsedMinutes(), pv.maxCapMinutes(), pv.fillPercent(), pv.coins(), pv.xp()), 11, HERO_MUTED, false), 2);
            Button claimNow = ui.button(pv.readyToClaim()
                    ? String.format(Locale.KOREA, "🧺 지금 +%d● 수확하기!", pv.coins())
                    : "⏳ 코인 생산 중...", pv.readyToClaim(), v -> {
                if (!pv.readyToClaim()) return;
                SsmHaptics.confirm(v);
                IdleTycoonEngine.HarvestResult hr = IdleTycoonEngine.claimHarvest(
                        this, System.currentTimeMillis(), todayExpense, monthExpense, budget);
                if (hr != null) {
                    AdventureDex.playSfx(this, "treasure");
                    Toast.makeText(this, String.format(Locale.KOREA, "%s+%d● · +%d XP!",
                            hr.criticalBoom() ? "🔥 대풍년 1.5배! " : "🧺 수확! ", hr.coins(), hr.xp()), Toast.LENGTH_SHORT).show();
                    SsmWidgetHelper.updateAll(this);
                    rebuild[0].run();
                    refresh();
                }
            });
            if (pv.readyToClaim()) {
                claimNow.setBackground(ui.bevelRipple(GOLD, 12, 0xffd2891e, 0xffb36c1e));
                claimNow.setTextColor(BRAND_DARK);
            }
            claimNow.setTextSize(12);
            claimNow.setMinHeight(ui.dp(38));
            claimNow.setMinimumHeight(ui.dp(38));
            ui.add(hero, claimNow, 8);
            root.addView(hero);

            ui.add(root, ui.heading("🏭 자동 생산 시설 & 동물 일꾼 (5종)", 15), 14);
            ui.add(root, ui.text("희귀도(에픽·유니크·4대 전설)가 높거나 반짝이(✨) 동물을 배치하면 수익이 폭증해요!", 11, MUTED, false), 2);
            for (IdleTycoonEngine.FacilityState fs : IdleTycoonEngine.loadFacilities(this)) {
                boolean unlocked = fs.level() > 0;
                boolean canAfford = fresh.coinBalance() >= fs.nextCost();
                LinearLayout card = ui.bentoCard(unlocked ? SURFACE : SOFT, unlocked ? LIME_LINE : LINE, 12);
                LinearLayout top = ui.row();
                LinearLayout col = ui.column();
                col.addView(ui.text(String.format(Locale.KOREA, "%s %s %s",
                        fs.def().emoji(), fs.def().name(), unlocked ? ("Lv." + fs.level()) : "(미해금)"),
                        13, INK, true));
                String sub = unlocked
                        ? String.format(Locale.KOREA, "%s · 일꾼: %s (×%.2f)",
                        IdleTycoonEngine.formatRate(fs.coinsPerMin()),
                        fs.worker() != null ? fs.worker().name() : "미배치", fs.workerMult())
                        : fs.def().desc();
                ui.add(col, ui.text(sub, 11, unlocked ? BRAND : MUTED, false), 2);
                ui.weight(top, col, 0);

                Button upBtn = ui.button((unlocked ? "업글 " : "건설 ") + fs.nextCost() + "●", canAfford, v -> {
                    if (!IdleTycoonEngine.upgradeFacility(this, fs.def().id())) {
                        Toast.makeText(this, "절약 코인이 부족해요", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SsmHaptics.confirm(v);
                    rebuild[0].run();
                    refresh();
                });
                if (canAfford) {
                    upBtn.setBackground(ui.bevelRipple(GOLD, 11, 0xffd2891e, 0xffb36c1e));
                    upBtn.setTextColor(BRAND_DARK);
                }
                upBtn.setTextSize(11);
                upBtn.setMinHeight(ui.dp(34));
                upBtn.setMinimumHeight(ui.dp(34));
                top.addView(upBtn);
                card.addView(top);

                if (unlocked) {
                    Button workerBtn = ui.button(fs.worker() != null
                            ? ("🐾 일꾼 교체 · " + fs.worker().name() + " (" + fs.worker().rarity().label + ")")
                            : "🐾 동물 일꾼 배치하기 (+15%~+150%!)", false,
                            v -> showWorkerPickerDialog(fs.def(), () -> {
                                rebuild[0].run();
                                refresh();
                            }));
                    workerBtn.setTextSize(11);
                    workerBtn.setMinHeight(ui.dp(34));
                    workerBtn.setMinimumHeight(ui.dp(34));
                    ui.add(card, workerBtn, 6);
                }
                ui.add(root, card, 8);
            }

            ui.add(root, ui.heading("⚙️ 방치 자동화 업그레이드", 15), 14);
            IdleTycoonEngine.AutoUpgradeDef[] autos = {
                    IdleTycoonEngine.UPGRADE_STORAGE, IdleTycoonEngine.UPGRADE_EGG_WARMER, IdleTycoonEngine.UPGRADE_MAGNET
            };
            for (IdleTycoonEngine.AutoUpgradeDef ad : autos) {
                int lv = IdleTycoonEngine.autoUpgradeLevel(this, ad.id());
                int cost = IdleTycoonEngine.nextAutoUpgradeCost(ad, lv);
                boolean maxed = cost <= 0;
                int labelIdx = Math.min(ad.effectLabels().length - 1,
                        IdleTycoonEngine.UPGRADE_STORAGE.id().equals(ad.id()) ? Math.max(0, lv - 1) : lv);
                LinearLayout aRow = ui.row();
                aRow.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
                aRow.setBackground(ui.shape(LIME_SOFT, 14, LIME_LINE));
                LinearLayout aCol = ui.column();
                aCol.addView(ui.text(String.format(Locale.KOREA, "%s %s (Lv.%d/%d)", ad.emoji(), ad.name(), lv, ad.maxLevel()),
                        13, BRAND_DARK, true));
                ui.add(aCol, ui.text(ad.effectLabels()[labelIdx], 11, MUTED, false), 2);
                ui.weight(aRow, aCol, 0);
                if (maxed) {
                    aRow.addView(ui.gameBadge("MAX", BRAND, SURFACE, 0));
                } else {
                    boolean can = fresh.coinBalance() >= cost;
                    Button buy = ui.button(cost + "●", can, v -> {
                        if (!IdleTycoonEngine.buyAutoUpgrade(this, ad)) {
                            Toast.makeText(this, "절약 코인이 부족해요", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        SsmHaptics.confirm(v);
                        rebuild[0].run();
                        refresh();
                    });
                    if (can) {
                        buy.setBackground(ui.bevelRipple(GOLD, 11, 0xffd2891e, 0xffb36c1e));
                        buy.setTextColor(BRAND_DARK);
                    }
                    buy.setTextSize(11);
                    buy.setMinHeight(ui.dp(34));
                    buy.setMinimumHeight(ui.dp(34));
                    aRow.addView(buy);
                }
                ui.add(root, aRow, 7);
            }
        };
        rebuild[0].run();
        dialogBuilder().setTitle("🏘️ 거지 키우기 방치 마을")
                .setView(dialogScroll(root))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 방치 시설에 배치할 발견 동물 선택 팝업 (희귀도 높은 순 자동 정렬!) */
    private void showWorkerPickerDialog(IdleTycoonEngine.FacilityDef facility, Runnable onPicked) {
        java.util.Set<String> disc = AdventureDex.discoveredIds(this);
        java.util.List<AnimalCatalog.Species> owned = new java.util.ArrayList<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            if (disc.contains(sp.dexId())) owned.add(sp);
        }
        owned.sort((a, b) -> {
            int rCmp = Integer.compare(b.rarity().ordinal(), a.rarity().ordinal());
            if (rCmp != 0) return rCmp;
            boolean aSh = AddictiveGameEngine.isShinyFound(this, a.id());
            boolean bSh = AddictiveGameEngine.isShinyFound(this, b.id());
            if (aSh != bSh) return aSh ? -1 : 1;
            return Integer.compare(AddictiveGameEngine.affinityLevel(this, b.id()),
                    AddictiveGameEngine.affinityLevel(this, a.id()));
        });
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(12));
        final AlertDialog[] holder = new AlertDialog[1];
        if (owned.isEmpty()) {
            box.addView(ui.text("아직 발견한 동물 친구가 없어요. 홈 산행이나 알 부화로 친구를 만나보세요!", 12, MUTED, false));
        } else {
            String curW = IdleTycoonEngine.assignedWorkerId(this, facility.id());
            if (curW != null && !curW.isEmpty()) {
                Button clearW = ui.button("일꾼 배치 해제", false, v -> {
                    IdleTycoonEngine.assignWorker(this, facility.id(), "");
                    if (holder[0] != null) holder[0].dismiss();
                    if (onPicked != null) onPicked.run();
                });
                ui.add(box, clearW, 4);
            }
            for (AnimalCatalog.Species sp : owned) {
                boolean shiny = AddictiveGameEngine.isShinyFound(this, sp.id());
                int aff = AddictiveGameEngine.affinityLevel(this, sp.id());
                float mult = sp.rarity().idleMult + (shiny ? 0.35f : 0f) + Math.min(5, aff) * 0.10f;
                LinearLayout row = ui.row();
                row.setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7));
                row.setBackground(ui.ripple(sp.id().equals(curW) ? GOLD : sp.rarity().bgColor, 13, sp.rarity().color));
                ImageView ico = new ImageView(this);
                android.graphics.Bitmap bmp = AnimalCatalog.sprite(sp, 0, shiny);
                ico.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, ui.dp(40), ui.dp(36), false));
                ico.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                ico.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(ico, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(36)));
                LinearLayout col = ui.column();
                col.addView(ui.text((shiny ? "✨ " : "") + sp.name(), 13, BRAND_DARK, true));
                ui.add(col, ui.text(String.format(Locale.KOREA, "%s · ♥%d · 생산 ×%.2f",
                        sp.rarity().label, aff, mult), 11, MUTED, false), 2);
                ui.weight(row, col, 8);
                row.setOnClickListener(v -> {
                    SsmHaptics.confirm(v);
                    IdleTycoonEngine.assignWorker(this, facility.id(), sp.id());
                    Toast.makeText(this, sp.name() + "을(를) " + facility.name() + " 일꾼으로 배치했어요!", Toast.LENGTH_SHORT).show();
                    if (holder[0] != null) holder[0].dismiss();
                    if (onPicked != null) onPicked.run();
                });
                ui.add(box, row, 6);
            }
        }
        holder[0] = dialogBuilder().setTitle(facility.emoji() + " " + facility.name() + " 일꾼 선택")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 캠프 > 간식 놓기 전용 팝업 */
    private void showTreatDialog(SsmGameEngine.PlayerProfile profile, AddictiveGameEngine.CampTier campTier,
                                 float campBonusMult, java.util.Set<String> placedCamp, int maxWorldSnap) {
        long nowMs = System.currentTimeMillis();
        AddictiveGameEngine.ActiveTreat activeTreat = AddictiveGameEngine.currentTreat(this, nowMs);
        boolean hasFireSet = AddictiveGameEngine.hasFireSet(profile, placedCamp);

        LinearLayout box = ui.column();
        box.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(14));
        String statusStr = activeTreat.isActive(nowMs)
                ? String.format(Locale.KOREA, "현재 간식: %s · %d분 남음", activeTreat.treat().name(), activeTreat.remainingMinutes(nowMs))
                : "현재 간식 그릇이 비어있어요 (보유 ● " + profile.coinBalance() + " 코인)";
        box.addView(ui.text(statusStr, 12, BRAND, true));
        ui.add(box, ui.text("간식을 놓으면 희귀·반짝이(✨) 친구들이 놀러 오고 답례 코인을 남겨요!", 11, MUTED, false), 4);

        final AlertDialog[] holder = new AlertDialog[1];
        if (activeTreat.treat() != null && activeTreat.giftReady() && !activeTreat.giftClaimed()) {
            Button claimGift = ui.button("🎁 동물 친구 답례품 상자 받기!", true, v -> {
                SsmHaptics.confirm(v);
                if (holder[0] != null) holder[0].dismiss();
                runOperation(() -> AddictiveGameEngine.claimTreatGift(this, campTier.level(), campBonusMult),
                        "쉼터 손님들의 답례 코인을 받았어요!");
            });
            claimGift.setBackground(ui.bevelRipple(GOLD, 14, 0xffd2891e, 0xffb36c1e));
            claimGift.setTextColor(BRAND_DARK);
            ui.add(box, claimGift, 10);
        }
        for (AddictiveGameEngine.TreatDef td : AddictiveGameEngine.TREATS) {
            boolean canBuy = profile.coinBalance() >= td.price();
            LinearLayout row = ui.row();
            row.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
            row.setBackground(ui.shape(SOFT, 14, LINE));
            LinearLayout col = ui.column();
            col.addView(ui.text(td.name(), 13, INK, true));
            ui.add(col, ui.text(td.desc(), 11, MUTED, false), 2);
            ui.weight(row, col, 0);
            Button buyBtn = ui.button(td.price() + "● 놓기", canBuy, v -> {
                if (!canBuy) {
                    Toast.makeText(this, "절약 코인이 부족해요", Toast.LENGTH_SHORT).show();
                    return;
                }
                SsmHaptics.confirm(v);
                if (holder[0] != null) holder[0].dismiss();
                runOperation(() -> {
                    if (AddictiveGameEngine.placeTreat(this, td.id(), maxWorldSnap, hasFireSet) == null) {
                        throw new IllegalStateException("코인이 부족해요");
                    }
                }, td.name() + "을(를) 놓았어요! 숲속 친구들이 놀러 왔어요!");
            });
            if (canBuy) {
                buyBtn.setBackground(ui.bevelRipple(LIME, 12, 0xffd2891e, 0xffb36c1e));
                buyBtn.setTextColor(BRAND_DARK);
            }
            buyBtn.setTextSize(11);
            buyBtn.setMinHeight(ui.dp(36));
            buyBtn.setMinimumHeight(ui.dp(36));
            row.addView(buyBtn);
            ui.add(box, row, 8);
        }
        holder[0] = dialogBuilder().setTitle("🍖 쉼터 간식 놓기")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 캠프/플레이 > 절약 알 부화장 & 피버 액션 전용 팝업 */
    private void showEggAndFeverDialog(SsmGameEngine.PlayerProfile profile, int maxWorldForEgg) {
        DopamineEngine.EggState egg = DopamineEngine.loadEggState(this);
        int feverCharge = DopamineEngine.megaFeverCharge(this);

        LinearLayout box = ui.column();
        box.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(14));
        box.addView(ui.text(String.format(Locale.KOREA, "%s (%d%%) · 누적 %d마리 부화",
                egg.tier().name, egg.progress(), egg.hatchedCount()), 14, BRAND_DARK, true));
        ui.add(box, ui.text(egg.tier().desc, 12, MUTED, false), 4);

        LinearLayout eggTrack = ui.row();
        eggTrack.setBackground(ui.shape(SOFT, 99, LINE));
        float eggFrac = Math.max(0.03f, Math.min(1f, egg.progress() / 100f));
        View eggFill = new View(this);
        eggFill.setBackground(ui.shape(egg.tier().color, 99, 0));
        eggTrack.addView(eggFill, new LinearLayout.LayoutParams(0, ui.dp(10), eggFrac));
        eggTrack.addView(new View(this), new LinearLayout.LayoutParams(0, ui.dp(10), Math.max(0f, 1f - eggFrac)));
        ui.add(box, eggTrack, 10);

        final AlertDialog[] holder = new AlertDialog[1];
        if (egg.readyToHatch()) {
            Button hatchBtn = ui.button("🥚 빠직! 알 부화하기!", true, v -> {
                SsmHaptics.confirm(v);
                if (holder[0] != null) holder[0].dismiss();
                DopamineEngine.HatchResult hr = DopamineEngine.hatchEgg(this, maxWorldForEgg);
                if (hr != null) DopamineDialogs.showEggHatch(this, ui, hr, this::refresh);
            });
            hatchBtn.setBackground(ui.bevelRipple(GOLD, 14, 0xffd2891e, 0xffb36c1e));
            hatchBtn.setTextColor(BRAND_DARK);
            ui.add(box, hatchBtn, 12);
        } else {
            boolean canBoost = profile.coinBalance() >= 150;
            Button boostBtn = ui.button("알 쓰다듬기 +25% (150●)", canBoost, v -> {
                if (!canBoost || !SsmGameEngine.spendCoins(this, 150)) {
                    Toast.makeText(this, "코인이 부족해요 (150● 필요)", Toast.LENGTH_SHORT).show();
                    return;
                }
                SsmHaptics.confirm(v);
                DopamineEngine.addEggProgress(this, 25, null);
                if (holder[0] != null) holder[0].dismiss();
                refresh();
            });
            if (canBoost) {
                boostBtn.setBackground(ui.bevelRipple(LIME_SOFT, 14, LIME_LINE, 0xffe4cfa9));
                boostBtn.setTextColor(BRAND_DARK);
            }
            ui.add(box, boostBtn, 12);
        }

        Button feverBtn = ui.button(feverCharge >= 100
                ? "🚀 메가 로켓 피버 발동! (30초 동전 폭포)"
                : ("🚀 메가 로켓 피버 충전 중 (" + feverCharge + "%)"), feverCharge >= 100, v -> {
            if (!DopamineEngine.consumeMegaFever(this)) {
                Toast.makeText(this, "낚시·보스 격파·무지출로 피버를 100% 채워보세요!", Toast.LENGTH_SHORT).show();
                return;
            }
            SsmHaptics.confirm(v);
            if (holder[0] != null) holder[0].dismiss();
            pendingStartMegaFever = true;
            open(Page.HOME);
        });
        if (feverCharge >= 100) {
            feverBtn.setBackground(ui.bevelRipple(GOLD, 14, 0xffd2891e, 0xffb36c1e));
            feverBtn.setTextColor(BRAND_DARK);
        }
        ui.add(box, feverBtn, 8);

        Button goWardrobe = ui.button("🎒 획득한 보상 장비 꾸미기·탈착하기", false, v -> {
            if (holder[0] != null) holder[0].dismiss();
            adventureTab = AdventureTab.WARDROBE;
            wardrobeFilter = WardrobeFilter.OWNED;
            scrollPositions[Page.ADVENTURE.ordinal()] = 0;
            renderPage();
        });
        ui.add(box, goWardrobe, 8);

        holder[0] = dialogBuilder().setTitle("🥚 절약 알 부화장 · 피버 액션")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 10개 산행 월드 & 스테이지 보스 지도 팝업 */
    private void showWorldMapDialog(SsmGameEngine.PlayerProfile profile) {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(14));
        box.addView(ui.text("각 스테이지 웨이브 10의 거대 보스를 격파하면 다음 스테이지가 즉시 해금돼요!", 12, MUTED, false));
        int highestCleared = IdleDefenseEngine.highestClearedStage(this);
        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < SsmGameEngine.WORLDS.size(); i++) {
            final int stageIdx = i;
            SsmGameEngine.WorldDef w = SsmGameEngine.WORLDS.get(i);
            IdleDefenseEngine.StageBossDef boss = IdleDefenseEngine.stageBossFor(i);
            boolean unlocked = IdleDefenseEngine.isStageUnlocked(this, i, profile.level());
            boolean cleared = highestCleared >= i;
            boolean active = w.id().equals(profile.selectedWorld());
            LinearLayout row = ui.row();
            row.setPadding(ui.dp(9), ui.dp(8), ui.dp(9), ui.dp(8));
            row.setBackground(ui.bevelShape(active ? LIME_SOFT : (unlocked ? SURFACE : MIST), 8,
                    active ? BRAND : LedgerUi.PIXEL_OUTLINE, 0xffbba07c));

            ImageView bossIv = new ImageView(this);
            android.graphics.Bitmap bossBmp = PixelCatSprites.stageBoss(i, 0);
            bossIv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bossBmp, ui.dp(40), ui.dp(38), false));
            bossIv.setBackground(ui.shape(w.grassColor(), 6, LedgerUi.PIXEL_OUTLINE));
            bossIv.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
            if (!unlocked) bossIv.setAlpha(0.45f);
            row.addView(bossIv, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(42)));

            LinearLayout copy = ui.column();
            copy.addView(ui.pixelLabel(String.format(Locale.KOREA, "STAGE %d · %s", stageIdx + 1, w.name()),
                    12, unlocked ? INK : MUTED));
            ui.add(copy, ui.text(String.format(Locale.KOREA, "👑 %s (%s) %s",
                    boss.name(), boss.aerial() ? "✈️공중" : "🐾지상", cleared ? "✅격파" : ""),
                    10.5f, cleared ? BRAND : MUTED, cleared), 2);
            ui.weight(row, copy, 8);

            if (active) {
                row.addView(ui.gameBadge("전투 중", BRAND, SURFACE, 0));
            } else if (unlocked) {
                Button select = ui.button("출격", false, v -> {
                    SsmHaptics.confirm(v);
                    if (holder[0] != null) holder[0].dismiss();
                    runOperation(() -> SsmGameEngine.selectWorld(this, w.id()),
                            String.format(Locale.KOREA, "STAGE %d · %s(으)로 출발!", stageIdx + 1, w.name()));
                });
                select.setTextSize(11.5f);
                select.setMinHeight(ui.dp(36));
                select.setMinimumHeight(ui.dp(36));
                row.addView(select);
            } else {
                row.addView(ui.gameBadge("보스/Lv." + w.requiredLevel(), SURFACE, MUTED, LINE));
            }
            ui.add(box, row, 7);
        }
        holder[0] = dialogBuilder().setTitle("🗺️ 10대 스테이지 & 거대 보스 지도")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 오늘의 절약 베팅 도전장 전용 팝업 */
    private void showWagerDialog(SsmGameEngine.PlayerProfile profile, LocalDate today) {
        AddictiveGameEngine.WagerStatus wagerStatus = AddictiveGameEngine.currentWagerStatus(this, today);
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(14));
        box.addView(ui.text("코인을 걸고 오늘 소비 목표를 지키면 다음 날 3배 잭팟(+35 XP)을 받아요!", 12, MUTED, false));
        final AlertDialog[] holder = new AlertDialog[1];

        if (wagerStatus != null && wagerStatus.state() == AddictiveGameEngine.WagerState.CLAIMABLE_WIN) {
            ui.add(box, ui.text(String.format(Locale.KOREA, "🎉 %s [%s] 성공!!",
                    wagerStatus.wagerDate(), wagerStatus.def().title()), 14, BRAND, true), 10);
            Button jackpot = ui.button("3배 잭팟 +" + wagerStatus.def().rewardCoins() + "● 수령!", true, v -> {
                SsmHaptics.confirm(v);
                if (holder[0] != null) holder[0].dismiss();
                runOperation(() -> AddictiveGameEngine.claimWagerJackpot(this, today),
                        "절약 베팅 성공! 3배 잭팟 +" + wagerStatus.def().rewardCoins() + " 코인을 받았어요!");
            });
            jackpot.setBackground(ui.bevelRipple(GOLD, 14, 0xffd2891e, 0xffb36c1e));
            jackpot.setTextColor(BRAND_DARK);
            ui.add(box, jackpot, 10);
        } else if (wagerStatus != null && wagerStatus.state() == AddictiveGameEngine.WagerState.ACTIVE_ON_TRACK) {
            ui.add(box, ui.text(String.format(Locale.KOREA, "⚔️ 진행 중: %s (성공 시 +%d●)",
                    wagerStatus.def().title(), wagerStatus.def().rewardCoins()), 14, BRAND_DARK, true), 10);
            ui.add(box, ui.text(String.format(Locale.KOREA, "현재 오늘 지출 %s · 자정까지 유지하면 내일 잭팟 수령!",
                    money(wagerStatus.todaySpend())), 12, BRAND, false), 4);
        } else {
            if (wagerStatus != null && (wagerStatus.state() == AddictiveGameEngine.WagerState.ACTIVE_FAILED
                    || wagerStatus.state() == AddictiveGameEngine.WagerState.SETTLED_LOST)) {
                ui.add(box, ui.text("이전 도전(" + wagerStatus.def().title() + ")은 아쉽게 실패했어요. 다시 도전해 볼까요?",
                        11, DANGER, true), 8);
                AddictiveGameEngine.clearSettledWager(this);
            }
            for (AddictiveGameEngine.WagerDef wd : AddictiveGameEngine.WAGERS) {
                boolean canStake = profile.coinBalance() >= wd.stakeCoins();
                LinearLayout wRow = ui.row();
                wRow.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
                wRow.setBackground(ui.shape(SOFT, 14, LINE));
                LinearLayout wCol = ui.column();
                wCol.addView(ui.text(wd.title(), 13, INK, true));
                ui.add(wCol, ui.text(String.format(Locale.KOREA, "%s · %d● → %d●",
                        wd.ruleDesc(), wd.stakeCoins(), wd.rewardCoins()), 11, MUTED, false), 2);
                ui.weight(wRow, wCol, 0);
                Button betBtn = ui.button(wd.stakeCoins() + "● 도전", canStake, v -> {
                    if (!canStake) {
                        Toast.makeText(this, "베팅할 코인이 부족해요", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    SsmHaptics.confirm(v);
                    if (holder[0] != null) holder[0].dismiss();
                    runOperation(() -> {
                        if (!AddictiveGameEngine.placeWager(this, wd.id(), today)) {
                            throw new IllegalStateException("베팅을 등록할 수 없어요");
                        }
                    }, wd.title() + " 시작! 자정까지 지켜내면 +" + wd.rewardCoins() + "●!");
                });
                if (canStake) {
                    betBtn.setBackground(ui.bevelRipple(GOLD, 12, 0xffd2891e, 0xffb36c1e));
                    betBtn.setTextColor(BRAND_DARK);
                }
                betBtn.setTextSize(11);
                betBtn.setMinHeight(ui.dp(36));
                betBtn.setMinimumHeight(ui.dp(36));
                wRow.addView(betBtn);
                ui.add(box, wRow, 8);
            }
        }
        holder[0] = dialogBuilder().setTitle("🎯 오늘의 절약 베팅 도전장")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    /** 장비 & 쉼터 세트 시너지 안내 팝업 */
    private void showSynergyDialog(SsmGameEngine.PlayerProfile profile, java.util.Set<String> placedCamp) {
        List<AddictiveGameEngine.SetSynergy> activeSyns = AddictiveGameEngine.activeSynergies(profile, placedCamp);
        java.util.Set<String> activeSynIds = new java.util.LinkedHashSet<>();
        for (AddictiveGameEngine.SetSynergy s : activeSyns) activeSynIds.add(s.id());
        java.util.Set<String> equippedGear = new java.util.LinkedHashSet<>();
        if (profile.equippedHat() != null) equippedGear.add(profile.equippedHat());
        if (profile.equippedScarf() != null) equippedGear.add(profile.equippedScarf());
        if (profile.equippedPack() != null) equippedGear.add(profile.equippedPack());

        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(14));
        box.addView(ui.text("같은 테마의 장비 3종을 착용하거나 캠핑 소품 3종을 배치하면 세트 버프가 발동해요!", 12, MUTED, false));
        for (AddictiveGameEngine.SetSynergy syn : AddictiveGameEngine.SYNERGIES) {
            boolean on = activeSynIds.contains(syn.id());
            java.util.Set<String> src = syn.isCampSet() ? placedCamp : equippedGear;
            int have = 0;
            for (String req : syn.requiredItemIds()) if (src.contains(req)) have++;
            LinearLayout sRow = ui.row();
            sRow.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
            sRow.setBackground(ui.shape(on ? LIME_SOFT : SOFT, 12, on ? BRAND : LINE));
            LinearLayout sCol = ui.column();
            sCol.addView(ui.text((on ? "✨ " : "") + syn.name(), 13, on ? BRAND_DARK : INK, true));
            ui.add(sCol, ui.text(syn.effectLabel(), 11, on ? BRAND : MUTED, false), 2);
            ui.weight(sRow, sCol, 0);
            sRow.addView(ui.gameBadge(on ? "발동 중" : (have + "/" + syn.requiredItemIds().size()),
                    on ? BRAND : SURFACE, on ? SURFACE : MUTED, on ? 0 : LINE));
            ui.add(box, sRow, 8);
        }
        dialogBuilder().setTitle("✨ 장비 · 쉼터 세트 시너지")
                .setView(dialogScroll(box))
                .setNegativeButton("닫기", null)
                .show();
    }

    private void showFishingDialog(SsmGameEngine.PlayerProfile profile, float coinMult) {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(10));
        TextView statusLine = ui.text("찌가 잠기고 '!! 입질 !!'이 뜨면 바로 화면을 탭하세요!", 12, MUTED, false);
        box.addView(statusLine);
        FishingMiniGameView fishView = new FishingMiniGameView(this, profile, coinMult, (caught, perfect, remain) -> {
            statusLine.setText(String.format(Locale.KOREA, "%s · 남은 티켓 %d장", caught.line(), remain));
            statusLine.setTextColor(caught.rare() ? BRAND : INK);
            refresh();
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, ui.dp(220));
        flp.topMargin = ui.dp(10);
        box.addView(fishView, flp);
        dialogBuilder().setTitle("🎣 달빛 호수 8비트 낚시터")
                .setView(box)
                .setNegativeButton("닫기", null)
                .show();
    }

    private long readFixedBudget() {
        return getSharedPreferences("visual_preferences", MODE_PRIVATE).getLong("fixed_budget_" + month, 0L);
    }

    private void showFixedBudgetDialog() {
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(22), 0, ui.dp(22), ui.dp(12));
        EditText amount = input("월 계획 고정비 (원)", InputType.TYPE_CLASS_NUMBER);
        long prev = readFixedBudget();
        if (prev > 0) amount.setText(String.valueOf(prev));
        form.addView(amount);
        dialogBuilder().setTitle("월 고정비 설정")
                .setMessage("월세·통신비·보험 등 계획된 고정비를 입력하면 변동비 기준으로 거지 키우기 산행 난이도를 계산해요.")
                .setView(form).setPositiveButton("저장", (d, w) -> {
                    long value = Math.max(0L, parseAmount(amount.getText().toString()));
                    getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                            .putLong("fixed_budget_" + month, value).apply();
                    refresh();
                }).setNeutralButton("초기화", (d, w) -> {
                    getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                            .remove("fixed_budget_" + month).apply();
                    refresh();
                }).setNegativeButton("취소", null).show();
    }

    private void showRecurringExpensesDialog() {
        List<RecurringExpenses.Item> items = RecurringExpenses.loadAll(this);
        long totalRecurring = RecurringExpenses.totalMonthlyAmount(this);
        LinearLayout list = ui.column();
        list.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(12));
        if (items.isEmpty()) {
            list.addView(ui.text("등록된 반복 고정지출이 없어요.\n월세·통신비·넷플릭스 등을 등록하면 매월 지정일에 자동 기입돼요.", 13, MUTED, false));
        } else {
            ui.add(list, ui.text("월 반복 고정지출 합계 · " + money(totalRecurring), 13, BRAND, true), 4);
            for (RecurringExpenses.Item item : items) {
                LinearLayout row = ui.row();
                row.setPadding(0, ui.dp(8), 0, ui.dp(8));
                LinearLayout infoCol = ui.column();
                infoCol.addView(ui.text(item.title(), 14, INK, true));
                ui.add(infoCol, ui.text(String.format(Locale.KOREA, "매월 %d일 · %s · %s",
                        item.dayOfMonth(), item.category(), money(item.amount())), 12, MUTED, false), 2);
                ui.weight(row, infoCol, 0);
                Button del = ui.button("삭제", false, v -> {
                    RecurringExpenses.remove(this, item.id());
                    Toast.makeText(this, item.title() + " 반복 지출을 삭제했어요", Toast.LENGTH_SHORT).show();
                    refresh();
                });
                del.setTextSize(12);
                del.setMinHeight(ui.dp(36));
                del.setMinimumHeight(ui.dp(36));
                row.addView(del);
                list.addView(row);
            }
        }
        AlertDialog.Builder builder = dialogBuilder().setTitle("반복 고정지출 관리")
                .setView(dialogScroll(list))
                .setPositiveButton("+ 추가", (d, w) -> showAddRecurringDialog())
                .setNegativeButton("닫기", null);
        if (totalRecurring > 0L) {
            builder.setNeutralButton("월 고정비에 반영", (d, w) -> {
                getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                        .putLong("fixed_budget_" + month, totalRecurring).apply();
                Toast.makeText(this, month.format(MONTH_FORMAT) + " 고정비를 " + money(totalRecurring) + "으로 반영했어요",
                        Toast.LENGTH_SHORT).show();
                refresh();
            });
        }
        builder.show();
    }

    private void showAddRecurringDialog() {
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(22), ui.dp(6), ui.dp(22), ui.dp(12));
        EditText title = input("항목 이름 (예: 월세, 넷플릭스)", InputType.TYPE_CLASS_TEXT);
        EditText amount = input("금액 (원)", InputType.TYPE_CLASS_NUMBER);
        EditText day = input("매월 결제일 (1~28)", InputType.TYPE_CLASS_NUMBER);
        day.setText(String.format(Locale.KOREA, "%d", 25));
        Spinner category = spinner(CATEGORIES, "구독");
        addField(form, "항목 이름", title);
        addField(form, "금액", amount);
        addField(form, "결제일 (1~28일)", day);
        addField(form, "분류", category);
        dialogBuilder().setTitle("반복 고정지출 추가")
                .setView(dialogScroll(form))
                .setPositiveButton("저장", (d, w) -> {
                    String name = title.getText().toString().trim();
                    long value = parseAmount(amount.getText().toString());
                    int dueDay = 1;
                    try { dueDay = Integer.parseInt(day.getText().toString().trim()); } catch (NumberFormatException ignored) { }
                    if (name.isEmpty() || value <= 0L) {
                        Toast.makeText(this, "이름과 금액을 정확히 입력해 주세요", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String selectedCat = String.valueOf(category.getSelectedItem());
                    int clampedDay = Math.max(1, Math.min(28, dueDay));
                    runOperation(() -> {
                        RecurringExpenses.add(this, name, value, selectedCat, clampedDay);
                        RecurringExpenses.applyDueForCurrentMonth(this, LocalDate.now());
                    }, name + " 반복 고정지출을 등록했어요");
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void renderSettings() {
        LinearLayout identity = ui.row();
        identity.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18));
        GradientDrawable idGrad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff2c1e17, 0xff432b1f, 0xff5a3927});
        idGrad.setCornerRadius(ui.dp(26));
        identity.setBackground(idGrad);
        ImageView catMark = new ImageView(this);
        SsmGameEngine.PlayerProfile setProf = snapshot != null && snapshot.profile != null
                ? snapshot.profile : SsmGameEngine.loadProfile(this);
        android.graphics.Bitmap catBmp = PixelCatSprites.cat(PixelCatSprites.Pose.HAPPY_0,
                setProf.equippedHat(), setProf.equippedScarf(), setProf.equippedPack(),
                DopamineEngine.selectedSkinId(this));
        catMark.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(catBmp, ui.dp(60), ui.dp(50), false));
        catMark.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        catMark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        identity.addView(catMark, new LinearLayout.LayoutParams(ui.dp(60), ui.dp(54)));
        LinearLayout copy = ui.column();
        LinearLayout titleLine = ui.row();
        titleLine.addView(ui.text("거지 키우기", 22, SURFACE, true));
        TextView ver = ui.pixelLabel("3.3", 11, BRAND_DARK);
        ver.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        ver.setBackground(ui.shape(GOLD, 99, 0));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
        vlp.setMarginStart(ui.dp(8));
        titleLine.addView(ver, vlp);
        copy.addView(titleLine);
        ui.add(copy, ui.text("거지 키우기의 소비 산행 · 아낄수록 가벼워지는 발걸음", 12, HERO_MUTED, false), 4);
        ui.weight(identity, copy, 14);
        ui.add(content, identity, 14);

        LinearLayout capture = settingsGroup("🔔 자동 기록 및 절약 알림");
        var state = PaymentNotificationListener.diagnostics(this);
        boolean access = isNotificationAccessEnabled();
        addSetting(capture, "알림 접근 설정", access ? state.connected() ? "수신 연결됨" : "연결 확인 필요" : "권한 필요",
                this::showNotificationAccessDisclosure);
        addSetting(capture, "기록할 앱 선택", "지원 출처 관리", this::showSourcePreferences);
        addSetting(capture, "연결 진단", "최근 수신과 저장 상태", this::showDiagnostics);
        addSetting(capture, "확인함", reviewLabel(), this::showReview);
        boolean budgetAlertOn = BudgetAlertHelper.isBudgetAlertEnabled(this);
        boolean notifPermOk = BudgetAlertHelper.hasNotificationPermission(this);
        addSetting(capture, "월 예산 80%·100% 경고 알림",
                budgetAlertOn ? (notifPermOk ? "켜짐 (당월 각 1회 알림)" : "켜짐 · 알림 권한 필요") : "꺼짐", () -> {
            boolean next = !budgetAlertOn;
            getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                    .putBoolean(BudgetAlertHelper.KEY_BUDGET_ALERT, next).apply();
            if (next && Build.VERSION.SDK_INT >= 33 && !BudgetAlertHelper.hasNotificationPermission(this)) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
            }
            refresh();
        });
        boolean digestOn = BudgetAlertHelper.isDailyDigestEnabled(this);
        addSetting(capture, "밤 9시 하루 정산 리마인더",
                digestOn ? (notifPermOk ? "켜짐 (매일 21:00 로컬 알림)" : "켜짐 · 알림 권한 필요") : "꺼짐", () -> {
            boolean next = !digestOn;
            getSharedPreferences("visual_preferences", MODE_PRIVATE).edit()
                    .putBoolean(BudgetAlertHelper.KEY_DAILY_DIGEST, next).apply();
            BudgetAlertHelper.scheduleDailyDigest(this, next);
            if (next && Build.VERSION.SDK_INT >= 33 && !BudgetAlertHelper.hasNotificationPermission(this)) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
            }
            Toast.makeText(this, next ? "매일 밤 9시 정산 리마인더를 켰어요" : "밤 9시 정산 리마인더를 껐어요",
                    Toast.LENGTH_SHORT).show();
            refresh();
        });
        ui.add(content, capture, 18);

        LinearLayout data = settingsGroup("📦 기록 관리 및 백업");
        addSetting(data, "월 예산 설정", month.format(MONTH_FORMAT), this::showBudgetDialog);
        addSetting(data, "월 고정비 설정", readFixedBudget() > 0 ? money(readFixedBudget()) : "미설정 (변동비 산행 기준)", this::showFixedBudgetDialog);
        int recurringCount = RecurringExpenses.loadAll(this).size();
        addSetting(data, "반복 고정지출 자동 기입", recurringCount > 0 ? recurringCount + "건 등록됨 · 매월 자동 기록" : "월세·구독·통신비 자동 등록",
                this::showRecurringExpensesDialog);
        addSetting(data, "기타 거래 스마트 자동 재분류", "밥상·편의점·약국·쇼핑 등 '기타' 거래 일괄 정리", () -> {
            io.execute(() -> {
                int updated;
                try (TransactionDb db = new TransactionDb(this)) {
                    updated = db.reclassifyOtherTransactions();
                }
                SsmWidgetHelper.updateAll(this);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    Toast.makeText(this, updated > 0
                            ? updated + "건의 '기타' 거래를 자동으로 분류했어요!"
                            : "자동 재분류할 '기타' 거래가 없어요", Toast.LENGTH_LONG).show();
                    refresh();
                });
            });
        });
        addSetting(data, "분류 관리", "내 분류 추가", this::showCategoryManager);
        addSetting(data, "암호화 백업", "비밀번호로 보호한 복구 파일 (도감·게임·고정지출 포함)", fileTools::exportBackup);
        addSetting(data, "백업 복원", "파일 검증 후 가져오기", fileTools::importBackup);
        addSetting(data, "CSV 내보내기", "선택한 파일에 거래 저장", fileTools::exportCsv);
        addSetting(data, "휴지통", "삭제한 거래 복원", this::showTrash);
        ui.add(content, data, 18);

        LinearLayout gamePrefs = settingsGroup("🎮 게임 및 모션 설정");
        var prefs = getSharedPreferences("visual_preferences", MODE_PRIVATE);
        boolean gyro = prefs.getBoolean("gyro_enabled", true);
        boolean haptic = prefs.getBoolean("haptic_enabled", true);
        boolean minimal = prefs.getBoolean("game_minimal", false);
        boolean sound = prefs.getBoolean("sound_enabled", false);
        addSetting(gamePrefs, "2.5D 자이로스코프 패럴랙스", gyro ? "사용 중" : "꺼짐", () -> {
            prefs.edit().putBoolean("gyro_enabled", !gyro).apply();
            refresh();
        });
        addSetting(gamePrefs, "햅틱 피드백", haptic ? "사용 중" : "꺼짐", () -> {
            prefs.edit().putBoolean("haptic_enabled", !haptic).apply();
            refresh();
        });
        addSetting(gamePrefs, "8비트 힐링 효과음", sound ? "켜짐 (점프·보물·짖음)" : "꺼짐", () -> {
            prefs.edit().putBoolean("sound_enabled", !sound).apply();
            refresh();
        });
        addSetting(gamePrefs, "게임 효과 최소화 모드", minimal ? "사용 중 (정적 장면)" : "꺼짐", () -> {
            prefs.edit().putBoolean("game_minimal", !minimal).apply();
            refresh();
        });
        addSetting(gamePrefs, "🔄 주인공·모험·쉼터 전체 초기화", "거래내역·예산은 그대로 두고 게임만 Lv.1 초기화", () -> {
            AlertDialog confirm = dialogBuilder()
                    .setTitle("주인공 · 모험 · 쉼터 초기화")
                    .setMessage("거래내역·예산·금융 알림 설정은 100% 그대로 유지하고,\n생활 레벨·코인·장비·도감·쉼터·전투 부대·방치 마을만 모두 Lv.1로 초기화할까요?")
                    .setNegativeButton("취소", null)
                    .setPositiveButton("초기화 실행", (d, w) -> {
                        SsmGameEngine.resetAllGameDataKeepingLedger(this);
                        checkedInThisSession = true;
                        persistentScene = null;
                        SsmWidgetHelper.updateAll(this);
                        Toast.makeText(this, "거래내역은 그대로 두고 주인공·모험·쉼터를 모두 초기화했어요!", Toast.LENGTH_LONG).show();
                        refresh();
                    })
                    .create();
            privateDialogs.track(confirm);
            confirm.show();
        });
        ui.add(content, gamePrefs, 18);

        LinearLayout privacy = settingsGroup("개인정보와 보안");
        addSetting(privacy, "금액 숨김", isAmountHidden() ? "사용 중" : "꺼짐", () -> {
            getSharedPreferences("visual_preferences", MODE_PRIVATE).edit().putBoolean("hide_amounts", !isAmountHidden()).apply();
            refresh();
        });
        addSetting(privacy, "앱 잠금", getSharedPreferences("visual_preferences", MODE_PRIVATE)
                .getBoolean("app_lock", false) ? "사용 중" : "꺼짐", this::toggleAppLock);
        addSetting(privacy, "데이터 처리 안내", "저장·공유·삭제", () -> info("데이터 처리 안내",
                "거래와 인식 원본은 이 기기의 앱 저장소에 저장됩니다. 알림은 선택한 출처에서만 처리합니다.\n\n"
                + "외부 연동을 켠 경우 정리된 거래 정보가 선택한 Calendar 또는 Notion으로 전송됩니다. "
                + "연동을 해제하면 이후 전송이 중지됩니다. 백업과 CSV는 직접 선택한 파일에 저장됩니다.\n\n"
                + "알림 원본은 다른 사람의 정보가 포함될 수 있으므로 공유 전에 확인해 주세요. "
                + "검수 보고·문의 자료를 자동으로 외부에 보내지 않습니다."));
        ui.add(content, privacy, 18);

        LinearLayout links = settingsGroup("외부 연동");
        long calendar = IntegrationSettings.calendarId(this);
        addSetting(links, "캘린더 연결", calendar < 0 ? "연결 안 됨" : "선택한 캘린더", this::configureCalendar);
        String notion = IntegrationSettings.notionDataSource(this);
        addSetting(links, "Notion 연결", notion == null ? "연결 안 됨" : "연결 설정됨", this::showNotionTokenDialog);
        addSetting(links, "동기화 상태", "성공·실패·대기 확인", this::showSyncStatus);
        ui.add(content, links, 18);
        ui.add(content, ui.text("상점·결제 앱의 알림 형식에 따라 확인이 필요할 수 있습니다.", 12, MUTED, false), 17);
        Button licenses = ui.button("오픈소스 라이선스", false, v -> showLicenses());
        ui.add(content, licenses, 10);
    }

    private LinearLayout settingsGroup(String title) {
        LinearLayout group = ui.card(16);
        group.addView(ui.heading(title, 16));
        return group;
    }

    private void addSetting(LinearLayout group, String title, String subtitle, Runnable action) {
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9));
        row.setMinimumHeight(ui.dp(56));
        row.setFocusable(true);
        row.setBackground(ui.ripple(SOFT, 14, LINE));
        row.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            action.run();
        });
        LinearLayout copy = ui.column();
        copy.addView(ui.text(title, 13, INK, true));
        ui.add(copy, ui.text(subtitle, 11, MUTED, false), 2);
        ui.weight(row, copy, 0);
        TextView arrow = ui.text("›", 20, BRAND, true);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow);
        ui.add(group, row, 7);
    }

    private String reviewLabel() {
        try (TransactionDb db = new TransactionDb(this)) { return db.reviewCount() + "건 확인 필요"; }
    }

    private void info(String title, String message) {
        dialogBuilder().setTitle(title).setMessage(message).setPositiveButton("확인", null).show();
    }

    private void showDiagnostics() {
        var state = PaymentNotificationListener.diagnostics(this);
        info("알림 연결 진단", "알림 접근 · " + (isNotificationAccessEnabled() ? "허용" : "권한 필요")
                + "\n수신 서비스 · " + (state.connected() ? "연결됨" : "연결되지 않음")
                + "\n최근 수신 · " + diagnosticTime(state.lastReceivedAt())
                + "\n최근 저장 · " + diagnosticTime(state.lastSavedAt())
                + "\n처리 결과 · " + state.lastResult()
                + "\n\n수신이 오래됐다는 사실만으로 연결 장애를 뜻하지 않습니다. "
                + "결제 앱 자체의 알림 설정과 절전 설정도 확인해 주세요.");
    }

    private String diagnosticTime(long value) { return value == 0 ? "아직 없음" : formatTime(value); }

    private void showSourcePreferences() {
        LinearLayout sources = ui.column();
        sources.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(16));
        for (var entry : PaymentNotificationListener.supportedSources().entrySet()) {
            Switch toggle = new Switch(this);
            toggle.setText(entry.getValue());
            toggle.setTextColor(INK);
            toggle.setMinimumHeight(ui.dp(52));
            toggle.setChecked(PaymentNotificationListener.isSourceEnabled(this, entry.getKey()));
            toggle.setOnCheckedChangeListener((v, checked) ->
                    PaymentNotificationListener.setSourceEnabled(this, entry.getKey(), checked));
            sources.addView(toggle);
        }
        dialogBuilder().setTitle("기록할 앱 선택")
                .setMessage("활성화한 출처의 결제 알림만 처리합니다. 출처별 실제 지원 형식은 검증을 계속하고 있습니다.")
                .setView(dialogScroll(sources)).setPositiveButton("완료", null).show();
    }

    private void configureCalendar() {
        if (!CalendarSync.hasPermission(this)) {
            ensureCalendarPermission();
            return;
        }
        List<CalendarSync.CalendarItem> calendars = CalendarSync.listWritableCalendars(this);
        if (calendars.isEmpty()) { info("캘린더 연결", "쓰기 가능한 캘린더가 없습니다. 기기에 계정을 추가한 뒤 다시 시도해 주세요."); return; }
        String[] names = calendars.stream().map(c -> c.displayName + " · " + c.accountName).toArray(String[]::new);
        dialogBuilder().setTitle("동기화할 캘린더").setItems(names, (d, index) -> {
            var selected = calendars.get(index);
            dialogBuilder().setTitle("동기화 범위")
                    .setMessage(selected.displayName + "에 저장할 거래 범위를 선택해 주세요.")
                    .setPositiveButton("새 거래부터", (a, b) -> {
                        runOperation(() -> IntegrationSettings.setCalendar(this, selected.id, false), "캘린더를 연결했습니다");
                    }).setNeutralButton("기존 거래 포함", (a, b) -> {
                        runOperation(() -> IntegrationSettings.setCalendar(this, selected.id, true), "기존 거래의 동기화를 예약했습니다");
                    }).setNegativeButton("취소", null).show();
        }).setNeutralButton("연결 해제", (d, w) -> {
            runOperation(() -> IntegrationSettings.disconnectCalendar(this), "캘린더 연결을 해제했습니다");
        }).setNegativeButton("취소", null).show();
    }

    private void showSyncStatus() {
        int pending;
        pending = SyncCoordinator.pendingCount(this);
        StringBuilder report = new StringBuilder("대기 항목 " + pending + "건");
        for (String target : IntegrationSettings.targets(this)) {
            var diagnostic = IntegrationSettings.diagnostics(this, target);
            report.append("\n\n").append(target.equals(NotionSync.TARGET) ? "Notion" : "Calendar")
                    .append("\n마지막 성공 · ").append(diagnosticTime(diagnostic.lastSuccessAt))
                    .append("\n마지막 오류 · ").append(diagnostic.lastError == null ? "없음" : diagnostic.lastError);
        }
        dialogBuilder().setTitle("동기화 상태").setMessage(report.toString())
                .setPositiveButton("다시 시도", (d, w) -> runOperation(() -> SyncCoordinator.retry(this), "동기화를 예약했습니다"))
                .setNegativeButton("닫기", null).show();
    }

    private void showCategoryManager() {
        LinearLayout fields = ui.column();
        fields.setPadding(ui.dp(22), 0, ui.dp(22), ui.dp(12));
        EditText category = input("새 분류 이름", InputType.TYPE_CLASS_TEXT);
        fields.addView(category);
        java.util.Set<String> custom = new java.util.HashSet<>(LedgerPreferences.customCategories(this));
        ui.add(fields, ui.text(custom.isEmpty() ? "추가한 분류가 없습니다" : String.join(" · ", custom), 13, MUTED, false), 12);
        AlertDialog dialog = dialogBuilder().setTitle("분류 관리").setView(fields)
                .setPositiveButton("추가", null).setNegativeButton("취소", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(v -> {
            String name = category.getText().toString().strip();
            if (name.isEmpty() || name.length() > 24) { category.setError("1–24자 이름을 입력해 주세요"); return; }
            custom.add(name);
            LedgerPreferences.saveCustomCategory(this, name);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private String[] categories() {
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>(Arrays.asList(CATEGORIES));
        names.addAll(LedgerPreferences.customCategories(this));
        return names.toArray(new String[0]);
    }

    private void showTrash() {
        LinearLayout rows = ui.column();
        rows.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(12));
        List<Transaction> trash;
        try (TransactionDb db = new TransactionDb(this)) { trash = db.getTrash(200); }
        if (trash.isEmpty()) rows.addView(ui.text("휴지통이 비어 있습니다", 15, MUTED, false));
        for (Transaction tx : trash) {
            addSetting(rows, tx.merchant, money(tx.amount) + " · " + formatTime(tx.occurredAt), () ->
                    dialogBuilder().setTitle("거래 복원").setMessage(tx.merchant + " 거래를 복원할까요?")
                            .setPositiveButton("복원", (d, w) -> {
                                runChange(() -> new TransactionRepository(this).restore(tx.transactionId), "거래를 복원했습니다");
                            }).setNegativeButton("취소", null).show());
        }
        dialogBuilder().setTitle("휴지통 · 최근 200건").setView(dialogScroll(rows)).setPositiveButton("닫기", null).show();
    }

    private void toggleAppLock() {
        boolean enabled = getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("app_lock", false);
        if (!AppUnlock.available(this)) {
            info("앱 잠금", "먼저 기기 설정에서 화면 잠금과 생체인증을 설정해 주세요.");
            return;
        }
        authenticating = true;
        unlockSignal = AppUnlock.request(this, () -> {
            authenticating = false;
            sessionUnlocked = true;
            getSharedPreferences("visual_preferences", MODE_PRIVATE).edit().putBoolean("app_lock", !enabled).apply();
            SsmWidgetHelper.updateAll(this);
            applySecureWindow(!enabled);
            ledgerShell.setVisibility(View.VISIBLE);
            ledgerVisible = false;
            showLedger(ledgerShell);
        }, () -> authenticating = false);
    }

    private void showLockScreen(FrameLayout shell) {
        timer.removeCallbacks(enterLedger);
        welcomeVisible = false;
        if (authenticating) return;
        LinearLayout locked = ui.column();
        locked.setGravity(Gravity.CENTER);
        locked.setPadding(ui.dp(28), ui.dp(28), ui.dp(28), ui.dp(28));
        locked.setBackgroundColor(PAPER);
        TextView lockHeading = ui.heading("거지 키우기를 잠금 해제해 주세요", 23);
        lockHeading.setGravity(Gravity.CENTER);
        locked.addView(lockHeading);
        ui.add(locked, ui.button("잠금 해제", true, v -> showLockScreen(shell)), 20);
        locked.setOnApplyWindowInsetsListener(this::applyInsets);
        setContentView(locked);
        locked.requestApplyInsets();
        applySecureWindow(true);
        authenticating = true;
        unlockSignal = AppUnlock.request(this, () -> {
            authenticating = false;
            sessionUnlocked = true;
            ledgerVisible = false;
            shell.setVisibility(View.VISIBLE);
            showLedger(shell);
        }, () -> authenticating = false);
    }

    private void applySecureWindow(boolean enabled) {
        if (enabled) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void showLicenses() {
        try (var stream = getAssets().open("material-icons-license.txt")) {
            info("Material Icons · Apache 2.0", new java.io.BufferedReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))
                    .lines().collect(java.util.stream.Collectors.joining("\n")));
        } catch (java.io.IOException error) { info("Material Icons", "Google Material Design Icons · Apache License 2.0"); }
    }

    private LinearLayout statusRow(String label, String state, boolean okay) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(42));
        ui.weight(row, ui.text(label, 13, INK, true), 0);
        TextView badge = ui.text(state, 12, okay ? BRAND_DARK : MUTED, true);
        badge.setPadding(ui.dp(9), ui.dp(4), ui.dp(9), ui.dp(4));
        badge.setBackground(ui.shape(okay ? SOFT : PAPER, 10, 0));
        row.addView(badge);
        return row;
    }

    private void renderReview() {
        LinearLayout intro = ui.card(18);
        intro.addView(ui.heading("기록을 한 번 더 확인해 주세요", 18));
        ui.add(intro, ui.text("중복 의심·이체·환불 등 확인이 필요한 거래입니다. 확정하기 전에는 소비 합계에 포함되지 않습니다.",
                13, MUTED, false), 6);
        ui.add(content, intro, 14);
        List<Transaction> pending;
        try (TransactionDb db = new TransactionDb(this)) { pending = db.getReview(visibleRows + 1); }
        if (pending.isEmpty()) {
            LinearLayout empty = ui.card(22);
            empty.addView(ui.heading("모두 확인했어요", 20));
            ui.add(empty, ui.text("새로운 확인 요청이 생기면 이곳에 표시됩니다.", 14, MUTED, false), 6);
            ui.add(content, empty, 14);
        }
        for (Transaction tx : pending.subList(0, Math.min(visibleRows, pending.size()))) {
            LinearLayout entry = ui.card(15);
            entry.addView(transactionRow(tx));
            ui.add(entry, ui.text(tx.reviewReason, 12, MUTED, false), 4);
            LinearLayout actions = ui.row();
            ui.weight(actions, ui.button("상세 확인", true, v -> showTransactionDetails(tx)), 0);
            ui.weight(actions, ui.button("확정", false, v -> {
                confirmTransaction(tx);
            }), 8);
            ui.add(entry, actions, 10);
            ui.add(content, entry, 12);
        }
        if (pending.size() > visibleRows) ui.add(content, ui.button("더 보기", false, v -> {
            visibleRows += PAGE_SIZE; renderPage();
        }), 12);
    }

    private void showTransactionDetails(Transaction tx) {
        LinearLayout detail = ui.column();
        detail.setPadding(ui.dp(22), ui.dp(6), ui.dp(22), ui.dp(12));
        detail.addView(ui.text(signedAmount(tx), 32, BRAND_DARK, true));
        ui.add(detail, ui.heading(tx.merchant, 20), 5);
        ui.add(detail, statusRow("거래 유형", kindLabel(tx.kind), true), 12);
        ui.add(detail, statusRow("분류", tx.category, true), 0);
        ui.add(detail, statusRow("결제수단", tx.paymentMethod, true), 0);
        ui.add(detail, statusRow("거래 시간", formatTime(tx.occurredAt), true), 0);
        ui.add(detail, statusRow("기록 상태", tx.status.equals(Transaction.STATUS_REVIEW) ? "확인 필요" : "확정", true), 0);
        ui.add(detail, statusRow("통계", tx.excluded ? "제외" : "유형·상태 기준 반영", !tx.excluded), 0);
        String source = PaymentNotificationListener.supportedSources().getOrDefault(tx.sourcePackage,
                tx.manual ? "직접 입력" : tx.sourcePackage);
        ui.add(detail, statusRow("알림 출처", source, true), 0);
        if (!tx.reviewReason.isBlank() && tx.status.equals(Transaction.STATUS_REVIEW)) {
            ui.add(detail, ui.text(tx.reviewReason, 13, MUTED, false), 8);
            ui.add(detail, ui.button("이 거래 확정", true, v -> {
                confirmTransaction(tx);
            }), 10);
        }
        if (tx.kind.equals(Transaction.TYPE_REFUND)) {
            ui.add(detail, ui.button(tx.originalTransactionId == null || tx.originalTransactionId.isBlank()
                    ? "원결제 연결" : "원결제 다시 선택", false, v -> chooseOriginal(tx)), 8);
        }
        List<Transaction> duplicates;
        int originals;
        int history;
        try (TransactionDb db = new TransactionDb(this)) {
            duplicates = db.getDuplicateCandidates(tx.transactionId, 8);
            originals = db.getNotificationEvents(tx.transactionId).size();
            history = db.getEditHistory(tx.transactionId).size();
        }
        if (!duplicates.isEmpty()) ui.add(detail, ui.button("중복 후보 " + duplicates.size() + "건 확인", false,
                v -> chooseDuplicate(tx, duplicates)), 8);
        ui.add(detail, ui.button("통계에서 " + (tx.excluded ? "다시 포함" : "제외"), false, v -> {
            runChange(() -> new TransactionRepository(this).setExcluded(tx.transactionId, !tx.excluded),
                    "통계 설정을 변경했습니다");
        }), 8);
        ui.add(detail, ui.button("인식 원본 확인 · " + originals + "개 알림", false,
                v -> showOriginalText(tx)), 8);
        ui.add(detail, ui.button("변경 이력 · " + history + "건", false, v -> showHistory(tx)), 8);
        dialogBuilder().setTitle("거래 상세").setView(dialogScroll(detail))
                .setPositiveButton("수정", (dialog, which) -> showTransactionForm(tx))
                .setNegativeButton("닫기", null)
                .setNeutralButton("삭제", (dialog, which) -> confirmDelete(tx)).show();
    }

    private void chooseDuplicate(Transaction duplicate, List<Transaction> candidates) {
        String[] names = candidates.stream().map(tx -> tx.merchant + " · " + money(tx.amount)
                + " · " + formatTime(tx.occurredAt)).toArray(String[]::new);
        dialogBuilder().setTitle("같은 결제를 선택해 주세요").setItems(names, (d, index) ->
                dialogBuilder().setTitle("중복 거래 합치기")
                        .setMessage("선택한 거래를 유지하고 이 거래의 알림 원본을 연결합니다. 합쳐진 거래는 휴지통에서 복원할 수 있습니다.")
                        .setPositiveButton("합치기", (dialog, w) -> {
                            runChange(() -> new TransactionRepository(this).mergeDuplicate(
                                    duplicate.transactionId, candidates.get(index).transactionId), "하나의 거래로 합쳤습니다");
                        }).setNegativeButton("취소", null).show()).setNegativeButton("취소", null).show();
    }

    private void chooseOriginal(Transaction refund) {
        List<Transaction> candidates;
        try (TransactionDb db = new TransactionDb(this)) {
            candidates = db.getTransactions(Math.max(0, refund.occurredAt - 180L * 86_400_000L),
                    refund.occurredAt + 1, Transaction.TYPE_EXPENSE, "", 200);
        }
        if (candidates.isEmpty()) { info("원결제 연결", "앞선 180일에 기록된 지출이 없습니다."); return; }
        String[] names = candidates.stream().map(tx -> tx.merchant + " · " + money(tx.amount)
                + " · " + formatTime(tx.occurredAt)).toArray(String[]::new);
        dialogBuilder().setTitle("환불의 원결제 선택").setItems(names, (d, index) -> {
            runChange(() -> new TransactionRepository(this).linkRefund(refund.transactionId, candidates.get(index).transactionId),
                    "원결제를 연결했습니다");
        }).setNegativeButton("취소", null).show();
    }

    private void showOriginalText(Transaction tx) {
        StringBuilder message = new StringBuilder();
        try (TransactionDb db = new TransactionDb(this)) {
            for (var event : db.getNotificationEvents(tx.transactionId)) {
                message.append(event.sourcePackage()).append(" · ").append(formatTime(event.receivedAt()))
                        .append("\n").append(maskSensitive(event.rawText())).append("\n\n");
            }
        }
        if (message.length() == 0) message.append(maskSensitive(tx.rawText));
        info("인식 원본 · 민감정보 가림", message.toString());
    }

    private String maskSensitive(String value) {
        return value.replaceAll("(?<![0-9])[0-9]{6,}(?![0-9])", "••••")
                .replaceAll("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+", "•••@•••");
    }

    private void showHistory(Transaction tx) {
        StringBuilder message = new StringBuilder();
        try (TransactionDb db = new TransactionDb(this)) {
            for (var item : db.getEditHistory(tx.transactionId)) {
                message.append(formatTime(item.changedAt())).append(" · ").append(item.action()).append("\n");
            }
        }
        info("변경 이력", message.length() == 0 ? "아직 변경된 내용이 없습니다." : message.toString());
    }

    private static String kindLabel(String kind) {
        return switch (kind) {
            case Transaction.TYPE_EXPENSE -> "지출";
            case Transaction.TYPE_INCOME -> "입금";
            case Transaction.TYPE_REFUND -> "환불";
            case Transaction.TYPE_TRANSFER -> "이체·충전";
            case Transaction.TYPE_REWARD -> "페이백·환급";
            default -> "거래";
        };
    }

    private void showTransactionForm(Transaction original) {
        boolean editing = original != null;
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(22), ui.dp(6), ui.dp(22), ui.dp(12));
        Spinner type = spinner(new String[]{"지출", "입금", "환불", "이체·충전", "페이백·환급"},
                editing ? kindLabel(original.kind) : "지출");
        EditText amount = input("금액", InputType.TYPE_CLASS_NUMBER);
        EditText merchant = input("사용처 / 보낸 사람", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        Spinner category = spinner(categories(), editing ? original.category : "기타");
        Spinner method = spinner(METHODS, editing ? original.paymentMethod : "기타");
        long[] occurredAt = {editing ? original.occurredAt : System.currentTimeMillis()};
        if (editing) {
            amount.setText(String.valueOf(original.amount));
            merchant.setText(original.merchant);
        }
        addField(form, "거래 유형", type);
        addField(form, "금액 (원)", amount);
        addField(form, "사용처 또는 보낸 사람", merchant);
        addField(form, "분류", category);
        addField(form, "결제수단", method);
        Button time = ui.button(getString(R.string.transaction_time, formatTime(occurredAt[0])), false,
                v -> pickTransactionTime(occurredAt, (Button) v));
        ui.add(form, time, 13);
        android.widget.CheckBox applySameMerchant = editing ? new android.widget.CheckBox(this) : null;
        if (applySameMerchant != null) {
            applySameMerchant.setText("같은 가맹점 기존 거래도 모두 이 분류로 변경");
            applySameMerchant.setTextColor(INK);
            applySameMerchant.setTextSize(13);
            ui.add(form, applySameMerchant, 8);
        }

        AlertDialog dialog = dialogBuilder()
                .setTitle(editing ? "거래 수정" : "거래 추가")
                .setView(dialogScroll(form))
                .setPositiveButton("저장", null)
                .setNegativeButton("취소", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            long value = parseAmount(amount.getText().toString());
            String name = merchant.getText().toString().strip();
            if (value <= 0) {
                amount.setError("0원보다 큰 금액을 입력해 주세요");
                amount.requestFocus();
                return;
            }
            if (name.isEmpty()) {
                merchant.setError("사용처 또는 보낸 사람을 입력해 주세요");
                merchant.requestFocus();
                return;
            }
            String direction = new String[]{Transaction.TYPE_EXPENSE, Transaction.TYPE_INCOME, Transaction.TYPE_REFUND,
                    Transaction.TYPE_TRANSFER, Transaction.TYPE_REWARD}[type.getSelectedItemPosition()];
            String selectedCategory = category.getSelectedItem().toString();
            String selectedMethod = method.getSelectedItem().toString();
            long pickedTime = occurredAt[0];
            boolean bulkApplyMerchant = applySameMerchant != null && applySameMerchant.isChecked();
            dialog.setCancelable(false);
            dialog.getButton(-2).setEnabled(false);
            dialog.getButton(-1).setEnabled(false);
            io.execute(() -> {
                try {
                    TransactionRepository repository = new TransactionRepository(this);
                    int bulkCount = 0;
                    if (editing) {
                        if (!repository.correct(original.transactionId, value, direction, name,
                                selectedCategory, selectedMethod, pickedTime)) {
                            throw new IllegalStateException("금액과 연결된 환불을 다시 확인해 주세요.");
                        }
                        if (bulkApplyMerchant) {
                            try (TransactionDb db = new TransactionDb(this)) {
                                bulkCount = db.updateCategoryForMerchant(name, selectedCategory);
                            }
                        }
                    } else {
                        repository.createManual(value, direction, name, selectedCategory, selectedMethod, pickedTime);
                    }
                    BudgetAlertHelper.checkAndNotifyBudgetThreshold(this);
                    final int finalBulkCount = bulkCount;
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        if (!editing) {
                            month = YearMonth.from(Instant.ofEpochMilli(pickedTime).atZone(ZoneId.systemDefault()));
                            analysisWeek = -1;
                            transactionWeek = -1;
                            query = "";
                            filter = Filter.ALL;
                            transactionCategory = null;
                            consumptionOnly = false;
                            visibleRows = PAGE_SIZE;
                            results = null;
                        }
                        dialog.dismiss();
                        refresh();
                        if (canShowSensitive()) {
                            String msg = editing
                                    ? (finalBulkCount > 0 ? "수정 완료 · 같은 가맹점 " + finalBulkCount + "건도 함께 분류했어요" : "수정했습니다")
                                    : "거래를 저장했습니다";
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception error) {
                    runOnUiThread(() -> {
                        if (isDestroyed() || !canShowSensitive()) return;
                        dialog.setCancelable(true);
                        dialog.getButton(-2).setEnabled(true);
                        dialog.getButton(-1).setEnabled(true);
                        amount.setError(error.getMessage() == null ? "거래를 저장하지 못했습니다" : error.getMessage());
                    });
                }
            });
        }));
        dialog.show();
    }

    private void addField(LinearLayout parent, String label, View input) {
        TextView name = ui.text(label, 12, MUTED, true);
        input.setId(View.generateViewId());
        name.setLabelFor(input.getId());
        ui.add(parent, name, 8);
        ui.add(parent, input, 3);
    }

    private ScrollView dialogScroll(LinearLayout inner) {
        ScrollView formScroll = new ScrollView(this);
        formScroll.addView(inner);
        formScroll.setVerticalScrollBarEnabled(false);
        return formScroll;
    }

    private EditText input(String hint, int type) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setHintTextColor(MUTED);
        field.setTextColor(INK);
        field.setTextSize(16);
        field.setInputType(type);
        field.setSingleLine(true);
        field.setMinimumHeight(ui.dp(50));
        field.setPadding(ui.dp(13), ui.dp(8), ui.dp(13), ui.dp(8));
        field.setBackground(ui.shape(SURFACE, 12, LINE));
        field.setOnFocusChangeListener((v, focused) ->
                v.setBackground(ui.shape(SURFACE, 12, focused ? BRAND_DARK : LINE)));
        return field;
    }

    private Spinner spinner(String[] options, String selected) {
        List<String> existing = Arrays.asList(options);
        if (!existing.contains(selected)) {
            options = Arrays.copyOf(options, options.length + 1);
            options[options.length - 1] = selected;
        }
        Spinner spinner = new Spinner(this, Spinner.MODE_DROPDOWN);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Arrays.asList(options).indexOf(selected));
        spinner.setMinimumHeight(ui.dp(48));
        spinner.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        spinner.setBackgroundTintList(ColorStateList.valueOf(BRAND_DARK));
        return spinner;
    }

    private void pickTransactionTime(long[] time, Button target) {
        var selected = Instant.ofEpochMilli(time[0]).atZone(ZoneId.systemDefault());
        privateDialogs.track(new DatePickerDialog(this, (dateView, year, monthOfYear, day) -> {
            LocalDate date = LocalDate.of(year, monthOfYear + 1, day);
            privateDialogs.track(new TimePickerDialog(this, (timeView, hour, minute) -> {
                time[0] = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                target.setText(getString(R.string.transaction_time, formatTime(time[0])));
            }, selected.getHour(), selected.getMinute(), true)).show();
        }, selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth())).show();
    }

    private void confirmDelete(Transaction tx) {
        LinearLayout fields = ui.column();
        fields.setPadding(ui.dp(22), 0, ui.dp(22), ui.dp(10));
        android.widget.CheckBox remote = new android.widget.CheckBox(this);
        remote.setText("연결된 외부 항목도 삭제");
        remote.setTextColor(INK);
        fields.addView(remote);
        dialogBuilder().setTitle("거래를 휴지통으로 이동")
                .setMessage(tx.merchant + " 거래를 이동할까요? 휴지통에서 복원할 수 있습니다.")
                .setView(fields).setPositiveButton("이동", (dialog, which) -> {
                    boolean deleteRemotely = remote.isChecked();
                    runChange(() -> new TransactionRepository(this).delete(tx.transactionId, deleteRemotely), "휴지통으로 이동했습니다");
                }).setNegativeButton("취소", null).show();
    }

    private void showNotificationAccessDisclosure() {
        dialogBuilder()
                .setTitle("알림 접근")
                .setMessage("거지 키우기는 결제·입금 알림에서 금액과 가맹점 등을 읽어 이 기기의 가계부에 저장합니다. 외부 연동을 직접 설정한 경우에는 연결한 서비스에 거래가 동기화됩니다.")
                .setPositiveButton("설정으로 이동", (dialog, which) ->
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNegativeButton("취소", null)
                .show();
    }

    private void showNotionTokenDialog() {
        LinearLayout fields = ui.column();
        fields.setPadding(ui.dp(22), 0, ui.dp(22), ui.dp(10));
        EditText token = input("Integration token", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText dataSource = input("데이터소스 ID", InputType.TYPE_CLASS_TEXT);
        String existing = IntegrationSettings.notionDataSource(this);
        if (existing != null) dataSource.setText(existing);
        addField(fields, "인증 토큰", token);
        addField(fields, "내 데이터소스", dataSource);
        android.widget.CheckBox history = new android.widget.CheckBox(this);
        history.setText("기존 확정 거래도 동기화");
        fields.addView(history);
        AlertDialog dialog = dialogBuilder().setTitle("Notion 연결")
                .setMessage("데이터소스를 Integration에 공유한 뒤 연결해 주세요. 제목·금액·결제일·카테고리·결제수단·transaction_id 속성을 검사합니다.")
                .setView(dialogScroll(fields)).setPositiveButton("연결 확인", null)
                .setNeutralButton("연결 해제", (d, w) -> runOperation(() -> IntegrationSettings.disconnectNotion(this), "Notion 연결을 해제했습니다"))
                .setNegativeButton("취소", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(v -> {
            String secret = token.getText().toString().strip();
            String id = dataSource.getText().toString().strip();
            if (secret.isBlank() || id.isBlank()) { dataSource.setError("토큰과 데이터소스 ID를 입력해 주세요"); return; }
            boolean includeHistory = history.isChecked();
            dialog.getButton(-1).setEnabled(false);
            io.execute(() -> {
                try {
                    NotionSync.validateConnection(secret, id);
                    IntegrationSettings.setNotion(this, secret, id, includeHistory);
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        token.getText().clear();
                        dialog.dismiss();
                        refresh();
                        Toast.makeText(this, "Notion 연결을 확인했습니다", Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception error) {
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        dialog.getButton(-1).setEnabled(true);
                        dataSource.setError(error.getMessage() == null ? "연결할 수 없습니다" : error.getMessage());
                    });
                }
            });
        }));
        dialog.show();
    }

    private interface Operation { void run() throws Exception; }

    private void runOperation(Operation operation, String success) {
        io.execute(() -> {
            try {
                operation.run();
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    refresh();
                    if (canShowSensitive()) Toast.makeText(this, success, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isDestroyed() && canShowSensitive()) info("처리할 수 없습니다", error.getMessage() == null ? "잠시 후 다시 시도해 주세요." : error.getMessage());
                });
            }
        });
    }

    private void runChange(java.util.function.BooleanSupplier mutation, String success) {
        runOperation(() -> {
            if (!mutation.getAsBoolean()) throw new IllegalStateException("거래 상태가 바뀌었거나 조건을 충족하지 않습니다. 다시 확인해 주세요.");
        }, success);
    }

    private void confirmTransaction(Transaction tx) {
        if (tx.kind.equals(Transaction.TYPE_REFUND) && (tx.originalTransactionId == null || tx.originalTransactionId.isBlank())) {
            chooseOriginal(tx);
        } else {
            runChange(() -> new TransactionRepository(this).confirm(tx.transactionId), "거래를 확정했습니다");
        }
    }

    private void ensureCalendarPermission() {
        if (CalendarSync.hasPermission(this)) {
            SyncCoordinator.schedule(this);
            Toast.makeText(this, "캘린더 접근이 허용되어 있습니다.", Toast.LENGTH_SHORT).show();
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, REQ_CALENDAR);
        }
    }

    private boolean isNotificationAccessEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (enabled == null) return false;
        ComponentName component = new ComponentName(this, PaymentNotificationListener.class);
        return Arrays.stream(enabled.split(":")).map(ComponentName::unflattenFromString).anyMatch(component::equals);
    }

    private long monthStart() { return millis(month.atDay(1)); }
    private long monthEnd() { return millis(month.plusMonths(1).atDay(1)); }
    private static long millis(LocalDate date) { return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
    private boolean isAmountHidden() { return getSharedPreferences("visual_preferences", MODE_PRIVATE).getBoolean("hide_amounts", false); }
    private String money(long amount) { return isAmountHidden() ? "•••• 원" : won.format(amount) + "원"; }
    private String signedAmount(Transaction tx) {
        if (tx.kind.equals(Transaction.TYPE_TRANSFER)) return money(tx.amount);
        return (tx.isExpense() ? "−" : "+") + money(tx.amount);
    }
    private static String formatTime(long value) { return TIME_FORMAT.format(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault())); }

    private long parseAmount(String value) {
        try {
            return Long.parseLong(value.replace(",", "").strip());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}
