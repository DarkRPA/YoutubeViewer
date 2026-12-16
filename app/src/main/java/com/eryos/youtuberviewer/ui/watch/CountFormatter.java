package com.eryos.youtuberviewer.ui.watch;

import android.icu.text.CompactDecimalFormat;

import java.util.Locale;

/**
 * Formatea contadores grandes de forma compacta según el idioma del dispositivo (1,2 M, 35 mil...).
 */
public final class CountFormatter {

    private CountFormatter() {
    }

    /**
     * @param count Número a formatear
     * @return Texto compacto
     */
    public static String formatCompact(long count) {
        CompactDecimalFormat format = CompactDecimalFormat.getInstance(Locale.getDefault(),
                CompactDecimalFormat.CompactStyle.SHORT);
        format.setMaximumFractionDigits(1);
        return format.format(count);
    }
}
