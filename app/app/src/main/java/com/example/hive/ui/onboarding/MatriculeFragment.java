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
import com.example.hive.data.contract.AuthResult;
import com.example.hive.data.contract.ErrorInfo;
import com.example.hive.data.contract.ResultCallback;

public final class MatriculeFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_matricule, container, false);
        EditText input = view.findViewById(R.id.matriculeInput);
        view.findViewById(R.id.btnSearch).setOnClickListener(v -> {
            String matricule = input.getText().toString().trim();
            if (matricule.isEmpty()) {
                Toast.makeText(requireContext(), R.string.onb_matricule_hint, Toast.LENGTH_SHORT).show();
                return;
            }
            OnboardingActivity activity = (OnboardingActivity) requireActivity();
            activity.getHiveClient().login(matricule, "", new ResultCallback<AuthResult>() {
                @Override public void onSuccess(AuthResult value) {
                    if (getActivity() instanceof OnboardingListener) {
                        ((OnboardingListener) getActivity()).onLoginSuccess(value);
                    }
                }
                @Override public void onError(ErrorInfo error) {
                    if ("ACTIVATION_REQUIRED".equals(error.getCode())
                            && getActivity() instanceof OnboardingListener) {
                        ((OnboardingListener) getActivity()).onMatriculeFound(matricule);
                    } else {
                        Toast.makeText(requireContext(), error.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });

        view.findViewById(R.id.btnContinueMatricule).setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onMatriculeFound(input.getText().toString().trim());
            }
        });
        return view;
    }
}
