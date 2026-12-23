package com.yiweiboi.todo;

import android.content.Context;
import android.util.TypedValue;

enum Palette {
    BLUE(R.string.palette_blue, R.style.AppTheme),
    PINE(R.string.palette_pine, R.style.PineTheme),
    INK(R.string.palette_ink, R.style.InkTheme);

    final int name;
    final int theme;

    Palette(int name, int theme) {
        this.name = name;
        this.theme = theme;
    }

    static int color(Context context, int attribute) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attribute, value, true);
        return value.data;
    }
}
