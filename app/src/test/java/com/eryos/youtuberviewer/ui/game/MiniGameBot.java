package com.eryos.youtuberviewer.ui.game;

import android.view.MotionEvent;

import com.eryos.youtuberviewer.ui.game.core.GameRect;
import com.eryos.youtuberviewer.ui.game.core.MiniGame;
import com.eryos.youtuberviewer.ui.game.games.ColorMemoryGame;
import com.eryos.youtuberviewer.ui.game.games.ColorReflexGame;
import com.eryos.youtuberviewer.ui.game.games.CountGame;
import com.eryos.youtuberviewer.ui.game.games.KeysGame;
import com.eryos.youtuberviewer.ui.game.games.MathsGame;
import com.eryos.youtuberviewer.ui.game.games.OnTimeGame;
import com.eryos.youtuberviewer.ui.game.games.PairsGame;
import com.eryos.youtuberviewer.ui.game.games.ReactGame;
import com.eryos.youtuberviewer.ui.game.games.TowerGame;
import com.eryos.youtuberviewer.ui.game.games.BounceGame;
import com.eryos.youtuberviewer.ui.game.games.FlapGame;
import com.eryos.youtuberviewer.ui.game.games.KeepUpGame;
import com.eryos.youtuberviewer.ui.game.games.SlicerGame;
import com.eryos.youtuberviewer.ui.game.games.SnakeGame;
import com.eryos.youtuberviewer.ui.game.games.ZigzagGame;

/**
 * Jugador automático para las capturas de {@link MiniGameScreenshotTest}. Por defecto toca el centro cada cierto
 * tiempo; algunos juegos tienen un bot que mira el estado para que la partida dure y la captura tenga contenido.
 * Las coordenadas que reciben los bots son del área de juego; {@link #tapInGame} las pasa a la vista.
 */
class MiniGameBot {

    private static final long STOP_PLAYING_AT_MILLIS = 20_000;

    private final long tapIntervalMillis;
    private long lastActionMillis;
    protected MiniGameHostView host;

    MiniGameBot(long tapIntervalMillis) {
        this.tapIntervalMillis = tapIntervalMillis;
    }

    /** @return Bot adecuado para ese juego */
    static MiniGameBot forGame(String gameId) {
        switch (gameId) {
            case "flap":
                return new FlapBot();
            case "bounce":
                return new BounceBot();
            case "keepup":
                return new KeepUpBot();
            case "slicer":
                return new SlicerBot();
            case "zigzag":
                return new ZigzagBot();
            case "snake":
                return new SnakeBot();
            case "keys":
                return new KeysBot();
            case "react":
                return new ReactBot();
            case "maths":
                return new MathsBot();
            case "colormem":
                return new ColorMemoryBot();
            case "colorreflex":
                return new ColorReflexBot();
            case "count":
                return new CountBot();
            case "pairs":
                return new PairsBot();
            case "ontime":
                return new OnTimeBot();
            case "knives":
                return new KnivesBot();
            case "tower":
                return new TowerBot();
            default:
                return new MiniGameBot(600);
        }
    }

    /** @return Momento de la partida en que se hace la captura de "jugando" */
    long getCaptureMillis() {
        return 4000;
    }

    /**
     * Se llama en cada fotograma.
     * @param playedMillis Tiempo de partida transcurrido
     */
    final void act(MiniGameHostView hostView, long playedMillis, float width, float height) {
        host = hostView;
        // A partir de cierto momento deja de jugar para que la partida termine y se capture la pantalla final
        if (playedMillis > STOP_PLAYING_AT_MILLIS) return;
        if (playedMillis - lastActionMillis < tapIntervalMillis) return;
        if (decide(host.getGameForTest(), playedMillis)) lastActionMillis = playedMillis;
    }

    /**
     * @return true si ha actuado (para respetar el intervalo mínimo entre acciones)
     */
    boolean decide(MiniGame game, long playedMillis) {
        tapInGame(game.getWidth() / 2, game.getHeight() / 2);
        return true;
    }

    void tapInGame(float x, float y) {
        MiniGameScreenshotTest.tap(host, x, y + host.getGameAreaTopForTest());
    }

    void touchInGame(int action, float x, float y) {
        MiniGameScreenshotTest.touch(host, action, x, y + host.getGameAreaTopForTest());
    }

    /** Aletea cuando el pájaro está por debajo del centro del próximo hueco. */
    static class FlapBot extends MiniGameBot {
        FlapBot() {
            super(160);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            FlapGame flap = (FlapGame) game;
            float targetY = flap.getHeight() / 2;
            for (FlapGame.Pipe pipe : flap.getPipes()) {
                if (pipe.left + flap.getPipeWidth() > flap.getBirdX() - flap.getBirdRadius()) {
                    targetY = pipe.gapCenterY + pipe.gapHeight * 0.15f;
                    break;
                }
            }
            if (flap.getBirdY() < targetY || flap.getBirdVelocityY() < 0) return false;
            tapInGame(flap.getBirdX(), flap.getBirdY());
            return true;
        }
    }

    /** Arrastra el dedo hacia la línea roja (con cierto retraso para que falle a veces). */
    static class BounceBot extends MiniGameBot {
        private boolean pressed;

        BounceBot() {
            super(250);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            BounceGame bounce = (BounceGame) game;
            float x = bounce.getLineCenterX() + (playedMillis % 3000 < 300 ? bounce.getLineWidth() : 0);
            touchInGame(pressed ? MotionEvent.ACTION_MOVE : MotionEvent.ACTION_DOWN, x, bounce.getHeight() / 2);
            pressed = true;
            return true;
        }
    }

    /** Toca la pelota cuando baja por la mitad inferior, un poco descentrado. */
    static class KeepUpBot extends MiniGameBot {
        KeepUpBot() {
            super(200);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            KeepUpGame keepUp = (KeepUpGame) game;
            if (keepUp.getBallY() < keepUp.getHeight() * 0.6f) return false;
            float offset = (playedMillis % 2 == 0 ? 0.4f : -0.4f) * keepUp.getBallRadius();
            tapInGame(keepUp.getBallX() + offset, keepUp.getBallY() + keepUp.getBallRadius() * 0.3f);
            return true;
        }
    }

    /** Barre la pantalla en horizontal a la altura del cubo más alto, por pasos (un paso por fotograma). */
    static class SlicerBot extends MiniGameBot {
        private float swipeY = -1;
        private float swipeX;

        SlicerBot() {
            super(30);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            SlicerGame slicer = (SlicerGame) game;
            if (swipeY < 0) {
                if (slicer.getCubes().isEmpty()) return false;
                SlicerGame.Cube target = slicer.getCubes().get(0);
                if (target.isBlack || target.velocityY < 0) return false;
                swipeY = target.y;
                swipeX = 0;
                touchInGame(MotionEvent.ACTION_DOWN, swipeX, swipeY);
                return true;
            }
            swipeX += slicer.getWidth() / 8;
            touchInGame(MotionEvent.ACTION_MOVE, swipeX, swipeY);
            if (swipeX >= slicer.getWidth()) {
                touchInGame(MotionEvent.ACTION_UP, swipeX, swipeY);
                swipeY = -1;
            }
            return true;
        }
    }

    /** Cambia de dirección cuando la bola va en sentido contrario al tramo del camino un poco más adelante. */
    static class ZigzagBot extends MiniGameBot {
        ZigzagBot() {
            super(120);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            ZigzagGame zigzag = (ZigzagGame) game;
            float lookAhead = zigzag.getPathHalfWidth() * 0.3f;
            float pathNow = zigzag.getPathXAt(zigzag.getBallY() + lookAhead);
            float pathLater = zigzag.getPathXAt(zigzag.getBallY() + lookAhead * 2);
            int pathDirection = pathLater > pathNow ? 1 : -1;
            if (pathDirection == zigzag.getDirection()) return false;
            tapInGame(zigzag.getWidth() / 2, zigzag.getHeight() / 2);
            return true;
        }
    }

    /** Desliza hacia la fruta (primero en horizontal y luego en vertical), sin dar media vuelta. */
    static class SnakeBot extends MiniGameBot {
        SnakeBot() {
            super(90);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            SnakeGame snake = (SnakeGame) game;
            SnakeGame.Cell head = snake.getBody().get(0);
            SnakeGame.Cell fruit = snake.getGoldenFruit() != null ? snake.getGoldenFruit() : snake.getFruit();
            int wantX = Integer.signum(fruit.column - head.column);
            int wantY = Integer.signum(fruit.row - head.row);
            int turnX = 0;
            int turnY = 0;
            if (wantX != 0 && wantX != -snake.getDirectionX() && snake.getDirectionX() == 0) turnX = wantX;
            else if (wantY != 0 && wantY != -snake.getDirectionY() && snake.getDirectionY() == 0) turnY = wantY;
            if (turnX == 0 && turnY == 0) return false;
            float startX = snake.getWidth() / 2;
            float startY = snake.getHeight() / 2;
            float distance = snake.getCellSize() * 1.5f;
            touchInGame(MotionEvent.ACTION_DOWN, startX, startY);
            touchInGame(MotionEvent.ACTION_MOVE, startX + turnX * distance, startY + turnY * distance);
            touchInGame(MotionEvent.ACTION_UP, startX + turnX * distance, startY + turnY * distance);
            return true;
        }
    }

    /** Toca la tecla pendiente más baja cuando ya está en la mitad inferior. */
    static class KeysBot extends MiniGameBot {
        KeysBot() {
            super(60);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            KeysGame keys = (KeysGame) game;
            KeysGame.Row row = keys.getLowestPendingRow();
            if (row == null || row.top < keys.getHeight() * 0.35f) return false;
            tapInGame((row.keyColumn + 0.5f) * keys.getColumnWidth(), row.top + keys.getRowHeight() / 2);
            return true;
        }
    }

    /** Toca unos 230 ms después de que el círculo se ponga verde. */
    static class ReactBot extends MiniGameBot {
        ReactBot() {
            super(100);
        }

        @Override
        long getCaptureMillis() {
            return 2500;
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            ReactGame react = (ReactGame) game;
            if (react.getPhase() != ReactGame.Phase.GO || react.getMillisInPhase() < 230) return false;
            tapInGame(react.getWidth() / 2, react.getHeight() / 2);
            return true;
        }
    }

    /** Responde bien casi siempre (falla una de cada seis). */
    static class MathsBot extends MiniGameBot {
        private int answers;

        MathsBot() {
            super(900);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            MathsGame maths = (MathsGame) game;
            answers++;
            boolean sayYes = maths.isQuestionCorrect() != (answers % 6 == 0);
            GameRect button = sayYes ? maths.getYesButton() : maths.getNoButton();
            tapInGame(button.centerX(), button.centerY());
            return true;
        }
    }

    /** Repite la secuencia que ha visto. */
    static class ColorMemoryBot extends MiniGameBot {
        ColorMemoryBot() {
            super(350);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            ColorMemoryGame memory = (ColorMemoryGame) game;
            if (memory.getPhase() != ColorMemoryGame.Phase.INPUT) return false;
            GameRect pad = memory.getPads()[memory.getSequence().get(memory.getInputIndex())];
            tapInGame(pad.centerX(), pad.centerY());
            return true;
        }
    }

    /** Toca el botón del color que dice la palabra. */
    static class ColorReflexBot extends MiniGameBot {
        ColorReflexBot() {
            super(800);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            ColorReflexGame reflex = (ColorReflexGame) game;
            for (int index = 0; index < reflex.getButtons().length; index++) {
                if (reflex.getButtonColors()[index] == reflex.getWordIndex()) {
                    tapInGame(reflex.getButtons()[index].centerX(), reflex.getButtons()[index].centerY());
                    return true;
                }
            }
            return false;
        }
    }

    /** Elige la opción correcta (y alguna vez la de al lado). */
    static class CountBot extends MiniGameBot {
        private int answers;

        CountBot() {
            super(600);
        }

        @Override
        long getCaptureMillis() {
            return 1000;
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            CountGame count = (CountGame) game;
            if (count.getPhase() != CountGame.Phase.ASK) return false;
            answers++;
            int option = count.getCorrectOptionIndex();
            if (answers % 4 == 0) option = (option + 1) % CountGame.OPTION_COUNT;
            GameRect button = count.getOptionButtons()[option];
            tapInGame(button.centerX(), button.centerY());
            return true;
        }
    }

    /** Destapa cartas en orden; como "recuerda" los símbolos, busca la pareja de la primera carta destapada. */
    static class PairsBot extends MiniGameBot {
        PairsBot() {
            super(450);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            PairsGame pairs = (PairsGame) game;
            PairsGame.Card open = null;
            for (PairsGame.Card card : pairs.getCards()) {
                if (card.faceUp && !card.matched) open = card;
            }
            for (PairsGame.Card card : pairs.getCards()) {
                if (card.faceUp || card.matched) continue;
                boolean wanted = open == null || card.symbol == open.symbol || playedMillis % 5 == 0;
                if (!wanted) continue;
                tapInGame(card.bounds.centerX(), card.bounds.centerY());
                return true;
            }
            return false;
        }
    }

    /** Toca cuando la aguja está dentro de la zona (y a veces un poco antes, para fallar). */
    static class OnTimeBot extends MiniGameBot {
        private int taps;

        OnTimeBot() {
            super(300);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            OnTimeGame onTime = (OnTimeGame) game;
            float distance = Math.abs(onTime.getNeedlePosition() - onTime.getZoneCenter());
            boolean inside = distance < onTime.getZoneWidth() * 0.3f;
            if (!inside) return false;
            taps++;
            if (taps % 7 == 0) return false;
            tapInGame(onTime.getWidth() / 2, onTime.getHeight() / 2);
            return true;
        }
    }

    /** Lanza cada 650 ms; la captura se hace antes de terminar el primer nivel. */
    static class KnivesBot extends MiniGameBot {
        KnivesBot() {
            super(650);
        }

        @Override
        long getCaptureMillis() {
            return 2800;
        }
    }

    /** Suelta el bloque cuando está casi alineado con el piso de arriba. */
    static class TowerBot extends MiniGameBot {
        TowerBot() {
            super(250);
        }

        @Override
        boolean decide(MiniGame game, long playedMillis) {
            TowerGame tower = (TowerGame) game;
            TowerGame.Block moving = tower.getMovingBlock();
            TowerGame.Block top = tower.getTopFloor();
            if (moving == null || top == null) return false;
            // Al final juega mal a propósito para que la partida termine y se capture la pantalla final
            boolean aligned = Math.abs(moving.left - top.left) <= top.width * 0.08f;
            if (!aligned && playedMillis < 15_000) return false;
            tapInGame(game.getWidth() / 2, game.getHeight() / 2);
            return true;
        }
    }
}
