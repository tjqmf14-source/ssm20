package com.ssm.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 지출냥이 16비트 레트로 픽셀 RPG UI 디자인 시스템:
 * - 양피지 스크롤 & 참나무/흑요석 2중 외곽선 + 4dp 아케이드 입체 베벨 + 픽셀 코너
 * - 16×16 / 14×14 도트 전용 내비게이션 & 카테고리 아이템 아이콘 (안티앨리어싱 OFF)
 */
final class LedgerUi {
    static final int PAPER = 0xfff2e6cf;       // Antique RPG Parchment
    static final int SURFACE = 0xfffff9eb;     // Warm Scroll Cream
    static final int INK = 0xff21150e;         // Deep Pixel Espresso
    static final int MUTED = 0xff6e5846;       // Warm Wood Taupe
    static final int BRAND = 0xffe05d22;       // Arcade Flame Terracotta
    static final int BRAND_DARK = 0xff261914;  // Obsidian Oak Frame
    static final int BRAND_TINT = 0xffffe7c7;  // Golden Apricot Tint
    static final int SOFT = 0xffefe1c6;        // Recessed Parchment Slot
    static final int LIME = 0xfff6a728;        // Burnished RPG Amber
    static final int GOLD = 0xfff8cc46;        // Pixel Coin Gold
    static final int LIME_SOFT = 0xfffff3d4;   // Bright Quest Cream
    static final int LIME_LINE = 0xffd19d47;   // Gold-Trim Border
    static final int MIST = 0xffe8d8bc;        // Aged Scroll Border
    static final int LINE = 0xffb89870;        // Crisp Oak Outline
    static final int DANGER = 0xffd93d3d;      // Arcade Crimson HP
    static final int HERO_MUTED = 0xfff5dfc6;  // Parchment Text on Dark Wood
    static final int PIXEL_OUTLINE = 0xff1e120b;

    private static Typeface cachedPixelRegular;
    private static Typeface cachedPixelBold;
    private static boolean pixelFontLoaded;
    private final Context context;

    LedgerUi(Context context) {
        this.context = context;
    }

    /** 앱 전역 고가독성 픽셀 RPG 한글 폰트 (갈무리11 정체 + 전용 볼드체, 가짜 볼드 번짐 0%!). */
    static Typeface pixelTypeface(Context context) {
        return pixelTypeface(context, true);
    }

    static Typeface pixelTypeface(Context context, boolean bold) {
        if (!pixelFontLoaded) {
            pixelFontLoaded = true;
            if (context != null) {
                try {
                    cachedPixelRegular = Typeface.createFromAsset(context.getAssets(), "fonts/galmuri11.ttf");
                    cachedPixelBold = Typeface.createFromAsset(context.getAssets(), "fonts/galmuri11_bold.ttf");
                } catch (Exception ignored) {
                    cachedPixelRegular = Typeface.MONOSPACE;
                    cachedPixelBold = Typeface.DEFAULT_BOLD;
                }
            }
        }
        if (bold) return cachedPixelBold != null ? cachedPixelBold : Typeface.DEFAULT_BOLD;
        return cachedPixelRegular != null ? cachedPixelRegular : Typeface.MONOSPACE;
    }

    TextView text(String label, float size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(Math.max(13.5f, size + 2.2f));
        view.setTextColor(color);
        view.setTypeface(pixelTypeface(context, bold), Typeface.NORMAL);
        view.setLetterSpacing(0.01f);
        return view;
    }

    /** Retro pixel-flavored label for RPG levels, coins, damage, badges, and menus. */
    TextView pixelLabel(String label, float size, int color) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(Math.max(12.5f, size + 2.2f));
        view.setTextColor(color);
        view.setTypeface(pixelTypeface(context, true), Typeface.NORMAL);
        view.setLetterSpacing(0.01f);
        return view;
    }

    TextView heading(String label, float size) {
        TextView view = text(label, size, INK, true);
        view.setLetterSpacing(-0.02f);
        view.setAccessibilityHeading(true);
        return view;
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setBaselineAligned(false);
        return layout;
    }

    LinearLayout card(int padding) {
        return gamePanel(SURFACE, PIXEL_OUTLINE, 0xffc4a57c, 8, padding);
    }

    LinearLayout bentoCard(int fill, int stroke, int padding) {
        int border = stroke != 0 ? stroke : PIXEL_OUTLINE;
        int shadow = (fill == BRAND_DARK) ? 0xff120a07 : 0xffbca07a;
        return gamePanel(fill, border, shadow, 8, padding);
    }

    /** 16비트 픽셀 RPG 3단 프레임 패널 (검정 픽셀 외곽 + 입체 하단 4dp 베벨 + 상단 광택). */
    LinearLayout gamePanel(int fill, int stroke, int shadowColor, int radius, int padding) {
        LinearLayout layout = column();
        int p = dp(padding);
        layout.setPadding(p, p, p, p + (padding > 0 ? dp(4) : 0));
        int pixelRad = Math.min(radius, 8);
        layout.setBackground(bevelShape(fill, pixelRad, stroke != 0 ? stroke : PIXEL_OUTLINE, shadowColor));
        return layout;
    }

    /** 아케이드 RPG 타일 버튼 (3D 눌림 베벨 + 픽셀 코너 + 햅틱 스프링). */
    LinearLayout gameTile(int fill, int stroke, int shadowColor, int padding) {
        LinearLayout tile = column();
        int p = dp(padding);
        tile.setPadding(p, p, p, p + dp(4));
        tile.setBackground(bevelRipple(fill, 7, stroke != 0 ? stroke : PIXEL_OUTLINE, shadowColor));
        SsmHaptics.attachSpringPress(tile, 0.95f);
        return tile;
    }

    /** 핀터레스트 게임 로비 스타일 부드러운 3D 플로팅 타일 (테이블 박스 느낌 제거 · 둥근 게임 버튼!). */
    Drawable softGameSurface(int fill, int shadowColor, int radiusDp) {
        GradientDrawable base = new GradientDrawable();
        base.setColor(shadowColor);
        base.setCornerRadius(dp(radiusDp));

        GradientDrawable top = new GradientDrawable();
        top.setColor(fill);
        top.setCornerRadius(dp(radiusDp));

        GradientDrawable gloss = new GradientDrawable();
        gloss.setColor(0x00000000);
        gloss.setCornerRadius(dp(Math.max(4, radiusDp - 2)));
        gloss.setStroke(Math.max(1, dp(1.2f)), 0x44ffffff);

        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, top, gloss});
        layer.setLayerInset(1, 0, 0, 0, dp(4));
        layer.setLayerInset(2, dp(2), dp(2), dp(2), dp(6));
        return layer;
    }

    RippleDrawable softGameRipple(int fill, int shadowColor, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(SURFACE);
        mask.setCornerRadius(dp(radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(0x33ffd452),
                softGameSurface(fill, shadowColor, radiusDp), mask);
    }

    /** 둥근 게임 캡슐 배지 (큰 가독성 11.5sp). */
    TextView gamePill(String label, int fill, int textColor) {
        TextView pill = pixelLabel(label, 11.5f, textColor);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(99));
        pill.setBackground(bg);
        return pill;
    }

    /**
     * 네모 박스 0%! 진짜 모바일 픽셀 RPG HUD 스타일 플로팅 픽셀 아이콘 버튼:
     * - 배경 박스 없이 54dp 대형 픽셀아트 아이콘 + 은은한 바닥 그림자 + 우상단 알림 배지 + 14sp 굵은 라벨!
     */
    LinearLayout floatingPixelAction(PixelMenuIcons.Id iconId, String title, String badgeText,
                                     int badgeFill, int badgeTextCol, boolean highlightGlow,
                                     View.OnClickListener onClick) {
        return floatingSpriteAction(PixelMenuIcons.get(iconId), 54, 54, title, badgeText,
                badgeFill, badgeTextCol, highlightGlow, onClick);
    }

    /** 임의의 픽셀 비트맵(보스·동물·아이템·메뉴 아이콘)을 네모 박스 없이 자유롭게 띄우는 게임 오브젝트 버튼 (4열 밀착 최적화). */
    LinearLayout floatingSpriteAction(android.graphics.Bitmap bmp, int iconWdp, int iconHdp,
                                      String title, String badgeText,
                                      int badgeFill, int badgeTextCol, boolean highlightGlow,
                                      View.OnClickListener onClick) {
        LinearLayout wrap = column();
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(dp(2), dp(5), dp(2), dp(7));

        android.widget.FrameLayout stage = new android.widget.FrameLayout(context);
        int stageH = dp(iconHdp + 10);

        // 1. 오브젝트 바닥 그림자 (네모 박스 대신 3D 게임 바닥 타원 그림자!)
        View shadow = new View(context);
        GradientDrawable shBg = new GradientDrawable();
        shBg.setShape(GradientDrawable.OVAL);
        shBg.setColor(highlightGlow ? 0x55f8cc46 : 0x262b1d16);
        shadow.setBackground(shBg);
        android.widget.FrameLayout.LayoutParams slp = new android.widget.FrameLayout.LayoutParams(
                dp(highlightGlow ? iconWdp + 6 : Math.max(24, iconWdp - 8)),
                dp(highlightGlow ? iconHdp + 2 : 10),
                highlightGlow ? Gravity.CENTER : (Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        stage.addView(shadow, slp);

        // 2. 선명한 도트 픽셀 스프라이트 (PixelSpriteView로 메모리 낭비 없이 100% 칼같은 도트!)
        PixelSpriteView iv = new PixelSpriteView(context, bmp);
        stage.addView(iv, new android.widget.FrameLayout.LayoutParams(
                dp(iconWdp), dp(iconHdp), Gravity.CENTER));

        // 3. 우상단 플로팅 알림 배지 (있을 때만)
        if (badgeText != null && !badgeText.isEmpty()) {
            TextView b = pixelLabel(badgeText, 10f, badgeTextCol);
            b.setPadding(dp(5), dp(1), dp(5), dp(1));
            GradientDrawable bBg = new GradientDrawable();
            bBg.setColor(badgeFill);
            bBg.setCornerRadius(dp(99));
            bBg.setStroke(Math.max(2, dp(1.2f)), PIXEL_OUTLINE);
            b.setBackground(bBg);
            b.setMaxLines(1);
            stage.addView(b, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END));
        }
        wrap.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, stageH));

        // 4. 크고 또렷한 도트 한글 라벨!
        TextView titleTv = text(title, 13f, BRAND_DARK, true);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(3);
        wrap.addView(titleTv, tlp);

        wrap.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            if (onClick != null) onClick.onClick(v);
        });
        SsmHaptics.attachSpringPress(wrap, 0.90f);
        return wrap;
    }

    /** 세련된 여백 + 1dp 은은한 픽셀 헤어라인 구분선 (무겁고 굵은 갈색 줄 완전 삭제!). */
    View woodShelfPlank() {
        LinearLayout wrap = column();
        wrap.setPadding(dp(12), dp(4), dp(12), dp(4));
        View hairline = new View(context);
        hairline.setBackgroundColor(0x1f2b1d16);
        wrap.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        return wrap;
    }

    /** 감각적인 16비트 픽셀 RPG 섹션 헤더 (작은 황금 픽셀 다이아몬드 + 큰 도트 타이틀 + 우측 상태 캡슐). */
    LinearLayout sectionRibbon(String title, String badgeText, int badgeFill, int badgeTextCol) {
        LinearLayout r = row();
        r.setPadding(dp(2), dp(4), dp(2), dp(4));
        View diamond = new View(context);
        diamond.setBackground(shape(GOLD, 2, PIXEL_OUTLINE));
        diamond.setRotation(45f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dlp.setMarginEnd(dp(8));
        r.addView(diamond, dlp);
        weight(r, heading(title, 15.5f), 0);
        if (badgeText != null && !badgeText.isEmpty()) {
            r.addView(gamePill(badgeText, badgeFill, badgeTextCol));
        }
        return r;
    }

    /** 아이콘 중심의 대형 게임 오브젝트 타일 (큰 이모지/스프라이트 + 1줄 타이틀 + 미니 알림 캡슐). */
    LinearLayout gameIconTile(String emoji, String title, String badgeText,
                              int fill, int shadowColor, int badgeFill, int badgeTextCol,
                              View.OnClickListener onClick) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(8), dp(10), dp(8), dp(12));
        tile.setBackground(softGameRipple(fill, shadowColor, 18));

        if (badgeText != null && !badgeText.isEmpty()) {
            TextView badge = gamePill(badgeText, badgeFill, badgeTextCol);
            badge.setMaxLines(1);
            badge.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tile.addView(badge, new LinearLayout.LayoutParams(-2, -2));
        }

        TextView iconTv = text(emoji, 30, INK, false);
        iconTv.setGravity(Gravity.CENTER);
        iconTv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-2, -2);
        ilp.topMargin = dp(4);
        tile.addView(iconTv, ilp);

        TextView titleTv = text(title, 12.5f, fill == BRAND_DARK ? SURFACE : BRAND_DARK, true);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(4);
        tile.addView(titleTv, tlp);

        tile.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            if (onClick != null) onClick.onClick(v);
        });
        SsmHaptics.attachSpringPress(tile, 0.94f);
        return tile;
    }

    /** 픽셀 아트 비트맵 기반 대형 게임 오브젝트 타일 (보스/동물/유물 스프라이트 100% 선명 렌더링). */
    LinearLayout gameSpriteTile(android.graphics.Bitmap sprite, int spriteWdp, int spriteHdp,
                                String title, String badgeText,
                                int fill, int shadowColor, int badgeFill, int badgeTextCol,
                                View.OnClickListener onClick) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(8), dp(10), dp(8), dp(12));
        tile.setBackground(softGameRipple(fill, shadowColor, 18));

        if (badgeText != null && !badgeText.isEmpty()) {
            TextView badge = gamePill(badgeText, badgeFill, badgeTextCol);
            badge.setMaxLines(1);
            badge.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tile.addView(badge, new LinearLayout.LayoutParams(-2, -2));
        }

        ImageView iv = new ImageView(context);
        iv.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(sprite, dp(spriteWdp), dp(spriteHdp), false));
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(spriteWdp + 6), dp(spriteHdp + 4));
        ilp.topMargin = dp(5);
        tile.addView(iv, ilp);

        TextView titleTv = text(title, 12.5f, fill == BRAND_DARK ? SURFACE : BRAND_DARK, true);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(5);
        tile.addView(titleTv, tlp);

        tile.setOnClickListener(v -> {
            SsmHaptics.tick(v);
            if (onClick != null) onClick.onClick(v);
        });
        SsmHaptics.attachSpringPress(tile, 0.94f);
        return tile;
    }

    /** 각진 픽셀 RPG 스탯/칭호 배지. */
    TextView gameBadge(String label, int fill, int textColor, int stroke) {
        TextView badge = pixelLabel(label, 11, textColor);
        badge.setPadding(dp(8), dp(4), dp(8), dp(4));
        badge.setBackground(shape(fill, 5, stroke != 0 ? stroke : PIXEL_OUTLINE));
        return badge;
    }

    Button button(String label, boolean emphasized, View.OnClickListener action) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14.5f);
        button.setTypeface(pixelTypeface(context, true), Typeface.NORMAL);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(12), dp(6), dp(12), dp(9));
        button.setTextColor(emphasized ? SURFACE : INK);
        button.setBackground(emphasized
                ? bevelRipple(BRAND, 6, PIXEL_OUTLINE, 0xff8a300d)
                : bevelRipple(SURFACE, 6, PIXEL_OUTLINE, 0xffbba07c));
        button.setStateListAnimator(null);
        button.setOnClickListener(action);
        SsmHaptics.attachSpringPress(button, 0.95f);
        return button;
    }

    GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        int crispR = radius >= 90 ? 10 : Math.min(radius, 7);
        background.setCornerRadius(dp(crispR));
        if (stroke != 0) background.setStroke(Math.max(2, dp(1.6f)), stroke);
        return background;
    }

    /** 레트로 16비트 아케이드 3단 입체 드로어블 (짙은 픽셀 외곽선 + 4dp 하단 입체 턱 + 내부 광택). */
    Drawable bevelShape(int fill, int radius, int stroke, int shadowColor) {
        int crispR = radius >= 90 ? 10 : Math.min(radius, 8);
        int outerBorder = stroke != 0 ? stroke : PIXEL_OUTLINE;

        GradientDrawable base = new GradientDrawable();
        base.setColor(shadowColor != 0 ? shadowColor : 0xff75583c);
        base.setCornerRadius(dp(crispR));
        base.setStroke(Math.max(2, dp(1.8f)), PIXEL_OUTLINE);

        GradientDrawable top = new GradientDrawable();
        top.setColor(fill);
        top.setCornerRadius(dp(crispR));
        top.setStroke(Math.max(2, dp(1.6f)), outerBorder);

        GradientDrawable shine = new GradientDrawable();
        shine.setColor(0x00000000);
        shine.setCornerRadius(dp(Math.max(2, crispR - 1)));
        shine.setStroke(Math.max(1, dp(1f)), 0x38ffffff);

        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, top, shine});
        layer.setLayerInset(1, 0, 0, 0, dp(4));
        layer.setLayerInset(2, dp(2), dp(2), dp(2), dp(6));
        return layer;
    }

    RippleDrawable bevelRipple(int fill, int radius, int stroke, int shadowColor) {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffd452),
                bevelShape(fill, radius, stroke, shadowColor), shape(SURFACE, radius, 0));
    }

    RippleDrawable ripple(int fill, int radius, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(0x28ffd452),
                shape(fill, radius, stroke), shape(SURFACE, radius, 0));
    }

    void add(LinearLayout parent, View view, int topGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topGap);
        parent.addView(view, lp);
    }

    void weight(LinearLayout parent, View view, int startGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMarginStart(dp(startGap));
        parent.addView(view, lp);
    }

    View divider() {
        View divider = new View(context);
        divider.setMinimumHeight(dp(2));
        divider.setBackgroundColor(LINE);
        return divider;
    }

    int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    enum Icon { HOME, TRANSACTIONS, ANALYSIS, ADVENTURE, SHOP, SETTINGS }

    /** 16×16 레트로 픽셀아트 하단 메뉴 아이콘 (안티앨리어싱 OFF, 도트 선명도 100%). */
    View icon(Icon icon, int color) {
        boolean active = (color == BRAND_DARK || color == INK || color == GOLD);
        android.graphics.Bitmap bmp = PixelCatSprites.navPixelIcon(icon, active);
        return new PixelSpriteView(context, bmp);
    }

    /** 14×14 픽셀 RPG 아이템 슬롯형 카테고리 아이콘. */
    View categoryIcon(String category, String merchant) {
        android.graphics.Bitmap bmp = PixelCatSprites.categoryPixelIcon(category, merchant);
        return pixelItemIcon(bmp, category);
    }

    View relicIcon(String id) {
        return pixelItemIcon(PixelCatSprites.relicPixelIcon(id), id);
    }

    private View pixelItemIcon(android.graphics.Bitmap bmp, String category) {
        ImageView image = new ImageView(context);
        // Whole-pixel scaling and CENTER prevent ImageView from smoothing the dots again.
        int sz = bmp.getWidth() * Math.max(1, dp(29) / bmp.getWidth());
        image.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, sz, sz, false));
        image.setScaleType(ImageView.ScaleType.CENTER);
        image.setPadding(dp(5), dp(5), dp(5), dp(5));
        int[] backgrounds = {SOFT, LIME_SOFT, MIST, BRAND_TINT};
        String safeCategory = category == null ? "기타" : category;
        image.setBackground(bevelShape(backgrounds[Math.floorMod(safeCategory.hashCode(), backgrounds.length)],
                6, PIXEL_OUTLINE, 0xffbba07c));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }
}
