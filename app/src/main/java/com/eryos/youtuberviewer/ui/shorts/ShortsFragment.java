package com.eryos.youtuberviewer.ui.shorts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.eryos.youtuberviewer.R;

/**
 * Reproductor vertical de Shorts. Provisional hasta la fase 5.
 */
public class ShortsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        TextView placeholder = new TextView(requireContext());
        placeholder.setGravity(android.view.Gravity.CENTER);
        placeholder.setText(R.string.nav_shorts);
        return placeholder;
    }
}
