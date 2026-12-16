package com.eryos.youtuberviewer.innertube.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Una página de comentarios.
 */
public class CommentsPage {

    public final List<CommentItem> comments = new ArrayList<>();
    /** Total de comentarios ya formateado (solo en la primera página) o null. */
    public String totalCountText;
    /** Token de la página siguiente o null si no hay más. */
    public String continuationToken;
    /**
     * Parámetro para publicar un comentario nuevo en el vídeo. YouTube solo lo envía con la sesión iniciada
     * (y si los comentarios están abiertos); null si no se puede comentar.
     */
    public String createCommentParams;

    public boolean hasMore() {
        return continuationToken != null && !continuationToken.isEmpty();
    }
}
