package com.eryos.youtuberviewer.ui.shorts;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.innertube.model.VideoItem;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;

/**
 * Reproductor vertical de Shorts abierto desde una estantería: empieza por el Short pulsado, sigue con los
 * de la estantería y después con la secuencia que YouTube recomienda.
 */
public class ShortsActivity extends AppCompatActivity {

    private static final String EXTRA_SHORTS_JSON = "shorts_json";

    private ShortsPagerController pagerController;

    /**
     * @param context Contexto de origen
     * @param selectedShort Short pulsado
     * @param shelf Shorts de la estantería
     * @return Intent para abrir la pantalla
     */
    public static Intent createIntent(Context context, VideoItem selectedShort, List<VideoItem> shelf) {
        List<VideoItem> ordered = new ArrayList<>();
        ordered.add(selectedShort);
        boolean afterSelected = false;
        for (VideoItem shortItem : shelf) {
            if (shortItem.videoId.equals(selectedShort.videoId)) {
                afterSelected = true;
            } else if (afterSelected) {
                ordered.add(shortItem);
            }
        }
        Intent intent = new Intent(context, ShortsActivity.class);
        intent.putExtra(EXTRA_SHORTS_JSON, new Gson().toJson(ordered));
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.view_shorts_pager);
        hideSystemBars();

        View backButton = findViewById(R.id.shorts_back_button);
        backButton.setVisibility(View.VISIBLE);
        backButton.setOnClickListener(new CloseClickListener());
        findViewById(R.id.shorts_initial_loading).setVisibility(View.GONE);

        pagerController = new ShortsPagerController(this, findViewById(R.id.shorts_pager), new IgnoreLoadResult());
        pagerController.startWith(readShortsFromIntent());
    }

    @Override
    protected void onPause() {
        super.onPause();
        pagerController.pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pagerController.resume();
    }

    @Override
    protected void onDestroy() {
        pagerController.release();
        super.onDestroy();
    }

    private List<VideoItem> readShortsFromIntent() {
        String json = getIntent().getStringExtra(EXTRA_SHORTS_JSON);
        List<VideoItem> shorts = new Gson().fromJson(json, new TypeToken<List<VideoItem>>() { }.getType());
        return shorts == null ? new ArrayList<VideoItem>() : shorts;
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    private class CloseClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            finish();
        }
    }

    private static class IgnoreLoadResult implements ShortsPagerController.Host {
        @Override
        public void onInitialLoadFinished(boolean success, String errorMessage) {
            // La lista inicial viene de la estantería: no hay carga que esperar
        }

        @Override
        public void onFirstVideoReady() {
            // Cada página muestra su propio indicador de carga
        }
    }
}
