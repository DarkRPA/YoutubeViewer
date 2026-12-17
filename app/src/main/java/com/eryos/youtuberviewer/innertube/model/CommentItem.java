package com.eryos.youtuberviewer.innertube.model;

/**
 * Un comentario de primer nivel de un vídeo.
 */
public class CommentItem {

    public String commentId;
    public String authorName;
    public String authorAvatarUrl;
    public String text;
    public String publishedText;
    /** Número de "me gusta" ya formateado ("76 K") o null si no tiene. */
    public String likeCountText;
    /** Número de respuestas ya formateado o null si no tiene. */
    public String replyCountText;
    /** true si el autor del comentario es el creador del vídeo. */
    public boolean isCreator;
    /** Token para pedir las respuestas de este comentario, o null si no tiene. */
    public String repliesContinuationToken;
    /** Parámetro para responder a este comentario (solo con sesión) o null si no se puede. */
    public String createReplyParams;
    /** true si es una respuesta a otro comentario (se muestra sangrada). */
    public boolean isReply;
}
