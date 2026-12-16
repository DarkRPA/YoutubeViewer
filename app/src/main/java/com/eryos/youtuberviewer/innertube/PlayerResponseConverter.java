package com.eryos.youtuberviewer.innertube;

import com.eryos.youtuberviewer.extractor.StreamFormat;
import com.eryos.youtuberviewer.extractor.StreamInfo;
import com.eryos.youtuberviewer.extractor.SubtitleTrack;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.Collections;
import java.util.Locale;

/**
 * Convierte la respuesta de {@code youtubei/v1/player} al mismo modelo que produce yt-dlp
 * ({@link StreamInfo}/{@link StreamFormat}), para reutilizar el selector de calidad y el reproductor.
 */
public class PlayerResponseConverter {

    private static final String PLAYABLE_STATUS = "OK";
    private static final int ORIGINAL_LANGUAGE_PREFERENCE = 10;
    private static final int DUBBED_LANGUAGE_PREFERENCE = -1;

    /**
     * @param videoId Vídeo pedido
     * @param playerResponse Respuesta del endpoint player
     * @param userAgent User-Agent con el que hay que descargar los streams
     * @return Información del vídeo con sus formatos directos
     * @throws IOException Si el vídeo no es reproducible con este cliente o no trae URLs directas
     */
    public StreamInfo convert(String videoId, JsonElement playerResponse, String userAgent) throws IOException {
        String status = JsonNavigator.string(playerResponse, "playabilityStatus", "status");
        if (!PLAYABLE_STATUS.equals(status)) {
            String reason = JsonNavigator.string(playerResponse, "playabilityStatus", "reason");
            throw new IOException("Vídeo no disponible por la vía rápida (" + status + "): " + reason);
        }

        StreamInfo info = new StreamInfo();
        info.id = videoId;
        info.resolvedByFastPath = true;
        info.title = JsonNavigator.string(playerResponse, "videoDetails", "title");
        info.uploader = JsonNavigator.string(playerResponse, "videoDetails", "author");
        String lengthSeconds = JsonNavigator.string(playerResponse, "videoDetails", "lengthSeconds");
        if (lengthSeconds != null) info.duration = Double.parseDouble(lengthSeconds);

        addFormats(info, JsonNavigator.array(playerResponse, "streamingData", "adaptiveFormats"), userAgent);
        addFormats(info, JsonNavigator.array(playerResponse, "streamingData", "formats"), userAgent);
        addHlsManifest(info, JsonNavigator.string(playerResponse, "streamingData", "hlsManifestUrl"), userAgent);
        addCaptions(info, JsonNavigator.object(playerResponse, "captions", "playerCaptionsTracklistRenderer"),
                Locale.getDefault().getLanguage());
        if (info.getFormatsOrEmpty().isEmpty()) throw new IOException("La respuesta no trae URLs directas");
        return info;
    }

    private void addFormats(StreamInfo info, JsonArray formats, String userAgent) {
        for (JsonElement formatElement : formats) {
            String url = JsonNavigator.string(formatElement, "url");
            // Los formatos con firma cifrada ("signatureCipher") no se pueden usar sin yt-dlp
            if (url == null) continue;
            info.formats.add(toStreamFormat(formatElement.getAsJsonObject(), url, userAgent));
        }
    }

    /**
     * Convierte las pistas de subtítulos al formato de yt-dlp. Las de tipo {@code asr} (reconocimiento de voz)
     * son automáticas y se marcan como originales; además se ofrece la traducción automática al idioma del
     * dispositivo si el vídeo no tiene subtítulos en él.
     */
    void addCaptions(StreamInfo info, JsonObject captionsRenderer, String deviceLanguage) {
        if (captionsRenderer == null) return;
        String firstTrackUrl = null;
        boolean hasDeviceLanguage = false;
        for (JsonElement track : JsonNavigator.array(captionsRenderer, "captionTracks")) {
            String baseUrl = JsonNavigator.string(track, "baseUrl");
            String languageCode = JsonNavigator.string(track, "languageCode");
            if (baseUrl == null || languageCode == null) continue;
            if (firstTrackUrl == null) firstTrackUrl = baseUrl;
            if (languageCode.startsWith(deviceLanguage)) hasDeviceLanguage = true;

            SubtitleTrack subtitle = new SubtitleTrack();
            subtitle.ext = "vtt";
            subtitle.url = baseUrl + "&fmt=vtt";
            subtitle.name = JsonNavigator.textAt(track, "name");
            boolean automatic = "asr".equals(JsonNavigator.string(track, "kind"));
            if (automatic) {
                info.automaticCaptions.put(languageCode + "-orig", Collections.singletonList(subtitle));
            } else {
                info.subtitles.put(languageCode, Collections.singletonList(subtitle));
            }
        }
        if (firstTrackUrl != null && !hasDeviceLanguage) {
            SubtitleTrack translated = new SubtitleTrack();
            translated.ext = "vtt";
            translated.url = firstTrackUrl + "&fmt=vtt&tlang=" + deviceLanguage;
            translated.name = new Locale(deviceLanguage).getDisplayLanguage(new Locale(deviceLanguage)) + " (traducción)";
            info.automaticCaptions.put(deviceLanguage, Collections.singletonList(translated));
        }
    }

    /**
     * Los directos solo traen una lista HLS maestra (adaptativa). Se añade como formato de respaldo:
     * el selector solo la usa si no hay formatos directos.
     */
    private void addHlsManifest(StreamInfo info, String hlsManifestUrl, String userAgent) {
        if (hlsManifestUrl == null) return;
        StreamFormat hls = new StreamFormat();
        hls.formatId = "hls-master";
        hls.url = hlsManifestUrl;
        hls.protocol = "m3u8_native";
        hls.vcodec = "avc1";
        hls.acodec = "mp4a";
        hls.ext = "mp4";
        hls.httpHeaders.put("User-Agent", userAgent);
        info.formats.add(hls);
    }

    StreamFormat toStreamFormat(JsonObject format, String url, String userAgent) {
        StreamFormat streamFormat = new StreamFormat();
        streamFormat.url = url;
        streamFormat.protocol = "https";
        streamFormat.formatId = String.valueOf(intOrNull(format, "itag"));
        streamFormat.httpHeaders.put("User-Agent", userAgent);

        String mimeType = JsonNavigator.string(format, "mimeType");
        String container = parseContainer(mimeType);
        streamFormat.ext = "webm".equals(container) ? "webm" : "mp4";
        String[] codecs = parseCodecs(mimeType);
        boolean isVideo = mimeType != null && mimeType.startsWith("video/");
        if (isVideo) {
            streamFormat.vcodec = codecs.length > 0 ? codecs[0] : null;
            streamFormat.acodec = codecs.length > 1 ? codecs[1] : StreamFormat.NO_CODEC;
        } else {
            streamFormat.vcodec = StreamFormat.NO_CODEC;
            streamFormat.acodec = codecs.length > 0 ? codecs[0] : null;
        }

        streamFormat.width = intOrNull(format, "width");
        streamFormat.height = intOrNull(format, "height");
        Integer fps = intOrNull(format, "fps");
        streamFormat.fps = fps == null ? null : fps.doubleValue();
        Integer bitrate = intOrNull(format, "bitrate");
        streamFormat.tbr = bitrate == null ? null : bitrate / 1000.0;
        if (!isVideo) {
            Integer averageBitrate = intOrNull(format, "averageBitrate");
            Integer audioBitrate = averageBitrate != null ? averageBitrate : bitrate;
            streamFormat.abr = audioBitrate == null ? null : audioBitrate / 1000.0;
        }

        String qualityLabel = JsonNavigator.string(format, "qualityLabel");
        streamFormat.dynamicRange = qualityLabel != null && qualityLabel.toUpperCase(Locale.ROOT).contains("HDR") ? "HDR" : "SDR";
        streamFormat.formatNote = qualityLabel;

        JsonObject audioTrack = JsonNavigator.object(format, "audioTrack");
        if (audioTrack != null) {
            JsonElement isDefault = JsonNavigator.path(audioTrack, "audioIsDefault");
            boolean original = isDefault != null && isDefault.getAsBoolean();
            streamFormat.languagePreference = original ? ORIGINAL_LANGUAGE_PREFERENCE : DUBBED_LANGUAGE_PREFERENCE;
        }
        JsonElement isDrc = JsonNavigator.path(format, "isDrc");
        if (isDrc != null && isDrc.getAsBoolean()) streamFormat.formatId += "-drc";
        return streamFormat;
    }

    /** {@code video/webm; codecs="vp9"} → {@code webm}. */
    static String parseContainer(String mimeType) {
        if (mimeType == null) return null;
        int slash = mimeType.indexOf('/');
        int semicolon = mimeType.indexOf(';');
        if (slash < 0) return null;
        return mimeType.substring(slash + 1, semicolon < 0 ? mimeType.length() : semicolon).trim();
    }

    /** {@code video/mp4; codecs="avc1.42001E, mp4a.40.2"} → {@code [avc1.42001E, mp4a.40.2]}. */
    static String[] parseCodecs(String mimeType) {
        if (mimeType == null) return new String[0];
        int start = mimeType.indexOf("codecs=\"");
        if (start < 0) return new String[0];
        int end = mimeType.indexOf('"', start + 8);
        String list = mimeType.substring(start + 8, end < 0 ? mimeType.length() : end);
        String[] codecs = list.split(",");
        for (int index = 0; index < codecs.length; index++) codecs[index] = codecs[index].trim();
        return codecs;
    }

    private static Integer intOrNull(JsonObject object, String key) {
        JsonElement element = JsonNavigator.path(object, key);
        if (element == null || !element.isJsonPrimitive()) return null;
        try {
            return element.getAsInt();
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
