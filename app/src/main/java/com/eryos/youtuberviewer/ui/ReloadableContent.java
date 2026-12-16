package com.eryos.youtuberviewer.ui;

/**
 * Pestaña cuyo contenido puede recargarse (tras iniciar/cerrar sesión) y volver al principio.
 */
public interface ReloadableContent {

    /** Descarta el contenido actual y lo vuelve a pedir. */
    void reloadContent();

    /** Desplaza la lista al principio. */
    void scrollToTop();
}
