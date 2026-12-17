package com.eryos.youtuberviewer.ui.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import org.robolectric.RuntimeEnvironment;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Duration;

/**
 * Genera capturas PNG de cada minijuego (presentación en varios tamaños, partida y pantalla final) para revisar
 * su aspecto sin emulador. Usa los gráficos nativos de Robolectric.
 *
 * Es opcional porque tarda: se ejecuta con la variable de entorno {@code MINIGAME_SCREENSHOTS=1} y deja las
 * imágenes en {@code app/build/minigame-screenshots/}. Con {@code MINIGAME_SCREENSHOTS_ONLY=id1,id2} se limita a
 * esos juegos.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w392dp-h800dp-xxhdpi", application = android.app.Application.class)
public class MiniGameScreenshotTest {

    private static final long FRAME_MILLIS = 33;
    private static final long MAX_GAME_MILLIS = 75_000;

    private final File outputDirectory = new File("build/minigame-screenshots");

    @Test
    public void captureEveryMiniGame() throws IOException {
        Assume.assumeTrue("1".equals(System.getenv("MINIGAME_SCREENSHOTS")));
        outputDirectory.mkdirs();
        String only = System.getenv("MINIGAME_SCREENSHOTS_ONLY");
        for (String gameId : MiniGameCatalog.getIds()) {
            if (only != null && !only.isEmpty() && !("," + only + ",").contains("," + gameId + ",")) continue;
            captureGame(gameId);
        }
    }

    /**
     * Presentación en vertical (área 16:9 baja y 1:1) y en horizontal; después una partida con el bot del juego:
     * una captura a los 2,5 s y otra al terminar.
     */
    private void captureGame(String gameId) throws IOException {
        Context context = RuntimeEnvironment.getApplication();
        float density = context.getResources().getDisplayMetrics().density;
        int squareSize = Math.round(392 * density);

        MiniGameHostView host = createHost(context, gameId);
        saveFrame(host, Math.round(392 * density), Math.round(220 * density), gameId + "_0_intro_16x9");
        saveFrame(host, Math.round(800 * density), Math.round(392 * density), gameId + "_1_intro_landscape");
        saveFrame(host, squareSize, squareSize, gameId + "_2_intro_square");

        MiniGameBot bot = MiniGameBot.forGame(gameId);
        tap(host, squareSize / 2f, squareSize / 2f);
        long playedMillis = 0;
        boolean midGameSaved = false;
        while (host.isGameInProgress() && playedMillis < MAX_GAME_MILLIS) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(FRAME_MILLIS));
            playedMillis += FRAME_MILLIS;
            bot.act(host, playedMillis, host.getWidth(), host.getHeight());
            drawFrame(host);
            if (!midGameSaved && playedMillis >= bot.getCaptureMillis()) {
                midGameSaved = true;
                saveFrame(host, squareSize, squareSize, gameId + "_3_playing");
            }
        }
        // La pantalla final aparece en cuanto acaba la partida; se deja pasar la pausa anti-reinicio
        ShadowSystemClock.advanceBy(Duration.ofMillis(800));
        saveFrame(host, squareSize, squareSize, gameId + "_4_game_over" + (host.isGameInProgress() ? "_TIMEOUT" : ""));
    }

    private MiniGameHostView createHost(Context context, String gameId) {
        context.getSharedPreferences("minigame", Context.MODE_PRIVATE).edit().clear().commit();
        MiniGameHostView host = new MiniGameHostView(context);
        host.setBottomInset(64 * context.getResources().getDisplayMetrics().density);
        host.loadGame(gameId);
        return host;
    }

    /** Envía un toque (bajar y subir el dedo) en esa posición de la vista. */
    static void tap(View view, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        view.dispatchTouchEvent(down);
        down.recycle();
        MotionEvent up = MotionEvent.obtain(now, now + 10, MotionEvent.ACTION_UP, x, y, 0);
        view.dispatchTouchEvent(up);
        up.recycle();
    }

    /** Envía un evento suelto (para arrastres). */
    static void touch(View view, int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private void drawFrame(MiniGameHostView host) {
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, host.getWidth()), Math.max(1, host.getHeight()), Bitmap.Config.ARGB_8888);
        host.draw(new Canvas(bitmap));
        bitmap.recycle();
    }

    private void saveFrame(MiniGameHostView host, int width, int height, String name) throws IOException {
        if (host.getWidth() != width || host.getHeight() != height) {
            host.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            host.layout(0, 0, width, height);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        host.draw(new Canvas(bitmap));
        try (FileOutputStream output = new FileOutputStream(new File(outputDirectory, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
        }
        bitmap.recycle();
    }
}
