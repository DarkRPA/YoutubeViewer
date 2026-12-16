package com.eryos.youtuberviewer.ui.downloads;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Pruebas de la obtención del título a partir del nombre del fichero descargado.
 */
public class DownloadsStoreTest {

    @Test
    public void removesVideoIdAndExtension() {
        assertEquals("Mi vídeo favorito", DownloadsStore.buildTitleFromFileName("Mi vídeo favorito [dQw4w9WgXcQ].mp4"));
    }

    @Test
    public void keepsNamesWithoutId() {
        assertEquals("otro archivo", DownloadsStore.buildTitleFromFileName("otro archivo.mkv"));
    }

    @Test
    public void keepsBracketsInsideTheTitle() {
        assertEquals("Concierto [en directo]", DownloadsStore.buildTitleFromFileName("Concierto [en directo] [abc123].mp4"));
    }
}
