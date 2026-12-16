package com.eryos.youtuberviewer.player;

import android.net.Uri;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.datasource.FileDataSource;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorsFactory;
import androidx.media3.extractor.text.DefaultSubtitleParserFactory;
import androidx.media3.extractor.text.SubtitleExtractor;
import androidx.media3.extractor.text.SubtitleParser;

import com.eryos.youtuberviewer.extractor.SelectedStreams;
import com.eryos.youtuberviewer.extractor.StreamFormat;
import com.eryos.youtuberviewer.network.HttpClients;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
        return create(selectedStreams, null, null);
    }

    /**
     * @param selectedStreams Streams de vídeo y audio elegidos
     * @param subtitleFile Subtítulo WebVTT ya descargado o null
     * @param subtitleLanguage Idioma del subtítulo (o null)
     * @return Fuente con vídeo, audio y, si se indica, el subtítulo
     */
    public static MediaSource create(SelectedStreams selectedStreams, Uri subtitleFile, String subtitleLanguage) {
        List<MediaSource> sources = new ArrayList<>();
        boolean fastPath = selectedStreams.isFromFastPath();
        if (selectedStreams.isHls()) {
            sources.add(createHlsSource(selectedStreams.getVideoFormat(), fastPath));
        } else {
            sources.add(createProgressiveSource(selectedStreams.getVideoFormat(), fastPath));
            if (selectedStreams.hasSeparateAudio()) {
                sources.add(createProgressiveSource(selectedStreams.getAudioFormat(), fastPath));
            }
        }
        if (subtitleFile != null) sources.add(createSubtitleSource(subtitleFile, subtitleLanguage));
        if (sources.size() == 1) return sources.get(0);
        return new MergingMediaSource(true, sources.toArray(new MediaSource[0]));
    }

    /**
     * Subtítulo local (descargado previamente por {@link SubtitleDownloader}), marcado como pista por defecto.
     *
     * Desde Media3 1.4 el renderer de texto ya no decodifica WebVTT por sí mismo: exige que el subtítulo se
     * convierta a "cues" durante la extracción (si no, falla con ERROR_CODE_FAILED_RUNTIME_CHECK). Por eso se
     * carga como fuente progresiva con un {@link SubtitleExtractor}, igual que hace DefaultMediaSourceFactory.
     */
    private static MediaSource createSubtitleSource(Uri subtitleFile, String language) {
        Format subtitleFormat = new Format.Builder()
                .setSampleMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(language)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build();
        return new ProgressiveMediaSource.Factory(new FileDataSource.Factory(), new WebVttExtractorsFactory(subtitleFormat))
                .createMediaSource(MediaItem.fromUri(subtitleFile));
    }

    /**
     * Crea el extractor que convierte el fichero WebVTT en cues para el reproductor.
     */
    private static class WebVttExtractorsFactory implements ExtractorsFactory {
        private final Format subtitleFormat;

        WebVttExtractorsFactory(Format subtitleFormat) {
            this.subtitleFormat = subtitleFormat;
        }

        @Override
        public Extractor[] createExtractors() {
            SubtitleParser parser = new DefaultSubtitleParserFactory().create(subtitleFormat);
            return new Extractor[]{new SubtitleExtractor(parser, subtitleFormat)};
        }
    }

    /**
     * Fuente HLS para directos.
     */
    private static MediaSource createHlsSource(StreamFormat format, boolean fastPath) {
        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(format.url));
        return new HlsMediaSource.Factory(createDataSourceFactory(format, fastPath)).createMediaSource(mediaItem);
    }

    /**
     * Crea una fuente progresiva HTTP con las cabeceras que yt-dlp indica para el formato
     * (el User-Agent debe coincidir con el usado en la extracción o googlevideo responde 403).
     */
    private static MediaSource createProgressiveSource(StreamFormat format, boolean fastPath) {
        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(format.url));
        return new ProgressiveMediaSource.Factory(createDataSourceFactory(format, fastPath)).createMediaSource(mediaItem);
    }

    /**
     * Los streams de la vía rápida se descargan con el mismo cliente OkHttp (IPv4) con el que se pidieron,
     * porque la URL va ligada a esa IP; los de yt-dlp, con el cliente HTTP por defecto (como hasta ahora).
     */
    private static DataSource.Factory createDataSourceFactory(StreamFormat format, boolean fastPath) {
        Map<String, String> headers = new HashMap<>();
        if (format.httpHeaders != null) headers.putAll(format.httpHeaders);
        String userAgent = headers.remove(USER_AGENT_HEADER);
        if (fastPath) {
            OkHttpDataSource.Factory okHttpFactory = new OkHttpDataSource.Factory(HttpClients.fastPathClient())
                    .setDefaultRequestProperties(headers);
            if (userAgent != null) okHttpFactory.setUserAgent(userAgent);
            return okHttpFactory;
        }

        DefaultHttpDataSource.Factory dataSourceFactory = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(CONNECT_TIMEOUT_MILLIS)
                .setReadTimeoutMs(READ_TIMEOUT_MILLIS)
                .setDefaultRequestProperties(headers);
        if (userAgent != null) dataSourceFactory.setUserAgent(userAgent);
        return dataSourceFactory;
    }
}
