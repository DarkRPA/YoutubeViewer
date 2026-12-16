package com.eryos.youtuberviewer.player;

import android.net.Uri;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;

import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamFormat;

import java.util.HashMap;
import java.util.Map;

/**
 * Construye la fuente de medios de ExoPlayer a partir de los streams elegidos.
 * YouTube sirve vídeo y audio por separado (DASH), así que se reproducen sincronizados
 * con un {@link MergingMediaSource}.
 */
@OptIn(markerClass = UnstableApi.class)
public final class StreamMediaSourceFactory {

    private static final String USER_AGENT_HEADER = "User-Agent";
    private static final int CONNECT_TIMEOUT_MILLIS = 15000;
    private static final int READ_TIMEOUT_MILLIS = 20000;

    private StreamMediaSourceFactory() {
    }

    /**
     * @param selectedStreams Streams de vídeo y audio elegidos
     * @return Fuente lista para {@code ExoPlayer.setMediaSource}
     */
    public static MediaSource create(SelectedStreams selectedStreams) {
        if (selectedStreams.isHls()) return createHlsSource(selectedStreams.getVideoFormat());
        MediaSource videoSource = createProgressiveSource(selectedStreams.getVideoFormat());
        if (!selectedStreams.hasSeparateAudio()) return videoSource;

        MediaSource audioSource = createProgressiveSource(selectedStreams.getAudioFormat());
        return new MergingMediaSource(true, videoSource, audioSource);
    }

    /**
     * Fuente HLS para directos.
     */
    private static MediaSource createHlsSource(StreamFormat format) {
        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(format.url));
        return new HlsMediaSource.Factory(createDataSourceFactory(format)).createMediaSource(mediaItem);
    }

    /**
     * Crea una fuente progresiva HTTP con las cabeceras que yt-dlp indica para el formato
     * (el User-Agent debe coincidir con el usado en la extracción o googlevideo responde 403).
     */
    private static MediaSource createProgressiveSource(StreamFormat format) {
        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(format.url));
        return new ProgressiveMediaSource.Factory(createDataSourceFactory(format)).createMediaSource(mediaItem);
    }

    private static DefaultHttpDataSource.Factory createDataSourceFactory(StreamFormat format) {
        Map<String, String> headers = new HashMap<>();
        if (format.httpHeaders != null) headers.putAll(format.httpHeaders);
        String userAgent = headers.remove(USER_AGENT_HEADER);

        DefaultHttpDataSource.Factory dataSourceFactory = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(CONNECT_TIMEOUT_MILLIS)
                .setReadTimeoutMs(READ_TIMEOUT_MILLIS)
                .setDefaultRequestProperties(headers);
        if (userAgent != null) dataSourceFactory.setUserAgent(userAgent);
        return dataSourceFactory;
    }
}
