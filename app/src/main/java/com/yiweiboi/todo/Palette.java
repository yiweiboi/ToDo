package com.yiweiboi.todo;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.util.TypedValue;

enum Palette {
    BLUE(R.string.palette_blue, R.style.AppTheme),
    PINE(R.string.palette_pine, R.style.PineTheme),
    INK(R.string.palette_ink, R.style.InkTheme);

    final int labelResId;
    final int themeResId;

    Palette(int labelResId, int themeResId) {
        this.labelResId = labelResId;
        this.themeResId = themeResId;
    }

    static Palette fromSavedName(String name) {
        for (Palette palette : values()) {
            if (palette.name().equals(name)) {
                return palette;
            }
        }
        return BLUE;
    }

    static GradientDrawable sheetSurface(Context context) {
        float radius = 19 * context.getResources().getDisplayMetrics().density;
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(color(context, R.attr.paletteSurface));
        surface.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        return surface;
    }

    static void placeSheet(AlertDialog dialog) {
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(sheetSurface(dialog.getContext()));
        window.setGravity(Gravity.BOTTOM);
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
        window.setDimAmount(0.36f);
    }

    static int color(Context context, int attribute) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }
}
