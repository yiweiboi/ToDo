package com.yiweiboi.todo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

final class NavigationTransition extends FrameLayout {
    private final View screen;
    private final Paint shade = new Paint();
    private ValueAnimator motion;
    private Bitmap outgoing;
    private float outgoingX;
    private float progress;
    private boolean forward;

    NavigationTransition(View screen) {
        super(screen.getContext());
        this.screen = screen;
        screen.setBackgroundColor(Palette.color(getContext(), R.attr.paletteScreen));
        addView(screen, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void navigate(boolean forward, Runnable showDestination) {
        Bitmap source = capture();
        showDestination.run();
        play(source, forward);
    }

    void crossfade(Runnable showDestination) {
        Bitmap source = capture();
        showDestination.run();
        if (source == null) return;

        BitmapDrawable snapshot = new BitmapDrawable(getResources(), source);
        snapshot.setBounds(0, 0, getWidth(), getHeight());
        getOverlay().add(snapshot);
        motion = ValueAnimator.ofInt(255, 0);
        motion.setDuration(180);
        motion.addUpdateListener(animation -> snapshot.setAlpha((int) animation.getAnimatedValue()));
        motion.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                getOverlay().remove(snapshot);
                motion = null;
            }
        });
        motion.start();
    }

    Bitmap capture() {
        finishMotion();
        if (!ValueAnimator.areAnimatorsEnabled() || getWidth() == 0 || getHeight() == 0) {
            return null;
        }
        // The destination can reuse the live views while the previous screen remains visible.
        Bitmap source = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        screen.draw(new Canvas(source));
        source.setDensity(Bitmap.DENSITY_NONE);
        return source;
    }

    void play(Bitmap source, boolean forward) {
        if (source == null || !ValueAnimator.areAnimatorsEnabled()
                || source.getWidth() != getWidth() || source.getHeight() != getHeight()) {
            return;
        }
        finishMotion();
        this.forward = forward;
        outgoing = source;
        float width = getWidth();
        // The front screen travels the full width. The screen behind it shifts slightly.
        float enter = forward ? width : -0.22f * width;
        float exit = forward ? -0.22f * width : width;
        outgoingX = 0;
        progress = 0;
        screen.setTranslationX(enter);

        motion = ValueAnimator.ofFloat(0, 1);
        motion.setDuration(300);
        motion.setInterpolator(new PathInterpolator(0.2f, 0.7f, 0.24f, 1f));
        motion.addUpdateListener(animation -> {
            progress = animation.getAnimatedFraction();
            outgoingX = exit * progress;
            screen.setTranslationX(enter * (1f - progress));
            invalidate();
        });
        motion.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                screen.setTranslationX(0);
                outgoing = null;
                motion = null;
                invalidate();
            }
        });
        motion.start();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (outgoing != null && forward) {
            canvas.drawBitmap(outgoing, outgoingX, 0, null);
            dimBackground(canvas, progress);
        }
        super.dispatchDraw(canvas);
        if (outgoing != null && !forward) {
            dimBackground(canvas, 1f - progress);
            canvas.drawBitmap(outgoing, outgoingX, 0, null);
        }
    }

    private void dimBackground(Canvas canvas, float amount) {
        // The background screen dims by up to seven percent.
        shade.setAlpha(Math.round(18 * amount));
        canvas.drawRect(0, 0, getWidth(), getHeight(), shade);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                && outgoing != null && !forward && event.getX() >= outgoingX) {
            // A tap on the outgoing image should not activate the screen behind it.
            return false;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        finishMotion();
    }

    @Override
    protected void onDetachedFromWindow() {
        finishMotion();
        super.onDetachedFromWindow();
    }

    private void finishMotion() {
        if (motion != null) {
            motion.end();
        }
    }
}
