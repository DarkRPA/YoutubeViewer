package com.eryos.youtuberviewer.ryd;

/**
 * Votos de un vídeo según Return YouTube Dislike.
 */
public class VideoVotes {

    public String id;
    public long likes;
    public long dislikes;
    public double rating;
    public long viewCount;

    /**
     * @return Proporción de "me gusta" entre 0 y 1 (0,5 si no hay votos)
     */
    public double getLikeRatio() {
        long total = likes + dislikes;
        if (total <= 0) return 0.5;
        return (double) likes / total;
    }
}
