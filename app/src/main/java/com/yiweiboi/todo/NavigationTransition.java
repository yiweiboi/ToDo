package com.yiweiboi.todo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

final class NavigationTransition extends FrameLayout {
    private final View screen;
    private ValueAnimator motion;
    private Bitmap outgoing;
    private float outgoingX;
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
        screen.setTranslationX(enter);

        motion = ValueAnimator.ofFloat(0, 1);
        motion.setDuration(300);
        motion.setInterpolator(new PathInterpolator(0.2f, 0.7f, 0.24f, 1f));
        motion.addUpdateListener(animation -> {
            float progress = animation.getAnimatedFraction();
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
        }
        super.dispatchDraw(canvas);
        if (outgoing != null && !forward) {
            canvas.drawBitmap(outgoing, outgoingX, 0, null);
        }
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
