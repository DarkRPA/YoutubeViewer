package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * "Cuchillos": un tronco gira en la parte de arriba y cada toque lanza un cuchillo desde abajo. El cuchillo se
 * clava donde golpea; si toca a otro ya clavado, rebota y la partida termina. Al clavar todos los cuchillos del
 * nivel el tronco se rompe y empieza el siguiente, con más cuchillos, algunos ya clavados y giros más traicioneros
 * (cambios de sentido y de velocidad).
 *
 * Los ángulos de los cuchillos clavados están en grados relativos al tronco; el punto de impacto está siempre
 * abajo del todo (90° en coordenadas de pantalla).
 */
public class KnivesGame extends MiniGame {

    private static final float LOG_RADIUS_FRACTION = 0.17f;
    private static final float KNIFE_LENGTH_FRACTION = 0.17f;
    private static final float KNIFE_SPEED_FRACTION = 0.0045f;
    private static final float MIN_GAP_DEGREES = 13f;
    private static final float BASE_SPIN_DEGREES_PER_MILLIS = 0.11f;
    private static final long LEVEL_BREAK_MILLIS = 700;
    private static final float IMPACT_ANGLE_DEGREES = 90f;

    private final List<Float> stuckKnives = new ArrayList<>();
    private float unit;
    private int level;
    private int knivesLeft;
    private float logRotationDegrees;
    private boolean knifeFlying;
    private float flyingKnifeTipY;
    private boolean bouncing;
    private float bounceX;
    private float bounceY;
    private float bounceRotationDegrees;
    private long levelBrokenAtMillis;
    /** true mientras el tronco está roto, entre un nivel y el siguiente. */
    private boolean waitingNextLevel;
    private long levelStartedAtMillis;

    public KnivesGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        unit = Math.min(width, height);
        level = 0;
        bouncing = false;
        waitingNextLevel = false;
        startLevel(1);
    }

    /** Prepara un nivel: cuchillos que lanzar y algunos ya clavados, bien separados entre sí. */
    private void startLevel(int newLevel) {
        level = newLevel;
        stuckKnives.clear();
        knivesLeft = Math.min(10, 5 + level);
        int preStuck = Math.min(level - 1, 4);
        while (stuckKnives.size() < preStuck) {
            float angle = random.nextFloat() * 360f;
            if (isFarFromStuckKnives(angle, 30f)) stuckKnives.add(angle);
        }
        logRotationDegrees = 0;
        knifeFlying = false;
        levelStartedAtMillis = elapsedMillis;
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        if (waitingNextLevel) {
            if (elapsedMillis - levelBrokenAtMillis >= LEVEL_BREAK_MILLIS) {
                waitingNextLevel = false;
                startLevel(level + 1);
            }
            return;
        }
        logRotationDegrees = (logRotationDegrees + getSpinDegreesPerMillis() * deltaMillis) % 360f;
        if (knifeFlying) moveKnife(deltaMillis);
    }

    /**
     * Velocidad de giro según el nivel: constante, con cambios de sentido periódicos o acelerando y frenando.
     */
    private float getSpinDegreesPerMillis() {
        float base = BASE_SPIN_DEGREES_PER_MILLIS * (1f + (level - 1) * 0.08f);
        long levelMillis = elapsedMillis - levelStartedAtMillis;
        int pattern = (level - 1) % 3;
        if (pattern == 1) return (levelMillis / 1800) % 2 == 0 ? base : -base * 1.2f;
        if (pattern == 2) return base * 1.6f * (float) Math.sin(levelMillis / 900.0);
        return base;
    }

    private void moveKnife(long deltaMillis) {
        flyingKnifeTipY -= unit * KNIFE_SPEED_FRACTION * deltaMillis;
        float logBottom = getLogCenterY() + getLogRadius();
        if (flyingKnifeTipY > logBottom) return;

        knifeFlying = false;
        float impactAngle = normalize(IMPACT_ANGLE_DEGREES - logRotationDegrees);
        if (!isFarFromStuckKnives(impactAngle, MIN_GAP_DEGREES)) {
            bouncing = true;
            bounceX = width / 2;
            bounceY = logBottom;
            bounceRotationDegrees = 0;
            registerHit();
            particles.burst(width / 2, logBottom, GamePalette.WHITE, 14, unit * 0.0012f, unit * 0.008f);
            endGame();
            return;
        }
        stuckKnives.add(impactAngle);
        knivesLeft--;
        addScore(1);
        particles.burst(width / 2, logBottom, 0xFFB45309, 8, unit * 0.0008f, unit * 0.008f);
        if (knivesLeft == 0) {
            levelBrokenAtMillis = elapsedMillis;
            waitingNextLevel = true;
            addScore(level);
            emit(GameEvent.BONUS);
            particles.burst(width / 2, getLogCenterY(), 0xFF92400E, 30, unit * 0.0016f, unit * 0.018f);
        } else {
            emit(GameEvent.POSITIVE);
        }
    }

    private boolean isFarFromStuckKnives(float angle, float minimumGapDegrees) {
        for (Float stuck : stuckKnives) {
            float difference = Math.abs(normalize(stuck - angle));
            difference = Math.min(difference, 360f - difference);
            if (difference < minimumGapDegrees) return false;
        }
        return true;
    }

    private static float normalize(float degrees) {
        float normalized = degrees % 360f;
        return normalized < 0 ? normalized + 360f : normalized;
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver() || knifeFlying || isBreakingLevel()) return;
        knifeFlying = true;
        flyingKnifeTipY = getKnifeRestTipY();
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public float getLogCenterY() {
        return Math.min(height * 0.38f, height - getKnifeLength() * 2.2f - getLogRadius());
    }

    public float getLogRadius() {
        return unit * LOG_RADIUS_FRACTION;
    }

    public float getKnifeLength() {
        return unit * KNIFE_LENGTH_FRACTION;
    }

    /** @return Posición de la punta del cuchillo preparado, abajo */
    public float getKnifeRestTipY() {
        return height - getKnifeLength() * 1.15f;
    }

    public float getLogRotationDegrees() {
        return logRotationDegrees;
    }

    /** @return Ángulos (relativos al tronco) de los cuchillos clavados */
    public List<Float> getStuckKnives() {
        return stuckKnives;
    }

    public boolean isKnifeFlying() {
        return knifeFlying;
    }

    public float getFlyingKnifeTipY() {
        return flyingKnifeTipY;
    }

    public int getKnivesLeft() {
        return knivesLeft;
    }

    public int getLevel() {
        return level;
    }

    /** @return true durante la pausa en la que el tronco se rompe al pasar de nivel */
    public boolean isBreakingLevel() {
        return waitingNextLevel;
    }

    /** @return Avance (0-1) de la pausa entre niveles */
    public float getLevelBreakProgress() {
        return Math.min(1f, (elapsedMillis - levelBrokenAtMillis) / (float) LEVEL_BREAK_MILLIS);
    }

    public boolean isBouncing() {
        return bouncing;
    }

    public float getBounceX() {
        return bounceX;
    }

    public float getBounceY() {
        return bounceY;
    }

    /** Fija el giro del tronco (para los tests). */
    void setLogRotationForTest(float degrees) {
        logRotationDegrees = degrees;
    }
}
