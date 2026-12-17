package com.eryos.youtuberviewer.innertube.model;

/**
 * Datos de la página de un vídeo: información principal, relacionados y acceso a los comentarios.
 */
public class WatchPage {

    public String videoId;
    public String title;
    public String viewCountText;
    public String publishedText;
    public String description;
    public String channelName;
    public String channelId;
    public String channelAvatarUrl;
    public String subscriberCountText;
    /** Número de "me gusta" según YouTube ("19 M"); respaldo si Return YouTube Dislike no responde. */
    public String likeCountText;
    /** Primera página de vídeos relacionados (con su token de continuación). */
    public FeedPage related = new FeedPage();
    /** Token para pedir la primera página de comentarios o null si están desactivados. */
    public String commentsContinuationToken;
    /** true si el usuario ya está suscrito al canal (solo fiable con la sesión iniciada). */
    public boolean isSubscribed;
    /** Parámetro de {@code subscription/subscribe} o null si YouTube no lo ha enviado. */
    public String subscribeParams;
    /** Parámetro de {@code subscription/unsubscribe} o null si YouTube no lo ha enviado. */
    public String unsubscribeParams;
}
