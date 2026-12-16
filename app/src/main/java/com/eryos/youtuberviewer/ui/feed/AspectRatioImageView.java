package com.eryos.youtuberviewer.ui.feed;

import android.content.Context;
import android.util.AttributeSet;

import com.google.android.material.imageview.ShapeableImageView;

/**
 * Imagen con esquinas redondeadas que mantiene siempre la proporción 16:9 de las miniaturas de YouTube.
 */
public class AspectRatioImageView extends ShapeableImageView {

    private static final float ASPECT_RATIO = 9f / 16f;

    public AspectRatioImageView(Context context) {
        super(context);
    }

    public AspectRatioImageView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    public AspectRatioImageView(Context context, AttributeSet attributes, int defaultStyle) {
        super(context, attributes, defaultStyle);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Math.round(width * ASPECT_RATIO);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }
}
