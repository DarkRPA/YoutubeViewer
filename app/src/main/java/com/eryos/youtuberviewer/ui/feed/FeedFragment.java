package com.eryos.youtuberviewer.ui.feed;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.eryos.youtuberviewer.R;
import com.eryos.youtuberviewer.ui.ReloadableContent;

/**
 * Lista de vídeos (Inicio, Suscripciones o resultados de búsqueda). Provisional hasta la fase 3.
 */
public class FeedFragment extends Fragment implements ReloadableContent {

    private static final String ARGUMENT_FEED_TYPE = "feed_type";
    private static final String ARGUMENT_QUERY = "query";

    /**
     * @param feedType Origen del contenido
     * @param query Texto de búsqueda (solo para {@link FeedType#SEARCH})
     * @return Fragmento configurado
     */
    public static FeedFragment newInstance(FeedType feedType, String query) {
        Bundle arguments = new Bundle();
        arguments.putString(ARGUMENT_FEED_TYPE, feedType.name());
        arguments.putString(ARGUMENT_QUERY, query);
        FeedFragment fragment = new FeedFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        TextView placeholder = (TextView) inflater.inflate(R.layout.fragment_placeholder, container, false);
        placeholder.setText(requireArguments().getString(ARGUMENT_FEED_TYPE));
        return placeholder;
    }

    @Override
    public void reloadContent() {
    }

    @Override
    public void scrollToTop() {
    }
}
