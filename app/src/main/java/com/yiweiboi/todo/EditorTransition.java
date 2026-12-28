package com.yiweiboi.todo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

final class EditorTransition extends FrameLayout {
    private final View page;
    private final View content;
    private final int paper;
    private final float density;
    private final RectF clip = new RectF();
    private final RectF anchor = new RectF();
    private final Path outline = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator colors = new ArgbEvaluator();
    private final PathInterpolator easing = new PathInterpolator(.2f, .7f, .24f, 1f);
    private ValueAnimator animation;
    private Bitmap preview;
    private float previewLeft;
    private float previewTop;
    private float corner;
    private int anchorColor;
    private float expanded = 1f;
    private boolean openingFrames;

    EditorTransition(View page, View content) {
        super(content.getContext());
        this.page = page;
        this.content = content;
        density = getResources().getDisplayMetrics().density;
        paper = Palette.color(getContext(), R.attr.paletteScreen);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void play(View source, boolean journal, boolean opening, Runnable finished) {
        if (!ValueAnimator.areAnimatorsEnabled() || getWidth() == 0 || getHeight() == 0) {
            if (finished != null) finished.run();
            return;
        }
        boolean reversing = animation != null;
        if (reversing) {
            animation.removeAllListeners();
            animation.cancel();
        } else {
            capture(source, journal);
            openingFrames = opening;
            expanded = opening ? 0f : 1f;
        }
        long duration = preview != null ? (opening ? 365 : 300) : (opening ? 255 : 215);
        animation = ValueAnimator.ofFloat(expanded, opening ? 1f : 0f);
        animation.setDuration(reversing ? Math.round(duration * expanded) : duration);
        animation.setInterpolator(new LinearInterpolator());
        animation.addUpdateListener(tick -> {
            expanded = (float) tick.getAnimatedValue();
            updateFrame();
        });
        animation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animator) {
                animation = null;
                preview = null;
                page.setScaleX(1f);
                page.setScaleY(1f);
                if (finished != null) finished.run();
                invalidate();
            }
        });
        updateFrame();
        animation.start();
    }

    private void capture(View source, boolean journal) {
        preview = null;
        Rect visible = new Rect();
        if (source == null || !source.isShown() || !source.getLocalVisibleRect(visible)) return;
        int[] sourcePosition = new int[2];
        int[] editorPosition = new int[2];
        source.getLocationOnScreen(sourcePosition);
        getLocationOnScreen(editorPosition);
        previewLeft = sourcePosition[0] - editorPosition[0];
        previewTop = sourcePosition[1] - editorPosition[1];
        anchor.set(visible);
        anchor.offset(previewLeft, previewTop);
        if (!anchor.intersect(0, 0, getWidth(), getHeight())) return;
        corner = (journal ? 14 : 8) * density;
        anchorColor = Palette.color(getContext(), journal ? R.attr.paletteNote : R.attr.paletteWash);
        preview = Bitmap.createBitmap(source.getWidth(), visible.height(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(preview);
        canvas.translate(0, -visible.top);
        source.draw(canvas);
        previewTop += visible.top;
    }

    private void updateFrame() {
        float scale = preview == null ? 1f + .035f * expansion() : 1f;
        page.setScaleX(scale);
        page.setScaleY(scale);
        if (preview == null) {
            content.setAlpha(1f);
            content.setTranslationY(0);
        } else {
            float opacity = openingFrames ? easing.getInterpolation(segment(expanded, .21f, 1f))
                    : 1f - easing.getInterpolation(segment(1f - expanded, 0f, .68f));
            content.setAlpha(opacity);
            content.setTranslationY(8 * density * (1f - opacity));
        }
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (animation == null) {
            canvas.drawColor(paper);
            super.dispatchDraw(canvas);
            return;
        }

        float expansion = expansion();
        canvas.drawARGB(Math.round((preview == null ? .04f : .09f) * 255 * expansion), 0, 0, 0);
        int save = canvas.save();
        if (preview == null) {
            float scale = .965f + .035f * expansion;
            canvas.scale(scale, scale, getWidth() / 2f, getHeight() / 2f);
            canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * expansion));
            canvas.drawColor(paper);
            super.dispatchDraw(canvas);
        } else {
            float collapsed = 1f - expansion;
            clip.set(anchor.left * collapsed, anchor.top * collapsed,
                    getWidth() - (getWidth() - anchor.right) * collapsed,
                    getHeight() - (getHeight() - anchor.bottom) * collapsed);
            outline.rewind();
            outline.addRoundRect(clip, corner * collapsed, corner * collapsed, Path.Direction.CW);
            canvas.clipPath(outline);
            canvas.drawColor((int) colors.evaluate(expansion, anchorColor, paper));
            super.dispatchDraw(canvas);
            float opacity = openingFrames ? 1f - easing.getInterpolation(segment(expanded, 0f, .44f))
                    : easing.getInterpolation(segment(1f - expanded, .52f, 1f));
            paint.setAlpha(Math.round(255 * opacity));
            canvas.drawBitmap(preview, previewLeft, previewTop, paint);
        }
        canvas.restoreToCount(save);
    }

    private float expansion() {
        return openingFrames ? easing.getInterpolation(expanded)
                : 1f - easing.getInterpolation(1f - expanded);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animation != null) {
            animation.removeAllListeners();
            animation.cancel();
            animation = null;
        }
        preview = null;
        page.setScaleX(1f);
        page.setScaleY(1f);
        super.onDetachedFromWindow();
    }

    private static float segment(float progress, float start, float end) {
        return Math.max(0f, Math.min(1f, (progress - start) / (end - start)));
    }
}
