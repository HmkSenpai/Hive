package com.example.hive.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;

public final class MatriculeFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_matricule, container, false);
        ((ProgressHeaderView) view.findViewById(R.id.progress)).setProgress(60, true);
        EditText input = view.findViewById(R.id.matriculeInput);

        View.OnClickListener next = v -> {
            String matricule = input.getText().toString().trim();
            if (matricule.isEmpty()) {
                Toast.makeText(requireContext(), R.string.onb_matricule_hint, Toast.LENGTH_SHORT).show();
                return;
            }
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onMatriculeFound(matricule);
            }
        };
        view.findViewById(R.id.btnSearch).setOnClickListener(next);
        view.findViewById(R.id.btnContinueMatricule).setOnClickListener(next);
        return view;
    }
}
