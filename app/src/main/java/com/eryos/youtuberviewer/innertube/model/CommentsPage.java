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

    public boolean hasMore() {
        return continuationToken != null && !continuationToken.isEmpty();
    }
}
