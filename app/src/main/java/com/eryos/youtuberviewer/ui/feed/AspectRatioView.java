package com.eryos.youtuberviewer.ui.feed;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

/**
 * Vista vacía con proporción 16:9, usada en los esqueletos de carga.
 */
public class AspectRatioView extends View {

    private static final float ASPECT_RATIO = 9f / 16f;

    public AspectRatioView(Context context) {
        super(context);
    }

    public AspectRatioView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.round(width * ASPECT_RATIO));
    }
}
