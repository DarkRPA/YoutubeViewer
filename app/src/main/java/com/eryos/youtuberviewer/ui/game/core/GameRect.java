package com.eryos.youtuberviewer.ui.game.core;

/**
 * Rectángulo sin dependencias de Android, para que la lógica de los juegos pueda calcular zonas táctiles.
 */
public class GameRect {

    public float left;
    public float top;
    public float right;
    public float bottom;

    public GameRect set(float newLeft, float newTop, float newRight, float newBottom) {
        left = newLeft;
        top = newTop;
        right = newRight;
        bottom = newBottom;
        return this;
    }

    public boolean contains(float x, float y) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    public float width() {
        return right - left;
    }

    public float height() {
        return bottom - top;
    }

    public float centerX() {
        return (left + right) / 2;
    }

    public float centerY() {
        return (top + bottom) / 2;
    }
}
