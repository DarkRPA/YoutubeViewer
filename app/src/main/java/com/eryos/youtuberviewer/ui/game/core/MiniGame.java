package com.eryos.youtuberviewer.ui.game.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Base de la lógica de un minijuego, independiente de Android para poder probarla en la JVM.
 *
 * El anfitrión ({@code MiniGameHostView}) se encarga de la pantalla de presentación, del marcador común y de la
 * pantalla final; cada juego solo implementa sus reglas:
 * <ol>
 *     <li>{@link #setArea(float, float)} indica el tamaño del área de juego en píxeles.</li>
 *     <li>{@link #start()} prepara una partida nueva.</li>
 *     <li>{@link #update(long)} avanza la simulación en cada fotograma.</li>
 *     <li>{@code onPointer…} reciben los toques.</li>
 *     <li>Cuando el jugador pierde, el juego llama a {@link #endGame()}.</li>
 * </ol>
 * Las coordenadas están en píxeles del área de juego y el tiempo en milisegundos.
 */
public abstract class MiniGame {

    /** Milisegundos durante los que se muestra el efecto de "golpe" (temblor y destello) tras un fallo. */
    public static final long HIT_EFFECT_MILLIS = 350;

    protected final Random random;
    protected final ParticleSystem particles = new ParticleSystem();
    protected float width;
    protected float height;
    protected long elapsedMillis;

    private final List<GameEvent> pendingEvents = new ArrayList<>();
    private int score;
    private boolean over;
    private long lastHitAtMillis = -HIT_EFFECT_MILLIS * 10;

    protected MiniGame(Random random) {
        this.random = random;
    }

    /**
     * Cambia el tamaño del área de juego (al crear la vista o al girar la pantalla).
     */
    public final void setArea(float areaWidth, float areaHeight) {
        boolean changed = areaWidth != width || areaHeight != height;
        width = areaWidth;
        height = areaHeight;
        if (changed && areaWidth > 0 && areaHeight > 0) onAreaChanged();
    }

    /** Empieza una partida nueva desde cero. */
    public final void start() {
        score = 0;
        over = false;
        elapsedMillis = 0;
        lastHitAtMillis = -HIT_EFFECT_MILLIS * 10;
        pendingEvents.clear();
        particles.clear();
        onStart();
    }

    /**
     * Avanza la simulación. Las partículas siguen moviéndose aunque la partida haya terminado.
     * @param deltaMillis Tiempo transcurrido desde el fotograma anterior
     */
    public final void update(long deltaMillis) {
        particles.update(deltaMillis);
        if (over || width <= 0 || height <= 0) return;
        elapsedMillis += deltaMillis;
        onUpdate(deltaMillis);
    }

    /** Dedo apoyado en la pantalla. */
    public void onPointerDown(float x, float y) {
    }

    /** Dedo arrastrado por la pantalla. */
    public void onPointerMove(float x, float y) {
    }

    /** Dedo levantado. */
    public void onPointerUp(float x, float y) {
    }

    /** Prepara el estado inicial de la partida (área ya conocida). */
    protected abstract void onStart();

    /** Avanza la simulación de la partida en curso. */
    protected abstract void onUpdate(long deltaMillis);

    /** El área ha cambiado de tamaño: los juegos que guardan posiciones absolutas las recolocan aquí. */
    protected void onAreaChanged() {
    }

    // ---------------------------------------------------------------- Estado para el anfitrión

    public int getScore() {
        return score;
    }

    public boolean isOver() {
        return over;
    }

    /** @return Ancho del área de juego en píxeles */
    public float getWidth() {
        return width;
    }

    /** @return Alto del área de juego en píxeles */
    public float getHeight() {
        return height;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public ParticleSystem getParticles() {
        return particles;
    }

    /** @return Milisegundos que quedan si el juego es contra reloj, o -1 si no lo es */
    public long getRemainingMillis() {
        return -1;
    }

    /** @return Duración total de la partida si es contra reloj, o -1 si no lo es */
    public long getTotalMillis() {
        return -1;
    }

    /** @return Vidas que quedan, o -1 si el juego no tiene vidas */
    public int getLives() {
        return -1;
    }

    /** @return Vidas máximas, o -1 si el juego no tiene vidas */
    public int getMaxLives() {
        return -1;
    }

    /** @return Multiplicador de combo actual (sube el tono del sonido de acierto); 1 si no hay combo */
    public int getComboLevel() {
        return 1;
    }

    /** @return Milisegundos desde el último fallo, para el temblor y el destello rojo */
    public long getMillisSinceHit() {
        return elapsedMillis - lastHitAtMillis;
    }

    /** @return Sucesos ocurridos desde la última llamada (y los olvida) */
    public List<GameEvent> consumeEvents() {
        List<GameEvent> events = new ArrayList<>(pendingEvents);
        pendingEvents.clear();
        return events;
    }

    // ---------------------------------------------------------------- Ayudas para los juegos

    protected void addScore(int points) {
        score += points;
    }

    protected void setScore(int newScore) {
        score = newScore;
    }

    protected void emit(GameEvent event) {
        pendingEvents.add(event);
    }

    /** Marca un fallo: suena el sonido negativo y el anfitrión hace temblar la pantalla. */
    protected void registerHit() {
        lastHitAtMillis = elapsedMillis;
        emit(GameEvent.NEGATIVE);
    }

    /** Termina la partida (solo la primera vez que se llama). */
    protected void endGame() {
        if (over) return;
        over = true;
        emit(GameEvent.GAME_OVER);
    }

    /** @return Valor aleatorio entre {@code min} (incluido) y {@code max} (excluido) */
    protected float randomBetween(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }
}
