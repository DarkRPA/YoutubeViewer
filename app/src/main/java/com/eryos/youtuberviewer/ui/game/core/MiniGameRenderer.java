package com.eryos.youtuberviewer.ui.game.core;

import android.graphics.Canvas;

/**
 * Dibuja el estado de un minijuego. Cada juego tiene su renderer, que conoce la clase concreta de su lógica.
 * El lienzo ya está recortado y trasladado al área de juego (sin el marcador ni la barra inferior).
 */
public interface MiniGameRenderer {

    /**
     * @param canvas Lienzo con el origen en la esquina superior izquierda del área de juego
     * @param painter Utilidades de dibujo comunes
     */
    void draw(Canvas canvas, GamePainter painter);
}
