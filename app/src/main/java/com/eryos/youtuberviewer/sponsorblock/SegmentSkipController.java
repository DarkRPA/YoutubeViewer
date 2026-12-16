package com.eryos.youtuberviewer.sponsorblock;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.media3.common.Player;

import com.eryos.youtuberviewer.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vigila la posición de reproducción y salta automáticamente los segmentos de SponsorBlock.
 * Cada segmento se salta una sola vez: si el usuario vuelve atrás a propósito, se respeta.
 */
public class SegmentSkipController {

    private static final long POSITION_CHECK_INTERVAL_MILLIS = 400;

    private final Context context;
    private final Player player;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PositionCheckTask positionCheckTask = new PositionCheckTask();
    private final List<SponsorSegment> segments = new ArrayList<>();
    private final Set<String> alreadySkippedSegmentIds = new HashSet<>();

    public SegmentSkipController(Context context, Player player) {
        this.context = context;
        this.player = player;
    }

    /**
     * Establece los segmentos del vídeo actual y empieza a vigilar la reproducción.
     * @param newSegments Segmentos saltables
     */
    public void start(List<SponsorSegment> newSegments) {
        stop();
        segments.clear();
        segments.addAll(newSegments);
        alreadySkippedSegmentIds.clear();
        if (!segments.isEmpty()) handler.post(positionCheckTask);
    }

    /**
     * Detiene la vigilancia (llamar al destruir el reproductor).
     */
    public void stop() {
        handler.removeCallbacks(positionCheckTask);
    }

    /**
     * @return Segmentos activos (para dibujarlos en la barra de progreso)
     */
    public List<SponsorSegment> getSegments() {
        return segments;
    }

    private void skipSegmentIfInside() {
        long positionMillis = player.getCurrentPosition();
        for (SponsorSegment segment : segments) {
            boolean inside = positionMillis >= segment.getStartMillis() && positionMillis < segment.getEndMillis() - 500;
            if (!inside || alreadySkippedSegmentIds.contains(segment.UUID)) continue;

            alreadySkippedSegmentIds.add(segment.UUID);
            player.seekTo(segment.getEndMillis());
            Toast.makeText(context, context.getString(R.string.sponsorblock_skipped, segment.category),
                    Toast.LENGTH_SHORT).show();
            return;
        }
    }

    private class PositionCheckTask implements Runnable {
        @Override
        public void run() {
            if (player.isPlaying()) skipSegmentIfInside();
            handler.postDelayed(this, POSITION_CHECK_INTERVAL_MILLIS);
        }
    }
}
