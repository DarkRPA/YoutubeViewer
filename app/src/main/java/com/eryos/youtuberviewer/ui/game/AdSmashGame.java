package com.eryos.youtuberviewer.ui.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Lógica del minijuego "Caza-anuncios", independiente de Android para poder probarla:
 * caen bloques de anuncio y el jugador los revienta tocándolos antes de que lleguen al suelo.
 * <ul>
 *     <li>Anuncio normal: 1 punto. Anuncio dorado (más rápido y pequeño): 5 puntos.</li>
 *     <li>Reventar anuncios seguidos en menos de {@value #COMBO_WINDOW_MILLIS} ms multiplica los puntos (x2, x3...).</li>
 *     <li>Cada anuncio que llega al suelo quita una vida; con 0 vidas se acaba la partida.</li>
 *     <li>La velocidad y la frecuencia de aparición crecen con la puntuación.</li>
 * </ul>
 * Las coordenadas están en píxeles del área de juego; el tiempo en milisegundos.
 */
public class AdSmashGame {

    public enum State { WAITING_FIRST_TAP, PLAYING, GAME_OVER }

    public static final int INITIAL_LIVES = 3;
    static final long COMBO_WINDOW_MILLIS = 900;
    private static final int MAX_COMBO_MULTIPLIER = 5;
    private static final float GOLDEN_PROBABILITY = 0.08f;
    private static final float BASE_FALL_SPEED_FRACTION_PER_SECOND = 0.22f;
    private static final float SPEED_INCREASE_PER_POINT = 0.006f;
    private static final long BASE_SPAWN_INTERVAL_MILLIS = 1100;
    private static final long MIN_SPAWN_INTERVAL_MILLIS = 380;
    private static final float TOUCH_TOLERANCE_FRACTION = 0.15f;
    private static final long PARTICLE_LIFETIME_MILLIS = 600;

    /** Un anuncio que cae. */
    public static class FallingAd {
        public float centerX;
        public float centerY;
        public float width;
        public float height;
        public float speedPerMillis;
        public boolean golden;
        public float rotationDegrees;
    }

    /** Partícula de la explosión al reventar un anuncio. */
    public static class Particle {
        public float x;
        public float y;
        public float velocityX;
        public float velocityY;
        public long ageMillis;
        public boolean golden;

        public float getRemainingFraction() {
            return Math.max(0f, 1f - (float) ageMillis / PARTICLE_LIFETIME_MILLIS);
        }
    }

    private final Random random;
    private final List<FallingAd> ads = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private State state = State.WAITING_FIRST_TAP;
    private int score;
    private int lives = INITIAL_LIVES;
    private int comboMultiplier = 1;
    private long elapsedMillis;
    private long lastSmashAtMillis = -COMBO_WINDOW_MILLIS * 2;
    private long nextSpawnAtMillis;
    private int lastPointsGained;

    public AdSmashGame(Random random) {
        this.random = random;
    }

    public State getState() {
        return state;
    }

    public int getScore() {
        return score;
    }

    public int getLives() {
        return lives;
    }

    public int getComboMultiplier() {
        return comboMultiplier;
    }

    public int getLastPointsGained() {
        return lastPointsGained;
    }

    public List<FallingAd> getAds() {
        return ads;
    }

    public List<Particle> getParticles() {
        return particles;
    }

    /** Vuelve al estado inicial (esperando el primer toque). */
    public void reset() {
        ads.clear();
        particles.clear();
        state = State.WAITING_FIRST_TAP;
        score = 0;
        lives = INITIAL_LIVES;
        comboMultiplier = 1;
        elapsedMillis = 0;
        nextSpawnAtMillis = 0;
        lastSmashAtMillis = -COMBO_WINDOW_MILLIS * 2;
    }

    /**
     * Avanza la simulación.
     * @param deltaMillis Tiempo transcurrido desde la última llamada
     * @param areaWidth Ancho del área de juego
     * @param areaHeight Alto del área de juego
     */
    public void update(long deltaMillis, float areaWidth, float areaHeight) {
        updateParticles(deltaMillis);
        if (state != State.PLAYING || areaWidth <= 0 || areaHeight <= 0) return;

        elapsedMillis += deltaMillis;
        if (elapsedMillis - lastSmashAtMillis > COMBO_WINDOW_MILLIS) comboMultiplier = 1;
        if (elapsedMillis >= nextSpawnAtMillis) {
            spawnAd(areaWidth, areaHeight);
            nextSpawnAtMillis = elapsedMillis + currentSpawnInterval();
        }

        Iterator<FallingAd> iterator = ads.iterator();
        while (iterator.hasNext()) {
            FallingAd ad = iterator.next();
            ad.centerY += ad.speedPerMillis * deltaMillis;
            if (ad.centerY - ad.height / 2 > areaHeight) {
                iterator.remove();
                loseLife();
            }
        }
    }

    /**
     * Procesa un toque.
     * @return true si el toque ha reventado un anuncio
     */
    public boolean tap(float x, float y, float areaWidth, float areaHeight) {
        if (state == State.WAITING_FIRST_TAP) {
            state = State.PLAYING;
            spawnAd(areaWidth, areaHeight);
            nextSpawnAtMillis = elapsedMillis + currentSpawnInterval();
            return false;
        }
        if (state == State.GAME_OVER) {
            reset();
            return false;
        }

        FallingAd hit = findTouchedAd(x, y);
        if (hit == null) return false;
        ads.remove(hit);
        registerSmash(hit);
        return true;
    }

    private FallingAd findTouchedAd(float x, float y) {
        // Se recorre al revés para dar prioridad al anuncio dibujado encima
        for (int index = ads.size() - 1; index >= 0; index--) {
            FallingAd ad = ads.get(index);
            float halfWidth = ad.width / 2 * (1 + TOUCH_TOLERANCE_FRACTION);
            float halfHeight = ad.height / 2 * (1 + TOUCH_TOLERANCE_FRACTION);
            if (Math.abs(x - ad.centerX) <= halfWidth && Math.abs(y - ad.centerY) <= halfHeight) return ad;
        }
        return null;
    }

    private void registerSmash(FallingAd ad) {
        boolean continuesCombo = elapsedMillis - lastSmashAtMillis <= COMBO_WINDOW_MILLIS;
        comboMultiplier = continuesCombo ? Math.min(comboMultiplier + 1, MAX_COMBO_MULTIPLIER) : 1;
        lastSmashAtMillis = elapsedMillis;
        lastPointsGained = (ad.golden ? 5 : 1) * comboMultiplier;
        score += lastPointsGained;
        spawnParticles(ad);
    }

    private void loseLife() {
        lives--;
        comboMultiplier = 1;
        if (lives <= 0) {
            lives = 0;
            state = State.GAME_OVER;
            ads.clear();
        }
    }

    private void spawnAd(float areaWidth, float areaHeight) {
        FallingAd ad = new FallingAd();
        ad.golden = random.nextFloat() < GOLDEN_PROBABILITY;
        float sizeFactor = ad.golden ? 0.7f : 1f;
        ad.width = Math.min(areaWidth * 0.26f, 260f) * sizeFactor;
        ad.height = ad.width * 0.55f;
        ad.centerX = ad.width / 2 + random.nextFloat() * (areaWidth - ad.width);
        ad.centerY = -ad.height / 2;
        float speedFraction = BASE_FALL_SPEED_FRACTION_PER_SECOND * (1 + score * SPEED_INCREASE_PER_POINT);
        if (ad.golden) speedFraction *= 1.6f;
        ad.speedPerMillis = areaHeight * speedFraction / 1000f;
        ad.rotationDegrees = (random.nextFloat() - 0.5f) * 16f;
        ads.add(ad);
    }

    private long currentSpawnInterval() {
        long interval = BASE_SPAWN_INTERVAL_MILLIS - score * 12L;
        return Math.max(MIN_SPAWN_INTERVAL_MILLIS, interval);
    }

    private void spawnParticles(FallingAd ad) {
        int particleCount = ad.golden ? 18 : 12;
        for (int index = 0; index < particleCount; index++) {
            Particle particle = new Particle();
            particle.x = ad.centerX;
            particle.y = ad.centerY;
            double angle = random.nextDouble() * Math.PI * 2;
            float speed = 0.15f + random.nextFloat() * 0.35f;
            particle.velocityX = (float) Math.cos(angle) * speed;
            particle.velocityY = (float) Math.sin(angle) * speed;
            particle.golden = ad.golden;
            particles.add(particle);
        }
    }

    private void updateParticles(long deltaMillis) {
        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.ageMillis += deltaMillis;
            particle.x += particle.velocityX * deltaMillis;
            particle.y += particle.velocityY * deltaMillis;
            particle.velocityY += 0.0008f * deltaMillis;
            if (particle.ageMillis >= PARTICLE_LIFETIME_MILLIS) iterator.remove();
        }
    }
}
