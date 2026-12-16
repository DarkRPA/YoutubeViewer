package com.eryos.youtuberviewer.player;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.extractor.HardwareCodecSupport;
import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.SubtitleOption;
import com.eryos.youtuberviewer.settings.AppPreferences;
import com.eryos.youtuberviewer.sponsorblock.SegmentSkipController;
import com.eryos.youtuberviewer.sponsorblock.SponsorSegment;

import java.util.ArrayList;
import java.util.List;

/**
 * Sesión de reproducción de vídeos (no Shorts), única en toda la app. Vive más que la pantalla del vídeo:
 * así el vídeo puede seguir en el mini-reproductor y volver a abrirse sin cargarlo de nuevo.
 *
 * Reúne el reproductor, la calidad ({@link StreamQualityController}), la bajada automática de calidad ante
 * cortes y el salto de segmentos de SponsorBlock.
 */
@OptIn(markerClass = UnstableApi.class)
public final class PlaybackSession {

    /** Recibe los cambios de la sesión (vídeo nuevo, datos, cierre) en el hilo principal. */
    public interface Listener {
        void onSessionChanged();
    }

    private static PlaybackSession instance;

    private final Context applicationContext;
    private final AppPreferences preferences;
    private final List<Listener> listeners = new ArrayList<>();
    private final RebufferDetector rebufferDetector = new RebufferDetector();
    private final RebufferListener rebufferListener = new RebufferListener();

    private ExoPlayer player;
    private boolean playerBuiltForSlowConnection;
    private SegmentSkipController segmentSkipController;
    private StreamQualityController qualityController;
    private List<SponsorSegment> sponsorSegments = new ArrayList<>();

    private SubtitleOption currentSubtitle;
    private Uri currentSubtitleFile;
    /** Idioma de subtítulos elegido por el usuario: se activa solo en los siguientes vídeos que lo tengan. */
    private String preferredSubtitleLanguage;

    private String videoId;
    private String title;
    private String channelName;
    private String thumbnailUrl;

    private PlaybackSession(Context context) {
        this.applicationContext = context.getApplicationContext();
        this.preferences = new AppPreferences(applicationContext);
    }

    public static synchronized PlaybackSession getInstance(Context context) {
        if (instance == null) instance = new PlaybackSession(context);
        return instance;
    }

    /**
     * @return El reproductor de la sesión (se crea la primera vez)
     */
    public ExoPlayer getPlayer() {
        if (player == null) buildPlayer(NetworkQuality.isSlowConnectionActive(applicationContext));
        return player;
    }

    /** @return true si hay un vídeo cargado (reproduciéndose o en pausa) */
    public boolean isActive() {
        return videoId != null;
    }

    /**
     * @return true si la sesión ya tiene listo el stream de este vídeo (al volver desde el mini-reproductor)
     */
    public boolean hasStreamFor(String requestedVideoId) {
        return requestedVideoId != null && requestedVideoId.equals(videoId)
                && qualityController != null && qualityController.getCurrentStreams() != null;
    }

    /**
     * Prepara la sesión para otro vídeo: detiene el actual y olvida su estado.
     * Si la conexión ha cambiado entre normal y lenta, se recrea el reproductor con el búfer adecuado.
     */
    public void startNewVideo(String newVideoId, String knownTitle) {
        boolean slow = NetworkQuality.isSlowConnectionActive(applicationContext);
        if (player == null || slow != playerBuiltForSlowConnection) {
            buildPlayer(slow);
        } else {
            player.stop();
            player.clearMediaItems();
        }
        videoId = newVideoId;
        title = knownTitle;
        channelName = null;
        thumbnailUrl = "https://i.ytimg.com/vi/" + newVideoId + "/hqdefault.jpg";
        qualityController = new StreamQualityController(HardwareCodecSupport.getPlayableCodecs(),
                preferences.getPreferredCodec(), NetworkQuality.automaticMaxResolution(applicationContext));
        sponsorSegments = new ArrayList<>();
        segmentSkipController.start(sponsorSegments);
        rebufferDetector.reset();
        currentSubtitle = null;
        currentSubtitleFile = null;
        notifyListeners();
    }

    /**
     * Elige la calidad automática para el stream obtenido y lo prepara.
     * @param streamInfo Stream obtenido con yt-dlp
     * @param startPositionMillis Posición inicial
     * @param playWhenReady true para empezar a reproducir en cuanto pueda
     * @return Streams elegidos o null si no hay ninguno reproducible
     */
    public SelectedStreams playStreams(StreamInfo streamInfo, long startPositionMillis, boolean playWhenReady) {
        if (streamInfo.title != null) title = streamInfo.title;
        if (streamInfo.uploader != null) channelName = streamInfo.uploader;
        SelectedStreams selected = qualityController.startWith(streamInfo, NetworkQuality.automaticMaxResolution(applicationContext));
        if (selected != null) applyStreams(selected, startPositionMillis, playWhenReady);
        notifyListeners();
        return selected;
    }

    /**
     * Cambia la calidad manteniendo la posición y el estado de reproducción.
     * @param resolution Resolución elegida o {@link StreamQualityController#AUTOMATIC}
     */
    public SelectedStreams chooseResolution(int resolution) {
        if (qualityController == null) return null;
        SelectedStreams selected = qualityController.chooseResolution(resolution);
        rebufferDetector.reset();
        if (selected != null) applyStreams(selected, player.getCurrentPosition(), player.getPlayWhenReady());
        return selected;
    }

    /**
     * Activa un subtítulo ya descargado (o los desactiva con null) sin perder la posición.
     * @param option Subtítulo elegido o null para desactivarlos
     * @param localFile Fichero WebVTT local (null si se desactivan)
     */
    public void setSubtitle(SubtitleOption option, Uri localFile) {
        currentSubtitle = option;
        currentSubtitleFile = localFile;
        preferredSubtitleLanguage = option == null ? null : option.getBaseLanguage();
        SelectedStreams streams = qualityController == null ? null : qualityController.getCurrentStreams();
        if (streams != null) applyStreams(streams, player.getCurrentPosition(), player.getPlayWhenReady());
    }

    public SubtitleOption getCurrentSubtitle() {
        return currentSubtitle;
    }

    /** @return Idioma de subtítulos que el usuario eligió la última vez (o null) */
    public String getPreferredSubtitleLanguage() {
        return preferredSubtitleLanguage;
    }

    /**
     * @return Controlador de calidad del vídeo actual (null si no hay vídeo)
     */
    public StreamQualityController getQualityController() {
        return qualityController;
    }

    /** Activa el salto de los segmentos de SponsorBlock del vídeo actual. */
    public void setSponsorSegments(List<SponsorSegment> segments) {
        sponsorSegments = segments;
        segmentSkipController.start(segments);
    }

    public List<SponsorSegment> getSponsorSegments() {
        return sponsorSegments;
    }

    /** Completa los datos para el mini-reproductor cuando llegan de Innertube. */
    public void updateMetadata(String newTitle, String newChannelName) {
        if (newTitle != null) title = newTitle;
        if (newChannelName != null) channelName = newChannelName;
        notifyListeners();
    }

    /** Detiene y descarta el vídeo (botón cerrar del mini-reproductor o error). */
    public void close() {
        if (player != null) {
            player.stop();
            player.clearMediaItems();
        }
        if (segmentSkipController != null) segmentSkipController.stop();
        videoId = null;
        qualityController = null;
        notifyListeners();
    }

    /** Pausa si está reproduciendo (por ejemplo, al abrir los Shorts o al salir de la app). */
    public void pause() {
        if (player != null) player.pause();
    }

    public String getVideoId() {
        return videoId;
    }

    public String getTitle() {
        return title;
    }

    public String getChannelName() {
        return channelName;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void addListener(Listener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    private void applyStreams(SelectedStreams selected, long positionMillis, boolean playWhenReady) {
        String subtitleLanguage = currentSubtitle == null ? null : currentSubtitle.languageCode;
        // Las pistas de texto solo se activan si hay un subtítulo elegido
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, currentSubtitleFile == null)
                .setPreferredTextLanguage(subtitleLanguage)
                .build());
        player.setMediaSource(StreamMediaSourceFactory.create(selected, currentSubtitleFile, subtitleLanguage), positionMillis);
        player.prepare();
        player.setPlayWhenReady(playWhenReady);
    }

    private void buildPlayer(boolean slowConnection) {
        if (player != null) {
            segmentSkipController.stop();
            player.release();
        }
        player = PlayerFactory.create(applicationContext, slowConnection);
        playerBuiltForSlowConnection = slowConnection;
        player.addListener(rebufferListener);
        segmentSkipController = new SegmentSkipController(applicationContext, player);
    }

    private void notifyListeners() {
        for (Listener listener : new ArrayList<>(listeners)) listener.onSessionChanged();
    }

    /**
     * Si el vídeo se queda cargando varias veces en poco tiempo y la calidad es automática, baja un escalón.
     */
    private class RebufferListener implements Player.Listener {
        private boolean wasReady;
        private boolean seekInProgress;

        @Override
        public void onPositionDiscontinuity(@NonNull Player.PositionInfo oldPosition,
                                            @NonNull Player.PositionInfo newPosition, int reason) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) seekInProgress = true;
        }

        @Override
        public void onPlaybackStateChanged(int playbackState) {
            if (playbackState == Player.STATE_READY) {
                wasReady = true;
                seekInProgress = false;
                return;
            }
            if (playbackState != Player.STATE_BUFFERING || !wasReady) return;
            wasReady = false;
            // Esperar tras un salto del usuario es normal, no es un corte de la conexión
            if (seekInProgress) return;
            if (!rebufferDetector.registerRebuffer(SystemClock.elapsedRealtime()) || qualityController == null) return;

            SelectedStreams lower = qualityController.downgradeAfterRebuffering();
            if (lower == null) return;
            applyStreams(lower, player.getCurrentPosition(), player.getPlayWhenReady());
            Toast.makeText(applicationContext,
                    applicationContext.getString(R.string.quality_auto_reduced, lower.getVideoFormat().getResolution()),
                    Toast.LENGTH_LONG).show();
        }
    }
}
