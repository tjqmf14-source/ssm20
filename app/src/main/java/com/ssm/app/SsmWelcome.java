package com.ssm.app;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import static com.ssm.app.LedgerUi.*;

/** 거지 키우기 풀스크린(엣지-투-엣지) 8비트 픽셀 웰컴 화면. */
final class SsmWelcome {
    private SsmWelcome() {}

    @SuppressWarnings("deprecation")
    static FrameLayout create(Context context, LedgerUi ui, Runnable onContinue) {
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(0xff231610);

        // Layer 0: 상태바·내비게이션바 뒤까지 100% 풀블리드로 채워지는 픽셀 산행 디오라마
        WelcomeStage stage = new WelcomeStage(context);
        root.addView(stage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Layer 1: 하단 텍스트·버튼 가독성을 위한 부드러운 에스프레소 그라데이션 스크림
        View scrim = new View(context);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00231610, 0x55231610, 0xd8231610, 0xf7231610}));
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Layer 2: 시스템 바 안전 영역(WindowInsets)만 피해서 배치되는 플로팅 히어로 콘텐츠
        LinearLayout content = ui.column();
        content.setGravity(Gravity.BOTTOM);
        content.setPadding(ui.dp(26), ui.dp(24), ui.dp(26), ui.dp(28));
        root.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int padH = ui.dp(26);
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                content.setPadding(padH + bars.left, ui.dp(20) + bars.top, padH + bars.right, ui.dp(28) + bars.bottom);
                return WindowInsets.CONSUMED;
            }
            content.setPadding(padH + insets.getSystemWindowInsetLeft(),
                    ui.dp(20) + insets.getSystemWindowInsetTop(),
                    padH + insets.getSystemWindowInsetRight(),
                    ui.dp(28) + insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });

        LinearLayout tagRow = ui.row();
        TextView wordmark = ui.pixelLabel("거지 키우기 · 아낄수록 가벼워지는 소비 산행", 11, BRAND_DARK);
        wordmark.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        wordmark.setBackground(ui.shape(GOLD, 99, 0));
        tagRow.addView(wordmark);
        content.addView(tagRow);

        TextView heading = ui.text("아낄수록 가벼워지는\n발걸음.", 36, PAPER, true);
        heading.setLetterSpacing(-0.045f);
        heading.setLineSpacing(0, 1.06f);
        heading.setAccessibilityHeading(true);
        ui.add(content, heading, 14);

        TextView description = ui.text("실제 지출이 산맥이 되고, 거지 키우기가 함께 여행해요.", 15, HERO_MUTED, false);
        description.setLineSpacing(0, 1.24f);
        ui.add(content, description, 10);

        Button enter = ui.button("가계부 열기", false, v -> {
            SsmHaptics.confirm(v);
            onContinue.run();
        });
        enter.setId(R.id.welcome_continue);
        enter.setTextColor(BRAND_DARK);
        enter.setTextSize(15);
        enter.setBackground(ui.ripple(LIME, 18, 0));
        enter.setMinHeight(ui.dp(58));
        enter.setMinimumHeight(ui.dp(58));
        SsmHaptics.attachSpringPress(enter, 0.965f);
        ui.add(content, enter, 24);

        FrameLayout progressTrack = new FrameLayout(context);
        progressTrack.setBackground(ui.shape(0x28ffffff, 99, 0));
        View progressBar = new View(context);
        progressBar.setBackground(ui.shape(GOLD, 99, 0));
        progressTrack.addView(progressBar, new FrameLayout.LayoutParams(-1, ui.dp(3)));
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(ui.dp(120), ui.dp(3));
        trackParams.gravity = Gravity.CENTER_HORIZONTAL;
        trackParams.topMargin = ui.dp(16);
        content.addView(progressTrack, trackParams);

        TextView countdown = ui.text("3초 후 산행 홈으로 이동합니다", 12, HERO_MUTED, false);
        countdown.setGravity(Gravity.CENTER);
        ui.add(content, countdown, 8);

        if (ValueAnimator.areAnimatorsEnabled()) {
            DecelerateInterpolator easeOut = new DecelerateInterpolator(1.8f);
            staggerIn(tagRow, ui.dp(10), 60L, easeOut);
            staggerIn(heading, ui.dp(16), 120L, easeOut);
            staggerIn(description, ui.dp(14), 190L, easeOut);

            progressBar.setPivotX(0f);
            progressBar.setScaleX(0.05f);
            ObjectAnimator barFill = ObjectAnimator.ofFloat(progressBar, View.SCALE_X, 0.05f, 1f);
            barFill.setDuration(2900L);
            barFill.setInterpolator(new LinearInterpolator());

            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { barFill.start(); }
                @Override public void onViewDetachedFromWindow(View v) { cancelQuietly(barFill); }
            });
        }
        attachSwipeUpPhysics(root, content, onContinue);
        return root;
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void attachSwipeUpPhysics(FrameLayout screen, LinearLayout content, Runnable onContinue) {
        int touchSlop = ViewConfiguration.get(screen.getContext()).getScaledTouchSlop();
        SpringAnimator spring = new SpringAnimator(SpringPhysics.RUBBER_REBOUND, ty -> {
            content.setTranslationY(ty);
            if (ValueAnimator.areAnimatorsEnabled()) {
                float h = Math.max(400f, screen.getHeight());
                float upProgress = Math.max(0f, Math.min(1f, -ty / (h * 0.45f)));
                content.setAlpha(1f - 0.25f * upProgress);
                float scale = 1f - 0.03f * upProgress;
                content.setScaleX(scale);
                content.setScaleY(scale);
            }
        });
        final float[] downY = new float[1];
        final float[] startOffset = new float[1];
        final boolean[] dragging = new boolean[1];
        final boolean[] crossed = new boolean[1];
        final VelocityTracker[] tracker = new VelocityTracker[1];

        screen.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                spring.cancel();
                if (tracker[0] != null) {
                    tracker[0].recycle();
                    tracker[0] = null;
                }
            }
        });

        screen.setOnTouchListener((v, event) -> {
            if (tracker[0] == null) tracker[0] = VelocityTracker.obtain();
            tracker[0].addMovement(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    downY[0] = event.getRawY();
                    dragging[0] = false;
                    crossed[0] = false;
                    if (spring.isRunning()) {
                        spring.interrupt();
                        startOffset[0] = spring.value();
                    } else {
                        startOffset[0] = 0f;
                    }
                    return true;
                }
                case MotionEvent.ACTION_MOVE -> {
                    float rawDy = startOffset[0] + (event.getRawY() - downY[0]);
                    if (!dragging[0] && Math.abs(rawDy) > touchSlop) dragging[0] = true;
                    if (!dragging[0]) return false;
                    float h = Math.max(400f, screen.getHeight());
                    float mapped = rawDy > 0f
                            ? (ValueAnimator.areAnimatorsEnabled() ? SpringPhysics.rubberBand(rawDy, h * 0.30f) : 0f)
                            : rawDy;
                    boolean nowCrossed = mapped < -h * 0.16f;
                    if (nowCrossed != crossed[0]) {
                        crossed[0] = nowCrossed;
                        SsmHaptics.tick(screen);
                    }
                    spring.setImmediate(mapped);
                    return true;
                }
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    float vy = 0f;
                    if (tracker[0] != null) {
                        tracker[0].computeCurrentVelocity(1000, 5000f);
                        vy = tracker[0].getYVelocity();
                        tracker[0].recycle();
                        tracker[0] = null;
                    }
                    if (dragging[0]) {
                        dragging[0] = false;
                        float h = Math.max(400f, screen.getHeight());
                        boolean commit = event.getActionMasked() == MotionEvent.ACTION_UP
                                && (spring.value() < -h * 0.16f || (vy < -900f && spring.value() < -touchSlop));
                        if (commit) {
                            SsmHaptics.confirm(screen);
                            spring.cancel();
                            onContinue.run();
                        } else {
                            spring.animateTo(0f, vy * 0.3f);
                        }
                        return true;
                    }
                    return false;
                }
                default -> { return false; }
            }
        });
    }

    private static void staggerIn(View view, float offsetY, long delay, DecelerateInterpolator interpolator) {
        view.setAlpha(0f);
        view.setTranslationY(offsetY);
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay)
                .setDuration(400L).setInterpolator(interpolator).start();
    }

    private static void cancelQuietly(Animator animator) {
        if (animator != null && animator.isRunning()) animator.cancel();
    }

    /** 전체 화면을 꽉 채우는 풀블리드 8비트 픽셀 황혼·별밤 산행 디오라마. */
    private static final class WelcomeStage extends View {
        private static final int[] SKY_BANDS = {
                0xff1a1626, 0xff241f35, 0xff322742, 0xff46314a,
                0xff5d3a4b, 0xff774649, 0xff935747, 0xffad6c47
        };
        private final Paint pixelPaint = PixelCatSprites.pixelPaint();
        private final Paint fillPaint = new Paint();
        private float timeSec;
        private long lastNanos;
        private boolean running;
        private Choreographer.FrameCallback callback;

        WelcomeStage(Context context) {
            super(context);
            fillPaint.setAntiAlias(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateLoop(getWindowVisibility() == VISIBLE);
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            updateLoop(visibility == VISIBLE && isAttachedToWindow());
        }

        @Override protected void onDetachedFromWindow() {
            updateLoop(false);
            super.onDetachedFromWindow();
        }

        private void updateLoop(boolean shouldRun) {
            boolean active = shouldRun && ValueAnimator.areAnimatorsEnabled();
            if (active && !running) {
                running = true;
                lastNanos = 0L;
                callback = nanos -> {
                    if (!running) return;
                    float dt = lastNanos == 0L ? (1f / 60f) : Math.min(0.05f, (nanos - lastNanos) / 1_000_000_000f);
                    lastNanos = nanos;
                    timeSec += dt;
                    invalidate();
                    Choreographer.getInstance().postFrameCallback(callback);
                };
                Choreographer.getInstance().postFrameCallback(callback);
            } else if (!active && running) {
                running = false;
                if (callback != null) {
                    Choreographer.getInstance().removeFrameCallback(callback);
                    callback = null;
                }
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float density = getResources().getDisplayMetrics().density;
            int px = Math.max(3, Math.round(density * 2.5f));

            // 1. 풀스크린 8비트 황혼·별밤 하늘 그라데이션 (상태바 뒤까지 꽉 채움)
            int bandH = Math.max(px, (int) Math.ceil(h * 0.62f / SKY_BANDS.length));
            for (int i = 0; i < SKY_BANDS.length; i++) {
                fillPaint.setColor(SKY_BANDS[i]);
                canvas.drawRect(0, i * bandH, w, Math.min(h, (i + 1) * bandH), fillPaint);
            }

            // 2. 반짝이는 픽셀 별들
            for (int i = 0; i < 24; i++) {
                int sx = Math.round(((i * 71 + 17) % 92 + 4) / 100f * w);
                int sy = Math.round(((i * 39 + 11) % 36 + 5) / 100f * h);
                float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(timeSec * 2.4f + i * 1.6f));
                fillPaint.setColor((Math.round(230f * tw) << 24) | 0xfff7e2);
                if (i % 5 == 0) {
                    canvas.drawRect(sx - px, sy, sx + px * 2, sy + px, fillPaint);
                    canvas.drawRect(sx, sy - px, sx + px, sy + px * 2, fillPaint);
                } else {
                    canvas.drawRect(sx, sy, sx + px, sy + px, fillPaint);
                }
            }

            // 3. 디테일한 8비트 초승달 + 은은한 후광
            int moonX = Math.round(w * 0.78f);
            int moonY = Math.round(h * 0.19f);
            fillPaint.setColor(0x20fff6cc);
            canvas.drawCircle(moonX, moonY, density * 42f, fillPaint);
            fillPaint.setColor(0x30f5dc8c);
            canvas.drawCircle(moonX, moonY, density * 26f, fillPaint);
            int moonScale = Math.max(2, Math.round(density * 2.7f));
            Bitmap moonBmp = PixelCatSprites.moon(((int) (timeSec * 1.5f)) & 1);
            PixelCatSprites.drawPixelBitmap(canvas, moonBmp,
                    moonX - (moonBmp.getWidth() * moonScale) / 2f,
                    moonY - (moonBmp.getHeight() * moonScale) / 2f, moonScale, pixelPaint);

            // 4. 흘러가는 황혼 뭉게구름
            Bitmap cloudBmp = PixelCatSprites.cloud(0xfff5d7be, 0xffd19f8d, 0xff8a6168);
            int cScale = Math.max(2, Math.round(density * 2.6f));
            float cSpan = w + cloudBmp.getWidth() * cScale + density * 60f;
            for (int i = 0; i < 3; i++) {
                float cx = (((i * cSpan * 0.36f - timeSec * density * 7f) % cSpan) + cSpan) % cSpan - density * 40f;
                float cy = h * (0.24f + (i % 2) * 0.08f);
                PixelCatSprites.drawPixelBitmap(canvas, cloudBmp, cx, cy, cScale, pixelPaint);
            }

            // 5. 원경 산맥 실루엣
            int step = px * 2;
            fillPaint.setColor(0xff4c363e);
            for (int x = 0; x < w; x += step) {
                float nx = (float) x / w;
                float ridge = (float) (Math.sin(nx * Math.PI * 2.2 + 0.4) * 0.55 + Math.cos(nx * Math.PI * 4.0) * 0.25);
                int ry = Math.round((h * 0.48f - ridge * h * 0.06f) / px) * px;
                canvas.drawRect(x, ry, x + step, h, fillPaint);
            }

            // 6. 큰 소나무 실루엣 + 전경 픽셀 언덕
            int hillBase = Math.round(h * 0.57f);
            int treeScale = Math.max(4, Math.round(density * 4.4f));
            Bitmap pine = PixelCatSprites.pineTree("green_forest");
            PixelCatSprites.drawPixelBitmap(canvas, pine, w * 0.06f, hillBase - pine.getHeight() * treeScale + px * 5, treeScale, pixelPaint);
            PixelCatSprites.drawPixelBitmap(canvas, pine, w * 0.74f, hillBase - pine.getHeight() * treeScale + px * 6, treeScale, pixelPaint);

            for (int x = 0; x < w; x += step) {
                float nx = (float) x / w;
                float curve = (float) Math.sin(nx * Math.PI) * h * 0.065f;
                int y = Math.round((hillBase - curve + h * 0.03f) / px) * px;
                fillPaint.setColor(0xff96b376);
                canvas.drawRect(x, y, x + step, y + px * 2, fillPaint);
                fillPaint.setColor(0xff63804e);
                canvas.drawRect(x, y + px * 2, x + step, y + px * 6, fillPaint);
                fillPaint.setColor(0xff3c2a1f);
                canvas.drawRect(x, y + px * 6, x + step, h, fillPaint);
            }

            // 7. 중앙 언덕 위 신나게 통통 튀는 픽셀 거지 키우기!
            int catScale = Math.max(4, Math.round(density * 5.2f));
            int frame = ((int) (timeSec * 4.2f)) & 1;
            PixelCatSprites.Pose pose = frame == 0 ? PixelCatSprites.Pose.HAPPY_0 : PixelCatSprites.Pose.HAPPY_1;
            Bitmap cat = PixelCatSprites.cat(pose, "", "", "");
            int hop = ValueAnimator.areAnimatorsEnabled()
                    ? Math.round((float) Math.abs(Math.sin(timeSec * 5.2f)) * px * 2.4f) : 0;

            float groundY = Math.round((hillBase - h * 0.035f) / px) * px;
            float left = (w - cat.getWidth() * catScale) / 2f;
            float top = groundY - (PixelCatSprites.FOOT_BASELINE_Y * catScale) - hop;

            fillPaint.setColor(0x401e1410);
            canvas.drawRect(w / 2f - catScale * 7f, groundY - px, w / 2f + catScale * 7f, groundY + px, fillPaint);
            PixelCatSprites.drawPixelBitmap(canvas, cat, left, top, catScale, true, pixelPaint);

            // 8. 반딧불이 & 나비 연출
            Bitmap bf = PixelCatSprites.butterfly(0, ((int) (timeSec * 8f)) & 1);
            float bx = left + cat.getWidth() * catScale + px * 2 + (float) Math.sin(timeSec * 2f) * px * 2;
            float by = top + px * 3 + (float) Math.cos(timeSec * 3.5f) * px * 2;
            PixelCatSprites.drawPixelBitmap(canvas, bf, bx, by, Math.max(2, Math.round(density * 2.1f)), pixelPaint);

            for (int i = 0; i < 7; i++) {
                float glow = 0.3f + 0.7f * (0.5f + 0.5f * (float) Math.sin(timeSec * 2.6f + i * 2.1f));
                float fx = w * (0.12f + i * 0.13f) + (float) Math.sin(timeSec * 1.4f + i) * density * 14f;
                float fy = h * (0.43f + (i % 3) * 0.07f) + (float) Math.cos(timeSec * 1.8f + i) * density * 10f;
                fillPaint.setColor((Math.round(70f * glow) << 24) | 0xffe878);
                canvas.drawCircle(fx, fy, px * 2.8f, fillPaint);
                fillPaint.setColor((Math.round(230f * glow) << 24) | 0xfffce0);
                canvas.drawRect(fx - px * 0.6f, fy - px * 0.6f, fx + px * 0.8f, fy + px * 0.8f, fillPaint);
            }
        }
    }
}
