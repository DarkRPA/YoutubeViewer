package com.eryos.youtuberviewer.ui.game.games;

import com.eryos.youtuberviewer.ui.game.core.GameEvent;
import com.eryos.youtuberviewer.ui.game.core.GamePalette;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;

import java.util.Random;

/**
 * "Reflejos": cinco rondas. En cada una el círculo espera en rojo un tiempo al azar y después se pone verde; hay
 * que tocar lo antes posible. Cada ronda da {@code 700 − milisegundos} puntos (mínimo 0). Tocar antes de que se
 * ponga verde anula la ronda, y tardar más de 1,5 s también.
 */
public class ReactGame extends MiniGame {

    public static final int TOTAL_ROUNDS = 5;
    private static final long MIN_WAIT_MILLIS = 1200;
    private static final long MAX_EXTRA_WAIT_MILLIS = 2300;
    private static final long TIMEOUT_MILLIS = 1500;
    private static final long RESULT_MILLIS = 1100;
    private static final int MAX_POINTS = 700;
    private static final long GREAT_REACTION_MILLIS = 250;

    public enum Phase { WAITING, GO, RESULT }

    public enum Outcome { NONE, ON_TIME, TOO_EARLY, TOO_SLOW }

    private Phase phase;
    private int round;
    private long phaseStartedAtMillis;
    private long waitMillis;
    private long lastReactionMillis;
    private Outcome lastOutcome;
    private long reactionTotalMillis;
    private int validReactions;

    public ReactGame(Random random) {
        super(random);
    }

    @Override
    protected void onStart() {
        round = 0;
        reactionTotalMillis = 0;
        validReactions = 0;
        lastOutcome = Outcome.NONE;
        startRound();
    }

    private void startRound() {
        phase = Phase.WAITING;
        phaseStartedAtMillis = elapsedMillis;
        waitMillis = MIN_WAIT_MILLIS + (long) (random.nextFloat() * MAX_EXTRA_WAIT_MILLIS);
    }

    @Override
    protected void onUpdate(long deltaMillis) {
        long inPhase = elapsedMillis - phaseStartedAtMillis;
        if (phase == Phase.WAITING && inPhase >= waitMillis) {
            phase = Phase.GO;
            phaseStartedAtMillis = elapsedMillis;
            emit(GameEvent.TONE);
        } else if (phase == Phase.GO && inPhase > TIMEOUT_MILLIS) {
            finishRound(Outcome.TOO_SLOW);
        } else if (phase == Phase.RESULT && inPhase >= RESULT_MILLIS) {
            round++;
            if (round >= TOTAL_ROUNDS) {
                endGame();
            } else {
                startRound();
            }
        }
    }

    @Override
    public void onPointerDown(float x, float y) {
        if (isOver()) return;
        if (phase == Phase.WAITING) {
            finishRound(Outcome.TOO_EARLY);
            registerHit();
        } else if (phase == Phase.GO) {
            lastReactionMillis = elapsedMillis - phaseStartedAtMillis;
            reactionTotalMillis += lastReactionMillis;
            validReactions++;
            addScore((int) Math.max(0, MAX_POINTS - lastReactionMillis));
            emit(lastReactionMillis <= GREAT_REACTION_MILLIS ? GameEvent.BONUS : GameEvent.POSITIVE);
            particles.burst(width / 2, height / 2, GamePalette.GREEN, 18, Math.min(width, height) * 0.0012f,
                    Math.min(width, height) * 0.012f);
            finishRound(Outcome.ON_TIME);
        }
    }

    private void finishRound(Outcome outcome) {
        lastOutcome = outcome;
        phase = Phase.RESULT;
        phaseStartedAtMillis = elapsedMillis;
    }

    // ---------------------------------------------------------------- Estado para el renderer y los tests

    public Phase getPhase() {
        return phase;
    }

    /** @return Ronda actual empezando en 1 */
    public int getRoundNumber() {
        return Math.min(TOTAL_ROUNDS, round + 1);
    }

    public Outcome getLastOutcome() {
        return lastOutcome;
    }

    public long getLastReactionMillis() {
        return lastReactionMillis;
    }

    /** @return Media de las reacciones válidas en ms, o -1 si aún no hay ninguna */
    public long getAverageReactionMillis() {
        return validReactions == 0 ? -1 : reactionTotalMillis / validReactions;
    }

    /** @return Milisegundos en la fase actual (para animaciones) */
    public long getMillisInPhase() {
        return elapsedMillis - phaseStartedAtMillis;
    }
}
