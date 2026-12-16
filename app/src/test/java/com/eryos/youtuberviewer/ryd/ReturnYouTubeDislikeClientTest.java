package com.eryos.youtuberviewer.ryd;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.IOException;

/**
 * Pruebas del análisis de la respuesta de Return YouTube Dislike.
 */
public class ReturnYouTubeDislikeClientTest {

    @Test
    public void parsesVotesAndComputesRatio() throws IOException {
        VideoVotes votes = new ReturnYouTubeDislikeClient().parseVotes(
                "{\"id\":\"dQw4w9WgXcQ\",\"likes\":18000000,\"dislikes\":2000000,\"rating\":4.6,\"viewCount\":1800000000}");

        assertEquals(18000000, votes.likes);
        assertEquals(2000000, votes.dislikes);
        assertEquals(0.9, votes.getLikeRatio(), 0.0001);
    }

    @Test
    public void ratioIsNeutralWithoutVotes() throws IOException {
        assertEquals(0.5, new ReturnYouTubeDislikeClient().parseVotes("{\"likes\":0,\"dislikes\":0}").getLikeRatio(), 0.0001);
    }

    @Test(expected = IOException.class)
    public void rejectsInvalidJson() throws IOException {
        new ReturnYouTubeDislikeClient().parseVotes("not json");
    }
}
