package com.eryos.youtuberviewer.ui.game.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Partículas de explosión compartidas por todos los minijuegos (sin dependencias de Android).
 */
public class ParticleSystem {

    private static final long DEFAULT_LIFETIME_MILLIS = 650;
    private static final float GRAVITY_PER_MILLIS_SQUARED = 0.0012f;

    /** Una partícula: posición, velocidad (px/ms), color ARGB y edad. */
    public static class Particle {
        public float x;
        public float y;
        public float velocityX;
        public float velocityY;
        public float radius;
        public int color;
        public long ageMillis;
        public long lifetimeMillis;

        /** @return 1 al nacer y 0 al desaparecer */
        public float getRemainingFraction() {
            return Math.max(0f, 1f - (float) ageMillis / lifetimeMillis);
        }
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();

    /**
     * Lanza una explosión de partículas en todas direcciones.
     * @param x Centro horizontal
     * @param y Centro vertical
     * @param color Color ARGB
     * @param count Número de partículas
     * @param speed Velocidad máxima en px/ms
     * @param radius Radio inicial en píxeles
     */
    public void burst(float x, float y, int color, int count, float speed, float radius) {
        for (int index = 0; index < count; index++) {
            double angle = random.nextDouble() * Math.PI * 2;
            float particleSpeed = speed * (0.35f + random.nextFloat() * 0.65f);
            Particle particle = new Particle();
            particle.x = x;
            particle.y = y;
            particle.velocityX = (float) Math.cos(angle) * particleSpeed;
            particle.velocityY = (float) Math.sin(angle) * particleSpeed - speed * 0.3f;
            particle.radius = radius * (0.6f + random.nextFloat() * 0.6f);
            particle.color = color;
            particle.lifetimeMillis = DEFAULT_LIFETIME_MILLIS;
            particles.add(particle);
        }
    }

    /** Avanza y elimina las partículas que ya han desaparecido. */
    public void update(long deltaMillis) {
        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.ageMillis += deltaMillis;
            if (particle.ageMillis >= particle.lifetimeMillis) {
                iterator.remove();
                continue;
            }
            particle.velocityY += GRAVITY_PER_MILLIS_SQUARED * deltaMillis;
            particle.x += particle.velocityX * deltaMillis;
            particle.y += particle.velocityY * deltaMillis;
        }
    }

    public List<Particle> getParticles() {
        return particles;
    }

    public boolean isEmpty() {
        return particles.isEmpty();
    }

    public void clear() {
        particles.clear();
    }
}
