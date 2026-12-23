package com.yiweiboi.todo;

import android.content.Context;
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

    static int color(Context context, int attribute) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }
}
