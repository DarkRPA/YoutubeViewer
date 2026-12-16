package com.eryos.youtuberviewer.ui.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Lógica del minijuego "Caza-anuncios", independiente de Android para poder probarla.
 *
 * Caen anuncios y el jugador los revienta tocándolos:
 * <ul>
 *     <li>{@link AdKind#NORMAL}: 1 punto. Si llega al suelo, se pierde una vida.</li>
 *     <li>{@link AdKind#GOLDEN}: 5 puntos, más rápido. Si llega al suelo, se pierde una vida.</li>
 *     <li>{@link AdKind#VIRUS} (malo): tocarlo quita una vida. Hay que dejarlo caer.</li>
 *     <li>{@link AdKind#GLITCH} (malo): tocarlo activa el modo errático (los anuncios caen en zigzag).</li>
 *     <li>{@link AdKind#HEART}: recupera una vida, con un máximo de {@value #MAX_LIVES}.</li>
 * </ul>
 * Reventar anuncios seguidos en menos de {@value #COMBO_WINDOW_MILLIS} ms multiplica los puntos.
 * La velocidad y la frecuencia crecen con el tiempo y la puntuación.
 * Las coordenadas están en píxeles del área de juego y el tiempo en milisegundos.
 */
public class AdSmashGame {

    public enum State { WAITING_FIRST_TAP, PLAYING, GAME_OVER }

    public enum AdKind { NORMAL, GOLDEN, VIRUS, GLITCH, HEART }

    /** Sucesos que la vista convierte en sonido, vibración y efectos. */
    public enum Event { SMASH, BONUS, LIFE_LOST, LIFE_GAINED, ERRATIC_STARTED, GAME_OVER }

    public static final int MAX_LIVES = 3;
    static final long COMBO_WINDOW_MILLIS = 900;
    static final long ERRATIC_DURATION_MILLIS = 5000;
    static final float MAX_SPEED_MULTIPLIER = 3.5f;
    private static final long RESTART_GUARD_MILLIS = 700;
    private static final int MAX_COMBO_MULTIPLIER = 5;
    private static final float BASE_FALL_SPEED_FRACTION_PER_SECOND = 0.2f;
    private static final long BASE_SPAWN_INTERVAL_MILLIS = 1100;
    private static final long MIN_SPAWN_INTERVAL_MILLIS = 320;
    private static final float TOUCH_TOLERANCE_FRACTION = 0.15f;
    private static final long PARTICLE_LIFETIME_MILLIS = 600;
    private static final float ERRATIC_AMPLITUDE_FRACTION = 0.18f;

    /** Un anuncio que cae. */
    public static class FallingAd {
        public AdKind kind;
        public float centerX;
        public float centerY;
        /** Posición horizontal de referencia para el zigzag del modo errático. */
        public float baseX;
        public float width;
        public float height;
        public float speedPerMillis;
        public float rotationDegrees;
        /** Fase propia del zigzag para que cada anuncio se mueva distinto. */
        public float wobblePhase;
    }

    /** Partícula de la explosión al reventar un anuncio. */
    public static class Particle {
        public float x;
        public float y;
        public float velocityX;
        public float velocityY;
        public long ageMillis;
        public AdKind kind;

        public float getRemainingFraction() {
            return Math.max(0f, 1f - (float) ageMillis / PARTICLE_LIFETIME_MILLIS);
        }
    }

    private final Random random;
    private final List<FallingAd> ads = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<Event> pendingEvents = new ArrayList<>();
    private State state = State.WAITING_FIRST_TAP;
    private int score;
    private int lives = MAX_LIVES;
    private int comboMultiplier = 1;
    private long elapsedMillis;
    private long lastSmashAtMillis = -COMBO_WINDOW_MILLIS * 2;
    private long nextSpawnAtMillis;
    private long erraticUntilMillis;
    private long lastLifeLostAtMillis = -10_000;
    private long gameOverAtRealMillis;
    private long realClockMillis;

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

    public List<FallingAd> getAds() {
        return ads;
    }

    public List<Particle> getParticles() {
        return particles;
    }

    /** @return true mientras dura el modo errático */
    public boolean isErratic() {
        return state == State.PLAYING && elapsedMillis < erraticUntilMillis;
    }

    /** @return Milisegundos que le quedan al modo errático (0 si no está activo) */
    public long getErraticRemainingMillis() {
        return isErratic() ? erraticUntilMillis - elapsedMillis : 0;
    }

    /**
     * @return true mientras dura la pausa tras perder en la que un toque todavía no reinicia
     */
    public boolean isRestartGuardActive() {
        return state == State.GAME_OVER && realClockMillis - gameOverAtRealMillis < RESTART_GUARD_MILLIS;
    }

    /** @return Milisegundos desde la última vida perdida (para el temblor y el destello rojo) */
    public long getMillisSinceLifeLost() {
        return elapsedMillis - lastLifeLostAtMillis;
    }

    /**
     * Multiplicador de velocidad actual: crece con el tiempo de partida y con los puntos, con tope.
     */
    public float getSpeedMultiplier() {
        float bySeconds = elapsedMillis / 1000f * 0.03f;
        float byScore = score * 0.012f;
        return Math.min(MAX_SPEED_MULTIPLIER, 1f + bySeconds + byScore);
    }

    /** @return Nivel de dificultad mostrado al jugador (1, 2, 3...) */
    public int getLevel() {
        return 1 + (int) ((getSpeedMultiplier() - 1f) / 0.25f);
    }

    /**
     * Devuelve y vacía los sucesos ocurridos desde la última llamada.
     */
    public List<Event> consumeEvents() {
        List<Event> events = new ArrayList<>(pendingEvents);
        pendingEvents.clear();
        return events;
    }

    /** Vuelve al estado inicial (esperando el primer toque). */
    public void reset() {
        ads.clear();
        particles.clear();
        pendingEvents.clear();
        state = State.WAITING_FIRST_TAP;
        score = 0;
        lives = MAX_LIVES;
        comboMultiplier = 1;
        elapsedMillis = 0;
        nextSpawnAtMillis = 0;
        erraticUntilMillis = 0;
        lastSmashAtMillis = -COMBO_WINDOW_MILLIS * 2;
        lastLifeLostAtMillis = -10_000;
    }

    /**
     * Avanza la simulación.
     * @param deltaMillis Tiempo transcurrido desde la última llamada
     * @param areaWidth Ancho del área de juego
     * @param areaHeight Alto del área de juego
     */
    public void update(long deltaMillis, float areaWidth, float areaHeight) {
        realClockMillis += deltaMillis;
        updateParticles(deltaMillis);
        if (state != State.PLAYING || areaWidth <= 0 || areaHeight <= 0) return;

        elapsedMillis += deltaMillis;
        if (elapsedMillis - lastSmashAtMillis > COMBO_WINDOW_MILLIS) comboMultiplier = 1;
        if (elapsedMillis >= nextSpawnAtMillis) {
            spawnAd(chooseKind(), areaWidth, areaHeight);
            nextSpawnAtMillis = elapsedMillis + currentSpawnInterval();
        }

        boolean erratic = isErratic();
        Iterator<FallingAd> iterator = ads.iterator();
        while (iterator.hasNext()) {
            FallingAd ad = iterator.next();
            ad.centerY += ad.speedPerMillis * deltaMillis;
            ad.centerX = erratic ? erraticX(ad, areaWidth) : ad.baseX;
            if (ad.centerY - ad.height / 2 > areaHeight) {
                iterator.remove();
                if (ad.kind == AdKind.NORMAL || ad.kind == AdKind.GOLDEN) loseLife();
                if (state == State.GAME_OVER) return;
            }
        }
    }

    /**
     * Procesa un toque.
     * @return true si el toque ha tocado algún anuncio
     */
    public boolean tap(float x, float y, float areaWidth, float areaHeight) {
        if (state == State.WAITING_FIRST_TAP) {
            state = State.PLAYING;
            spawnAd(AdKind.NORMAL, areaWidth, areaHeight);
            nextSpawnAtMillis = elapsedMillis + currentSpawnInterval();
            return false;
        }
        if (state == State.GAME_OVER) {
            // Pequeña pausa para que un toque de la partida anterior no reinicie sin querer
            if (realClockMillis - gameOverAtRealMillis >= RESTART_GUARD_MILLIS) reset();
            return false;
        }

        FallingAd hit = findTouchedAd(x, y);
        if (hit == null) return false;
        ads.remove(hit);
        spawnParticles(hit);
        applyTapEffect(hit);
        return true;
    }

    private void applyTapEffect(FallingAd ad) {
        if (ad.kind == AdKind.VIRUS) {
            loseLife();
        } else if (ad.kind == AdKind.GLITCH) {
            erraticUntilMillis = elapsedMillis + ERRATIC_DURATION_MILLIS;
            pendingEvents.add(Event.ERRATIC_STARTED);
        } else if (ad.kind == AdKind.HEART) {
            if (lives < MAX_LIVES) lives++;
            pendingEvents.add(Event.LIFE_GAINED);
        } else {
            registerSmash(ad);
        }
    }

    private void registerSmash(FallingAd ad) {
        boolean continuesCombo = elapsedMillis - lastSmashAtMillis <= COMBO_WINDOW_MILLIS;
        comboMultiplier = continuesCombo ? Math.min(comboMultiplier + 1, MAX_COMBO_MULTIPLIER) : 1;
        lastSmashAtMillis = elapsedMillis;
        boolean golden = ad.kind == AdKind.GOLDEN;
        score += (golden ? 5 : 1) * comboMultiplier;
        pendingEvents.add(golden ? Event.BONUS : Event.SMASH);
    }

    private void loseLife() {
        lives--;
        comboMultiplier = 1;
        lastLifeLostAtMillis = elapsedMillis;
        pendingEvents.add(Event.LIFE_LOST);
        if (lives <= 0) {
            lives = 0;
            state = State.GAME_OVER;
            gameOverAtRealMillis = realClockMillis;
            ads.clear();
            pendingEvents.add(Event.GAME_OVER);
        }
    }

    /**
     * Elige el tipo del siguiente anuncio. Los malos aparecen más a medida que sube la dificultad.
     */
    private AdKind chooseKind() {
        float difficulty = (getSpeedMultiplier() - 1f) / (MAX_SPEED_MULTIPLIER - 1f);
        float virusProbability = 0.04f + difficulty * 0.16f;
        float glitchProbability = elapsedMillis > 8000 ? 0.06f : 0f;
        float heartProbability = lives < MAX_LIVES ? 0.03f : 0f;
        float goldenProbability = 0.07f;

        float roll = random.nextFloat();
        if (roll < virusProbability) return AdKind.VIRUS;
        roll -= virusProbability;
        if (roll < glitchProbability) return AdKind.GLITCH;
        roll -= glitchProbability;
        if (roll < heartProbability) return AdKind.HEART;
        roll -= heartProbability;
        if (roll < goldenProbability) return AdKind.GOLDEN;
        return AdKind.NORMAL;
    }

    /**
     * Crea un anuncio de un tipo concreto en la parte superior (también lo usan las pruebas).
     */
    FallingAd spawnAd(AdKind kind, float areaWidth, float areaHeight) {
        FallingAd ad = new FallingAd();
        ad.kind = kind;
        float sizeFactor = kind == AdKind.GOLDEN || kind == AdKind.HEART ? 0.7f : 1f;
        ad.width = Math.min(areaWidth * 0.26f, 260f) * sizeFactor;
        ad.height = ad.width * 0.55f;
        ad.baseX = ad.width / 2 + random.nextFloat() * (areaWidth - ad.width);
        ad.centerX = ad.baseX;
        ad.centerY = -ad.height / 2;
        float speedFraction = BASE_FALL_SPEED_FRACTION_PER_SECOND * getSpeedMultiplier();
        if (kind == AdKind.GOLDEN) speedFraction *= 1.6f;
        if (kind == AdKind.HEART) speedFraction *= 1.3f;
        ad.speedPerMillis = areaHeight * speedFraction / 1000f;
        ad.rotationDegrees = (random.nextFloat() - 0.5f) * 16f;
        ad.wobblePhase = random.nextFloat() * (float) (Math.PI * 2);
        ads.add(ad);
        return ad;
    }

    /**
     * Posición en zigzag durante el modo errático, sin salirse del área.
     */
    private float erraticX(FallingAd ad, float areaWidth) {
        double wave = Math.sin(elapsedMillis / 160.0 + ad.wobblePhase);
        float x = ad.baseX + (float) wave * areaWidth * ERRATIC_AMPLITUDE_FRACTION;
        return Math.max(ad.width / 2, Math.min(areaWidth - ad.width / 2, x));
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

    private long currentSpawnInterval() {
        long interval = (long) (BASE_SPAWN_INTERVAL_MILLIS / getSpeedMultiplier());
        return Math.max(MIN_SPAWN_INTERVAL_MILLIS, interval);
    }

    private void spawnParticles(FallingAd ad) {
        int particleCount = ad.kind == AdKind.NORMAL ? 12 : 18;
        for (int index = 0; index < particleCount; index++) {
            Particle particle = new Particle();
            particle.x = ad.centerX;
            particle.y = ad.centerY;
            double angle = random.nextDouble() * Math.PI * 2;
            float speed = 0.15f + random.nextFloat() * 0.35f;
            particle.velocityX = (float) Math.cos(angle) * speed;
            particle.velocityY = (float) Math.sin(angle) * speed;
            particle.kind = ad.kind;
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
