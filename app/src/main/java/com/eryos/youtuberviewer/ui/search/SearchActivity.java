package com.eryos.youtuberviewer.ui.search;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.ui.feed.FeedFragment;
import com.eryos.youtuberviewer.ui.feed.FeedType;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Búsqueda: barra de texto en la parte superior y resultados en un {@link FeedFragment}
 * (mismas tarjetas, Shorts agrupados, pull-to-refresh y scroll infinito).
 */
public class SearchActivity extends AppCompatActivity {

    private static final String RESULTS_FRAGMENT_TAG = "search_results";

    private EditText searchInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        MaterialToolbar toolbar = findViewById(R.id.search_toolbar);
        toolbar.setNavigationOnClickListener(new BackClickListener());

        searchInput = findViewById(R.id.search_input);
        searchInput.setOnEditorActionListener(new SearchSubmitListener());
        searchInput.requestFocus();
    }

    /**
     * Sustituye los resultados por los de la nueva búsqueda.
     * @param query Texto introducido
     */
    private void runSearch(String query) {
        String trimmedQuery = query.trim();
        if (trimmedQuery.isEmpty()) return;
        hideKeyboard();
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.search_results_container, FeedFragment.newInstance(FeedType.SEARCH, trimmedQuery),
                        RESULTS_FRAGMENT_TAG)
                .commit();
    }

    private void hideKeyboard() {
        InputMethodManager inputMethodManager = getSystemService(InputMethodManager.class);
        if (inputMethodManager != null) inputMethodManager.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchInput.clearFocus();
    }

    private class SearchSubmitListener implements TextView.OnEditorActionListener {
        @Override
        public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
            boolean enterPressed = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enterPressed) {
                runSearch(view.getText().toString());
                return true;
            }
            return false;
        }
    }

    private class BackClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            finish();
        }
    }
}
