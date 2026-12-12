package com.example.hive.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;

public final class ProfileFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        ((ProgressHeaderView) view.findViewById(R.id.progress)).setProgress(100, true);
        view.findViewById(R.id.btnBack).setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onBack();
            }
        });
        EditText pseudo = view.findViewById(R.id.pseudoInput);
        View.OnClickListener done = v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onProfileDone(pseudo.getText().toString().trim());
            }
        };
        view.findViewById(R.id.btnConfirmProfile).setOnClickListener(done);
        view.findViewById(R.id.btnSkipProfile).setOnClickListener(done);
        return view;
    }
}
